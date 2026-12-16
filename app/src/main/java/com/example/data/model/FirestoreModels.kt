package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Striker",
    val email: String? = null,
    val preferredTeamId: String = "madrid_royals",
    val wins: Long = 0L,
    val draws: Long = 0L,
    val losses: Long = 0L,
    val goalsScored: Long = 0L,
    val goalsConceded: Long = 0L,
    val rating: Long = 1000L,
    val careerLevel: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Striker",
    val clubId: String = "madrid_royals",
    val wins: Long = 0L,
    val draws: Long = 0L,
    val losses: Long = 0L,
    val goalsScored: Long = 0L,
    val rating: Long = 1000L,
    val ranked: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mode: String = "SINGLE_PLAYER",
    val homeTeamName: String = "",
    val awayTeamName: String = "",
    val homeScore: Long = 0L,
    val awayScore: Long = 0L,
    val outcome: String = "DRAW",
    val stadiumName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendEntry(
    @DocumentId val id: String = "",
    val friendUid: String = "",
    val displayName: String = "",
    val clubId: String = "madrid_royals",
    val rating: Long = 1000L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchInvitation(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val toUid: String = "",
    val roomCode: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostUid: String = "",
    val guestUid: String = "",
    val hostName: String = "",
    val guestName: String = "",
    val hostTeamId: String = "madrid_royals",
    val guestTeamId: String = "catalonia_phoenix",
    val stadiumId: String = "emerald_arena_night",
    val visibility: String = "public",
    val status: String = "waiting",
    val hostScore: Long = 0L,
    val guestScore: Long = 0L,
    val matchSeconds: Long = 0L,
    val matchHalf: Long = 1L,
    val ballX: Double = 0.0,
    val ballY: Double = 0.11,
    val ballZ: Double = 0.0,
    val ballVx: Double = 0.0,
    val ballVy: Double = 0.0,
    val ballVz: Double = 0.0,
    val playerPositions: List<Double> = emptyList(),
    val guestInputX: Double = 0.0,
    val guestInputY: Double = 0.0,
    val guestSprint: Boolean = false,
    val guestAction: String = "NONE",
    val guestSeq: Long = 0L,
    val lastEvent: String = "WAITING",
    val hostHeartbeat: Long = 0L,
    val guestHeartbeat: Long = 0L,
    val winnerUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
