package com.example.cs2lineuptrainer.data.community

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

// REST-интерфейс Firebase Realtime Database. Ответ - объект {"id записи": {поля}, ...} или null, если записей нет,
// поэтому сначала получаем JSON как есть, а в записи (CommunityLineupDto) разбирает репозиторий.
interface CommunityApi {
    // orderBy и equalTo - серверный фильтр по полю. Firebase требует значения в кавычках: orderBy="mapId".
    @GET("community_lineups.json")
    suspend fun getLineups(
        @Query("orderBy") orderBy: String,
        @Query("equalTo") equalTo: String,
    ): JsonElement
}

// Лишние поля в базе не мешают: приложение читает только известные ему.
val CommunityJson = Json { ignoreUnknownKeys = true }

fun createCommunityApi(baseUrl: String): CommunityApi =
    Retrofit.Builder()
        .baseUrl(baseUrl.trimEnd('/') + "/")
        .addConverterFactory(CommunityJson.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(CommunityApi::class.java)
