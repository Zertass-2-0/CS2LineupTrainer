package com.example.cs2lineuptrainer.ui

import com.example.cs2lineuptrainer.data.LineupRepository
import com.example.cs2lineuptrainer.data.MapSelection
import com.example.cs2lineuptrainer.data.community.CommunityException
import com.example.cs2lineuptrainer.data.community.CommunityRepository
import com.example.cs2lineuptrainer.domain.Area
import com.example.cs2lineuptrainer.domain.CommunityLineup
import com.example.cs2lineuptrainer.domain.GrenadeType
import com.example.cs2lineuptrainer.domain.MapInfo
import com.example.cs2lineuptrainer.domain.NamedPoint
import com.example.cs2lineuptrainer.domain.Side
import com.example.cs2lineuptrainer.domain.ThrowType
import com.example.cs2lineuptrainer.ui.community.CommunityContentState
import com.example.cs2lineuptrainer.ui.community.CommunityViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CommunityViewModelTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun lineup(id: String, mapId: String, favorite: Boolean = false) = CommunityLineup(
        id = id,
        mapId = mapId,
        title = id,
        description = "",
        author = "a",
        grenade = GrenadeType.SMOKE,
        side = Side.T,
        area = Area.A,
        throwType = ThrowType(),
        origin = NamedPoint("o", "o", 0.5f, 0.5f),
        target = NamedPoint("t", "t", 0.5f, 0.5f),
        imageUrl = "",
        isFavorite = favorite,
    )

    // Поддельный репозиторий: «база» (по потоку на карту) и сеть, ответ которой «приходит», когда тест его выдаст.
    private class FakeRepository : CommunityRepository {
        private val caches = mutableMapOf<String, MutableStateFlow<List<CommunityLineup>>>()
        val refreshes = mutableListOf<Pair<String, CompletableDeferred<List<CommunityLineup>>>>()

        fun cache(mapId: String) = caches.getOrPut(mapId) { MutableStateFlow(emptyList()) }

        override fun observeLineups(mapId: String): Flow<List<CommunityLineup>> = cache(mapId)

        override suspend fun refresh(map: MapInfo) {
            val response = CompletableDeferred<List<CommunityLineup>>()
            refreshes += map.id to response
            cache(map.id).value = response.await()   // если корутину отменили, до записи в «базу» дело не доходит
        }

        override suspend fun setFavorite(lineupId: String, favorite: Boolean) {
            caches.values.forEach { flow ->
                flow.value = flow.value.map { if (it.id == lineupId) it.copy(isFavorite = favorite) else it }
            }
        }
    }

    private val fake = FakeRepository()
    private val selection = MapSelection("m1")
    private var now = 1_000_000L

    private fun newViewModel() = CommunityViewModel(
        LineupRepository(
            maps = listOf(MapInfo("m1", "First", 0), MapInfo("m2", "Second", 0)),
            lineups = emptyList(),
        ),
        fake,
        selection,
        clock = { now },
    )

    @Test
    fun startsLoading_thenShowsData() {
        val vm = newViewModel()
        assertEquals(CommunityContentState.Loading, vm.state.value.content)
        assertTrue(vm.state.value.refreshing)

        fake.refreshes.last().second.complete(listOf(lineup("one", "m1")))
        assertEquals(CommunityContentState.Success(listOf(lineup("one", "m1"))), vm.state.value.content)
        assertFalse(vm.state.value.refreshing)
    }

    @Test
    fun failureWithEmptyCache_showsError_andRetryLoadsAgain() {
        val vm = newViewModel()
        fake.refreshes.last().second.completeExceptionally(CommunityException("Нет соединения"))
        assertEquals(CommunityContentState.Error("Нет соединения"), vm.state.value.content)

        vm.onReload()
        assertEquals(CommunityContentState.Loading, vm.state.value.content)
        fake.refreshes.last().second.complete(emptyList())
        assertEquals(CommunityContentState.Success(emptyList()), vm.state.value.content)
        assertEquals(2, fake.refreshes.size)
    }

    // Главное оффлайн-свойство: сеть недоступна, но ранее сохранённые лайнапы остаются на экране.
    @Test
    fun failureWithCachedData_keepsListAndShowsOfflineMessage() {
        fake.cache("m1").value = listOf(lineup("saved", "m1"))
        val vm = newViewModel()
        fake.refreshes.last().second.completeExceptionally(CommunityException("Нет соединения"))

        assertEquals(CommunityContentState.Success(listOf(lineup("saved", "m1"))), vm.state.value.content)
        assertEquals("Нет соединения", vm.state.value.offlineMessage)
    }

    // Ответ для прошлой карты, пришедший после переключения, не должен появиться на экране и в базе.
    @Test
    fun switchingMap_ignoresLateAnswerOfThePreviousMap() {
        val vm = newViewModel()
        selection.select("m2")
        fake.refreshes[0].second.complete(listOf(lineup("old", "m1")))

        assertEquals("m2", vm.state.value.map.id)
        assertEquals(CommunityContentState.Loading, vm.state.value.content)
        assertTrue(fake.cache("m1").value.isEmpty())

        fake.refreshes[1].second.complete(listOf(lineup("new", "m2")))
        assertEquals(CommunityContentState.Success(listOf(lineup("new", "m2"))), vm.state.value.content)
    }

    @Test
    fun details_openAndClose() {
        fake.cache("m1").value = listOf(lineup("one", "m1"))
        val vm = newViewModel()
        vm.onLineupSelected(lineup("one", "m1"))
        assertEquals("one", vm.state.value.selected?.id)
        vm.onDetailsClosed()
        assertNull(vm.state.value.selected)
    }

    @Test
    fun favorite_toggles_andFilterShowsOnlyFavorites() {
        fake.cache("m1").value = listOf(lineup("a", "m1"), lineup("b", "m1"))
        val vm = newViewModel()

        vm.onFavoriteToggled(lineup("b", "m1"))
        vm.onFavoritesOnlyChanged(true)
        val shown = (vm.state.value.content as CommunityContentState.Success).lineups
        assertEquals(listOf("b"), shown.map { it.id })

        vm.onFavoriteToggled(shown.single())   // повторное нажатие снимает отметку
        assertTrue((vm.state.value.content as CommunityContentState.Success).lineups.isEmpty())
    }

    @Test
    fun openedDetails_followFavoriteChange() {
        fake.cache("m1").value = listOf(lineup("a", "m1"))
        val vm = newViewModel()
        vm.onLineupSelected(lineup("a", "m1"))
        vm.onFavoriteToggled(lineup("a", "m1"))
        assertEquals(true, vm.state.value.selected?.isFavorite)
        assertNotNull(vm.state.value.selected)
    }

    // Возвращение на вкладку не должно слать лишние запросы: повторная загрузка только когда данные устарели.
    @Test
    fun visit_refreshesOnlyWhenDataIsStale() {
        val vm = newViewModel()
        fake.refreshes.last().second.complete(emptyList())

        vm.onVisit()
        assertEquals(1, fake.refreshes.size)

        now += 61_000
        vm.onVisit()
        assertEquals(2, fake.refreshes.size)
    }
}
