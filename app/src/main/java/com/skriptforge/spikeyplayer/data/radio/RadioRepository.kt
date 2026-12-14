package com.skriptforge.spikeyplayer.data.radio

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.skriptforge.spikeyplayer.model.RadioStation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class RadioRepository(private val context: Context) {
    private val api: RadioApiService

    private val _favorites = MutableStateFlow<Set<RadioStation>>(emptySet())
    val favorites: StateFlow<Set<RadioStation>> = _favorites

    private val sharedPrefs = context.getSharedPreferences("radio_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun getLastCountry(): String? = sharedPrefs.getString("last_country", null)
    fun getLastTag(): String? = sharedPrefs.getString("last_tag", null)

    fun saveFilters(country: String?, tag: String?) {
        sharedPrefs.edit()
            .putString("last_country", country)
            .putString("last_tag", tag)
            .apply()
    }

    init {
        // BODY würde komplette Senderlisten ins Log schreiben; BASIC reicht zur Fehlersuche
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl("https://de1.api.radio-browser.info/") // Can use a load balancer or DNS SRV record for production
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        api = retrofit.create(RadioApiService::class.java)
        loadFavorites()
    }

    suspend fun searchStations(name: String? = null, country: String? = null, tag: String? = null) =
        api.searchStations(name = name, country = country, tag = tag)

    suspend fun getCountries() = api.getCountries().filter { it.stationcount > 10 }.sortedBy { it.name }

    suspend fun getTags() = api.getTags().filter { it.stationcount > 50 }.sortedBy { it.name }

    fun toggleFavorite(station: RadioStation) {
        val current = _favorites.value.toMutableSet()
        if (current.any { it.uuid == station.uuid }) {
            current.removeAll { it.uuid == station.uuid }
        } else {
            current.add(station)
        }
        _favorites.value = current
        saveFavorites(current)
    }

    private fun saveFavorites(favorites: Set<RadioStation>) {
        val json = gson.toJson(favorites)
        sharedPrefs.edit().putString("favorites", json).apply()
    }

    private fun loadFavorites() {
        val json = sharedPrefs.getString("favorites", null)
        if (json != null) {
            val type = object : TypeToken<Set<RadioStation>>() {}.type
            val saved: Set<RadioStation> = gson.fromJson(json, type)
            _favorites.value = saved
        }
    }
}
