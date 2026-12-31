package com.yourpackage.network

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.HeaderMap
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

interface StreamingCommunityService {

    @GET
    suspend fun getPage(
        @Url url: String,
        @HeaderMap headers: Map<String, String> = emptyMap()
    ): Response<ResponseBody>

    @GET("{lang}")
    suspend fun getHome(
        @Path("lang") lang: String = "en",
        @HeaderMap headers: Map<String, String> = emptyMap()
    ): Response<ResponseBody>

    @GET("{lang}/search")
    suspend fun search(
        @Path("lang") lang: String = "en",
        @Query("q") query: String,
        @Query("offset") offset: Int = 0,
        @HeaderMap headers: Map<String, String> = emptyMap()
    ): Response<ResponseBody>

    @GET("{lang}/archive")
    suspend fun getArchive(
        @Path("lang") lang: String = "en",
        @Query("type") type: String? = null,
        @Query("genre") genre: String? = null,
        @Query("offset") offset: Int = 0,
        @HeaderMap headers: Map<String, String> = emptyMap()
    ): Response<ResponseBody>

    @GET("{lang}/titles/{id}")
    suspend fun getTitleDetails(
        @Path("lang") lang: String = "en",
        @Path("id") id: String,
        @HeaderMap headers: Map<String, String> = emptyMap()
    ): Response<ResponseBody>

    @GET("{lang}/titles/{id}/season-{season}")
    suspend fun getSeasonEpisodes(
        @Path("lang") lang: String = "en",
        @Path("id") id: String,
        @Path("season") season: Int,
        @HeaderMap headers: Map<String, String> = emptyMap()
    ): Response<ResponseBody>

    @GET("{lang}/watch/{id}")
    suspend fun getWatchPage(
        @Path("lang") lang: String = "en",
        @Path("id") id: String,
        @Query("e") episodeId: String? = null,
        @HeaderMap headers: Map<String, String> = emptyMap()
    ): Response<ResponseBody>

    @GET("{lang}/iframe/{id}")
    suspend fun getIframePage(
        @Path("lang") lang: String = "en",
        @Path("id") id: String,
        @Query("episode_id") episodeId: String? = null,
        @Query("next_episode") nextEpisode: Int = 1,
        @HeaderMap headers: Map<String, String> = emptyMap()
    ): Response<ResponseBody>
}
