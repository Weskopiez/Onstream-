package com.yourpackage.providers

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.yourpackage.core.preferences.UserPreferences
import com.yourpackage.network.BrowserFetchHelper
import com.yourpackage.network.NetworkClient
import com.yourpackage.network.StreamingUnityApi
import com.yourpackage.network.StreamingUnityAuthResult
import com.yourpackage.network.StreamingUnityConfig
import com.yourpackage.network.StreamingUnityConfigDto
import com.yourpackage.network.StreamingUnityFeedConfigDto
import com.yourpackage.network.StreamingUnityLoginRequest
import com.yourpackage.network.StreamingUnityQrSession
import com.yourpackage.network.StreamingUnityTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import java.io.IOException
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Client for StreamingUnity's Laravel TV companion JSON API (`GET /api/tv/config` and
 * authenticated `/api/tv/...` routes), reusing [NetworkClient.okHttpClient] and its shared
 * CookieJar + system-first DNS + WebView 403 challenge recovery.
 */
class StreamingUnityTvApiClient {

    private val apiCache = ConcurrentHashMap<String, StreamingUnityApi>()

    @Volatile
    private var lastConfig: StreamingUnityConfig? = null

    fun getCachedConfig(): StreamingUnityConfig? = lastConfig

    private fun apiFor(domain: String): StreamingUnityApi {
        val cleanDomain = UserPreferences.normalizeDomain(domain)
        return apiCache.getOrPut(cleanDomain) {
            NetworkClient.createRetrofit("https://$cleanDomain/").create(StreamingUnityApi::class.java)
        }
    }

    suspend fun fetchConfig(
        preferredDomain: String = UserPreferences.streamingcommunityDomain,
        acceptLanguage: String? = null
    ): Result<StreamingUnityConfig> = withContext(Dispatchers.IO) {
        val candidates = UserPreferences.allCandidateDomains(preferredFirst = preferredDomain)
        var lastError: Throwable? = null

        for (domain in candidates) {
            val attempt = runCatching {
                val cleanDomain = UserPreferences.normalizeDomain(domain)
                val baseUrl = "https://$cleanDomain"
                val api = apiFor(cleanDomain)
                val response = api.getConfig(acceptLanguage = acceptLanguage)

                if (response.isSuccessful) {
                    val body = response.body()
                        ?: throw IOException("Empty /api/tv/config response from $cleanDomain")
                    val config = mapDtoToConfig(cleanDomain, body)
                    lastConfig = config
                    return@runCatching config
                }

                if (response.code() == 403) {
                    val configUrl = "$baseUrl/api/tv/config"
                    val browserRes = BrowserFetchHelper.solveAndFetchResource(
                        targetUrl = configUrl,
                        warmupUrl = "$baseUrl/",
                        referer = "$baseUrl/",
                        fetchInsideBrowser = true,
                        timeoutMs = 11_000L
                    )
                    val retryResp = runCatching { api.getConfig(acceptLanguage = acceptLanguage) }.getOrNull()
                    if (retryResp != null && retryResp.isSuccessful) {
                        retryResp.body()?.let { dto ->
                            val config = mapDtoToConfig(cleanDomain, dto)
                            lastConfig = config
                            return@runCatching config
                        }
                    }
                    val rawJson = browserRes?.body?.trim().orEmpty()
                    if (rawJson.startsWith("{")) {
                        val dto = NetworkClient.gson.fromJson(rawJson, StreamingUnityConfigDto::class.java)
                        val config = mapDtoToConfig(cleanDomain, dto)
                        lastConfig = config
                        return@runCatching config
                    }
                }

                throw IOException("HTTP ${response.code()} from $cleanDomain/api/tv/config")
            }

            if (attempt.isSuccess) {
                return@withContext attempt
            }
            lastError = attempt.exceptionOrNull()
        }

        Result.failure(
            lastError ?: IOException("Unable to load /api/tv/config from StreamingUnity")
        )
    }

    suspend fun loginWithCredentials(
        domain: String,
        email: String,
        password: String
    ): Result<StreamingUnityAuthResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanDomain = UserPreferences.normalizeDomain(domain)
            val cleanEmail = email.trim()
            require(cleanEmail.isNotBlank()) { "Enter your email address." }
            require(password.isNotBlank()) { "Enter your password." }

            val baseUrl = "https://$cleanDomain"
            val api = apiFor(cleanDomain)
            val xsrfToken = primeCsrfAndReadXsrfToken(api, baseUrl)
            val reqBody = StreamingUnityLoginRequest(email = cleanEmail, password = password)

            val tvResp = api.loginTv(body = reqBody, xsrfToken = xsrfToken)
            val activeResp = if (tvResp.code() == 404 || tvResp.code() == 405) {
                api.loginWeb(body = reqBody, xsrfToken = xsrfToken)
            } else {
                tvResp
            }

            val rawBody = if (activeResp.isSuccessful) {
                activeResp.body()?.string().orEmpty()
            } else {
                activeResp.errorBody()?.string().orEmpty()
            }

            if (!activeResp.isSuccessful) {
                val parsedErr = extractMessage(rawBody)
                throw IOException(
                    when (activeResp.code()) {
                        401, 422 -> parsedErr ?: "Invalid credentials (HTTP ${activeResp.code()})"
                        403 -> parsedErr ?: "Blocked or CSRF rejected (HTTP 403)"
                        419 -> "Session expired (HTTP 419). Try again."
                        else -> parsedErr ?: "Login failed (HTTP ${activeResp.code()})"
                    }
                )
            }

            val userLabel = extractUserLabel(rawBody) ?: cleanEmail
            StreamingUnityAuthResult(
                authenticated = true,
                userLabel = userLabel,
                message = "Signed in as $userLabel"
            )
        }
    }

    suspend fun startQrLogin(domain: String): Result<StreamingUnityQrSession> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanDomain = UserPreferences.normalizeDomain(domain)
            val baseUrl = "https://$cleanDomain"
            val api = apiFor(cleanDomain)
            val xsrfToken = primeCsrfAndReadXsrfToken(api, baseUrl)

            val resp = api.startQrLogin(xsrfToken = xsrfToken)
            val raw = if (resp.isSuccessful) resp.body()?.string().orEmpty() else resp.errorBody()?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException(extractMessage(raw) ?: "QR login unavailable (HTTP ${resp.code()})")
            }

            val json = runCatching { JSONObject(raw) }.getOrNull()
                ?: throw IOException("Unexpected QR login response from $cleanDomain")
            val code = json.optString("code")
                .ifBlank { json.optString("user_code") }
                .ifBlank { json.optString("token") }
            if (code.isBlank()) {
                throw IOException("QR login response missing pairing code")
            }
            val verificationUrl = json.optString("url")
                .ifBlank { json.optString("verification_url") }
                .ifBlank { json.optString("verify_url") }
                .takeIf { it.isNotBlank() }
            val expires = json.optInt("expires_in", -1).takeIf { it > 0 }
            StreamingUnityQrSession(
                code = code,
                verificationUrl = verificationUrl,
                expiresInSeconds = expires
            )
        }
    }

    suspend fun checkQrLoginStatus(
        domain: String,
        code: String
    ): Result<StreamingUnityAuthResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanDomain = UserPreferences.normalizeDomain(domain)
            val api = apiFor(cleanDomain)
            val resp = api.checkQrStatus(code = code.trim())
            val raw = if (resp.isSuccessful) resp.body()?.string().orEmpty() else resp.errorBody()?.string().orEmpty()
            if (!resp.isSuccessful) {
                if (resp.code() == 401 || resp.code() == 428) {
                    return@runCatching StreamingUnityAuthResult(
                        authenticated = false,
                        message = "Waiting for QR approval…"
                    )
                }
                throw IOException(extractMessage(raw) ?: "QR status error (HTTP ${resp.code()})")
            }
            val json = runCatching { JSONObject(raw) }.getOrNull()
            val status = json?.optString("status")?.lowercase().orEmpty()
            val approved = json?.optBoolean("authenticated", false) == true ||
                status == "approved" ||
                status == "authenticated" ||
                status == "completed" ||
                status == "ok"
            if (approved) {
                val userLabel = extractUserLabel(raw) ?: "StreamingUnity Account"
                StreamingUnityAuthResult(
                    authenticated = true,
                    userLabel = userLabel,
                    message = "Signed in as $userLabel"
                )
            } else {
                StreamingUnityAuthResult(
                    authenticated = false,
                    message = json?.optString("message")?.takeIf { it.isNotBlank() }
                        ?: "Waiting for QR approval…"
                )
            }
        }
    }

    suspend fun logout(domain: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanDomain = UserPreferences.normalizeDomain(domain)
            val baseUrl = "https://$cleanDomain"
            val api = apiFor(cleanDomain)
            val xsrfToken = readXsrfCookie(baseUrl)
            api.logout(xsrfToken = xsrfToken)
            Unit
        }
    }

    suspend fun browse(
        domain: String,
        section: String? = null,
        page: Int = 1,
        filters: Map<String, String> = emptyMap(),
        acceptLanguage: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val api = apiFor(domain)
            val resp = api.browse(section = section, page = page, filters = filters, acceptLanguage = acceptLanguage)
            readAuthenticatedJson(resp.code(), resp.isSuccessful, resp.body()?.string(), resp.errorBody()?.string(), "api/tv/browse")
        }
    }

    suspend fun search(
        domain: String,
        query: String,
        page: Int = 1,
        acceptLanguage: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val api = apiFor(domain)
            val resp = api.search(query = query, page = page, acceptLanguage = acceptLanguage)
            readAuthenticatedJson(resp.code(), resp.isSuccessful, resp.body()?.string(), resp.errorBody()?.string(), "api/tv/search")
        }
    }

    suspend fun getTitle(
        domain: String,
        id: String,
        acceptLanguage: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val api = apiFor(domain)
            val resp = api.getTitle(id = id, acceptLanguage = acceptLanguage)
            readAuthenticatedJson(resp.code(), resp.isSuccessful, resp.body()?.string(), resp.errorBody()?.string(), "api/tv/title/$id")
        }
    }

    private fun readAuthenticatedJson(
        code: Int,
        successful: Boolean,
        body: String?,
        errorBody: String?,
        endpoint: String
    ): String {
        if (successful) {
            return body.orEmpty()
        }
        if (code == 401) {
            throw IOException("Authentication required for /$endpoint (HTTP 401). Sign in first.")
        }
        throw IOException("HTTP $code from /$endpoint${extractMessage(errorBody)?.let { ": $it" }.orEmpty()}")
    }

    private suspend fun primeCsrfAndReadXsrfToken(api: StreamingUnityApi, baseUrl: String): String? {
        runCatching {
            api.getRawUrl(url = "$baseUrl/sanctum/csrf-cookie", referer = "$baseUrl/")
        }
        return readXsrfCookie(baseUrl)
    }

    private fun readXsrfCookie(baseUrl: String): String? {
        val httpUrl = baseUrl.toHttpUrlOrNull() ?: return null
        val cookie = NetworkClient.cookieJar.loadForRequest(httpUrl)
            .firstOrNull { it.name.equals("XSRF-TOKEN", ignoreCase = true) }
            ?: return null
        return runCatching { URLDecoder.decode(cookie.value, "UTF-8") }.getOrDefault(cookie.value)
    }

    private fun extractMessage(rawBody: String?): String? {
        if (rawBody.isNullOrBlank()) return null
        val json = runCatching { JSONObject(rawBody) }.getOrNull() ?: return null
        return json.optString("message").takeIf { it.isNotBlank() }
            ?: json.optString("error").takeIf { it.isNotBlank() }
    }

    private fun extractUserLabel(rawBody: String?): String? {
        if (rawBody.isNullOrBlank()) return null
        val json = runCatching { JSONObject(rawBody) }.getOrNull() ?: return null
        val userObj = json.optJSONObject("user") ?: json.optJSONObject("data")?.optJSONObject("user")
        return userObj?.optString("name")?.takeIf { it.isNotBlank() }
            ?: userObj?.optString("email")?.takeIf { it.isNotBlank() }
            ?: json.optString("email").takeIf { it.isNotBlank() }
    }

    private fun mapDtoToConfig(domain: String, dto: StreamingUnityConfigDto): StreamingUnityConfig {
        return StreamingUnityConfig(
            domain = domain,
            sections = dto.sections.filter { it.id.isNotBlank() || it.label.isNotBlank() },
            categories = parseCategories(dto.categories),
            loginModes = dto.loginModes.filter { it.isNotBlank() }.distinct(),
            labels = parseFlatStringMap(dto.labels),
            theme = parseTheme(dto.theme),
            minVersionCode = dto.version?.minCode ?: 0,
            feed = dto.feed ?: StreamingUnityFeedConfigDto(),
            locale = dto.locale.ifBlank { "en-US" },
            locales = dto.locales
        )
    }

    private fun parseCategories(obj: JsonObject?): Map<String, Map<String, String>> {
        if (obj == null) return emptyMap()
        val result = linkedMapOf<String, Map<String, String>>()
        for ((catKey, element) in obj.entrySet()) {
            val entries = linkedMapOf<String, String>()
            when {
                element.isJsonObject -> {
                    for ((k, v) in element.asJsonObject.entrySet()) {
                        val valueStr = jsonElementToDisplayString(v)
                        if (k.isNotBlank() && valueStr.isNotBlank()) {
                            entries[k] = valueStr
                        }
                    }
                }
                element.isJsonArray -> {
                    element.asJsonArray.forEachIndexed { idx, item ->
                        if (item.isJsonObject) {
                            val itemObj = item.asJsonObject
                            val key = listOf("id", "value", "slug", "code", "key")
                                .firstNotNullOfOrNull { itemObj.get(it)?.takeIf { el -> el.isJsonPrimitive }?.asString }
                                ?: idx.toString()
                            val label = listOf("label", "name", "title", "value")
                                .firstNotNullOfOrNull { itemObj.get(it)?.takeIf { el -> el.isJsonPrimitive }?.asString }
                                ?: key
                            if (key.isNotBlank()) entries[key] = label
                        } else {
                            val s = jsonElementToDisplayString(item)
                            if (s.isNotBlank()) entries[s] = s
                        }
                    }
                }
            }
            if (entries.isNotEmpty()) {
                result[catKey] = entries
            }
        }
        return result
    }

    private fun parseFlatStringMap(obj: JsonObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val out = linkedMapOf<String, String>()
        for ((k, v) in obj.entrySet()) {
            val str = jsonElementToDisplayString(v)
            if (k.isNotBlank() && str.isNotBlank()) out[k] = str
        }
        return out
    }

    private fun parseTheme(themeEl: JsonElement?): StreamingUnityTheme {
        if (themeEl == null || themeEl.isJsonNull) return StreamingUnityTheme()
        val cssVars = linkedMapOf<String, String>()

        fun collect(el: JsonElement, prefix: String = "") {
            if (!el.isJsonObject) return
            for ((k, v) in el.asJsonObject.entrySet()) {
                val fullKey = if (prefix.isBlank() || k.startsWith("--")) k else "$prefix.$k"
                when {
                    v.isJsonPrimitive -> cssVars[fullKey] = v.asString
                    v.isJsonObject -> collect(v, fullKey)
                }
            }
        }
        collect(themeEl)

        val hexRegex = Regex("""#[0-9A-Fa-f]{6,8}""")
        val accentHex = cssVars.entries.firstOrNull { (k, v) ->
            (k.contains("accent", true) || k.contains("primary", true) || k.contains("lime", true)) &&
                hexRegex.containsMatchIn(v)
        }?.value?.let { hexRegex.find(it)?.value }

        val backgroundHex = cssVars.entries.firstOrNull { (k, v) ->
            (k.contains("bg", true) || k.contains("background", true) || k.contains("surface", true)) &&
                hexRegex.containsMatchIn(v)
        }?.value?.let { hexRegex.find(it)?.value }

        return StreamingUnityTheme(
            cssVariables = cssVars,
            accentHex = accentHex,
            backgroundHex = backgroundHex
        )
    }

    private fun jsonElementToDisplayString(el: JsonElement?): String {
        if (el == null || el.isJsonNull) return ""
        return when {
            el.isJsonPrimitive -> el.asString.trim()
            el.isJsonObject -> runCatching {
                val obj = el.asJsonObject
                obj.get("label")?.asString ?: obj.get("name")?.asString ?: obj.toString()
            }.getOrDefault("")
            else -> runCatching { JsonParser.parseString(el.toString()).toString() }.getOrDefault("")
        }
    }
}
