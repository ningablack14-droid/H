package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.FriendEntry
import com.example.data.model.GameMode
import com.example.data.model.GameSettings
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MatchConfig
import com.example.data.model.MatchInvitation
import com.example.data.model.MatchRecord
import com.example.data.model.MatchRoom
import com.example.data.model.UserProfile
import com.example.data.repository.FirebaseFootballRepository
import com.example.data.repository.SettingsRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class MainViewModel(
    private val firebaseRepo: FirebaseFootballRepository?,
    private val settingsRepo: SettingsRepository,
    val currentUserId: String?,
    private val displayName: String,
    private val email: String?
) : ViewModel() {

    val isGuest: Boolean get() = currentUserId.isNullOrBlank()

    val settings: StateFlow<GameSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), GameSettings())

    private val _userProfile = MutableStateFlow<UserProfile?>(null)
    val userProfile: StateFlow<UserProfile?> = _userProfile.asStateFlow()

    private val _leaderboard = MutableStateFlow<UiState<List<LeaderboardEntry>>>(UiState.Success(emptyList()))
    val leaderboard: StateFlow<UiState<List<LeaderboardEntry>>> = _leaderboard.asStateFlow()

    private val _matchHistory = MutableStateFlow<List<MatchRecord>>(emptyList())
    val matchHistory: StateFlow<List<MatchRecord>> = _matchHistory.asStateFlow()

    private val _friends = MutableStateFlow<List<FriendEntry>>(emptyList())
    val friends: StateFlow<List<FriendEntry>> = _friends.asStateFlow()

    private val _invitations = MutableStateFlow<List<MatchInvitation>>(emptyList())
    val invitations: StateFlow<List<MatchInvitation>> = _invitations.asStateFlow()

    private val _activeLobbyRoom = MutableStateFlow<MatchRoom?>(null)
    val activeLobbyRoom: StateFlow<MatchRoom?> = _activeLobbyRoom.asStateFlow()

    private val _onlineBusy = MutableStateFlow(false)
    val onlineBusy: StateFlow<Boolean> = _onlineBusy.asStateFlow()

    private val _onlineMessage = MutableStateFlow<String?>(null)
    val onlineMessage: StateFlow<String?> = _onlineMessage.asStateFlow()

    private val _guestCareerLevel = MutableStateFlow(1)
    val guestCareerLevel: StateFlow<Int> = _guestCareerLevel.asStateFlow()

    private var lobbyJob: Job? = null

    init {
        if (!currentUserId.isNullOrBlank() && firebaseRepo != null) {
            bootstrapCloudUser(currentUserId)
        }
    }

    private fun bootstrapCloudUser(uid: String) {
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            repo.ensureUserProfile(uid, displayName, email)
        }
        viewModelScope.launch {
            repo.observeUserProfile(uid)
                .catch { e -> unwrapFirestoreStreamError("Profile", e) }
                .collectLatest { _userProfile.value = it }
        }
        viewModelScope.launch {
            repo.observeLeaderboard()
                .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
                .catch { e ->
                    val root = unwrapFirestoreStreamError("Leaderboard", e)
                    emit(UiState.Error(root.message ?: "Failed to load leaderboard"))
                }
                .collectLatest { _leaderboard.value = it }
        }
        viewModelScope.launch {
            repo.observeMatchHistory(uid)
                .catch { e -> unwrapFirestoreStreamError("History", e) }
                .collectLatest { _matchHistory.value = it }
        }
        viewModelScope.launch {
            repo.observeFriends(uid)
                .catch { e -> unwrapFirestoreStreamError("Friends", e) }
                .collectLatest { _friends.value = it }
        }
        viewModelScope.launch {
            repo.observeIncomingInvitations(uid)
                .catch { e -> unwrapFirestoreStreamError("Invitations", e) }
                .collectLatest { _invitations.value = it }
        }
    }

    private fun unwrapFirestoreStreamError(tag: String, error: Throwable): Throwable {
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        val root = fsErr ?: error
        Log.w("MainVM-$tag", "Stream error", root)
        return root
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        viewModelScope.launch { settingsRepo.updateSettings(transform) }
    }

    fun clearOnlineMessage() {
        _onlineMessage.value = null
    }

    fun createOnlineRoom(
        hostTeamId: String,
        stadiumId: String,
        visibility: String
    ) {
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            _onlineBusy.value = true
            _onlineMessage.value = null
            val res = repo.createOnlineRoom(
                hostName = _userProfile.value?.displayName ?: displayName,
                hostTeamId = hostTeamId,
                stadiumId = stadiumId,
                visibility = visibility
            )
            _onlineBusy.value = false
            res.onSuccess { code ->
                watchLobbyRoom(code)
            }.onFailure { err ->
                _onlineMessage.value = err.message ?: "Could not create room"
            }
        }
    }

    fun joinOnlineRoom(
        code: String,
        guestTeamId: String,
        onReadyToPlay: (MatchConfig) -> Unit
    ) {
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            _onlineBusy.value = true
            _onlineMessage.value = null
            val res = repo.joinRoomByCode(
                rawCode = code,
                guestName = _userProfile.value?.displayName ?: displayName,
                guestTeamId = guestTeamId
            )
            _onlineBusy.value = false
            res.onSuccess { room ->
                val isHost = room.hostUid == currentUserId
                onReadyToPlay(
                    MatchConfig(
                        mode = if (isHost) GameMode.ONLINE_HOST else GameMode.ONLINE_GUEST,
                        homeTeamId = room.hostTeamId,
                        awayTeamId = room.guestTeamId,
                        stadiumId = room.stadiumId,
                        onlineRoomCode = room.roomCode
                    )
                )
            }.onFailure { err ->
                _onlineMessage.value = err.message ?: "Failed to join room"
            }
        }
    }

    fun findRandomOnlineMatch(
        teamId: String,
        stadiumId: String,
        onReadyToPlay: (MatchConfig) -> Unit
    ) {
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            _onlineBusy.value = true
            _onlineMessage.value = null
            val res = repo.findRandomPublicRoom(
                guestName = _userProfile.value?.displayName ?: displayName,
                guestTeamId = teamId
            )
            res.onSuccess { room ->
                if (room != null) {
                    _onlineBusy.value = false
                    onReadyToPlay(
                        MatchConfig(
                            mode = GameMode.ONLINE_GUEST,
                            homeTeamId = room.hostTeamId,
                            awayTeamId = room.guestTeamId,
                            stadiumId = room.stadiumId,
                            onlineRoomCode = room.roomCode
                        )
                    )
                } else {
                    // No open public room -> create a public room and wait for opponent!
                    val createRes = repo.createOnlineRoom(
                        hostName = _userProfile.value?.displayName ?: displayName,
                        hostTeamId = teamId,
                        stadiumId = stadiumId,
                        visibility = "public"
                    )
                    _onlineBusy.value = false
                    createRes.onSuccess { code ->
                        _onlineMessage.value = "Public lobby $code open — waiting for opponent..."
                        watchLobbyRoom(code)
                    }.onFailure { err ->
                        _onlineMessage.value = err.message ?: "Matchmaking failed"
                    }
                }
            }.onFailure { err ->
                _onlineBusy.value = false
                _onlineMessage.value = err.message ?: "Matchmaking failed"
            }
        }
    }

    fun reconnectActiveMatch(onReadyToPlay: (MatchConfig) -> Unit) {
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            _onlineBusy.value = true
            val res = repo.findActiveRoomForReconnect()
            _onlineBusy.value = false
            res.onSuccess { room ->
                if (room != null) {
                    val isHost = room.hostUid == currentUserId
                    onReadyToPlay(
                        MatchConfig(
                            mode = if (isHost) GameMode.ONLINE_HOST else GameMode.ONLINE_GUEST,
                            homeTeamId = room.hostTeamId,
                            awayTeamId = room.guestTeamId,
                            stadiumId = room.stadiumId,
                            onlineRoomCode = room.roomCode
                        )
                    )
                } else {
                    _onlineMessage.value = "No active online match found to reconnect."
                }
            }.onFailure { err ->
                _onlineMessage.value = err.message ?: "Reconnect lookup failed"
            }
        }
    }

    private fun watchLobbyRoom(roomCode: String) {
        val repo = firebaseRepo ?: return
        lobbyJob?.cancel()
        lobbyJob = viewModelScope.launch {
            repo.observeRoom(roomCode)
                .catch { e -> unwrapFirestoreStreamError("Lobby", e) }
                .collectLatest { room -> _activeLobbyRoom.value = room }
        }
    }

    fun cancelLobbyRoom() {
        val code = _activeLobbyRoom.value?.roomCode ?: return
        lobbyJob?.cancel()
        _activeLobbyRoom.value = null
        viewModelScope.launch {
            firebaseRepo?.cancelWaitingRoom(code)
        }
    }

    fun clearActiveLobby() {
        lobbyJob?.cancel()
        _activeLobbyRoom.value = null
    }

    fun addFriend(entry: LeaderboardEntry) {
        viewModelScope.launch {
            val res = firebaseRepo?.addFriend(entry)
            res?.onSuccess { _onlineMessage.value = "Added ${entry.displayName} to Friends!" }
                ?.onFailure { _onlineMessage.value = it.message }
        }
    }

    fun inviteFriendToLobby(friendUid: String) {
        val code = _activeLobbyRoom.value?.roomCode ?: run {
            _onlineMessage.value = "Create an online room first before inviting a friend."
            return
        }
        viewModelScope.launch {
            val res = firebaseRepo?.sendMatchInvitation(
                toUid = friendUid,
                fromName = _userProfile.value?.displayName ?: displayName,
                roomCode = code
            )
            res?.onSuccess { _onlineMessage.value = "Invitation sent for room $code!" }
        }
    }

    fun respondToInvitation(invite: MatchInvitation, accept: Boolean, preferredTeamId: String, onReadyToPlay: (MatchConfig) -> Unit) {
        viewModelScope.launch {
            firebaseRepo?.respondToInvitation(invite.id, accept)
            if (accept) {
                joinOnlineRoom(invite.roomCode, preferredTeamId, onReadyToPlay)
            }
        }
    }

    fun recordCompletedMatch(
        config: MatchConfig,
        homeTeamName: String,
        awayTeamName: String,
        homeScore: Int,
        awayScore: Int,
        stadiumName: String
    ) {
        if (config.mode == GameMode.TRAINING) return
        if (config.mode == GameMode.CAREER && homeScore > awayScore) {
            _guestCareerLevel.value = (_guestCareerLevel.value + 1).coerceAtMost(20)
        }
        val uid = currentUserId ?: return
        val repo = firebaseRepo ?: return
        val wasHome = config.mode != GameMode.ONLINE_GUEST
        viewModelScope.launch {
            repo.recordMatchResult(
                mode = when (config.mode) {
                    GameMode.LOCAL_2P -> "LOCAL_2P"
                    GameMode.ONLINE_HOST, GameMode.ONLINE_GUEST -> "ONLINE"
                    GameMode.CAREER -> "CAREER"
                    else -> "SINGLE_PLAYER"
                },
                homeTeamName = homeTeamName,
                awayTeamName = awayTeamName,
                homeScore = homeScore,
                awayScore = awayScore,
                userWasHome = wasHome,
                stadiumName = stadiumName,
                careerWinAdvance = config.mode == GameMode.CAREER
            )
        }
    }
}
