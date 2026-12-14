package com.skriptforge.spikeyplayer.data.radio

import com.skriptforge.spikeyplayer.model.RadioStation
import retrofit2.http.GET
import retrofit2.http.Query

interface RadioApiService {
    @GET("json/stations/search")
    suspend fun searchStations(
        @Query("name") name: String? = null,
        @Query("country") country: String? = null,
        @Query("tag") tag: String? = null,
        @Query("limit") limit: Int = 100,
        @Query("order") order: String = "votes",
        @Query("reverse") reverse: Boolean = true,
        @Query("hidebroken") hidebroken: Boolean = true
    ): List<RadioStation>

    @GET("json/countries")
    suspend fun getCountries(): List<RadioCountry>

    @GET("json/tags")
    suspend fun getTags(
        @Query("limit") limit: Int = 100,
        @Query("order") order: String = "stationcount",
        @Query("reverse") reverse: Boolean = true
    ): List<RadioTag>
}

data class RadioCountry(
    val name: String,
    val iso_3166_1: String,
    val stationcount: Int
)

data class RadioTag(
    val name: String,
    val stationcount: Int
)
