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
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CommunityViewModelTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun lineup(id: String, mapId: String) = CommunityLineup(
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
    )

    // Поддельный репозиторий: ответ каждой карты «приходит», когда тест его выдаст.
    private class FakeRepository : CommunityRepository {
        val requests = mutableListOf<Pair<String, CompletableDeferred<List<CommunityLineup>>>>()

        override suspend fun getLineups(map: MapInfo): List<CommunityLineup> {
            val response = CompletableDeferred<List<CommunityLineup>>()
            requests += map.id to response
            return response.await()
        }
    }

    private val fake = FakeRepository()
    private val selection = MapSelection("m1")

    private fun newViewModel() = CommunityViewModel(
        LineupRepository(
            maps = listOf(MapInfo("m1", "First", 0), MapInfo("m2", "Second", 0)),
            lineups = emptyList(),
        ),
        fake,
        selection,
    )

    @Test
    fun startsLoading_thenShowsData() {
        val vm = newViewModel()
        assertEquals(CommunityContentState.Loading, vm.state.value.content)

        fake.requests.last().second.complete(listOf(lineup("one", "m1")))
        assertEquals(CommunityContentState.Success(listOf(lineup("one", "m1"))), vm.state.value.content)
    }

    @Test
    fun failure_showsError_andRetryLoadsAgain() {
        val vm = newViewModel()
        fake.requests.last().second.completeExceptionally(CommunityException("Нет соединения"))
        assertEquals(CommunityContentState.Error("Нет соединения"), vm.state.value.content)

        vm.onReload()
        assertEquals(CommunityContentState.Loading, vm.state.value.content)
        fake.requests.last().second.complete(emptyList())
        assertEquals(CommunityContentState.Success(emptyList()), vm.state.value.content)
        assertEquals(2, fake.requests.size)
    }

    // Ответ для прошлой карты, пришедший после переключения, не должен появиться на экране.
    @Test
    fun switchingMap_ignoresLateAnswerOfThePreviousMap() {
        val vm = newViewModel()
        selection.select("m2")
        fake.requests[0].second.complete(listOf(lineup("old", "m1")))

        assertEquals("m2", vm.state.value.map.id)
        assertEquals(CommunityContentState.Loading, vm.state.value.content)

        fake.requests[1].second.complete(listOf(lineup("new", "m2")))
        assertEquals(CommunityContentState.Success(listOf(lineup("new", "m2"))), vm.state.value.content)
    }

    @Test
    fun details_openAndClose() {
        val vm = newViewModel()
        vm.onLineupSelected(lineup("one", "m1"))
        assertEquals("one", vm.state.value.selected?.id)
        vm.onDetailsClosed()
        assertNull(vm.state.value.selected)
    }
}
