package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.FriendEntry
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MatchInvitation
import com.example.data.model.MatchRecord
import com.example.data.model.MatchRoom
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class FirebaseFootballRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Google Sign-In required before accessing cloud features.")
    }

    suspend fun ensureUserProfile(userId: String, displayName: String, email: String?): Result<Unit> {
        val userPath = "users/$userId"
        val lbPath = "leaderboard/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeName = displayName.trim().ifBlank { "Striker" }.take(40)
            val userDoc = db.collection("users").document(uid).get().await()
            if (!userDoc.exists()) {
                val profilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email?.take(120),
                    "preferredTeamId" to "madrid_royals",
                    "wins" to 0L,
                    "draws" to 0L,
                    "losses" to 0L,
                    "goalsScored" to 0L,
                    "goalsConceded" to 0L,
                    "rating" to 1000L,
                    "careerLevel" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                db.collection("users").document(uid).set(profilePayload).await()
            }

            val lbDoc = db.collection("leaderboard").document(uid).get().await()
            if (!lbDoc.exists()) {
                val lbPayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "clubId" to "madrid_royals",
                    "wins" to 0L,
                    "draws" to 0L,
                    "losses" to 0L,
                    "goalsScored" to 0L,
                    "rating" to 1000L,
                    "ranked" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("leaderboard").document(uid).set(lbPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$userPath / $lbPath")
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cannot observe another user's private profile" }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeMatchHistory(userId: String): Flow<List<MatchRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cannot observe another user's match history" }
        val colRef = db.collection("users").document(uid).collection("matches")
        emitAll(
            colRef.snapshots()
                .map { snap ->
                    snap.toObjects(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeFriends(userId: String): Flow<List<FriendEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cannot observe another user's friends" }
        val colRef = db.collection("users").document(uid).collection("friends")
        emitAll(
            colRef.snapshots()
                .map { snap ->
                    snap.toObjects(FriendEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.rating }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val query = db.collection("leaderboard")
            .whereEqualTo("ranked", true)
            .limit(100)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.rating }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "leaderboard")
                    }
                    throw error
                }
        )
    }

    fun observeIncomingInvitations(userId: String): Flow<List<MatchInvitation>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val query = db.collection("invitations")
            .whereEqualTo("toUid", uid)
            .limit(25)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(MatchInvitation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "pending" }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "invitations")
                    }
                    throw error
                }
        )
    }

    suspend fun updatePreferredTeam(teamId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeTeamId = teamId.take(40)
        return try {
            db.collection("users").document(uid).update(
                mapOf("preferredTeamId" to safeTeamId, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            db.collection("leaderboard").document(uid).update(
                mapOf("clubId" to safeTeamId, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun recordMatchResult(
        mode: String,
        homeTeamName: String,
        awayTeamName: String,
        homeScore: Int,
        awayScore: Int,
        userWasHome: Boolean,
        stadiumName: String,
        careerWinAdvance: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit) // Guest mode skips cloud writes
        return try {
            val myGoals = if (userWasHome) homeScore else awayScore
            val oppGoals = if (userWasHome) awayScore else homeScore
            val outcome = when {
                myGoals > oppGoals -> "WIN"
                myGoals < oppGoals -> "LOSS"
                else -> "DRAW"
            }
            val ratingDelta = when (outcome) {
                "WIN" -> 25L
                "LOSS" -> -15L
                else -> 5L
            }

            val matchPayload = mapOf(
                "userId" to uid,
                "mode" to mode.take(24),
                "homeTeamName" to homeTeamName.take(50),
                "awayTeamName" to awayTeamName.take(50),
                "homeScore" to homeScore.coerceIn(0, 99).toLong(),
                "awayScore" to awayScore.coerceIn(0, 99).toLong(),
                "outcome" to outcome,
                "stadiumName" to stadiumName.take(60),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("matches").add(matchPayload).await()

            val userSnap = db.collection("users").document(uid).get().await()
            val curRating = (userSnap.getLong("rating") ?: 1000L)
            val newRating = (curRating + ratingDelta).coerceIn(100L, 9999L)
            val curCareer = (userSnap.getLong("careerLevel") ?: 1L)
            val newCareer = if (careerWinAdvance && outcome == "WIN") (curCareer + 1L).coerceAtMost(100L) else curCareer

            val profileUpdate = mutableMapOf<String, Any>(
                "goalsScored" to FieldValue.increment(myGoals.toLong()),
                "goalsConceded" to FieldValue.increment(oppGoals.toLong()),
                "rating" to newRating,
                "careerLevel" to newCareer,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            when (outcome) {
                "WIN" -> profileUpdate["wins"] = FieldValue.increment(1L)
                "DRAW" -> profileUpdate["draws"] = FieldValue.increment(1L)
                else -> profileUpdate["losses"] = FieldValue.increment(1L)
            }
            db.collection("users").document(uid).update(profileUpdate).await()

            val lbUpdate = mutableMapOf<String, Any>(
                "goalsScored" to FieldValue.increment(myGoals.toLong()),
                "rating" to newRating,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            when (outcome) {
                "WIN" -> lbUpdate["wins"] = FieldValue.increment(1L)
                "DRAW" -> lbUpdate["draws"] = FieldValue.increment(1L)
                else -> lbUpdate["losses"] = FieldValue.increment(1L)
            }
            db.collection("leaderboard").document(uid).update(lbUpdate).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/matches")
            Result.failure(e)
        }
    }

    suspend fun addFriend(entry: LeaderboardEntry): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (entry.userId == uid) return Result.failure(IllegalArgumentException("Cannot add yourself"))
        val path = "users/$uid/friends/${entry.userId}"
        return try {
            val payload = mapOf(
                "friendUid" to entry.userId,
                "displayName" to entry.displayName.take(40),
                "clubId" to entry.clubId.take(40),
                "rating" to entry.rating.coerceIn(100L, 9999L),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMatchInvitation(
        toUid: String,
        fromName: String,
        roomCode: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val payload = mapOf(
                "fromUid" to uid,
                "fromName" to fromName.take(40),
                "toUid" to toUid,
                "roomCode" to roomCode,
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("invitations").add(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "invitations")
            Result.failure(e)
        }
    }

    suspend fun respondToInvitation(inviteId: String, accept: Boolean): Result<Unit> {
        return try {
            requireUserId()
            db.collection("invitations").document(inviteId).update(
                mapOf(
                    "status" to if (accept) "accepted" else "declined",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "invitations/$inviteId")
            Result.failure(e)
        }
    }

    // --- REAL-TIME ONLINE MULTIPLAYER ---

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            append("UF")
            repeat(4) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    suspend fun createOnlineRoom(
        hostName: String,
        hostTeamId: String,
        stadiumId: String,
        visibility: String
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val roomCode = generateRoomCode()
            val payload = mapOf(
                "roomCode" to roomCode,
                "hostUid" to uid,
                "guestUid" to "",
                "hostName" to hostName.trim().ifBlank { "Host FC" }.take(40),
                "guestName" to "",
                "hostTeamId" to hostTeamId.take(40),
                "guestTeamId" to "catalonia_phoenix",
                "stadiumId" to stadiumId.take(40),
                "visibility" to if (visibility == "private") "private" else "public",
                "status" to "waiting",
                "hostScore" to 0L,
                "guestScore" to 0L,
                "matchSeconds" to 0L,
                "matchHalf" to 1L,
                "ballX" to 0.0,
                "ballY" to 0.11,
                "ballZ" to 0.0,
                "ballVx" to 0.0,
                "ballVy" to 0.0,
                "ballVz" to 0.0,
                "playerPositions" to emptyList<Double>(),
                "guestInputX" to 0.0,
                "guestInputY" to 0.0,
                "guestSprint" to false,
                "guestAction" to "NONE",
                "guestSeq" to 0L,
                "lastEvent" to "WAITING",
                "hostHeartbeat" to System.currentTimeMillis(),
                "guestHeartbeat" to 0L,
                "winnerUid" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("match_rooms").document(roomCode).set(payload).await()
            Result.success(roomCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "match_rooms")
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(
        rawCode: String,
        guestName: String,
        guestTeamId: String
    ): Result<MatchRoom> {
        val roomCode = rawCode.trim().uppercase()
        return try {
            val uid = requireUserId()
            require(roomCode.matches(Regex("^[A-Z0-9]{4,12}$"))) { "Invalid room code format" }
            val docRef = db.collection("match_rooms").document(roomCode)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Room $roomCode not found"))
            }
            val room = snap.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Invalid room data"))

            if (room.hostUid == uid || room.guestUid == uid) {
                // Reconnect to existing room!
                return Result.success(room)
            }
            if (room.status != "waiting" || room.guestUid.isNotBlank()) {
                return Result.failure(IllegalStateException("Room $roomCode is already in progress"))
            }

            docRef.update(
                mapOf(
                    "guestUid" to uid,
                    "guestName" to guestName.trim().ifBlank { "Away FC" }.take(40),
                    "guestTeamId" to guestTeamId.take(40),
                    "status" to "playing",
                    "guestHeartbeat" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val updated = docRef.get().await().toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: room.copy(guestUid = uid, status = "playing", guestTeamId = guestTeamId)
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "match_rooms/$roomCode")
            Result.failure(e)
        }
    }

    suspend fun findRandomPublicRoom(
        guestName: String,
        guestTeamId: String
    ): Result<MatchRoom?> {
        return try {
            val uid = requireUserId()
            val snap = db.collection("match_rooms")
                .whereEqualTo("status", "waiting")
                .whereEqualTo("visibility", "public")
                .limit(10)
                .get()
                .await()
            val rooms = snap.toObjects(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val candidate = rooms.firstOrNull { it.hostUid != uid && it.guestUid.isBlank() }
                ?: return Result.success(null)

            val joined = joinRoomByCode(candidate.roomCode, guestName, guestTeamId)
            joined.map { it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "match_rooms")
            Result.failure(e)
        }
    }

    suspend fun findActiveRoomForReconnect(): Result<MatchRoom?> {
        return try {
            val uid = requireUserId()
            val hosted = db.collection("match_rooms")
                .whereEqualTo("hostUid", uid)
                .limit(5)
                .get().await()
                .toObjects(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .firstOrNull { it.status == "playing" }
            if (hosted != null) return Result.success(hosted)

            val joined = db.collection("match_rooms")
                .whereEqualTo("guestUid", uid)
                .limit(5)
                .get().await()
                .toObjects(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .firstOrNull { it.status == "playing" }
            Result.success(joined)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "match_rooms")
            Result.failure(e)
        }
    }

    fun observeRoom(roomCode: String): Flow<MatchRoom?> = flow {
        val uid = requireUserId()
        val docRef = db.collection("match_rooms").document(roomCode)
        emitAll(
            docRef.snapshots()
                .map { snap -> snap.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncHostMatchState(
        roomCode: String,
        ballX: Double,
        ballY: Double,
        ballZ: Double,
        ballVx: Double,
        ballVy: Double,
        ballVz: Double,
        playerPositions: List<Double>,
        hostScore: Int,
        guestScore: Int,
        matchSeconds: Int,
        matchHalf: Int,
        lastEvent: String,
        finished: Boolean = false,
        winnerUid: String = ""
    ): Result<Unit> {
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any>(
                "ballX" to ballX,
                "ballY" to ballY,
                "ballZ" to ballZ,
                "ballVx" to ballVx,
                "ballVy" to ballVy,
                "ballVz" to ballVz,
                "playerPositions" to playerPositions.take(72),
                "hostScore" to hostScore.coerceIn(0, 99).toLong(),
                "guestScore" to guestScore.coerceIn(0, 99).toLong(),
                "matchSeconds" to matchSeconds.coerceIn(0, 9000).toLong(),
                "matchHalf" to matchHalf.coerceIn(1, 6).toLong(),
                "lastEvent" to lastEvent.take(80),
                "hostHeartbeat" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (finished) {
                payload["status"] = "finished"
                payload["winnerUid"] = winnerUid.take(128)
            }
            db.collection("match_rooms").document(roomCode).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "match_rooms/$roomCode")
            Result.failure(e)
        }
    }

    suspend fun sendGuestInput(
        roomCode: String,
        inputX: Double,
        inputY: Double,
        sprint: Boolean,
        action: String,
        seq: Long
    ): Result<Unit> {
        return try {
            requireUserId()
            db.collection("match_rooms").document(roomCode).update(
                mapOf(
                    "guestInputX" to inputX.coerceIn(-1.0, 1.0),
                    "guestInputY" to inputY.coerceIn(-1.0, 1.0),
                    "guestSprint" to sprint,
                    "guestAction" to action.take(24),
                    "guestSeq" to seq.coerceAtLeast(0L),
                    "guestHeartbeat" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "match_rooms/$roomCode")
            Result.failure(e)
        }
    }

    suspend fun cancelWaitingRoom(roomCode: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("match_rooms").document(roomCode).update(
                mapOf("status" to "finished", "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "match_rooms/$roomCode")
            Result.failure(e)
        }
    }

    suspend fun forfeitRoom(roomCode: String, winnerUid: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("match_rooms").document(roomCode).update(
                mapOf(
                    "status" to "finished",
                    "winnerUid" to winnerUid.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "match_rooms/$roomCode")
            Result.failure(e)
        }
    }
}
