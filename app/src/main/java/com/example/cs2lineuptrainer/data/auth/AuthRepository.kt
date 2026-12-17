package com.example.cs2lineuptrainer.data.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException

// Единственная точка входа для аккаунта. session == null означает «гость».
interface AuthRepository {
    val session: StateFlow<AuthSession?>

    // Все методы при неудаче бросают AuthException с понятным текстом.
    suspend fun signUp(email: String, password: String, displayName: String)
    suspend fun signIn(email: String, password: String)
    suspend fun getProfile(): UserProfile

    // Действующий пропуск для запросов к базе: при необходимости обновляет его по refreshToken.
    suspend fun validToken(): String
    fun signOut()
}

class FirebaseAuthRepository(
    private val api: IdentityApi,
    private val store: SessionStore,
    private val apiKey: String,
    private val identityUrl: String = "https://identitytoolkit.googleapis.com/v1",
    private val tokenUrl: String = "https://securetoken.googleapis.com/v1/token",
    private val clock: () -> Long = System::currentTimeMillis,
) : AuthRepository {

    // Сессия читается из хранилища при создании: после перезапуска приложения пользователь остаётся вошедшим.
    private val _session = MutableStateFlow(store.load())
    override val session: StateFlow<AuthSession?> = _session.asStateFlow()

    override suspend fun signUp(email: String, password: String, displayName: String) {
        val response = call { api.signUp("$identityUrl/accounts:signUp", apiKey, CredentialsRequest(email.trim(), password, true)) }
        if (displayName.isNotBlank()) {
            // Имя записывается в профиль на сервере. Если не вышло, аккаунт уже создан: вход всё равно выполняем.
            runCatching {
                api.updateProfile("$identityUrl/accounts:update", apiKey, UpdateProfileRequest(response.idToken, displayName.trim(), true))
            }
        }
        accept(response)
    }

    override suspend fun signIn(email: String, password: String) {
        accept(call { api.signIn("$identityUrl/accounts:signInWithPassword", apiKey, CredentialsRequest(email.trim(), password, true)) })
    }

    override suspend fun getProfile(): UserProfile {
        val token = validToken()
        val user = call { api.lookup("$identityUrl/accounts:lookup", apiKey, IdTokenRequest(token)) }.users.firstOrNull()
            ?: throw AuthException("Аккаунт не найден. Войдите заново")
        return UserProfile(user.localId, user.email, user.displayName, user.createdAt.toLongOrNull())
    }

    override suspend fun validToken(): String {
        val current = _session.value ?: throw AuthException("Нужно войти в аккаунт")
        if (clock() < current.expiresAt - EXPIRY_MARGIN_MS) return current.idToken

        val refreshed = try {
            call { api.refresh(tokenUrl, apiKey, "refresh_token", current.refreshToken) }
        } catch (e: AuthException) {
            // Сервер отверг ключ обновления (отозван, аккаунт удалён): сессия недействительна.
            // Если просто нет связи, сессию оставляем: пользователь не должен вылетать из аккаунта в метро.
            if (e.rejected) {
                signOut()
                throw AuthException("Сессия истекла. Войдите заново", e)
            }
            throw e
        }
        val updated = current.copy(
            idToken = refreshed.idToken,
            refreshToken = refreshed.refreshToken,
            expiresAt = clock() + refreshed.expiresIn.toLong() * 1000,
        )
        store.save(updated)
        _session.value = updated
        return updated.idToken
    }

    override fun signOut() {
        store.clear()
        _session.value = null
    }

    private fun accept(response: AuthResponse) {
        val session = AuthSession(
            uid = response.localId,
            email = response.email,
            idToken = response.idToken,
            refreshToken = response.refreshToken,
            expiresAt = clock() + response.expiresIn.toLong() * 1000,
        )
        store.save(session)
        _session.value = session
    }

    // Выполняет запрос и переводит все сбои в AuthException (остальное приложение не знает про Retrofit).
    private suspend fun <T> call(block: suspend () -> T): T {
        if (apiKey.isBlank()) throw AuthException("Не задан ключ Firebase. Впишите его в AuthConfig.kt (см. FIREBASE_SETUP.md)")
        try {
            return block()
        } catch (e: HttpException) {
            val message = messageFor(e.firebaseCode()) ?: "Сервер ответил ошибкой ${e.code()}"
            throw AuthException(message, e, rejected = e.code() in 400..499)
        } catch (e: IOException) {
            throw AuthException("Нет соединения с сервером. Проверьте интернет", e)
        } catch (e: SerializationException) {
            throw AuthException("Сервер прислал данные в неожиданном формате", e)
        } catch (e: IllegalArgumentException) {
            throw AuthException("Неверные данные запроса", e)
        }
    }

    private fun HttpException.firebaseCode(): String? = runCatching {
        val body = response()?.errorBody()?.string().orEmpty()
        Json.parseToJsonElement(body).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
            ?.substringBefore(" :")?.trim()
    }.getOrNull()

    private fun messageFor(code: String?): String? = when (code) {
        "EMAIL_EXISTS" -> "Эта почта уже зарегистрирована. Войдите"
        "INVALID_LOGIN_CREDENTIALS", "INVALID_PASSWORD", "EMAIL_NOT_FOUND" -> "Неверная почта или пароль"
        "WEAK_PASSWORD" -> "Слишком простой пароль: нужно не меньше 6 символов"
        "INVALID_EMAIL" -> "Некорректная почта"
        "USER_DISABLED" -> "Аккаунт отключён"
        "TOO_MANY_ATTEMPTS_TRY_LATER" -> "Слишком много попыток. Попробуйте позже"
        "OPERATION_NOT_ALLOWED" -> "Вход по почте не включён в проекте Firebase (см. FIREBASE_SETUP.md)"
        "TOKEN_EXPIRED", "INVALID_REFRESH_TOKEN", "USER_NOT_FOUND" -> "Сессия истекла. Войдите заново"
        else -> null
    }

    private companion object {
        const val EXPIRY_MARGIN_MS = 60_000L   // обновляем пропуск за минуту до истечения
    }
}
