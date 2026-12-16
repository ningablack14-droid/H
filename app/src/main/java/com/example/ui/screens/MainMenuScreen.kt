package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UserProfile
import com.example.ui.theme.BroadcastCrimson
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FloodlightEmerald
import com.example.ui.theme.PitchObsidian

enum class MenuDestination {
    PLAY_SINGLE,
    ONLINE_MULTIPLAYER,
    LOCAL_TWO_PLAYER,
    CAREER_MODE,
    TRAINING,
    TEAMS,
    SETTINGS,
    PROFILE
}

@Composable
fun MainMenuScreen(
    isGuest: Boolean,
    profile: UserProfile?,
    careerLevel: Int,
    pendingInvitesCount: Int,
    onNavigate: (MenuDestination) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchObsidian)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_stadium_hero_1797425597790),
            contentDescription = "Stadium arena backdrop",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.38f
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            PitchObsidian.copy(alpha = 0.96f),
                            PitchObsidian.copy(alpha = 0.78f),
                            PitchObsidian.copy(alpha = 0.90f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Left Hero Column
            Column(
                modifier = Modifier
                    .weight(0.36f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(FloodlightEmerald),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.SportsSoccer, contentDescription = null, tint = PitchObsidian, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("ULTIMATE FOOTBALL", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                            Text("4K 3D EDITION", style = MaterialTheme.typography.labelSmall, color = ChampionshipGold)
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardSurface.copy(alpha = 0.9f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, FloodlightEmerald.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = if (isGuest) "GUEST MANAGER" else (profile?.displayName ?: "PRO MANAGER").uppercase(),
                                style = MaterialTheme.typography.titleLarge,
                                color = FloodlightEmerald
                            )
                            Spacer(Modifier.height(4.dp))
                            val statsLine = if (isGuest) {
                                "Offline Local & 2-Player Ready"
                            } else {
                                "Rating ${profile?.rating ?: 1000} • W${profile?.wins ?: 0} D${profile?.draws ?: 0} L${profile?.losses ?: 0}"
                            }
                            Text(statsLine, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Career Tier $careerLevel",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampionshipGold
                            )
                        }
                    }
                }

                // Featured Trophy Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onNavigate(MenuDestination.CAREER_MODE) }
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_tactics_banner_1797425596010),
                        contentDescription = "Champions Career",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, PitchObsidian.copy(alpha = 0.92f))))
                            .padding(12.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Text("CHAMPIONS CAREER • TIER $careerLevel", style = MaterialTheme.typography.labelLarge, color = ChampionshipGold)
                    }
                }
            }

            // Right 8-Tile Mode Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(0.64f).fillMaxHeight(),
                contentPadding = PaddingValues(2.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    MenuModeTile(
                        title = "PLAY",
                        subtitle = "11v11 Single Player vs AI",
                        icon = Icons.Default.PlayArrow,
                        accent = FloodlightEmerald,
                        tag = "menu_play",
                        onClick = { onNavigate(MenuDestination.PLAY_SINGLE) }
                    )
                }
                item {
                    MenuModeTile(
                        title = "TWO PLAYERS ON ONE PHONE",
                        subtitle = "Split Multi-Touch • Same Pitch",
                        icon = Icons.Default.SportsEsports,
                        accent = ElectricCyan,
                        tag = "menu_local_2p",
                        onClick = { onNavigate(MenuDestination.LOCAL_TWO_PLAYER) }
                    )
                }
                item {
                    MenuModeTile(
                        title = "ONLINE MATCH",
                        subtitle = "Rooms, Codes & Live Matchmaking",
                        icon = Icons.Default.Public,
                        accent = ChampionshipGold,
                        tag = "menu_online",
                        onClick = { onNavigate(MenuDestination.ONLINE_MULTIPLAYER) }
                    )
                }
                item {
                    MenuModeTile(
                        title = "CAREER MODE",
                        subtitle = "Climb League Tiers & Win Cups",
                        icon = Icons.Default.EmojiEvents,
                        accent = Color(0xFFFF8A65),
                        tag = "menu_career",
                        onClick = { onNavigate(MenuDestination.CAREER_MODE) }
                    )
                }
                item {
                    MenuModeTile(
                        title = "TRAINING",
                        subtitle = "Penalties, Free Kicks, GK & Shooting",
                        icon = Icons.Default.FitnessCenter,
                        accent = Color(0xFF81C784),
                        tag = "menu_training",
                        onClick = { onNavigate(MenuDestination.TRAINING) }
                    )
                }
                item {
                    MenuModeTile(
                        title = "TEAMS",
                        subtitle = "Clubs, National Squads & Custom",
                        icon = Icons.Default.Groups,
                        accent = Color(0xFF64B5F6),
                        tag = "menu_teams",
                        onClick = { onNavigate(MenuDestination.TEAMS) }
                    )
                }
                item {
                    MenuModeTile(
                        title = "SETTINGS",
                        subtitle = "4K Graphics, 30/60/90 FPS, Controls",
                        icon = Icons.Default.Settings,
                        accent = Color(0xFFB0BEC5),
                        tag = "menu_settings",
                        onClick = { onNavigate(MenuDestination.SETTINGS) }
                    )
                }
                item {
                    MenuModeTile(
                        title = if (pendingInvitesCount > 0) "PROFILE ($pendingInvitesCount INV)" else "PROFILE",
                        subtitle = "Stats, Leaderboard & Friends",
                        icon = Icons.Default.Person,
                        accent = if (pendingInvitesCount > 0) BroadcastCrimson else Color(0xFFCE93D8),
                        tag = "menu_profile",
                        onClick = { onNavigate(MenuDestination.PROFILE) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuModeTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(82.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        color = CardSurface.copy(alpha = 0.90f),
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}
