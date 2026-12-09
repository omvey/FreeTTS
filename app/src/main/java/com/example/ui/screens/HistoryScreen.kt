package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.HistoryEntity
import com.example.data.network.SrtFormatter
import com.example.ui.HistoryFilter
import com.example.ui.KelamViewModel
import com.example.ui.components.formatMillis
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.DeepBronze
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedCrimson
import com.example.ui.theme.MutedText
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.SlateText
import com.example.ui.theme.SoftAmber
import com.example.ui.theme.SubtleBorder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    viewModel: KelamViewModel,
    onReuseInTts: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val allItems by viewModel.historyItems.collectAsStateWithLifecycle()
    val isPlaying by viewModel.playerManager.isPlaying.collectAsStateWithLifecycle()
    val activePath by viewModel.playerManager.activeFilePath.collectAsStateWithLifecycle()

    var pendingExportMp3Path by remember { mutableStateOf<String?>(null) }
    var pendingExportText by remember { mutableStateOf<String?>(null) }

    val mp3ExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/mpeg")
    ) { uri ->
        val path = pendingExportMp3Path
        if (uri != null && path != null) {
            viewModel.exportCurrentMp3ToUri(uri, overridePath = path)
        }
        pendingExportMp3Path = null
    }

    val srtExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri ->
        val content = pendingExportText
        if (uri != null && content != null) {
            viewModel.exportTextToUri(uri, content, "File SRT")
        }
        pendingExportText = null
    }

    val filtered = remember(allItems, uiState.historyFilter) {
        when (uiState.historyFilter) {
            HistoryFilter.ALL -> allItems
            HistoryFilter.TTS -> allItems.filter { it.type == "TTS" }
            HistoryFilter.TRANSCRIPT -> allItems.filter { it.type == "TRANSCRIPT" }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Riwayat Studio Lokal",
                    style = MaterialTheme.typography.headlineMedium,
                    color = IvoryText
                )
                Text(
                    text = "Tersimpan aman di perangkat Anda tanpa akun Google.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateText
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryFilter.entries.forEach { filter ->
                    val selected = uiState.historyFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.updateHistoryFilter(filter) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("history_filter_${filter.name}"),
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = SlateCard,
                            labelColor = SlateText,
                            selectedContainerColor = BurnishedGold,
                            selectedLabelColor = ObsidianBg
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = SubtleBorder,
                            selectedBorderColor = BurnishedGold
                        )
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(SlateCard),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = "Riwayat kosong",
                                tint = BurnishedGold,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Text(
                            text = "Belum ada riwayat",
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryText
                        )
                        Text(
                            text = "Hasil suara MP3 dan transkripsi bahasa Indonesia akan tersimpan otomatis di sini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateText
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        HistoryItemCard(
                            item = item,
                            isPlaying = isPlaying && activePath == item.audioFilePath,
                            onPlayToggle = { viewModel.loadHistoryAudioIntoPlayer(item) },
                            onExportMp3 = {
                                item.audioFilePath?.let { path ->
                                    pendingExportMp3Path = path
                                    mp3ExportLauncher.launch("kelamsuara_${item.id}.mp3")
                                }
                            },
                            onDownloadSrt = {
                                pendingExportText = item.srtContent?.takeIf { it.isNotBlank() } ?: item.contentText
                                srtExportLauncher.launch("transkrip_${item.id}.srt")
                            },
                            onCopy = {
                                val textToCopy = if (item.type == "TRANSCRIPT") {
                                    item.srtContent?.takeIf { it.isNotBlank() } ?: item.contentText
                                } else {
                                    item.contentText
                                }
                                clipboard.setText(AnnotatedString(textToCopy))
                                viewModel.showMessage(
                                    if (item.type == "TRANSCRIPT") "SRT disalin ke papan klip." else "Teks disalin ke papan klip."
                                )
                            },
                            onReuseInTts = {
                                val plain = if (item.type == "TRANSCRIPT") {
                                    item.contentText.ifBlank {
                                        SrtFormatter.extractPlainTextFromSrt(item.srtContent.orEmpty())
                                    }
                                } else {
                                    item.contentText
                                }
                                onReuseInTts(plain)
                            },
                            onDelete = { viewModel.deleteHistoryItem(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryItemCard(
    item: HistoryEntity,
    isPlaying: Boolean,
    onPlayToggle: () -> Unit,
    onExportMp3: () -> Unit,
    onDownloadSrt: () -> Unit,
    onCopy: () -> Unit,
    onReuseInTts: () -> Unit,
    onDelete: () -> Unit
) {
    val dateLabel = remember(item.createdAt) {
        SimpleDateFormat("dd MMM, HH:mm", Locale("id", "ID")).format(Date(item.createdAt))
    }
    val isTts = item.type == "TTS"

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SlateCard),
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (isTts) DeepBronze else SlateCardElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isTts) Icons.Filled.GraphicEq else Icons.Outlined.Description,
                        contentDescription = item.type,
                        tint = if (isTts) BurnishedGold else SoftAmber,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = IvoryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.engineUsed} · $dateLabel" + if (isTts && item.durationMs > 0) " · ${formatMillis(item.durationMs)}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Hapus riwayat",
                        tint = MutedCrimson
                    )
                }
            }

            Text(
                text = item.contentText,
                style = MaterialTheme.typography.bodyMedium,
                color = SlateText,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isTts && item.audioFilePath != null) {
                    Surface(
                        onClick = onPlayToggle,
                        color = BurnishedGold,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Jeda" else "Putar",
                                tint = ObsidianBg,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPlaying) "Jeda" else "Putar",
                                style = MaterialTheme.typography.labelLarge,
                                color = ObsidianBg
                            )
                        }
                    }

                    Surface(
                        onClick = onExportMp3,
                        color = SlateCardElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "Simpan MP3",
                                tint = SoftAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "MP3",
                                style = MaterialTheme.typography.labelLarge,
                                color = SoftAmber
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = onDownloadSrt,
                        color = BurnishedGold,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "Unduh SRT",
                                tint = ObsidianBg,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "SRT",
                                style = MaterialTheme.typography.labelLarge,
                                color = ObsidianBg
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Salin teks",
                        tint = MutedText
                    )
                }

                IconButton(onClick = onReuseInTts) {
                    Icon(
                        imageVector = Icons.Filled.RecordVoiceOver,
                        contentDescription = "Buka di TTS Studio",
                        tint = BurnishedGold
                    )
                }
            }
        }
    }
}
