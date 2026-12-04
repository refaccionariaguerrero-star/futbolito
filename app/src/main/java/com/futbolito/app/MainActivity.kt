package com.futbolito.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.futbolito.app.audio.FutbolitoSoundEngine
import com.futbolito.app.data.FutbolitoPreferences
import com.futbolito.app.game.BonusStar
import com.futbolito.app.game.FutbolitoEngine
import com.futbolito.app.game.GameMode
import com.futbolito.app.game.PitchLevel
import com.futbolito.app.game.TargetGoal
import com.futbolito.app.network.DiscoveredLocalRoom
import com.futbolito.app.network.LocalLanMatchEngine
import com.futbolito.app.network.MatchRoomClient
import com.futbolito.app.network.TeamRoomSnapshot
import com.futbolito.app.ui.components.GoalConfettiOverlay
import com.futbolito.app.ui.theme.FutbolitoTheme
import com.futbolito.app.ui.theme.LocalFutbolitoPalette
import com.futbolito.app.ui.theme.TeamColorOptions
import com.futbolito.app.update.GitHubUpdater
import com.futbolito.app.update.UpdateCheckResult
import com.futbolito.app.update.UpdateInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FutbolitoApp()
        }
    }
}

private enum class AppScreen { MENU, TEAM_LOBBY, GAME }

@Composable
fun FutbolitoApp() {
    val context = LocalContext.current
    val prefs = remember { FutbolitoPreferences(context) }
    val soundEngine = remember { FutbolitoSoundEngine() }
    val scope = rememberCoroutineScope()

    DisposableEffect(Unit) {
        onDispose { soundEngine.release() }
    }

    var nightMode by remember { mutableStateOf(prefs.isNightMode) }
    var soundEnabled by remember { mutableStateOf(prefs.isSoundEnabled) }
    var hapticsEnabled by remember { mutableStateOf(prefs.isHapticsEnabled) }
    var teamColorIdx by remember { mutableIntStateOf(prefs.teamColorIndex.coerceIn(0, TeamColorOptions.lastIndex)) }
    var customLogoBitmap by remember { mutableStateOf<Bitmap?>(prefs.loadCustomLogo()) }

    val teamColor = TeamColorOptions[teamColorIdx]

    var currentScreen by remember { mutableStateOf(AppScreen.MENU) }
    var selectedMode by remember { mutableStateOf(GameMode.TIME_ATTACK) }
    var selectedLevel by remember { mutableStateOf(PitchLevel.CLASSIC) }
    var selectedVariant by remember { mutableIntStateOf(0) }

    // Estado unificado de Sala Multijugador (Local LAN sin internet + En Línea Render)
    var roomState by remember { mutableStateOf(TeamRoomSnapshot()) }
    var discoveredLanRooms by remember { mutableStateOf<List<DiscoveredLocalRoom>>(emptyList()) }

    val onlineClient = remember {
        MatchRoomClient { newState ->
            if (!roomState.isLocal || newState.status != "idle") {
                roomState = newState
                if (newState.status == "playing" && currentScreen != AppScreen.GAME) {
                    selectedMode = GameMode.VERSUS
                    selectedLevel = PitchLevel.fromNumber(newState.levelNumber)
                    currentScreen = AppScreen.GAME
                }
            }
        }
    }

    val lanEngine = remember {
        LocalLanMatchEngine(
            onStateChange = { newState ->
                if (roomState.isLocal || newState.status != "idle") {
                    roomState = newState
                    if (newState.status == "playing" && currentScreen != AppScreen.GAME) {
                        selectedMode = GameMode.VERSUS
                        selectedLevel = PitchLevel.fromNumber(newState.levelNumber)
                        currentScreen = AppScreen.GAME
                    }
                }
            },
            onRoomsDiscovered = { discoveredLanRooms = it }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            onlineClient.disconnect()
            lanEngine.stopDiscovery()
            lanEngine.stopAll()
        }
    }

    // Selector de escudo desde galería del teléfono
    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val saved = prefs.saveCustomLogo(uri)
            if (saved != null) {
                customLogoBitmap = saved
                Toast.makeText(context, "Escudo guardado", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "No se pudo cargar esa imagen", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Actualizaciones desde GitHub Releases
    var checkingUpdate by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        val res = GitHubUpdater.checkForUpdate()
        if (res is UpdateCheckResult.Available) availableUpdate = res.info
    }

    fun triggerHaptic(strength: Float = 0.5f) {
        if (!hapticsEnabled) return
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            val duration = (10 + (strength.coerceIn(0f, 1f) * 26)).toLong()
            val amplitude = (55 + (strength.coerceIn(0f, 1f) * 160)).toInt().coerceIn(1, 255)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(duration, amplitude))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(duration)
            }
        } catch (_: Exception) {
        }
    }

    fun directApkUrl(): String =
        "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases/latest/download/Futbolito.apk"

    fun shareText(message: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun shareApp() {
        val msg = "¡Prueba Futbolito para Android! Laberinto clásico de balín con tu escudo y partidas por equipos (Local o En Línea).\nDescarga directa:\n${directApkUrl()}"
        shareText(msg, "Compartir Futbolito")
    }

    fun shareRoomInvite(code: String, isLocal: Boolean, durationSec: Int) {
        val msg = if (isLocal) {
            "¡Únete a mi sala LOCAL de Futbolito ($durationSec s)!\nConéctate al mismo Wi-Fi o Zona Wi-Fi y entra en Equipos → Local (IP: $code).\nDescarga directa:\n${directApkUrl()}"
        } else {
            "¡Únete a mi sala EN LÍNEA de Futbolito ($durationSec s)!\nEntra a Equipos → En Línea con el código: $code\nDescarga directa:\n${directApkUrl()}"
        }
        shareText(msg, "Invitar a sala Futbolito")
    }

    fun leaveAnyRoom() {
        onlineClient.disconnect()
        lanEngine.stopAll()
        roomState = TeamRoomSnapshot()
    }

    fun checkUpdatesManually() {
        if (checkingUpdate) return
        checkingUpdate = true
        scope.launch {
            val res = GitHubUpdater.checkForUpdate()
            checkingUpdate = false
            when (res) {
                is UpdateCheckResult.Available -> availableUpdate = res.info
                UpdateCheckResult.UpToDate -> Toast.makeText(
                    context,
                    "Ya tienes la última versión (v${BuildConfig.VERSION_NAME})",
                    Toast.LENGTH_SHORT
                ).show()
                is UpdateCheckResult.Error -> Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    FutbolitoTheme(nightMode = nightMode, accentColor = teamColor.primary) {
        val palette = LocalFutbolitoPalette.current
        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.context as? Activity)?.window
                if (window != null) {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !nightMode
                    controller.isAppearanceLightNavigationBars = !nightMode
                }
            }
        }

        val bgBrush = if (nightMode) {
            Brush.verticalGradient(listOf(Color(0xFF151E32), Color(0xFF0B101B)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFEDF2F8)))
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            when (currentScreen) {
                AppScreen.MENU -> {
                    MinimalistMenuScreen(
                        selectedMode = selectedMode,
                        selectedLevel = selectedLevel,
                        selectedVariant = selectedVariant,
                        teamColorIdx = teamColorIdx,
                        customLogo = customLogoBitmap,
                        nightMode = nightMode,
                        soundEnabled = soundEnabled,
                        hapticsEnabled = hapticsEnabled,
                        checkingUpdate = checkingUpdate,
                        bestTimeAttack = prefs.bestTimeAttackGoals,
                        bestBackAndForth = prefs.bestBackAndForthGoals,
                        onShareApp = { shareApp() },
                        onToggleNight = {
                            nightMode = !nightMode
                            prefs.isNightMode = nightMode
                        },
                        onPickLogo = { logoPicker.launch("image/*") },
                        onClearLogo = {
                            prefs.clearCustomLogo()
                            customLogoBitmap = null
                        },
                        onSelectColor = { idx ->
                            teamColorIdx = idx
                            prefs.teamColorIndex = idx
                        },
                        onSelectMode = { mode ->
                            selectedMode = mode
                            if (mode == GameMode.VERSUS) {
                                currentScreen = AppScreen.TEAM_LOBBY
                            }
                        },
                        onSelectLevel = { lvl ->
                            selectedLevel = lvl
                            selectedVariant = 0
                        },
                        onSelectVariant = { selectedVariant = it },
                        onPlay = {
                            if (selectedMode == GameMode.VERSUS) {
                                currentScreen = AppScreen.TEAM_LOBBY
                            } else {
                                currentScreen = AppScreen.GAME
                            }
                        },
                        onToggleSound = {
                            soundEnabled = !soundEnabled
                            prefs.isSoundEnabled = soundEnabled
                            if (soundEnabled) soundEngine.playImpact(0.6f)
                        },
                        onToggleHaptics = {
                            hapticsEnabled = !hapticsEnabled
                            prefs.isHapticsEnabled = hapticsEnabled
                            if (hapticsEnabled) triggerHaptic(0.5f)
                        },
                        onCheckUpdate = { checkUpdatesManually() }
                    )
                }

                AppScreen.TEAM_LOBBY -> {
                    DisposableEffect(Unit) {
                        lanEngine.startDiscovery()
                        onDispose { lanEngine.stopDiscovery() }
                    }
                    TeamLobbyScreen(
                        prefs = prefs,
                        roomState = roomState,
                        discoveredRooms = discoveredLanRooms,
                        accentColor = teamColor.primary,
                        onBack = {
                            leaveAnyRoom()
                            currentScreen = AppScreen.MENU
                        },
                        onCreateLocal = { name, dur, lvl ->
                            prefs.playerName = name
                            onlineClient.disconnect()
                            lanEngine.createLocalRoom(name, dur, lvl.number)
                        },
                        onJoinLocal = { name, ip, port ->
                            prefs.playerName = name
                            onlineClient.disconnect()
                            lanEngine.joinLocalRoom(ip, name, port)
                        },
                        onCreateOnline = { name, dur, lvl ->
                            prefs.playerName = name
                            lanEngine.stopAll()
                            onlineClient.createRoom(prefs.matchServerUrl, name, dur, lvl.number)
                        },
                        onJoinOnline = { name, code ->
                            prefs.playerName = name
                            lanEngine.stopAll()
                            onlineClient.joinRoom(prefs.matchServerUrl, code, name)
                        },
                        onSwitchTeam = { t ->
                            if (roomState.isLocal) lanEngine.switchTeam(t) else onlineClient.switchTeam(t)
                        },
                        onUpdateDuration = { dur ->
                            if (roomState.isLocal) {
                                lanEngine.updateHostSettings(dur, roomState.levelNumber)
                            } else {
                                onlineClient.updateSettings(dur, roomState.levelNumber)
                            }
                        },
                        onStartMatch = {
                            if (roomState.isLocal) lanEngine.startMatch() else onlineClient.startMatch()
                        },
                        onInvite = { shareRoomInvite(roomState.roomCode, roomState.isLocal, roomState.durationSec) },
                        onSaveServerUrl = { prefs.matchServerUrl = it }
                    )
                }

                AppScreen.GAME -> {
                    PitchGameScreen(
                        mode = selectedMode,
                        initialLevel = selectedLevel,
                        initialVariant = selectedVariant,
                        teamColor = teamColor.primary,
                        teamSecondary = teamColor.secondary,
                        customLogo = customLogoBitmap,
                        soundEnabled = soundEnabled,
                        soundEngine = soundEngine,
                        prefs = prefs,
                        roomState = roomState,
                        onTeamGoal = {
                            if (roomState.isLocal) lanEngine.sendGoal() else onlineClient.sendGoal()
                        },
                        onTeamRematch = {
                            if (roomState.isLocal) lanEngine.startMatch() else onlineClient.startMatch()
                        },
                        onTriggerHaptic = { triggerHaptic(it) },
                        onShareResult = { summary ->
                            shareText("$summary\nDescarga directa de Futbolito:\n${directApkUrl()}", "Compartir resultado")
                        },
                        onBack = {
                            if (selectedMode == GameMode.VERSUS) {
                                leaveAnyRoom()
                                currentScreen = AppScreen.TEAM_LOBBY
                            } else {
                                currentScreen = AppScreen.MENU
                            }
                        }
                    )
                }
            }

            availableUpdate?.let { info ->
                UpdateDialog(
                    info = info,
                    accentColor = teamColor.primary,
                    isDownloading = isDownloadingUpdate,
                    progress = downloadProgress,
                    onDismiss = { if (!isDownloadingUpdate) availableUpdate = null },
                    onUpdateNow = {
                        if (isDownloadingUpdate) return@UpdateDialog
                        isDownloadingUpdate = true
                        downloadProgress = 0f
                        scope.launch {
                            val result = GitHubUpdater.downloadApk(context, info.apkDownloadUrl) { p ->
                                downloadProgress = p
                            }
                            isDownloadingUpdate = false
                            result.onSuccess { file ->
                                val launched = GitHubUpdater.launchApkInstaller(context, file)
                                if (!launched) {
                                    Toast.makeText(
                                        context,
                                        "Activa 'Instalar aplicaciones desconocidas' y toca Actualizar otra vez.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else {
                                    availableUpdate = null
                                }
                            }.onFailure {
                                Toast.makeText(context, "Error al descargar la actualización.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                )
            }
        }
    }
}

/**
 * Menú principal moderno y minimalista:
 * - Cápsula superior de íconos (ASMR, Vibración, Día/Noche) + Compartir.
 * - Medallón protagonista del escudo con acceso directo a galería + 6 puntos de color.
 * - 4 tarjetas limpias con iconografía clara + barra segmentada de dificultad + botón JUGAR.
 */
@Composable
private fun MinimalistMenuScreen(
    selectedMode: GameMode,
    selectedLevel: PitchLevel,
    selectedVariant: Int,
    teamColorIdx: Int,
    customLogo: Bitmap?,
    nightMode: Boolean,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    checkingUpdate: Boolean,
    bestTimeAttack: Int,
    bestBackAndForth: Int,
    onShareApp: () -> Unit,
    onToggleNight: () -> Unit,
    onPickLogo: () -> Unit,
    onClearLogo: () -> Unit,
    onSelectColor: (Int) -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onSelectLevel: (PitchLevel) -> Unit,
    onSelectVariant: (Int) -> Unit,
    onPlay: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onCheckUpdate: () -> Unit
) {
    val palette = LocalFutbolitoPalette.current
    val accent = TeamColorOptions[teamColorIdx].primary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. Barra superior minimalista: Compartir (izq) + Cápsula de íconos (der)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleIconButton(
                icon = Icons.Rounded.Share,
                tint = accent,
                desc = "Compartir Futbolito",
                onClick = onShareApp
            )

            Surface(
                shape = CircleShape,
                color = palette.surfaceCard.copy(alpha = if (nightMode) 0.72f else 0.92f),
                border = BorderStroke(1.dp, palette.cardBorder),
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PillIconAction(
                        icon = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        tint = if (soundEnabled) accent else palette.textMuted,
                        alpha = if (soundEnabled) 1f else 0.55f,
                        desc = "Sonido ASMR",
                        onClick = onToggleSound
                    )
                    PillIconAction(
                        icon = Icons.Rounded.Vibration,
                        tint = if (hapticsEnabled) accent else palette.textMuted,
                        alpha = if (hapticsEnabled) 1f else 0.55f,
                        desc = "Vibración",
                        onClick = onToggleHaptics
                    )
                    PillIconAction(
                        icon = if (nightMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        tint = if (nightMode) Color(0xFFFBBF24) else accent,
                        alpha = 1f,
                        desc = "Día / Noche",
                        onClick = onToggleNight
                    )
                }
            }
        }

        // 2. Hero central: Medallón del Escudo + Título + 6 puntos de color
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(94.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.06f))
                            )
                        )
                        .border(2.dp, accent, CircleShape)
                        .clickable { onPickLogo() }
                ) {
                    if (customLogo != null) {
                        Image(
                            bitmap = customLogo.asImageBitmap(),
                            contentDescription = "Tu escudo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().padding(3.dp).clip(CircleShape)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Subir escudo",
                            tint = accent,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                // Botón flotante para galería (abajo-derecha)
                Surface(
                    onClick = onPickLogo,
                    shape = CircleShape,
                    color = accent,
                    border = BorderStroke(2.dp, palette.background),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Elegir escudo",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Botón discreto para quitar escudo (arriba-derecha, solo si ya subió uno)
                if (customLogo != null) {
                    Surface(
                        onClick = onClearLogo,
                        shape = CircleShape,
                        color = palette.surfaceCard,
                        border = BorderStroke(1.dp, palette.cardBorder),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Quitar escudo",
                                tint = palette.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = "FUTBOLITO",
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
                color = palette.textPrimary
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TeamColorOptions.forEachIndexed { idx, opt ->
                    val isSel = idx == teamColorIdx
                    Box(
                        modifier = Modifier
                            .size(if (isSel) 26.dp else 20.dp)
                            .clip(CircleShape)
                            .background(opt.primary)
                            .border(
                                width = if (isSel) 2.5.dp else 1.dp,
                                color = if (isSel) palette.textPrimary else Color.Black.copy(alpha = 0.2f),
                                shape = CircleShape
                            )
                            .clickable { onSelectColor(idx) }
                    )
                }
            }
        }

        // 3. Cuatro tarjetas minimalistas de modo (ícono grande + 1 palabra + micro-dato)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MinimalModeCard(
                    title = GameMode.TIME_ATTACK.title,
                    meta = if (bestTimeAttack > 0) "★ $bestTimeAttack" else "1 min",
                    icon = Icons.Rounded.Timer,
                    selected = selectedMode == GameMode.TIME_ATTACK,
                    accent = accent,
                    onClick = { onSelectMode(GameMode.TIME_ATTACK) },
                    modifier = Modifier.weight(1f)
                )
                MinimalModeCard(
                    title = GameMode.TOURNAMENT.title,
                    meta = "1 – 4",
                    icon = Icons.Rounded.EmojiEvents,
                    selected = selectedMode == GameMode.TOURNAMENT,
                    accent = accent,
                    onClick = { onSelectMode(GameMode.TOURNAMENT) },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MinimalModeCard(
                    title = GameMode.BACK_AND_FORTH.title,
                    meta = if (bestBackAndForth > 0) "★ $bestBackAndForth" else "2 metas",
                    icon = Icons.Rounded.SwapVert,
                    selected = selectedMode == GameMode.BACK_AND_FORTH,
                    accent = accent,
                    onClick = { onSelectMode(GameMode.BACK_AND_FORTH) },
                    modifier = Modifier.weight(1f)
                )
                MinimalModeCard(
                    title = GameMode.VERSUS.title,
                    meta = "Local · Online",
                    icon = Icons.Rounded.Groups,
                    selected = selectedMode == GameMode.VERSUS,
                    accent = accent,
                    onClick = { onSelectMode(GameMode.VERSUS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 4. Barra segmentada de dificultad + 3 formaciones (10 vs 10) de esa dificultad
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surfaceCard.copy(alpha = if (nightMode) 0.65f else 0.9f),
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PitchLevel.entries.forEach { lvl ->
                        val act = lvl == selectedLevel
                        Surface(
                            onClick = { onSelectLevel(lvl) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (act) accent else Color.Transparent,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = lvl.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (act) Color.White else palette.textMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // 3 formaciones tácticas disponibles para la dificultad activa
            val variants = remember(selectedLevel) { FutbolitoEngine.boardsForLevel(selectedLevel) }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                variants.forEach { boardDef ->
                    val act = boardDef.variantIndex == selectedVariant
                    Surface(
                        onClick = { onSelectVariant(boardDef.variantIndex) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (act) accent.copy(alpha = 0.18f) else palette.surfaceCard.copy(alpha = if (nightMode) 0.5f else 0.8f),
                        border = BorderStroke(1.dp, if (act) accent else palette.cardBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = boardDef.name,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (act) accent else palette.textMuted,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp)
                        )
                    }
                }
            }
        }

        // 5. Botón principal JUGAR + pie limpio
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onPlay,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                contentPadding = PaddingValues(vertical = 16.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(6.dp))
                Text("JUGAR", fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("v${BuildConfig.VERSION_NAME}", fontSize = 11.sp, color = palette.textMuted)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !checkingUpdate) { onCheckUpdate() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    if (checkingUpdate) {
                        CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = accent)
                    } else {
                        Icon(Icons.Rounded.Refresh, null, tint = accent, modifier = Modifier.size(15.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (checkingUpdate) "Buscando..." else "Actualizar",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent
                    )
                }
            }
        }
    }
}

/**
 * Lobby Multijugador por Equipos (1v1, 2v2, 3v3 o los que quieran):
 * - Pestaña 📡 Local (sin internet, auto-detección Wi-Fi/Hotspot + IP manual)
 * - Pestaña 🌐 En Línea (Wi-Fi / Datos móviles con código GOL-XXX vía Render)
 */
@Composable
private fun TeamLobbyScreen(
    prefs: FutbolitoPreferences,
    roomState: TeamRoomSnapshot,
    discoveredRooms: List<DiscoveredLocalRoom>,
    accentColor: Color,
    onBack: () -> Unit,
    onCreateLocal: (name: String, durationSec: Int, level: PitchLevel) -> Unit,
    onJoinLocal: (name: String, ip: String, port: Int) -> Unit,
    onCreateOnline: (name: String, durationSec: Int, level: PitchLevel) -> Unit,
    onJoinOnline: (name: String, code: String) -> Unit,
    onSwitchTeam: (String) -> Unit,
    onUpdateDuration: (Int) -> Unit,
    onStartMatch: () -> Unit,
    onInvite: () -> Unit,
    onSaveServerUrl: (String) -> Unit
) {
    val palette = LocalFutbolitoPalette.current
    var isLocalTab by remember { mutableStateOf(true) }
    var playerName by remember { mutableStateOf(prefs.playerName) }
    var joinInput by remember { mutableStateOf("") }
    var selectedDuration by remember { mutableIntStateOf(60) }
    var selectedLevel by remember { mutableStateOf(PitchLevel.CLASSIC) }
    var serverUrl by remember { mutableStateOf(prefs.matchServerUrl) }
    var showServerField by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Barra superior
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, palette.textPrimary, "Volver", onBack)
            if (roomState.status == "waiting") {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (roomState.isLocal) "IP LOCAL" else "CÓDIGO DE SALA",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textMuted
                    )
                    Text(
                        text = roomState.roomCode,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.5.sp,
                        color = accentColor
                    )
                }
                CircleIconButton(Icons.Rounded.Share, accentColor, "Invitar", onInvite)
            } else {
                Text("Equipos", fontSize = 20.sp, fontWeight = FontWeight.Black, color = palette.textPrimary)
                Spacer(Modifier.size(42.dp))
            }
        }

        if (roomState.status == "waiting") {
            // Selector de tiempo (editable por el anfitrión antes de empezar)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surfaceCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(30 to "30 s", 60 to "1 min", 120 to "2 min", 180 to "3 min").forEach { (sec, lbl) ->
                        val act = roomState.durationSec == sec
                        Surface(
                            onClick = { if (roomState.isHost) onUpdateDuration(sec) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (act) accentColor else Color.Transparent,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = lbl,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (act) Color.White else palette.textMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Dos equipos lado a lado (toca cualquiera para cambiarte)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TeamRosterCard(
                    title = "EQUIPO A",
                    color = Color(0xFFEF4444),
                    players = roomState.teamAPlayers,
                    isMyTeam = roomState.myTeam == "A",
                    onSelect = { onSwitchTeam("A") },
                    modifier = Modifier.weight(1f)
                )
                TeamRosterCard(
                    title = "EQUIPO B",
                    color = Color(0xFF0EA5E9),
                    players = roomState.teamBPlayers,
                    isMyTeam = roomState.myTeam == "B",
                    onSelect = { onSwitchTeam("B") },
                    modifier = Modifier.weight(1f)
                )
            }

            if (roomState.isHost) {
                Button(
                    onClick = onStartMatch,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    contentPadding = PaddingValues(vertical = 15.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("INICIAR PARTIDO", color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp)
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = accentColor)
                        Spacer(Modifier.width(10.dp))
                        Text("Esperando al anfitrión...", fontSize = 13.sp, color = palette.textMuted)
                    }
                }
            }
        } else {
            // Selector Local (sin internet) vs En Línea (internet)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surfaceCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ModeSegmentBtn(
                        icon = Icons.Rounded.Wifi,
                        label = "Local (Sin datos)",
                        active = isLocalTab,
                        accent = accentColor,
                        onClick = { isLocalTab = true; joinInput = "" },
                        modifier = Modifier.weight(1f)
                    )
                    ModeSegmentBtn(
                        icon = Icons.Rounded.Public,
                        label = "En Línea",
                        active = !isLocalTab,
                        accent = accentColor,
                        onClick = { isLocalTab = false; joinInput = "" },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OutlinedTextField(
                value = playerName,
                onValueChange = { playerName = it.take(18) },
                label = { Text("Tu nombre") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Crear Sala (Local o En Línea)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surfaceCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(30 to "30 s", 60 to "1 min", 120 to "2 min", 180 to "3 min").forEach { (sec, lbl) ->
                            val act = selectedDuration == sec
                            Surface(
                                onClick = { selectedDuration = sec },
                                shape = RoundedCornerShape(10.dp),
                                color = if (act) accentColor else palette.background,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = lbl,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (act) Color.White else palette.textMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PitchLevel.entries.forEach { lvl ->
                            val act = selectedLevel == lvl
                            Surface(
                                onClick = { selectedLevel = lvl },
                                shape = RoundedCornerShape(10.dp),
                                color = if (act) accentColor else palette.background,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = lvl.label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (act) Color.White else palette.textMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (isLocalTab) {
                                onCreateLocal(playerName, selectedDuration, selectedLevel)
                            } else {
                                onCreateOnline(playerName, selectedDuration, selectedLevel)
                            }
                        },
                        enabled = roomState.status != "connecting",
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (roomState.status == "connecting") "Conectando..." else if (isLocalTab) "Crear Sala Local" else "Crear Sala En Línea",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Unirse a Sala
            if (isLocalTab) {
                // Salas locales descubiertas automáticamente
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Salas cercanas (Wi-Fi / Hotspot)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        if (discoveredRooms.isEmpty()) {
                            Text(
                                text = "Buscando salas en tu red local...",
                                fontSize = 12.sp,
                                color = palette.textMuted
                            )
                        } else {
                            discoveredRooms.forEach { room ->
                                OutlinedButton(
                                    onClick = { onJoinLocal(playerName, room.hostIp, room.port) },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.5.dp, accentColor),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Unirse a ${room.hostName} (${room.playerCount} jug · ${room.durationSec}s)",
                                        color = accentColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = joinInput,
                            onValueChange = { joinInput = it.take(20) },
                            label = { Text("O ingresa IP local (ej. 192.168.1.45)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (joinInput.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onJoinLocal(playerName, joinInput, LocalLanMatchEngine.TCP_PORT) },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, accentColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Conectar por IP", color = accentColor, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = joinInput,
                            onValueChange = { joinInput = it.uppercase().take(10) },
                            label = { Text("Código de sala (ej. GOL-482)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = { onJoinOnline(playerName, joinInput) },
                            enabled = joinInput.isNotBlank() && roomState.status != "connecting",
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, accentColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Entrar a la Sala", color = accentColor, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                TextButton(onClick = { showServerField = !showServerField }) {
                    Text(
                        text = if (showServerField) "Ocultar URL Render" else "URL servidor Render",
                        fontSize = 11.sp,
                        color = palette.textMuted
                    )
                }
                if (showServerField) {
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it; onSaveServerUrl(it) },
                        label = { Text("wss://...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (roomState.status == "error" && roomState.errorMessage.isNotBlank()) {
                Text(
                    text = roomState.errorMessage,
                    fontSize = 12.sp,
                    color = Color(0xFFEF4444),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun PitchGameScreen(
    mode: GameMode,
    initialLevel: PitchLevel,
    initialVariant: Int,
    teamColor: Color,
    teamSecondary: Color,
    customLogo: Bitmap?,
    soundEnabled: Boolean,
    soundEngine: FutbolitoSoundEngine,
    prefs: FutbolitoPreferences,
    roomState: TeamRoomSnapshot,
    onTeamGoal: () -> Unit,
    onTeamRematch: () -> Unit,
    onTriggerHaptic: (Float) -> Unit,
    onShareResult: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalFutbolitoPalette.current
    val logoImageBitmap = remember(customLogo) { customLogo?.asImageBitmap() }

    var currentLevel by remember(initialLevel) { mutableStateOf(initialLevel) }
    var currentVariant by remember(initialVariant) { mutableIntStateOf(initialVariant) }
    var targetGoal by remember { mutableStateOf(TargetGoal.TOP) }
    var layout by remember(currentLevel, currentVariant, targetGoal) {
        mutableStateOf(FutbolitoEngine.buildLayout(currentLevel, targetGoal, currentVariant))
    }

    var ball by remember { mutableStateOf(FutbolitoEngine.initialBall(TargetGoal.TOP)) }
    var keeperX by remember { mutableFloatStateOf(FutbolitoEngine.PITCH_W / 2f) }
    var bonusStar by remember { mutableStateOf<BonusStar?>(FutbolitoEngine.spawnBonusStar()) }
    var impactSpark by remember { mutableStateOf<Triple<Float, Float, Float>?>(null) }

    var goals by remember { mutableIntStateOf(0) }
    var remainingTime by remember { mutableIntStateOf(if (mode == GameMode.TIME_ATTACK) 60 else 0) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var showGoalBanner by remember { mutableStateOf(false) }
    var showBonusToast by remember { mutableStateOf(false) }
    var matchFinished by remember { mutableStateOf(false) }

    var rawTiltX by remember { mutableFloatStateOf(0f) }
    var rawTiltY by remember { mutableFloatStateOf(0f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var touchTiltX by remember { mutableFloatStateOf(0f) }
    var touchTiltY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val nx = (-event.values[0] / 6.0f).coerceIn(-1f, 1f)
                val ny = (event.values[1] / 6.0f).coerceIn(-1f, 1f)
                rawTiltX = rawTiltX * 0.65f + nx * 0.35f
                rawTiltY = rawTiltY * 0.65f + ny * 0.35f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (accel != null) {
            sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        }
        onDispose { sensorManager.unregisterListener(listener) }
    }

    fun resetSession() {
        targetGoal = TargetGoal.TOP
        layout = FutbolitoEngine.buildLayout(currentLevel, targetGoal, currentVariant)
        ball = FutbolitoEngine.initialBall(TargetGoal.TOP)
        bonusStar = FutbolitoEngine.spawnBonusStar()
        goals = 0
        remainingTime = if (mode == GameMode.TIME_ATTACK) 60 else 0
        elapsedSeconds = 0
        matchFinished = false
        showGoalBanner = false
    }

    LaunchedEffect(roomState.status) {
        if (mode == GameMode.VERSUS && roomState.status == "finished") {
            matchFinished = true
            if (soundEnabled) soundEngine.playMatchEnd()
        } else if (mode == GameMode.VERSUS && roomState.status == "playing") {
            matchFinished = false
            ball = FutbolitoEngine.initialBall(TargetGoal.TOP)
        }
    }

    LaunchedEffect(mode, matchFinished) {
        if (mode == GameMode.VERSUS || matchFinished) return@LaunchedEffect
        while (!matchFinished) {
            delay(1000L)
            elapsedSeconds++
            if (mode == GameMode.TIME_ATTACK) {
                remainingTime--
                if (remainingTime <= 0) {
                    remainingTime = 0
                    matchFinished = true
                    prefs.bestTimeAttackGoals = goals
                    if (soundEnabled) soundEngine.playMatchEnd()
                }
            }
        }
    }

    LaunchedEffect(mode, currentLevel, targetGoal, matchFinished) {
        var simTime = 0f
        var goalPauseFrames = 0
        while (!matchFinished) {
            delay(16L)
            simTime += 0.016f

            impactSpark = impactSpark?.let { (sx, sy, alpha) ->
                if (alpha > 0.08f) Triple(sx, sy, alpha - 0.09f) else null
            }

            if (goalPauseFrames > 0) {
                goalPauseFrames--
                if (goalPauseFrames == 0) showGoalBanner = false
                continue
            }

            val effTiltX = if (touchTiltX != 0f || touchTiltY != 0f) touchTiltX else (rawTiltX - offsetX)
            val effTiltY = if (touchTiltX != 0f || touchTiltY != 0f) touchTiltY else (rawTiltY - offsetY)

            val step = FutbolitoEngine.stepPhysics(
                ball = ball,
                tiltX = effTiltX,
                tiltY = effTiltY,
                layout = layout,
                targetGoal = targetGoal,
                timeSeconds = simTime,
                bonusStar = bonusStar
            )
            ball = step.ball
            keeperX = step.keeperX

            if (step.impactStrength > 0.14f) {
                if (soundEnabled) soundEngine.playImpact(step.impactStrength)
                onTriggerHaptic(step.impactStrength * 0.7f)
                impactSpark = Triple(step.impactX, step.impactY, step.impactStrength)
            }

            if (step.collectedStar) {
                bonusStar = null
                if (soundEnabled) soundEngine.playStarBonus()
                onTriggerHaptic(0.45f)
                if (mode == GameMode.TIME_ATTACK) {
                    remainingTime += 5
                    showBonusToast = true
                }
            }

            if (step.hitTrap) {
                if (soundEnabled) soundEngine.playFoulTrap()
                onTriggerHaptic(0.8f)
                ball = FutbolitoEngine.initialBall(targetGoal)
            }

            if (step.scoredGoal) {
                goals++
                if (soundEnabled) soundEngine.playGoal()
                onTriggerHaptic(1.0f)
                showGoalBanner = true
                showBonusToast = false
                goalPauseFrames = 40

                when (mode) {
                    GameMode.VERSUS -> {
                        onTeamGoal()
                        ball = FutbolitoEngine.initialBall(TargetGoal.TOP)
                        bonusStar = FutbolitoEngine.spawnBonusStar()
                    }
                    GameMode.TIME_ATTACK -> {
                        prefs.bestTimeAttackGoals = goals
                        ball = FutbolitoEngine.initialBall(TargetGoal.TOP)
                        bonusStar = FutbolitoEngine.spawnBonusStar()
                    }
                    GameMode.BACK_AND_FORTH -> {
                        prefs.bestBackAndForthGoals = goals
                        targetGoal = if (targetGoal == TargetGoal.TOP) TargetGoal.BOTTOM else TargetGoal.TOP
                        layout = FutbolitoEngine.buildLayout(currentLevel, targetGoal, currentVariant)
                        ball = FutbolitoEngine.initialBall(targetGoal)
                        bonusStar = FutbolitoEngine.spawnBonusStar()
                    }
                    GameMode.TOURNAMENT -> {
                        if (goals >= 3) {
                            prefs.updateBestLevelTimeIfBetter(currentLevel, elapsedSeconds)
                            matchFinished = true
                        } else {
                            ball = FutbolitoEngine.initialBall(TargetGoal.TOP)
                            bonusStar = FutbolitoEngine.spawnBonusStar()
                        }
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Barra superior limpia
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, palette.textPrimary, "Menú", onBack)

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (mode == GameMode.VERSUS) "EQUIPO ${roomState.myTeam}" else mode.title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = when {
                            mode == GameMode.BACK_AND_FORTH && targetGoal == TargetGoal.TOP -> "${layout.boardName} · Portería ↑"
                            mode == GameMode.BACK_AND_FORTH && targetGoal == TargetGoal.BOTTOM -> "${layout.boardName} · Portería ↓"
                            mode == GameMode.TOURNAMENT -> "${currentLevel.label} · ${layout.boardName}"
                            mode == GameMode.VERSUS -> if (roomState.isLocal) "Local · ${layout.boardName}" else roomState.roomCode
                            else -> "${currentLevel.label} · ${layout.boardName}"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = teamColor
                    )
                }

                CircleIconButton(
                    icon = Icons.Rounded.CenterFocusStrong,
                    tint = teamColor,
                    desc = "Calibrar",
                    onClick = {
                        offsetX = rawTiltX
                        offsetY = rawTiltY
                        Toast.makeText(context, "Calibrado", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            // Marcador compacto
            if (mode == GameMode.VERSUS) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScoreBox("EQ. A", roomState.goalsA.toString(), roomState.myTeam == "A", Color(0xFFEF4444), Modifier.weight(1f))
                    ScoreBox("TIEMPO", formatClock(roomState.remainingSeconds), false, teamColor, Modifier.weight(1f))
                    ScoreBox("EQ. B", roomState.goalsB.toString(), roomState.myTeam == "B", Color(0xFF0EA5E9), Modifier.weight(1f))
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScoreBox("GOLES", goals.toString(), true, teamColor, Modifier.weight(1f))
                    ScoreBox(
                        label = if (mode == GameMode.TIME_ATTACK) "TIEMPO" else "CRONO",
                        value = formatClock(if (mode == GameMode.TIME_ATTACK) remainingTime else elapsedSeconds),
                        highlight = showBonusToast,
                        accent = teamColor,
                        modifier = Modifier.weight(1f)
                    )
                    ScoreBox(
                        label = "RÉCORD",
                        value = when (mode) {
                            GameMode.TIME_ATTACK -> "${prefs.bestTimeAttackGoals}"
                            GameMode.BACK_AND_FORTH -> "${prefs.bestBackAndForthGoals}"
                            else -> prefs.getBestLevelTime(currentLevel)?.let { formatClock(it) } ?: "--:--"
                        },
                        highlight = false,
                        accent = teamColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Cancha física de acrílico
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(FutbolitoEngine.PITCH_W / FutbolitoEngine.PITCH_H)
                        .clip(RoundedCornerShape(26.dp))
                        .background(Brush.linearGradient(listOf(palette.bezelTop, palette.bezelBottom)))
                        .padding(9.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(18.dp))
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragEnd = { touchTiltX = 0f; touchTiltY = 0f },
                                    onDragCancel = { touchTiltX = 0f; touchTiltY = 0f },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        touchTiltX = ((change.position.x - cx) / cx).coerceIn(-1f, 1f)
                                        touchTiltY = ((change.position.y - cy) / cy).coerceIn(-1f, 1f)
                                    }
                                )
                            }
                    ) {
                        val sx = size.width / FutbolitoEngine.PITCH_W
                        val sy = size.height / FutbolitoEngine.PITCH_H
                        val padX = FutbolitoEngine.PAD * sx
                        val padY = FutbolitoEngine.PAD * sy

                        val stripes = 10
                        val sh = size.height / stripes
                        for (i in 0 until stripes) {
                            drawRect(
                                color = if (i % 2 == 0) palette.grassA else palette.grassB,
                                topLeft = Offset(0f, i * sh),
                                size = Size(size.width, sh + 1f)
                            )
                        }

                        val lineColor = Color.White.copy(alpha = if (palette.isNight) 0.45f else 0.78f)
                        drawRect(
                            color = lineColor,
                            topLeft = Offset(padX, padY),
                            size = Size(size.width - padX * 2f, size.height - padY * 2f),
                            style = Stroke(width = 2.2f * sx)
                        )
                        drawLine(
                            color = lineColor,
                            start = Offset(padX, size.height / 2f),
                            end = Offset(size.width - padX, size.height / 2f),
                            strokeWidth = 2f * sx
                        )
                        drawCircle(
                            color = lineColor,
                            radius = 52f * sx,
                            center = Offset(size.width / 2f, size.height / 2f),
                            style = Stroke(width = 2f * sx)
                        )

                        if (logoImageBitmap != null) {
                            val rLogo = 48f * sx
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val clipCircle = Path().apply {
                                addOval(androidx.compose.ui.geometry.Rect(cx - rLogo, cy - rLogo, cx + rLogo, cy + rLogo))
                            }
                            clipPath(clipCircle) {
                                drawImage(
                                    image = logoImageBitmap,
                                    dstOffset = IntOffset((cx - rLogo).roundToInt(), (cy - rLogo).roundToInt()),
                                    dstSize = IntSize((rLogo * 2f).roundToInt(), (rLogo * 2f).roundToInt()),
                                    alpha = if (palette.isNight) 0.54f else 0.72f
                                )
                            }
                        }

                        drawRect(
                            color = lineColor,
                            topLeft = Offset((FutbolitoEngine.PITCH_W / 2f - 64f) * sx, padY),
                            size = Size(128f * sx, 56f * sy),
                            style = Stroke(width = 2f * sx)
                        )
                        drawRect(
                            color = lineColor,
                            topLeft = Offset((FutbolitoEngine.PITCH_W / 2f - 64f) * sx, size.height - padY - 56f * sy),
                            size = Size(128f * sx, 56f * sy),
                            style = Stroke(width = 2f * sx)
                        )

                        val goalW = (FutbolitoEngine.GOAL_RIGHT - FutbolitoEngine.GOAL_LEFT) * sx
                        val goalLeftPx = FutbolitoEngine.GOAL_LEFT * sx
                        val goalTopY = if (targetGoal == TargetGoal.TOP) 2f * sy else size.height - padY - 6f * sy
                        drawRect(teamColor.copy(alpha = 0.35f), Offset(goalLeftPx, goalTopY), Size(goalW, padY + 4f * sy))
                        drawRect(Color.White, Offset(goalLeftPx, goalTopY), Size(goalW, padY + 4f * sy), style = Stroke(2.6f * sx))

                        layout.traps.forEach { trap ->
                            drawCircle(Color(0xFF0F172A).copy(alpha = 0.85f), trap.r * sx, Offset(trap.x * sx, trap.y * sy))
                            drawCircle(Color(0xFFEF4444), trap.r * sx, Offset(trap.x * sx, trap.y * sy), style = Stroke(2f * sx))
                        }

                        bonusStar?.takeIf { it.active }?.let { star ->
                            val starPath = Path()
                            val cx = star.x * sx
                            val cy = star.y * sy
                            val outerR = star.r * sx
                            val innerR = outerR * 0.45f
                            for (i in 0 until 10) {
                                val ang = -PI / 2.0 + i * PI / 5.0
                                val rad = if (i % 2 == 0) outerR else innerR
                                val px = cx + (cos(ang) * rad).toFloat()
                                val py = cy + (sin(ang) * rad).toFloat()
                                if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
                            }
                            starPath.close()
                            drawPath(starPath, color = Color(0xFFFACC15))
                            drawPath(starPath, color = Color.White, style = Stroke(1.5f * sx))
                        }

                        // Arcos curvos de acrílico (lunas en esquinas, medias lunas de portería y arcos centrales)
                        layout.arcs.forEach { arc ->
                            val arcLeft = (arc.cx - arc.radius) * sx
                            val arcTop = (arc.cy - arc.radius) * sy
                            val arcSize = Size(arc.radius * 2f * sx, arc.radius * 2f * sy)
                            val strokeW = arc.thickness * sx

                            drawArc(
                                color = Color.Black.copy(alpha = 0.22f),
                                startAngle = arc.startDeg,
                                sweepAngle = arc.sweepDeg,
                                useCenter = false,
                                topLeft = Offset(arcLeft + 2f * sx, arcTop + 3f * sy),
                                size = arcSize,
                                style = Stroke(width = strokeW + 1f, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = Color(0xFFF8FAFC).copy(alpha = 0.88f),
                                startAngle = arc.startDeg,
                                sweepAngle = arc.sweepDeg,
                                useCenter = false,
                                topLeft = Offset(arcLeft, arcTop),
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = Color.White.copy(alpha = 0.96f),
                                startAngle = arc.startDeg,
                                sweepAngle = arc.sweepDeg,
                                useCenter = false,
                                topLeft = Offset(arcLeft, arcTop),
                                size = arcSize,
                                style = Stroke(width = 1.4f * sx, cap = StrokeCap.Round)
                            )
                        }

                        layout.walls.forEach { w ->
                            drawRoundRect(
                                Color.Black.copy(alpha = 0.20f),
                                Offset((w.x + 2f) * sx, (w.y + 3f) * sy),
                                Size(w.w * sx, w.h * sy),
                                CornerRadius(3f * sx, 3f * sy)
                            )
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.90f), Color(0xFFCBD5E1).copy(alpha = 0.65f)),
                                    w.y * sy,
                                    (w.y + w.h) * sy
                                ),
                                topLeft = Offset(w.x * sx, w.y * sy),
                                size = Size(w.w * sx, w.h * sy),
                                cornerRadius = CornerRadius(3f * sx, 3f * sy)
                            )
                        }

                        // 20 jugadores (10 arriba rivales + 10 abajo de tu equipo)
                        layout.pegs.forEach { p ->
                            val px = p.x * sx
                            val py = p.y * sy
                            val pr = p.r * sx
                            drawCircle(Color.Black.copy(alpha = 0.26f), pr, Offset(px + 1.5f * sx, py + 2.5f * sy))
                            drawCircle(Color(0xFFF8FAFC).copy(alpha = 0.94f), pr, Offset(px, py))
                            val coreColor = if (p.isTopSide) Color(0xFFEF4444) else teamColor
                            drawCircle(coreColor, pr * 0.48f, Offset(px, py))
                        }

                        if (layout.level.hasMovingKeeper) {
                            val kx = keeperX * sx
                            val ky = layout.keeperY * sy
                            val kr = 7.2f * sx
                            drawCircle(Color.Black.copy(alpha = 0.3f), kr, Offset(kx + 2f * sx, ky + 3f * sy))
                            drawCircle(Color(0xFFEF4444), kr, Offset(kx, ky))
                            drawCircle(Color.White, kr, Offset(kx, ky), style = Stroke(2f * sx))
                        }

                        impactSpark?.let { (ix, iy, alpha) ->
                            drawCircle(
                                color = Color.White.copy(alpha = alpha * 0.75f),
                                radius = (18f - alpha * 8f) * sx,
                                center = Offset(ix * sx, iy * sy),
                                style = Stroke(2f * sx)
                            )
                        }

                        val bx = ball.x * sx
                        val by = ball.y * sy
                        val br = ball.r * sx
                        drawCircle(Color.Black.copy(alpha = 0.34f), br, Offset(bx + 3f * sx, by + 4f * sy))
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color.White, Color(0xFFE2E8F0), Color(0xFF64748B), Color(0xFF1E293B)),
                                Offset(bx - br * 0.32f, by - br * 0.32f),
                                br * 1.25f
                            ),
                            radius = br,
                            center = Offset(bx, by)
                        )
                    }

                    if (showGoalBanner) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.Black.copy(alpha = 0.32f))
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFFFACC15),
                                border = BorderStroke(2.dp, Color.White),
                                shadowElevation = 10.dp
                            ) {
                                Text(
                                    text = "¡GOOOL!",
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF0F172A),
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
        }

        if (showGoalBanner || matchFinished) {
            GoalConfettiOverlay(teamPrimary = teamColor, teamSecondary = teamSecondary)
        }

        if (matchFinished) {
            val isTeams = mode == GameMode.VERSUS
            val title = when {
                isTeams && roomState.winnerTeam == "DRAW" -> "¡Empate!"
                isTeams && roomState.winnerTeam == roomState.myTeam -> "¡Ganó Equipo ${roomState.winnerTeam}!"
                isTeams -> "Ganó Equipo ${roomState.winnerTeam}"
                mode == GameMode.TOURNAMENT -> "¡${currentLevel.label} superado!"
                else -> "¡Tiempo!"
            }
            val mvpLine = if (isTeams && roomState.mvpLabel.isNotBlank()) "\nMVP: ${roomState.mvpLabel}" else ""
            val summary = when {
                isTeams -> "Equipo A ${roomState.goalsA} - ${roomState.goalsB} Equipo B$mvpLine"
                mode == GameMode.TOURNAMENT -> "3 goles en ${currentLevel.label} (${formatClock(elapsedSeconds)})"
                else -> "¡$goals goles en 60 seg (${currentLevel.label})!"
            }

            AlertDialog(
                onDismissRequest = {},
                containerColor = palette.surfaceCard,
                titleContentColor = palette.textPrimary,
                textContentColor = palette.textMuted,
                icon = { Icon(Icons.Rounded.SportsSoccer, null, tint = teamColor, modifier = Modifier.size(34.dp)) },
                title = { Text(title, fontWeight = FontWeight.Black, textAlign = TextAlign.Center) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(summary, textAlign = TextAlign.Center, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                        OutlinedButton(
                            onClick = { onShareResult(summary) },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, teamColor.copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Rounded.Share, null, tint = teamColor, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Compartir", color = teamColor, fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                confirmButton = {
                    if (!isTeams || roomState.isHost) {
                        Button(
                            onClick = {
                                if (isTeams) {
                                    onTeamRematch()
                                } else if (mode == GameMode.TOURNAMENT && currentLevel.number < 4) {
                                    currentLevel = PitchLevel.fromNumber(currentLevel.number + 1)
                                    resetSession()
                                } else {
                                    resetSession()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = teamColor)
                        ) {
                            val btnText = when {
                                isTeams -> "Revancha"
                                mode == GameMode.TOURNAMENT && currentLevel.number < 4 -> "Siguiente"
                                else -> "Otra vez"
                            }
                            Text(btnText, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = onBack) { Text("Salir", color = palette.textMuted) }
                }
            )
        }
    }
}

@Composable
private fun CircleIconButton(
    icon: ImageVector,
    tint: Color,
    desc: String,
    onClick: () -> Unit
) {
    val palette = LocalFutbolitoPalette.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.cardBorder),
        shadowElevation = 2.dp,
        modifier = Modifier.size(42.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun PillIconAction(
    icon: ImageVector,
    tint: Color,
    alpha: Float,
    desc: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable { onClick() }
            .alpha(alpha)
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun MinimalModeCard(
    title: String,
    meta: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFutbolitoPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = palette.surfaceCard.copy(alpha = if (palette.isNight) 0.72f else 0.94f),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else palette.cardBorder),
        shadowElevation = if (selected) 5.dp else 1.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) accent.copy(alpha = 0.18f) else palette.background.copy(alpha = 0.65f))
            ) {
                Icon(icon, null, tint = if (selected) accent else palette.textMuted, modifier = Modifier.size(22.dp))
            }
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary, maxLines = 1)
            Text(meta, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.textMuted, maxLines = 1)
        }
    }
}

@Composable
private fun ModeSegmentBtn(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFutbolitoPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (active) accent else Color.Transparent,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = if (active) Color.White else palette.textMuted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (active) Color.White else palette.textMuted, maxLines = 1)
        }
    }
}

@Composable
private fun TeamRosterCard(
    title: String,
    color: Color,
    players: List<com.futbolito.app.network.TeamMember>,
    isMyTeam: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFutbolitoPalette.current
    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(22.dp),
        color = palette.surfaceCard,
        border = BorderStroke(if (isMyTeam) 2.dp else 1.dp, if (isMyTeam) color else palette.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, fontSize = 12.sp, fontWeight = FontWeight.Black, color = color)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.18f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text("${players.size}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color)
                }
            }

            if (players.isEmpty()) {
                Text("Vacío", fontSize = 11.sp, color = palette.textMuted)
            } else {
                players.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
                        Text(
                            text = if (p.isHost) "${p.name} ★" else p.name,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Text(
                text = if (isMyTeam) "Tu equipo ✓" else "Toca para unirte",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (isMyTeam) color else palette.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun ScoreBox(
    label: String,
    value: String,
    highlight: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalFutbolitoPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = palette.textMuted, maxLines = 1)
            Text(
                text = value,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                color = if (highlight) accent else palette.textPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun UpdateDialog(
    info: UpdateInfo,
    accentColor: Color,
    isDownloading: Boolean,
    progress: Float,
    onDismiss: () -> Unit,
    onUpdateNow: () -> Unit
) {
    val palette = LocalFutbolitoPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceCard,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textMuted,
        icon = { Icon(Icons.Rounded.Download, null, tint = accentColor, modifier = Modifier.size(30.dp)) },
        title = { Text("Nueva versión v${info.versionName}", fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Qué hay de nuevo:", fontWeight = FontWeight.Bold, color = palette.textPrimary, fontSize = 13.sp)
                Text(info.releaseNotes, fontSize = 13.sp)
                if (isDownloading) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)),
                        color = accentColor
                    )
                    Text("Descargando... ${(progress * 100).toInt()}%", fontSize = 12.sp, color = accentColor)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onUpdateNow,
                enabled = !isDownloading,
                colors = ButtonDefaults.buttonColors(containerColor = accentColor)
            ) {
                Text(if (isDownloading) "Descargando..." else "Actualizar", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            if (!isDownloading) {
                TextButton(onClick = onDismiss) { Text("Más tarde", color = palette.textMuted) }
            }
        }
    )
}

private fun formatClock(totalSeconds: Int): String {
    val mins = totalSeconds.coerceAtLeast(0) / 60
    val secs = totalSeconds.coerceAtLeast(0) % 60
    return "%02d:%02d".format(mins, secs)
}
