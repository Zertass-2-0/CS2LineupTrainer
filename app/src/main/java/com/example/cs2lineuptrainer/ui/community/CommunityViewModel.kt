package com.example.cs2lineuptrainer.ui.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cs2lineuptrainer.CsApplication
import com.example.cs2lineuptrainer.data.LineupRepository
import com.example.cs2lineuptrainer.data.MapSelection
import com.example.cs2lineuptrainer.data.interest.InterestKind
import com.example.cs2lineuptrainer.data.interest.InterestRepository
import com.example.cs2lineuptrainer.data.interest.NoInterests
import com.example.cs2lineuptrainer.data.community.CommunityException
import com.example.cs2lineuptrainer.data.community.CommunityRepository
import com.example.cs2lineuptrainer.domain.CommunityLineup
import com.example.cs2lineuptrainer.domain.MapInfo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Три состояния загрузки. Sealed: экран обязан обработать каждое, и других быть не может.
// Пустой список - это тоже Success (запрос удался, просто лайнапов пока нет).
sealed interface CommunityContentState {
    data object Loading : CommunityContentState
    data class Success(val lineups: List<CommunityLineup>) : CommunityContentState
    data class Error(val message: String) : CommunityContentState
}

// Что сейчас происходит с обновлением из сети. Данные на экране при этом берутся из базы (кэша).
sealed interface RefreshStatus {
    data object Refreshing : RefreshStatus
    data object Done : RefreshStatus
    data class Failed(val message: String) : RefreshStatus
}

// Всё, что нужно экрану: выбранная карта, список, открытый лайнап (null = панель закрыта) и состояние обновления.
// offlineMessage != null: обновить не удалось, но показан ранее сохранённый список.
data class CommunityUiState(
    val map: MapInfo,
    val content: CommunityContentState = CommunityContentState.Loading,
    val selected: CommunityLineup? = null,
    val refreshing: Boolean = false,
    val offlineMessage: String? = null,
    val onlyFavorites: Boolean = false,
)

// Сколько данные считаются свежими: при возвращении на вкладку раньше этого срока запрос не повторяется.
private const val FRESH_MS = 60_000L

@OptIn(ExperimentalCoroutinesApi::class)
class CommunityViewModel(
    private val lineupRepository: LineupRepository,
    private val communityRepository: CommunityRepository,
    private val mapSelection: MapSelection,
    private val clock: () -> Long = System::currentTimeMillis,
    private val interests: InterestRepository = NoInterests,
) : ViewModel() {

    private val refreshStatus = MutableStateFlow<RefreshStatus>(RefreshStatus.Refreshing)
    private val onlyFavorites = MutableStateFlow(false)
    private val selectedId = MutableStateFlow<String?>(null)

    // Растёт на единицу при каждом «Повторить» или «Обновить», чтобы запрос выполнился заново.
    private val reloadCount = MutableStateFlow(0)
    private var lastRefreshAt = 0L

    // Лайнапы выбранной карты из базы. null = база ещё не ответила. При смене карты подписка переключается.
    private val cached: Flow<List<CommunityLineup>?> = mapSelection.selectedMapId.flatMapLatest { mapId ->
        communityRepository.observeLineups(mapId).map<List<CommunityLineup>, List<CommunityLineup>?> { it }
            .onStart { emit(null) }
    }

    val state: StateFlow<CommunityUiState> = combine(
        mapSelection.selectedMapId, cached, refreshStatus, onlyFavorites, selectedId,
    ) { mapId, lineups, status, favoritesOnly, selected ->
        val content = when {
            lineups == null -> CommunityContentState.Loading   // база ещё не ответила
            lineups.isEmpty() && status is RefreshStatus.Failed -> CommunityContentState.Error(status.message)
            lineups.isEmpty() && status is RefreshStatus.Refreshing -> CommunityContentState.Loading
            else -> CommunityContentState.Success(if (favoritesOnly) lineups.filter { it.isFavorite } else lineups)
        }
        CommunityUiState(
            map = lineupRepository.getMap(mapId),
            content = content,
            selected = lineups?.firstOrNull { it.id == selected },
            refreshing = status is RefreshStatus.Refreshing,
            offlineMessage = (status as? RefreshStatus.Failed)?.message?.takeIf { !lineups.isNullOrEmpty() },
            onlyFavorites = favoritesOnly,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = CommunityUiState(lineupRepository.getMap(mapSelection.selectedMapId.value)),
    )

    init {
        viewModelScope.launch {
            // collectLatest отменяет прошлую загрузку, если за это время сменили карту:
            // опоздавший ответ не обновит кэш другой карты.
            combine(mapSelection.selectedMapId, reloadCount) { mapId, _ -> mapId }
                .collectLatest { refresh(it) }
        }
    }

    private suspend fun refresh(mapId: String) {
        refreshStatus.value = RefreshStatus.Refreshing
        lastRefreshAt = clock()
        refreshStatus.value = try {
            communityRepository.refresh(lineupRepository.getMap(mapId))
            RefreshStatus.Done
        } catch (e: CommunityException) {
            RefreshStatus.Failed(e.message ?: "Не удалось загрузить лайнапы")
        }
    }

    // Кнопки «Повторить» (после ошибки) и «Обновить» (посмотреть, не появилось ли новое).
    fun onReload() {
        reloadCount.update { it + 1 }
    }

    // Экран открыт (в том числе при возвращении на вкладку): обновляем, только если данные устарели.
    fun onVisit() {
        if (clock() - lastRefreshAt >= FRESH_MS) onReload()
    }

    fun onLineupSelected(lineup: CommunityLineup) {
        selectedId.value = lineup.id
        viewModelScope.launch { interests.record(lineup.mapId, lineup.grenade, InterestKind.VIEW, lineup.id) }
    }

    fun onDetailsClosed() {
        selectedId.value = null
    }

    fun onFavoritesOnlyChanged(value: Boolean) {
        onlyFavorites.value = value
    }

    fun onFavoriteToggled(lineup: CommunityLineup) {
        viewModelScope.launch { communityRepository.setFavorite(lineup.id, !lineup.isFavorite) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CsApplication
                CommunityViewModel(
                    app.container.lineupRepository,
                    app.container.communityRepository,
                    app.container.mapSelection,
                    interests = app.container.interestRepository,
                )
            }
        }
    }
}
