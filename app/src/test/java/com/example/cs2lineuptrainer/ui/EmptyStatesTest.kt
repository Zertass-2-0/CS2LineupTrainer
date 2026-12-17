package com.example.cs2lineuptrainer.ui

import com.example.cs2lineuptrainer.domain.GrenadeType
import com.example.cs2lineuptrainer.domain.MapInfo
import com.example.cs2lineuptrainer.domain.NamedPoint
import com.example.cs2lineuptrainer.ui.explorer.ExplorerUiState
import com.example.cs2lineuptrainer.ui.explorer.explorerHint
import com.example.cs2lineuptrainer.ui.stats.StatsUiState
import com.example.cs2lineuptrainer.ui.stats.emptyStatsText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Подсказки пустых состояний: экран не должен выглядеть сломанным, когда показывать нечего.
class EmptyStatesTest {

    private val map = MapInfo("m", "Cache", 0)

    @Test
    fun explorer_noGrenadeChosen() {
        assertEquals("Выберите тип гранаты", explorerHint(ExplorerUiState(map)))
    }

    @Test
    fun explorer_grenadeWithoutLineups_explainsAndDoesNotAskForTarget() {
        val hint = explorerHint(ExplorerUiState(map, grenade = GrenadeType.FLASH))
        assertTrue(hint, hint.contains("Flash") && hint.contains("Cache") && hint.contains("нет лайнапов"))
    }

    @Test
    fun explorer_normalFlow() {
        val targets = listOf(NamedPoint("t", "t", 0.1f, 0.1f))
        assertEquals("Выберите цель", explorerHint(ExplorerUiState(map, GrenadeType.SMOKE, targets)))
        assertEquals(
            "Выберите позицию, откуда бросать",
            explorerHint(ExplorerUiState(map, GrenadeType.SMOKE, targets, selectedTargetId = "t")),
        )
    }

    @Test
    fun stats_emptyTextDependsOnFilter() {
        val base = StatsUiState(mapName = "Cache", learned = 0, total = 0, byGrenade = emptyList(), items = emptyList(), filter = null)
        assertEquals("На этой карте пока нет лайнапов", emptyStatsText(base))
        assertTrue(emptyStatsText(base.copy(filter = GrenadeType.HE)).contains("HE"))
    }
}
