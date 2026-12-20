package com.project02.noisemonitor.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project02.noisemonitor.data.BatteryState
import com.project02.noisemonitor.data.DeviceStatus
import com.project02.noisemonitor.data.NoiseMonitorApi
import com.project02.noisemonitor.data.NoisePreset
import com.project02.noisemonitor.data.SessionStats
import com.project02.noisemonitor.ui.theme.MonitorColors
import java.util.Locale
import kotlin.math.roundToInt

private val CardShape = RoundedCornerShape(16.dp)
private val ButtonShape = RoundedCornerShape(14.dp)

@Composable
fun NoiseMonitorScreen(viewModel: NoiseMonitorViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showConnectionDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    val openWifiSettings: () -> Unit = {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
    val connected = state.connectionState == ConnectionState.CONNECTED
    val status = state.status

    Scaffold(
        containerColor = MonitorColors.Paper,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TopBar(
                connectionState = state.connectionState,
                onConnection = { showConnectionDialog = true },
                onWifi = openWifiSettings
            )

            Hero(status = status, connectionState = state.connectionState)

            Notices(
                state = state,
                onWifi = openWifiSettings,
                onRetry = viewModel::retryNow,
                onAddress = { showConnectionDialog = true }
            )

            ActionRow(
                enabled = connected && !state.isSendingAction,
                paused = status?.paused == true,
                onSilence = viewModel::silence,
                onPause = viewModel::togglePause,
                onTest = viewModel::testVoice
            )

            ModeCard(
                selected = state.draftPresetIndex,
                enabled = connected && !state.isSendingAction,
                onSelect = viewModel::selectPreset
            )

            LimitsCard(
                state = state,
                enabled = connected,
                onOrange = viewModel::updateDraftOrange,
                onRed = viewModel::updateDraftRed,
                onVolume = viewModel::updateDraftVolume,
                onCalStep = viewModel::stepDraftCal,
                onCal = viewModel::updateDraftCal,
                onSave = viewModel::applyAndSaveSettings,
                onUndo = viewModel::discardDraftChanges
            )

            SessionCard(
                status = status,
                enabled = connected && !state.isSendingAction,
                onReset = viewModel::resetStats
            )

            Text(
                text = buildString {
                    append("Device address ")
                    append(state.baseUrl.removePrefix("http://"))
                    status?.firmware?.let { append(" · firmware ").append(it) }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MonitorColors.Soft,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showConnectionDialog = true }
                    .padding(vertical = 8.dp),
                textAlign = TextAlign.Center
            )
        }
    }

    if (showConnectionDialog) {
        AddressDialog(
            current = state.baseUrl,
            onDismiss = { showConnectionDialog = false },
            onSave = {
                viewModel.updateBaseUrl(it)
                showConnectionDialog = false
            }
        )
    }
}

// ---------------------------------------------------------------- header + hero

@Composable
private fun TopBar(connectionState: ConnectionState, onConnection: () -> Unit, onWifi: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text("YOHOO QUIET!", style = MaterialTheme.typography.labelMedium, color = MonitorColors.Soft)
            Text("Noise monitor", style = MaterialTheme.typography.headlineSmall, color = MonitorColors.Ink)
        }
        val (dot, label) = when (connectionState) {
            ConnectionState.CONNECTED -> MonitorColors.Quiet to "Connected"
            ConnectionState.CONNECTING -> MonitorColors.Moderate to "Connecting"
            ConnectionState.OFFLINE -> MonitorColors.Loud to "Offline"
        }
        Surface(
            shape = CircleShape,
            color = MonitorColors.Card,
            border = BorderStroke(1.dp, MonitorColors.Line),
            modifier = Modifier
                .clickable(onClickLabel = "Change device address", onClick = onConnection)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Box(Modifier.size(8.dp).background(dot, CircleShape))
                Spacer(Modifier.width(8.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, color = MonitorColors.Ink)
            }
        }
        IconButton(onClick = onWifi) {
            Icon(Icons.Rounded.Wifi, contentDescription = "Open Wi-Fi settings", tint = MonitorColors.Ink)
        }
    }
}

private fun levelColor(word: String): Color = when (word) {
    "MODERATE" -> MonitorColors.Moderate
    "LOUD" -> MonitorColors.Loud
    "PAUSED", "OFFLINE", "CONNECTING" -> MonitorColors.Paused
    else -> MonitorColors.Quiet
}

private fun scalePos(db: Double): Float = ((db - 40.0) / 60.0).toFloat().coerceIn(0f, 1f)

@Composable
private fun Hero(status: DeviceStatus?, connectionState: ConnectionState) {
    val word = when {
        status == null && connectionState == ConnectionState.OFFLINE -> "OFFLINE"
        status == null -> "CONNECTING"
        connectionState == ConnectionState.OFFLINE -> "OFFLINE"
        else -> status.effectiveLevel
    }
    val bg by animateColorAsState(levelColor(word), tween(400), label = "levelColour")
    val fill by animateFloatAsState(status?.db?.let(::scalePos) ?: 0f, tween(500), label = "meter")
    val dbText = status?.db?.roundToInt()?.toString() ?: "--"
    val stateLine = when {
        status == null && connectionState == ConnectionState.OFFLINE -> "Not connected to the device"
        status == null -> "Waiting for the device…"
        connectionState == ConnectionState.OFFLINE -> "Last reading. Not connected."
        !status.measuring && !status.paused -> "${status.state} · not listening"
        else -> status.state
    }

    Surface(shape = CardShape, color = bg, modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .padding(20.dp)
                .semantics(mergeDescendants = true) {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = "$word, about $dbText decibels. $stateLine"
                }
        ) {
            Text(word, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.4.sp), color = Color.White)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(dbText, style = MaterialTheme.typography.displayLarge, color = Color.White)
                Text(
                    " dB",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }
            Text(stateLine, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.92f))
            Spacer(Modifier.height(16.dp))
            Scale(fill = fill, orange = status?.orange ?: 60, red = status?.red ?: 75)
            Spacer(Modifier.height(6.dp))
            Text(
                "Estimated level, not a certified sound meter.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f)
            )
        }
    }
}


@Composable
private fun Scale(fill: Float, orange: Int, red: Int) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val w = maxWidth
        Column {
            Box(Modifier.fillMaxWidth().height(20.dp)) {
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth()
                        .height(10.dp)
                        .background(Color.White.copy(alpha = 0.28f), RoundedCornerShape(5.dp))
                )
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .width(w * fill)
                        .height(10.dp)
                        .background(Color.White, RoundedCornerShape(5.dp))
                )
                for (limit in listOf(orange, red)) {
                    Box(
                        Modifier
                            .offset(x = w * scalePos(limit.toDouble()) - 1.dp)
                            .width(3.dp)
                            .height(20.dp)
                            .background(MonitorColors.Ink, RoundedCornerShape(1.dp))
                    )
                }
            }
            Row(Modifier.fillMaxWidth()) {
                val style = MaterialTheme.typography.bodyMedium
                val c = Color.White.copy(alpha = 0.9f)
                Text("40", style = style, color = c)
                Spacer(Modifier.weight(1f))
                Text("Moderate $orange · Loud $red", style = style, color = c, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("100", style = style, color = c)
            }
        }
    }
}

// ---------------------------------------------------------------- notices

@Composable
private fun Notices(
    state: NoiseMonitorUiState,
    onWifi: () -> Unit,
    onRetry: () -> Unit,
    onAddress: () -> Unit
) {
    val s = state.status
    AnimatedVisibility(state.connectionState == ConnectionState.OFFLINE) {
        Notice(
            title = "Can't reach the noise monitor",
            body = "Connect this phone to the Wi-Fi called NoiseMonitor (password quiet1234). " +
                "If the phone says \"no internet\", choose to stay connected.",
            warn = true
        ) {
            Button(onClick = onWifi, shape = ButtonShape, colors = inkButton()) { Text("Wi-Fi settings") }
            OutlinedButton(onClick = onRetry, shape = ButtonShape, border = inkBorder()) { Text("Try again", color = MonitorColors.Ink) }
            TextButton(onClick = onAddress) { Text("Change address", color = MonitorColors.Ink) }
        }
    }
    if (state.connectionState != ConnectionState.CONNECTED || s == null) return
    when (s.battery) {
        BatteryState.CRITICAL -> Notice(
            "Battery almost empty",
            "Plug in the charger now. Below this level the voice and buzzer may stop working.",
            warn = true
        )
        BatteryState.LOW -> Notice("Battery low", "Plug in the charger soon.", warn = false)
        else -> Unit
    }
    if (s.voiceFault) {
        Notice(
            "The voice did not play",
            "The buzzer still works. Check that the SD card is in and the speaker is connected, then press Test voice.",
            warn = true
        )
    }
    if (!s.saved && !state.hasLocalEdits) {
        Notice("Saving on the device…", "Wait a moment before unplugging it.", warn = false)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Notice(
    title: String,
    body: String,
    warn: Boolean,
    actions: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = CardShape,
        color = if (warn) MonitorColors.WarnBg else MonitorColors.NoteBg,
        border = BorderStroke(1.dp, if (warn) MonitorColors.Loud else MonitorColors.Moderate),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val ink = if (warn) MonitorColors.WarnInk else MonitorColors.NoteInk
            Text(title, style = MaterialTheme.typography.titleMedium, color = ink)
            Text(body, style = MaterialTheme.typography.bodyLarge, color = ink)
            if (actions != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    actions()
                }
            }
        }
    }
}

// ---------------------------------------------------------------- actions + modes

@Composable
private fun inkButton() = ButtonDefaults.buttonColors(
    containerColor = MonitorColors.Ink,
    contentColor = Color.White,
    disabledContainerColor = MonitorColors.Line,
    disabledContentColor = MonitorColors.Soft
)

private fun inkBorder(enabled: Boolean = true) =
    BorderStroke(2.dp, if (enabled) MonitorColors.Ink else MonitorColors.Line)

@Composable
private fun ActionRow(
    enabled: Boolean,
    paused: Boolean,
    onSilence: () -> Unit,
    onPause: () -> Unit,
    onTest: () -> Unit
) {
    Section {
        Button(
            onClick = onSilence,
            enabled = enabled,
            shape = ButtonShape,
            colors = inkButton(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)
        ) { Text("Silence alarm", style = MaterialTheme.typography.titleMedium) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onPause,
                enabled = enabled,
                shape = ButtonShape,
                border = inkBorder(enabled),
                colors = if (paused) ButtonDefaults.outlinedButtonColors(containerColor = MonitorColors.NoteBg) else ButtonDefaults.outlinedButtonColors(),
                modifier = Modifier.weight(1f).heightIn(min = 54.dp)
            ) { Text(if (paused) "Resume" else "Pause", color = MonitorColors.Ink, style = MaterialTheme.typography.labelLarge) }
            OutlinedButton(
                onClick = onTest,
                enabled = enabled,
                shape = ButtonShape,
                border = inkBorder(enabled),
                modifier = Modifier.weight(1f).heightIn(min = 54.dp)
            ) { Text("Test voice", color = MonitorColors.Ink, style = MaterialTheme.typography.labelLarge) }
        }
        Hint(
            if (paused) "Paused: lights and alarms are off until you press Resume."
            else "The device stops listening while the voice or buzzer plays, so it does not hear itself."
        )
    }
}

@Composable
private fun ModeCard(selected: Int, enabled: Boolean, onSelect: (NoisePreset) -> Unit) {
    Section(title = "Mode") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
            NoisePreset.entries.forEach { preset ->
                val on = preset.index == selected
                Surface(
                    shape = ButtonShape,
                    color = if (on) MonitorColors.Ink else MonitorColors.Card,
                    border = BorderStroke(2.dp, if (enabled || on) MonitorColors.Ink else MonitorColors.Line),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 64.dp)
                        .clickable(enabled = enabled, onClickLabel = "Use ${preset.label} mode") { onSelect(preset) }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                    ) {
                        val ink = if (on) Color.White else MonitorColors.Ink
                        Text(preset.label, style = MaterialTheme.typography.labelLarge, color = ink, textAlign = TextAlign.Center)
                        Text(
                            if (preset == NoisePreset.CUSTOM) "your own" else "${preset.orange} / ${preset.red}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (on) Color.White.copy(alpha = 0.8f) else MonitorColors.Soft
                        )
                    }
                }
            }
        }
        Hint("Numbers are the moderate / loud limits in dB.")
    }
}

// ---------------------------------------------------------------- limits

@Composable
private fun LimitsCard(
    state: NoiseMonitorUiState,
    enabled: Boolean,
    onOrange: (Int) -> Unit,
    onRed: (Int) -> Unit,
    onVolume: (Int) -> Unit,
    onCalStep: (Double) -> Unit,
    onCal: (Double) -> Unit,
    onSave: () -> Unit,
    onUndo: () -> Unit
) {
    var showCal by rememberSaveable { mutableStateOf(false) }
    Section(title = "Limits and voice") {
        LabeledSlider(
            label = "Moderate limit", value = "${state.draftOrange} dB",
            current = state.draftOrange, range = NoiseMonitorViewModel.MIN_ORANGE..NoiseMonitorViewModel.MAX_ORANGE,
            color = MonitorColors.Moderate, enabled = enabled, onChange = onOrange
        )
        LabeledSlider(
            label = "Loud limit", value = "${state.draftRed} dB",
            current = state.draftRed, range = NoiseMonitorViewModel.MIN_RED..NoiseMonitorViewModel.MAX_RED,
            color = MonitorColors.Loud, enabled = enabled, onChange = onRed
        )
        Hint("The voice plays after 2 seconds above the loud limit. The loud limit stays at least 5 dB above the moderate limit.")
        LabeledSlider(
            label = "Voice volume", value = if (state.draftVolume == 0) "Off" else "${state.draftVolume}",
            current = state.draftVolume, range = NoiseMonitorViewModel.MIN_VOLUME..NoiseMonitorViewModel.MAX_VOLUME,
            color = MonitorColors.Ink, enabled = enabled, onChange = onVolume
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showCal = !showCal }
                .padding(vertical = 6.dp)
        ) {
            Text("Calibration", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(String.format(Locale.US, "%+.1f dB", state.draftCal), style = MaterialTheme.typography.labelLarge, color = MonitorColors.Soft)
            Icon(
                if (showCal) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (showCal) "Hide calibration" else "Show calibration"
            )
        }
        AnimatedVisibility(showCal) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(-1.0, -0.5, 0.5, 1.0).forEach { step ->
                        OutlinedButton(
                            onClick = { onCalStep(step) },
                            enabled = enabled,
                            shape = ButtonShape,
                            border = inkBorder(enabled),
                            modifier = Modifier.weight(1f)
                        ) { Text(String.format(Locale.US, "%+.1f", step), color = MonitorColors.Ink) }
                    }
                }
                Slider(
                    value = state.draftCal.toFloat(),
                    onValueChange = { onCal(it.toDouble()) },
                    valueRange = NoiseMonitorViewModel.MIN_CAL.toFloat()..NoiseMonitorViewModel.MAX_CAL.toFloat(),
                    enabled = enabled,
                    colors = sliderColors(MonitorColors.Ink)
                )
                Hint(
                    "Hold a sound meter next to the device with a steady sound. " +
                        "New offset = offset + (meter reading − device reading). Mic reading now: ${state.status?.vpp ?: "--"}."
                )
            }
        }

        AnimatedVisibility(state.hasLocalEdits) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onSave,
                    enabled = enabled && !state.isSendingAction,
                    shape = ButtonShape,
                    colors = inkButton(),
                    modifier = Modifier.weight(1f).heightIn(min = 54.dp)
                ) { Text("Save", style = MaterialTheme.typography.titleMedium) }
                OutlinedButton(
                    onClick = onUndo,
                    shape = ButtonShape,
                    border = inkBorder(),
                    modifier = Modifier.weight(1f).heightIn(min = 54.dp)
                ) { Text("Undo changes", color = MonitorColors.Ink) }
            }
        }
    }
}

@Composable
private fun sliderColors(color: Color) = SliderDefaults.colors(
    thumbColor = color,
    activeTrackColor = color,
    inactiveTrackColor = MonitorColors.Line,
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
    disabledActiveTickColor = Color.Transparent,
    disabledInactiveTickColor = Color.Transparent
)

@Composable
private fun LabeledSlider(
    label: String,
    value: String,
    current: Int,
    range: IntRange,
    color: Color,
    enabled: Boolean,
    onChange: (Int) -> Unit
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.titleMedium, color = color)
        }
        Slider(
            value = current.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first - 1).coerceAtLeast(0),
            enabled = enabled,
            colors = sliderColors(color),
            modifier = Modifier.semantics { contentDescription = "$label, $value" }
        )
    }
}

// ---------------------------------------------------------------- battery + session

private fun duration(seconds: Long): String {
    val m = seconds / 60
    return if (m < 60) "${m}m" else "${m / 60}h ${m % 60}m"
}

@Composable
private fun SessionCard(status: DeviceStatus?, enabled: Boolean, onReset: () -> Unit) {
    Section(title = "Battery and this session") {
        if (status != null && status.firmware == null) {
            Hint("Update the device to firmware 2.0 to see the battery and the session counts here.")
            return@Section
        }
        val stats: SessionStats? = status?.stats
        val (batteryBig, batterySmall) = when {
            status == null -> "--" to "Battery"
            status.batteryPct == null -> "USB" to "No battery reading"
            else -> "${status.batteryPct}%" to buildString {
                append(String.format(Locale.US, "Battery · %.2f V", status.batteryV ?: 0.0))
                if (status.battery == BatteryState.FULL) append(" · full or charging")
            }
        }
        val batteryColor = when (status?.battery) {
            BatteryState.CRITICAL -> MonitorColors.Loud
            BatteryState.LOW -> MonitorColors.Moderate
            else -> MonitorColors.Ink
        }
        StatRow(
            Stat(batteryBig, batterySmall, batteryColor),
            Stat(stats?.peakDb?.let { "${it.roundToInt()} dB" } ?: "--", "Loudest reading")
        )
        StatRow(
            Stat("${stats?.voiceWarnings ?: 0}", "Voice warnings"),
            Stat("${stats?.buzzerAlerts ?: 0}", "Buzzer alarms")
        )
        StatRow(
            Stat(duration(stats?.loudS ?: 0), "Time loud", MonitorColors.Loud),
            Stat(duration(stats?.moderateS ?: 0), "Time moderate", MonitorColors.Moderate)
        )
        if (stats != null) {
            Hint("Counting for ${duration(stats.countingS)}. Silenced ${stats.silenced} ${if (stats.silenced == 1) "time" else "times"}. Counts clear when the device restarts.")
        }
        OutlinedButton(
            onClick = onReset,
            enabled = enabled && stats != null,
            shape = ButtonShape,
            border = inkBorder(enabled && stats != null),
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
        ) { Text("Reset counts", color = MonitorColors.Ink) }
    }
}

private data class Stat(val big: String, val small: String, val color: Color = MonitorColors.Ink)

@Composable
private fun StatRow(a: Stat, b: Stat) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for (s in listOf(a, b)) {
            Column(
                Modifier
                    .weight(1f)
                    .background(MonitorColors.Paper, RoundedCornerShape(12.dp))
                    .padding(12.dp)
                    .semantics(mergeDescendants = true) {}
            ) {
                Text(s.big, style = MaterialTheme.typography.headlineSmall, color = s.color)
                Text(s.small, style = MaterialTheme.typography.bodyMedium, color = MonitorColors.Soft)
            }
        }
    }
}

// ---------------------------------------------------------------- shared bits

@Composable
private fun Section(title: String? = null, content: @Composable () -> Unit) {
    Surface(
        shape = CardShape,
        color = MonitorColors.Card,
        border = BorderStroke(1.dp, MonitorColors.Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            }
            content()
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MonitorColors.Soft)
}

@Composable
private fun AddressDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(current.removePrefix("http://")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MonitorColors.Card,
        title = { Text("Device address") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Leave this at 192.168.4.1 unless the device was set up on another network.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MonitorColors.Soft
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    label = { Text("Address") }
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(text) }, colors = inkButton(), shape = ButtonShape) { Text("Connect") }
        },
        dismissButton = {
            TextButton(onClick = { onSave(NoiseMonitorApi.DEFAULT_BASE_URL) }) {
                Text("Reset to default", color = MonitorColors.Ink)
            }
        }
    )
}
