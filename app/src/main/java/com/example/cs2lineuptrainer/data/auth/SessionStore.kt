package com.example.cs2lineuptrainer.data.auth

import android.content.Context

// Где хранится сессия между запусками приложения.
interface SessionStore {
    fun load(): AuthSession?
    fun save(session: AuthSession)
    fun clear()
}

// Закрытое хранилище приложения (SharedPreferences, MODE_PRIVATE): другие приложения его не читают.
// Пароль не хранится никогда, только пропуск и ключ его обновления.
class PrefsSessionStore(context: Context) : SessionStore {
    private val prefs = context.applicationContext.getSharedPreferences("auth_session", Context.MODE_PRIVATE)

    override fun load(): AuthSession? {
        val uid = prefs.getString("uid", null) ?: return null
        return AuthSession(
            uid = uid,
            email = prefs.getString("email", "").orEmpty(),
            idToken = prefs.getString("idToken", null) ?: return null,
            refreshToken = prefs.getString("refreshToken", null) ?: return null,
            expiresAt = prefs.getLong("expiresAt", 0L),
        )
    }

    override fun save(session: AuthSession) {
        prefs.edit()
            .putString("uid", session.uid)
            .putString("email", session.email)
            .putString("idToken", session.idToken)
            .putString("refreshToken", session.refreshToken)
            .putLong("expiresAt", session.expiresAt)
            .apply()
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }
}
