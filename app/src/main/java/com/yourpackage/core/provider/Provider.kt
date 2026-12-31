package com.yourpackage.core.provider

import com.yourpackage.core.model.AppAdapter
import com.yourpackage.core.model.Category
import com.yourpackage.core.model.Episode
import com.yourpackage.core.model.Genre
import com.yourpackage.core.model.Movie
import com.yourpackage.core.model.People
import com.yourpackage.core.model.TvShow
import com.yourpackage.core.model.Video

interface Provider {

    val name: String
    val baseUrl: String
    val logo: String
    val language: String

    suspend fun getHome(): List<Category>

    suspend fun search(query: String, page: Int = 1): List<AppAdapter.Item>

    suspend fun getMovies(page: Int = 1): List<Movie>

    suspend fun getTvShows(page: Int = 1): List<TvShow>

    suspend fun getMovie(id: String): Movie

    suspend fun getTvShow(id: String): TvShow

    suspend fun getEpisodesBySeason(seasonId: String): List<Episode>

    suspend fun getGenre(id: String, page: Int = 1): Genre

    suspend fun getPeople(id: String, page: Int = 1): People

    suspend fun getServers(id: String, videoType: Video.Type): List<Video.Server>

    suspend fun getVideo(server: Video.Server): Video
}
