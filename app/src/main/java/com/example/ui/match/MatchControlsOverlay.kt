package com.example.ui.match

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GameSettings
import com.example.engine.sim.PlayerControlInput
import com.example.ui.theme.BroadcastCrimson
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FloodlightEmerald
import kotlin.math.sqrt

/**
 * Multi-touch simultaneous control overlay.
 * In Single/Online mode: Left virtual joystick + Right action cluster.
 * In Local 2-Player mode: Left half = P1 Joystick + P1 Action Buttons;
 *                         Right half = P2 Independent Joystick + P2 Action Buttons.
 * Uses independent pointerInput scopes and tracks pointer IDs so P1 and P2 never block each other.
 */
@Composable
fun MatchControlsOverlay(
    isLocalTwoPlayer: Boolean,
    settings: GameSettings,
    onP1InputChanged: (PlayerControlInput) -> Unit,
    onP2InputChanged: (PlayerControlInput) -> Unit
) {
    val scale = settings.controlSizeScale.coerceIn(0.75f, 1.35f)
    val alpha = settings.controlTransparency.coerceIn(0.4f, 1.0f)
    val edgePad = (16f * settings.controlEdgePadding).dp

    var p1State by remember { mutableStateOf(PlayerControlInput()) }
    var p2State by remember { mutableStateOf(PlayerControlInput()) }

    fun updateP1(transform: (PlayerControlInput) -> PlayerControlInput) {
        p1State = transform(p1State)
        onP1InputChanged(p1State)
    }

    fun updateP2(transform: (PlayerControlInput) -> PlayerControlInput) {
        p2State = transform(p2State)
        onP2InputChanged(p2State)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(alpha)
            .padding(horizontal = edgePad, vertical = 14.dp)
    ) {
        if (!isLocalTwoPlayer) {
            // Single-Player / Online Controls: Left Joystick, Right Buttons
            VirtualJoystick(
                size = (128f * scale).dp,
                accentColor = FloodlightEmerald,
                label = "MOVE",
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .testTag("p1_joystick"),
                onMove = { mx, my -> updateP1 { it.copy(moveX = mx, moveY = my) } }
            )

            ActionButtonCluster(
                accentColor = FloodlightEmerald,
                btnScale = scale,
                compact = false,
                tagPrefix = "p1",
                modifier = Modifier.align(Alignment.BottomEnd),
                onSprint = { down -> updateP1 { it.copy(sprint = down) } },
                onPass = { down -> updateP1 { it.copy(passPressed = down) } },
                onShoot = { down -> updateP1 { it.copy(shootPressed = down) } },
                onThrough = { down -> updateP1 { it.copy(throughPressed = down) } },
                onTackle = { down -> updateP1 { it.copy(tacklePressed = down) } },
                onSwitch = { down -> updateP1 { it.copy(switchPressed = down) } }
            )
        } else {
            // LOCAL 2-PLAYER ON ONE PHONE: Independent Left & Right multi-touch zones!
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // LEFT SIDE = PLAYER 1
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Start
                ) {
                    VirtualJoystick(
                        size = (104f * scale).dp,
                        accentColor = FloodlightEmerald,
                        label = "P1",
                        modifier = Modifier.testTag("p1_joystick"),
                        onMove = { mx, my -> updateP1 { it.copy(moveX = mx, moveY = my) } }
                    )
                    Spacer(Modifier.width(8.dp))
                    ActionButtonCluster(
                        accentColor = FloodlightEmerald,
                        btnScale = scale * 0.85f,
                        compact = true,
                        tagPrefix = "p1",
                        onSprint = { down -> updateP1 { it.copy(sprint = down) } },
                        onPass = { down -> updateP1 { it.copy(passPressed = down) } },
                        onShoot = { down -> updateP1 { it.copy(shootPressed = down) } },
                        onThrough = { down -> updateP1 { it.copy(throughPressed = down) } },
                        onTackle = { down -> updateP1 { it.copy(tacklePressed = down) } },
                        onSwitch = { down -> updateP1 { it.copy(switchPressed = down) } }
                    )
                }

                // RIGHT SIDE = PLAYER 2
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.End
                ) {
                    ActionButtonCluster(
                        accentColor = ElectricCyan,
                        btnScale = scale * 0.85f,
                        compact = true,
                        tagPrefix = "p2",
                        onSprint = { down -> updateP2 { it.copy(sprint = down) } },
                        onPass = { down -> updateP2 { it.copy(passPressed = down) } },
                        onShoot = { down -> updateP2 { it.copy(shootPressed = down) } },
                        onThrough = { down -> updateP2 { it.copy(throughPressed = down) } },
                        onTackle = { down -> updateP2 { it.copy(tacklePressed = down) } },
                        onSwitch = { down -> updateP2 { it.copy(switchPressed = down) } }
                    )
                    Spacer(Modifier.width(8.dp))
                    VirtualJoystick(
                        size = (104f * scale).dp,
                        accentColor = ElectricCyan,
                        label = "P2",
                        modifier = Modifier.testTag("p2_joystick"),
                        onMove = { mx, my -> updateP2 { it.copy(moveX = mx, moveY = my) } }
                    )
                }
            }
        }
    }
}

@Composable
fun VirtualJoystick(
    size: Dp,
    accentColor: Color,
    label: String,
    modifier: Modifier = Modifier,
    onMove: (Float, Float) -> Unit
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(size)
            .pointerInput(label) {
                awaitPointerEventScope {
                    var activePointer: PointerId? = null
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val maxRadius = (this.size.width / 2f) * 0.72f
                    while (true) {
                        val event = awaitPointerEvent()
                        val changes = event.changes
                        if (activePointer == null) {
                            val down = changes.firstOrNull { it.pressed }
                            if (down != null) {
                                activePointer = down.id
                            }
                        }
                        val tracked = changes.firstOrNull { it.id == activePointer }
                        if (tracked == null || !tracked.pressed) {
                            activePointer = null
                            knobOffset = Offset.Zero
                            onMove(0f, 0f)
                        } else {
                            val delta = tracked.position - center
                            val dist = sqrt(delta.x * delta.x + delta.y * delta.y)
                            val clamped = if (dist > maxRadius && dist > 0.01f) {
                                delta * (maxRadius / dist)
                            } else {
                                delta
                            }
                            knobOffset = clamped
                            onMove(
                                (clamped.x / maxRadius).coerceIn(-1f, 1f),
                                (clamped.y / maxRadius).coerceIn(-1f, 1f)
                            )
                            tracked.consume()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            drawCircle(color = Color.Black.copy(alpha = 0.45f), radius = r)
            drawCircle(
                color = accentColor.copy(alpha = 0.55f),
                radius = r - 2f,
                style = Stroke(width = 3f)
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.85f),
                radius = r * 0.36f,
                center = center + knobOffset
            )
        }
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp)
        )
    }
}

@Composable
private fun ActionButtonCluster(
    accentColor: Color,
    btnScale: Float,
    compact: Boolean,
    tagPrefix: String,
    modifier: Modifier = Modifier,
    onSprint: (Boolean) -> Unit,
    onPass: (Boolean) -> Unit,
    onShoot: (Boolean) -> Unit,
    onThrough: (Boolean) -> Unit,
    onTackle: (Boolean) -> Unit,
    onSwitch: (Boolean) -> Unit
) {
    val primarySize = (54f * btnScale).coerceAtLeast(48f).dp
    val secSize = (48f * btnScale).coerceAtLeast(48f).dp
    val gap = if (compact) 5.dp else 8.dp

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            TouchActionButton("SWITCH", secSize, Color(0xFF334155), "${tagPrefix}_switch", onSwitch)
            TouchActionButton("SPRINT", secSize, ChampionshipGold, "${tagPrefix}_sprint", onSprint)
            if (!compact) {
                TouchActionButton("THRU", secSize, ElectricCyan, "${tagPrefix}_through", onThrough)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            TouchActionButton("TACKLE", secSize, BroadcastCrimson, "${tagPrefix}_tackle", onTackle)
            TouchActionButton("PASS", primarySize, accentColor, "${tagPrefix}_pass", onPass)
            TouchActionButton("SHOOT", primarySize, ChampionshipGold, "${tagPrefix}_shoot", onShoot)
        }
    }
}

@Composable
private fun TouchActionButton(
    label: String,
    size: Dp,
    color: Color,
    testTag: String,
    onPressChange: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = if (pressed) 0.92f else 0.48f))
            .border(2.dp, color.copy(alpha = 0.9f), CircleShape)
            .testTag(testTag)
            .pointerInput(testTag) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val isDown = event.changes.any { it.pressed }
                        if (isDown != pressed) {
                            pressed = isDown
                            onPressChange(isDown)
                        }
                        event.changes.forEach { if (it.pressed) it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
    }
}
