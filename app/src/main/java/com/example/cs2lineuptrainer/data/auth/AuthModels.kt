package com.example.cs2lineuptrainer.data.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Модели приложения (без лишнего): сессия входа и профиль пользователя.
data class AuthSession(
    val uid: String,
    val email: String,
    val idToken: String,        // короткоживущий пропуск для запросов к базе (около часа)
    val refreshToken: String,   // долгоживущий ключ, которым пропуск обновляется без пароля
    val expiresAt: Long,        // когда idToken истекает (мс от 1970)
)

data class UserProfile(
    val uid: String,
    val email: String,
    val displayName: String,
    val createdAt: Long?,       // дата регистрации, приходит с сервера
)

// Ошибка входа с текстом, который можно показать пользователю.
// rejected = true: сервер ответил отказом (HTTP 4xx), а не пропала связь. По этому признаку без интернета не разлогиниваем.
class AuthException(message: String, cause: Throwable? = null, val rejected: Boolean = false) : Exception(message, cause)

// DTO: как выглядят запросы и ответы Firebase Authentication (REST). У запросов нет значений по умолчанию,
// потому что kotlinx.serialization не записывает поля, равные значению по умолчанию.
@Serializable
data class CredentialsRequest(val email: String, val password: String, val returnSecureToken: Boolean)

@Serializable
data class IdTokenRequest(val idToken: String)

@Serializable
data class UpdateProfileRequest(val idToken: String, val displayName: String, val returnSecureToken: Boolean)

@Serializable
data class AuthResponse(
    val localId: String,
    val email: String = "",
    val idToken: String,
    val refreshToken: String,
    val expiresIn: String,
)

@Serializable
data class LookupResponse(val users: List<UserInfo> = emptyList())

@Serializable
data class UserInfo(
    val localId: String,
    val email: String = "",
    val displayName: String = "",
    val createdAt: String = "",
)

@Serializable
data class RefreshResponse(
    @SerialName("id_token") val idToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_in") val expiresIn: String,
    @SerialName("user_id") val userId: String,
)
