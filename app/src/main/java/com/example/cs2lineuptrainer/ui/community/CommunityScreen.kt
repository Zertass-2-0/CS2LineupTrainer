package com.example.cs2lineuptrainer.ui.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.cs2lineuptrainer.domain.CommunityLineup
import com.example.cs2lineuptrainer.ui.components.RadarClip

// Обёртка: берёт состояние из ViewModel и передаёт в «глупый» CommunityContent.
@Composable
fun CommunityScreen(viewModel: CommunityViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CommunityContent(
        state = state,
        onReload = viewModel::onReload,
        onLineupSelected = viewModel::onLineupSelected,
        onDetailsClosed = viewModel::onDetailsClosed,
        modifier = modifier,
    )
}

// Рисует одно из трёх состояний загрузки, а поверх - панель с подробностями выбранного лайнапа.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityContent(
    state: CommunityUiState,
    onReload: () -> Unit,
    onLineupSelected: (CommunityLineup) -> Unit,
    onDetailsClosed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        when (val content = state.content) {
            CommunityContentState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

            is CommunityContentState.Error -> ErrorMessage(content.message, onReload, Modifier.align(Alignment.Center))

            is CommunityContentState.Success ->
                LineupGrid(state.map.name, content.lineups, onReload, onLineupSelected)
        }
    }

    state.selected?.let { lineup ->
        ModalBottomSheet(
            onDismissRequest = onDetailsClosed,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            CommunityDetails(lineup, state.map.radar)
        }
    }
}

@Composable
private fun ErrorMessage(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Button(onClick = onRetry) { Text("Повторить") }
    }
}

// Сетка карточек: сколько колонок помещается, столько и будет (в портрете одна, в альбоме две-три).
@Composable
private fun LineupGrid(
    mapName: String,
    lineups: List<CommunityLineup>,
    onReload: () -> Unit,
    onLineupSelected: (CommunityLineup) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 300.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Комьюнити: $mapName",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onReload) { Text("Обновить") }
            }
        }
        if (lineups.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Для этой карты пока нет комьюнити-лайнапов", style = MaterialTheme.typography.bodyLarge)
            }
        }
        items(lineups, key = { it.id }) { lineup ->
            CommunityCard(lineup, onClick = { onLineupSelected(lineup) })
        }
    }
}

@Composable
private fun CommunityCard(lineup: CommunityLineup, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        RemoteImage(lineup.imageUrl, Modifier.fillMaxWidth())
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(lineup.title, style = MaterialTheme.typography.titleMedium)
            Text(
                "${lineup.grenade.label} · за ${lineup.side.name} · ${lineup.area.label}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text("Бросок: ${lineup.throwType.label}", style = MaterialTheme.typography.bodyMedium)
            Text("Автор: ${lineup.author}", style = MaterialTheme.typography.labelMedium)
        }
    }
}

// Картинка по ссылке (загружает и кэширует Coil). Пока грузится, не загрузилась или ссылки нет - серый прямоугольник.
@Composable
private fun RemoteImage(url: String, modifier: Modifier = Modifier) {
    val empty = ColorPainter(MaterialTheme.colorScheme.surfaceVariant)
    AsyncImage(
        model = url.ifBlank { null },
        contentDescription = null,
        placeholder = empty,
        error = empty,
        fallback = empty,
        contentScale = ContentScale.Fit,
        modifier = modifier.aspectRatio(16f / 9f),
    )
}

// Подробности: большая картинка, способ броска, описание и откуда бросать.
@Composable
private fun CommunityDetails(lineup: CommunityLineup, radar: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // widthIn: в альбоме картинки не растягиваются на всю ширину и помещаются по высоте.
        Column(
            modifier = Modifier.widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(lineup.title, style = MaterialTheme.typography.titleLarge)
            RemoteImage(lineup.imageUrl, Modifier.fillMaxWidth())
            Text("Бросок: ${lineup.throwType.label}", style = MaterialTheme.typography.titleMedium)
            if (lineup.description.isNotBlank()) {
                Text(lineup.description, style = MaterialTheme.typography.bodyMedium)
            }
            Text("Откуда бросать:", style = MaterialTheme.typography.titleMedium)
            RadarClip(radar = radar, center = lineup.origin)
            Text("Автор: ${lineup.author}", style = MaterialTheme.typography.labelMedium)
        }
    }
}
