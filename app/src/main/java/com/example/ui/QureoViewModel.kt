package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccessCodeRecord
import com.example.data.AppConfig
import com.example.data.AppScreen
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
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

data class QureoUiState(
    val currentScreen: AppScreen = AppScreen.USER,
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

    // Admin State
    val adminCodes: List<AccessCodeRecord> = emptyList(),
    val isAdminLoading: Boolean = false,
    val adminMessage: String? = null,
    val adminError: String? = null,
    val systemLogs: List<LogEntry> = emptyList(),
)

class QureoViewModel(application: Application) : AndroidViewModel(application) {

    private val supabase = SupabaseRepository()
    private val prefs = LocalPrefsRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(QureoUiState())
    val uiState: StateFlow<QureoUiState> = _uiState.asStateFlow()

    private val logIdCounter = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val secureRandom = SecureRandom()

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
            addSystemLog("تم تهيئة معرف الجهاز: ${deviceId.take(8)}...", LogLevel.INFO)

            // Fetch initial remote config
            supabase.fetchAppConfig()
                .onSuccess { cfg ->
                    _uiState.update { it.copy(appConfig = cfg, isConfigLoading = false) }
                    addSystemLog("تمت مزامنة إعدادات app_config من Supabase", LogLevel.SUCCESS)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isConfigLoading = false) }
                    addSystemLog("تعذر جلب الإعدادات الأولية: ${err.localizedMessage}", LogLevel.WARN)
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
                    if (_uiState.value.currentScreen == AppScreen.ADMIN) {
                        refreshAdminCodes(silent = true)
                    }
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
                onLog = { msg, level -> addSystemLog(msg, level) },
            )

            // Fallback polling every 12 seconds so app_config always syncs even if Realtime publication is off
            syncPollJob?.cancel()
            syncPollJob = launch(Dispatchers.IO) {
                while (isActive) {
                    delay(12_000L)
                    supabase.fetchAppConfig().onSuccess { cfg ->
                        if (cfg != _uiState.value.appConfig) {
                            _uiState.update { it.copy(appConfig = cfg) }
                            addSystemLog("تم تحديث إعدادات المنصة عن بُعد", LogLevel.INFO)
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
    // NAVIGATION
    // =========================================================================

    fun openAdminPanel() {
        _uiState.update { it.copy(currentScreen = AppScreen.ADMIN, adminError = null, adminMessage = null) }
        refreshAdminCodes()
    }

    fun closeAdminPanel() {
        _uiState.update { it.copy(currentScreen = AppScreen.USER) }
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
                    addSystemLog("تفعيل ناجح للكود ${res.record.code} على الجهاز ${deviceId.take(8)}", LogLevel.SUCCESS)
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
                    addSystemLog("رفض تفعيل الكود $trimmed: ${res.message}", LogLevel.WARN)
                }
            }
        }
    }

    fun logoutSession() {
        stopSolver()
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
            // Re-validate & increment usage count in Supabase
            val incRes = supabase.incrementUsedCount(session)
            val updatedSession = incRes.getOrElse { err ->
                addSolverLog(err.localizedMessage ?: "تعذر بدء الجلسة", LogLevel.ERROR)
                stopSolverInternal(completed = false, finalStep = "فشل التحقق من رصيد الكود")
                return@launch
            }
            _uiState.update { it.copy(activeSession = updatedSession) }
            addSolverLog(
                "تم خصم استخدام واحد (${updatedSession.usedCount}/${updatedSession.maxUses}) — بدء التشغيل...",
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

    // =========================================================================
    // ADMIN COMMAND CENTER
    // =========================================================================

    fun generateRandomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val suffix = (1..6).map { alphabet[secureRandom.nextInt(alphabet.length)] }.joinToString("")
        return "QUR-$suffix"
    }

    fun clearAdminFeedback() {
        _uiState.update { it.copy(adminMessage = null, adminError = null) }
    }

    fun refreshAdminCodes(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _uiState.update { it.copy(isAdminLoading = true, adminError = null) }
            supabase.fetchAllCodes()
                .onSuccess { list ->
                    _uiState.update { it.copy(adminCodes = list, isAdminLoading = false) }
                    if (!silent) addSystemLog("تم تحديث قائمة الأكواد (${list.size} كود)", LogLevel.INFO)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAdminLoading = false,
                            adminError = err.localizedMessage ?: "تعذر تحميل الأكواد",
                        )
                    }
                    addSystemLog("فشل تحميل الأكواد: ${err.localizedMessage}", LogLevel.ERROR)
                }
        }
    }

    fun createAccessCode(
        code: String,
        studentId: String,
        studentPassword: String,
        maxUses: Int,
        onSuccess: () -> Unit = {},
    ) {
        if (code.isBlank() || studentId.isBlank() || studentPassword.isBlank()) {
            _uiState.update { it.copy(adminError = "يرجى تعبئة الكود ومعرف الطالب وكلمة المرور") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminLoading = true, adminError = null, adminMessage = null) }
            supabase.createAccessCode(code, studentId, studentPassword, maxUses)
                .onSuccess { created ->
                    _uiState.update {
                        it.copy(
                            isAdminLoading = false,
                            adminCodes = listOf(created) + it.adminCodes.filterNot { c -> c.id == created.id },
                            adminMessage = "تم إنشاء الكود ${created.code} بنجاح",
                        )
                    }
                    addSystemLog("إنشاء كود جديد: ${created.code} (الحد: ${created.maxUses})", LogLevel.SUCCESS)
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAdminLoading = false,
                            adminError = err.localizedMessage ?: "فشل إنشاء الكود",
                        )
                    }
                    addSystemLog("فشل إنشاء كود: ${err.localizedMessage}", LogLevel.ERROR)
                }
        }
    }

    fun updateAccessCodeStudent(
        id: String,
        studentId: String,
        studentPassword: String,
        maxUses: Int,
        usedCount: Int,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminLoading = true, adminError = null, adminMessage = null) }
            supabase.updateAccessCodeStudent(id, studentId, studentPassword, maxUses, usedCount)
                .onSuccess { updated ->
                    _uiState.update { st ->
                        st.copy(
                            isAdminLoading = false,
                            adminCodes = st.adminCodes.map { if (it.id == updated.id) updated else it },
                            activeSession = if (st.activeSession?.id == updated.id) updated else st.activeSession,
                            adminMessage = "تم تحديث بيانات الطالب للكود ${updated.code}",
                        )
                    }
                    addSystemLog("تعديل بيانات الطالب للكود ${updated.code}", LogLevel.SUCCESS)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAdminLoading = false,
                            adminError = err.localizedMessage ?: "فشل التعديل",
                        )
                    }
                }
        }
    }

    fun resetDeviceForCode(record: AccessCodeRecord) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminLoading = true, adminError = null, adminMessage = null) }
            supabase.resetDeviceBinding(record.id)
                .onSuccess {
                    _uiState.update { st ->
                        st.copy(
                            isAdminLoading = false,
                            adminCodes = st.adminCodes.map {
                                if (it.id == record.id) it.copy(deviceId = null) else it
                            },
                            adminMessage = "تم فك ارتباط الجهاز عن الكود ${record.code}",
                        )
                    }
                    addSystemLog("فك ارتباط الجهاز عن الكود ${record.code}", LogLevel.WARN)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAdminLoading = false,
                            adminError = err.localizedMessage ?: "تعذر فك ارتباط الجهاز",
                        )
                    }
                }
        }
    }

    fun deleteAccessCode(record: AccessCodeRecord) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminLoading = true, adminError = null, adminMessage = null) }
            supabase.deleteAccessCode(record.id)
                .onSuccess {
                    _uiState.update { st ->
                        st.copy(
                            isAdminLoading = false,
                            adminCodes = st.adminCodes.filterNot { it.id == record.id },
                            activeSession = if (st.activeSession?.id == record.id) null else st.activeSession,
                            adminMessage = "تم حذف الكود ${record.code} نهائياً",
                        )
                    }
                    addSystemLog("حذف الكود ${record.code}", LogLevel.WARN)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAdminLoading = false,
                            adminError = err.localizedMessage ?: "فشل حذف الكود",
                        )
                    }
                }
        }
    }

    fun toggleMaintenanceInstant(enabled: Boolean) {
        val updatedCfg = _uiState.value.appConfig.copy(maintenanceMode = enabled)
        saveRemoteAppConfig(updatedCfg, _uiState.value.useProxyRouting)
    }

    fun saveRemoteAppConfig(config: AppConfig, useProxyRouting: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminLoading = true, adminError = null, adminMessage = null) }
            prefs.setUseProxyRouting(useProxyRouting)
            supabase.updateAppConfig(config)
                .onSuccess { saved ->
                    _uiState.update {
                        it.copy(
                            isAdminLoading = false,
                            appConfig = saved,
                            useProxyRouting = useProxyRouting,
                            adminMessage = "تم حفظ ومزامنة إعدادات المنصة بنجاح",
                        )
                    }
                    addSystemLog(
                        "تم تحديث app_config | الصيانة=${saved.maintenanceMode} | اللون=${saved.themeColor}",
                        LogLevel.SUCCESS,
                    )
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAdminLoading = false,
                            adminError = err.localizedMessage ?: "تعذر حفظ الإعدادات",
                        )
                    }
                    addSystemLog("فشل حفظ app_config: ${err.localizedMessage}", LogLevel.ERROR)
                }
        }
    }

    // =========================================================================
    // LOGGING HELPERS
    // =========================================================================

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
                systemLogs = (st.systemLogs + entry).takeLast(150),
            )
        }
    }

    private fun addSystemLog(message: String, level: LogLevel) {
        val entry = LogEntry(
            id = logIdCounter.getAndIncrement(),
            timestamp = timeFormat.format(Date()),
            message = message,
            level = level,
        )
        _uiState.update { st ->
            st.copy(systemLogs = (st.systemLogs + entry).takeLast(150))
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopSolver()
        syncPollJob?.cancel()
        supabase.stopRealtime()
    }
}
