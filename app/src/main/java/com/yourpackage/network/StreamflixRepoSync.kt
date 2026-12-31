package com.yourpackage.network

import android.util.Base64
import com.yourpackage.core.preferences.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Queries the Forgejo/Gitea REST API on `https://git.gay/streamflix-reborn2/streamflix`
 * to dynamically pull active StreamingCommunity & VixSrc/VixCloud domains when needed.
 */
object StreamflixRepoSync {

    private const val REPO_API_BASE = "https://git.gay/api/v1/repos/streamflix-reborn2/streamflix"
    private const val REPO_RAW_BASE = "https://git.gay/streamflix-reborn2/streamflix/raw/branch"
    private const val SYNC_COOLDOWN_MS = 15 * 60 * 1000L

    private val mutex = Mutex()

    @Volatile
    private var lastAttemptAtMs: Long = 0L

    private val syncClient: OkHttpClient by lazy {
        NetworkClient.okHttpClient.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    private val STREAMING_DOMAIN_REGEX =
        Regex("""(?:https?://)?((?:streamingunity|streamingcommunity|streamingcommunityz)\.[a-z]{2,10})""", RegexOption.IGNORE_CASE)
    private val VIXSRC_DOMAIN_REGEX =
        Regex("""https?://((?:vixsrc|vixcloud)\.[a-z]{2,10})""", RegexOption.IGNORE_CASE)

    suspend fun syncIfNeeded(force: Boolean = false): List<String> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && now - lastAttemptAtMs < SYNC_COOLDOWN_MS) {
            return@withContext UserPreferences.syncedDomains
        }

        mutex.withLock {
            val innerNow = System.currentTimeMillis()
            if (!force && innerNow - lastAttemptAtMs < SYNC_COOLDOWN_MS) {
                return@withLock UserPreferences.syncedDomains
            }
            lastAttemptAtMs = innerNow

            val discoveredStreaming = linkedSetOf<String>()
            val discoveredVixSrc = linkedSetOf<String>()

            runCatching {
                val repoMeta = getText("$REPO_API_BASE")
                val defaultBranch = repoMeta?.let {
                    runCatching { JSONObject(it).optString("default_branch").takeIf { b -> b.isNotBlank() } }.getOrNull()
                } ?: "main"

                val branchesToTry = listOf(defaultBranch, "main", "master").distinct()
                var treePaths = emptyList<String>()
                var activeBranch = defaultBranch

                for (branch in branchesToTry) {
                    val treeJson = getText("$REPO_API_BASE/git/trees/$branch?recursive=1") ?: continue
                    val parsedPaths = parseTreePaths(treeJson)
                    if (parsedPaths.isNotEmpty()) {
                        treePaths = parsedPaths
                        activeBranch = branch
                        break
                    }
                }

                val targetPaths = if (treePaths.isNotEmpty()) {
                    treePaths.filter { path ->
                        val fileName = path.substringAfterLast('/')
                        (fileName.contains("streaming", ignoreCase = true) && fileName.endsWith("Provider.kt", ignoreCase = true)) ||
                            (fileName.contains("vix", ignoreCase = true) && fileName.endsWith(".kt", ignoreCase = true)) ||
                            fileName.equals("domains.json", ignoreCase = true)
                    }.take(8)
                } else {
                    listOf(
                        "app/src/main/java/com/streamflixreborn/streamflix/providers/StreamingCommunityProvider.kt",
                        "app/src/main/java/com/streamflixreborn/streamflix/providers/StreamingUnityProvider.kt",
                        "app/src/main/java/com/tanasi/streamflix/providers/StreamingCommunityProvider.kt",
                        "app/src/main/java/com/streamflixreborn/streamflix/extractors/VixCloudExtractor.kt",
                        "app/src/main/java/com/streamflixreborn/streamflix/extractors/VixSrcExtractor.kt",
                        "app/src/main/java/com/tanasi/streamflix/extractors/VixCloudExtractor.kt",
                        "domains.json"
                    )
                }

                for (path in targetPaths) {
                    val fileText = fetchRepoFileText(activeBranch, path) ?: continue
                    STREAMING_DOMAIN_REGEX.findAll(fileText).forEach { match ->
                        val dom = match.groupValues.getOrNull(1)?.lowercase()?.trim()
                        if (!dom.isNullOrBlank() && !dom.startsWith("cdn.")) {
                            discoveredStreaming.add(dom)
                        }
                    }
                    VIXSRC_DOMAIN_REGEX.findAll(fileText).forEach { match ->
                        val dom = match.groupValues.getOrNull(1)?.lowercase()?.trim()
                        if (!dom.isNullOrBlank()) {
                            discoveredVixSrc.add(dom)
                        }
                    }
                }
            }

            if (discoveredStreaming.isNotEmpty()) {
                UserPreferences.syncedDomains = discoveredStreaming.toList()
            }
            discoveredVixSrc.firstOrNull { it.contains("vixsrc", ignoreCase = true) }?.let { vixHost ->
                UserPreferences.vixsrcBaseUrl = "https://$vixHost"
            }

            UserPreferences.syncedDomains
        }
    }

    private fun parseTreePaths(rawTreeJson: String): List<String> {
        return runCatching {
            val root = JSONObject(rawTreeJson)
            val arr = root.optJSONArray("tree") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val path = obj.optString("path")
                    if (path.isNotBlank()) add(path)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchRepoFileText(branch: String, path: String): String? {
        val rawAttempt = getText("$REPO_RAW_BASE/$branch/$path")
        if (!rawAttempt.isNullOrBlank() && !rawAttempt.trimStart().startsWith("<!DOCTYPE", true)) {
            return rawAttempt
        }
        val apiJson = getText("$REPO_API_BASE/contents/$path?ref=$branch") ?: return null
        return runCatching {
            val obj = JSONObject(apiJson)
            val encoded = obj.optString("content").replace("\n", "")
            if (encoded.isBlank()) return@runCatching null
            String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun getText(url: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json, text/plain, */*")
                .header("User-Agent", NetworkClient.USER_AGENT)
                .build()
            syncClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }
}
