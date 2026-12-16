package com.example.ui.match

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CameraMode
import com.example.data.model.GameMode
import com.example.data.model.Team
import com.example.engine.sim.HudMatchState
import com.example.engine.sim.MatchPhase
import com.example.ui.theme.BroadcastCrimson
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FloodlightEmerald
import com.example.ui.theme.PitchObsidian
import java.util.Locale

@Composable
fun MatchHud(
    homeTeam: Team,
    awayTeam: Team,
    hud: HudMatchState,
    gameMode: GameMode,
    cameraMode: CameraMode,
    pingMs: Long?,
    onCycleCamera: () -> Unit,
    onPauseClicked: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Top Broadcast Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // Left: P1 Player Stamina + Cards
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = PitchObsidian.copy(alpha = 0.78f),
                modifier = Modifier.border(1.dp, FloodlightEmerald.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp).width(142.dp)) {
                    Text(
                        text = "P1 • ${hud.p1PlayerName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = FloodlightEmerald,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = { hud.p1Stamina },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                        color = if (hud.p1Stamina > 0.3f) FloodlightEmerald else BroadcastCrimson,
                        trackColor = Color.White.copy(alpha = 0.15f)
                    )
                }
            }

            // Center: Scoreboard + Match Clock + Online Ping
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PitchObsidian.copy(alpha = 0.88f),
                modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TeamBadgePill(homeTeam.shortName, Color(homeTeam.primaryColorArgb))
                    Text(
                        text = "${hud.homeScore} - ${hud.awayScore}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("match_score_text")
                    )
                    TeamBadgePill(awayTeam.shortName, Color(awayTeam.primaryColorArgb))

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(FloodlightEmerald.copy(alpha = 0.18f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        val timeText = if (gameMode == GameMode.TRAINING) {
                            "DRILL ${hud.drillScore}/${hud.drillAttempts}"
                        } else {
                            String.format(Locale.US, "%02d:%02d • H%d", hud.matchMinute, hud.matchSecond, hud.half)
                        }
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = FloodlightEmerald
                        )
                    }

                    if (pingMs != null && (gameMode == GameMode.ONLINE_HOST || gameMode == GameMode.ONLINE_GUEST)) {
                        val pingColor = when {
                            pingMs < 90 -> FloodlightEmerald
                            pingMs < 200 -> ChampionshipGold
                            else -> BroadcastCrimson
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Wifi, contentDescription = "Ping", tint = pingColor, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("${pingMs}ms", style = MaterialTheme.typography.labelSmall, color = pingColor)
                        }
                    }
                }
            }

            // Right: P2 Stamina (if 2P) + Camera + Pause
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (gameMode == GameMode.LOCAL_2P) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PitchObsidian.copy(alpha = 0.78f),
                        modifier = Modifier.border(1.dp, ElectricCyan.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp).width(136.dp)) {
                            Text(
                                text = "P2 • ${hud.p2PlayerName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { hud.p2Stamina },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                color = if (hud.p2Stamina > 0.3f) ElectricCyan else BroadcastCrimson,
                                trackColor = Color.White.copy(alpha = 0.15f)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CardSurface.copy(alpha = 0.85f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onCycleCamera,
                            modifier = Modifier.testTag("camera_switch_button")
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = "Switch camera: ${cameraMode.label}", tint = ChampionshipGold, modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = onPauseClicked,
                            modifier = Modifier.testTag("pause_match_button")
                        ) {
                            Icon(Icons.Default.Pause, contentDescription = "Pause match", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        }

        // Goal / Foul / Replay Event Banner
        AnimatedVisibility(
            visible = hud.eventBanner != null || hud.phase == MatchPhase.GOAL_REPLAY,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 58.dp)
        ) {
            if (hud.phase == MatchPhase.GOAL_REPLAY) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ChampionshipGold
                ) {
                    Text(
                        text = "INSTANT GOAL REPLAY • SLOW MOTION",
                        style = MaterialTheme.typography.labelLarge,
                        color = PitchObsidian,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                    )
                }
            } else if (hud.eventBanner != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (hud.eventBanner.isHome) FloodlightEmerald else ElectricCyan
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = hud.eventBanner.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = PitchObsidian,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = hud.eventBanner.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PitchObsidian.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamBadgePill(shortName: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, Color.White, CircleShape)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = shortName,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            fontSize = 13.sp
        )
    }
}
