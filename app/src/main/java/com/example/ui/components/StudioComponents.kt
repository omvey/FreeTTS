package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.network.ModelOption
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.DeepBronze
import com.example.ui.theme.DeepCrimson
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MutedCrimson
import com.example.ui.theme.MutedText
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.SlateText
import com.example.ui.theme.SoftAmber
import com.example.ui.theme.SubtleBorder
import kotlin.math.abs

@Composable
fun ApiKeyStatusRow(
    isGeminiReady: Boolean,
    isOpenRouterReady: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusBadge(
                label = if (isGeminiReady) "Gemini API Aktif" else "Atur Gemini Key",
                isReady = isGeminiReady,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenSettings)
                    .testTag("status_badge_gemini")
            )
            StatusBadge(
                label = if (isOpenRouterReady) "OpenRouter Aktif" else "Atur OpenRouter Key",
                isReady = isOpenRouterReady,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenSettings)
                    .testTag("status_badge_openrouter")
            )
        }
        if (!isGeminiReady || !isOpenRouterReady) {
            Surface(
                onClick = onOpenSettings,
                color = DeepBronze.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.35f)),
                modifier = Modifier.testTag("open_settings_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = "Peringatan API Key",
                        tint = SoftAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Ketuk di sini untuk memasukkan & menyimpan API Key Gemini & OpenRouter di Pengaturan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftAmber
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(
    label: String,
    isReady: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isReady) EmeraldSurface else DeepCrimson.copy(alpha = 0.6f)
    val tintColor = if (isReady) EmeraldReady else MutedCrimson
    Surface(
        modifier = modifier,
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, tintColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Key,
                contentDescription = label,
                tint = tintColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tintColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSelectorCard(
    title: String,
    placeholder: String,
    selectedModel: ModelOption?,
    availableModels: List<ModelOption>,
    isLoading: Boolean,
    onRefreshModels: () -> Unit,
    onSelectModel: (ModelOption) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    var showSheet by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SlateCard),
        border = BorderStroke(
            1.dp,
            if (selectedModel != null) BurnishedGold.copy(alpha = 0.45f) else SubtleBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        tint = BurnishedGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = IvoryText
                    )
                }

                Surface(
                    onClick = {
                        if (!isLoading) onRefreshModels()
                    },
                    color = SlateCardElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.testTag("${testTagPrefix}_refresh")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 2.dp,
                                color = BurnishedGold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Muat ulang model",
                                tint = SoftAmber,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = if (isLoading) "Memuat..." else "Muat Model",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftAmber
                        )
                    }
                }
            }

            Surface(
                onClick = {
                    if (availableModels.isEmpty() && !isLoading) {
                        onRefreshModels()
                    }
                    showSheet = true
                },
                color = MidnightSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (selectedModel == null) BurnishedGold.copy(alpha = 0.35f) else SubtleBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_picker")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedModel?.displayName ?: placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (selectedModel != null) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selectedModel != null) IvoryText else SoftAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (selectedModel != null) {
                                "${selectedModel.id} · ${selectedModel.endpointKind.badge}"
                            } else if (availableModels.isNotEmpty()) {
                                "${availableModels.size} model tersedia — ketuk untuk memilih"
                            } else {
                                "Ketuk untuk memuat & memilih model yang tersedia"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Buka daftar model",
                        tint = BurnishedGold
                    )
                }
            }
        }
    }

    if (showSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val filtered = remember(availableModels, searchQuery) {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) availableModels else availableModels.filter {
                it.id.lowercase().contains(q) ||
                    it.displayName.lowercase().contains(q) ||
                    it.endpointKind.badge.lowercase().contains(q)
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState,
            containerColor = MidnightSurface,
            contentColor = IvoryText
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = IvoryText
                    )
                    Surface(
                        onClick = { if (!isLoading) onRefreshModels() },
                        color = SlateCardElevated,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh",
                                tint = SoftAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Segarkan",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftAmber
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Cari nama atau ID model...", color = MutedText) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = SlateText
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BurnishedGold,
                        unfocusedBorderColor = SubtleBorder,
                        focusedContainerColor = SlateCard,
                        unfocusedContainerColor = SlateCard,
                        focusedTextColor = IvoryText,
                        unfocusedTextColor = IvoryText
                    )
                )

                if (isLoading) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = BurnishedGold
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Mengambil daftar model yang tersedia...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateText
                        )
                    }
                } else if (filtered.isEmpty()) {
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Text(
                            text = if (availableModels.isEmpty()) {
                                "Belum ada model yang termuat. Pastikan API Key sudah diisi di Pengaturan lalu ketuk Segarkan."
                            } else {
                                "Tidak ada model yang cocok dengan \"$searchQuery\"."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateText,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { "${it.endpointKind.name}:${it.id}" }) { model ->
                            val isSelected = selectedModel?.id == model.id &&
                                selectedModel.endpointKind == model.endpointKind
                            Surface(
                                onClick = {
                                    onSelectModel(model)
                                    showSheet = false
                                },
                                color = if (isSelected) DeepBronze.copy(alpha = 0.6f) else SlateCard,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) BurnishedGold else SubtleBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = model.displayName,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isSelected) SoftAmber else IvoryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                color = SlateCardElevated,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = model.endpointKind.badge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SoftAmber,
                                                    modifier = Modifier.padding(
                                                        horizontal = 6.dp,
                                                        vertical = 2.dp
                                                    )
                                                )
                                            }
                                        }
                                        Text(
                                            text = model.id,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SlateText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Terpilih",
                                            tint = BurnishedGold,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SpeedSelectorBar(
    selectedSpeed: Float,
    onSpeedChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val presets = listOf(0.75f, 0.85f, 1.0f, 1.15f, 1.30f)
    val speedMood = when {
        selectedSpeed <= 0.80f -> "Lambat & Penuh Penekanan"
        selectedSpeed < 0.95f -> "Tenang & Mengalir"
        selectedSpeed <= 1.05f -> "Alami · Standar Studio"
        selectedSpeed <= 1.20f -> "Lugas & Retensi Tinggi"
        else -> "Cepat & Dinamis"
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SlateCard),
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Kecepatan Suara",
                        style = MaterialTheme.typography.titleMedium,
                        color = IvoryText
                    )
                    Text(
                        text = speedMood,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftAmber
                    )
                }
                Surface(
                    color = DeepBronze,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = String.format("%.2fx", selectedSpeed),
                        style = MaterialTheme.typography.labelMedium,
                        color = BurnishedGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { preset ->
                    val isSelected = abs(selectedSpeed - preset) < 0.03f
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSpeedChanged(preset) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("speed_chip_${(preset * 100).toInt()}"),
                        label = {
                            Text(
                                text = String.format("%.2fx", preset),
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = SlateCardElevated,
                            labelColor = SlateText,
                            selectedContainerColor = BurnishedGold,
                            selectedLabelColor = ObsidianBg
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = SubtleBorder,
                            selectedBorderColor = BurnishedGold
                        )
                    )
                }
            }

            Slider(
                value = selectedSpeed,
                onValueChange = onSpeedChanged,
                valueRange = 0.65f..1.40f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("speed_slider"),
                colors = SliderDefaults.colors(
                    thumbColor = BurnishedGold,
                    activeTrackColor = BurnishedGold,
                    inactiveTrackColor = SlateCardElevated
                )
            )
        }
    }
}

@Composable
fun WaveformPlayerCard(
    waveformBars: List<Float>,
    isPlaying: Boolean,
    currentPositionMs: Long,
    durationMs: Long,
    onTogglePlay: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onExportMp3: () -> Unit,
    onShareMp3: () -> Unit,
    voiceLabel: String = "Narator Arka",
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val rawProgress = (currentPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 80),
        label = "waveformProgress"
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SlateCardElevated),
        border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Master Audio Siap",
                        style = MaterialTheme.typography.titleMedium,
                        color = IvoryText
                    )
                    Text(
                        text = "Format MP3 · 128 kbps · $voiceLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateText
                    )
                }
                Text(
                    text = "${formatMillis(currentPositionMs)} / ${formatMillis(durationMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = SoftAmber
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(BurnishedGold, SoftAmber))
                        )
                        .clickable(onClick = onTogglePlay)
                        .testTag("play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Jeda audio" else "Putar audio",
                        tint = ObsidianBg,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SlateCard)
                        .border(1.dp, SubtleBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .pointerInput(waveformBars) {
                            detectTapGestures { offset ->
                                val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                onSeekFraction(fraction)
                            }
                        }
                ) {
                    val count = waveformBars.size.coerceAtLeast(1)
                    val gap = 3.dp.toPx()
                    val totalGap = gap * (count - 1)
                    val barWidth = ((size.width - totalGap) / count).coerceAtLeast(2f)
                    val centerY = size.height / 2f

                    waveformBars.forEachIndexed { index, amp ->
                        val barFraction = index.toFloat() / count.toFloat()
                        val isPlayed = barFraction <= animatedProgress
                        val barColor = if (isPlayed) BurnishedGold else SlateText.copy(alpha = 0.35f)
                        val barHeight = (size.height * amp).coerceAtLeast(6f)
                        val x = index * (barWidth + gap)
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, centerY - barHeight / 2f),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onExportMp3,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_mp3_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BurnishedGold,
                        contentColor = ObsidianBg
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Export MP3",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(
                    onClick = onShareMp3,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SlateCard)
                        .border(1.dp, SubtleBorder, RoundedCornerShape(14.dp))
                        .testTag("share_mp3_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Bagikan MP3",
                        tint = IvoryText
                    )
                }
            }
        }
    }
}

fun formatMillis(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format("%02d:%02d", mins, secs)
}
