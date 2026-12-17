package com.example.cs2lineuptrainer.data.community

import com.example.cs2lineuptrainer.data.local.CachedLineupWithFavorite
import com.example.cs2lineuptrainer.data.local.CommunityDao
import com.example.cs2lineuptrainer.data.local.CommunityLineupEntity
import com.example.cs2lineuptrainer.data.local.FavoriteEntity
import com.example.cs2lineuptrainer.domain.Area
import com.example.cs2lineuptrainer.domain.CommunityLineup
import com.example.cs2lineuptrainer.domain.GrenadeType
import com.example.cs2lineuptrainer.domain.MapInfo
import com.example.cs2lineuptrainer.domain.MouseButtons
import com.example.cs2lineuptrainer.domain.Movement
import com.example.cs2lineuptrainer.domain.NamedPoint
import com.example.cs2lineuptrainer.domain.Side
import com.example.cs2lineuptrainer.domain.ThrowModifier
import com.example.cs2lineuptrainer.domain.ThrowType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

// Репозиторий «сначала база» проверяется с поддельными сетью и DAO (SQLite для этого не нужна).
class OfflineFirstCommunityRepositoryTest {

    private class FakeDao : CommunityDao() {
        val lineups = MutableStateFlow<List<CommunityLineupEntity>>(emptyList())
        val favorites = MutableStateFlow<List<FavoriteEntity>>(emptyList())

        override fun observeByMap(mapId: String): Flow<List<CachedLineupWithFavorite>> =
            combine(lineups, favorites) { rows, favs ->
                rows.filter { it.mapId == mapId }.sortedBy { it.title }
                    .map { row -> CachedLineupWithFavorite(row, favs.firstOrNull { it.lineupId == row.id }) }
            }

        override suspend fun insertAll(lineups: List<CommunityLineupEntity>) {
            this.lineups.value = this.lineups.value.filter { old -> lineups.none { it.id == old.id } } + lineups
        }

        override suspend fun deleteByMap(mapId: String) {
            lineups.value = lineups.value.filter { it.mapId != mapId }
        }

        override suspend fun addFavorite(favorite: FavoriteEntity) {
            favorites.value = favorites.value.filter { it.lineupId != favorite.lineupId } + favorite
        }

        override suspend fun removeFavorite(lineupId: String) {
            favorites.value = favorites.value.filter { it.lineupId != lineupId }
        }
    }

    private class FakeRemote : CommunityRemoteDataSource {
        var result: List<CommunityLineup> = emptyList()
        var failure: CommunityException? = null
        var calls = 0

        override suspend fun fetch(map: MapInfo): List<CommunityLineup> {
            calls++
            failure?.let { throw it }
            return result
        }
    }

    private val map = MapInfo("m1", "First", 0)
    private val dao = FakeDao()
    private val remote = FakeRemote()
    private val repository = OfflineFirstCommunityRepository(remote, dao, clock = { 42L })

    private fun lineup(id: String, title: String = id) = CommunityLineup(
        id = id,
        mapId = "m1",
        title = title,
        description = "d",
        author = "a",
        grenade = GrenadeType.MOLOTOV,
        side = Side.CT,
        area = Area.B,
        throwType = ThrowType(ThrowModifier.CTRL, Movement.LEFT_RUN, jump = true, buttons = MouseButtons.RMB),
        origin = NamedPoint("${id}_origin", "Позиция", 0.1f, 0.2f),
        target = NamedPoint("${id}_target", "Цель", 0.3f, 0.4f),
        imageUrl = "http://x/y.jpg",
    )

    private fun saved() = runBlocking { repository.observeLineups("m1").first() }

    @Test
    fun refresh_savesToDatabase_andDataSurvivesRoundTrip() = runBlocking {
        remote.result = listOf(lineup("a"))
        repository.refresh(map)
        assertEquals(listOf(lineup("a")), saved())
        assertEquals(42L, dao.lineups.value.single().cachedAt)
    }

    @Test
    fun refresh_replacesOldCache() = runBlocking {
        remote.result = listOf(lineup("a"), lineup("b"))
        repository.refresh(map)
        remote.result = listOf(lineup("b"))
        repository.refresh(map)
        assertEquals(listOf("b"), saved().map { it.id })
    }

    // Сеть упала: ранее сохранённое остаётся, ошибка доходит до вызывающего кода.
    @Test
    fun failedRefresh_keepsCache_andThrows() = runBlocking {
        remote.result = listOf(lineup("a"))
        repository.refresh(map)
        remote.failure = CommunityException("Нет соединения")
        try {
            repository.refresh(map)
            fail("Ожидалась CommunityException")
        } catch (e: CommunityException) {
            assertEquals("Нет соединения", e.message)
        }
        assertEquals(listOf("a"), saved().map { it.id })
    }

    @Test
    fun favorite_isStoredSeparately_andSurvivesRefresh() = runBlocking {
        remote.result = listOf(lineup("a"), lineup("b"))
        repository.refresh(map)
        repository.setFavorite("a", true)
        assertEquals(listOf(true, false), saved().map { it.isFavorite })

        repository.refresh(map)   // кэш заменён целиком, отметка осталась
        assertTrue(saved().first { it.id == "a" }.isFavorite)

        repository.setFavorite("a", false)
        assertTrue(saved().none { it.isFavorite })
    }

    @Test
    fun otherMapsAreNotTouched() = runBlocking {
        dao.insertAll(listOf(CommunityLineupEntity("x", "m2", "t", "", "", "SMOKE", "T", "A", "NONE", "STAND", false, "LMB", 0f, 0f, 0f, 0f, "", 0L)))
        remote.result = listOf(lineup("a"))
        repository.refresh(map)
        assertEquals(2, dao.lineups.value.size)
    }

    // Запись с неизвестным значением enum (например, после смены версии приложения) пропускается, а не ломает список.
    @Test
    fun unreadableCachedRow_isSkipped() = runBlocking {
        remote.result = listOf(lineup("a"))
        repository.refresh(map)
        dao.lineups.value = dao.lineups.value + dao.lineups.value.single().copy(id = "broken", grenade = "NOT_A_GRENADE")
        assertEquals(listOf("a"), saved().map { it.id })
    }
}
