package com.yourpackage.repository

import android.content.Context
import com.yourpackage.core.preferences.UserPreferences
import com.yourpackage.core.provider.Provider
import com.yourpackage.providers.StreamingCommunityProvider
import com.yourpackage.providers.StreamingUnityTvApiClient

class ProvidersRepository(context: Context? = null) {

    init {
        if (context != null) {
            UserPreferences.init(context)
        }
    }

    val streamingCommunityProvider: StreamingCommunityProvider = StreamingCommunityProvider()
    val streamingUnityTvApiClient: StreamingUnityTvApiClient = StreamingUnityTvApiClient()

    val providers: List<Provider> = listOf(
        streamingCommunityProvider
    )

    fun getProviderByName(name: String): Provider? {
        val normalized = name.trim()
        val domainHint = UserPreferences.normalizeDomain(normalized)
        return providers.firstOrNull {
            it.name.equals(normalized, ignoreCase = true) ||
                (it === streamingCommunityProvider && (
                    normalized.equals("StreamingUnity", ignoreCase = true) ||
                        normalized.equals("streamingunity.day", ignoreCase = true) ||
                        domainHint.equals(UserPreferences.DEFAULT_STREAMING_COMMUNITY_DOMAIN, ignoreCase = true) ||
                        domainHint.contains("streamingunity", ignoreCase = true)
                    ))
        }
    }

    fun getStreamingCommunityDomain(): String = UserPreferences.streamingcommunityDomain

    fun updateStreamingCommunityDomain(domain: String) {
        streamingCommunityProvider.updateDomain(domain)
    }

    fun isStreamingCommunityEnabled(): Boolean = UserPreferences.streamingcommunityEnabled

    fun setStreamingCommunityEnabled(enabled: Boolean) {
        UserPreferences.streamingcommunityEnabled = enabled
    }
}
