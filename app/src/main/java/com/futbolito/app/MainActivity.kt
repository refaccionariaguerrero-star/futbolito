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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.futbolito.app.audio.FutbolitoSoundEngine
import com.futbolito.app.data.FutbolitoPreferences
import com.futbolito.app.game.BallState
import com.futbolito.app.game.BonusStar
import com.futbolito.app.game.FutbolitoEngine
import com.futbolito.app.game.GameMode
import com.futbolito.app.game.PitchLevel
import com.futbolito.app.game.TargetGoal
import com.futbolito.app.network.MatchRoomClient
import com.futbolito.app.network.VersusSnapshot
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

private enum class AppScreen { MENU, VERSUS_LOBBY, GAME }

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

    // Estado 1 vs 1 WebSocket
    var versusState by remember { mutableStateOf(VersusSnapshot()) }
    val roomClient = remember {
        MatchRoomClient { newState ->
            versusState = newState
            if (newState.status == "playing" && currentScreen != AppScreen.GAME) {
                selectedMode = GameMode.VERSUS
                selectedLevel = PitchLevel.fromNumber(newState.levelNumber)
                currentScreen = AppScreen.GAME
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose { roomClient.disconnect() }
    }

    // Selector de escudo desde galería del teléfono
    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val saved = prefs.saveCustomLogo(uri)
            if (saved != null) {
                customLogoBitmap = saved
                Toast.makeText(context, "Escudo guardado correctamente", Toast.LENGTH_SHORT).show()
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
        if (res is UpdateCheckResult.Available) {
            availableUpdate = res.info
        }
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

    fun shareText(message: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun directApkUrl(): String =
        "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases/latest/download/Futbolito.apk"

    fun shareApp() {
        val msg = "¡Prueba Futbolito para Android! El clásico laberinto de fútbol con balín inclinando tu celular, pon tu propio escudo y reta 1 vs 1.\nDescarga directa del APK:\n${directApkUrl()}"
        shareText(msg, "Compartir Futbolito")
    }

    fun shareRoomInvite(code: String, durationSec: Int) {
        val msg = "¡Te reto a un 1 vs 1 en Futbolito ($durationSec s)!\nEntra a la sala con el código: $code\nSi aún no tienes el juego, descarga directa aquí:\n${directApkUrl()}"
        shareText(msg, "Invitar a sala 1 vs 1")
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

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            when (currentScreen) {
                AppScreen.MENU -> {
                    MainMenuScreen(
                        selectedMode = selectedMode,
                        selectedLevel = selectedLevel,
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
                                currentScreen = AppScreen.VERSUS_LOBBY
                            }
                        },
                        onSelectLevel = { selectedLevel = it },
                        onPlay = {
                            if (selectedMode == GameMode.VERSUS) {
                                currentScreen = AppScreen.VERSUS_LOBBY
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

                AppScreen.VERSUS_LOBBY -> {
                    VersusLobbyScreen(
                        prefs = prefs,
                        versusState = versusState,
                        accentColor = teamColor.primary,
                        onBack = {
                            roomClient.disconnect()
                            currentScreen = AppScreen.MENU
                        },
                        onCreateRoom = { name, durationSec, level ->
                            prefs.playerName = name
                            roomClient.createRoom(prefs.matchServerUrl, name, durationSec, level.number)
                        },
                        onJoinRoom = { name, code ->
                            prefs.playerName = name
                            roomClient.joinRoom(prefs.matchServerUrl, code, name)
                        },
                        onInviteCode = { code, dur -> shareRoomInvite(code, dur) },
                        onSaveServerUrl = { prefs.matchServerUrl = it }
                    )
                }

                AppScreen.GAME -> {
                    PitchGameScreen(
                        mode = selectedMode,
                        initialLevel = selectedLevel,
                        teamColor = teamColor.primary,
                        teamSecondary = teamColor.secondary,
                        customLogo = customLogoBitmap,
                        soundEnabled = soundEnabled,
                        soundEngine = soundEngine,
                        prefs = prefs,
                        versusState = versusState,
                        onVersusGoal = { roomClient.sendGoal() },
                        onVersusRematch = { roomClient.requestRematch() },
                        onTriggerHaptic = { triggerHaptic(it) },
                        onShareResult = { summary ->
                            shareText("$summary\nDescarga directa de Futbolito:\n${directApkUrl()}", "Compartir resultado")
                        },
                        onBack = {
                            if (selectedMode == GameMode.VERSUS) {
                                roomClient.disconnect()
                                currentScreen = AppScreen.VERSUS_LOBBY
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

@Composable
private fun MainMenuScreen(
    selectedMode: GameMode,
    selectedLevel: PitchLevel,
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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Barra superior: Compartir + Estadio Día/Noche
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SmallIconCard(icon = Icons.Rounded.Share, tint = accent, desc = "Compartir Futbolito", onClick = onShareApp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Futbolito", fontSize = 22.sp, fontWeight = FontWeight.Black, color = palette.textPrimary)
                Text("Laberinto clásico de balín", fontSize = 11.sp, color = palette.textMuted)
            }
            SmallIconCard(
                icon = if (nightMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                tint = if (nightMode) Color(0xFFFBBF24) else accent,
                desc = "Modo Día/Noche",
                onClick = onToggleNight
            )
        }

        // Tarjeta de personalización: Escudo desde galería + Color de tu equipo
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.surfaceCard,
            border = BorderStroke(1.dp, palette.cardBorder),
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f))
                            .border(2.dp, accent, CircleShape)
                            .clickable { onPickLogo() }
                    ) {
                        if (customLogo != null) {
                            Image(
                                bitmap = customLogo.asImageBitmap(),
                                contentDescription = "Tu escudo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tu Escudo en la Cancha",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (customLogo != null) "Escudo personalizado activo" else "Sube el logo de tu equipo desde galería",
                            fontSize = 11.sp,
                            color = palette.textMuted
                        )
                    }

                    if (customLogo != null) {
                        SmallIconCard(
                            icon = Icons.Rounded.Close,
                            tint = palette.textMuted,
                            desc = "Quitar escudo",
                            onClick = onClearLogo
                        )
                    }
                }

                OutlinedButton(
                    onClick = onPickLogo,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(vertical = 9.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, null, tint = accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (customLogo != null) "Cambiar escudo desde galería" else "Elegir escudo desde galería",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent
                    )
                }

                // Selector rápido de color del equipo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Color del equipo:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.textMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TeamColorOptions.forEachIndexed { idx, opt ->
                            val isSel = idx == teamColorIdx
                            Box(
                                modifier = Modifier
                                    .size(if (isSel) 26.dp else 22.dp)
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
            }
        }

        // Selector de los 4 modos de juego
        Text(
            text = "MODO DE JUEGO",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = palette.textMuted,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModeCard(
                mode = GameMode.TIME_ATTACK,
                icon = Icons.Rounded.Timer,
                meta = if (bestTimeAttack > 0) "Récord: $bestTimeAttack goles" else "60 segundos",
                selected = selectedMode == GameMode.TIME_ATTACK,
                accent = accent,
                onClick = { onSelectMode(GameMode.TIME_ATTACK) },
                modifier = Modifier.weight(1f)
            )
            ModeCard(
                mode = GameMode.TOURNAMENT,
                icon = Icons.Rounded.EmojiEvents,
                meta = "4 canchas",
                selected = selectedMode == GameMode.TOURNAMENT,
                accent = accent,
                onClick = { onSelectMode(GameMode.TOURNAMENT) },
                modifier = Modifier.weight(1f)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModeCard(
                mode = GameMode.BACK_AND_FORTH,
                icon = Icons.Rounded.SwapVert,
                meta = if (bestBackAndForth > 0) "Récord: $bestBackAndForth goles" else "2 porterías",
                selected = selectedMode == GameMode.BACK_AND_FORTH,
                accent = accent,
                onClick = { onSelectMode(GameMode.BACK_AND_FORTH) },
                modifier = Modifier.weight(1f)
            )
            ModeCard(
                mode = GameMode.VERSUS,
                icon = Icons.Rounded.Groups,
                meta = "Invita con código",
                selected = selectedMode == GameMode.VERSUS,
                accent = accent,
                onClick = { onSelectMode(GameMode.VERSUS) },
                modifier = Modifier.weight(1f)
            )
        }

        // Selector de dificultad de cancha
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PitchLevel.entries.forEach { lvl ->
                val active = lvl == selectedLevel
                Surface(
                    onClick = { onSelectLevel(lvl) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) accent else palette.surfaceCard,
                    border = BorderStroke(1.dp, if (active) accent else palette.cardBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = lvl.label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) Color.White else palette.textPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 9.dp)
                    )
                }
            }
        }

        // Botón Jugar ahora
        Button(
            onClick = onPlay,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
            contentPadding = PaddingValues(vertical = 15.dp),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(6.dp))
            Text("Jugar ahora", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }

        // Sonido ASMR + Vibración
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToggleChipCard(
                icon = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                label = if (soundEnabled) "ASMR: Sí" else "ASMR: No",
                active = soundEnabled,
                accent = accent,
                onClick = onToggleSound,
                modifier = Modifier.weight(1f)
            )
            ToggleChipCard(
                icon = Icons.Rounded.Vibration,
                label = if (hapticsEnabled) "Vibrar: Sí" else "Vibrar: No",
                active = hapticsEnabled,
                accent = accent,
                onClick = onToggleHaptics,
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider(color = palette.cardBorder)

        // Pie de versión + actualización GitHub
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("v${BuildConfig.VERSION_NAME}", fontSize = 12.sp, color = palette.textMuted)
            TextButton(onClick = onCheckUpdate, enabled = !checkingUpdate) {
                if (checkingUpdate) {
                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = accent)
                } else {
                    Icon(Icons.Rounded.Refresh, null, tint = accent, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (checkingUpdate) "Buscando..." else "Buscar actualización",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
            }
        }
    }
}

@Composable
private fun VersusLobbyScreen(
    prefs: FutbolitoPreferences,
    versusState: VersusSnapshot,
    accentColor: Color,
    onBack: () -> Unit,
    onCreateRoom: (name: String, durationSec: Int, level: PitchLevel) -> Unit,
    onJoinRoom: (name: String, code: String) -> Unit,
    onInviteCode: (code: String, durationSec: Int) -> Unit,
    onSaveServerUrl: (String) -> Unit
) {
    val palette = LocalFutbolitoPalette.current
    var playerName by remember { mutableStateOf(prefs.playerName) }
    var joinCode by remember { mutableStateOf("") }
    var selectedDuration by remember { mutableIntStateOf(60) }
    var selectedLevel by remember { mutableStateOf(PitchLevel.CLASSIC) }
    var serverUrl by remember { mutableStateOf(prefs.matchServerUrl) }
    var showServerConfig by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SmallIconCard(Icons.AutoMirrored.Rounded.ArrowBack, palette.textPrimary, "Volver", onBack)
            Text("Sala 1 vs 1", fontSize = 20.sp, fontWeight = FontWeight.Black, color = palette.textPrimary)
            Spacer(Modifier.size(44.dp))
        }

        if (versusState.status == "waiting") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = palette.surfaceCard,
                border = BorderStroke(1.5.dp, accentColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Sala creada · Esperando rival", fontSize = 13.sp, color = palette.textMuted)
                    Text(
                        text = versusState.roomCode,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 3.sp,
                        color = accentColor
                    )
                    Text(
                        text = "Reto de ${versusState.remainingSeconds} segundos",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    CircularProgressIndicator(color = accentColor, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                    Button(
                        onClick = { onInviteCode(versusState.roomCode, versusState.remainingSeconds) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Share, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Invitar rival por WhatsApp", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = playerName,
                onValueChange = { playerName = it.take(18) },
                label = { Text("Tu nombre") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Crear Sala
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surfaceCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Crear nueva sala", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                    Text("Tiempo del reto:", fontSize = 12.sp, color = palette.textMuted)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30 to "30 s", 60 to "1 min", 120 to "2 min", 180 to "3 min").forEach { (sec, lbl) ->
                            val act = selectedDuration == sec
                            Surface(
                                onClick = { selectedDuration = sec },
                                shape = RoundedCornerShape(12.dp),
                                color = if (act) accentColor else palette.background,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = lbl,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (act) Color.White else palette.textPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Text("Cancha:", fontSize = 12.sp, color = palette.textMuted)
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
                                    color = if (act) Color.White else palette.textPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { onCreateRoom(playerName, selectedDuration, selectedLevel) },
                        enabled = versusState.status != "connecting",
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (versusState.status == "connecting") "Conectando..." else "Crear Sala",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Unirse a Sala
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surfaceCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Unirse con código", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = { joinCode = it.uppercase().take(10) },
                        label = { Text("Código de sala (ej. GOL-482)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { onJoinRoom(playerName, joinCode) },
                        enabled = joinCode.isNotBlank() && versusState.status != "connecting",
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, accentColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Entrar a la Sala", color = accentColor, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (versusState.status == "error" && versusState.errorMessage.isNotBlank()) {
                Text(
                    text = versusState.errorMessage,
                    fontSize = 12.sp,
                    color = Color(0xFFEF4444),
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Configuración de URL del servidor Render.com
            TextButton(onClick = { showServerConfig = !showServerConfig }) {
                Text(
                    text = if (showServerConfig) "Ocultar servidor 1 vs 1" else "Configurar URL de servidor Render",
                    fontSize = 12.sp,
                    color = palette.textMuted
                )
            }
            if (showServerConfig) {
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = {
                        serverUrl = it
                        onSaveServerUrl(it)
                    },
                    label = { Text("URL WebSocket (wss://...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun PitchGameScreen(
    mode: GameMode,
    initialLevel: PitchLevel,
    teamColor: Color,
    teamSecondary: Color,
    customLogo: Bitmap?,
    soundEnabled: Boolean,
    soundEngine: FutbolitoSoundEngine,
    prefs: FutbolitoPreferences,
    versusState: VersusSnapshot,
    onVersusGoal: () -> Unit,
    onVersusRematch: () -> Unit,
    onTriggerHaptic: (Float) -> Unit,
    onShareResult: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalFutbolitoPalette.current
    val logoImageBitmap = remember(customLogo) { customLogo?.asImageBitmap() }

    var currentLevel by remember(initialLevel) { mutableStateOf(initialLevel) }
    var targetGoal by remember { mutableStateOf(TargetGoal.TOP) }
    var layout by remember(currentLevel, targetGoal) {
        mutableStateOf(FutbolitoEngine.buildLayout(currentLevel, targetGoal))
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

    // Lectura suavizada del acelerómetro + calibración de postura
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
                // En orientación vertical: -event.values[0] inclina a la derecha, +event.values[1] inclina abajo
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
        layout = FutbolitoEngine.buildLayout(currentLevel, targetGoal)
        ball = FutbolitoEngine.initialBall(TargetGoal.TOP)
        bonusStar = FutbolitoEngine.spawnBonusStar()
        goals = 0
        remainingTime = if (mode == GameMode.TIME_ATTACK) 60 else 0
        elapsedSeconds = 0
        matchFinished = false
        showGoalBanner = false
    }

    // Sincronizar fin de partido en modo 1 vs 1
    LaunchedEffect(versusState.status) {
        if (mode == GameMode.VERSUS && versusState.status == "finished") {
            matchFinished = true
            if (soundEnabled) soundEngine.playMatchEnd()
        } else if (mode == GameMode.VERSUS && versusState.status == "playing") {
            matchFinished = false
            ball = FutbolitoEngine.initialBall(TargetGoal.TOP)
        }
    }

    // Temporizador para modos individuales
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

    // Bucle físico a ~60 FPS
    LaunchedEffect(mode, currentLevel, targetGoal, matchFinished) {
        var simTime = 0f
        var goalPauseFrames = 0
        while (!matchFinished) {
            delay(16L)
            simTime += 0.016f

            // Desvanecer chispa de impacto
            impactSpark = impactSpark?.let { (sx, sy, alpha) ->
                if (alpha > 0.08f) Triple(sx, sy, alpha - 0.09f) else null
            }

            if (goalPauseFrames > 0) {
                goalPauseFrames--
                if (goalPauseFrames == 0) {
                    showGoalBanner = false
                }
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
                goalPauseFrames = 42

                when (mode) {
                    GameMode.VERSUS -> {
                        onVersusGoal()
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
                        layout = FutbolitoEngine.buildLayout(currentLevel, targetGoal)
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
                SmallIconCard(Icons.AutoMirrored.Rounded.ArrowBack, palette.textPrimary, "Menú", onBack)

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (mode == GameMode.VERSUS) "1 vs 1 · ${versusState.roomCode}" else mode.title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = when {
                            mode == GameMode.BACK_AND_FORTH && targetGoal == TargetGoal.TOP -> "Tira a portería SUPERIOR ↑"
                            mode == GameMode.BACK_AND_FORTH && targetGoal == TargetGoal.BOTTOM -> "Tira a portería INFERIOR ↓"
                            mode == GameMode.TOURNAMENT -> "${currentLevel.label} · Meta: 3 goles"
                            else -> "Cancha ${currentLevel.label}"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = teamColor
                    )
                }

                SmallIconCard(
                    icon = Icons.Rounded.CenterFocusStrong,
                    tint = teamColor,
                    desc = "Calibrar postura",
                    onClick = {
                        offsetX = rawTiltX
                        offsetY = rawTiltY
                        Toast.makeText(context, "Inclinación calibrada", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            // Marcador superior
            if (mode == GameMode.VERSUS) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScoreBox(versusState.myName.uppercase(), versusState.myGoals.toString(), true, teamColor, Modifier.weight(1f))
                    ScoreBox("TIEMPO", formatClock(versusState.remainingSeconds), false, teamColor, Modifier.weight(1f))
                    ScoreBox(versusState.opponentName.uppercase(), versusState.opponentGoals.toString(), false, teamColor, Modifier.weight(1f))
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScoreBox("GOLES", goals.toString(), true, teamColor, Modifier.weight(1f))
                    ScoreBox(
                        label = if (mode == GameMode.TIME_ATTACK) "RESTANTE" else "TIEMPO",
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

            // Tablero físico de acrílico con acelerómetro (+ gesto táctil de respaldo)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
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
                                    onDragEnd = {
                                        touchTiltX = 0f
                                        touchTiltY = 0f
                                    },
                                    onDragCancel = {
                                        touchTiltX = 0f
                                        touchTiltY = 0f
                                    },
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

                        // Franjas de césped
                        val stripes = 10
                        val sh = size.height / stripes
                        for (i in 0 until stripes) {
                            drawRect(
                                color = if (i % 2 == 0) palette.grassA else palette.grassB,
                                topLeft = Offset(0f, i * sh),
                                size = Size(size.width, sh + 1f)
                            )
                        }

                        // Líneas de la cancha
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
                        val centerRadius = 42f * sx
                        drawCircle(
                            color = lineColor,
                            radius = centerRadius,
                            center = Offset(size.width / 2f, size.height / 2f),
                            style = Stroke(width = 2f * sx)
                        )

                        // Escudo personalizado del usuario en el círculo central
                        if (logoImageBitmap != null) {
                            val rLogo = 36f * sx
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val clipCircle = Path().apply {
                                addOval(
                                    androidx.compose.ui.geometry.Rect(
                                        cx - rLogo,
                                        cy - rLogo,
                                        cx + rLogo,
                                        cy + rLogo
                                    )
                                )
                            }
                            clipPath(clipCircle) {
                                drawImage(
                                    image = logoImageBitmap,
                                    dstOffset = IntOffset((cx - rLogo).roundToInt(), (cy - rLogo).roundToInt()),
                                    dstSize = IntSize((rLogo * 2f).roundToInt(), (rLogo * 2f).roundToInt()),
                                    alpha = if (palette.isNight) 0.48f else 0.62f
                                )
                            }
                        }

                        // Áreas de portería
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

                        // Portería objetivo iluminada con el color de tu equipo
                        val goalW = (FutbolitoEngine.GOAL_RIGHT - FutbolitoEngine.GOAL_LEFT) * sx
                        val goalLeftPx = FutbolitoEngine.GOAL_LEFT * sx
                        if (targetGoal == TargetGoal.TOP) {
                            drawRect(
                                color = teamColor.copy(alpha = 0.35f),
                                topLeft = Offset(goalLeftPx, 2f * sy),
                                size = Size(goalW, padY + 4f * sy)
                            )
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(goalLeftPx, 2f * sy),
                                size = Size(goalW, padY + 4f * sy),
                                style = Stroke(width = 2.6f * sx)
                            )
                        } else {
                            val topY = size.height - padY - 6f * sy
                            drawRect(
                                color = teamColor.copy(alpha = 0.35f),
                                topLeft = Offset(goalLeftPx, topY),
                                size = Size(goalW, padY + 4f * sy)
                            )
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(goalLeftPx, topY),
                                size = Size(goalW, padY + 4f * sy),
                                style = Stroke(width = 2.6f * sx)
                            )
                        }

                        // Zonas de falta (nivel Experto)
                        layout.traps.forEach { trap ->
                            drawCircle(
                                color = Color(0xFF0F172A).copy(alpha = 0.85f),
                                radius = trap.r * sx,
                                center = Offset(trap.x * sx, trap.y * sy)
                            )
                            drawCircle(
                                color = Color(0xFFEF4444),
                                radius = trap.r * sx,
                                center = Offset(trap.x * sx, trap.y * sy),
                                style = Stroke(width = 2f * sx)
                            )
                        }

                        // Estrella dorada de bono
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
                            drawPath(starPath, color = Color.White, style = Stroke(width = 1.5f * sx))
                        }

                        // Paredes internas efecto acrílico transparente
                        layout.walls.forEach { w ->
                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.20f),
                                topLeft = Offset((w.x + 2f) * sx, (w.y + 3f) * sy),
                                size = Size(w.w * sx, w.h * sy),
                                cornerRadius = CornerRadius(4f * sx, 4f * sy)
                            )
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.90f), Color(0xFFCBD5E1).copy(alpha = 0.60f)),
                                    startY = w.y * sy,
                                    endY = (w.y + w.h) * sy
                                ),
                                topLeft = Offset(w.x * sx, w.y * sy),
                                size = Size(w.w * sx, w.h * sy),
                                cornerRadius = CornerRadius(4f * sx, 4f * sy)
                            )
                        }

                        // Postes de acrílico
                        layout.pegs.forEach { p ->
                            val px = p.x * sx
                            val py = p.y * sy
                            val pr = p.r * sx
                            drawCircle(Color.Black.copy(alpha = 0.24f), pr, Offset(px + 2f * sx, py + 3f * sy))
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.White, Color(0xFFE2E8F0).copy(alpha = 0.72f), Color(0xFF94A3B8).copy(alpha = 0.5f)),
                                    center = Offset(px - pr * 0.3f, py - pr * 0.3f),
                                    radius = pr * 1.2f
                                ),
                                radius = pr,
                                center = Offset(px, py)
                            )
                        }

                        // Portero móvil (niveles Difícil y Experto)
                        if (layout.level.hasMovingKeeper) {
                            val kx = keeperX * sx
                            val ky = layout.keeperY * sy
                            val kr = 8.5f * sx
                            drawCircle(Color.Black.copy(alpha = 0.3f), kr, Offset(kx + 2f * sx, ky + 3f * sy))
                            drawCircle(teamColor, kr, Offset(kx, ky))
                            drawCircle(Color.White, kr, Offset(kx, ky), style = Stroke(width = 2f * sx))
                        }

                        // Chispa sutil de impacto
                        impactSpark?.let { (ix, iy, alpha) ->
                            drawCircle(
                                color = Color.White.copy(alpha = alpha * 0.75f),
                                radius = (18f - alpha * 8f) * sx,
                                center = Offset(ix * sx, iy * sy),
                                style = Stroke(width = 2f * sx)
                            )
                        }

                        // Balín metálico (cromo realista)
                        val bx = ball.x * sx
                        val by = ball.y * sy
                        val br = ball.r * sx
                        drawCircle(Color.Black.copy(alpha = 0.34f), br, Offset(bx + 3f * sx, by + 4f * sy))
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White, Color(0xFFE2E8F0), Color(0xFF64748B), Color(0xFF1E293B)),
                                center = Offset(bx - br * 0.32f, by - br * 0.32f),
                                radius = br * 1.25f
                            ),
                            radius = br,
                            center = Offset(bx, by)
                        )
                    }

                    // Banner de ¡GOOOL!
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

            // Ayuda breve abajo
            Text(
                text = "Inclina el celular para mover el balín · Toca 🎯 para calibrar postura",
                fontSize = 11.sp,
                color = palette.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            )
        }

        if (showGoalBanner || matchFinished) {
            GoalConfettiOverlay(teamPrimary = teamColor, teamSecondary = teamSecondary)
        }

        // Diálogo de fin de partida (Contrarreloj, Torneo o 1 vs 1)
        if (matchFinished) {
            val isVersus = mode == GameMode.VERSUS
            val title = when {
                isVersus && versusState.winnerId == versusState.myPlayerId -> "¡Ganaste el 1 vs 1!"
                isVersus && versusState.winnerId == "draw" -> "¡Empate!"
                isVersus -> "Ganó ${versusState.opponentName}"
                mode == GameMode.TOURNAMENT -> "¡Cancha ${currentLevel.label} superada!"
                else -> "¡Tiempo terminado!"
            }
            val summary = when {
                isVersus -> "Marcador final: ${versusState.myName} ${versusState.myGoals} - ${versusState.opponentGoals} ${versusState.opponentName}"
                mode == GameMode.TOURNAMENT -> "Anotaste 3 goles en ${currentLevel.label} en ${formatClock(elapsedSeconds)}"
                else -> "¡Anotaste $goals goles en Contrarreloj (${currentLevel.label})!"
            }

            AlertDialog(
                onDismissRequest = {},
                containerColor = palette.surfaceCard,
                titleContentColor = palette.textPrimary,
                textContentColor = palette.textMuted,
                icon = {
                    Icon(Icons.Rounded.SportsSoccer, null, tint = teamColor, modifier = Modifier.size(36.dp))
                },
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
                            Text("Compartir resultado", color = teamColor, fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (isVersus) {
                                onVersusRematch()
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
                            isVersus -> "Revancha"
                            mode == GameMode.TOURNAMENT && currentLevel.number < 4 -> "Siguiente nivel"
                            else -> "Jugar otra vez"
                        }
                        Text(btnText, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onBack) {
                        Text("Menú", color = palette.textMuted)
                    }
                }
            )
        }
    }
}

@Composable
private fun SmallIconCard(
    icon: ImageVector,
    tint: Color,
    desc: String,
    onClick: () -> Unit
) {
    val palette = LocalFutbolitoPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(15.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.cardBorder),
        shadowElevation = 2.dp,
        modifier = Modifier.size(44.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = desc, tint = tint, modifier = Modifier.size(21.dp))
        }
    }
}

@Composable
private fun ModeCard(
    mode: GameMode,
    icon: ImageVector,
    meta: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFutbolitoPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = palette.surfaceCard,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else palette.cardBorder),
        shadowElevation = if (selected) 4.dp else 1.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(22.dp))
            Text(mode.title, fontSize = 14.sp, fontWeight = FontWeight.Black, color = palette.textPrimary)
            Text(meta, fontSize = 11.sp, color = palette.textMuted, maxLines = 1)
        }
    }
}

@Composable
private fun ToggleChipCard(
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
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = if (active) accent else palette.textMuted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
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

