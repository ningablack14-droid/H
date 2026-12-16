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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Difficulty
import com.example.data.model.GameMode
import com.example.data.model.MatchConfig
import com.example.data.model.MatchRoom
import com.example.data.model.Team
import com.example.data.model.TeamDatabase
import com.example.data.model.TrainingDrill
import com.example.data.model.WeatherMode
import com.example.ui.auth.GoogleSignInMiniButton
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FloodlightEmerald
import com.example.ui.theme.PitchObsidian

@Composable
fun PreMatchSetupScreen(
    mode: GameMode,
    careerTier: Int,
    defaultWeather: WeatherMode,
    onStartMatch: (MatchConfig) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val allTeams = TeamDatabase.teams
    var homeTeamId by remember { mutableStateOf(allTeams[0].id) }
    var awayTeamId by remember {
        mutableStateOf(
            if (mode == GameMode.CAREER) allTeams[(careerTier % allTeams.size).coerceAtLeast(1)].id else allTeams[1].id
        )
    }
    var stadiumId by remember { mutableStateOf(TeamDatabase.stadiums[0].id) }
    var difficulty by remember {
        mutableStateOf(
            when {
                mode == GameMode.CAREER && careerTier >= 5 -> Difficulty.LEGENDARY
                mode == GameMode.CAREER && careerTier >= 2 -> Difficulty.PROFESSIONAL
                else -> Difficulty.PROFESSIONAL
            }
        )
    }
    var weather by remember { mutableStateOf(defaultWeather) }

    val homeTeam = TeamDatabase.getTeam(homeTeamId)
    val awayTeam = TeamDatabase.getTeam(awayTeamId)
    val stadium = TeamDatabase.getStadium(stadiumId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("setup_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = when (mode) {
                    GameMode.LOCAL_2P -> "TWO PLAYERS ON ONE PHONE — TEAM SELECT"
                    GameMode.CAREER -> "CAREER MODE • TIER $careerTier MATCH"
                    else -> "SINGLE PLAYER — MATCH SETUP"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = if (mode == GameMode.LOCAL_2P) ElectricCyan else FloodlightEmerald
            )
        }

        if (mode == GameMode.LOCAL_2P) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ElectricCyan.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
            ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SportsEsports, contentDescription = null, tint = ElectricCyan)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Player 1 uses Left Joystick & Left Buttons • Player 2 uses Right Joystick & Right Buttons simultaneously!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                }
            }
        }

        Row(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left: Home & Away Team Selection
            LazyColumn(
                modifier = Modifier.weight(1.25f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(if (mode == GameMode.LOCAL_2P) "PLAYER 1 (HOME)" else "HOME TEAM", style = MaterialTheme.typography.labelLarge, color = FloodlightEmerald)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(allTeams) { team ->
                            TeamPickChip(team, selected = team.id == homeTeamId, accent = FloodlightEmerald) {
                                homeTeamId = team.id
                            }
                        }
                    }
                }
                item {
                    Text(if (mode == GameMode.LOCAL_2P) "PLAYER 2 (AWAY)" else "AWAY TEAM", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(allTeams) { team ->
                            TeamPickChip(team, selected = team.id == awayTeamId, accent = ElectricCyan) {
                                awayTeamId = team.id
                            }
                        }
                    }
                }
                item {
                    Text("STADIUM", style = MaterialTheme.typography.labelLarge, color = ChampionshipGold)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TeamDatabase.stadiums) { st ->
                            FilterChip(
                                selected = st.id == stadiumId,
                                onClick = { stadiumId = st.id },
                                label = { Text("${st.name} (${st.lighting.label})") }
                            )
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (mode != GameMode.LOCAL_2P) {
                            Column {
                                Text("AI DIFFICULTY", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Difficulty.entries.forEach { d ->
                                        FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d.label) })
                                    }
                                }
                            }
                        }
                        Column {
                            Text("WEATHER", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                WeatherMode.entries.forEach { w ->
                                    FilterChip(selected = weather == w, onClick = { weather = w }, label = { Text(w.label) })
                                }
                            }
                        }
                    }
                }
            }

            // Right: Matchup Preview Card + Kickoff Button
            Surface(
                modifier = Modifier.weight(0.75f).fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = CardSurface
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("MATCH PREVIEW", style = MaterialTheme.typography.labelSmall, color = ChampionshipGold)
                        Spacer(Modifier.height(8.dp))
                        Text("${homeTeam.shortName} (${homeTeam.overallRating}) vs ${awayTeam.shortName} (${awayTeam.overallRating})", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        Spacer(Modifier.height(4.dp))
                        Text("${homeTeam.name} vs ${awayTeam.name}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        Text("Stadium: ${stadium.name}", style = MaterialTheme.typography.bodyMedium, color = FloodlightEmerald)
                        Text("Formation: ${homeTeam.formation.label} vs ${awayTeam.formation.label}", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    }

                    Button(
                        onClick = {
                            onStartMatch(
                                MatchConfig(
                                    mode = mode,
                                    homeTeamId = homeTeamId,
                                    awayTeamId = awayTeamId,
                                    stadiumId = stadiumId,
                                    difficulty = difficulty,
                                    weather = weather,
                                    careerTier = careerTier
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("kickoff_match_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = FloodlightEmerald, contentColor = PitchObsidian)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("KICKOFF MATCH", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamPickChip(
    team: Team,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .border(if (selected) 2.dp else 1.dp, if (selected) accent else Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = if (selected) accent.copy(alpha = 0.2f) else CardSurface
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(Color(team.primaryColorArgb)))
            Spacer(Modifier.width(8.dp))
            Column {
                Text(team.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text("${team.overallRating} OVR • ${team.formation.label}", style = MaterialTheme.typography.labelSmall, color = ChampionshipGold)
            }
        }
    }
}

@Composable
fun OnlineMultiplayerScreen(
    isGuest: Boolean,
    activeLobby: MatchRoom?,
    isBusy: Boolean,
    statusMessage: String?,
    onAuthSuccess: () -> Unit,
    onCreateRoom: (teamId: String, stadiumId: String, visibility: String) -> Unit,
    onJoinByCode: (code: String, teamId: String) -> Unit,
    onFindRandom: (teamId: String, stadiumId: String) -> Unit,
    onReconnect: () -> Unit,
    onCancelLobby: () -> Unit,
    onLaunchOnlineMatch: (MatchConfig) -> Unit,
    onBack: () -> Unit
) {
    BackHandler {
        if (activeLobby != null) onCancelLobby()
        onBack()
    }

    var selectedTeamId by remember { mutableStateOf(TeamDatabase.teams.first().id) }
    var roomCodeInput by remember { mutableStateOf("") }

    // Auto-start when guest joins our waiting lobby!
    LaunchedEffect(activeLobby?.status, activeLobby?.guestUid) {
        if (activeLobby != null && activeLobby.status == "playing" && activeLobby.guestUid.isNotBlank()) {
            onLaunchOnlineMatch(
                MatchConfig(
                    mode = GameMode.ONLINE_HOST,
                    homeTeamId = activeLobby.hostTeamId,
                    awayTeamId = activeLobby.guestTeamId,
                    stadiumId = activeLobby.stadiumId,
                    onlineRoomCode = activeLobby.roomCode
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 22.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                if (activeLobby != null) onCancelLobby()
                onBack()
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Default.Public, contentDescription = null, tint = ChampionshipGold)
            Spacer(Modifier.width(8.dp))
            Text("ONLINE MULTIPLAYER", style = MaterialTheme.typography.headlineMedium, color = ChampionshipGold)
        }

        Spacer(Modifier.height(10.dp))

        if (isGuest) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("GOOGLE SIGN-IN REQUIRED FOR ONLINE PLAY", style = MaterialTheme.typography.titleLarge, color = ChampionshipGold)
                    Spacer(Modifier.height(8.dp))
                    Text("Sign in with Google to create online rooms, invite friends with room codes, find random opponents, and sync live scores.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    GoogleSignInMiniButton(onAuthSuccess = onAuthSuccess)
                }
            }
            return
        }

        if (activeLobby != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CardSurface,
                modifier = Modifier.fillMaxWidth().border(1.dp, FloodlightEmerald, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("ROOM READY • SHARE CODE WITH FRIEND", style = MaterialTheme.typography.labelLarge, color = FloodlightEmerald)
                    Spacer(Modifier.height(8.dp))
                    Text(activeLobby.roomCode, style = MaterialTheme.typography.displayLarge, color = ChampionshipGold)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = FloodlightEmerald, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Waiting for opponent to join...", style = MaterialTheme.typography.bodyLarge, color = Color.White)
                    }
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(onClick = onCancelLobby) {
                        Text("CANCEL ROOM", color = Color.White)
                    }
                }
            }
            return
        }

        Text("YOUR CLUB", style = MaterialTheme.typography.labelLarge, color = FloodlightEmerald)
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TeamDatabase.teams) { team ->
                TeamPickChip(team, selected = team.id == selectedTeamId, accent = FloodlightEmerald) {
                    selectedTeamId = team.id
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            // Create & Matchmake
            Surface(shape = RoundedCornerShape(16.dp), color = CardSurface, modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("HOST OR MATCHMAKE", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Button(
                        onClick = { onFindRandom(selectedTeamId, TeamDatabase.stadiums.first().id) },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("find_random_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = FloodlightEmerald, contentColor = PitchObsidian)
                    ) {
                        Text("FIND RANDOM OPPONENT", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onCreateRoom(selectedTeamId, TeamDatabase.stadiums.first().id, "private") },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_private_room_button")
                    ) {
                        Text("CREATE PRIVATE FRIEND ROOM", color = ChampionshipGold)
                    }
                    OutlinedButton(
                        onClick = onReconnect,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("RECONNECT ACTIVE MATCH", color = ElectricCyan)
                    }
                }
            }

            // Join by Room Code
            Surface(shape = RoundedCornerShape(16.dp), color = CardSurface, modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("JOIN BY ROOM CODE", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    OutlinedTextField(
                        value = roomCodeInput,
                        onValueChange = { roomCodeInput = it.uppercase().take(8) },
                        label = { Text("Enter Room Code (e.g. UF4K92)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("room_code_input")
                    )
                    Button(
                        onClick = { onJoinByCode(roomCodeInput, selectedTeamId) },
                        enabled = !isBusy && roomCodeInput.length >= 4,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("join_room_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ChampionshipGold, contentColor = PitchObsidian)
                    ) {
                        Text("JOIN FRIEND'S MATCH", fontWeight = FontWeight.Bold)
                    }
                    if (statusMessage != null) {
                        Text(statusMessage, style = MaterialTheme.typography.bodyMedium, color = ElectricCyan)
                    }
                }
            }
        }
    }
}

@Composable
fun TrainingSelectScreen(
    onStartDrill: (TrainingDrill) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 22.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.width(8.dp))
            Text("TRAINING ARENA", style = MaterialTheme.typography.headlineMedium, color = FloodlightEmerald)
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(TrainingDrill.entries) { drill ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onStartDrill(drill) }
                        .testTag("drill_${drill.name}"),
                    color = CardSurface
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(drill.title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Text(drill.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            onClick = { onStartDrill(drill) },
                            colors = ButtonDefaults.buttonColors(containerColor = FloodlightEmerald, contentColor = PitchObsidian)
                        ) {
                            Text("START", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
