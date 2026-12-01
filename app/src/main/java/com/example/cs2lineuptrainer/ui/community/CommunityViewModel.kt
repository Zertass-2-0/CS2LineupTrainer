package com.example.cs2lineuptrainer.ui.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cs2lineuptrainer.CsApplication
import com.example.cs2lineuptrainer.data.LineupRepository
import com.example.cs2lineuptrainer.data.MapSelection
import com.example.cs2lineuptrainer.data.community.CommunityException
import com.example.cs2lineuptrainer.data.community.CommunityRepository
import com.example.cs2lineuptrainer.domain.CommunityLineup
import com.example.cs2lineuptrainer.domain.MapInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Три состояния загрузки. Sealed: экран обязан обработать каждое, и других быть не может.
// Пустой список - это тоже Success (запрос удался, просто лайнапов пока нет).
sealed interface CommunityContentState {
    data object Loading : CommunityContentState
    data class Success(val lineups: List<CommunityLineup>) : CommunityContentState
    data class Error(val message: String) : CommunityContentState
}

// Всё, что нужно экрану: выбранная карта, состояние загрузки и открытый лайнап (null = панель закрыта).
data class CommunityUiState(
    val map: MapInfo,
    val content: CommunityContentState = CommunityContentState.Loading,
    val selected: CommunityLineup? = null,
)

class CommunityViewModel(
    private val lineupRepository: LineupRepository,
    private val communityRepository: CommunityRepository,
    mapSelection: MapSelection,
) : ViewModel() {

    private val _state = MutableStateFlow(
        CommunityUiState(lineupRepository.getMap(mapSelection.selectedMapId.value)),
    )
    val state: StateFlow<CommunityUiState> = _state.asStateFlow()

    // Растёт на единицу при каждом «Повторить» или «Обновить», чтобы запрос выполнился заново.
    private val reloadCount = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            // collectLatest отменяет прошлую загрузку, если за это время сменили карту:
            // опоздавший ответ не покажет лайнапы другой карты.
            combine(mapSelection.selectedMapId, reloadCount) { mapId, _ -> mapId }
                .collectLatest { load(it) }
        }
    }

    private suspend fun load(mapId: String) {
        val map = lineupRepository.getMap(mapId)
        _state.value = CommunityUiState(map)
        val content = try {
            CommunityContentState.Success(communityRepository.getLineups(map))
        } catch (e: CommunityException) {
            CommunityContentState.Error(e.message ?: "Не удалось загрузить лайнапы")
        }
        _state.update { it.copy(content = content) }
    }

    // Кнопки «Повторить» (после ошибки) и «Обновить» (посмотреть, не появилось ли новое).
    fun onReload() {
        reloadCount.update { it + 1 }
    }

    fun onLineupSelected(lineup: CommunityLineup) {
        _state.update { it.copy(selected = lineup) }
    }

    fun onDetailsClosed() {
        _state.update { it.copy(selected = null) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CsApplication
                CommunityViewModel(
                    app.container.lineupRepository,
                    app.container.communityRepository,
                    app.container.mapSelection,
                )
            }
        }
    }
}
