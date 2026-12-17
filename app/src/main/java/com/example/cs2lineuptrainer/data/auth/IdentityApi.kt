package com.example.cs2lineuptrainer.data.auth

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url

// REST-интерфейс Firebase Authentication. Адрес передаётся в каждый вызов (@Url): у входа и у обновления пропуска
// разные серверы, а в тестах подставляется поддельный.
interface IdentityApi {
    @POST
    suspend fun signUp(@Url url: String, @Query("key") key: String, @Body body: CredentialsRequest): AuthResponse

    @POST
    suspend fun signIn(@Url url: String, @Query("key") key: String, @Body body: CredentialsRequest): AuthResponse

    @POST
    suspend fun lookup(@Url url: String, @Query("key") key: String, @Body body: IdTokenRequest): LookupResponse

    @POST
    suspend fun updateProfile(@Url url: String, @Query("key") key: String, @Body body: UpdateProfileRequest): JsonElement

    @FormUrlEncoded
    @POST
    suspend fun refresh(
        @Url url: String,
        @Query("key") key: String,
        @Field("grant_type") grantType: String,
        @Field("refresh_token") refreshToken: String,
    ): RefreshResponse
}

private val IdentityJson = Json { ignoreUnknownKeys = true }

fun createIdentityApi(): IdentityApi =
    Retrofit.Builder()
        .baseUrl("https://identitytoolkit.googleapis.com/")   // нужен Retrofit'у, реальные адреса идут через @Url
        .addConverterFactory(IdentityJson.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(IdentityApi::class.java)
