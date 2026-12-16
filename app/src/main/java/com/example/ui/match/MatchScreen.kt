package com.example.ui.match

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.audio.FootballAudioEngine
import com.example.data.model.CameraMode
import com.example.data.model.GameMode
import com.example.data.model.GameSettings
import com.example.data.model.MatchConfig
import com.example.data.repository.FirebaseFootballRepository
import com.example.engine.sim.FootballSimulation
import com.example.engine.sim.MatchPhase
import com.example.engine.sim.PlayerControlInput
import com.example.engine.view.FootballSurfaceView
import com.example.ui.theme.BroadcastCrimson
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.FloodlightEmerald
import com.example.ui.theme.PitchObsidian
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun MatchScreen(
    config: MatchConfig,
    settings: GameSettings,
    currentUserId: String?,
    firebaseRepo: FirebaseFootballRepository?,
    audioEngine: FootballAudioEngine,
    onMatchCompleted: (homeScore: Int, awayScore: Int) -> Unit,
    onExitMatch: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val simulation = remember(config) {
        FootballSimulation(
            config = config,
            matchDurationRealMinutes = settings.matchDurationMinutes,
            audioEngine = audioEngine
        )
    }

    var activeCamera by remember { mutableStateOf(settings.cameraMode) }
    var hudState by remember { mutableStateOf(simulation.buildHudState()) }
    var showPauseModal by remember { mutableStateOf(false) }
    var subNotice by remember { mutableStateOf<String?>(null) }
    var onlinePingMs by remember { mutableStateOf<Long?>(null) }
    var guestSeq by remember { mutableLongStateOf(0L) }
    var surfaceRef by remember { mutableStateOf<FootballSurfaceView?>(null) }
    var matchRecorded by remember { mutableStateOf(false) }

    BackHandler {
        showPauseModal = !showPauseModal
        simulation.isPaused = showPauseModal
    }

    // Audio lifecycle
    DisposableEffect(Unit) {
        audioEngine.enabled = settings.audioEnabled
        audioEngine.sfxVolume = settings.sfxVolume
        audioEngine.crowdVolume = settings.crowdVolume
        audioEngine.startStadiumAmbience()
        onDispose {
            audioEngine.stopStadiumAmbience()
        }
    }

    // Keep SurfaceView settings synced
    LaunchedEffect(activeCamera, settings) {
        surfaceRef?.updateSettings(activeCamera, settings.graphicsQuality, settings.weatherMode)
    }

    // HUD refresh ticker (~15Hz) + Full-Time match reporting
    LaunchedEffect(simulation) {
        while (true) {
            hudState = simulation.buildHudState()
            if (hudState.phase == MatchPhase.FULL_TIME && !matchRecorded) {
                matchRecorded = true
                onMatchCompleted(hudState.homeScore, hudState.awayScore)
            }
            delay(65L)
        }
    }

    // Real-time Online Multiplayer Sync (Host publishes authoritative state; Guest streams inputs & reads state)
    if ((config.mode == GameMode.ONLINE_HOST || config.mode == GameMode.ONLINE_GUEST) &&
        config.onlineRoomCode.isNotBlank() &&
        firebaseRepo != null &&
        currentUserId != null
    ) {
        // Snapshot listener for both Host (reads guest inputs & heartbeat) and Guest (reads authoritative ball/players)
        LaunchedEffect(config.onlineRoomCode) {
            firebaseRepo.observeRoom(config.onlineRoomCode).collectLatest { room ->
                if (room == null) return@collectLatest
                val now = System.currentTimeMillis()
                if (config.mode == GameMode.ONLINE_HOST) {
                    if (room.guestHeartbeat > 0L) {
                        onlinePingMs = (now - room.guestHeartbeat).coerceIn(18L, 999L)
                    }
                    simulation.updateP2Input(
                        PlayerControlInput(
                            moveX = room.guestInputX.toFloat(),
                            moveY = room.guestInputY.toFloat(),
                            sprint = room.guestSprint,
                            passPressed = room.guestAction == "PASS",
                            shootPressed = room.guestAction == "SHOOT",
                            throughPressed = room.guestAction == "THRU",
                            tacklePressed = room.guestAction == "TACKLE",
                            switchPressed = room.guestAction == "SWITCH"
                        )
                    )
                } else {
                    if (room.hostHeartbeat > 0L) {
                        onlinePingMs = (now - room.hostHeartbeat).coerceIn(18L, 999L)
                    }
                    simulation.applyNetworkState(room)
                }
            }
        }

        // Host authoritative publish loop (~12Hz)
        if (config.mode == GameMode.ONLINE_HOST) {
            LaunchedEffect(config.onlineRoomCode) {
                while (true) {
                    val finished = simulation.phase == MatchPhase.FULL_TIME
                    val winner = when {
                        !finished -> ""
                        simulation.homeScore > simulation.awayScore -> currentUserId
                        simulation.awayScore > simulation.homeScore -> "GUEST"
                        else -> "DRAW"
                    }
                    firebaseRepo.syncHostMatchState(
                        roomCode = config.onlineRoomCode,
                        ballX = simulation.ball.x.toDouble(),
                        ballY = simulation.ball.y.toDouble(),
                        ballZ = simulation.ball.z.toDouble(),
                        ballVx = simulation.ball.vx.toDouble(),
                        ballVy = simulation.ball.vy.toDouble(),
                        ballVz = simulation.ball.vz.toDouble(),
                        playerPositions = simulation.exportNetworkPositions(),
                        hostScore = simulation.homeScore,
                        guestScore = simulation.awayScore,
                        matchSeconds = simulation.currentMatchSecondsTotal(),
                        matchHalf = simulation.half,
                        lastEvent = simulation.lastEventCode,
                        finished = finished,
                        winnerUid = winner
                    )
                    if (finished) break
                    delay(85L)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(PitchObsidian)) {
        // 1. OpenGL ES 3.0 3D Stadium & Match Renderer
        AndroidView(
            factory = { ctx ->
                FootballSurfaceView(
                    context = ctx,
                    simulation = simulation,
                    initialCamera = activeCamera,
                    initialQuality = settings.graphicsQuality,
                    initialWeather = settings.weatherMode
                ).also { surfaceRef = it }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Multi-Touch Controls (P1 + P2 in Local 2P, or P1/Guest in Single/Online)
        if (hudState.phase == MatchPhase.LIVE || hudState.phase == MatchPhase.PENALTY_SHOOTOUT || hudState.phase == MatchPhase.SET_PIECE) {
            MatchControlsOverlay(
                isLocalTwoPlayer = config.mode == GameMode.LOCAL_2P,
                settings = settings,
                onP1InputChanged = { inp ->
                    if (config.mode == GameMode.ONLINE_GUEST && firebaseRepo != null) {
                        guestSeq++
                        val actionStr = when {
                            inp.shootPressed -> "SHOOT"
                            inp.passPressed -> "PASS"
                            inp.throughPressed -> "THRU"
                            inp.tacklePressed -> "TACKLE"
                            inp.switchPressed -> "SWITCH"
                            else -> "NONE"
                        }
                        scope.launch {
                            firebaseRepo.sendGuestInput(
                                roomCode = config.onlineRoomCode,
                                inputX = inp.moveX.toDouble(),
                                inputY = inp.moveY.toDouble(),
                                sprint = inp.sprint,
                                action = actionStr,
                                seq = guestSeq
                            )
                        }
                    } else {
                        simulation.updateP1Input(inp)
                    }
                },
                onP2InputChanged = { inp ->
                    simulation.updateP2Input(inp)
                }
            )
        }

        // 3. Broadcast HUD
        MatchHud(
            homeTeam = simulation.homeTeam,
            awayTeam = simulation.awayTeam,
            hud = hudState,
            gameMode = config.mode,
            cameraMode = activeCamera,
            pingMs = onlinePingMs,
            onCycleCamera = {
                val modes = listOf(CameraMode.BROADCAST, CameraMode.WIDE, CameraMode.DYNAMIC, CameraMode.PLAYER_FOLLOW)
                val next = modes[(modes.indexOf(activeCamera) + 1) % modes.size]
                activeCamera = next
            },
            onPauseClicked = {
                showPauseModal = true
                simulation.isPaused = true
            }
        )

        // 4. Half-Time / Extra-Time / Full-Time / Pause Overlays
        when {
            hudState.phase == MatchPhase.HALF_TIME || hudState.phase == MatchPhase.EXTRA_TIME_BREAK -> {
                CenterMatchDialog(
                    title = if (hudState.phase == MatchPhase.HALF_TIME) "HALF TIME" else "EXTRA TIME",
                    subtitle = "${simulation.homeTeam.name} ${hudState.homeScore} - ${hudState.awayScore} ${simulation.awayTeam.name}",
                    stats = "Shots: ${hudState.homeShots} - ${hudState.awayShots}  •  Possession: ${hudState.homePossessionPct}% - ${100 - hudState.homePossessionPct}%",
                    primaryLabel = "START NEXT HALF",
                    onPrimary = { simulation.resumeFromBreak() },
                    secondaryLabel = if (simulation.getAvailableBenchCount(true) > 0) "MAKE SUBSTITUTION (${simulation.getAvailableBenchCount(true)})" else null,
                    onSecondary = {
                        val subbed = simulation.substitutePlayer(true, simulation.p1ControlledIdx)
                        if (subbed != null) subNotice = "Substituted in: $subbed"
                    },
                    notice = subNotice
                )
            }
            hudState.phase == MatchPhase.FULL_TIME -> {
                val winnerText = when {
                    hudState.homeScore > hudState.awayScore -> "${simulation.homeTeam.name} Wins!"
                    hudState.awayScore > hudState.homeScore -> "${simulation.awayTeam.name} Wins!"
                    else -> "Match Drawn!"
                }
                CenterMatchDialog(
                    title = "FULL TIME",
                    subtitle = "$winnerText (${hudState.homeScore} - ${hudState.awayScore})",
                    stats = "Shots: ${hudState.homeShots} - ${hudState.awayShots}  •  Cards: ${hudState.homeYellowCards}Y/${hudState.homeRedCards}R vs ${hudState.awayYellowCards}Y/${hudState.awayRedCards}R",
                    primaryLabel = "RETURN TO MENU",
                    onPrimary = onExitMatch,
                    secondaryLabel = "REMATCH",
                    onSecondary = {
                        matchRecorded = false
                        simulation.setupInitialKickoffOrDrill()
                    },
                    notice = null
                )
            }
            showPauseModal -> {
                CenterMatchDialog(
                    title = "MATCH PAUSED",
                    subtitle = "${simulation.homeTeam.shortName} ${hudState.homeScore} - ${hudState.awayScore} ${simulation.awayTeam.shortName}",
                    stats = "Camera: ${activeCamera.label}  •  Possession: ${hudState.homePossessionPct}%",
                    primaryLabel = "RESUME MATCH",
                    onPrimary = {
                        showPauseModal = false
                        simulation.isPaused = false
                    },
                    secondaryLabel = if (simulation.getAvailableBenchCount(true) > 0) "SUBSTITUTE PLAYER (${simulation.getAvailableBenchCount(true)})" else null,
                    onSecondary = {
                        val subbed = simulation.substitutePlayer(true, simulation.p1ControlledIdx)
                        if (subbed != null) subNotice = "Fresh legs: $subbed"
                    },
                    destructiveLabel = "QUIT MATCH",
                    onDestructive = {
                        if ((config.mode == GameMode.ONLINE_HOST || config.mode == GameMode.ONLINE_GUEST) && firebaseRepo != null && config.onlineRoomCode.isNotBlank()) {
                            scope.launch {
                                firebaseRepo.forfeitRoom(config.onlineRoomCode, if (config.mode == GameMode.ONLINE_HOST) "GUEST" else "HOST")
                            }
                        }
                        onExitMatch()
                    },
                    notice = subNotice
                )
            }
        }
    }
}

@Composable
private fun CenterMatchDialog(
    title: String,
    subtitle: String,
    stats: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    destructiveLabel: String? = null,
    onDestructive: (() -> Unit)? = null,
    notice: String? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchObsidian.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .border(1.dp, ChampionshipGold.copy(alpha = 0.5f), RoundedCornerShape(18.dp)),
            shape = RoundedCornerShape(18.dp),
            color = CardSurface,
            tonalElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(title, style = MaterialTheme.typography.headlineLarge, color = ChampionshipGold)
                Spacer(Modifier.height(6.dp))
                Text(subtitle, style = MaterialTheme.typography.titleLarge, color = Color.White)
                Spacer(Modifier.height(6.dp))
                Text(stats, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (notice != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(notice, style = MaterialTheme.typography.labelLarge, color = FloodlightEmerald)
                }
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onPrimary,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dialog_primary_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = FloodlightEmerald, contentColor = PitchObsidian)
                ) {
                    Text(primaryLabel, fontWeight = FontWeight.Bold)
                }
                if (secondaryLabel != null && onSecondary != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onSecondary,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(secondaryLabel, color = Color.White)
                    }
                }
                if (destructiveLabel != null && onDestructive != null) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onDestructive,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dialog_quit_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = BroadcastCrimson, contentColor = Color.White)
                    ) {
                        Text(destructiveLabel, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
