package com.example.cs2lineuptrainer.data.interest

import com.example.cs2lineuptrainer.data.auth.AuthRepository
import com.example.cs2lineuptrainer.data.auth.AuthSession
import com.example.cs2lineuptrainer.data.auth.UserProfile
import com.example.cs2lineuptrainer.data.local.InterestDao
import com.example.cs2lineuptrainer.data.local.InterestRow
import com.example.cs2lineuptrainer.data.local.ViewEventEntity
import com.example.cs2lineuptrainer.domain.GrenadeType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomInterestRepositoryTest {

    private class FakeAuth : AuthRepository {
        val state = MutableStateFlow<AuthSession?>(null)
        override val session = state
        fun signIn(uid: String) { state.value = AuthSession(uid, "$uid@x.co", "T", "R", Long.MAX_VALUE) }
        override suspend fun signUp(email: String, password: String, displayName: String) = Unit
        override suspend fun signIn(email: String, password: String) = Unit
        override suspend fun getProfile() = UserProfile("", "", "", null)
        override suspend fun validToken() = "T"
        override fun signOut() { state.value = null }
    }

    // Поддельный DAO повторяет GROUP BY из настоящих запросов.
    private class FakeDao : InterestDao {
        val events = MutableStateFlow<List<ViewEventEntity>>(emptyList())
        override suspend fun insert(event: ViewEventEntity) { events.value = events.value + event }

        private fun grouped(userId: String, key: (ViewEventEntity) -> String): Flow<List<InterestRow>> =
            events.map { all ->
                all.filter { it.userId == userId }.groupBy(key)
                    .map { (label, rows) -> InterestRow(label, rows.size) }.sortedByDescending { it.count }
            }

        override fun observeByMap(userId: String) = grouped(userId) { it.mapId }
        override fun observeByGrenade(userId: String) = grouped(userId) { it.grenade }
        override suspend fun lastTrainedAt(userId: String): Long? =
            events.value.filter { it.userId == userId && it.kind == "TRAIN" }.maxOfOrNull { it.at }
        override suspend fun deleteAll(userId: String) { events.value = events.value.filter { it.userId != userId } }
    }

    private val auth = FakeAuth()
    private val dao = FakeDao()
    private val repo = RoomInterestRepository(dao, auth, clock = { 5L })

    @Test
    fun guest_recordsNothing_andSeesEmptyStats() = runBlocking {
        repo.record("m1", GrenadeType.SMOKE, InterestKind.VIEW, "l1")
        assertTrue(dao.events.value.isEmpty())
        assertEquals(InterestStats(), repo.observe().first())
    }

    @Test
    fun signedIn_countsByMapAndGrenade_sortedByInterest() = runBlocking {
        auth.signIn("u1")
        repeat(3) { repo.record("cache", GrenadeType.SMOKE, InterestKind.VIEW, "a") }
        repo.record("mirage", GrenadeType.MOLOTOV, InterestKind.TRAIN, "b")
        repo.record("cache", GrenadeType.MOLOTOV, InterestKind.TRAIN, "c")

        val stats = repo.observe().first()
        assertEquals(5, stats.total)
        assertEquals(listOf(InterestShare("cache", 4), InterestShare("mirage", 1)), stats.maps)
        assertEquals(InterestShare("SMOKE", 3), stats.grenades.first())
        assertEquals(5L, dao.events.value.first().at)
    }

    // Два человека на одном телефоне не видят статистику друг друга.
    @Test
    fun usersAreSeparated() = runBlocking {
        auth.signIn("u1")
        repo.record("cache", GrenadeType.SMOKE, InterestKind.VIEW, "a")
        auth.signIn("u2")
        assertEquals(0, repo.observe().first().total)
        repo.record("mirage", GrenadeType.HE, InterestKind.VIEW, "b")
        assertEquals(listOf("mirage"), repo.observe().first().maps.map { it.key })

        auth.signIn("u1")
        assertEquals(listOf("cache"), repo.observe().first().maps.map { it.key })
    }

    @Test
    fun clear_removesOnlyOwnEvents() = runBlocking {
        auth.signIn("u1")
        repo.record("cache", GrenadeType.SMOKE, InterestKind.VIEW, "a")
        auth.signIn("u2")
        repo.record("cache", GrenadeType.SMOKE, InterestKind.VIEW, "a")

        repo.clear()
        assertEquals(0, repo.observe().first().total)
        auth.signIn("u1")
        assertEquals(1, repo.observe().first().total)
    }
}
