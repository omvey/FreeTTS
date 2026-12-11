package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.ExportHelper
import com.example.data.VoiceStylePreset
import com.example.ui.KelamViewModel
import com.example.ui.components.ApiKeyStatusRow
import com.example.ui.components.ModelSelectorCard
import com.example.ui.components.SpeedSelectorBar
import com.example.ui.components.WaveformPlayerCard
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.DeepBronze
import com.example.ui.theme.DeepCrimson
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
import java.io.File

@Composable
fun TtsStudioScreen(
    viewModel: KelamViewModel,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isPlaying by viewModel.playerManager.isPlaying.collectAsStateWithLifecycle()
    val currentPosMs by viewModel.playerManager.currentPositionMs.collectAsStateWithLifecycle()
    val playerDurationMs by viewModel.playerManager.durationMs.collectAsStateWithLifecycle()
    val activePlayerPath by viewModel.playerManager.activeFilePath.collectAsStateWithLifecycle()

    val exportMp3Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/mpeg")
    ) { uri ->
        if (uri != null) {
            viewModel.exportCurrentMp3ToUri(uri)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Studio Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(SlateCard)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero),
                    contentDescription = "Latar studio suara dark psikologi",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    ObsidianBg.copy(alpha = 0.94f),
                                    ObsidianBg.copy(alpha = 0.72f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = DeepBronze.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "STUDIO SUARA · SOSMED & PSIKOLOGI",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftAmber,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "KelamSuara",
                            style = MaterialTheme.typography.displaySmall,
                            color = IvoryText
                        )
                        Text(
                            text = "Narasi Bahasa Indonesia · Gaya Sosmed & Analitis",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateText
                        )
                    }
                }
            }

            ApiKeyStatusRow(
                isGeminiReady = uiState.isGeminiConfigured,
                isOpenRouterReady = uiState.isOpenRouterConfigured,
                onOpenSettings = onOpenSettings
            )

            // Single Dedicated Male Voice Persona + Selectable Gaya Sosmed Presets
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(DeepBronze),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RecordVoiceOver,
                                contentDescription = "Karakter suara laki-laki",
                                tint = BurnishedGold,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.voice_persona_name),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = IvoryText
                                )
                                Surface(
                                    color = SlateCardElevated,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "LAKI-LAKI",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SoftAmber,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.voice_persona_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateText
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Preset Suara · Gaya Sosmed",
                            style = MaterialTheme.typography.titleSmall,
                            color = IvoryText
                        )
                        Surface(
                            color = DeepBronze,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = uiState.selectedVoicePreset.categoryTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftAmber,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        viewModel.voicePresets.forEach { preset ->
                            val isSelected = uiState.selectedVoicePreset == preset
                            val presetIcon = when (preset) {
                                VoiceStylePreset.AKRAB -> Icons.Outlined.Forum
                                VoiceStylePreset.HANGAT -> Icons.Outlined.FavoriteBorder
                                VoiceStylePreset.MISTERIUS -> Icons.Outlined.Visibility
                                VoiceStylePreset.INFORMATIF -> Icons.Outlined.Lightbulb
                                VoiceStylePreset.ANALITIS -> Icons.Outlined.Psychology
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.selectVoicePreset(preset) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("voice_preset_${preset.id}"),
                                leadingIcon = {
                                    Icon(
                                        imageVector = presetIcon,
                                        contentDescription = preset.label,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = SlateCardElevated,
                                    labelColor = SlateText,
                                    iconColor = SoftAmber,
                                    selectedContainerColor = BurnishedGold,
                                    selectedLabelColor = ObsidianBg,
                                    selectedLeadingIconColor = ObsidianBg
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

                    Surface(
                        color = MidnightSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.28f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = uiState.selectedVoicePreset.shortDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = IvoryText
                            )
                            Text(
                                text = uiState.selectedVoicePreset.deliveryCue,
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftAmber
                            )
                        }
                    }
                }
            }

            // Explicit Gemini TTS Model Selector (No forced default)
            ModelSelectorCard(
                title = "Model Suara TTS (Gemini)",
                placeholder = "Pilih model TTS yang tersedia...",
                selectedModel = uiState.selectedTtsModel,
                availableModels = uiState.availableTtsModels,
                isLoading = uiState.isLoadingTtsModels,
                onRefreshModels = { viewModel.loadGeminiModels(silentOnEmpty = false) },
                onSelectModel = viewModel::selectTtsModel,
                testTagPrefix = "tts_model"
            )

            // Speed Selector
            SpeedSelectorBar(
                selectedSpeed = uiState.selectedSpeed,
                onSpeedChanged = viewModel::updateSpeed
            )

            // Script Input Card
            Card(
                modifier = Modifier.fillMaxWidth(),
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
                        Text(
                            text = "Naskah Bahasa Indonesia",
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryText
                        )
                        Text(
                            text = "${uiState.scriptText.length} karakter",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedText
                        )
                    }

                    // Quick Social Media & Psychology Script Presets
                    Text(
                        text = "Contoh Naskah Cepat (otomatis pilih gaya suara)",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateText
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        viewModel.presets.forEachIndexed { idx, preset ->
                            AssistChip(
                                onClick = { viewModel.applyPreset(preset) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("preset_chip_$idx"),
                                label = {
                                    Text(
                                        text = preset.title,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = SlateCardElevated,
                                    labelColor = SoftAmber
                                ),
                                border = BorderStroke(1.dp, SubtleBorder)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = uiState.scriptText,
                        onValueChange = viewModel::updateScriptText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tts_script_input"),
                        minLines = 5,
                        maxLines = 10,
                        placeholder = {
                            Text(
                                text = "Tulis atau tempel naskah dark psikologi di sini... Gunakan elipsis (...) untuk micro-pause.",
                                color = MutedText
                            )
                        },
                        trailingIcon = {
                            if (uiState.scriptText.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateScriptText("") }) {
                                    Icon(
                                        imageVector = Icons.Filled.Clear,
                                        contentDescription = "Hapus naskah",
                                        tint = SlateText
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BurnishedGold,
                            unfocusedBorderColor = SubtleBorder,
                            focusedContainerColor = MidnightSurface,
                            unfocusedContainerColor = MidnightSurface,
                            focusedTextColor = IvoryText,
                            unfocusedTextColor = IvoryText,
                            cursorColor = BurnishedGold
                        )
                    )

                    // Optional OpenRouter Polish Model Selector
                    ModelSelectorCard(
                        title = "Model Poles Naskah (OpenRouter)",
                        placeholder = "Pilih model OpenRouter (opsional)...",
                        selectedModel = uiState.selectedPolishModel,
                        availableModels = uiState.availablePolishModels,
                        isLoading = uiState.isLoadingPolishModels,
                        onRefreshModels = viewModel::loadOpenRouterPolishModels,
                        onSelectModel = viewModel::selectPolishModel,
                        testTagPrefix = "polish_model"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.polishScriptWithOpenRouter() },
                            enabled = !uiState.isPolishingScript && !uiState.isGeneratingTts,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("polish_script_button"),
                            border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftAmber)
                        ) {
                            if (uiState.isPolishingScript) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = SoftAmber
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Memoles...")
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Poles Gaya")
                            }
                        }

                        Button(
                            onClick = { viewModel.generateSpeech() },
                            enabled = !uiState.isGeneratingTts && !uiState.isPolishingScript,
                            modifier = Modifier
                                .weight(1.35f)
                                .height(48.dp)
                                .testTag("generate_tts_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BurnishedGold,
                                contentColor = ObsidianBg,
                                disabledContainerColor = DeepBronze,
                                disabledContentColor = SlateText
                            )
                        ) {
                            if (uiState.isGeneratingTts) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = ObsidianBg
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Memproses...")
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.generate_voice_cta),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Error Alert
            AnimatedVisibility(visible = uiState.ttsError != null) {
                uiState.ttsError?.let { errorMsg ->
                    Surface(
                        color = DeepCrimson,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MutedCrimson.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = IvoryText,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = viewModel::clearTtsError) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = "Tutup pesan error",
                                    tint = IvoryText
                                )
                            }
                        }
                    }
                }
            }

            // Audio Player & MP3 Export Card
            AnimatedVisibility(
                visible = uiState.generatedMp3Path != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val mp3Path = uiState.generatedMp3Path
                if (mp3Path != null) {
                    val isThisPlaying = isPlaying && activePlayerPath == mp3Path
                    val posToShow = if (activePlayerPath == mp3Path) currentPosMs else 0L
                    val durToShow = if (activePlayerPath == mp3Path && playerDurationMs > 0L) {
                        playerDurationMs
                    } else {
                        uiState.generatedDurationMs.coerceAtLeast(1L)
                    }

                    WaveformPlayerCard(
                        waveformBars = uiState.waveformBars,
                        isPlaying = isThisPlaying,
                        currentPositionMs = posToShow,
                        durationMs = durToShow,
                        voiceLabel = "Arka · ${uiState.selectedVoicePreset.label}",
                        onTogglePlay = { viewModel.playerManager.togglePlay(mp3Path) },
                        onSeekFraction = { frac -> viewModel.playerManager.seekToFraction(frac) },
                        onExportMp3 = {
                            exportMp3Launcher.launch("kelamsuara_${System.currentTimeMillis()}.mp3")
                        },
                        onShareMp3 = {
                            ExportHelper.shareFile(
                                context = context,
                                file = File(mp3Path),
                                mimeType = "audio/mpeg",
                                chooserTitle = "Bagikan Audio MP3"
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
