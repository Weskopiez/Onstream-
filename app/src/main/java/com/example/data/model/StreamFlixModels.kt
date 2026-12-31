package com.example.data.model

import kotlinx.serialization.Serializable

@Serializable
data class StreamFlixBackendState(
    val baseUrl: String = DEFAULT_BACKEND_URL,
    val enabled: Boolean = false,
    val isConnected: Boolean = false,
    val isBusy: Boolean = false,
    val statusMessage: String? = null
) {
    companion object {
        const val DEFAULT_BACKEND_URL = "http://10.0.2.2:3000"
    }
}

@Serializable
data class StreamFlixHealthResponse(
    val status: String = ""
)

data class StreamFlixHealthStatus(
    val isHealthy: Boolean,
    val mode: String
)

@Serializable
data class StreamFlixStreamDataDto(
    val provider: String = "VixSrc",
    val streamUrl: String? = null,
    val type: String = "hls",
    val headers: Map<String, String> = emptyMap()
)

@Serializable
data class StreamFlixStreamResponse(
    val success: Boolean = false,
    val data: StreamFlixStreamDataDto? = null,
    val error: String? = null
)
