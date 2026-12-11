package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccessCodeRecord
import com.example.data.AppConfig
import com.example.data.CodeVerificationResult
import com.example.data.CourseTarget
import com.example.data.LocalPrefsRepository
import com.example.data.LogEntry
import com.example.data.LogLevel
import com.example.data.QureoSpxEngine
import com.example.data.SolverCallbacks
import com.example.data.SolverProgress
import com.example.data.SupabaseRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

data class QureoUiState(
    val appConfig: AppConfig = AppConfig(),
    val isConfigLoading: Boolean = true,
    val realtimeConnected: Boolean = false,
    val deviceId: String = "",
    val useProxyRouting: Boolean = false,

    // User Activation State
    val codeInput: String = "",
    val isActivating: Boolean = false,
    val activationError: String? = null,
    val activeSession: AccessCodeRecord? = null,

    // Solver State
    val selectedCourse: CourseTarget = CourseTarget.ALL,
    val solverProgress: SolverProgress = SolverProgress(),
    val solverLogs: List<LogEntry> = emptyList(),
)

class QureoViewModel(application: Application) : AndroidViewModel(application) {

    private val supabase = SupabaseRepository()
    private val prefs = LocalPrefsRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(QureoUiState())
    val uiState: StateFlow<QureoUiState> = _uiState.asStateFlow()

    private val logIdCounter = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private var solverJob: Job? = null
    private var timerJob: Job? = null
    private var activeEngine: QureoSpxEngine? = null
    private var syncPollJob: Job? = null

    init {
        bootstrap()
    }

    private fun bootstrap() {
        viewModelScope.launch {
            val deviceId = prefs.getOrCreateDeviceId()
            val savedCode = prefs.getSavedAccessCode()
            val useProxy = prefs.getUseProxyRouting()

            _uiState.update {
                it.copy(
                    deviceId = deviceId,
                    codeInput = savedCode.orEmpty(),
                    useProxyRouting = useProxy,
                )
            }

            // Fetch initial remote config
            supabase.fetchAppConfig()
                .onSuccess { cfg ->
                    _uiState.update { it.copy(appConfig = cfg, isConfigLoading = false) }
                }
                .onFailure {
                    _uiState.update { it.copy(isConfigLoading = false) }
                }

            // Start Realtime WebSocket listener
            launch {
                supabase.realtimeConnected.collect { connected ->
                    _uiState.update { it.copy(realtimeConnected = connected) }
                }
            }
            supabase.startRealtime(
                scope = viewModelScope,
                onAppConfigChanged = { newCfg ->
                    _uiState.update { it.copy(appConfig = newCfg) }
                },
                onAccessCodesChanged = {
                    _uiState.value.activeSession?.let { current ->
                        viewModelScope.launch {
                            supabase.refreshCodeRecord(current.code).onSuccess { refreshed ->
                                if (refreshed != null) {
                                    _uiState.update { it.copy(activeSession = refreshed) }
                                }
                            }
                        }
                    }
                },
                onLog = { _, _ -> },
            )

            // Fallback polling every 12 seconds so app_config always syncs even if Realtime publication is off
            syncPollJob?.cancel()
            syncPollJob = launch(Dispatchers.IO) {
                while (isActive) {
                    delay(12_000L)
                    supabase.fetchAppConfig().onSuccess { cfg ->
                        if (cfg != _uiState.value.appConfig) {
                            _uiState.update { it.copy(appConfig = cfg) }
                        }
                    }
                }
            }

            // Auto-verify saved access code if user logged in before
            if (!savedCode.isNullOrBlank()) {
                activateCode(savedCode, silentOnFailure = true)
            }
        }
    }

    // =========================================================================
    // USER CODE-ONLY ACTIVATION
    // =========================================================================

    fun onCodeInputChanged(value: String) {
        _uiState.update { it.copy(codeInput = value, activationError = null) }
    }

    fun activateCode(rawCode: String = _uiState.value.codeInput, silentOnFailure: Boolean = false) {
        val trimmed = rawCode.trim()
        if (trimmed.isBlank()) {
            _uiState.update { it.copy(activationError = "يرجى إدخال كود التفعيل") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isActivating = true, activationError = null) }
            val deviceId = _uiState.value.deviceId.ifBlank { prefs.getOrCreateDeviceId() }

            when (val res = supabase.verifyAndBindCode(trimmed, deviceId)) {
                is CodeVerificationResult.Success -> {
                    prefs.saveAccessCode(res.record.code)
                    _uiState.update {
                        it.copy(
                            isActivating = false,
                            activeSession = res.record,
                            codeInput = res.record.code,
                            activationError = null,
                        )
                    }
                    addSolverLog("تم تفعيل الكود ${res.record.code} بنجاح — الجلسة جاهزة للبدء", LogLevel.SUCCESS)
                }

                is CodeVerificationResult.Failure -> {
                    if (silentOnFailure) {
                        prefs.clearAccessCode()
                    }
                    _uiState.update {
                        it.copy(
                            isActivating = false,
                            activeSession = null,
                            activationError = if (silentOnFailure) null else res.message,
                        )
                    }
                }
            }
        }
    }

    fun logoutSession() {
        val session = _uiState.value.activeSession

        if (session == null) {
            viewModelScope.launch {
                prefs.clearAccessCode()
                _uiState.update {
                    it.copy(
                        activeSession = null,
                        codeInput = "",
                        activationError = null,
                        solverProgress = SolverProgress(),
                        solverLogs = emptyList(),
                    )
                }
            }
            return
        }

        stopSolver()

        viewModelScope.launch {
            _uiState.update {
                it.copy(activationError = null)
            }

            val deviceId = session.deviceId
                ?.takeIf { it.isNotBlank() }
                ?: _uiState.value.deviceId.takeIf { it.isNotBlank() }
                ?: prefs.getOrCreateDeviceId()

            val result = supabase.consumeAccessCode(
                code = session.code,
                deviceId = deviceId
            )

            val consumed = result.getOrElse { error ->
                _uiState.update {
                    it.copy(
                        activationError = error.localizedMessage
                            ?: "تعذر تسجيل الخروج. تحقق من الإنترنت وحاول مجددًا."
                    )
                }
                return@launch
            }

            if (!consumed) {
                _uiState.update {
                    it.copy(
                        activationError =
                            "لم يتم تأكيد استهلاك الكود. الجلسة ما زالت محفوظة؛ حاول مجددًا."
                    )
                }
                return@launch
            }

            prefs.clearAccessCode()

            _uiState.update {
                it.copy(
                    activeSession = null,
                    codeInput = "",
                    activationError = null,
                    solverProgress = SolverProgress(),
                    solverLogs = emptyList(),
                )
            }
        }
    }

    // =========================================================================
    // SOLVER CONTROLS
    // =========================================================================

    fun selectCourseTarget(target: CourseTarget) {
        if (!_uiState.value.solverProgress.isRunning) {
            _uiState.update { it.copy(selectedCourse = target) }
        }
    }

    fun clearSolverLogs() {
        _uiState.update { it.copy(solverLogs = emptyList()) }
    }

    fun startSolver() {
        val state = _uiState.value
        val session = state.activeSession ?: return
        if (state.solverProgress.isRunning) return

        if (session.studentId.isBlank() || session.studentPassword.isBlank()) {
            addSolverLog("بيانات الطالب المرتبطة بهذا الكود غير مكتملة. تواصل مع المطور.", LogLevel.ERROR)
            return
        }

        if (session.isExhausted) {
            addSolverLog("تم استنفاد الحد الأقصى لاستخدامات هذا الكود (${session.usedCount}/${session.maxUses})", LogLevel.ERROR)
            return
        }

        solverJob?.cancel()
        timerJob?.cancel()

        val startTimeMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                solverProgress = SolverProgress(
                    isRunning = true,
                    currentCourse = state.selectedCourse.labelAr,
                    currentStep = "جاري التحقق من الكود والاتصال...",
                    completedUnits = 0,
                    totalUnits = 1,
                    solvedItemsCount = 0,
                    progressFraction = 0.02f,
                    elapsedSeconds = 0L,
                )
            )
        }

        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val elapsed = ((System.currentTimeMillis() - startTimeMs) / 1000L).coerceAtLeast(1L)
                _uiState.update { st ->
                    val solved = st.solverProgress.solvedItemsCount
                    val rate = if (elapsed > 0) (solved * 60.0) / elapsed else 0.0
                    st.copy(
                        solverProgress = st.solverProgress.copy(
                            elapsedSeconds = elapsed,
                            itemsPerMinute = rate,
                        )
                    )
                }
            }
        }

        solverJob = viewModelScope.launch(Dispatchers.IO) {
            // لا يتم خصم أي استخدام عند بدء الحل.
            val updatedSession = session

            addSolverLog(
                "تم التحقق من الجلسة — بدء التشغيل دون خصم استخدام",
                LogLevel.INFO,
            )

            val cfg = _uiState.value.appConfig
            val engine = QureoSpxEngine(
                proxyUrl = cfg.proxyUrl,
                useProxy = _uiState.value.useProxyRouting && cfg.proxyUrl.isNotBlank(),
            )
            activeEngine = engine

            try {
                engine.run(
                    studentId = updatedSession.studentId,
                    studentPassword = updatedSession.studentPassword,
                    target = state.selectedCourse,
                    callbacks = SolverCallbacks(
                        onLog = { msg, lvl -> addSolverLog(msg, lvl) },
                        onGradeDetected = { grade, name ->
                            _uiState.update { st ->
                                st.copy(
                                    solverProgress = st.solverProgress.copy(
                                        detectedGrade = grade.ifBlank { st.solverProgress.detectedGrade },
                                        studentDisplayName = name ?: st.solverProgress.studentDisplayName,
                                    )
                                )
                            }
                        },
                        onCourseChanged = { courseName ->
                            _uiState.update { st ->
                                st.copy(
                                    solverProgress = st.solverProgress.copy(
                                        currentCourse = courseName,
                                    )
                                )
                            }
                        },
                        onProgress = { completed, total, step, solvedInc ->
                            _uiState.update { st ->
                                val safeTotal = total.coerceAtLeast(1)
                                val frac = (completed.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
                                val newSolved = st.solverProgress.solvedItemsCount + solvedInc
                                val elapsed = st.solverProgress.elapsedSeconds.coerceAtLeast(1L)
                                st.copy(
                                    solverProgress = st.solverProgress.copy(
                                        completedUnits = completed,
                                        totalUnits = safeTotal,
                                        currentStep = step,
                                        solvedItemsCount = newSolved,
                                        progressFraction = frac,
                                        itemsPerMinute = (newSolved * 60.0) / elapsed,
                                    )
                                )
                            }
                        },
                    ),
                )
                stopSolverInternal(completed = true, finalStep = "اكتمل الحل بنجاح 100%")
            } catch (_: CancellationException) {
                stopSolverInternal(completed = false, finalStep = "تم إيقاف الحل بواسطة المستخدم")
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "حدث خطأ غير متوقع أثناء التشغيل"
                addSolverLog("خطأ: $msg", LogLevel.ERROR)
                stopSolverInternal(completed = false, finalStep = "توقف بسبب خطأ")
            } finally {
                activeEngine = null
            }
        }
    }

    fun stopSolver() {
        val wasRunning = _uiState.value.solverProgress.isRunning
        activeEngine?.cancelAllRequests()
        solverJob?.cancel()
        timerJob?.cancel()
        solverJob = null
        timerJob = null
        activeEngine = null

        if (wasRunning) {
            addSolverLog("تم إيقاف الحل فوراً وإلغاء الطلبات النشطة بأمان", LogLevel.WARN)
            _uiState.update { st ->
                st.copy(
                    solverProgress = st.solverProgress.copy(
                        isRunning = false,
                        currentStep = "تم الإيقاف الآمن",
                    )
                )
            }
        }
    }

    private fun stopSolverInternal(completed: Boolean, finalStep: String) {
        timerJob?.cancel()
        timerJob = null
        _uiState.update { st ->
            st.copy(
                solverProgress = st.solverProgress.copy(
                    isRunning = false,
                    currentStep = finalStep,
                    progressFraction = if (completed) 1f else st.solverProgress.progressFraction,
                )
            )
        }
    }

    private fun addSolverLog(message: String, level: LogLevel) {
        val entry = LogEntry(
            id = logIdCounter.getAndIncrement(),
            timestamp = timeFormat.format(Date()),
            message = message,
            level = level,
        )
        _uiState.update { st ->
            st.copy(
                solverLogs = (st.solverLogs + entry).takeLast(120),
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopSolver()
        syncPollJob?.cancel()
        supabase.stopRealtime()
    }
}
