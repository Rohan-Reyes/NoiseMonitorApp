package com.project02.noisemonitor.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project02.noisemonitor.data.DeviceStatus
import com.project02.noisemonitor.data.NoiseMonitorApi
import com.project02.noisemonitor.data.NoisePreset
import com.project02.noisemonitor.ui.theme.MonitorColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun NoiseMonitorScreen(viewModel: NoiseMonitorViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showConnectionDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val openWifiSettings = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        Unit
    }

    Scaffold(
        containerColor = MonitorColors.Canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HeaderBar(
                connectionState = state.connectionState,
                baseUrl = state.baseUrl,
                onOpenConnectionDialog = { showConnectionDialog = true },
                onOpenWifiSettings = openWifiSettings
            )

            AnimatedVisibility(
                visible = state.status?.voiceFault == true,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                VoiceFaultBanner()
            }

            AnimatedVisibility(
                visible = state.connectionState == ConnectionState.OFFLINE,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                OfflineGuidanceCard(
                    baseUrl = state.baseUrl,
                    errorMessage = state.errorMessage,
                    onOpenWifiSettings = openWifiSettings,
                    onRetry = viewModel::retryNow,
                    onEditIp = { showConnectionDialog = true }
                )
            }

            LiveMeterCard(
                status = state.status,
                connectionState = state.connectionState,
                orangeLimit = state.status?.orange ?: state.draftOrange,
                redLimit = state.status?.red ?: state.draftRed
            )

            QuickControlBar(
                isConnected = state.connectionState == ConnectionState.CONNECTED,
                isPaused = state.status?.paused == true,
                isSending = state.isSendingAction,
                onSilence = viewModel::silence,
                onTogglePause = viewModel::togglePause,
                onTestVoice = viewModel::testVoice
            )

            ModePresetsCard(
                selectedPresetIndex = state.draftPresetIndex,
                enabled = state.connectionState == ConnectionState.CONNECTED && !state.isSendingAction,
                onSelectPreset = viewModel::selectPreset
            )

            SettingsCard(
                state = state,
                onOrangeChange = viewModel::updateDraftOrange,
                onRedChange = viewModel::updateDraftRed,
                onVolumeChange = viewModel::updateDraftVolume,
                onCalChange = viewModel::updateDraftCal,
                onCalStep = viewModel::stepDraftCal,
                onApplyAndSave = viewModel::applyAndSaveSettings,
                onDiscard = viewModel::discardDraftChanges
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showConnectionDialog) {
        DeviceConnectionDialog(
            currentUrl = state.baseUrl,
            onDismiss = { showConnectionDialog = false },
            onSaveUrl = { newUrl ->
                viewModel.updateBaseUrl(newUrl)
                showConnectionDialog = false
            },
            onOpenWifiSettings = {
                showConnectionDialog = false
                openWifiSettings()
            }
        )
    }
}

@Composable
private fun HeaderBar(
    connectionState: ConnectionState,
    baseUrl: String,
    onOpenConnectionDialog: () -> Unit,
    onOpenWifiSettings: () -> Unit
) {
    val dotColor by animateColorAsState(
        targetValue = when (connectionState) {
            ConnectionState.CONNECTED -> MonitorColors.QuietGreen
            ConnectionState.CONNECTING -> MonitorColors.ModerateAmber
            ConnectionState.OFFLINE -> MonitorColors.LoudRed
        },
        label = "connectionDot"
    )
    val pillLabel = when (connectionState) {
        ConnectionState.CONNECTED -> "Connected"
        ConnectionState.CONNECTING -> "Connecting…"
        ConnectionState.OFFLINE -> "Offline"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = MonitorColors.AccentSky,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Noise Monitor",
                    style = MaterialTheme.typography.titleLarge,
                    color = MonitorColors.TextPrimary
                )
            }
            Text(
                text = "Yohoo Quiet Edition · ${baseUrl.removePrefix("http://")}",
                style = MaterialTheme.typography.labelMedium,
                color = MonitorColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MonitorColors.SurfaceElevated,
                border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f)),
                modifier = Modifier.clickable(onClick = onOpenConnectionDialog)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = pillLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MonitorColors.TextPrimary
                    )
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit device IP",
                        tint = MonitorColors.TextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            FilledTonalIconButton(
                onClick = onOpenWifiSettings,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MonitorColors.SurfaceElevated,
                    contentColor = MonitorColors.AccentSky
                ),
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = "Open Android Wi-Fi Settings",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun VoiceFaultBanner() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF3F1D0D),
        border = BorderStroke(1.dp, MonitorColors.ModerateAmber.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MonitorColors.ModerateAmber,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Voice / SD Card Fault Detected",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFFEF3C7)
                )
                Text(
                    text = "DFPlayer Mini reported an audio or microSD error. Check speaker wiring and SD card tracks (0001.mp3).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFFDE68A)
                )
            }
        }
    }
}

@Composable
private fun OfflineGuidanceCard(
    baseUrl: String,
    errorMessage: String?,
    onOpenWifiSettings: () -> Unit,
    onRetry: () -> Unit,
    onEditIp: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF281218),
        border = BorderStroke(1.dp, MonitorColors.LoudRed.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = null,
                    tint = MonitorColors.LoudRed
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cannot reach Noise Monitor",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFFEE2E2)
                    )
                    Text(
                        text = "Join Wi-Fi \"NoiseMonitor\" (pass: quiet1234) or verify IP ($baseUrl).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFFECACA)
                    )
                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFCA5A5),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenWifiSettings,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MonitorColors.ActionVoice,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Wi-Fi Settings", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onEditIp,
                    border = BorderStroke(1.dp, MonitorColors.BorderSubtle),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text("IP", color = MonitorColors.TextPrimary)
                }

                OutlinedButton(
                    onClick = onRetry,
                    border = BorderStroke(1.dp, MonitorColors.BorderSubtle),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Retry",
                        tint = MonitorColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveMeterCard(
    status: DeviceStatus?,
    connectionState: ConnectionState,
    orangeLimit: Int,
    redLimit: Int
) {
    val effectiveLevel = when {
        connectionState != ConnectionState.CONNECTED || status == null -> "OFFLINE"
        status.paused -> "PAUSED"
        else -> status.level.uppercase()
    }

    val levelColor by animateColorAsState(
        targetValue = when (effectiveLevel) {
            "QUIET" -> MonitorColors.QuietGreen
            "MODERATE" -> MonitorColors.ModerateAmber
            "LOUD" -> MonitorColors.LoudRed
            "PAUSED" -> MonitorColors.PausedSlate
            else -> MonitorColors.TextMuted
        },
        animationSpec = tween(durationMillis = 300),
        label = "levelColor"
    )

    val dbValue = status?.db
    val minScale = 30f
    val maxScale = 105f
    val rawFraction = if (dbValue != null && connectionState == ConnectionState.CONNECTED) {
        ((dbValue.toFloat() - minScale) / (maxScale - minScale)).coerceIn(0f, 1f)
    } else {
        0f
    }

    val animatedFraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dbBarFraction"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MonitorColors.SurfaceCard,
        border = BorderStroke(1.5.dp, levelColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = levelColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, levelColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = effectiveLevel,
                        style = MaterialTheme.typography.labelLarge,
                        color = levelColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MonitorColors.SurfaceElevated,
                    border = BorderStroke(1.dp, MonitorColors.BorderSubtle)
                ) {
                    Text(
                        text = status?.state ?: if (connectionState == ConnectionState.CONNECTING) "Connecting" else "Disconnected",
                        style = MaterialTheme.typography.labelMedium,
                        color = MonitorColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val readout = when {
                    connectionState != ConnectionState.CONNECTED || status == null -> "--.- dB"
                    dbValue == null -> "Settling…"
                    else -> String.format(Locale.US, "≈ %.1f dB", dbValue)
                }
                Text(
                    text = readout,
                    style = MaterialTheme.typography.displayLarge,
                    color = if (connectionState == ConnectionState.CONNECTED) {
                        MonitorColors.TextPrimary
                    } else {
                        MonitorColors.TextMuted
                    }
                )
            }

            // Animated level bar with Moderate & Loud threshold markers
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                ) {
                    val trackWidth = maxWidth
                    val orangeFrac = ((orangeLimit - minScale) / (maxScale - minScale)).coerceIn(0f, 1f)
                    val redFrac = ((redLimit - minScale) / (maxScale - minScale)).coerceIn(0f, 1f)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(11.dp))
                            .background(MonitorColors.SurfaceElevated)
                            .border(1.dp, MonitorColors.BorderSubtle, RoundedCornerShape(11.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedFraction)
                                .clip(RoundedCornerShape(11.dp))
                                .background(levelColor)
                        )
                    }

                    // Moderate threshold tick
                    Box(
                        modifier = Modifier
                            .offset(x = (trackWidth * orangeFrac) - 1.5.dp)
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(MonitorColors.ModerateAmber)
                    )

                    // Loud threshold tick
                    Box(
                        modifier = Modifier
                            .offset(x = (trackWidth * redFrac) - 1.5.dp)
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(MonitorColors.LoudRed)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("30 dB", style = MaterialTheme.typography.labelMedium, color = MonitorColors.TextMuted)
                    Text(
                        "Mod $orangeLimit · Loud $redLimit dB",
                        style = MaterialTheme.typography.labelMedium,
                        color = MonitorColors.TextSecondary
                    )
                    Text("105 dB", style = MaterialTheme.typography.labelMedium, color = MonitorColors.TextMuted)
                }
            }

            HorizontalDivider(color = MonitorColors.BorderSubtle.copy(alpha = 0.7f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TelemetryItem(label = "Mode", value = status?.preset ?: "—")
                TelemetryItem(label = "Mic Vpp", value = status?.let { "${it.vpp} mV" } ?: "—")
                TelemetryItem(label = "Volume", value = status?.let { "${it.volume}/30" } ?: "—")
                TelemetryItem(
                    label = "Cal",
                    value = status?.let {
                        val sign = if (it.cal >= 0) "+" else ""
                        String.format(Locale.US, "%s%.1f", sign, it.cal)
                    } ?: "—"
                )
            }
        }
    }
}

@Composable
private fun TelemetryItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MonitorColors.TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MonitorColors.TextPrimary
        )
    }
}

@Composable
private fun QuickControlBar(
    isConnected: Boolean,
    isPaused: Boolean,
    isSending: Boolean,
    onSilence: () -> Unit,
    onTogglePause: () -> Unit,
    onTestVoice: () -> Unit
) {
    val enabled = isConnected && !isSending
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionButton(
                label = "Silence / Reset",
                icon = Icons.AutoMirrored.Rounded.VolumeOff,
                containerColor = MonitorColors.ActionSilence,
                enabled = enabled,
                onClick = onSilence,
                modifier = Modifier.weight(1f)
            )
            QuickActionButton(
                label = if (isPaused) "Resume" else "Pause",
                icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                containerColor = if (isPaused) MonitorColors.ActionResume else MonitorColors.ActionPause,
                enabled = enabled,
                onClick = onTogglePause,
                modifier = Modifier.weight(1f)
            )
        }

        QuickActionButton(
            label = "Test \"Yohoo, Quiet!\"",
            icon = Icons.Rounded.Campaign,
            containerColor = MonitorColors.ActionVoice,
            enabled = enabled,
            onClick = onTestVoice,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = Color.White,
            disabledContainerColor = containerColor.copy(alpha = 0.30f),
            disabledContentColor = Color.White.copy(alpha = 0.55f)
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 15.dp),
        modifier = modifier.height(56.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModePresetsCard(
    selectedPresetIndex: Int,
    enabled: Boolean,
    onSelectPreset: (NoisePreset) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MonitorColors.SurfaceCard,
        border = BorderStroke(1.dp, MonitorColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Mode Presets",
                style = MaterialTheme.typography.titleMedium,
                color = MonitorColors.TextPrimary
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NoisePreset.entries.forEach { preset ->
                    val selected = selectedPresetIndex == preset.index
                    FilterChip(
                        selected = selected,
                        enabled = enabled,
                        onClick = { onSelectPreset(preset) },
                        label = {
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = preset.thresholdSubtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) {
                                        Color(0xFFBAE6FD)
                                    } else {
                                        MonitorColors.TextSecondary
                                    }
                                )
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MonitorColors.SurfaceElevated,
                            labelColor = MonitorColors.TextPrimary,
                            selectedContainerColor = Color(0xFF0C4A6E),
                            selectedLabelColor = Color.White,
                            disabledContainerColor = MonitorColors.SurfaceElevated.copy(alpha = 0.5f),
                            disabledLabelColor = MonitorColors.TextMuted
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = enabled,
                            selected = selected,
                            borderColor = MonitorColors.BorderSubtle,
                            selectedBorderColor = MonitorColors.AccentSky,
                            borderWidth = 1.dp,
                            selectedBorderWidth = 1.5.dp
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    state: NoiseMonitorUiState,
    onOrangeChange: (Int) -> Unit,
    onRedChange: (Int) -> Unit,
    onVolumeChange: (Int) -> Unit,
    onCalChange: (Double) -> Unit,
    onCalStep: (Double) -> Unit,
    onApplyAndSave: () -> Unit,
    onDiscard: () -> Unit
) {
    val isConnected = state.connectionState == ConnectionState.CONNECTED

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MonitorColors.SurfaceCard,
        border = BorderStroke(
            width = if (state.hasUnsavedChanges) 1.5.dp else 1.dp,
            color = if (state.hasUnsavedChanges) {
                MonitorColors.ModerateAmber.copy(alpha = 0.65f)
            } else {
                MonitorColors.BorderSubtle
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = MonitorColors.AccentSky,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Thresholds & Audio",
                        style = MaterialTheme.typography.titleMedium,
                        color = MonitorColors.TextPrimary
                    )
                }

                if (state.hasUnsavedChanges) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MonitorColors.ModerateAmber.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, MonitorColors.ModerateAmber.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "Unsaved changes",
                            style = MaterialTheme.typography.labelMedium,
                            color = MonitorColors.ModerateAmber,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else if (state.status?.saved == true && isConnected) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MonitorColors.QuietGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Saved",
                            style = MaterialTheme.typography.labelMedium,
                            color = MonitorColors.QuietGreen
                        )
                    }
                }
            }

            // Moderate Limit (40..95 dB)
            LabeledSliderRow(
                title = "Moderate Limit",
                valueText = "${state.draftOrange} dB",
                accentColor = MonitorColors.ModerateAmber,
                value = state.draftOrange.toFloat(),
                valueRange = NoiseMonitorViewModel.MIN_ORANGE.toFloat()..NoiseMonitorViewModel.MAX_ORANGE.toFloat(),
                steps = (NoiseMonitorViewModel.MAX_ORANGE - NoiseMonitorViewModel.MIN_ORANGE) - 1,
                onValueChange = { onOrangeChange(it.roundToInt()) }
            )

            // Loud Limit (45..100 dB, >= orange + 5)
            LabeledSliderRow(
                title = "Loud Limit",
                subtitle = "Min ${state.draftOrange + NoiseMonitorViewModel.MIN_GAP} dB (Moderate + 5 dB)",
                valueText = "${state.draftRed} dB",
                accentColor = MonitorColors.LoudRed,
                value = state.draftRed.toFloat(),
                valueRange = NoiseMonitorViewModel.MIN_RED.toFloat()..NoiseMonitorViewModel.MAX_RED.toFloat(),
                steps = (NoiseMonitorViewModel.MAX_RED - NoiseMonitorViewModel.MIN_RED) - 1,
                onValueChange = { onRedChange(it.roundToInt()) }
            )

            HorizontalDivider(color = MonitorColors.BorderSubtle.copy(alpha = 0.6f))

            // Voice Volume (0..30)
            LabeledSliderRow(
                title = "Voice Volume",
                valueText = "${state.draftVolume} / 30",
                accentColor = MonitorColors.AccentSky,
                leadingIcon = Icons.AutoMirrored.Rounded.VolumeUp,
                value = state.draftVolume.toFloat(),
                valueRange = NoiseMonitorViewModel.MIN_VOLUME.toFloat()..NoiseMonitorViewModel.MAX_VOLUME.toFloat(),
                steps = NoiseMonitorViewModel.MAX_VOLUME - 1,
                onValueChange = { onVolumeChange(it.roundToInt()) }
            )

            HorizontalDivider(color = MonitorColors.BorderSubtle.copy(alpha = 0.6f))

            // Calibration Offset (-40.0..+80.0 dB, 0.5 step)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Calibration Offset",
                            style = MaterialTheme.typography.labelLarge,
                            color = MonitorColors.TextPrimary
                        )
                        Text(
                            text = "-40.0 to +80.0 dB (0.5 dB step)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MonitorColors.TextSecondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = { onCalStep(-0.5) },
                            enabled = state.draftCal > NoiseMonitorViewModel.MIN_CAL,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MonitorColors.SurfaceElevated,
                                contentColor = MonitorColors.TextPrimary
                            ),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease calibration 0.5 dB", modifier = Modifier.size(18.dp))
                        }

                        val sign = if (state.draftCal >= 0) "+" else ""
                        Text(
                            text = String.format(Locale.US, "%s%.1f dB", sign, state.draftCal),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = MonitorColors.AccentSky
                        )

                        FilledTonalIconButton(
                            onClick = { onCalStep(0.5) },
                            enabled = state.draftCal < NoiseMonitorViewModel.MAX_CAL,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MonitorColors.SurfaceElevated,
                                contentColor = MonitorColors.TextPrimary
                            ),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase calibration 0.5 dB", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Slider(
                    value = state.draftCal.toFloat(),
                    onValueChange = { onCalChange(it.toDouble()) },
                    valueRange = NoiseMonitorViewModel.MIN_CAL.toFloat()..NoiseMonitorViewModel.MAX_CAL.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = MonitorColors.AccentSky,
                        activeTrackColor = MonitorColors.AccentSky,
                        inactiveTrackColor = MonitorColors.SurfaceElevated
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.hasLocalEdits) {
                    OutlinedButton(
                        onClick = onDiscard,
                        enabled = !state.isSendingAction,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MonitorColors.BorderSubtle),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Reset", color = MonitorColors.TextSecondary)
                    }
                }

                Button(
                    onClick = onApplyAndSave,
                    enabled = isConnected && !state.isSendingAction,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.hasUnsavedChanges) {
                            MonitorColors.ModerateAmber
                        } else {
                            MonitorColors.AccentSky
                        },
                        contentColor = Color(0xFF09121F),
                        disabledContainerColor = MonitorColors.SurfaceElevated,
                        disabledContentColor = MonitorColors.TextMuted
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    if (state.isSendingAction) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = Color(0xFF09121F)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Saving…", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (state.hasUnsavedChanges) "Apply & Save Changes" else "Apply & Save",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledSliderRow(
    title: String,
    valueText: String,
    accentColor: Color,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MonitorColors.TextPrimary
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MonitorColors.TextSecondary
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accentColor.copy(alpha = 0.16f)
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = MonitorColors.SurfaceElevated,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun DeviceConnectionDialog(
    currentUrl: String,
    onDismiss: () -> Unit,
    onSaveUrl: (String) -> Unit,
    onOpenWifiSettings: () -> Unit
) {
    var urlText by remember(currentUrl) { mutableStateOf(currentUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MonitorColors.SurfaceCard,
        title = {
            Text(
                text = "Device Connection",
                color = MonitorColors.TextPrimary,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Connect your phone to the ESP32 Wi-Fi hotspot:\nSSID: NoiseMonitor  ·  Pass: quiet1234",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MonitorColors.TextSecondary
                )

                OutlinedTextField(
                    value = urlText,
                    onValueChange = { urlText = it },
                    label = { Text("Device Base URL / IP") },
                    placeholder = { Text(NoiseMonitorApi.DEFAULT_BASE_URL) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = { urlText = NoiseMonitorApi.DEFAULT_BASE_URL }) {
                        Text("Reset to 192.168.4.1")
                    }
                    TextButton(onClick = onOpenWifiSettings) {
                        Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Wi-Fi Settings")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveUrl(urlText) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MonitorColors.AccentSky,
                    contentColor = Color(0xFF09121F)
                )
            ) {
                Text("Save & Connect", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MonitorColors.TextSecondary)
            }
        }
    )
}
