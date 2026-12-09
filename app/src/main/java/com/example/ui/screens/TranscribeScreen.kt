package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.network.TranscribeEngine
import com.example.ui.KelamViewModel
import com.example.ui.components.ApiKeyStatusRow
import com.example.ui.components.formatMillis
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.DeepBronze
import com.example.ui.theme.DeepCrimson
import com.example.ui.theme.EmeraldReady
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

@Composable
fun TranscribeScreen(
    viewModel: KelamViewModel,
    onNavigateToTts: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isRecording by viewModel.recorderHelper.isRecording.collectAsStateWithLifecycle()
    val recordingAmplitude by viewModel.recorderHelper.amplitude.collectAsStateWithLifecycle()
    val recordingElapsedMs by viewModel.recorderHelper.elapsedMs.collectAsStateWithLifecycle()

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.loadPickedAudioUri(uri)
        }
    }

    val recordPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceRecording()
        } else {
            viewModel.showMessage("Izin mikrofon diperlukan untuk merekam suara.")
        }
    }

    val downloadTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            viewModel.exportTextToUri(uri, uiState.transcriptText, "Transkrip TXT")
        }
    }

    val downloadSrtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri ->
        if (uri != null) {
            val content = uiState.transcriptSrt.ifBlank { uiState.transcriptText }
            viewModel.exportTextToUri(uri, content, "Subtitle SRT")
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
            // Header
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Transkrip Audio Indonesia",
                    style = MaterialTheme.typography.headlineMedium,
                    color = IvoryText
                )
                Text(
                    text = "Ubah rekaman atau file audio menjadi teks bahasa Indonesia dengan akurasi tinggi, lalu unduh TXT atau SRT.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateText
                )
            }

            ApiKeyStatusRow(
                isGeminiReady = uiState.isGeminiConfigured,
                isOpenRouterReady = uiState.isOpenRouterConfigured,
                onOpenSettings = onOpenSettings
            )

            // Audio Source Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Sumber Audio",
                        style = MaterialTheme.typography.titleMedium,
                        color = IvoryText
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                audioPickerLauncher.launch(arrayOf("audio/*"))
                            },
                            enabled = !isRecording && !uiState.isTranscribing,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("pick_audio_button"),
                            border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftAmber)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.UploadFile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Pilih Audio")
                        }

                        Button(
                            onClick = {
                                if (isRecording) {
                                    viewModel.stopVoiceRecording()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        viewModel.startVoiceRecording()
                                    } else {
                                        recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            enabled = !uiState.isTranscribing,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("record_audio_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecording) MutedCrimson else SlateCardElevated,
                                contentColor = IvoryText
                            )
                        ) {
                            Icon(
                                imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (isRecording) IvoryText else BurnishedGold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isRecording) "Hentikan" else "Rekam Suara")
                        }
                    }

                    // Live Recording Meter
                    AnimatedVisibility(visible = isRecording) {
                        val animAmp by animateFloatAsState(
                            targetValue = recordingAmplitude,
                            animationSpec = tween(70),
                            label = "recAmp"
                        )
                        Surface(
                            color = DeepCrimson.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MutedCrimson.copy(alpha = 0.6f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(MutedCrimson)
                                        )
                                        Text(
                                            text = "Merekam suara...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = IvoryText
                                        )
                                    }
                                    Text(
                                        text = formatMillis(recordingElapsedMs),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SoftAmber
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MidnightSurface)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(animAmp)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(MutedCrimson)
                                    )
                                }
                            }
                        }
                    }

                    // Staged File Badge
                    AnimatedVisibility(visible = uiState.hasStagedAudio && !isRecording) {
                        Surface(
                            color = MidnightSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EmeraldReady.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AudioFile,
                                    contentDescription = "File audio siap",
                                    tint = EmeraldReady
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = uiState.stagedAudioName.orEmpty(),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = IvoryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${uiState.stagedAudioSizeKb} KB · Siap ditranskripsi",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SlateText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Engine Selector Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Mesin Transkripsi AI",
                        style = MaterialTheme.typography.titleMedium,
                        color = IvoryText
                    )
                    TranscribeEngine.entries.forEach { engine ->
                        val selected = uiState.selectedEngine == engine
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.selectTranscribeEngine(engine) }
                                .testTag("engine_${engine.name}"),
                            color = if (selected) DeepBronze.copy(alpha = 0.55f) else MidnightSurface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) BurnishedGold.copy(alpha = 0.65f) else SubtleBorder
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { viewModel.selectTranscribeEngine(engine) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = BurnishedGold,
                                        unselectedColor = SlateText
                                    )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = engine.displayName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) SoftAmber else IvoryText
                                    )
                                    Text(
                                        text = engine.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SlateText
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = { viewModel.transcribeAudio() },
                        enabled = uiState.hasStagedAudio && !isRecording && !uiState.isTranscribing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("start_transcribe_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BurnishedGold,
                            contentColor = ObsidianBg,
                            disabledContainerColor = DeepBronze,
                            disabledContentColor = SlateText
                        )
                    ) {
                        if (uiState.isTranscribing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = ObsidianBg
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mentranskripsi Audio...")
                        } else {
                            Text(
                                text = "Mulai Transkripsi Indonesia",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Error banner
            AnimatedVisibility(visible = uiState.transcriptError != null) {
                uiState.transcriptError?.let { errorMsg ->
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
                            IconButton(onClick = viewModel::clearTranscriptError) {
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

            // Transcript Output & Download Card
            AnimatedVisibility(visible = uiState.transcriptText.isNotEmpty()) {
                val wordCount = uiState.transcriptText.trim()
                    .split(Regex("\\s+"))
                    .count { it.isNotEmpty() }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = SlateCardElevated),
                    border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.45f))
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
                                    text = "Hasil Transkripsi",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = IvoryText
                                )
                                Text(
                                    text = "${uiState.transcriptEngineUsed} · $wordCount kata",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SoftAmber
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(uiState.transcriptText))
                                    viewModel.showMessage("Teks transkrip disalin.")
                                },
                                modifier = Modifier.testTag("copy_transcript_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Salin teks transkrip",
                                    tint = BurnishedGold
                                )
                            }
                        }

                        OutlinedTextField(
                            value = uiState.transcriptText,
                            onValueChange = viewModel::updateTranscriptText,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transcript_output_field"),
                            minLines = 5,
                            maxLines = 12,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BurnishedGold,
                                unfocusedBorderColor = SubtleBorder,
                                focusedContainerColor = MidnightSurface,
                                unfocusedContainerColor = MidnightSurface,
                                focusedTextColor = IvoryText,
                                unfocusedTextColor = IvoryText
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    downloadTxtLauncher.launch("transkrip_${System.currentTimeMillis()}.txt")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("download_txt_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BurnishedGold,
                                    contentColor = ObsidianBg
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("TXT", fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = {
                                    downloadSrtLauncher.launch("subtitle_${System.currentTimeMillis()}.srt")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("download_srt_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftAmber)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Subtitles,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SRT")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.sendTranscriptToTts()
                                onNavigateToTts()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("send_to_tts_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, SubtleBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = IvoryText)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RecordVoiceOver,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = BurnishedGold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Suarakan dengan Narator Dark Psikologi")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
