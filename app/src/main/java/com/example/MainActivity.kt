package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.FootballAudioEngine
import com.example.data.model.GameMode
import com.example.data.model.MatchConfig
import com.example.data.model.TeamDatabase
import com.example.data.repository.FirebaseFootballRepository
import com.example.data.repository.SettingsRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.safeFirebaseAuth
import com.example.ui.match.MatchScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MenuDestination
import com.example.ui.screens.OnlineMultiplayerScreen
import com.example.ui.screens.PreMatchSetupScreen
import com.example.ui.screens.ProfileAndSocialScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TeamsDatabaseScreen
import com.example.ui.screens.TrainingSelectScreen
import com.example.ui.theme.UltimateFootballTheme
import com.example.viewmodel.MainViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

sealed interface AppScreen {
    data object MainMenu : AppScreen
    data class MatchSetup(val mode: GameMode) : AppScreen
    data object OnlineLobby : AppScreen
    data object TrainingSelect : AppScreen
    data object Teams : AppScreen
    data object Settings : AppScreen
    data object Profile : AppScreen
    data class ActiveMatch(val config: MatchConfig) : AppScreen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UltimateFootballTheme {
                UltimateFootballRoot()
            }
        }
    }
}

@Composable
fun UltimateFootballRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val firebaseAuth = remember(context) { safeFirebaseAuth(context) }
    var currentUser by remember { mutableStateOf(firebaseAuth?.currentUser) }
    var guestMode by remember { mutableStateOf(false) }

    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
                if (auth.currentUser != null) guestMode = false
            }
            firebaseAuth.addAuthStateListener(listener)
            onDispose { firebaseAuth.removeAuthStateListener(listener) }
        }
    }

    LaunchedEffect(firebaseAuth) {
        if (firebaseAuth != null && firebaseAuth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = firebaseAuth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    if (currentUser == null && !guestMode) {
        AuthScreen(
            onAuthSuccess = { currentUser = firebaseAuth?.currentUser },
            onContinueAsGuest = { guestMode = true }
        )
    } else {
        val uid = currentUser?.uid
        val displayName = currentUser?.displayName ?: "Striker"
        val email = currentUser?.email
        val sessionKey = uid ?: "guest"

        key(sessionKey) {
            AuthenticatedGameHost(
                currentUserId = uid,
                displayName = displayName,
                email = email,
                onRequireSignInReset = {
                    guestMode = false
                    currentUser = firebaseAuth?.currentUser
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedGameHost(
    currentUserId: String?,
    displayName: String,
    email: String?,
    onRequireSignInReset: () -> Unit
) {
    val context = LocalContext.current
    val sessionKey = currentUserId ?: "guest"

    val mainViewModel: MainViewModel = viewModel(
        key = sessionKey,
        factory = viewModelFactory {
            initializer {
                val appCtx = context.applicationContext
                val firebaseRepo = if (!currentUserId.isNullOrBlank()) {
                    val dbId = appCtx.getString(R.string.firestore_database_id)
                    FirebaseFootballRepository(FirebaseFirestore.getInstance(dbId))
                } else null
                MainViewModel(
                    firebaseRepo = firebaseRepo,
                    settingsRepo = SettingsRepository(appCtx),
                    currentUserId = currentUserId,
                    displayName = displayName,
                    email = email
                )
            }
        }
    )

    val firebaseRepo = remember(currentUserId) {
        if (!currentUserId.isNullOrBlank()) {
            FirebaseFootballRepository(
                FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
            )
        } else null
    }

    val audioEngine = remember { FootballAudioEngine() }
    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val profile by mainViewModel.userProfile.collectAsStateWithLifecycle()
    val leaderboard by mainViewModel.leaderboard.collectAsStateWithLifecycle()
    val history by mainViewModel.matchHistory.collectAsStateWithLifecycle()
    val friends by mainViewModel.friends.collectAsStateWithLifecycle()
    val invitations by mainViewModel.invitations.collectAsStateWithLifecycle()
    val activeLobby by mainViewModel.activeLobbyRoom.collectAsStateWithLifecycle()
    val onlineBusy by mainViewModel.onlineBusy.collectAsStateWithLifecycle()
    val onlineMessage by mainViewModel.onlineMessage.collectAsStateWithLifecycle()
    val guestCareer by mainViewModel.guestCareerLevel.collectAsStateWithLifecycle()

    val effectiveCareerTier = (profile?.careerLevel?.toInt() ?: guestCareer)
    var screen by remember { mutableStateOf<AppScreen>(AppScreen.MainMenu) }

    when (val s = screen) {
        AppScreen.MainMenu -> {
            MainMenuScreen(
                isGuest = mainViewModel.isGuest,
                profile = profile,
                careerLevel = effectiveCareerTier,
                pendingInvitesCount = invitations.size,
                onNavigate = { dest ->
                    screen = when (dest) {
                        MenuDestination.PLAY_SINGLE -> AppScreen.MatchSetup(GameMode.SINGLE_PLAYER)
                        MenuDestination.LOCAL_TWO_PLAYER -> AppScreen.MatchSetup(GameMode.LOCAL_2P)
                        MenuDestination.CAREER_MODE -> AppScreen.MatchSetup(GameMode.CAREER)
                        MenuDestination.ONLINE_MULTIPLAYER -> AppScreen.OnlineLobby
                        MenuDestination.TRAINING -> AppScreen.TrainingSelect
                        MenuDestination.TEAMS -> AppScreen.Teams
                        MenuDestination.SETTINGS -> AppScreen.Settings
                        MenuDestination.PROFILE -> AppScreen.Profile
                    }
                }
            )
        }
        is AppScreen.MatchSetup -> {
            PreMatchSetupScreen(
                mode = s.mode,
                careerTier = effectiveCareerTier,
                defaultWeather = settings.weatherMode,
                onStartMatch = { cfg -> screen = AppScreen.ActiveMatch(cfg) },
                onBack = { screen = AppScreen.MainMenu }
            )
        }
        AppScreen.OnlineLobby -> {
            OnlineMultiplayerScreen(
                isGuest = mainViewModel.isGuest,
                activeLobby = activeLobby,
                isBusy = onlineBusy,
                statusMessage = onlineMessage,
                onAuthSuccess = { onRequireSignInReset() },
                onCreateRoom = { teamId, stadiumId, vis -> mainViewModel.createOnlineRoom(teamId, stadiumId, vis) },
                onJoinByCode = { code, teamId ->
                    mainViewModel.joinOnlineRoom(code, teamId) { cfg ->
                        screen = AppScreen.ActiveMatch(cfg)
                    }
                },
                onFindRandom = { teamId, stadiumId ->
                    mainViewModel.findRandomOnlineMatch(teamId, stadiumId) { cfg ->
                        screen = AppScreen.ActiveMatch(cfg)
                    }
                },
                onReconnect = {
                    mainViewModel.reconnectActiveMatch { cfg ->
                        screen = AppScreen.ActiveMatch(cfg)
                    }
                },
                onCancelLobby = { mainViewModel.cancelLobbyRoom() },
                onLaunchOnlineMatch = { cfg ->
                    mainViewModel.clearActiveLobby()
                    screen = AppScreen.ActiveMatch(cfg)
                },
                onBack = {
                    mainViewModel.clearOnlineMessage()
                    screen = AppScreen.MainMenu
                }
            )
        }
        AppScreen.TrainingSelect -> {
            TrainingSelectScreen(
                onStartDrill = { drill ->
                    screen = AppScreen.ActiveMatch(
                        MatchConfig(
                            mode = GameMode.TRAINING,
                            trainingDrill = drill,
                            weather = settings.weatherMode
                        )
                    )
                },
                onBack = { screen = AppScreen.MainMenu }
            )
        }
        AppScreen.Teams -> {
            TeamsDatabaseScreen(onBack = { screen = AppScreen.MainMenu })
        }
        AppScreen.Settings -> {
            SettingsScreen(
                settings = settings,
                onUpdateSettings = { mainViewModel.updateSettings(it) },
                onBack = { screen = AppScreen.MainMenu }
            )
        }
        AppScreen.Profile -> {
            ProfileAndSocialScreen(
                isGuest = mainViewModel.isGuest,
                profile = profile,
                matchHistory = history,
                leaderboardState = leaderboard,
                friends = friends,
                invitations = invitations,
                statusMessage = onlineMessage,
                onAuthSuccess = { onRequireSignInReset() },
                onSignedOut = { onRequireSignInReset() },
                onAddFriend = { mainViewModel.addFriend(it) },
                onInviteFriend = { mainViewModel.inviteFriendToLobby(it) },
                onRespondInvite = { inv, accept ->
                    mainViewModel.respondToInvitation(inv, accept, profile?.preferredTeamId ?: "madrid_royals") { cfg ->
                        screen = AppScreen.ActiveMatch(cfg)
                    }
                },
                onBack = {
                    mainViewModel.clearOnlineMessage()
                    screen = AppScreen.MainMenu
                }
            )
        }
        is AppScreen.ActiveMatch -> {
            val home = TeamDatabase.getTeam(s.config.homeTeamId)
            val away = TeamDatabase.getTeam(s.config.awayTeamId)
            val stadium = TeamDatabase.getStadium(s.config.stadiumId)
            MatchScreen(
                config = s.config,
                settings = settings,
                currentUserId = currentUserId,
                firebaseRepo = firebaseRepo,
                audioEngine = audioEngine,
                onMatchCompleted = { hScore, aScore ->
                    mainViewModel.recordCompletedMatch(
                        config = s.config,
                        homeTeamName = home.name,
                        awayTeamName = away.name,
                        homeScore = hScore,
                        awayScore = aScore,
                        stadiumName = stadium.name
                    )
                },
                onExitMatch = { screen = AppScreen.MainMenu }
            )
        }
    }
}
