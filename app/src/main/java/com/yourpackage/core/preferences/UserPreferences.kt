package com.yourpackage.core.preferences

import android.content.Context
import android.content.SharedPreferences

object UserPreferences {

    private const val PREFS_NAME = "streaming_community_prefs"
    private const val KEY_SC_DOMAIN = "sc_domain_v1"
    private const val KEY_SC_ENABLED = "sc_enabled_v1"
    private const val KEY_SC_INERTIA_VERSION = "sc_inertia_version_v1"
    private const val KEY_SC_SYNCED_DOMAINS = "sc_synced_domains_v1"
    private const val KEY_VIXSRC_BASE_URL = "vixsrc_base_url_v1"
    private const val KEY_STREAM_LANGUAGE = "stream_language_v1"

    const val DEFAULT_STREAMING_COMMUNITY_DOMAIN = "streamingunity.day"
    const val DEFAULT_VIXSRC_BASE_URL = "https://vixsrc.to"
    const val DEFAULT_STREAM_LANGUAGE = "en"

    val FALLBACK_DOMAINS = listOf(
        "streamingunity.day",
        "streamingunity.so",
        "streamingunity.to",
        "streamingunity.tv",
        "streamingunity.cc",
        "streamingunity.fun",
        "streamingcommunity.best",
        "streamingcommunity.boston",
        "streamingcommunity.lu",
        "streamingcommunity.tokyo",
        "streamingcommunityz.com"
    )

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var memoryDomain: String = DEFAULT_STREAMING_COMMUNITY_DOMAIN

    @Volatile
    private var memoryEnabled: Boolean = true

    @Volatile
    private var memoryInertiaVersion: String = ""

    @Volatile
    private var memorySyncedDomains: List<String> = emptyList()

    @Volatile
    private var memoryVixsrcBaseUrl: String = DEFAULT_VIXSRC_BASE_URL

    @Volatile
    private var memoryStreamLanguage: String = DEFAULT_STREAM_LANGUAGE

    fun init(context: Context) {
        if (prefs == null) {
            synchronized(this) {
                if (prefs == null) {
                    prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                }
            }
        }
    }

    var streamingcommunityDomain: String
        get() {
            val stored = prefs?.getString(KEY_SC_DOMAIN, null)
            return normalizeDomain(stored ?: memoryDomain)
        }
        set(value) {
            val clean = normalizeDomain(value)
            memoryDomain = clean
            prefs?.edit()?.putString(KEY_SC_DOMAIN, clean)?.apply()
        }

    var streamingcommunityEnabled: Boolean
        get() = prefs?.getBoolean(KEY_SC_ENABLED, memoryEnabled) ?: memoryEnabled
        set(value) {
            memoryEnabled = value
            prefs?.edit()?.putBoolean(KEY_SC_ENABLED, value)?.apply()
        }

    var streamingcommunityInertiaVersion: String
        get() = prefs?.getString(KEY_SC_INERTIA_VERSION, memoryInertiaVersion).orEmpty()
        set(value) {
            val clean = value.trim()
            memoryInertiaVersion = clean
            prefs?.edit()?.putString(KEY_SC_INERTIA_VERSION, clean)?.apply()
        }

    var syncedDomains: List<String>
        get() {
            val raw = prefs?.getString(KEY_SC_SYNCED_DOMAINS, null)
            val list = raw?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }
            return list ?: memorySyncedDomains
        }
        set(value) {
            val cleaned = value.map { normalizeDomain(it) }.distinct()
            memorySyncedDomains = cleaned
            prefs?.edit()?.putString(KEY_SC_SYNCED_DOMAINS, cleaned.joinToString(","))?.apply()
        }

    var vixsrcBaseUrl: String
        get() {
            val stored = prefs?.getString(KEY_VIXSRC_BASE_URL, null)
            return normalizeBaseUrl(stored ?: memoryVixsrcBaseUrl)
        }
        set(value) {
            val clean = normalizeBaseUrl(value)
            memoryVixsrcBaseUrl = clean
            prefs?.edit()?.putString(KEY_VIXSRC_BASE_URL, clean)?.apply()
        }

    var streamLanguage: String
        get() {
            val stored = prefs?.getString(KEY_STREAM_LANGUAGE, null)
            return (stored ?: memoryStreamLanguage).trim().lowercase().ifBlank { DEFAULT_STREAM_LANGUAGE }
        }
        set(value) {
            val clean = value.trim().lowercase().ifBlank { DEFAULT_STREAM_LANGUAGE }
            memoryStreamLanguage = clean
            prefs?.edit()?.putString(KEY_STREAM_LANGUAGE, clean)?.apply()
        }

    fun acceptLanguageHeader(lang: String = streamLanguage): String {
        val code = lang.trim().lowercase().ifBlank { DEFAULT_STREAM_LANGUAGE }
        return when (code) {
            "en" -> "en-US,en;q=0.9"
            "it" -> "it-IT,it;q=0.9,en-US;q=0.8,en;q=0.7"
            "es" -> "es-ES,es;q=0.9,en-US;q=0.8,en;q=0.7"
            "fr" -> "fr-FR,fr;q=0.9,en-US;q=0.8,en;q=0.7"
            "de" -> "de-DE,de;q=0.9,en-US;q=0.8,en;q=0.7"
            else -> "$code,en-US;q=0.8,en;q=0.7"
        }
    }

    fun tmdbLanguageCode(lang: String = streamLanguage): String {
        return when (lang.trim().lowercase()) {
            "it" -> "it-IT"
            "es" -> "es-ES"
            "fr" -> "fr-FR"
            "de" -> "de-DE"
            else -> "en-US"
        }
    }

    fun allCandidateDomains(preferredFirst: String? = null): List<String> {
        return buildList {
            if (!preferredFirst.isNullOrBlank()) {
                add(normalizeDomain(preferredFirst))
            } else {
                add(streamingcommunityDomain)
            }
            syncedDomains.forEach { domain ->
                if (none { it.equals(domain, ignoreCase = true) }) {
                    add(domain)
                }
            }
            FALLBACK_DOMAINS.forEach { domain ->
                val norm = normalizeDomain(domain)
                if (none { it.equals(norm, ignoreCase = true) }) {
                    add(norm)
                }
            }
        }
    }

    fun normalizeDomain(raw: String?): String {
        val trimmed = raw.orEmpty().trim()
        if (trimmed.isBlank()) return DEFAULT_STREAMING_COMMUNITY_DOMAIN
        val withoutScheme = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore("?")
            .trim()
            .lowercase()
        return withoutScheme.ifBlank { DEFAULT_STREAMING_COMMUNITY_DOMAIN }
    }

    fun normalizeBaseUrl(raw: String?): String {
        val trimmed = raw.orEmpty().trim().trimEnd('/')
        if (trimmed.isBlank()) return DEFAULT_VIXSRC_BASE_URL
        return if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }
}
