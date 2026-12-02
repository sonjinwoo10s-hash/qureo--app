package com.example.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

sealed class CodeVerificationResult {
    data class Success(val record: AccessCodeRecord) : CodeVerificationResult()
    data class Failure(val message: String) : CodeVerificationResult()
}

class SupabaseRepository {

    companion object {
        const val SUPABASE_URL = "https://oagmpcytfstupyptdmsa.supabase.co"
        const val SUPABASE_ANON_KEY = "sb_publishable_yEmDAPk0NZmPi-ZJCDik4w_4EddybsH"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    private val _realtimeConnected = MutableStateFlow(false)
    val realtimeConnected: StateFlow<Boolean> = _realtimeConnected.asStateFlow()

    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private val refCounter = AtomicInteger(1)

    private fun baseRequestBuilder(path: String): Request.Builder {
        return Request.Builder()
            .url("$SUPABASE_URL/rest/v1/$path")
            .header("apikey", SUPABASE_ANON_KEY)
            .header("Authorization", "Bearer $SUPABASE_ANON_KEY")
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    // region app_config

    suspend fun fetchAppConfig(): Result<AppConfig> = withContext(Dispatchers.IO) {
        try {
            val req = baseRequestBuilder("app_config?id=eq.1&select=*").get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("فشل جلب إعدادات التطبيق (HTTP ${resp.code})")
                    )
                }
                val arr = JSONArray(body.ifBlank { "[]" })
                if (arr.length() == 0) {
                    return@withContext Result.success(AppConfig())
                }
                Result.success(parseAppConfig(arr.getJSONObject(0)))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateAppConfig(config: AppConfig): Result<AppConfig> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("id", 1)
                put("theme_color", config.themeColor.trim().ifBlank { "#00E5FF" })
                put("banner_text", config.bannerText.trim())
                put("maintenance_mode", config.maintenanceMode)
                put("proxy_url", config.proxyUrl.trim())
            }

            // Upsert row id=1 so it succeeds even if the table was empty
            val req = baseRequestBuilder("app_config?on_conflict=id")
                .header("Prefer", "resolution=merge-duplicates,return=representation")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    // Fallback to PATCH if POST upsert isn't permitted by RLS
                    val patchReq = baseRequestBuilder("app_config?id=eq.1")
                        .header("Prefer", "return=representation")
                        .patch(payload.toString().toRequestBody(JSON_MEDIA))
                        .build()
                    client.newCall(patchReq).execute().use { patchResp ->
                        val patchBody = patchResp.body?.string().orEmpty()
                        if (!patchResp.isSuccessful) {
                            return@withContext Result.failure(
                                IllegalStateException("تعذر حفظ الإعدادات (HTTP ${patchResp.code}): $patchBody")
                            )
                        }
                        val arr = JSONArray(patchBody.ifBlank { "[]" })
                        return@withContext Result.success(
                            if (arr.length() > 0) parseAppConfig(arr.getJSONObject(0)) else config
                        )
                    }
                }
                val arr = JSONArray(body.ifBlank { "[]" })
                Result.success(if (arr.length() > 0) parseAppConfig(arr.getJSONObject(0)) else config)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // endregion

    // region access_codes (User Flow)

    suspend fun verifyAndBindCode(rawCode: String, deviceId: String): CodeVerificationResult =
        withContext(Dispatchers.IO) {
            val code = rawCode.trim()
            if (code.isBlank()) {
                return@withContext CodeVerificationResult.Failure("يرجى إدخال كود التفعيل أولاً")
            }
            try {
                val req = baseRequestBuilder("access_codes?code=eq.${encode(code)}&select=*")
                    .get()
                    .build()

                val record = client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext CodeVerificationResult.Failure(
                            "تعذر الاتصال بالخادم للتحقق من الكود (HTTP ${resp.code})"
                        )
                    }
                    val arr = JSONArray(body.ifBlank { "[]" })
                    if (arr.length() == 0) {
                        return@withContext CodeVerificationResult.Failure("كود التفعيل غير صحيح أو غير مسجل")
                    }
                    parseAccessCode(arr.getJSONObject(0))
                }

                // Device binding check
                if (!record.deviceId.isNullOrBlank() && record.deviceId != deviceId) {
                    return@withContext CodeVerificationResult.Failure(
                        "هذا الكود مرتبط بجهاز آخر بالفعل. تواصل مع المطور لفك الارتباط."
                    )
                }

                // Usage check
                if (record.usedCount >= record.maxUses) {
                    return@withContext CodeVerificationResult.Failure(
                        "تم استنفاد الحد الأقصى لاستخدامات هذا الكود (${record.usedCount}/${record.maxUses})"
                    )
                }

                // Bind device_id if null/blank
                if (record.deviceId.isNullOrBlank()) {
                    val patchJson = JSONObject().apply { put("device_id", deviceId) }
                    val patchReq = baseRequestBuilder("access_codes?id=eq.${encode(record.id)}")
                        .header("Prefer", "return=representation")
                        .patch(patchJson.toString().toRequestBody(JSON_MEDIA))
                        .build()

                    client.newCall(patchReq).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            return@withContext CodeVerificationResult.Failure(
                                "فشل ربط الكود بهذا الجهاز (HTTP ${resp.code})"
                            )
                        }
                        val arr = JSONArray(body.ifBlank { "[]" })
                        val updated = if (arr.length() > 0) {
                            parseAccessCode(arr.getJSONObject(0))
                        } else {
                            record.copy(deviceId = deviceId)
                        }
                        return@withContext CodeVerificationResult.Success(updated)
                    }
                }

                CodeVerificationResult.Success(record)
            } catch (e: Exception) {
                CodeVerificationResult.Failure("خطأ في الاتصال: ${e.localizedMessage ?: "تحقق من الإنترنت"}")
            }
        }

    suspend fun refreshCodeRecord(code: String): Result<AccessCodeRecord?> = withContext(Dispatchers.IO) {
        try {
            val req = baseRequestBuilder("access_codes?code=eq.${encode(code.trim())}&select=*")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${resp.code}"))
                }
                val arr = JSONArray(body.ifBlank { "[]" })
                Result.success(if (arr.length() > 0) parseAccessCode(arr.getJSONObject(0)) else null)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun incrementUsedCount(record: AccessCodeRecord): Result<AccessCodeRecord> =
        withContext(Dispatchers.IO) {
            try {
                // Re-fetch latest count to prevent stale race
                val latest = refreshCodeRecord(record.code).getOrNull() ?: record
                if (latest.usedCount >= latest.maxUses) {
                    return@withContext Result.failure(
                        IllegalStateException("تم استنفاد جميع الاستخدامات المتاحة لهذا الكود")
                    )
                }
                val newCount = latest.usedCount + 1
                val patchJson = JSONObject().apply { put("used_count", newCount) }
                val req = baseRequestBuilder("access_codes?id=eq.${encode(latest.id)}")
                    .header("Prefer", "return=representation")
                    .patch(patchJson.toString().toRequestBody(JSON_MEDIA))
                    .build()

                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("تعذر تحديث عداد الاستخدام (HTTP ${resp.code})")
                        )
                    }
                    val arr = JSONArray(body.ifBlank { "[]" })
                    val updated = if (arr.length() > 0) {
                        parseAccessCode(arr.getJSONObject(0))
                    } else {
                        latest.copy(usedCount = newCount)
                    }
                    Result.success(updated)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    // endregion

    // region access_codes (Admin Command Center)

    suspend fun fetchAllCodes(): Result<List<AccessCodeRecord>> = withContext(Dispatchers.IO) {
        try {
            val req = baseRequestBuilder("access_codes?select=*&order=created_at.desc").get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    // Fallback in case created_at column doesn't exist
                    val fallbackReq = baseRequestBuilder("access_codes?select=*").get().build()
                    client.newCall(fallbackReq).execute().use { fbResp ->
                        val fbBody = fbResp.body?.string().orEmpty()
                        if (!fbResp.isSuccessful) {
                            return@withContext Result.failure(
                                IllegalStateException("تعذر جلب الأكواد (HTTP ${fbResp.code})")
                            )
                        }
                        return@withContext Result.success(parseAccessCodeList(fbBody))
                    }
                }
                Result.success(parseAccessCodeList(body))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createAccessCode(
        code: String,
        studentId: String,
        studentPassword: String,
        maxUses: Int,
    ): Result<AccessCodeRecord> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("code", code.trim())
                put("student_id", studentId.trim())
                put("student_password", studentPassword.trim())
                put("max_uses", maxUses.coerceAtLeast(1))
                put("used_count", 0)
                put("device_id", JSONObject.NULL)
            }
            val req = baseRequestBuilder("access_codes")
                .header("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val hint = if (resp.code == 409) "الكود موجود مسبقاً" else "HTTP ${resp.code}: $body"
                    return@withContext Result.failure(IllegalStateException("فشل إنشاء الكود ($hint)"))
                }
                val arr = JSONArray(body.ifBlank { "[]" })
                if (arr.length() > 0) {
                    Result.success(parseAccessCode(arr.getJSONObject(0)))
                } else {
                    Result.success(
                        AccessCodeRecord(
                            id = code.trim(),
                            code = code.trim(),
                            studentId = studentId.trim(),
                            studentPassword = studentPassword.trim(),
                            maxUses = maxUses,
                            usedCount = 0,
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateAccessCodeStudent(
        id: String,
        studentId: String,
        studentPassword: String,
        maxUses: Int,
        usedCount: Int,
    ): Result<AccessCodeRecord> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("student_id", studentId.trim())
                put("student_password", studentPassword.trim())
                put("max_uses", maxUses.coerceAtLeast(1))
                put("used_count", usedCount.coerceAtLeast(0))
            }
            val req = baseRequestBuilder("access_codes?id=eq.${encode(id)}")
                .header("Prefer", "return=representation")
                .patch(payload.toString().toRequestBody(JSON_MEDIA))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("تعذر تعديل بيانات الكود (HTTP ${resp.code})")
                    )
                }
                val arr = JSONArray(body.ifBlank { "[]" })
                if (arr.length() > 0) {
                    Result.success(parseAccessCode(arr.getJSONObject(0)))
                } else {
                    Result.failure(IllegalStateException("لم يتم العثور على الكود"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resetDeviceBinding(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply { put("device_id", JSONObject.NULL) }
            val req = baseRequestBuilder("access_codes?id=eq.${encode(id)}")
                .patch(payload.toString().toRequestBody(JSON_MEDIA))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("فشل فك ارتباط الجهاز (HTTP ${resp.code})")
                    )
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAccessCode(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val req = baseRequestBuilder("access_codes?id=eq.${encode(id)}")
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("فشل حذف الكود (HTTP ${resp.code})")
                    )
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // endregion

    // region Realtime WebSocket Subscription

    fun startRealtime(
        scope: CoroutineScope,
        onAppConfigChanged: (AppConfig) -> Unit,
        onAccessCodesChanged: () -> Unit,
        onLog: (String, LogLevel) -> Unit,
    ) {
        stopRealtime()
        val wsUrl = SUPABASE_URL.replace("https://", "wss://") +
            "/realtime/v1/websocket?apikey=${encode(SUPABASE_ANON_KEY)}&vsn=1.0.0"

        val request = Request.Builder().url(wsUrl).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                _realtimeConnected.value = true
                onLog("تم الاتصال بقناة Supabase Realtime بنجاح", LogLevel.SUCCESS)

                // Subscribe to postgres_changes on app_config and access_codes
                val joinMsg = JSONObject().apply {
                    put("topic", "realtime:public:qureo_eg")
                    put("event", "phx_join")
                    put(
                        "payload",
                        JSONObject().apply {
                            put(
                                "config",
                                JSONObject().apply {
                                    put(
                                        "postgres_changes",
                                        JSONArray().apply {
                                            put(
                                                JSONObject().apply {
                                                    put("event", "*")
                                                    put("schema", "public")
                                                    put("table", "app_config")
                                                }
                                            )
                                            put(
                                                JSONObject().apply {
                                                    put("event", "*")
                                                    put("schema", "public")
                                                    put("table", "access_codes")
                                                }
                                            )
                                        }
                                    )
                                }
                            )
                        }
                    )
                    put("ref", refCounter.getAndIncrement().toString())
                }
                ws.send(joinMsg.toString())

                heartbeatJob?.cancel()
                heartbeatJob = scope.launch(Dispatchers.IO) {
                    while (isActive) {
                        delay(25_000L)
                        val hb = JSONObject().apply {
                            put("topic", "phoenix")
                            put("event", "heartbeat")
                            put("payload", JSONObject())
                            put("ref", refCounter.getAndIncrement().toString())
                        }
                        ws.send(hb.toString())
                    }
                }
            }

            override fun onMessage(ws: WebSocket, text: String) {
                try {
                    val msg = JSONObject(text)
                    val event = msg.optString("event")
                    if (event == "postgres_changes") {
                        val payload = msg.optJSONObject("payload") ?: return
                        val data = payload.optJSONObject("data") ?: return
                        val table = data.optString("table")
                        if (table == "app_config") {
                            val record = data.optJSONObject("record")
                            if (record != null) {
                                onAppConfigChanged(parseAppConfig(record))
                                onLog("تحديث فوري لإعدادات التطبيق من Supabase", LogLevel.INFO)
                            }
                        } else if (table == "access_codes") {
                            onAccessCodesChanged()
                            onLog("تحديث فوري في جدول أكواد التفعيل", LogLevel.INFO)
                        }
                    }
                } catch (_: Exception) {
                    // Ignore malformed phoenix frames
                }
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                _realtimeConnected.value = false
                heartbeatJob?.cancel()
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                _realtimeConnected.value = false
                heartbeatJob?.cancel()
            }
        })
    }

    fun stopRealtime() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        webSocket?.close(1000, "closed")
        webSocket = null
        _realtimeConnected.value = false
    }

    // endregion

    // region JSON Parsers

    private fun parseAppConfig(obj: JSONObject): AppConfig {
        return AppConfig(
            id = obj.optInt("id", 1),
            themeColor = obj.optString("theme_color", "#00E5FF").ifBlank { "#00E5FF" },
            bannerText = if (obj.isNull("banner_text")) "" else obj.optString("banner_text", ""),
            maintenanceMode = obj.optBoolean("maintenance_mode", false),
            proxyUrl = if (obj.isNull("proxy_url")) "" else obj.optString("proxy_url", ""),
        )
    }

    private fun parseAccessCodeList(body: String): List<AccessCodeRecord> {
        val arr = JSONArray(body.ifBlank { "[]" })
        return buildList {
            for (i in 0 until arr.length()) {
                add(parseAccessCode(arr.getJSONObject(i)))
            }
        }
    }

    private fun parseAccessCode(obj: JSONObject): AccessCodeRecord {
        return AccessCodeRecord(
            id = obj.opt("id")?.toString() ?: obj.optString("code"),
            code = obj.optString("code", ""),
            studentId = obj.optString("student_id", ""),
            studentPassword = obj.optString("student_password", ""),
            maxUses = obj.optInt("max_uses", 1),
            usedCount = obj.optInt("used_count", 0),
            deviceId = if (obj.isNull("device_id")) null else obj.optString("device_id").takeIf { it.isNotBlank() },
            createdAt = if (obj.isNull("created_at")) null else obj.optString("created_at"),
        )
    }

    // endregion
}
