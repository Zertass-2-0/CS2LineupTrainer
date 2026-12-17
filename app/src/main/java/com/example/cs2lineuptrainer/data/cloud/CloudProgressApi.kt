package com.example.cs2lineuptrainer.data.cloud

import kotlinx.serialization.json.JsonElement
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

// Личная ветка пользователя в Firebase Realtime Database: users/{uid}/progress.
// Параметр auth - пропуск входа: по нему правила базы пускают только владельца ветки (firebase/database.rules.json).
interface CloudProgressApi {
    @GET("users/{uid}/progress.json")
    suspend fun load(@Path("uid") uid: String, @Query("auth") token: String): JsonElement

    @PUT("users/{uid}/progress.json")
    suspend fun save(
        @Path("uid") uid: String,
        @Query("auth") token: String,
        @Body progress: Map<String, ProgressDto>,
    ): JsonElement
}
