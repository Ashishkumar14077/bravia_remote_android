package com.ashish.braviaremote.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Input
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.ashish.braviaremote.protocol.CastMediaState
import com.ashish.braviaremote.protocol.KeyDirection
import com.ashish.braviaremote.protocol.RemoteKeys
import com.ashish.braviaremote.protocol.TvUiState

private enum class RemoteTab(val label: String, val icon: ImageVector) {
    REMOTE("Remote", Icons.Rounded.SettingsRemote),
    MEDIA("Media", Icons.Rounded.MusicNote),
    APPS("Apps", Icons.Rounded.Apps),
}

@Composable
fun RemoteScreen(vm: RemoteViewModel) {
    val state by vm.state.collectAsState()
    val cast by vm.castMedia.collectAsState()
    val sonyContent by vm.sonyContent.collectAsState()
    val discovered by vm.discoveredTvs.collectAsState()
    val scanning by vm.isScanning.collectAsState()
    val hwVol by vm.hwVolKeys.collectAsState()
    val haptics by vm.hapticsEnabled.collectAsState()
    val showDiag by vm.showDiagnostics.collectAsState()
    val voiceRate by vm.voiceSampleRate.collectAsState()
    val sonyPsk by vm.sonyPsk.collectAsState()
    val tvMac by vm.tvMac.collectAsState()
    val accentTheme by vm.accentTheme.collectAsState()

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var tab by remember { mutableStateOf(RemoteTab.REMOTE) }
    var showSettings by remember { mutableStateOf(false) }
    var showKeyboard by remember { mutableStateOf(false) }
    var showNumpad by remember { mutableStateOf(false) }
    var showInputs by remember { mutableStateOf(false) }
    var pairCode by remember { mutableStateOf("") }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) vm.sendKey(RemoteKeys.VOICE_ASSIST, KeyDirection.SHORT)
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun buzz(long: Boolean = false) {
        if (!haptics) return
        haptic.performHapticFeedback(if (long) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
    }

    fun pressKey(key: Int, dir: Int = KeyDirection.SHORT) {
        buzz(dir == KeyDirection.START_LONG)
        vm.sendKey(key, dir)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0E131F), BraviaColors.Bg, Color(0xFF07090D)))
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        // Compact friendly top header
        TopHeader(
            state = state,
            sonyContent = sonyContent,
            onSettingsClick = {
                showSettings = true
                vm.startDiscovery()
            }
        )

        // Friendly toast/banner
        val bannerText = state.errorMessage ?: state.statusMessage
        AnimatedVisibility(visible = !bannerText.isNullOrBlank()) {
            val isErr = state.errorMessage != null
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isErr) Color(0x28EF4444) else Color(0x243B82F6))
                    .border(
                        1.dp,
                        if (isErr) Color(0x55EF4444) else Color(0x553B82F6),
                        RoundedCornerShape(14.dp)
                    )
                    .clickable { vm.clearBanner() }
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Text(
                    text = bannerText.orEmpty(),
                    color = if (isErr) Color(0xFFFECACA) else Color(0xFFDBEAFE),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Smooth voice listening indicator
        AnimatedVisibility(visible = state.voiceListening) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x26EF4444))
                    .border(1.dp, Color(0x55EF4444), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (showDiag) {
                        val kb = "%.1f".format(state.voiceBytesSent / 1024f)
                        "Listening… $kb KB · ${state.voiceChunksSent} ch · peak ${state.voicePeak}"
                    } else {
                        "Listening… release mic when done"
                    },
                    color = Color(0xFFFECACA),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                LinearProgressIndicator(
                    progress = { state.voiceLevel.coerceIn(0.06f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = BraviaColors.Danger,
                    trackColor = Color(0x33FFFFFF)
                )
            }
        }

        // Main scrollable content area
        Box(modifier = Modifier.weight(1f)) {
            if (!state.paired) {
                OnboardingCard(
                    state = state,
                    discovered = discovered.map { it.name to it.host },
                    scanning = scanning,
                    onScan = { vm.startDiscovery() },
                    onSelectTv = { vm.setHost(it) },
                    onPair = { vm.startPairing() }
                )
            } else {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "tabSwitch"
                ) { current ->
                    when (current) {
                        RemoteTab.REMOTE -> RemoteTabContent(
                            state = state,
                            cast = cast,
                            onPower = { buzz(); vm.togglePower() },
                            onInput = { buzz(); showInputs = true },
                            onSettings = { buzz(); vm.openTvSettings() },
                            onMute = { buzz(); vm.toggleMute() },
                            onKey = ::pressKey,
                            onPlayPause = { buzz(); vm.mediaPlayPause() },
                            onKeyboard = { buzz(); showKeyboard = true },
                            onNumpad = { buzz(); showNumpad = true },
                            onMicTap = { pressKey(RemoteKeys.VOICE_ASSIST) },
                            onMicHoldStart = {
                                buzz(long = true)
                                if (hasMicPermission()) vm.startVoiceHold()
                                else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onMicHoldEnd = { vm.stopVoiceHold() }
                        )
                        RemoteTab.MEDIA -> MediaTabContent(
                            state = state,
                            cast = cast,
                            sonyContent = sonyContent,
                            onPlayPause = { buzz(); vm.mediaPlayPause() },
                            onStop = { buzz(); vm.mediaStop() },
                            onSeekRel = { secs -> buzz(); vm.mediaSeekRelative(secs) },
                            onSeekHoldStart = { fwd -> buzz(long = true); vm.startMediaHoldSeek(fwd) },
                            onSeekHoldEnd = { fwd -> vm.stopMediaHoldSeek(fwd) },
                            onSeekTo = { secs -> vm.mediaSeekTo(secs) },
                            onPrev = { pressKey(RemoteKeys.MEDIA_PREVIOUS) },
                            onNext = { pressKey(RemoteKeys.MEDIA_NEXT) },
                            onSetVolume = { vm.setDirectVolume(it) },
                            onVolStep = { delta -> pressKey(if (delta > 0) RemoteKeys.VOLUME_UP else RemoteKeys.VOLUME_DOWN) },
                            onMute = { buzz(); vm.toggleMute() },
                            onKey = ::pressKey,
                            onSony = { name, fb -> buzz(); vm.sendSonyCommand(name, fallbackKey = fb) },
                            onOpenTvSettings = { buzz(); vm.openTvSettings() }
                        )
                        RemoteTab.APPS -> AppsTabContent(
                            onLaunchApp = { uri -> buzz(); vm.launchApp(uri) },
                            onHome = { pressKey(RemoteKeys.HOME) },
                            onSonyInput = { ircc, key -> buzz(); vm.sendSonyInput(ircc, key) },
                            onKey = ::pressKey,
                        )
                    }
                }
            }
        }

        // Sleek floating bottom navigation bar with globally reachable Back button
        if (state.paired) {
            BottomNavBar(
                current = tab,
                onBackShort = { pressKey(RemoteKeys.BACK, KeyDirection.SHORT) },
                onBackLongStart = { pressKey(RemoteKeys.BACK, KeyDirection.START_LONG) },
                onBackLongEnd = { pressKey(RemoteKeys.BACK, KeyDirection.END_LONG) },
                onSelect = {
                    buzz()
                    tab = it
                    if (it == RemoteTab.MEDIA) vm.refreshMediaNow()
                }
            )
        }
    }

    // Pairing Dialog
    if (state.pairingActive) {
        AlertDialog(
            onDismissRequest = { vm.cancelPairing() },
            containerColor = BraviaColors.ShellTop,
            title = { Text("Enter TV Code", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Type the 6-character code shown on your Sony TV screen.",
                        color = BraviaColors.Muted,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = pairCode,
                        onValueChange = { pairCode = it.uppercase().take(6) },
                        singleLine = true,
                        placeholder = { Text("A1B2C3") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    state.errorMessage?.let {
                        Text(it, color = BraviaColors.Danger, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { vm.submitPairingCode(pairCode); pairCode = "" },
                    enabled = pairCode.length == 6
                ) { Text("Connect") }
            },
            dismissButton = {
                TextButton(onClick = { pairCode = ""; vm.cancelPairing() }) { Text("Cancel") }
            }
        )
    }

    // Native Android Keyboard Dialog (auto-focuses phone's built-in keyboard)
    if (showKeyboard) {
        var text by remember { mutableStateOf("") }
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
        AlertDialog(
            onDismissRequest = { showKeyboard = false },
            containerColor = BraviaColors.ShellTop,
            title = { Text("Type on TV", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { updated ->
                            vm.sendLiveDiff(text, updated)
                            text = updated
                        },
                        singleLine = true,
                        placeholder = { Text("Start typing…") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { pressKey(RemoteKeys.ENTER); text = "" },
                            onDone = { pressKey(RemoteKeys.ENTER); text = "" }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                    Text(
                        text = if (state.imeOpen) "TV search box is ready" else "Select a text box on TV, then type",
                        color = if (state.imeOpen) BraviaColors.Ok else BraviaColors.Muted,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { pressKey(RemoteKeys.DEL) }) {
                            Icon(Icons.AutoMirrored.Rounded.Backspace, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete")
                        }
                        OutlinedButton(onClick = { pressKey(RemoteKeys.ENTER) }) {
                            Text("Search")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showKeyboard = false }) { Text("Done") }
            }
        )
    }

    // Number Pad Dialog
    if (showNumpad) {
        AlertDialog(
            onDismissRequest = { showNumpad = false },
            containerColor = BraviaColors.ShellTop,
            title = { Text("Number Pad", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9)).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { d ->
                                Button(
                                    onClick = { pressKey(RemoteKeys.digit(d)) },
                                    modifier = Modifier.weight(1f).height(50.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BraviaColors.Button)
                                ) { Text("$d", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { pressKey(RemoteKeys.LAST_CHANNEL) },
                            modifier = Modifier.weight(1f).height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BraviaColors.Surface)
                        ) { Text("LAST", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = { pressKey(RemoteKeys.digit(0)) },
                            modifier = Modifier.weight(1f).height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BraviaColors.Button)
                        ) { Text("0", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = { pressKey(RemoteKeys.ENTER) },
                            modifier = Modifier.weight(1f).height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BraviaColors.Accent)
                        ) { Text("OK", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNumpad = false }) { Text("Done") }
            }
        )
    }

    // Input Source Sheet Dialog
    if (showInputs) {
        AlertDialog(
            onDismissRequest = { showInputs = false },
            containerColor = BraviaColors.ShellTop,
            title = { Text("TV Inputs", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("HDMI 1" to ("Hdmi1" to RemoteKeys.HDMI_1), "HDMI 2" to ("Hdmi2" to RemoteKeys.HDMI_2)).forEach { (label, pair) ->
                            Button(
                                onClick = { buzz(); vm.sendSonyInput(pair.first, pair.second); showInputs = false },
                                modifier = Modifier.weight(1f).height(46.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BraviaColors.Button)
                            ) { Text(label, fontWeight = FontWeight.Bold) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("HDMI 3" to ("Hdmi3" to RemoteKeys.HDMI_3), "HDMI 4" to ("Hdmi4" to RemoteKeys.HDMI_4)).forEach { (label, pair) ->
                            Button(
                                onClick = { buzz(); vm.sendSonyInput(pair.first, pair.second); showInputs = false },
                                modifier = Modifier.weight(1f).height(46.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BraviaColors.Button)
                            ) { Text(label, fontWeight = FontWeight.Bold) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { buzz(); vm.sendSonyInput("Tv", RemoteKeys.GUIDE); showInputs = false },
                            modifier = Modifier.weight(1f).height(42.dp)
                        ) { Text("Live TV") }
                        OutlinedButton(
                            onClick = { buzz(); vm.sendSonyInput("Input", RemoteKeys.TV_INPUT); showInputs = false },
                            modifier = Modifier.weight(1f).height(42.dp)
                        ) { Text("All Inputs") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showInputs = false }) { Text("Close") }
            }
        )
    }

    // Friendly Settings Dialog (Advanced section collapsed by default!)
    if (showSettings) {
        var ipInput by remember { mutableStateOf(state.host) }
        var pskInput by remember { mutableStateOf(sonyPsk) }
        var macInput by remember { mutableStateOf(tvMac) }
        var showAdvanced by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { vm.stopDiscovery(); showSettings = false },
            containerColor = BraviaColors.ShellTop,
            title = { Text("Settings", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Theme Color", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BraviaColors.Muted)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AccentTheme.entries.forEach { theme ->
                            val selected = theme == accentTheme
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(theme.color)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else Color(0x33FFFFFF),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        buzz()
                                        vm.setAccentTheme(theme)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = theme.label,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = BraviaColors.Border)
                    OutlinedTextField(
                        value = ipInput,
                        onValueChange = { ipInput = it },
                        label = { Text("TV Address (IP)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pskInput,
                        onValueChange = { pskInput = it },
                        label = { Text("Sony IP Control Key (PSK)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Quick discovered TVs
                    if (discovered.isNotEmpty()) {
                        Text("Found on Wi-Fi", fontSize = 11.sp, color = BraviaColors.Muted)
                        discovered.forEach { tv ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BraviaColors.Surface)
                                    .clickable { ipInput = tv.host }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(tv.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(tv.host, fontSize = 11.sp, color = BraviaColors.Muted)
                            }
                        }
                    } else if (scanning) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                            Text("Searching Wi-Fi for TVs…", fontSize = 12.sp, color = BraviaColors.Muted)
                        }
                    }

                    HorizontalDivider(color = BraviaColors.Border)

                    SettingToggle("Phone volume buttons control TV", hwVol) { vm.toggleHwVolumeKeys(it) }
                    SettingToggle("Button vibration feedback", haptics) { vm.toggleHaptics(it) }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { vm.stopDiscovery(); showSettings = false; vm.startPairing() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Re-pair TV", fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = { vm.setTvMac(macInput); vm.wakeTv() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Wake TV", fontSize = 12.sp) }
                    }

                    // Collapsible Advanced section
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showAdvanced = !showAdvanced }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Advanced", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BraviaColors.Muted)
                        Icon(
                            if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = BraviaColors.Muted
                        )
                    }
                    AnimatedVisibility(visible = showAdvanced) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = macInput,
                                onValueChange = { macInput = it },
                                label = { Text("TV MAC (Wake-on-LAN)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Voice quality", fontSize = 13.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(8000 to "8 kHz", 16000 to "16 kHz").forEach { (r, label) ->
                                        Button(
                                            onClick = { vm.setVoiceSampleRate(r) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            modifier = Modifier.height(30.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (voiceRate == r) BraviaColors.Accent else BraviaColors.Button
                                            )
                                        ) { Text(label, fontSize = 11.sp) }
                                    }
                                }
                            }
                            SettingToggle("Show voice diagnostics", showDiag) { vm.toggleDiagnostics(it) }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.setHost(ipInput)
                    vm.setTvMac(macInput)
                    vm.setSonyPsk(pskInput)
                    vm.stopDiscovery()
                    showSettings = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { vm.stopDiscovery(); showSettings = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun TopHeader(
    state: TvUiState,
    sonyContent: String?,
    onSettingsClick: () -> Unit,
) {
    val dotColor = when {
        state.connected -> BraviaColors.Ok
        state.pairingActive || state.paired -> BraviaColors.Warn
        else -> BraviaColors.Danger
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(dotColor))
                Text(
                    text = if (state.deviceModel.isNotBlank()) "Sony ${state.deviceModel}" else "Sony BRAVIA",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = BraviaColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val sub = when {
                !state.paired -> "Ready to pair"
                !state.connected -> "Asleep or reconnecting…"
                state.currentAppName.isNotBlank() -> state.currentAppName
                !sonyContent.isNullOrBlank() -> sonyContent
                else -> "Connected"
            }
            Text(
                text = sub,
                fontSize = 12.sp,
                color = BraviaColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 17.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(BraviaColors.Card)
                .border(1.dp, BraviaColors.Border, CircleShape)
                .clickable { onSettingsClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = BraviaColors.Text, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun OnboardingCard(
    state: TvUiState,
    discovered: List<Pair<String, String>>,
    scanning: Boolean,
    onScan: () -> Unit,
    onSelectTv: (String) -> Unit,
    onPair: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(BraviaColors.Card)
                .border(1.dp, BraviaColors.Border, RoundedCornerShape(28.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(BraviaColors.AccentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Tv, contentDescription = null, tint = BraviaColors.Accent, modifier = Modifier.size(32.dp))
            }
            Text("Connect to Your TV", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                "Make sure your phone and Sony TV are on the same Wi-Fi network. A 6-character code will appear on your TV.",
                fontSize = 13.sp,
                color = BraviaColors.Muted,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onPair,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Pair TV (${state.host})", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onScan,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (scanning) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Scanning Wi-Fi…")
                } else {
                    Icon(Icons.Rounded.WifiFind, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Find TVs on Wi-Fi")
                }
            }
            discovered.forEach { (name, host) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BraviaColors.Surface)
                        .clickable { onSelectTv(host) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(host, color = BraviaColors.Muted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun RemoteTabContent(
    state: TvUiState,
    cast: CastMediaState,
    onPower: () -> Unit,
    onInput: () -> Unit,
    onSettings: () -> Unit,
    onMute: () -> Unit,
    onKey: (Int, Int) -> Unit,
    onPlayPause: () -> Unit,
    onKeyboard: () -> Unit,
    onNumpad: () -> Unit,
    onMicTap: () -> Unit,
    onMicHoldStart: () -> Unit,
    onMicHoldEnd: () -> Unit,
) {
    val isMuted = state.volumeMuted || cast.volumeMuted
    val volLabel = when {
        isMuted -> "MUTE"
        state.volumeMax > 0 -> "${state.volumeLevel}"
        cast.available -> "${(cast.volumeLevel * 100).toInt()}%"
        else -> "VOL"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Remote card shell
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(Brush.verticalGradient(listOf(BraviaColors.ShellTop, BraviaColors.ShellBottom)))
                .border(1.dp, BraviaColors.Border, RoundedCornerShape(32.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar: Power · Input · Settings · Mute
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircleActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.PowerSettingsNew,
                    label = "Power",
                    tint = Color.White,
                    bg = Color(0xFFDC2626),
                    onClick = onPower
                )
                CircleActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.AutoMirrored.Rounded.Input,
                    label = "Input",
                    onClick = onInput
                )
                CircleActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Settings,
                    label = "Settings",
                    onClick = onSettings
                )
                CircleActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.AutoMirrored.Rounded.VolumeOff,
                    label = if (isMuted) "Muted" else "Mute",
                    bg = if (isMuted) Color(0xFFCA8A04) else BraviaColors.Button,
                    onClick = onMute
                )
            }

            // Sculpted Hero D-Pad
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularDpad(onKey = onKey)
            }

            // Primary thumb row: Back · Hero Mic · Home
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RemoteKeyButton(
                    modifier = Modifier.weight(1f),
                    height = 50.dp,
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    onShort = { onKey(RemoteKeys.BACK, KeyDirection.SHORT) },
                    onLongStart = { onKey(RemoteKeys.BACK, KeyDirection.START_LONG) },
                    onLongEnd = { onKey(RemoteKeys.BACK, KeyDirection.END_LONG) },
                )
                MicHoldButton(
                    modifier = Modifier.weight(1.15f),
                    listening = state.voiceListening,
                    onTap = onMicTap,
                    onHoldStart = onMicHoldStart,
                    onHoldEnd = onMicHoldEnd
                )
                RemoteKeyButton(
                    modifier = Modifier.weight(1f),
                    height = 50.dp,
                    icon = Icons.Rounded.Home,
                    onShort = { onKey(RemoteKeys.HOME, KeyDirection.SHORT) },
                    onLongStart = { onKey(RemoteKeys.HOME, KeyDirection.START_LONG) },
                    onLongEnd = { onKey(RemoteKeys.HOME, KeyDirection.END_LONG) },
                )
            }

            // Ergonomic Volume · Play/Menu/Guide · Channel Rockers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RockerControl(
                    modifier = Modifier.weight(1f),
                    label = volLabel,
                    onPlus = { onKey(RemoteKeys.VOLUME_UP, KeyDirection.SHORT) },
                    onPlusHoldStart = { onKey(RemoteKeys.VOLUME_UP, KeyDirection.START_LONG) },
                    onPlusHoldEnd = { onKey(RemoteKeys.VOLUME_UP, KeyDirection.END_LONG) },
                    onMinus = { onKey(RemoteKeys.VOLUME_DOWN, KeyDirection.SHORT) },
                    onMinusHoldStart = { onKey(RemoteKeys.VOLUME_DOWN, KeyDirection.START_LONG) },
                    onMinusHoldEnd = { onKey(RemoteKeys.VOLUME_DOWN, KeyDirection.END_LONG) },
                )
                Column(
                    modifier = Modifier.weight(0.95f),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    RemoteKeyButton(
                        modifier = Modifier.fillMaxWidth(),
                        height = 44.dp,
                        icon = if (cast.playerState == "PLAYING") Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        containerColor = BraviaColors.AccentSoft,
                        onShort = onPlayPause
                    )
                    RemoteKeyButton(
                        modifier = Modifier.fillMaxWidth(),
                        height = 40.dp,
                        icon = Icons.Rounded.Menu,
                        onShort = { onKey(RemoteKeys.MENU, KeyDirection.SHORT) }
                    )
                    RemoteKeyButton(
                        modifier = Modifier.fillMaxWidth(),
                        height = 40.dp,
                        icon = Icons.Rounded.Tv,
                        onShort = { onKey(RemoteKeys.GUIDE, KeyDirection.SHORT) }
                    )
                }
                RockerControl(
                    modifier = Modifier.weight(1f),
                    label = "CH",
                    onPlus = { onKey(RemoteKeys.CHANNEL_UP, KeyDirection.SHORT) },
                    onPlusHoldStart = { onKey(RemoteKeys.CHANNEL_UP, KeyDirection.START_LONG) },
                    onPlusHoldEnd = { onKey(RemoteKeys.CHANNEL_UP, KeyDirection.END_LONG) },
                    onMinus = { onKey(RemoteKeys.CHANNEL_DOWN, KeyDirection.SHORT) },
                    onMinusHoldStart = { onKey(RemoteKeys.CHANNEL_DOWN, KeyDirection.START_LONG) },
                    onMinusHoldEnd = { onKey(RemoteKeys.CHANNEL_DOWN, KeyDirection.END_LONG) },
                )
            }

            // Bottom quick tools strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmallToolButton(Modifier.weight(1f), Icons.Rounded.Keyboard, "Type", onKeyboard)
                SmallToolButton(Modifier.weight(1f), Icons.Rounded.Dialpad, "123", onNumpad)
                SmallToolButton(Modifier.weight(1f), Icons.Rounded.ClosedCaption, "CC") { onKey(RemoteKeys.CAPTIONS, KeyDirection.SHORT) }
                SmallToolButton(Modifier.weight(1f), Icons.Rounded.Info, "Info") { onKey(RemoteKeys.INFO, KeyDirection.SHORT) }
            }
        }
    }
}

@Composable
private fun MediaTabContent(
    state: TvUiState,
    cast: CastMediaState,
    sonyContent: String?,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onSeekRel: (Double) -> Unit,
    onSeekHoldStart: (Boolean) -> Unit,
    onSeekHoldEnd: (Boolean) -> Unit,
    onSeekTo: (Double) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSetVolume: (Float) -> Unit,
    onVolStep: (Int) -> Unit,
    onMute: () -> Unit,
    onKey: (Int, Int) -> Unit,
    onSony: (String, Int?) -> Unit,
    onOpenTvSettings: () -> Unit,
) {
    val isPlaying = cast.playerState == "PLAYING"
    val hasSeek = cast.isCasting && cast.duration > 0
    val displayTitle = when {
        cast.title.isNotBlank() -> cast.title
        cast.isCasting && cast.appName.isNotBlank() -> cast.appName
        state.currentAppName.isNotBlank() -> state.currentAppName
        !sonyContent.isNullOrBlank() -> sonyContent
        else -> "Nothing playing"
    }
    val displaySub = when {
        cast.subtitle.isNotBlank() -> cast.subtitle
        cast.isCasting && cast.playerState.isNotBlank() -> "${cast.appName} · ${cast.playerState.lowercase().replaceFirstChar { it.uppercase() }}"
        !sonyContent.isNullOrBlank() && sonyContent != displayTitle -> sonyContent
        state.connected -> "Active on Sony TV"
        else -> "Connect to control media"
    }

    var seekDragging by remember { mutableStateOf(false) }
    var seekPos by remember { mutableFloatStateOf(cast.currentTime.toFloat()) }
    LaunchedEffect(cast.currentTime) {
        if (!seekDragging) seekPos = cast.currentTime.toFloat()
    }

    var volDragging by remember { mutableStateOf(false) }
    val liveVol = when {
        state.volumeMax > 0 -> (state.volumeLevel.toFloat() / state.volumeMax.toFloat()).coerceIn(0f, 1f)
        cast.available -> cast.volumeLevel
        else -> 0f
    }
    var sliderVol by remember { mutableFloatStateOf(liveVol) }
    LaunchedEffect(liveVol) {
        if (!volDragging) sliderVol = liveVol
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Now Playing Hero Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(listOf(Color(0xFF1E2942), Color(0xFF141826)))
                )
                .border(1.dp, BraviaColors.Border, RoundedCornerShape(28.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (cast.isCasting) Color(0x3322C55E) else Color(0x22FFFFFF))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        if (cast.isCasting) Icons.Rounded.Cast else Icons.Rounded.Tv,
                        contentDescription = null,
                        tint = if (cast.isCasting) BraviaColors.Ok else BraviaColors.Muted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (cast.isCasting) "Casting" else "TV Playback",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (cast.isCasting) Color(0xFFBBF7D0) else BraviaColors.Muted
                    )
                }

                if (cast.playerState.isNotBlank()) {
                    Text(
                        text = cast.playerState.lowercase().replaceFirstChar { it.uppercase() },
                        fontSize = 11.sp,
                        color = BraviaColors.Muted
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = displayTitle,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = BraviaColors.Text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = displaySub,
                    fontSize = 13.sp,
                    color = BraviaColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Interactive Seek Bar (live when casting!)
            if (hasSeek) {
                Column {
                    Slider(
                        value = seekPos.coerceIn(0f, cast.duration.toFloat()),
                        onValueChange = {
                            seekDragging = true
                            seekPos = it
                        },
                        onValueChangeFinished = {
                            seekDragging = false
                            onSeekTo(seekPos.toDouble())
                        },
                        valueRange = 0f..cast.duration.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = BraviaColors.Accent,
                            inactiveTrackColor = Color(0x33FFFFFF)
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatTime(seekPos.toDouble()), fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = BraviaColors.Muted)
                        Text(formatTime(cast.duration), fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = BraviaColors.Muted)
                    }
                }
            }

            // Big Thumb-Friendly Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TransportCircle(Icons.Rounded.SkipPrevious, 46.dp, onClick = onPrev)
                TransportCircle(
                    icon = Icons.Rounded.Replay10,
                    size = 48.dp,
                    onClick = { onSeekRel(-10.0) },
                    onLongStart = { onSeekHoldStart(false) },
                    onLongEnd = { onSeekHoldEnd(false) },
                )
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(BraviaColors.Accent)
                        .clickable { onPlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play / Pause",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }
                TransportCircle(
                    icon = Icons.Rounded.Forward10,
                    size = 48.dp,
                    onClick = { onSeekRel(10.0) },
                    onLongStart = { onSeekHoldStart(true) },
                    onLongEnd = { onSeekHoldEnd(true) },
                )
                TransportCircle(Icons.Rounded.SkipNext, 46.dp, onClick = onNext)
            }
        }

        // Direct Volume Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(BraviaColors.Card)
                .border(1.dp, BraviaColors.Border, RoundedCornerShape(24.dp))
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val isMuted = state.volumeMuted || cast.volumeMuted
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = if (isMuted) BraviaColors.Warn else BraviaColors.Text,
                        modifier = Modifier.size(20.dp)
                    )
                    Text("TV Volume", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                Text(
                    text = if (isMuted) "Muted" else "${(sliderVol * 100).toInt()}%",
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    color = if (isMuted) BraviaColors.Warn else BraviaColors.Muted
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TransportCircle(Icons.Rounded.Remove, 36.dp) { onVolStep(-1) }
                Slider(
                    value = sliderVol,
                    onValueChange = {
                        volDragging = true
                        sliderVol = it
                    },
                    onValueChangeFinished = {
                        volDragging = false
                        onSetVolume(sliderVol)
                    },
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = if (isMuted) BraviaColors.Warn else BraviaColors.Accent,
                        inactiveTrackColor = Color(0x33FFFFFF)
                    )
                )
                TransportCircle(Icons.Rounded.Add, 36.dp) { onVolStep(1) }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onMute, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                    Text(if (isMuted) "Unmute" else "Mute", fontSize = 12.sp)
                }
                OutlinedButton(onClick = onStop, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.Stop, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Stop", fontSize = 12.sp)
                }
            }
        }

        // Media & TV quick controls grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(BraviaColors.Card)
                .border(1.dp, BraviaColors.Border, RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Playback & Picture", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BraviaColors.Muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickChip(Modifier.weight(1f), Icons.Rounded.ClosedCaption, "Subtitles") { onKey(RemoteKeys.CAPTIONS, KeyDirection.SHORT) }
                QuickChip(Modifier.weight(1f), Icons.Rounded.Audiotrack, "Audio") { onKey(RemoteKeys.MEDIA_AUDIO_TRACK, KeyDirection.SHORT) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickChip(Modifier.weight(1f), Icons.Rounded.Info, "Info") { onKey(RemoteKeys.INFO, KeyDirection.SHORT) }
                QuickChip(Modifier.weight(1f), Icons.Rounded.Tune, "Picture", onOpenTvSettings)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickChip(Modifier.weight(1f), Icons.Rounded.Bedtime, "Sleep") { onSony("Sleep", null) }
                QuickChip(Modifier.weight(1f), Icons.Rounded.Tv, "Live TV") { onSony("Tv", RemoteKeys.GUIDE) }
            }
        }
    }
}

@Composable
private fun AppsTabContent(
    onLaunchApp: (String) -> Unit,
    onHome: () -> Unit,
    onSonyInput: (String, Int) -> Unit,
    onKey: (Int, Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Streaming Apps
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(BraviaColors.Card)
                .border(1.dp, BraviaColors.Border, RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Apps", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BraviaColors.Muted)
            RemoteKeys.appShortcuts.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { app ->
                        val c = Color(app.accentHex)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(72.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.linearGradient(listOf(c.copy(alpha = 0.34f), BraviaColors.Surface))
                                )
                                .border(1.dp, c.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                .clickable { onLaunchApp(app.uri) }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = app.label,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = onHome,
                modifier = Modifier.fillMaxWidth().height(42.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Home, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Google TV Home")
            }
        }

        // Inputs & HDMI
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(BraviaColors.Card)
                .border(1.dp, BraviaColors.Border, RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Inputs", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BraviaColors.Muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("HDMI 1" to ("Hdmi1" to RemoteKeys.HDMI_1), "HDMI 2" to ("Hdmi2" to RemoteKeys.HDMI_2)).forEach { (label, pair) ->
                    Button(
                        onClick = { onSonyInput(pair.first, pair.second) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BraviaColors.Button)
                    ) { Text(label, fontWeight = FontWeight.Bold) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("HDMI 3" to ("Hdmi3" to RemoteKeys.HDMI_3), "HDMI 4" to ("Hdmi4" to RemoteKeys.HDMI_4)).forEach { (label, pair) ->
                    Button(
                        onClick = { onSonyInput(pair.first, pair.second) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BraviaColors.Button)
                    ) { Text(label, fontWeight = FontWeight.Bold) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onSonyInput("Tv", RemoteKeys.GUIDE) },
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Live TV") }
                OutlinedButton(
                    onClick = { onSonyInput("Input", RemoteKeys.TV_INPUT) },
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("All Inputs") }
            }
        }

        // Color buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(BraviaColors.Card)
                .border(1.dp, BraviaColors.Border, RoundedCornerShape(18.dp))
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(
                RemoteKeys.PROG_RED to Color(0xFFEF4444),
                RemoteKeys.PROG_GREEN to Color(0xFF22C55E),
                RemoteKeys.PROG_YELLOW to Color(0xFFEAB308),
                RemoteKeys.PROG_BLUE to Color(0xFF3B82F6),
            ).forEach { (key, color) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(18.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(color)
                        .clickable { onKey(key, KeyDirection.SHORT) }
                )
            }
        }
    }
}

@Composable
private fun BottomNavBar(
    current: RemoteTab,
    onBackShort: () -> Unit,
    onBackLongStart: () -> Unit,
    onBackLongEnd: () -> Unit,
    onSelect: (RemoteTab) -> Unit,
) {
    val latestShort by rememberUpdatedState(onBackShort)
    val latestLongStart by rememberUpdatedState(onBackLongStart)
    val latestLongEnd by rememberUpdatedState(onBackLongEnd)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Persistent thumb-reachable TV Back button across all tabs
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(BraviaColors.Card)
                .border(1.dp, BraviaColors.Border, CircleShape)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val upBeforeLong = withTimeoutOrNull(320L) { waitForUpOrCancellation() }
                        if (upBeforeLong != null) {
                            latestShort()
                        } else {
                            latestLongStart()
                            waitForUpOrCancellation()
                            latestLongEnd()
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "TV Back",
                tint = BraviaColors.Text,
                modifier = Modifier.size(22.dp)
            )
        }

        // 3-tab navigation pill
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(BraviaColors.Card)
                .border(1.dp, BraviaColors.Border, RoundedCornerShape(24.dp))
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            RemoteTab.entries.forEach { tab ->
                val selected = tab == current
                val bg by animateColorAsState(if (selected) BraviaColors.Accent else Color.Transparent, label = "navBg")
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(19.dp))
                        .background(bg)
                        .clickable { onSelect(tab) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) Color.White else BraviaColors.Muted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = tab.label,
                        fontSize = 12.sp,
                        maxLines = 1,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else BraviaColors.Muted
                    )
                }
            }
        }
    }
}

@Composable
private fun CircleActionButton(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    tint: Color = BraviaColors.Text,
    bg: Color = BraviaColors.Button,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, BraviaColors.Border, CircleShape)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        }
        Text(label, fontSize = 10.sp, color = BraviaColors.Muted, maxLines = 1)
    }
}

@Composable
private fun SmallToolButton(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(BraviaColors.Surface)
            .border(1.dp, BraviaColors.Border, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(icon, contentDescription = label, tint = BraviaColors.Text, modifier = Modifier.size(18.dp))
        Text(label, fontSize = 10.sp, color = BraviaColors.Muted)
    }
}

@Composable
private fun TransportCircle(
    icon: ImageVector,
    size: Dp,
    onLongStart: (() -> Unit)? = null,
    onLongEnd: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        if (pressed) BraviaColors.AccentSoft else Color(0x1EFFFFFF),
        label = "transportBg"
    )
    val latestClick by rememberUpdatedState(onClick)
    val latestLongStart by rememberUpdatedState(onLongStart)
    val latestLongEnd by rememberUpdatedState(onLongEnd)

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, if (pressed) BraviaColors.Accent else BraviaColors.Border, CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    val ls = latestLongStart
                    val le = latestLongEnd
                    if (ls == null || le == null) {
                        val up = waitForUpOrCancellation()
                        pressed = false
                        if (up != null) latestClick()
                    } else {
                        val upBeforeLong = withTimeoutOrNull(260L) { waitForUpOrCancellation() }
                        if (upBeforeLong != null) {
                            pressed = false
                            latestClick()
                        } else {
                            ls()
                            waitForUpOrCancellation()
                            pressed = false
                            le()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
private fun QuickChip(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(BraviaColors.Surface)
            .border(1.dp, BraviaColors.Border, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = label, tint = BraviaColors.Text, modifier = Modifier.size(18.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = BraviaColors.Text)
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 13.sp, color = BraviaColors.Text, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun RemoteKeyButton(
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    icon: ImageVector,
    containerColor: Color = BraviaColors.Button,
    onLongStart: (() -> Unit)? = null,
    onLongEnd: (() -> Unit)? = null,
    onShort: () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(if (pressed) BraviaColors.ButtonPressed else containerColor, label = "btnBg")
    val latestShort by rememberUpdatedState(onShort)
    val latestLongStart by rememberUpdatedState(onLongStart)
    val latestLongEnd by rememberUpdatedState(onLongEnd)

    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(15.dp))
            .background(bg)
            .border(1.dp, BraviaColors.Border, RoundedCornerShape(15.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    val ls = latestLongStart
                    val le = latestLongEnd
                    if (ls == null || le == null) {
                        val up = waitForUpOrCancellation()
                        pressed = false
                        if (up != null) latestShort()
                    } else {
                        val upBeforeLong = withTimeoutOrNull(320L) { waitForUpOrCancellation() }
                        if (upBeforeLong != null) {
                            pressed = false
                            latestShort()
                        } else {
                            ls()
                            waitForUpOrCancellation()
                            pressed = false
                            le()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = BraviaColors.Text, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun MicHoldButton(
    modifier: Modifier = Modifier,
    listening: Boolean,
    onTap: () -> Unit,
    onHoldStart: () -> Unit,
    onHoldEnd: () -> Unit,
) {
    val bg by animateColorAsState(
        if (listening) BraviaColors.Danger else BraviaColors.Accent,
        label = "micBg"
    )
    val latestTap by rememberUpdatedState(onTap)
    val latestHoldStart by rememberUpdatedState(onHoldStart)
    val latestHoldEnd by rememberUpdatedState(onHoldEnd)

    Row(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(999.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val upBeforeHold = withTimeoutOrNull(240L) { waitForUpOrCancellation() }
                    if (upBeforeHold != null) {
                        latestTap()
                    } else {
                        latestHoldStart()
                        waitForUpOrCancellation()
                        latestHoldEnd()
                    }
                }
            },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Mic, contentDescription = "Hold to speak", tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            text = if (listening) "Speak…" else "Voice",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

@Composable
private fun CircularDpad(onKey: (Int, Int) -> Unit) {
    Box(
        modifier = Modifier
            .size(226.dp)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color(0xFF2B3449), Color(0xFF151B27))))
            .border(1.dp, Color(0x22FFFFFF), CircleShape)
    ) {
        DpadDirButton(
            Modifier.align(Alignment.TopCenter).padding(top = 6.dp).size(86.dp, 58.dp),
            Icons.Rounded.KeyboardArrowUp,
            onTap = { onKey(RemoteKeys.DPAD_UP, KeyDirection.SHORT) },
            onHoldRepeat = { onKey(RemoteKeys.DPAD_UP, KeyDirection.SHORT) },
        )
        DpadDirButton(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).size(86.dp, 58.dp),
            Icons.Rounded.KeyboardArrowDown,
            onTap = { onKey(RemoteKeys.DPAD_DOWN, KeyDirection.SHORT) },
            onHoldRepeat = { onKey(RemoteKeys.DPAD_DOWN, KeyDirection.SHORT) },
        )
        DpadDirButton(
            Modifier.align(Alignment.CenterStart).padding(start = 6.dp).size(58.dp, 86.dp),
            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            onTap = { onKey(RemoteKeys.DPAD_LEFT, KeyDirection.SHORT) },
            onHoldRepeat = { onKey(RemoteKeys.DPAD_LEFT, KeyDirection.SHORT) },
        )
        DpadDirButton(
            Modifier.align(Alignment.CenterEnd).padding(end = 6.dp).size(58.dp, 86.dp),
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            onTap = { onKey(RemoteKeys.DPAD_RIGHT, KeyDirection.SHORT) },
            onHoldRepeat = { onKey(RemoteKeys.DPAD_RIGHT, KeyDirection.SHORT) },
        )

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(84.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF333F58), Color(0xFF1E2638))))
                .border(1.dp, Color(0x30FFFFFF), CircleShape)
                .clickable { onKey(RemoteKeys.DPAD_CENTER, KeyDirection.SHORT) },
            contentAlignment = Alignment.Center
        ) {
            Text("OK", fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = Color.White)
        }
    }
}

@Composable
private fun DpadDirButton(
    modifier: Modifier,
    icon: ImageVector,
    onTap: () -> Unit,
    onHoldRepeat: () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        if (pressed) BraviaColors.AccentSoft else Color.Transparent,
        label = "dpadBg"
    )
    val latestTap by rememberUpdatedState(onTap)
    val latestRepeat by rememberUpdatedState(onHoldRepeat)
    val repeatScope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(bg)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    val upBeforeLong = withTimeoutOrNull(260L) { waitForUpOrCancellation() }
                    if (upBeforeLong != null) {
                        pressed = false
                        latestTap()
                    } else {
                        val startMs = System.currentTimeMillis()
                        val job = repeatScope.launch {
                            while (true) {
                                latestRepeat()
                                val held = System.currentTimeMillis() - startMs
                                val waitMs = when {
                                    held > 3000L -> 110L
                                    held > 1400L -> 160L
                                    else -> 240L
                                }
                                delay(waitMs)
                            }
                        }
                        waitForUpOrCancellation()
                        job.cancel()
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Color(0xFFDCE5F5), modifier = Modifier.size(30.dp))
    }
}

@Composable
private fun RockerControl(
    modifier: Modifier = Modifier,
    label: String,
    onPlus: () -> Unit,
    onPlusHoldStart: () -> Unit,
    onPlusHoldEnd: () -> Unit,
    onMinus: () -> Unit,
    onMinusHoldStart: () -> Unit,
    onMinusHoldEnd: () -> Unit,
) {
    val latestPlus by rememberUpdatedState(onPlus)
    val latestPlusStart by rememberUpdatedState(onPlusHoldStart)
    val latestPlusEnd by rememberUpdatedState(onPlusHoldEnd)
    val latestMinus by rememberUpdatedState(onMinus)
    val latestMinusStart by rememberUpdatedState(onMinusHoldStart)
    val latestMinusEnd by rememberUpdatedState(onMinusHoldEnd)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(BraviaColors.Surface)
            .border(1.dp, BraviaColors.Border, RoundedCornerShape(26.dp)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val up = withTimeoutOrNull(300L) { waitForUpOrCancellation() }
                        if (up != null) latestPlus() else {
                            latestPlusStart(); waitForUpOrCancellation(); latestPlusEnd()
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "$label up", tint = BraviaColors.Text, modifier = Modifier.size(24.dp))
        }
        HorizontalDivider(color = BraviaColors.Border)
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            color = BraviaColors.Muted,
            modifier = Modifier.padding(vertical = 4.dp)
        )
        HorizontalDivider(color = BraviaColors.Border)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val up = withTimeoutOrNull(300L) { waitForUpOrCancellation() }
                        if (up != null) latestMinus() else {
                            latestMinusStart(); waitForUpOrCancellation(); latestMinusEnd()
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Remove, contentDescription = "$label down", tint = BraviaColors.Text, modifier = Modifier.size(24.dp))
        }
    }
}

private fun formatTime(seconds: Double): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
