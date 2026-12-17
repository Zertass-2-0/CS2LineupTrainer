package com.example.cs2lineuptrainer.data.cloud

import com.example.cs2lineuptrainer.data.InMemoryProgressRepository
import com.example.cs2lineuptrainer.data.auth.AuthException
import com.example.cs2lineuptrainer.data.auth.AuthRepository
import com.example.cs2lineuptrainer.data.auth.AuthSession
import com.example.cs2lineuptrainer.data.auth.UserProfile
import com.example.cs2lineuptrainer.domain.LineupProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressSyncTest {

    private class FakeAuth(signedIn: Boolean = true) : AuthRepository {
        override val session: StateFlow<AuthSession?> =
            MutableStateFlow(if (signedIn) AuthSession("u1", "a@b.co", "T", "R", Long.MAX_VALUE) else null)
        var tokenFailure: AuthException? = null
        override suspend fun signUp(email: String, password: String, displayName: String) = Unit
        override suspend fun signIn(email: String, password: String) = Unit
        override suspend fun getProfile() = UserProfile("u1", "a@b.co", "", null)
        override suspend fun validToken(): String = tokenFailure?.let { throw it } ?: "T"
        override fun signOut() = Unit
    }

    private class FakeRemote : RemoteProgressSource {
        var stored: Map<String, LineupProgress> = emptyMap()
        var failure: CloudException? = null
        var loads = 0
        var saves = 0
        override suspend fun load(uid: String, token: String): Map<String, LineupProgress> {
            loads++
            failure?.let { throw it }
            return stored
        }
        override suspend fun save(uid: String, token: String, progress: Map<String, LineupProgress>) {
            saves++
            failure?.let { throw it }
            stored = progress
        }
    }

    private val local = InMemoryProgressRepository()
    private val remote = FakeRemote()
    private fun sync(auth: FakeAuth = FakeAuth()) = ProgressSync(auth, local, remote, clock = { 7L })

    @Test
    fun guest_doesNothing() = runBlocking {
        val s = sync(FakeAuth(signedIn = false))
        assertFalse(s.sync())
        assertEquals(0, remote.loads)
    }

    // Гость потренировался, потом вошёл: его прогресс уходит в облако, облачный приходит на телефон.
    @Test
    fun merge_goesBothWays() = runBlocking {
        local.recordAttempt("mine", true)
        remote.stored = mapOf("theirs" to LineupProgress("theirs", 3, 0, true))

        val s = sync()
        assertTrue(s.sync())
        assertEquals(setOf("mine", "theirs"), local.progress.value.keys)
        assertEquals(setOf("mine", "theirs"), remote.stored.keys)
        assertEquals(SyncStatus.Done(7L), s.status.value)
    }

    @Test
    fun networkFailure_isShown_andLocalDataIsKept() = runBlocking {
        local.recordAttempt("mine", true)
        remote.failure = CloudException("Нет соединения")

        val s = sync()
        assertFalse(s.sync())
        assertEquals(SyncStatus.Failed("Нет соединения"), s.status.value)
        assertEquals(setOf("mine"), local.progress.value.keys)
    }

    @Test
    fun expiredSession_isReported() = runBlocking {
        val auth = FakeAuth().apply { tokenFailure = AuthException("Сессия истекла. Войдите заново") }
        val s = sync(auth)
        assertFalse(s.sync())
        assertEquals(SyncStatus.Failed("Сессия истекла. Войдите заново"), s.status.value)
    }

    @Test
    fun syncIfChanged_skipsRequestWhenNothingChanged() = runBlocking {
        local.recordAttempt("a", true)
        val s = sync()
        s.sync()
        assertEquals(1, remote.saves)

        assertFalse(s.syncIfChanged())   // ничего не менялось
        assertEquals(1, remote.saves)

        local.recordAttempt("a", true)
        assertTrue(s.syncIfChanged())
        assertEquals(2, remote.saves)
    }
}
