package com.yourpackage.network

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap
import retrofit2.http.Url

/**
 * Retrofit interface for the Laravel-based StreamingUnity TV companion JSON API
 * (e.g. `https://streamingunity.day/api/tv/config`).
 */
interface StreamingUnityApi {

    @GET("api/tv/config")
    suspend fun getConfig(
        @Header("Accept") accept: String = "application/json",
        @Header("Accept-Language") acceptLanguage: String? = null
    ): Response<StreamingUnityConfigDto>

    @GET
    suspend fun getRawUrl(
        @Url url: String,
        @Header("Accept") accept: String = "application/json",
        @Header("X-Requested-With") requestedWith: String = "XMLHttpRequest",
        @Header("Referer") referer: String? = null
    ): Response<ResponseBody>

    @GET("api/tv/browse")
    suspend fun browse(
        @Query("section") section: String? = null,
        @Query("page") page: Int = 1,
        @QueryMap filters: Map<String, String> = emptyMap(),
        @Header("Accept") accept: String = "application/json",
        @Header("Accept-Language") acceptLanguage: String? = null
    ): Response<ResponseBody>

    @GET("api/tv/search")
    suspend fun search(
        @Query("q") query: String,
        @Query("page") page: Int = 1,
        @Header("Accept") accept: String = "application/json",
        @Header("Accept-Language") acceptLanguage: String? = null
    ): Response<ResponseBody>

    @GET("api/tv/title/{id}")
    suspend fun getTitle(
        @Path("id") id: String,
        @Header("Accept") accept: String = "application/json",
        @Header("Accept-Language") acceptLanguage: String? = null
    ): Response<ResponseBody>

    @GET("api/viewer_profiles")
    suspend fun getViewerProfiles(
        @Header("Accept") accept: String = "application/json"
    ): Response<ResponseBody>

    @POST("api/tv/login")
    suspend fun loginTv(
        @Body body: StreamingUnityLoginRequest,
        @Header("Accept") accept: String = "application/json",
        @Header("X-XSRF-TOKEN") xsrfToken: String? = null
    ): Response<ResponseBody>

    @POST("login")
    suspend fun loginWeb(
        @Body body: StreamingUnityLoginRequest,
        @Header("Accept") accept: String = "application/json",
        @Header("X-Requested-With") requestedWith: String = "XMLHttpRequest",
        @Header("X-XSRF-TOKEN") xsrfToken: String? = null
    ): Response<ResponseBody>

    @POST("api/tv/qr/start")
    suspend fun startQrLogin(
        @Header("Accept") accept: String = "application/json",
        @Header("X-XSRF-TOKEN") xsrfToken: String? = null
    ): Response<ResponseBody>

    @GET("api/tv/qr/status")
    suspend fun checkQrStatus(
        @Query("code") code: String,
        @Header("Accept") accept: String = "application/json"
    ): Response<ResponseBody>

    @POST("logout")
    suspend fun logout(
        @Header("Accept") accept: String = "application/json",
        @Header("X-XSRF-TOKEN") xsrfToken: String? = null
    ): Response<ResponseBody>
}

data class StreamingUnityLoginRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String
)

data class StreamingUnityConfigDto(
    @SerializedName("sections") val sections: List<StreamingUnitySectionDto> = emptyList(),
    @SerializedName("categories") val categories: JsonObject? = null,
    @SerializedName("login_modes") val loginModes: List<String> = emptyList(),
    @SerializedName("labels") val labels: JsonObject? = null,
    @SerializedName("theme") val theme: JsonElement? = null,
    @SerializedName("version") val version: StreamingUnityVersionDto? = null,
    @SerializedName("feed") val feed: StreamingUnityFeedConfigDto? = null,
    @SerializedName("locale") val locale: String = "en-US",
    @SerializedName("locales") val locales: Map<String, String> = emptyMap()
)

data class StreamingUnitySectionDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("label") val label: String = "",
    @SerializedName("icon") val icon: String = "",
    @SerializedName("kind") val kind: String = ""
)

data class StreamingUnityVersionDto(
    @SerializedName("min_code") val minCode: Int = 0
)

data class StreamingUnityFeedConfigDto(
    @SerializedName("initial_rows") val initialRows: Int = 0,
    @SerializedName("page_rows") val pageRows: Int = 0,
    @SerializedName("prefetch_rows") val prefetchRows: Int = 0
)

data class StreamingUnityTheme(
    val cssVariables: Map<String, String> = emptyMap(),
    val accentHex: String? = null,
    val backgroundHex: String? = null
)

data class StreamingUnityConfig(
    val domain: String,
    val sections: List<StreamingUnitySectionDto>,
    val categories: Map<String, Map<String, String>>,
    val loginModes: List<String>,
    val labels: Map<String, String>,
    val theme: StreamingUnityTheme,
    val minVersionCode: Int,
    val feed: StreamingUnityFeedConfigDto,
    val locale: String,
    val locales: Map<String, String>
)

data class StreamingUnityAuthResult(
    val authenticated: Boolean,
    val userLabel: String? = null,
    val message: String? = null
)

data class StreamingUnityQrSession(
    val code: String,
    val verificationUrl: String? = null,
    val expiresInSeconds: Int? = null
)
