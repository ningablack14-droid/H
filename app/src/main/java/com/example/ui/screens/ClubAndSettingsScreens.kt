package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.model.CameraMode
import com.example.data.model.Formation
import com.example.data.model.FriendEntry
import com.example.data.model.GameSettings
import com.example.data.model.GraphicsQuality
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MatchRecord
import com.example.data.model.TeamDatabase
import com.example.data.model.UserProfile
import com.example.data.model.WeatherMode
import com.example.ui.auth.GoogleSignInMiniButton
import com.example.ui.auth.signOutFromGoogle
import com.example.ui.theme.BroadcastCrimson
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FloodlightEmerald
import com.example.ui.theme.PitchObsidian
import com.example.viewmodel.UiState

@Composable
fun TeamsDatabaseScreen(onBack: () -> Unit) {
    BackHandler { onBack() }

    var teamsList by remember { mutableStateOf(TeamDatabase.teams) }
    var selectedTeam by remember { mutableStateOf(teamsList.first()) }
    var showAddClub by remember { mutableStateOf(false) }
    var newClubName by remember { mutableStateOf("") }
    var newClubCode by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Text("CLUBS & NATIONAL TEAMS", style = MaterialTheme.typography.headlineMedium, color = FloodlightEmerald)
            }
            Button(
                onClick = { showAddClub = !showAddClub },
                colors = ButtonDefaults.buttonColors(containerColor = ChampionshipGold, contentColor = PitchObsidian)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (showAddClub) "CANCEL" else "CREATE CLUB", fontWeight = FontWeight.Bold)
            }
        }

        if (showAddClub) {
            Surface(shape = RoundedCornerShape(14.dp), color = CardSurface, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newClubName,
                        onValueChange = { newClubName = it },
                        label = { Text("Club Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newClubCode,
                        onValueChange = { newClubCode = it.uppercase().take(3) },
                        label = { Text("3-Letter Tag") },
                        singleLine = true,
                        modifier = Modifier.width(120.dp)
                    )
                    Button(
                        onClick = {
                            if (newClubName.isNotBlank()) {
                                val created = TeamDatabase.addCustomTeam(
                                    name = newClubName.trim(),
                                    shortName = newClubCode.ifBlank { newClubName.take(3) },
                                    primaryColor = 0xFF00E676,
                                    secondaryColor = 0xFF0F1724,
                                    formation = Formation.F_4_3_3
                                )
                                teamsList = TeamDatabase.teams
                                selectedTeam = created
                                newClubName = ""
                                newClubCode = ""
                                showAddClub = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = FloodlightEmerald, contentColor = PitchObsidian)
                    ) {
                        Text("ADD", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LazyColumn(modifier = Modifier.weight(0.44f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(teamsList) { team ->
                    val active = team.id == selectedTeam.id
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(if (active) 2.dp else 1.dp, if (active) FloodlightEmerald else Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                            .clickable { selectedTeam = team },
                        color = CardSurface
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(Color(team.primaryColorArgb)))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(team.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text("${team.region} • ${team.formation.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("${team.overallRating}", style = MaterialTheme.typography.titleLarge, color = ChampionshipGold)
                        }
                    }
                }
            }

            Surface(shape = RoundedCornerShape(16.dp), color = CardSurface, modifier = Modifier.weight(0.56f)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(selectedTeam.name.uppercase(), style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        Text(
                            "ATT ${selectedTeam.attackRating} • MID ${selectedTeam.midfieldRating} • DEF ${selectedTeam.defenseRating}",
                            style = MaterialTheme.typography.labelLarge,
                            color = FloodlightEmerald
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(selectedTeam.roster) { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(PitchObsidian.copy(alpha = 0.5f))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("${p.position.code} #${p.number}", style = MaterialTheme.typography.labelSmall, color = ChampionshipGold, modifier = Modifier.width(64.dp))
                                    Text(p.name, style = MaterialTheme.typography.bodyLarge, color = Color.White)
                                }
                                Text(
                                    "SPD ${p.speed} SHO ${p.shooting} PAS ${p.passing} DEF ${p.defense} | ${p.overall}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FloodlightEmerald
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: GameSettings,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.width(8.dp))
            Text("GRAPHICS, AUDIO & CONTROLS SETTINGS", style = MaterialTheme.typography.headlineMedium, color = FloodlightEmerald)
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = CardSurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("RENDERING QUALITY & ADAPTIVE RESOLUTION", style = MaterialTheme.typography.labelLarge, color = ChampionshipGold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GraphicsQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = settings.graphicsQuality == q,
                                    onClick = { onUpdateSettings { it.copy(graphicsQuality = q) } },
                                    label = { Text(q.label) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("TARGET FRAME RATE (FPS)", style = MaterialTheme.typography.labelLarge, color = ChampionshipGold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30, 60, 90).forEach { fps ->
                                FilterChip(
                                    selected = settings.targetFps == fps,
                                    onClick = { onUpdateSettings { it.copy(targetFps = fps) } },
                                    label = { Text("$fps FPS") }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Surface(shape = RoundedCornerShape(14.dp), color = CardSurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("DEFAULT CAMERA & MATCH LENGTH", style = MaterialTheme.typography.labelLarge, color = ChampionshipGold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(CameraMode.BROADCAST, CameraMode.WIDE, CameraMode.DYNAMIC, CameraMode.PLAYER_FOLLOW).forEach { cam ->
                                FilterChip(
                                    selected = settings.cameraMode == cam,
                                    onClick = { onUpdateSettings { it.copy(cameraMode = cam) } },
                                    label = { Text(cam.label) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2, 4, 6, 10).forEach { mins ->
                                FilterChip(
                                    selected = settings.matchDurationMinutes == mins,
                                    onClick = { onUpdateSettings { it.copy(matchDurationMinutes = mins) } },
                                    label = { Text("$mins min / 90'") }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Surface(shape = RoundedCornerShape(14.dp), color = CardSurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("AUDIO & STADIUM CROWD SFX", style = MaterialTheme.typography.labelLarge, color = ChampionshipGold)
                            Switch(checked = settings.audioEnabled, onCheckedChange = { on -> onUpdateSettings { it.copy(audioEnabled = on) } })
                        }
                        Text("SFX Volume (${(settings.sfxVolume * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Slider(value = settings.sfxVolume, onValueChange = { v -> onUpdateSettings { it.copy(sfxVolume = v) } })
                        Text("Crowd Ambience (${(settings.crowdVolume * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Slider(value = settings.crowdVolume, onValueChange = { v -> onUpdateSettings { it.copy(crowdVolume = v) } })
                    }
                }
            }

            item {
                Surface(shape = RoundedCornerShape(14.dp), color = CardSurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("MOBILE TOUCH CONTROLS CUSTOMIZATION", style = MaterialTheme.typography.labelLarge, color = ChampionshipGold)
                        Text("Button Size (${(settings.controlSizeScale * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Slider(value = settings.controlSizeScale, valueRange = 0.75f..1.35f, onValueChange = { v -> onUpdateSettings { it.copy(controlSizeScale = v) } })
                        Text("Opacity (${(settings.controlTransparency * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Slider(value = settings.controlTransparency, valueRange = 0.45f..1.0f, onValueChange = { v -> onUpdateSettings { it.copy(controlTransparency = v) } })
                        Text("Edge Inset (${(settings.controlEdgePadding * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Slider(value = settings.controlEdgePadding, valueRange = 0.5f..2.0f, onValueChange = { v -> onUpdateSettings { it.copy(controlEdgePadding = v) } })
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileAndSocialScreen(
    isGuest: Boolean,
    profile: UserProfile?,
    matchHistory: List<MatchRecord>,
    leaderboardState: UiState<List<LeaderboardEntry>>,
    friends: List<FriendEntry>,
    invitations: List<com.example.data.model.MatchInvitation>,
    statusMessage: String?,
    onAuthSuccess: () -> Unit,
    onSignedOut: () -> Unit,
    onAddFriend: (LeaderboardEntry) -> Unit,
    onInviteFriend: (String) -> Unit,
    onRespondInvite: (com.example.data.model.MatchInvitation, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var tabIdx by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Text("PLAYER PROFILE, LEADERBOARD & FRIENDS", style = MaterialTheme.typography.headlineMedium, color = FloodlightEmerald)
            }
            if (!isGuest) {
                OutlinedButton(
                    onClick = { signOutFromGoogle(credentialManager, scope, onSignedOut) },
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Text("SIGN OUT", color = BroadcastCrimson)
                }
            }
        }

        if (isGuest) {
            Surface(shape = RoundedCornerShape(16.dp), color = CardSurface, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("GUEST ACCOUNT (LOCAL ONLY)", style = MaterialTheme.typography.titleLarge, color = ChampionshipGold)
                    Spacer(Modifier.height(6.dp))
                    Text("Sign in with Google to save cloud match history, climb the global leaderboard, and play with friends online.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(14.dp))
                    GoogleSignInMiniButton(onAuthSuccess = onAuthSuccess)
                }
            }
            return
        }

        TabRow(selectedTabIndex = tabIdx, containerColor = CardSurface, contentColor = FloodlightEmerald) {
            Tab(selected = tabIdx == 0, onClick = { tabIdx = 0 }, text = { Text("Stats & History") })
            Tab(selected = tabIdx == 1, onClick = { tabIdx = 1 }, text = { Text("Leaderboard") })
            Tab(selected = tabIdx == 2, onClick = { tabIdx = 2 }, text = { Text("Friends (${friends.size})") })
            Tab(selected = tabIdx == 3, onClick = { tabIdx = 3 }, text = { Text("Invites (${invitations.size})") })
        }

        if (statusMessage != null) {
            Text(statusMessage, style = MaterialTheme.typography.bodyMedium, color = ElectricCyan, modifier = Modifier.padding(vertical = 4.dp))
        }

        Spacer(Modifier.height(10.dp))

        when (tabIdx) {
            0 -> {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = RoundedCornerShape(14.dp), color = CardSurface, modifier = Modifier.weight(0.42f)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(profile?.displayName ?: "Striker", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                            Text("Skill Rating: ${profile?.rating ?: 1000}", style = MaterialTheme.typography.titleLarge, color = ChampionshipGold)
                            Text("Wins: ${profile?.wins ?: 0} • Draws: ${profile?.draws ?: 0} • Losses: ${profile?.losses ?: 0}", style = MaterialTheme.typography.bodyLarge, color = FloodlightEmerald)
                            Text("Goals Scored: ${profile?.goalsScored ?: 0} • Conceded: ${profile?.goalsConceded ?: 0}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Career Tier: ${profile?.careerLevel ?: 1}", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                        }
                    }
                    Surface(shape = RoundedCornerShape(14.dp), color = CardSurface, modifier = Modifier.weight(0.58f)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("MATCH HISTORY", style = MaterialTheme.typography.labelLarge, color = ChampionshipGold)
                            Spacer(Modifier.height(6.dp))
                            if (matchHistory.isEmpty()) {
                                Text("Play a match to record your history!", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(matchHistory) { rec ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(PitchObsidian.copy(alpha = 0.5f)).padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("${rec.homeTeamName} ${rec.homeScore} - ${rec.awayScore} ${rec.awayTeamName}", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                            Text("${rec.outcome} • ${rec.mode}", color = if (rec.outcome == "WIN") FloodlightEmerald else ChampionshipGold, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                when (leaderboardState) {
                    is UiState.Loading -> Text("Loading leaderboard...", color = Color.White)
                    is UiState.Error -> Text(leaderboardState.message, color = BroadcastCrimson)
                    is UiState.Success -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(leaderboardState.data) { entry ->
                                Surface(shape = RoundedCornerShape(10.dp), color = CardSurface, modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(entry.displayName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                            Text("Rating ${entry.rating} • W${entry.wins} L${entry.losses} • Goals ${entry.goalsScored}", style = MaterialTheme.typography.labelSmall, color = ChampionshipGold)
                                        }
                                        IconButton(onClick = { onAddFriend(entry) }) {
                                            Icon(Icons.Default.PersonAdd, contentDescription = "Add friend", tint = FloodlightEmerald)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                if (friends.isEmpty()) {
                    Text("No friends yet. Add players from the Leaderboard tab!", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(friends) { fr ->
                            Surface(shape = RoundedCornerShape(10.dp), color = CardSurface, modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text(fr.displayName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                        Text("Rating ${fr.rating}", style = MaterialTheme.typography.labelSmall, color = FloodlightEmerald)
                                    }
                                    OutlinedButton(onClick = { onInviteFriend(fr.friendUid) }) {
                                        Text("INVITE TO ROOM", color = ChampionshipGold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            3 -> {
                if (invitations.isEmpty()) {
                    Text("No pending match invitations.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(invitations) { inv ->
                            Surface(shape = RoundedCornerShape(10.dp), color = CardSurface, modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text("${inv.fromName} invited you!", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                        Text("Room Code: ${inv.roomCode}", style = MaterialTheme.typography.labelSmall, color = ChampionshipGold)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onRespondInvite(inv, true) },
                                            colors = ButtonDefaults.buttonColors(containerColor = FloodlightEmerald, contentColor = PitchObsidian)
                                        ) { Text("JOIN") }
                                        OutlinedButton(onClick = { onRespondInvite(inv, false) }) { Text("DECLINE", color = BroadcastCrimson) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
