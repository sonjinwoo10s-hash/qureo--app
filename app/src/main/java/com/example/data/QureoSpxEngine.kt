package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class SolverCallbacks(
    val onLog: (String, LogLevel) -> Unit,
    val onGradeDetected: (String, String?) -> Unit,
    val onCourseChanged: (String) -> Unit,
    val onProgress: (completed: Int, total: Int, step: String, solvedIncrement: Int) -> Unit,
)

/**
 * Native Android Qureo & SPX Solver Engine.
 * Supports direct native OkHttp execution (no browser CORS limits) and optional
 * Cloudflare Worker proxy forwarding configured via app_config.proxy_url.
 */
class QureoSpxEngine(
    private val proxyUrl: String = DEFAULT_PROXY_URL,
    private val useProxy: Boolean = false,
) {
    companion object {
        const val DEFAULT_PROXY_URL = ""
        private const val QUREO_BASE = "https://me-tp.qureo.education/api/study"
        private const val QUREO_LOGIN = "https://me-portal.qureo.education/oauth2/password-login"
        private const val QUREO_USERINFO = "https://me-portal.qureo.education/oauth2/userinfo"
        private const val QUREO_TP_HOME = "https://me-tp.qureo.education/"

        private const val SPX_BASE = "https://egy.app.spx-learning-square.com/api/v1"
        private const val SPX_ORIGIN = "https://egy.app.spx-learning-square.com"

        private const val QUREO_UA =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val SPX_UA =
            "Mozilla/5.0 (X11; Linux x86_64; rv:131.0) Gecko/20100101 Firefox/131.0"

        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    private class MemoryCookieJar : CookieJar {
        private val store = ConcurrentHashMap<String, Cookie>()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            for (cookie in cookies) {
                val key = "${cookie.domain}|${cookie.path}|${cookie.name}"
                if (cookie.expiresAt < System.currentTimeMillis()) {
                    store.remove(key)
                } else {
                    store[key] = cookie
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            val valid = mutableListOf<Cookie>()
            val expiredKeys = mutableListOf<String>()
            for ((key, cookie) in store) {
                if (cookie.expiresAt < now) {
                    expiredKeys.add(key)
                } else if (cookie.matches(url)) {
                    valid.add(cookie)
                }
            }
            expiredKeys.forEach { store.remove(it) }
            return valid
        }

        fun setManualCookie(domain: String, name: String, value: String) {
            val cookie = Cookie.Builder()
                .name(name)
                .value(value)
                .domain(domain)
                .path("/")
                .build()
            store["$domain|/|$name"] = cookie
        }

        fun buildCookieHeaderFor(targetUrl: HttpUrl): String {
            return loadForRequest(targetUrl).joinToString("; ") { "${it.name}=${it.value}" }
        }

        fun ingestSetCookieHeaders(targetUrl: HttpUrl, setCookies: List<String>) {
            val parsed = setCookies.mapNotNull { Cookie.parse(targetUrl, it) }
            if (parsed.isNotEmpty()) {
                saveFromResponse(targetUrl, parsed)
            }
        }
    }

    private val qureoCookieJar = MemoryCookieJar()
    private val spxCookieJar = MemoryCookieJar()

    private val qureoClient = OkHttpClient.Builder()
        .cookieJar(qureoCookieJar)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val qureoNoRedirectClient = qureoClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val spxClient = OkHttpClient.Builder()
        .cookieJar(spxCookieJar)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private data class HttpResp(
        val code: Int,
        val body: String,
    )

    fun cancelAllRequests() {
        qureoClient.dispatcher.cancelAll()
        qureoNoRedirectClient.dispatcher.cancelAll()
        spxClient.dispatcher.cancelAll()
    }

    private suspend fun executeHttp(
        client: OkHttpClient,
        cookieJar: MemoryCookieJar,
        method: String,
        targetUrl: String,
        jsonBody: String? = null,
        headers: Map<String, String> = emptyMap(),
        followRedirects: Boolean = true,
    ): HttpResp {
        currentCoroutineContext().ensureActive()
        val effectiveProxy = proxyUrl.trim().takeIf { useProxy && it.startsWith("http") }

        val request = if (effectiveProxy != null) {
            val encodedTarget = URLEncoder.encode(targetUrl, "UTF-8")
            val sep = if (effectiveProxy.contains("?")) "&" else "?"
            val finalUrl = "$effectiveProxy${sep}url=$encodedTarget"
            val parsedTarget = targetUrl.toHttpUrlOrNull()
            val cookieStr = parsedTarget?.let { cookieJar.buildCookieHeaderFor(it) }.orEmpty()

            val builder = Request.Builder()
                .url(finalUrl)
                .header("X-Target-URL", targetUrl)
                .header("X-Proxy-Redirect", if (followRedirects) "follow" else "manual")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/plain, */*")

            if (cookieStr.isNotBlank()) builder.header("X-Proxy-Cookie", cookieStr)
            headers["Origin"]?.let { builder.header("X-Proxy-Origin", it) }
            headers["Referer"]?.let { builder.header("X-Proxy-Referer", it) }
            headers["Accept-Language"]?.let { builder.header("Accept-Language", it) }

            val body = jsonBody?.toRequestBody(JSON_MEDIA)
                ?: if (method == "POST" || method == "PUT") "".toRequestBody(JSON_MEDIA) else null
            builder.method(method, body).build()
        } else {
            val builder = Request.Builder().url(targetUrl)
            headers.forEach { (k, v) -> builder.header(k, v) }
            val body = jsonBody?.toRequestBody(JSON_MEDIA)
                ?: if (method == "POST" || method == "PUT") "".toRequestBody(JSON_MEDIA) else null
            builder.method(method, body).build()
        }

        val call = client.newCall(request)
        return try {
            call.execute().use { resp ->
                if (effectiveProxy != null) {
                    val rawCookies = resp.header("X-Proxy-Set-Cookie")
                    val parsedTarget = targetUrl.toHttpUrlOrNull()
                    if (!rawCookies.isNullOrBlank() && parsedTarget != null) {
                        runCatching {
                            val arr = JSONArray(rawCookies)
                            val list = (0 until arr.length()).map { arr.getString(it) }
                            cookieJar.ingestSetCookieHeaders(parsedTarget, list)
                        }
                    }
                }
                HttpResp(resp.code, resp.body?.string().orEmpty())
            }
        } catch (e: CancellationException) {
            call.cancel()
            throw e
        }
    }

    private fun safeJsonObject(raw: String): JSONObject? = runCatching {
        if (raw.trim().startsWith("{")) JSONObject(raw) else null
    }.getOrNull()

    private fun safeJsonArray(raw: String): JSONArray? = runCatching {
        if (raw.trim().startsWith("[")) JSONArray(raw) else null
    }.getOrNull()

    // =========================================================================
    // PUBLIC RUNNER
    // =========================================================================

    suspend fun run(
        studentId: String,
        studentPassword: String,
        target: CourseTarget,
        callbacks: SolverCallbacks,
    ) {
        val modeLabel = if (useProxy && proxyUrl.isNotBlank()) "Cloudflare Proxy" else "اتصال مباشر (Native)"
        callbacks.onLog("بدء محرك الحل عبر: $modeLabel", LogLevel.INFO)

        if (target == CourseTarget.FINANCIAL_LITERACY) {
            runSpxFinancialLiteracy(studentId, studentPassword, callbacks)
            return
        }

        // Login to Qureo
        callbacks.onCourseChanged("تسجيل الدخول إلى Qureo")
        callbacks.onProgress(0, 1, "جاري تسجيل الدخول...", 0)
        val qureoCourses = loginQureo(studentId, studentPassword, callbacks)
        val hasPython = qureoCourses.any {
            val txt = "${it.optString("course_code")} ${it.optString("content_id")}".lowercase()
            "python" in txt
        }
        val isGradeTwo = qureoCourses.size >= 2 || hasPython
        val gradeLabel = if (isGradeTwo) "الصف الثاني (Grade 2)" else "الصف الأول (Grade 1)"
        callbacks.onGradeDetected(gradeLabel, null)
        callbacks.onLog("تم الدخول بنجاح | $gradeLabel (${qureoCourses.size} مسار متاح)", LogLevel.SUCCESS)

        fun findCourse(keyword: String): JSONObject? {
            val kw = keyword.lowercase()
            return qureoCourses.firstOrNull { c ->
                val text = "${c.optString("course_code")} ${c.optString("content_id")}".lowercase()
                when (kw) {
                    "javascript" -> "javascript" in text || ("java" in text && "python" !in text)
                    "python" -> "python" in text
                    else -> false
                }
            }
        }

        when (target) {
            CourseTarget.JAVASCRIPT -> {
                val js = findCourse("javascript") ?: qureoCourses.firstOrNull()
                if (js == null) {
                    callbacks.onLog("لم يتم العثور على مسار JavaScript في هذا الحساب", LogLevel.WARN)
                } else {
                    runQureoCourse(js, "JavaScript", callbacks)
                }
            }

            CourseTarget.PYTHON -> {
                val py = findCourse("python")
                if (py == null) {
                    callbacks.onLog("مسار Python غير متاح لهذا الحساب (متاح للصف الثاني)", LogLevel.WARN)
                } else {
                    runQureoCourse(py, "Python", callbacks)
                }
            }

            CourseTarget.ALL -> {
                val js = findCourse("javascript") ?: if (!isGradeTwo) qureoCourses.firstOrNull() else null
                if (js != null) {
                    runQureoCourse(js, "JavaScript", callbacks)
                } else {
                    callbacks.onLog("لم يتم العثور على مسار JavaScript", LogLevel.WARN)
                }

                if (isGradeTwo) {
                    val py = findCourse("python")
                    if (py != null) {
                        runQureoCourse(py, "Python", callbacks)
                    } else {
                        callbacks.onLog("لم يتم العثور على مسار Python", LogLevel.WARN)
                    }
                    runSpxFinancialLiteracy(studentId, studentPassword, callbacks)
                }
            }

            CourseTarget.FINANCIAL_LITERACY -> Unit
        }

        callbacks.onLog("اكتملت جميع المهام المحددة بنجاح!", LogLevel.SUCCESS)
    }

    // =========================================================================
    // QUREO IMPLEMENTATION
    // =========================================================================

    private fun qureoHeaders(referer: String = "https://me-portal.qureo.education/login"): Map<String, String> = mapOf(
        "User-Agent" to QUREO_UA,
        "Content-Type" to "application/json",
        "Origin" to "https://me-portal.qureo.education",
        "Referer" to referer,
        "Accept-Language" to "en-US,en;q=0.9,ar;q=0.8",
    )

    private suspend fun loginQureo(
        studentId: String,
        password: String,
        callbacks: SolverCallbacks,
    ): List<JSONObject> {
        val payload = JSONObject().apply {
            put("student_id", studentId)
            put("password", password)
        }.toString()

        val loginResp = executeHttp(
            client = qureoNoRedirectClient,
            cookieJar = qureoCookieJar,
            method = "POST",
            targetUrl = QUREO_LOGIN,
            jsonBody = payload,
            headers = qureoHeaders(),
            followRedirects = false,
        )
        if (loginResp.code !in listOf(200, 302)) {
            throw IllegalStateException("فشل تسجيل الدخول إلى Qureo (HTTP ${loginResp.code})")
        }

        val infoResp = executeHttp(
            client = qureoClient,
            cookieJar = qureoCookieJar,
            method = "GET",
            targetUrl = QUREO_USERINFO,
            headers = qureoHeaders(),
        )
        val userInfo = safeJsonObject(infoResp.body)
            ?: throw IllegalStateException("تعذر قراءة بيانات الطالب من Qureo")

        if (userInfo.opt("id") == null || userInfo.isNull("id")) {
            throw IllegalStateException("بيانات الدخول غير صالحة أو الملف الشخصي غير مكتمل")
        }

        val displayName = userInfo.optString("name").ifBlank { userInfo.optString("display_name") }
        if (displayName.isNotBlank()) {
            callbacks.onGradeDetected("", displayName)
        }

        val rawArr = userInfo.optJSONArray("available_courses") ?: JSONArray()
        val all = (0 until rawArr.length()).mapNotNull { rawArr.optJSONObject(it) }
        val nonTrial = all.filter { c ->
            "trial" !in c.optString("course_code").lowercase() &&
                "trial" !in c.optString("content_id").lowercase()
        }
        return nonTrial.ifEmpty { all }
    }

    private suspend fun selectQureoCourse(contentId: String) {
        qureoCookieJar.setManualCookie("me-tp.qureo.education", "student_selected_content_id", contentId)
        executeHttp(
            client = qureoNoRedirectClient,
            cookieJar = qureoCookieJar,
            method = "GET",
            targetUrl = "$QUREO_TP_HOME?content_id=$contentId",
            headers = qureoHeaders(QUREO_TP_HOME),
            followRedirects = false,
        )
        executeHttp(
            client = qureoClient,
            cookieJar = qureoCookieJar,
            method = "GET",
            targetUrl = "$QUREO_BASE/students/me",
            headers = qureoHeaders(QUREO_TP_HOME),
        )
    }

    private suspend fun getQureoSectionId(contentId: String): Int? {
        val resp = executeHttp(
            client = qureoClient,
            cookieJar = qureoCookieJar,
            method = "GET",
            targetUrl = "$QUREO_BASE/courses/$contentId",
            headers = qureoHeaders(QUREO_TP_HOME),
        )
        val data = safeJsonObject(resp.body) ?: JSONObject()
        val basic = data.optJSONObject("basic_section")
        if (basic != null && !basic.isNull("id")) {
            return basic.optInt("id")
        }
        val sections = data.optJSONArray("sections")
        if (sections != null && sections.length() > 0) {
            val first = sections.optJSONObject(0)
            if (first != null && !first.isNull("id")) {
                return first.optInt("id")
            }
        }
        return if (contentId == "javascript_ar") 5 else null
    }

    private suspend fun getQureoTestResult(cid: Int, isReview: Boolean): JSONObject {
        val path = if (isReview) "review/result" else "test/result"
        val resp = executeHttp(
            client = qureoClient,
            cookieJar = qureoCookieJar,
            method = "GET",
            targetUrl = "$QUREO_BASE/students/chapters/$cid/$path",
            headers = qureoHeaders(QUREO_TP_HOME),
        )
        val data = safeJsonObject(resp.body) ?: return JSONObject()
        return data.optJSONObject("result") ?: data
    }

    private fun extractQureoAnswers(result: JSONObject): Map<Int, Pair<String, Any>> {
        val answers = mutableMapOf<Int, Pair<String, Any>>()
        val choiceResults = result.optJSONArray("choice_results") ?: JSONArray()
        for (i in 0 until choiceResults.length()) {
            val c = choiceResults.optJSONObject(i) ?: continue
            val qid = c.optInt("question_id", -1)
            if (qid < 0) continue
            val choices = c.optJSONArray("choices") ?: continue
            for (j in 0 until choices.length()) {
                val ch = choices.optJSONObject(j) ?: continue
                if (ch.optBoolean("correct", false)) {
                    val choiceObj = ch.optJSONObject("choice")
                    val choiceId = choiceObj?.opt("id")
                    if (choiceId != null) {
                        answers[qid] = "choice" to choiceId
                        break
                    }
                }
            }
        }
        val descResults = result.optJSONArray("description_results") ?: JSONArray()
        for (i in 0 until descResults.length()) {
            val d = descResults.optJSONObject(i) ?: continue
            val qid = d.optInt("question_id", -1)
            val modelAns = d.optString("model_answer")
            if (qid >= 0 && modelAns.isNotEmpty()) {
                answers[qid] = "desc" to modelAns
            }
        }
        return answers
    }

    private suspend fun solveTryTalk(talk: JSONObject, defaultLang: String) {
        val talkType = talk.optString("type", "try")
        val body = talk.optJSONObject("body") ?: return
        val codesArr = body.optJSONArray("codes") ?: return
        if (codesArr.length() == 0) return

        val codes = (0 until codesArr.length()).mapNotNull { codesArr.optJSONObject(it) }
        val code = codes.firstOrNull { it.optBoolean("editable", false) } ?: codes.firstOrNull() ?: return
        val editorType = body.optString("editor_type", "code")
        val lang = code.optString("lang").ifBlank { defaultLang }
        val talkId = talk.opt("id")?.toString() ?: return
        val url = "$QUREO_BASE/students/lecture-talks/$talkId"

        if (editorType == "demo") {
            val payload = JSONObject().put(
                "value",
                JSONObject().put(
                    "${talkType}_demo",
                    JSONObject().put("lang", lang).put("answer", code.optString("code", ""))
                )
            )
            executeHttp(qureoClient, qureoCookieJar, "PUT", url, payload.toString(), qureoHeaders(QUREO_TP_HOME))
            return
        }

        if (editorType == "part" || editorType == "line") {
            val placeholders = code.optJSONArray("placeholders") ?: return
            if (placeholders.length() == 0) return
            val partialArr = JSONArray()
            val valuesArr = JSONArray()
            for (i in 0 until placeholders.length()) {
                val p = placeholders.optJSONObject(i) ?: continue
                val modelAns = p.optString("model_answer", "")
                partialArr.put(
                    JSONObject().put("name", p.optString("name", "")).put("code", modelAns)
                )
                valuesArr.put(modelAns)
            }
            val payload = JSONObject().put(
                "value",
                JSONObject().put(
                    "${talkType}_partial",
                    JSONObject().put("lang", lang).put("answers", partialArr)
                )
            )
            val r = executeHttp(qureoClient, qureoCookieJar, "PUT", url, payload.toString(), qureoHeaders(QUREO_TP_HOME))
            if (r.code != 200) {
                val fallbackAnswer = JSONObject().put("parts", valuesArr).toString()
                val fallbackPayload = JSONObject().put(
                    "value",
                    JSONObject().put(
                        talkType,
                        JSONObject().put("lang", lang).put("answer", fallbackAnswer)
                    )
                )
                executeHttp(qureoClient, qureoCookieJar, "PUT", url, fallbackPayload.toString(), qureoHeaders(QUREO_TP_HOME))
            }
            return
        }

        val answer = code.optString("model_answer", "")
        if (answer.isNotEmpty()) {
            val payload = JSONObject().put(
                "value",
                JSONObject().put(
                    talkType,
                    JSONObject().put("lang", lang).put("answer", answer)
                )
            )
            executeHttp(qureoClient, qureoCookieJar, "PUT", url, payload.toString(), qureoHeaders(QUREO_TP_HOME))
        }
    }

    private suspend fun solveTalk(talk: JSONObject, defaultLang: String) {
        val ttype = talk.optString("type")
        val body = talk.optJSONObject("body") ?: JSONObject()
        val talkId = talk.opt("id")?.toString() ?: return
        val url = "$QUREO_BASE/students/lecture-talks/$talkId"

        when (ttype) {
            "choice_question", "choice_survey" -> {
                val choices = body.optJSONArray("choices")
                if (choices != null && choices.length() > 0) {
                    val firstVal = choices.optJSONObject(0)?.opt("value") ?: return
                    val payload = JSONObject().put(
                        "value",
                        JSONObject().put(ttype, JSONObject().put("value", firstVal))
                    )
                    executeHttp(qureoClient, qureoCookieJar, "PUT", url, payload.toString(), qureoHeaders(QUREO_TP_HOME))
                }
            }

            "puzzle" -> {
                val model = body.optJSONArray("model_answer") ?: run {
                    val cards = body.optJSONArray("cards") ?: JSONArray()
                    JSONArray().apply {
                        for (i in 0 until cards.length()) {
                            val card = cards.optJSONObject(i)
                            val cid = card?.optString("id").orEmpty()
                            if (cid.isNotEmpty()) put(cid)
                        }
                    }
                }
                if (model.length() > 0) {
                    val payload = JSONObject().put(
                        "value",
                        JSONObject().put("puzzle", JSONObject().put("answer", model))
                    )
                    executeHttp(qureoClient, qureoCookieJar, "PUT", url, payload.toString(), qureoHeaders(QUREO_TP_HOME))
                }
            }

            "try", "try_large" -> solveTryTalk(talk, defaultLang)
        }
    }

    private suspend fun solveLectures(lectures: List<JSONObject>, defaultLang: String) {
        for (lec in lectures) {
            currentCoroutineContext().ensureActive()
            val lid = lec.opt("id")?.toString() ?: continue
            executeHttp(
                qureoClient,
                qureoCookieJar,
                "PUT",
                "$QUREO_BASE/students/lectures/$lid",
                "{}",
                qureoHeaders(QUREO_TP_HOME),
            )
            val lecResp = executeHttp(
                qureoClient,
                qureoCookieJar,
                "GET",
                "$QUREO_BASE/lectures/$lid",
                null,
                qureoHeaders(QUREO_TP_HOME),
            )
            val lecData = safeJsonObject(lecResp.body) ?: JSONObject()
            val talks = lecData.optJSONArray("talks") ?: JSONArray()
            for (i in 0 until talks.length()) {
                currentCoroutineContext().ensureActive()
                talks.optJSONObject(i)?.let { solveTalk(it, defaultLang) }
            }
            executeHttp(
                qureoClient,
                qureoCookieJar,
                "PUT",
                "$QUREO_BASE/students/lectures/$lid/complete",
                "{}",
                qureoHeaders(QUREO_TP_HOME),
            )
            delay(50)
        }
    }

    private suspend fun answerQureoQuestion(qid: Int, typ: String, value: Any, isReview: Boolean) {
        val path = if (isReview) "review-questions" else "test-questions"
        if (typ == "choice") {
            val payload = JSONObject().put("choice_id", value).toString()
            executeHttp(
                qureoClient,
                qureoCookieJar,
                "PUT",
                "$QUREO_BASE/students/$path/$qid/answer/choice",
                payload,
                qureoHeaders(QUREO_TP_HOME),
            )
        } else {
            val payload = JSONObject().put("answer_code", value.toString()).toString()
            executeHttp(
                qureoClient,
                qureoCookieJar,
                "PUT",
                "$QUREO_BASE/students/$path/$qid/answer/description",
                payload,
                qureoHeaders(QUREO_TP_HOME),
            )
        }
    }

    private suspend fun fillDummyQureo(questions: List<JSONObject>, isReview: Boolean, defaultLang: String) {
        for (q in questions) {
            currentCoroutineContext().ensureActive()
            val qObj = q.optJSONObject("question") ?: continue
            val qid = qObj.optInt("id", -1)
            if (qid < 0) continue
            val choices = q.optJSONArray("choices")
            if (choices != null && choices.length() > 0) {
                val firstChoiceId = choices.optJSONObject(0)?.opt("id")
                if (firstChoiceId != null) {
                    answerQureoQuestion(qid, "choice", firstChoiceId, isReview)
                }
            } else if (!q.isNull("descriptions")) {
                val descs = q.optJSONArray("descriptions") ?: JSONArray()
                var lang = defaultLang
                for (i in 0 until descs.length()) {
                    val d = descs.optJSONObject(i) ?: continue
                    if (d.optBoolean("editable", false) || i == 0) {
                        val candidate = d.optString("lang")
                        if (candidate.isNotBlank()) lang = candidate
                        if (d.optBoolean("editable", false)) break
                    }
                }
                val dummy = if ("python" in lang.lowercase()) "print()" else "console.log();"
                answerQureoQuestion(qid, "desc", dummy, isReview)
            }
        }
    }

    private suspend fun submitQureoAnswers(
        questions: List<JSONObject>,
        answers: Map<Int, Pair<String, Any>>,
        isReview: Boolean,
    ) {
        for (q in questions) {
            currentCoroutineContext().ensureActive()
            val qObj = q.optJSONObject("question") ?: continue
            val qid = qObj.optInt("id", -1)
            val ans = answers[qid] ?: continue
            answerQureoQuestion(qid, ans.first, ans.second, isReview)
        }
    }

    private suspend fun solveQureoChapter(
        cid: Int,
        isReview: Boolean,
        defaultLang: String,
        updateStatus: (String) -> Unit,
    ): Boolean {
        val chResp = executeHttp(
            qureoClient,
            qureoCookieJar,
            "GET",
            "$QUREO_BASE/chapters/$cid",
            null,
            qureoHeaders(QUREO_TP_HOME),
        )
        val ch = safeJsonObject(chResp.body) ?: return false

        val lecturesArr = ch.optJSONArray("lectures") ?: JSONArray()
        val lectures = (0 until lecturesArr.length())
            .mapNotNull { lecturesArr.optJSONObject(it) }
            .sortedBy { it.optInt("seq", 0) }

        val total = ch.optJSONObject("chapter")?.optInt("question_count", 0) ?: 0
        val stateResp = executeHttp(
            qureoClient,
            qureoCookieJar,
            "GET",
            "$QUREO_BASE/students/chapters/$cid/test",
            null,
            qureoHeaders(QUREO_TP_HOME),
        )
        val state = safeJsonObject(stateResp.body) ?: JSONObject()
        var result = getQureoTestResult(cid, isReview)
        var correct = result.optInt("correct_count", 0)

        if (!state.optBoolean("work_in_process", false) &&
            state.optBoolean("visible_result", false) &&
            correct >= total
        ) {
            return false // Already completed
        }

        updateStatus("Ch $cid | المحاضرات")
        solveLectures(lectures, defaultLang)

        if (total == 0 || correct >= total) {
            return true
        }

        updateStatus("Ch $cid | بدء الاختبار")
        executeHttp(
            qureoClient,
            qureoCookieJar,
            "PUT",
            "$QUREO_BASE/students/chapters/$cid/test",
            "{}",
            qureoHeaders(QUREO_TP_HOME),
        )
        delay(300)

        var questions = safeJsonArray(
            executeHttp(
                qureoClient,
                qureoCookieJar,
                "GET",
                "$QUREO_BASE/chapters/$cid/test",
                null,
                qureoHeaders(QUREO_TP_HOME),
            ).body
        )?.let { arr -> (0 until arr.length()).mapNotNull { arr.optJSONObject(it) } }.orEmpty()

        if (questions.isEmpty()) return true

        var answers = extractQureoAnswers(result)
        if (answers.size < questions.size) {
            updateStatus("Ch $cid | استكشاف الإجابات")
            fillDummyQureo(questions, isReview, defaultLang)
            delay(1200)
            result = getQureoTestResult(cid, isReview)
            correct = result.optInt("correct_count", 0)
            answers = extractQureoAnswers(result)
            if (correct >= total) return true

            executeHttp(
                qureoClient,
                qureoCookieJar,
                "PUT",
                "$QUREO_BASE/students/chapters/$cid/test",
                "{}",
                qureoHeaders(QUREO_TP_HOME),
            )
            delay(500)
            questions = safeJsonArray(
                executeHttp(
                    qureoClient,
                    qureoCookieJar,
                    "GET",
                    "$QUREO_BASE/chapters/$cid/test",
                    null,
                    qureoHeaders(QUREO_TP_HOME),
                ).body
            )?.let { arr -> (0 until arr.length()).mapNotNull { arr.optJSONObject(it) } }.orEmpty()
            if (questions.isEmpty()) return true
        }

        updateStatus("Ch $cid | إرسال الحلول")
        submitQureoAnswers(questions, answers, isReview)
        delay(1200)

        result = getQureoTestResult(cid, isReview)
        correct = result.optInt("correct_count", 0)
        if (correct in 1 until total) {
            answers = extractQureoAnswers(result)
            if (answers.size >= total) {
                updateStatus("Ch $cid | إعادة التحقق")
                executeHttp(
                    qureoClient,
                    qureoCookieJar,
                    "PUT",
                    "$QUREO_BASE/students/chapters/$cid/test",
                    "{}",
                    qureoHeaders(QUREO_TP_HOME),
                )
                delay(500)
                questions = safeJsonArray(
                    executeHttp(
                        qureoClient,
                        qureoCookieJar,
                        "GET",
                        "$QUREO_BASE/chapters/$cid/test",
                        null,
                        qureoHeaders(QUREO_TP_HOME),
                    ).body
                )?.let { arr -> (0 until arr.length()).mapNotNull { arr.optJSONObject(it) } }.orEmpty()
                if (questions.isNotEmpty()) {
                    submitQureoAnswers(questions, answers, isReview)
                    delay(1200)
                }
            }
        }
        return true
    }

    private suspend fun runQureoCourse(
        course: JSONObject,
        label: String,
        callbacks: SolverCallbacks,
    ) {
        val contentId = course.optString("content_id")
        val defaultLang = if ("python" in contentId.lowercase()) "python" else "javascript"
        callbacks.onCourseChanged(label)
        callbacks.onLog("بدء مسار $label ($contentId)...", LogLevel.INFO)

        selectQureoCourse(contentId)
        val sectionId = getQureoSectionId(contentId)
        if (sectionId == null) {
            callbacks.onLog("تعذر العثور على القسم الأساسي لمسار $label", LogLevel.ERROR)
            return
        }

        val secResp = executeHttp(
            qureoClient,
            qureoCookieJar,
            "GET",
            "$QUREO_BASE/sections/$sectionId",
            null,
            qureoHeaders(QUREO_TP_HOME),
        )
        val chaptersArr = safeJsonObject(secResp.body)?.optJSONArray("chapters") ?: JSONArray()
        val chapters = (0 until chaptersArr.length())
            .mapNotNull { chaptersArr.optJSONObject(it) }
            .sortedBy { it.optInt("seq", 0) }

        if (chapters.isEmpty()) {
            callbacks.onLog("لا توجد فصول متاحة في مسار $label", LogLevel.WARN)
            return
        }

        callbacks.onLog("تم تحميل ${chapters.size} فصل في مسار $label", LogLevel.INFO)
        chapters.forEachIndexed { idx, ch ->
            currentCoroutineContext().ensureActive()
            val cid = ch.optInt("id")
            val isReview = ch.optString("test_type", "review") == "review"
            try {
                val solved = solveQureoChapter(cid, isReview, defaultLang) { st ->
                    callbacks.onProgress(idx, chapters.size, st, 0)
                }
                callbacks.onProgress(idx + 1, chapters.size, "تم إنهاء الفصل $cid", 1)
                if (solved) {
                    callbacks.onLog("[$label] اكتمل الفصل #$cid (${idx + 1}/${chapters.size})", LogLevel.SUCCESS)
                } else {
                    callbacks.onLog("[$label] الفصل #$cid مكتمل مسبقاً (${idx + 1}/${chapters.size})", LogLevel.INFO)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                callbacks.onProgress(idx + 1, chapters.size, "خطأ في الفصل $cid", 0)
                callbacks.onLog("[$label] خطأ في الفصل #$cid: ${e.localizedMessage?.take(60)}", LogLevel.ERROR)
            }
            delay(100)
        }
        callbacks.onLog("انتهى مسار $label بنجاح", LogLevel.SUCCESS)
    }

    // =========================================================================
    // SPX (FINANCIAL LITERACY) IMPLEMENTATION
    // =========================================================================

    private fun spxHeaders(referer: String = "$SPX_ORIGIN/login"): Map<String, String> = mapOf(
        "User-Agent" to SPX_UA,
        "Accept" to "application/json, text/plain, */*",
        "Content-Type" to "application/json",
        "Origin" to SPX_ORIGIN,
        "Referer" to referer,
        "Accept-Language" to "en-US,en;q=0.9,ar;q=0.8",
    )

    private suspend fun runSpxFinancialLiteracy(
        studentId: String,
        password: String,
        callbacks: SolverCallbacks,
    ) {
        callbacks.onCourseChanged("Financial Literacy")
        callbacks.onLog("جاري تسجيل الدخول إلى منصة Financial Literacy (SPX)...", LogLevel.INFO)

        val loginPayload = JSONObject().apply {
            put("login_id", studentId)
            put("password", password)
        }.toString()

        val loginResp = executeHttp(
            spxClient,
            spxCookieJar,
            "POST",
            "$SPX_BASE/auth/login",
            loginPayload,
            spxHeaders(),
        )
        val loginBody = safeJsonObject(loginResp.body) ?: JSONObject()
        if (loginResp.code != 200 || !loginBody.optBoolean("success", false)) {
            callbacks.onLog("فشل الدخول إلى SPX (HTTP ${loginResp.code})", LogLevel.ERROR)
            return
        }

        val meResp = executeHttp(spxClient, spxCookieJar, "GET", "$SPX_BASE/auth/me", null, spxHeaders())
        val meData = safeJsonObject(meResp.body)?.optJSONObject("data") ?: loginBody.optJSONObject("data")
        if (meData == null || meData.isNull("id")) {
            callbacks.onLog("ملف الطالب غير متاح على منصة SPX", LogLevel.ERROR)
            return
        }

        val subResp = executeHttp(spxClient, spxCookieJar, "GET", "$SPX_BASE/subjects", null, spxHeaders())
        val rawArr = safeJsonObject(subResp.body)?.optJSONArray("data") ?: JSONArray()
        val rawSubjects = (0 until rawArr.length()).mapNotNull { rawArr.optJSONObject(it) }
        val valid = rawSubjects.filter {
            it.optString("kind") != "game" && it.optInt("total_items", 0) > 0
        }.ifEmpty { rawSubjects.filter { it.optString("kind") != "game" } }

        if (valid.isEmpty()) {
            callbacks.onLog("لا توجد مواد Financial Literacy متاحة", LogLevel.WARN)
            return
        }

        for (sub in valid) {
            currentCoroutineContext().ensureActive()
            val sid = sub.optInt("id")
            val label = sub.optString("name").ifBlank { "Financial Literacy ($sid)" }
            val referer = "$SPX_ORIGIN/subjects/$sid/curriculum"
            callbacks.onCourseChanged(label)
            callbacks.onLog("بدء مادة $label...", LogLevel.INFO)

            executeHttp(spxClient, spxCookieJar, "POST", "$SPX_BASE/subjects/$sid/media-cookie", "{}", spxHeaders(referer))

            var safetyLoops = 0
            while (safetyLoops < 500) {
                currentCoroutineContext().ensureActive()
                safetyLoops++
                val curriculum = getSpxCurriculum(sid, referer)
                if (curriculum.isEmpty()) break

                val allItems = curriculum.flatMap { unit ->
                    val arr = unit.optJSONArray("items") ?: JSONArray()
                    (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
                }
                val doneCount = allItems.count { it.optBoolean("is_completed", false) }
                val totalCount = allItems.size.coerceAtLeast(1)
                callbacks.onProgress(doneCount, totalCount, "فحص منهج $label...", 0)

                var nextItem: JSONObject? = null
                var unitNum = 0
                for ((idx, unit) in curriculum.withIndex()) {
                    val itemsArr = unit.optJSONArray("items") ?: continue
                    for (j in 0 until itemsArr.length()) {
                        val item = itemsArr.optJSONObject(j) ?: continue
                        if (item.optBoolean("is_unlocked", false) && !item.optBoolean("is_completed", false)) {
                            nextItem = item
                            unitNum = unit.optInt("unit_order", idx + 1)
                            break
                        }
                    }
                    if (nextItem != null) break
                }

                if (nextItem == null) {
                    callbacks.onProgress(doneCount, totalCount, "اكتملت مادة $label", 0)
                    break
                }

                val itemId = nextItem.optInt("id")
                val itemType = nextItem.optString("item_type", "")
                callbacks.onProgress(doneCount, totalCount, "U$unitNum | $itemType #$itemId", 0)

                val ok = try {
                    when (itemType) {
                        "chapter" -> solveSpxChapter(sid, itemId, referer)
                        "review" -> completeSpxReview(itemId, referer)
                        "test" -> solveSpxTest(itemId, referer) { st ->
                            callbacks.onProgress(doneCount, totalCount, "U$unitNum | $st", 0)
                        }
                        else -> false
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    callbacks.onLog("[SPX] خطأ في $itemType #$itemId: ${e.localizedMessage?.take(50)}", LogLevel.WARN)
                    delay(1000)
                    continue
                }

                if (!ok) {
                    callbacks.onLog("[SPX] توقف عند $itemType #$itemId", LogLevel.WARN)
                    break
                }
                callbacks.onProgress(doneCount + 1, totalCount, "تم حل U$unitNum | $itemType #$itemId", 1)
                callbacks.onLog("[SPX] اكتمل $itemType #$itemId (الوحدة $unitNum)", LogLevel.SUCCESS)
                delay(100)
            }
        }
    }

    private suspend fun getSpxCurriculum(subjectId: Int, referer: String): List<JSONObject> {
        val resp = executeHttp(
            spxClient,
            spxCookieJar,
            "GET",
            "$SPX_BASE/subjects/$subjectId/curriculum",
            null,
            spxHeaders(referer),
        )
        val arr = safeJsonObject(resp.body)?.optJSONArray("data") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }

    private suspend fun solveSpxChapter(subjectId: Int, chapterId: Int, referer: String): Boolean {
        val r = executeHttp(
            spxClient,
            spxCookieJar,
            "GET",
            "$SPX_BASE/chapters/$chapterId/blocks",
            null,
            spxHeaders(referer),
        )
        if (r.code != 200) return false
        val data = safeJsonObject(r.body)?.optJSONObject("data") ?: return false
        val chapterInfo = data.optJSONObject("chapter") ?: JSONObject()
        if (chapterInfo.optBoolean("is_completed", false)) return true

        val cleared = mutableSetOf<Int>()
        val clearedArr = chapterInfo.optJSONArray("cleared_block_ids") ?: JSONArray()
        for (i in 0 until clearedArr.length()) cleared.add(clearedArr.optInt(i))

        val blocksArr = data.optJSONArray("blocks") ?: JSONArray()
        for (i in 0 until blocksArr.length()) {
            currentCoroutineContext().ensureActive()
            val block = blocksArr.optJSONObject(i) ?: continue
            val blockId = block.optInt("id", -1)
            if (block.optString("type") != "question" || blockId in cleared) continue

            val optionsArr = block.optJSONArray("options") ?: continue
            for (j in 0 until optionsArr.length()) {
                currentCoroutineContext().ensureActive()
                val opt = optionsArr.optJSONObject(j) ?: continue
                val payload = JSONObject().apply {
                    put("block_id", blockId)
                    put("selected_option_id", opt.opt("id"))
                    put("hint_used", 0)
                }.toString()
                val ansR = executeHttp(
                    spxClient,
                    spxCookieJar,
                    "POST",
                    "$SPX_BASE/chapters/$chapterId/answer",
                    payload,
                    spxHeaders(referer),
                )
                val ansData = safeJsonObject(ansR.body)?.optJSONObject("data")
                if (ansR.code == 200 && ansData?.optBoolean("is_correct", false) == true) {
                    break
                }
                delay(30)
            }
        }

        val compR = executeHttp(
            spxClient,
            spxCookieJar,
            "POST",
            "$SPX_BASE/chapters/$chapterId/complete",
            "{}",
            spxHeaders(referer),
        )
        val compOk = compR.code == 200 && (safeJsonObject(compR.body)?.optBoolean("success", false) == true)
        if (compOk) {
            executeHttp(
                spxClient,
                spxCookieJar,
                "POST",
                "$SPX_BASE/subjects/$subjectId/achievements/unlock",
                "{}",
                spxHeaders(referer),
            )
            return true
        }
        return false
    }

    private suspend fun completeSpxReview(reviewId: Int, referer: String): Boolean {
        executeHttp(spxClient, spxCookieJar, "GET", "$SPX_BASE/reviews/$reviewId/items", null, spxHeaders(referer))
        val r = executeHttp(spxClient, spxCookieJar, "POST", "$SPX_BASE/reviews/$reviewId/complete", "{}", spxHeaders(referer))
        return r.code == 200 && (safeJsonObject(r.body)?.optBoolean("success", false) == true)
    }

    private suspend fun solveSpxTest(
        testId: Int,
        referer: String,
        updateStatus: (String) -> Unit,
    ): Boolean {
        val knownCorrect = mutableMapOf<String, Any>()
        val triedWrong = mutableMapOf<String, MutableSet<String>>()
        var bestPassed = false

        for (rnd in 1..10) {
            currentCoroutineContext().ensureActive()
            val startR = executeHttp(spxClient, spxCookieJar, "POST", "$SPX_BASE/tests/$testId/start", "{}", spxHeaders(referer))
            if (startR.code != 200) return bestPassed

            val data = safeJsonObject(startR.body)?.optJSONObject("data") ?: return false
            val testQuestions = data.optJSONArray("test_questions") ?: return false
            val optionsDict = data.optJSONObject("options") ?: JSONObject()
            if (testQuestions.length() == 0) return false

            updateStatus("Test $testId | الجولة $rnd")
            val chosenMap = mutableMapOf<Int, Pair<String, Any>>()

            for (i in 0 until testQuestions.length()) {
                currentCoroutineContext().ensureActive()
                val tq = testQuestions.optJSONObject(i) ?: continue
                val tqId = tq.optInt("id")
                val qId = tq.opt("question_id")?.toString() ?: continue
                val optsArr = optionsDict.optJSONArray(qId) ?: continue
                if (optsArr.length() == 0) continue

                val selectedId: Any = knownCorrect[qId] ?: run {
                    val bad = triedWrong[qId] ?: emptySet()
                    var picked: Any? = null
                    for (j in 0 until optsArr.length()) {
                        val optId = optsArr.optJSONObject(j)?.opt("id") ?: continue
                        if (optId.toString() !in bad) {
                            picked = optId
                            break
                        }
                    }
                    picked ?: optsArr.optJSONObject(0)?.opt("id") ?: continue
                }

                chosenMap[tqId] = qId to selectedId
                val ansPayload = JSONObject().put("selected_option_id", selectedId).toString()
                executeHttp(
                    spxClient,
                    spxCookieJar,
                    "PUT",
                    "$SPX_BASE/tests/$testId/questions/$tqId/answer",
                    ansPayload,
                    spxHeaders(referer),
                )
            }

            val subR = executeHttp(spxClient, spxCookieJar, "POST", "$SPX_BASE/tests/$testId/submit", "{}", spxHeaders(referer))
            val subBody = safeJsonObject(subR.body) ?: JSONObject()
            if (subR.code != 200 || !subBody.optBoolean("success", false)) return bestPassed

            val subData = subBody.optJSONObject("data") ?: JSONObject()
            val respInfo = subData.optJSONObject("response") ?: JSONObject()
            val score = respInfo.optDouble("total_score", 0.0)
            if (respInfo.optBoolean("passed", false)) bestPassed = true

            val qResponses = subData.optJSONArray("question_responses") ?: JSONArray()
            for (i in 0 until qResponses.length()) {
                val qr = qResponses.optJSONObject(i) ?: continue
                val tqId = qr.optInt("test_question_id", -1)
                val chosen = chosenMap[tqId] ?: continue
                val (qId, optId) = chosen
                if (!qr.isNull("correct_option_id")) {
                    qr.opt("correct_option_id")?.let { knownCorrect[qId] = it }
                } else if (qr.optBoolean("is_correct", false)) {
                    knownCorrect[qId] = optId
                } else {
                    triedWrong.getOrPut(qId) { mutableSetOf() }.add(optId.toString())
                }
            }

            if (score >= 100.0) return true
            delay(300)
        }
        return bestPassed
    }
}
