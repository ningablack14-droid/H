package com.example.engine.sim

import com.example.audio.FootballAudioEngine
import com.example.data.model.Difficulty
import com.example.data.model.Formation
import com.example.data.model.GameMode
import com.example.data.model.MatchConfig
import com.example.data.model.MatchRoom
import com.example.data.model.PlayerAttribute
import com.example.data.model.Position
import com.example.data.model.Team
import com.example.data.model.TeamDatabase
import com.example.data.model.TrainingDrill
import com.example.engine.math.Math3D
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class AnimState {
    IDLE,
    WALK,
    RUN,
    SPRINT,
    DRIBBLE,
    PASS,
    SHOOT,
    SLIDE_TACKLE,
    STAND_TACKLE,
    HEADER,
    GK_DIVE_LEFT,
    GK_DIVE_RIGHT,
    GK_CATCH,
    CELEBRATE,
    REACT_MISS,
    FALL
}

enum class MatchPhase {
    PRE_KICKOFF,
    LIVE,
    GOAL_CELEBRATION,
    GOAL_REPLAY,
    SET_PIECE,
    HALF_TIME,
    EXTRA_TIME_BREAK,
    PENALTY_SHOOTOUT,
    FULL_TIME
}

enum class SetPieceType {
    KICKOFF,
    THROW_IN,
    CORNER_KICK,
    GOAL_KICK,
    FREE_KICK,
    PENALTY
}

data class PlayerControlInput(
    val moveX: Float = 0f,
    val moveY: Float = 0f,
    val sprint: Boolean = false,
    val passPressed: Boolean = false,
    val shootPressed: Boolean = false,
    val throughPressed: Boolean = false,
    val tacklePressed: Boolean = false,
    val switchPressed: Boolean = false,
    val skillPressed: Boolean = false
)

data class PlayerSim(
    val index: Int,
    val isHome: Boolean,
    var attr: PlayerAttribute,
    var x: Float,
    var y: Float = 0f,
    var z: Float,
    var vx: Float = 0f,
    var vz: Float = 0f,
    var facing: Float = 0f,
    var anchorX: Float,
    var anchorZ: Float,
    var stamina: Float = 1f,
    var animState: AnimState = AnimState.IDLE,
    var animPhase: Float = 0f,
    var actionTimer: Float = 0f,
    var yellowCards: Int = 0,
    var redCard: Boolean = false,
    var freezeTimer: Float = 0f
)

data class BallSim(
    var x: Float = 0f,
    var y: Float = 0.24f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var spinY: Float = 0f,
    var rotX: Float = 0f,
    var rotZ: Float = 0f,
    var ownerIndex: Int = -1,
    var lastTouchIndex: Int = -1,
    var lastTouchHome: Boolean = true,
    var pickupLockTimer: Float = 0f
)

data class MatchEventBanner(
    val title: String,
    val subtitle: String,
    val isHome: Boolean,
    val remainingSec: Float
)

data class ReplayFrame(
    val ballX: Float,
    val ballY: Float,
    val ballZ: Float,
    val playerXs: FloatArray,
    val playerYs: FloatArray,
    val playerZs: FloatArray,
    val playerFacings: FloatArray,
    val playerAnims: IntArray
)

data class HudMatchState(
    val homeScore: Int = 0,
    val awayScore: Int = 0,
    val matchMinute: Int = 0,
    val matchSecond: Int = 0,
    val half: Int = 1,
    val phase: MatchPhase = MatchPhase.LIVE,
    val p1Stamina: Float = 1f,
    val p2Stamina: Float = 1f,
    val p1PlayerName: String = "",
    val p2PlayerName: String = "",
    val homeYellowCards: Int = 0,
    val awayYellowCards: Int = 0,
    val homeRedCards: Int = 0,
    val awayRedCards: Int = 0,
    val homeShots: Int = 0,
    val awayShots: Int = 0,
    val homePossessionPct: Int = 50,
    val eventBanner: MatchEventBanner? = null,
    val drillScore: Int = 0,
    val drillAttempts: Int = 0,
    val shootoutHomeScore: Int = 0,
    val shootoutAwayScore: Int = 0,
    val crowdExcitement: Float = 0.2f,
    val netRippleLeft: Float = 0f,
    val netRippleRight: Float = 0f
)

class FootballSimulation(
    val config: MatchConfig,
    private val matchDurationRealMinutes: Int,
    private val audioEngine: FootballAudioEngine
) {
    companion object {
        const val PITCH_HALF_LEN = 52.5f
        const val PITCH_HALF_WID = 34.0f
        const val GOAL_HALF_WID = 3.66f
        const val GOAL_HEIGHT = 2.44f
        const val BALL_RADIUS = 0.24f
        const val GRAVITY = 19.6f
    }

    val homeTeam: Team = TeamDatabase.getTeam(config.homeTeamId)
    val awayTeam: Team = TeamDatabase.getTeam(config.awayTeamId)

    val players: List<PlayerSim>
    val ball = BallSim()

    var p1ControlledIdx: Int = 9
        private set
    var p2ControlledIdx: Int = 20
        private set

    var phase: MatchPhase = MatchPhase.LIVE
        private set
    private var setPieceType = SetPieceType.KICKOFF
    private var setPieceHome = true
    private var setPieceTimer = 0f
    private var celebrationTimer = 0f
    private var replayIndex = 0
    private var replayTimer = 0f
    private val replayBuffer = ArrayDeque<ReplayFrame>(200)

    var homeScore = 0
        private set
    var awayScore = 0
        private set
    var shootoutHomeScore = 0
        private set
    var shootoutAwayScore = 0
        private set
    private var shootoutRound = 0
    private var shootoutHomeTurn = true

    private var realElapsedMatchSec = 0f
    private val totalHalfRealSec = (matchDurationRealMinutes.coerceIn(2, 12) * 60f) / 2f
    var half = 1
        private set

    private var homeShots = 0
    private var awayShots = 0
    private var homePossessionTicks = 1
    private var awayPossessionTicks = 1

    var crowdExcitement = 0.2f
        private set
    var netRippleLeft = 0f
        private set
    var netRippleRight = 0f
        private set

    private var drillScore = 0
    private var drillAttempts = 0
    private var drillResetTimer = 0f

    private var lastEventBanner: MatchEventBanner? = null
    var lastEventCode: String = "KICKOFF"
        private set

    @Volatile var isPaused: Boolean = false

    @Volatile private var p1Input = PlayerControlInput()
    @Volatile private var p2Input = PlayerControlInput()
    private var p1SwitchWasDown = false
    private var p2SwitchWasDown = false
    private var p1ActionWasDown = false
    private var p2ActionWasDown = false

    // Bench substitutes available
    private val homeBench = mutableListOf(
        PlayerAttribute("sub_h1", "Sub Morata", 19, Position.ST, 84, 85, 76, 80, 42, 82),
        PlayerAttribute("sub_h2", "Sub Camavinga", 16, Position.CM, 83, 74, 84, 85, 80, 81),
        PlayerAttribute("sub_h3", "Sub Frimpong", 22, Position.RB, 92, 69, 78, 84, 76, 74)
    )
    private val awayBench = mutableListOf(
        PlayerAttribute("sub_a1", "Sub Alvarez", 18, Position.ST, 85, 84, 79, 84, 48, 77),
        PlayerAttribute("sub_a2", "Sub Gavi", 15, Position.CM, 81, 72, 83, 84, 78, 79),
        PlayerAttribute("sub_a3", "Sub Araujo", 21, Position.CB, 82, 55, 73, 69, 86, 88)
    )

    init {
        players = createSquadEntities()
        setupInitialKickoffOrDrill()
    }

    private fun formationCoords(formation: Formation, isHome: Boolean): List<Pair<Float, Float>> {
        val dir = if (isHome) 1f else -1f
        val base = when (formation) {
            Formation.F_4_3_3 -> listOf(
                -48f to 0f,
                -35f to -20f, -38f to -7.5f, -38f to 7.5f, -35f to 20f,
                -22f to 0f, -15f to -12f, -13f to 12f,
                -4f to -19f, -2.5f to 0f, -4f to 19f
            )
            Formation.F_4_4_2 -> listOf(
                -48f to 0f,
                -35f to -20f, -38f to -7.5f, -38f to 7.5f, -35f to 20f,
                -20f to -18f, -22f to -6f, -22f to 6f, -20f to 18f,
                -4f to -7f, -4f to 7f
            )
            Formation.F_4_2_3_1 -> listOf(
                -48f to 0f,
                -35f to -20f, -38f to -7.5f, -38f to 7.5f, -35f to 20f,
                -24f to -8f, -24f to 8f,
                -11f to 0f, -11f to -17f, -2.5f to 0f, -11f to 17f
            )
            Formation.F_3_5_2 -> listOf(
                -48f to 0f,
                -37f to -14f, -39f to 0f, -37f to 14f,
                -22f to -21f, -24f to -8f, -24f to 8f, -14f to 0f, -22f to 21f,
                -4f to -7f, -4f to 7f
            )
        }
        return base.map { (x, z) -> (x * dir) to (z * dir) }
    }

    private fun createSquadEntities(): List<PlayerSim> {
        val hCoords = formationCoords(homeTeam.formation, true)
        val aCoords = formationCoords(awayTeam.formation, false)
        val list = ArrayList<PlayerSim>(22)
        for (i in 0 until 11) {
            val attr = homeTeam.roster[i]
            val (ax, az) = hCoords[i]
            list.add(PlayerSim(i, true, attr, ax, 0f, az, facing = (PI / 2).toFloat(), anchorX = ax, anchorZ = az))
        }
        for (i in 0 until 11) {
            val attr = awayTeam.roster[i]
            val (ax, az) = aCoords[i]
            list.add(PlayerSim(11 + i, false, attr, ax, 0f, az, facing = (-PI / 2).toFloat(), anchorX = ax, anchorZ = az))
        }
        return list
    }

    fun setupInitialKickoffOrDrill() {
        if (config.mode == GameMode.TRAINING) {
            setupTrainingDrill(config.trainingDrill)
        } else {
            resetPositionsForKickoff(homeKickoff = true)
            phase = MatchPhase.LIVE
            audioEngine.playWhistle(false)
            postBanner("KICKOFF", "${homeTeam.shortName} vs ${awayTeam.shortName}", true, 2.5f)
        }
    }

    private fun setupTrainingDrill(drill: TrainingDrill) {
        resetPositionsForKickoff(homeKickoff = true)
        // Position players specifically for the drill
        when (drill) {
            TrainingDrill.PENALTY_TRAINING -> {
                ball.x = 41.5f; ball.y = BALL_RADIUS; ball.z = 0f
                ball.vx = 0f; ball.vy = 0f; ball.vz = 0f; ball.ownerIndex = -1
                players[9].x = 39.2f; players[9].z = 0f; players[9].facing = (PI / 2).toFloat()
                players[11].x = 51.8f; players[11].z = 0f; players[11].facing = (-PI / 2).toFloat()
                p1ControlledIdx = 9
                postBanner("PENALTY TRAINING", "Aim with joystick & press SHOOT!", true, 3.0f)
            }
            TrainingDrill.FREE_KICK_TRAINING -> {
                ball.x = 30.0f; ball.y = BALL_RADIUS; ball.z = 6.0f
                ball.vx = 0f; ball.vy = 0f; ball.vz = 0f; ball.ownerIndex = -1
                players[9].x = 28.5f; players[9].z = 6.5f; players[9].facing = (PI / 2).toFloat()
                // 4-man wall at 9.15m
                for (w in 0 until 4) {
                    players[12 + w].x = 39.0f; players[12 + w].z = 2.0f + w * 1.1f
                    players[12 + w].facing = (-PI / 2).toFloat()
                }
                players[11].x = 51.5f; players[11].z = -1.2f; players[11].facing = (-PI / 2).toFloat()
                p1ControlledIdx = 9
                postBanner("FREE KICK TRAINING", "Curve over the wall into top corner!", true, 3.0f)
            }
            TrainingDrill.SHOOTING_CHALLENGE -> {
                ball.x = 28.0f; ball.y = BALL_RADIUS; ball.z = 0f
                ball.vx = 0f; ball.vy = 0f; ball.vz = 0f; ball.ownerIndex = 9
                players[9].x = 27.5f; players[9].z = 0f
                players[11].x = 51.3f; players[11].z = 0f
                p1ControlledIdx = 9
                postBanner("SHOOTING CHALLENGE", "Score past the goalkeeper!", true, 3.0f)
            }
            TrainingDrill.PASSING_EXERCISE -> {
                ball.x = 0f; ball.y = BALL_RADIUS; ball.z = 0f
                ball.ownerIndex = 7
                p1ControlledIdx = 7
                postBanner("PASSING DRILL", "Chain passes & through balls!", true, 3.0f)
            }
            TrainingDrill.GOALKEEPER_TRAINING -> {
                ball.x = 31.0f; ball.y = BALL_RADIUS; ball.z = (Random.nextFloat() - 0.5f) * 14f
                ball.vx = 0f; ball.vy = 0f; ball.vz = 0f; ball.ownerIndex = 20
                players[20].x = 31.0f; players[20].z = ball.z
                players[0].x = -51.4f; players[0].z = 0f
                // Swap sides so P1 controls Home GK at -52.5? Let's make striker shoot at -52.5!
                ball.x = -30.0f; ball.z = (Random.nextFloat() - 0.5f) * 12f
                players[20].x = -30.0f; players[20].z = ball.z; players[20].facing = (-PI / 2).toFloat()
                ball.ownerIndex = 20
                p1ControlledIdx = 0 // P1 controls Home GK!
                drillResetTimer = 1.2f
                postBanner("GOALKEEPER TRAINING", "Move & press SHOOT/TACKLE to dive!", true, 3.0f)
            }
            TrainingDrill.FREE_PRACTICE -> {
                ball.x = 0f; ball.y = BALL_RADIUS; ball.z = 0f
                ball.ownerIndex = 9
                p1ControlledIdx = 9
                postBanner("FREE PRACTICE", "Master dribbling, skill moves & shots", true, 3.0f)
            }
        }
        phase = MatchPhase.LIVE
    }

    fun updateP1Input(input: PlayerControlInput) {
        p1Input = input
    }

    fun updateP2Input(input: PlayerControlInput) {
        p2Input = input
    }

    fun postBanner(title: String, subtitle: String, isHome: Boolean, durationSec: Float = 2.5f) {
        lastEventBanner = MatchEventBanner(title, subtitle, isHome, durationSec)
    }

    fun resetPositionsForKickoff(homeKickoff: Boolean) {
        val hCoords = formationCoords(homeTeam.formation, true)
        val aCoords = formationCoords(awayTeam.formation, false)
        for (i in 0 until 11) {
            val p = players[i]
            p.x = hCoords[i].first.coerceAtMost(-1.5f)
            p.z = hCoords[i].second
            p.y = 0f; p.vx = 0f; p.vz = 0f
            p.facing = (PI / 2).toFloat()
            p.animState = AnimState.IDLE
            p.freezeTimer = 0f
        }
        for (i in 0 until 11) {
            val p = players[11 + i]
            p.x = aCoords[i].first.coerceAtLeast(1.5f)
            p.z = aCoords[i].second
            p.y = 0f; p.vx = 0f; p.vz = 0f
            p.facing = (-PI / 2).toFloat()
            p.animState = AnimState.IDLE
            p.freezeTimer = 0f
        }
        ball.x = 0f; ball.y = BALL_RADIUS; ball.z = 0f
        ball.vx = 0f; ball.vy = 0f; ball.vz = 0f; ball.spinY = 0f
        if (homeKickoff) {
            players[9].x = -0.6f; players[9].z = 0f
            ball.ownerIndex = 9
            p1ControlledIdx = 9
        } else {
            players[20].x = 0.6f; players[20].z = 0f
            ball.ownerIndex = 20
            p2ControlledIdx = 20
        }
    }

    fun substitutePlayer(isHome: Boolean, playerIndexOnPitch: Int): String? {
        val bench = if (isHome) homeBench else awayBench
        if (bench.isEmpty()) return null
        val targetIdx = if (isHome) playerIndexOnPitch.coerceIn(1, 10) else (11 + playerIndexOnPitch.coerceIn(1, 10))
        val sub = bench.removeAt(0)
        val p = players[targetIdx]
        val oldName = p.attr.name
        p.attr = sub
        p.stamina = 1f
        p.yellowCards = 0
        p.redCard = false
        postBanner("SUBSTITUTION", "${sub.name} replaces $oldName", isHome, 2.5f)
        lastEventCode = "SUB_${sub.name.take(16)}"
        return sub.name
    }

    fun getAvailableBenchCount(isHome: Boolean): Int = if (isHome) homeBench.size else awayBench.size

    fun resumeFromBreak() {
        when (phase) {
            MatchPhase.HALF_TIME -> {
                half = 2
                resetPositionsForKickoff(homeKickoff = false)
                phase = MatchPhase.LIVE
                audioEngine.playWhistle(false)
                postBanner("2ND HALF", "Play resumes!", false, 2.2f)
            }
            MatchPhase.EXTRA_TIME_BREAK -> {
                half = if (half == 2) 3 else 4
                resetPositionsForKickoff(homeKickoff = (half == 3))
                phase = MatchPhase.LIVE
                audioEngine.playWhistle(false)
                postBanner("EXTRA TIME", "Half $half begins!", true, 2.2f)
            }
            else -> {}
        }
    }

    fun step(dtRaw: Float) {
        if (isPaused || config.mode == GameMode.ONLINE_GUEST) return
        val dt = dtRaw.coerceIn(0.001f, 0.04f)

        // Decay banner & stadium effects
        lastEventBanner?.let {
            val rem = it.remainingSec - dt
            lastEventBanner = if (rem <= 0f) null else it.copy(remainingSec = rem)
        }
        crowdExcitement = Math3D.lerp(crowdExcitement, 0.22f, dt * 0.7f)
        netRippleLeft = (netRippleLeft - dt * 1.4f).coerceAtLeast(0f)
        netRippleRight = (netRippleRight - dt * 1.4f).coerceAtLeast(0f)

        when (phase) {
            MatchPhase.HALF_TIME, MatchPhase.EXTRA_TIME_BREAK, MatchPhase.FULL_TIME -> return
            MatchPhase.GOAL_CELEBRATION -> {
                celebrationTimer -= dt
                for (p in players) {
                    p.animPhase += dt * 6f
                    if (p.index == ball.lastTouchIndex) p.animState = AnimState.CELEBRATE
                }
                stepBallPhysics(dt)
                if (celebrationTimer <= 0f) {
                    if (replayBuffer.isNotEmpty() && config.mode != GameMode.TRAINING) {
                        phase = MatchPhase.GOAL_REPLAY
                        replayIndex = 0
                        replayTimer = 0f
                    } else {
                        finishGoalSequence()
                    }
                }
                return
            }
            MatchPhase.GOAL_REPLAY -> {
                replayTimer += dt * 30f * 0.55f // Slow motion replay!
                replayIndex = replayTimer.toInt()
                if (replayIndex >= replayBuffer.size) {
                    finishGoalSequence()
                }
                return
            }
            MatchPhase.SET_PIECE -> {
                setPieceTimer -= dt
                if (setPieceTimer <= 0f) {
                    phase = MatchPhase.LIVE
                    audioEngine.playWhistle(false)
                }
                return
            }
            MatchPhase.PENALTY_SHOOTOUT -> {
                stepPenaltyShootout(dt)
                return
            }
            MatchPhase.PRE_KICKOFF, MatchPhase.LIVE -> {
                // Continue below
            }
        }

        // Match clock progression
        if (config.mode != GameMode.TRAINING) {
            realElapsedMatchSec += dt
            checkMatchClockTransitions()
        } else {
            stepTrainingDrillHelper(dt)
        }

        // Handle player switching
        handleSwitchRequests()

        // Step all 22 players
        for (p in players) {
            if (p.redCard) continue
            if (p.freezeTimer > 0f) {
                p.freezeTimer -= dt
                p.vx *= 0.8f; p.vz *= 0.8f
                p.animState = AnimState.FALL
                p.animPhase += dt * 5f
                continue
            }

            when {
                p.index == p1ControlledIdx -> applyHumanControl(p, p1Input, dt)
                config.mode == GameMode.LOCAL_2P && p.index == p2ControlledIdx -> applyHumanControl(p, p2Input, dt)
                config.mode == GameMode.ONLINE_HOST && p.index == p2ControlledIdx -> applyHumanControl(p, p2Input, dt)
                else -> applyAiControl(p, dt)
            }
        }

        resolvePlayerCollisions()
        stepBallPhysics(dt)
        recordReplayFrame()
    }

    private fun finishGoalSequence() {
        if (config.mode == GameMode.TRAINING) {
            setupTrainingDrill(config.trainingDrill)
        } else {
            resetPositionsForKickoff(homeKickoff = !ball.lastTouchHome)
            phase = MatchPhase.LIVE
            audioEngine.playWhistle(false)
        }
    }

    private fun checkMatchClockTransitions() {
        if (half == 1 && realElapsedMatchSec >= totalHalfRealSec) {
            phase = MatchPhase.HALF_TIME
            audioEngine.playWhistle(false)
            postBanner("HALF TIME", "${homeTeam.shortName} $homeScore - $awayScore ${awayTeam.shortName}", true, 4f)
            lastEventCode = "HALF_TIME"
        } else if (half == 2 && realElapsedMatchSec >= totalHalfRealSec * 2f) {
            if (homeScore == awayScore && config.extraTimeEnabled && config.mode != GameMode.TRAINING) {
                phase = MatchPhase.EXTRA_TIME_BREAK
                audioEngine.playWhistle(false)
                postBanner("FULL TIME 90'", "Extra Time Required!", true, 3f)
                lastEventCode = "EXTRA_TIME"
            } else {
                triggerFullTime()
            }
        } else if (half == 3 && realElapsedMatchSec >= totalHalfRealSec * 2.33f) {
            phase = MatchPhase.EXTRA_TIME_BREAK
            audioEngine.playWhistle(false)
        } else if (half == 4 && realElapsedMatchSec >= totalHalfRealSec * 2.66f) {
            if (homeScore == awayScore) {
                startPenaltyShootout()
            } else {
                triggerFullTime()
            }
        }
    }

    private fun startPenaltyShootout() {
        phase = MatchPhase.PENALTY_SHOOTOUT
        shootoutHomeScore = 0
        shootoutAwayScore = 0
        shootoutRound = 0
        shootoutHomeTurn = true
        setupShootoutKick()
    }

    private fun setupShootoutKick() {
        ball.x = 41.5f; ball.y = BALL_RADIUS; ball.z = 0f
        ball.vx = 0f; ball.vy = 0f; ball.vz = 0f; ball.ownerIndex = -1
        val kickerIdx = if (shootoutHomeTurn) 9 else 20
        val gkIdx = if (shootoutHomeTurn) 11 else 0
        players[kickerIdx].x = 39.2f; players[kickerIdx].z = 0f; players[kickerIdx].facing = (PI / 2).toFloat()
        players[gkIdx].x = 51.8f; players[gkIdx].z = 0f; players[gkIdx].facing = (-PI / 2).toFloat()
        if (shootoutHomeTurn) p1ControlledIdx = kickerIdx else if (config.mode == GameMode.LOCAL_2P) p2ControlledIdx = kickerIdx
        postBanner("PENALTY SHOOTOUT", if (shootoutHomeTurn) "${homeTeam.shortName} Kick" else "${awayTeam.shortName} Kick", shootoutHomeTurn, 2.5f)
    }

    private fun stepPenaltyShootout(dt: Float) {
        val kickerIdx = if (shootoutHomeTurn) 9 else 20
        val gkIdx = if (shootoutHomeTurn) 11 else 0
        if (ball.vx == 0f && ball.vz == 0f) {
            val isHuman = shootoutHomeTurn || config.mode == GameMode.LOCAL_2P
            if (isHuman) {
                val inp = if (shootoutHomeTurn) p1Input else p2Input
                if (inp.shootPressed) {
                    val aimZ = inp.moveY * 3.1f
                    ball.vx = 27f; ball.vy = 4.2f; ball.vz = aimZ * 2.2f
                    players[kickerIdx].animState = AnimState.SHOOT
                    audioEngine.playKick(true)
                    // GK dives
                    val diveDir = if (Random.nextBoolean()) -1f else 1f
                    players[gkIdx].vz = diveDir * 5.8f
                    players[gkIdx].animState = if (diveDir < 0) AnimState.GK_DIVE_LEFT else AnimState.GK_DIVE_RIGHT
                }
            } else {
                // AI shoots after brief pause
                setPieceTimer += dt
                if (setPieceTimer > 1.1f) {
                    setPieceTimer = 0f
                    ball.vx = 25f; ball.vy = 3.8f; ball.vz = (Random.nextFloat() - 0.5f) * 6.0f
                    players[kickerIdx].animState = AnimState.SHOOT
                    audioEngine.playKick(true)
                }
            }
        } else {
            stepBallPhysics(dt)
            players[gkIdx].z = Math3D.clamp(players[gkIdx].z + players[gkIdx].vz * dt, -3.4f, 3.4f)
            // Check save or goal
            if (Math3D.dist3D(ball.x, ball.y, ball.z, players[gkIdx].x, 1.0f, players[gkIdx].z) < 1.15f) {
                ball.vx = -6f; ball.vz *= 0.4f
                advanceShootoutTurn(scored = false)
            } else if (ball.x > PITCH_HALF_LEN + BALL_RADIUS) {
                val scored = abs(ball.z) < GOAL_HALF_WID && ball.y < GOAL_HEIGHT
                advanceShootoutTurn(scored)
            } else if (abs(ball.vx) < 1.5f && ball.x > 42f) {
                advanceShootoutTurn(scored = false)
            }
        }
    }

    private fun advanceShootoutTurn(scored: Boolean) {
        if (scored) {
            if (shootoutHomeTurn) shootoutHomeScore++ else shootoutAwayScore++
            audioEngine.playGoalCelebration()
        } else {
            audioEngine.playCrowdGasp()
        }
        if (!shootoutHomeTurn) shootoutRound++
        shootoutHomeTurn = !shootoutHomeTurn
        if (shootoutRound >= 5 && shootoutHomeTurn && shootoutHomeScore != shootoutAwayScore) {
            if (shootoutHomeScore > shootoutAwayScore) homeScore++ else awayScore++
            triggerFullTime()
        } else {
            setupShootoutKick()
        }
    }

    private fun triggerFullTime() {
        phase = MatchPhase.FULL_TIME
        audioEngine.playWhistle(fullTime = true)
        val won = homeScore > awayScore
        audioEngine.playMatchResultFanfare(won)
        postBanner("FULL TIME", "${homeTeam.shortName} $homeScore - $awayScore ${awayTeam.shortName}", won, 6f)
        lastEventCode = "FULL_TIME"
    }

    private fun stepTrainingDrillHelper(dt: Float) {
        if (config.trainingDrill == TrainingDrill.GOALKEEPER_TRAINING) {
            if (drillResetTimer > 0f) {
                drillResetTimer -= dt
                if (drillResetTimer <= 0f) {
                    // Striker fires shot toward goal!
                    val targetZ = (Random.nextFloat() - 0.5f) * 6.0f
                    val targetY = 0.6f + Random.nextFloat() * 1.3f
                    val dx = -PITCH_HALF_LEN - ball.x
                    val dz = targetZ - ball.z
                    val len = sqrt(dx * dx + dz * dz).coerceAtLeast(1f)
                    val speed = 22f + Random.nextFloat() * 6f
                    ball.ownerIndex = -1
                    ball.vx = (dx / len) * speed
                    ball.vz = (dz / len) * speed
                    ball.vy = targetY * 2.2f
                    players[20].animState = AnimState.SHOOT
                    audioEngine.playKick(true)
                    drillAttempts++
                }
            } else if (ball.ownerIndex == 0 || (ball.vx > 0f && ball.x > -46f)) {
                drillScore++
                postBanner("GREAT SAVE!", "Saves: $drillScore / $drillAttempts", true, 1.5f)
                setupTrainingDrill(TrainingDrill.GOALKEEPER_TRAINING)
            }
        }
    }

    private fun handleSwitchRequests() {
        if (p1Input.switchPressed && !p1SwitchWasDown && ball.ownerIndex != p1ControlledIdx) {
            p1ControlledIdx = findNearestTeammate(isHome = true, excludeIdx = p1ControlledIdx)
        }
        p1SwitchWasDown = p1Input.switchPressed

        if (config.mode == GameMode.LOCAL_2P && p2Input.switchPressed && !p2SwitchWasDown && ball.ownerIndex != p2ControlledIdx) {
            p2ControlledIdx = findNearestTeammate(isHome = false, excludeIdx = p2ControlledIdx)
        }
        p2SwitchWasDown = p2Input.switchPressed

        // Auto-switch to ball carrier if a teammate gets the ball!
        if (ball.ownerIndex in 0..10 && config.trainingDrill != TrainingDrill.GOALKEEPER_TRAINING) {
            p1ControlledIdx = ball.ownerIndex
        } else if ((config.mode == GameMode.LOCAL_2P || config.mode == GameMode.ONLINE_HOST) && ball.ownerIndex in 11..21) {
            p2ControlledIdx = ball.ownerIndex
        }
    }

    private fun findNearestTeammate(isHome: Boolean, excludeIdx: Int): Int {
        val start = if (isHome) 1 else 12
        val end = if (isHome) 10 else 21
        var bestIdx = if (isHome) 9 else 20
        var bestDist = Float.MAX_VALUE
        for (i in start..end) {
            if (i == excludeIdx || players[i].redCard) continue
            val d = Math3D.dist2D(players[i].x, players[i].z, ball.x, ball.z)
            if (d < bestDist) {
                bestDist = d
                bestIdx = i
            }
        }
        return bestIdx
    }

    private fun applyHumanControl(p: PlayerSim, inp: PlayerControlInput, dt: Float) {
        p.actionTimer = (p.actionTimer - dt).coerceAtLeast(0f)
        val hasBall = ball.ownerIndex == p.index
        val mag = sqrt(inp.moveX * inp.moveX + inp.moveY * inp.moveY).coerceAtMost(1f)
        val sprinting = inp.sprint && p.stamina > 0.08f && mag > 0.1f

        val baseSpeed = 5.8f + (p.attr.speed / 100f) * 3.4f
        val maxSpeed = baseSpeed * (if (sprinting) 1.38f else 1.0f) * (if (hasBall) 0.90f else 1.0f)

        if (sprinting) {
            p.stamina = (p.stamina - dt * 0.14f).coerceAtLeast(0f)
        } else {
            p.stamina = (p.stamina + dt * 0.07f).coerceAtMost(1f)
        }

        if (mag > 0.08f) {
            val nx = inp.moveX / mag
            val nz = inp.moveY / mag
            p.vx = Math3D.lerp(p.vx, nx * maxSpeed * mag, dt * 11f)
            p.vz = Math3D.lerp(p.vz, nz * maxSpeed * mag, dt * 11f)
            p.facing = Math3D.angleTo(0f, 0f, nx, nz)
            p.animState = when {
                hasBall -> AnimState.DRIBBLE
                sprinting -> AnimState.SPRINT
                mag > 0.45f -> AnimState.RUN
                else -> AnimState.WALK
            }
            p.animPhase += dt * (if (sprinting) 13f else 9f) * mag
        } else {
            p.vx *= 0.78f
            p.vz *= 0.78f
            p.animState = AnimState.IDLE
            p.animPhase += dt * 2f
        }

        p.x = Math3D.clamp(p.x + p.vx * dt, -PITCH_HALF_LEN - 1.5f, PITCH_HALF_LEN + 1.5f)
        p.z = Math3D.clamp(p.z + p.vz * dt, -PITCH_HALF_WID - 1.5f, PITCH_HALF_WID + 1.5f)

        // Action buttons edge-triggered
        val anyAction = inp.passPressed || inp.shootPressed || inp.throughPressed || inp.tacklePressed || inp.skillPressed
        val wasDown = if (p.isHome) p1ActionWasDown else p2ActionWasDown
        if (anyAction && !wasDown) {
            when {
                hasBall && inp.shootPressed -> executeKick(p, power = 1.0f, loft = 0.38f, isThrough = false)
                hasBall && inp.passPressed -> executePass(p, isThrough = false)
                hasBall && inp.throughPressed -> executePass(p, isThrough = true)
                hasBall && inp.skillPressed -> executeSkillMove(p)
                !hasBall && inp.tacklePressed -> executeTackle(p, sliding = true)
                !hasBall && (inp.passPressed || inp.shootPressed) -> {
                    if (p.attr.position == Position.GK) {
                        val diveDir = if (inp.moveY < -0.1f) -1f else if (inp.moveY > 0.1f) 1f else if (ball.z < p.z) -1f else 1f
                        p.vz = diveDir * 8.5f
                        p.animState = if (diveDir < 0) AnimState.GK_DIVE_LEFT else AnimState.GK_DIVE_RIGHT
                        p.actionTimer = 0.5f
                    } else {
                        executeTackle(p, sliding = false)
                    }
                }
            }
        }
        if (p.isHome) p1ActionWasDown = anyAction else p2ActionWasDown = anyAction
    }

    private fun applyAiControl(p: PlayerSim, dt: Float) {
        p.actionTimer = (p.actionTimer - dt).coerceAtLeast(0f)
        val hasBall = ball.ownerIndex == p.index

        // Goalkeeper AI
        if (p.attr.position == Position.GK) {
            applyGoalkeeperAi(p, hasBall, dt)
            return
        }

        if (hasBall) {
            applyBallCarrierAi(p, dt)
            return
        }

        // Dynamic formation anchor shifted toward ball
        val ballShiftX = (ball.x * 0.38f)
        val ballShiftZ = (ball.z * 0.25f)
        var targetX = Math3D.clamp(p.anchorX + ballShiftX, -PITCH_HALF_LEN + 4f, PITCH_HALF_LEN - 4f)
        var targetZ = Math3D.clamp(p.anchorZ + ballShiftZ, -PITCH_HALF_WID + 3f, PITCH_HALF_WID - 3f)

        // Check if this AI player is the closest teammate to press the ball!
        val closestToBall = findNearestTeammate(p.isHome, excludeIdx = -1)
        val teamHasBall = (p.isHome && ball.ownerIndex in 0..10) || (!p.isHome && ball.ownerIndex in 11..21)
        val shouldPress = (p.index == closestToBall) && !teamHasBall &&
                !(config.mode == GameMode.LOCAL_2P) &&
                !(config.mode == GameMode.TRAINING && config.trainingDrill != TrainingDrill.FREE_PRACTICE)

        if (shouldPress) {
            targetX = ball.x
            targetZ = ball.z
        }

        val dx = targetX - p.x
        val dz = targetZ - p.z
        val dist = sqrt(dx * dx + dz * dz)
        val diffFactor = config.difficulty.aiReactionFactor
        val maxSpeed = (5.4f + (p.attr.speed / 100f) * 3.0f) * (if (shouldPress) 1.15f * diffFactor else 0.92f)

        if (dist > 0.8f) {
            val nx = dx / dist
            val nz = dz / dist
            p.vx = Math3D.lerp(p.vx, nx * maxSpeed, dt * 7f)
            p.vz = Math3D.lerp(p.vz, nz * maxSpeed, dt * 7f)
            p.facing = Math3D.angleTo(0f, 0f, nx, nz)
            p.animState = if (shouldPress) AnimState.RUN else AnimState.WALK
            p.animPhase += dt * 8.5f
        } else {
            p.vx *= 0.8f; p.vz *= 0.8f
            p.facing = Math3D.angleTo(p.x, p.z, ball.x, ball.z)
            p.animState = AnimState.IDLE
            p.animPhase += dt * 2f
        }

        p.x = Math3D.clamp(p.x + p.vx * dt, -PITCH_HALF_LEN - 1f, PITCH_HALF_LEN + 1f)
        p.z = Math3D.clamp(p.z + p.vz * dt, -PITCH_HALF_WID - 1f, PITCH_HALF_WID + 1f)

        // AI tackle if close to opponent ball carrier
        if (shouldPress && ball.ownerIndex >= 0 && p.actionTimer <= 0f) {
            val carrier = players[ball.ownerIndex]
            if (carrier.isHome != p.isHome && Math3D.dist2D(p.x, p.z, carrier.x, carrier.z) < 1.35f) {
                if (Random.nextFloat() < 0.08f * diffFactor) {
                    executeTackle(p, sliding = false)
                }
            }
        }
    }

    private fun applyGoalkeeperAi(gk: PlayerSim, hasBall: Boolean, dt: Float) {
        if (hasBall) {
            gk.actionTimer -= dt
            if (gk.actionTimer <= 0f) {
                executePass(gk, isThrough = false)
            }
            return
        }
        val goalX = if (gk.isHome) -PITCH_HALF_LEN + 1.4f else PITCH_HALF_LEN - 1.4f
        val targetZ = Math3D.clamp(ball.z * 0.25f, -GOAL_HALF_WID + 0.4f, GOAL_HALF_WID - 0.4f)
        val dx = goalX - gk.x
        val dz = targetZ - gk.z
        val dist = sqrt(dx * dx + dz * dz)

        // Dive if ball is flying fast toward goal!
        val incomingToMyGoal = (gk.isHome && ball.vx < -9f && ball.x < -30f) || (!gk.isHome && ball.vx > 9f && ball.x > 30f)
        if (incomingToMyGoal && gk.actionTimer <= 0f && abs(ball.z - gk.z) > 0.7f) {
            val diveSpeed = 7.5f * config.difficulty.aiReactionFactor
            gk.vz = if (ball.z < gk.z) -diveSpeed else diveSpeed
            gk.animState = if (gk.vz < 0) AnimState.GK_DIVE_LEFT else AnimState.GK_DIVE_RIGHT
            gk.actionTimer = 0.55f
        } else if (dist > 0.25f) {
            val speed = 6.2f
            gk.vx = (dx / dist) * speed
            gk.vz = (dz / dist) * speed
            gk.animState = AnimState.RUN
            gk.animPhase += dt * 7f
        } else {
            gk.vx *= 0.7f; gk.vz *= 0.7f
            gk.animState = AnimState.IDLE
        }

        gk.x = Math3D.clamp(gk.x + gk.vx * dt, -PITCH_HALF_LEN + 0.5f, PITCH_HALF_LEN - 0.5f)
        gk.z = Math3D.clamp(gk.z + gk.vz * dt, -GOAL_HALF_WID - 1f, GOAL_HALF_WID + 1f)
        gk.facing = if (gk.isHome) (PI / 2).toFloat() else (-PI / 2).toFloat()
    }

    private fun applyBallCarrierAi(p: PlayerSim, dt: Float) {
        val targetGoalX = if (p.isHome) PITCH_HALF_LEN else -PITCH_HALF_LEN
        val distToGoal = Math3D.dist2D(p.x, p.z, targetGoalX, 0f)
        val speed = 5.6f + (p.attr.speed / 100f) * 2.5f
        val dirX = (targetGoalX - p.x) / distToGoal.coerceAtLeast(1f)
        val dirZ = (0f - p.z) / distToGoal.coerceAtLeast(1f)

        p.vx = Math3D.lerp(p.vx, dirX * speed, dt * 8f)
        p.vz = Math3D.lerp(p.vz, dirZ * speed, dt * 8f)
        p.facing = Math3D.angleTo(0f, 0f, p.vx, p.vz)
        p.x += p.vx * dt
        p.z += p.vz * dt
        p.animState = AnimState.DRIBBLE
        p.animPhase += dt * 9.5f

        if (p.actionTimer <= 0f) {
            if (distToGoal < 24f && Random.nextFloat() < 0.06f * config.difficulty.aiAccuracy) {
                executeKick(p, power = 0.92f, loft = 0.34f, isThrough = false)
            } else if (Random.nextFloat() < 0.03f) {
                executePass(p, isThrough = Random.nextFloat() < 0.3f)
            }
        }
    }

    private fun executePass(p: PlayerSim, isThrough: Boolean) {
        val fx = sin(p.facing.toDouble()).toFloat()
        val fz = cos(p.facing.toDouble()).toFloat()
        val start = if (p.isHome) 0 else 11
        val end = if (p.isHome) 10 else 21

        var bestMate: PlayerSim? = null
        var bestScore = Float.NEGATIVE_INFINITY
        for (i in start..end) {
            val mate = players[i]
            if (mate.index == p.index || mate.redCard) continue
            val dx = mate.x - p.x
            val dz = mate.z - p.z
            val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.5f)
            if (d > 42f) continue
            val dot = (dx * fx + dz * fz) / d
            val score = dot * 2.5f - d * 0.03f + (if (isThrough && ((p.isHome && mate.x > p.x) || (!p.isHome && mate.x < p.x))) 1.2f else 0f)
            if (score > bestScore) {
                bestScore = score
                bestMate = mate
            }
        }

        // Offside detection check!
        if (bestMate != null && config.mode != GameMode.TRAINING) {
            checkOffside(p, bestMate)
        }

        val targetX = (bestMate?.x ?: (p.x + fx * 15f)) + (if (isThrough) (if (p.isHome) 6f else -6f) else 0f)
        val targetZ = bestMate?.z ?: (p.z + fz * 15f)
        val dx = targetX - ball.x
        val dz = targetZ - ball.z
        val dist = sqrt(dx * dx + dz * dz).coerceAtLeast(1f)
        val speed = Math3D.clamp(dist * (if (isThrough) 1.15f else 0.95f) + 7.5f, 11f, 26f)

        ball.ownerIndex = -1
        ball.pickupLockTimer = 0.22f
        ball.lastTouchIndex = p.index
        ball.lastTouchHome = p.isHome
        ball.vx = (dx / dist) * speed
        ball.vz = (dz / dist) * speed
        ball.vy = if (dist > 22f) 5.5f else 1.1f
        p.animState = AnimState.PASS
        p.actionTimer = 0.35f
        audioEngine.playKick(powerful = dist > 22f)

        if (config.trainingDrill == TrainingDrill.PASSING_EXERCISE && p.isHome) {
            drillScore++
            drillAttempts++
            postBanner("CRISP PASS!", "Passes chained: $drillScore", true, 1.4f)
        }
    }

    private fun checkOffside(passer: PlayerSim, receiver: PlayerSim) {
        val attackingRight = passer.isHome
        val inOppHalf = if (attackingRight) receiver.x > 0f else receiver.x < 0f
        if (!inOppHalf) return
        val aheadOfBall = if (attackingRight) receiver.x > ball.x + 0.5f else receiver.x < ball.x - 0.5f
        if (!aheadOfBall) return

        val oppStart = if (attackingRight) 11 else 0
        val oppEnd = if (attackingRight) 21 else 10
        var defendersAhead = 0
        for (i in oppStart..oppEnd) {
            val def = players[i]
            if (attackingRight && def.x >= receiver.x - 0.3f) defendersAhead++
            if (!attackingRight && def.x <= receiver.x + 0.3f) defendersAhead++
        }
        if (defendersAhead < 2) {
            // Offside!
            phase = MatchPhase.SET_PIECE
            setPieceType = SetPieceType.FREE_KICK
            setPieceHome = !passer.isHome
            setPieceTimer = 1.6f
            ball.ownerIndex = -1
            ball.vx = 0f; ball.vy = 0f; ball.vz = 0f
            ball.x = receiver.x; ball.z = receiver.z; ball.y = BALL_RADIUS
            audioEngine.playWhistle(false)
            postBanner("OFFSIDE", "${receiver.attr.name} caught offside", !passer.isHome, 2.2f)
            lastEventCode = "OFFSIDE"
        }
    }

    private fun executeKick(p: PlayerSim, power: Float, loft: Float, isThrough: Boolean) {
        val goalX = if (p.isHome) PITCH_HALF_LEN else -PITCH_HALF_LEN
        val fx = sin(p.facing.toDouble()).toFloat()
        val fz = cos(p.facing.toDouble()).toFloat()
        // Blend facing vector toward goal center for crisp console-feel shooting!
        val toGoalX = goalX - p.x
        val toGoalZ = 0f - p.z
        val toGoalLen = sqrt(toGoalX * toGoalX + toGoalZ * toGoalZ).coerceAtLeast(1f)
        val aimX = Math3D.lerp(toGoalX / toGoalLen, fx, 0.45f)
        val aimZ = Math3D.lerp(toGoalZ / toGoalLen, fz, 0.55f)
        val aimLen = sqrt(aimX * aimX + aimZ * aimZ).coerceAtLeast(0.1f)

        val shotPower = (22f + (p.attr.shooting / 100f) * 12f) * power
        val isVolleyOrHeader = ball.y > 0.7f

        ball.ownerIndex = -1
        ball.pickupLockTimer = 0.28f
        ball.lastTouchIndex = p.index
        ball.lastTouchHome = p.isHome
        ball.vx = (aimX / aimLen) * shotPower
        ball.vz = (aimZ / aimLen) * shotPower
        ball.vy = (5.5f + loft * 7.5f) * (if (isVolleyOrHeader) 0.6f else 1f)
        // Add Magnus curve spin!
        ball.spinY = (aimZ / aimLen) * 5.2f

        p.animState = if (isVolleyOrHeader) AnimState.HEADER else AnimState.SHOOT
        p.actionTimer = 0.42f
        if (p.isHome) homeShots++ else awayShots++
        if (config.trainingDrill == TrainingDrill.SHOOTING_CHALLENGE ||
            config.trainingDrill == TrainingDrill.PENALTY_TRAINING ||
            config.trainingDrill == TrainingDrill.FREE_KICK_TRAINING
        ) {
            drillAttempts++
        }
        audioEngine.playKick(powerful = true)
    }

    private fun executeSkillMove(p: PlayerSim) {
        val fx = sin(p.facing.toDouble()).toFloat()
        val fz = cos(p.facing.toDouble()).toFloat()
        p.vx += fx * 6.5f
        p.vz += fz * 6.5f
        p.stamina = (p.stamina - 0.08f).coerceAtLeast(0f)
        p.animState = AnimState.DRIBBLE
        p.actionTimer = 0.3f
    }

    private fun executeTackle(p: PlayerSim, sliding: Boolean) {
        if (p.actionTimer > 0f) return
        val fx = sin(p.facing.toDouble()).toFloat()
        val fz = cos(p.facing.toDouble()).toFloat()
        p.vx += fx * (if (sliding) 9.5f else 4.5f)
        p.vz += fz * (if (sliding) 9.5f else 4.5f)
        p.animState = if (sliding) AnimState.SLIDE_TACKLE else AnimState.STAND_TACKLE
        p.actionTimer = if (sliding) 0.65f else 0.35f

        val carrierIdx = ball.ownerIndex
        if (carrierIdx >= 0 && players[carrierIdx].isHome != p.isHome) {
            val target = players[carrierIdx]
            val d = Math3D.dist2D(p.x, p.z, target.x, target.z)
            if (d < (if (sliding) 2.2f else 1.55f)) {
                // Check foul if sliding from behind!
                val foulChance = if (sliding && Random.nextFloat() < 0.24f) true else false
                if (foulChance && config.mode != GameMode.TRAINING) {
                    handleFoul(offender = p, victim = target)
                } else {
                    ball.ownerIndex = p.index
                    ball.pickupLockTimer = 0.25f
                    target.freezeTimer = 0.55f
                    audioEngine.playKick(false)
                }
            }
        }
    }

    private fun handleFoul(offender: PlayerSim, victim: PlayerSim) {
        offender.yellowCards++
        val inBox = (victim.isHome && victim.x < -36f && abs(victim.z) < 20.16f) ||
                (!victim.isHome && victim.x > 36f && abs(victim.z) < 20.16f)
        audioEngine.playWhistle(false)

        if (offender.yellowCards >= 2) {
            offender.redCard = true
            postBanner("RED CARD!", "${offender.attr.name} sent off!", victim.isHome, 3.0f)
            lastEventCode = "RED_CARD"
        } else {
            postBanner(
                if (inBox) "PENALTY + YELLOW CARD!" else "FOUL + YELLOW CARD",
                "${offender.attr.name} booked",
                victim.isHome,
                2.8f
            )
            lastEventCode = if (inBox) "PENALTY" else "YELLOW_CARD"
        }

        ball.ownerIndex = victim.index
        ball.vx = 0f; ball.vy = 0f; ball.vz = 0f
        if (inBox) {
            ball.x = if (victim.isHome) -41.5f else 41.5f
            ball.z = 0f
            victim.x = ball.x + (if (victim.isHome) 1.5f else -1.5f)
            victim.z = 0f
            setPieceType = SetPieceType.PENALTY
        } else {
            ball.x = victim.x; ball.z = victim.z
            setPieceType = SetPieceType.FREE_KICK
        }
        phase = MatchPhase.SET_PIECE
        setPieceHome = victim.isHome
        setPieceTimer = 1.8f
    }

    private fun resolvePlayerCollisions() {
        for (i in players.indices) {
            val a = players[i]
            if (a.redCard) continue
            for (j in i + 1 until players.size) {
                val b = players[j]
                if (b.redCard) continue
                val dx = b.x - a.x
                val dz = b.z - a.z
                val d = sqrt(dx * dx + dz * dz)
                val minDist = 0.92f
                if (d in 0.001f..minDist) {
                    val push = (minDist - d) * 0.5f
                    val nx = dx / d
                    val nz = dz / d
                    a.x -= nx * push; a.z -= nz * push
                    b.x += nx * push; b.z += nz * push
                }
            }
        }
    }

    private fun stepBallPhysics(dt: Float) {
        if (ball.pickupLockTimer > 0f) ball.pickupLockTimer -= dt

        val ownerIdx = ball.ownerIndex
        if (ownerIdx >= 0) {
            val owner = players[ownerIdx]
            if (owner.isHome) homePossessionTicks++ else awayPossessionTicks++
            val fx = sin(owner.facing.toDouble()).toFloat()
            val fz = cos(owner.facing.toDouble()).toFloat()
            ball.x = owner.x + fx * 0.72f
            ball.z = owner.z + fz * 0.72f
            ball.y = BALL_RADIUS
            ball.vx = owner.vx
            ball.vz = owner.vz
            ball.vy = 0f
            ball.rotX += owner.vz * dt * 2.5f
            ball.rotZ -= owner.vx * dt * 2.5f
            return
        }

        // Free ball physics + Magnus curve effect!
        val magnusX = -ball.spinY * ball.vz * 0.055f
        val magnusZ = ball.spinY * ball.vx * 0.055f
        ball.vx += magnusX * dt
        ball.vz += magnusZ * dt
        ball.vy -= GRAVITY * dt

        ball.x += ball.vx * dt
        ball.y += ball.vy * dt
        ball.z += ball.vz * dt

        // Spin rotation visual
        ball.rotX += ball.vz * dt * 3.0f
        ball.rotZ -= ball.vx * dt * 3.0f
        ball.spinY *= 0.985f

        // Ground bounce & turf rolling friction
        if (ball.y <= BALL_RADIUS) {
            ball.y = BALL_RADIUS
            if (ball.vy < -2.2f) {
                ball.vy = -ball.vy * 0.58f
                audioEngine.playBounce()
            } else {
                ball.vy = 0f
            }
            val friction = 1f - 1.35f * dt
            ball.vx *= friction
            ball.vz *= friction
        } else {
            // Air drag
            ball.vx *= (1f - 0.18f * dt)
            ball.vz *= (1f - 0.18f * dt)
        }

        // Check player ball pickup / GK catch
        if (ball.pickupLockTimer <= 0f) {
            for (p in players) {
                if (p.redCard || p.freezeTimer > 0f) continue
                val reach = if (p.attr.position == Position.GK) 1.35f else 0.98f
                val maxH = if (p.attr.position == Position.GK) 2.2f else 1.25f
                if (ball.y <= maxH && Math3D.dist2D(p.x, p.z, ball.x, ball.z) < reach) {
                    if (p.attr.position == Position.GK && sqrt(ball.vx * ball.vx + ball.vz * ball.vz) > 10f) {
                        p.animState = AnimState.GK_CATCH
                        p.actionTimer = 0.65f
                    }
                    ball.ownerIndex = p.index
                    ball.lastTouchIndex = p.index
                    ball.lastTouchHome = p.isHome
                    return
                }
            }
        }

        // Check Goalposts & Crossbar collisions!
        checkGoalpostCollisions()

        // Check Goal Scored!
        if (abs(ball.x) > PITCH_HALF_LEN + BALL_RADIUS && abs(ball.z) < GOAL_HALF_WID && ball.y < GOAL_HEIGHT) {
            onGoalScored(homeScored = ball.x > 0f)
            return
        }

        // Check Out of Bounds (Touchline Throw-in / Goal-line Corner or Goal Kick)
        if (phase == MatchPhase.LIVE) {
            if (abs(ball.z) > PITCH_HALF_WID + BALL_RADIUS) {
                triggerThrowIn()
            } else if (abs(ball.x) > PITCH_HALF_LEN + BALL_RADIUS) {
                triggerCornerOrGoalKick()
            }
        }
    }

    private fun checkGoalpostCollisions() {
        val goalXs = floatArrayOf(-PITCH_HALF_LEN, PITCH_HALF_LEN)
        val postZs = floatArrayOf(-GOAL_HALF_WID, GOAL_HALF_WID)
        for (gx in goalXs) {
            for (pz in postZs) {
                if (ball.y <= GOAL_HEIGHT + BALL_RADIUS && Math3D.dist2D(ball.x, ball.z, gx, pz) < BALL_RADIUS + 0.12f) {
                    ball.vx = -ball.vx * 0.72f
                    ball.vz = -ball.vz * 0.72f
                    ball.x = gx + (if (gx < 0) 0.4f else -0.4f)
                    audioEngine.playPostClang()
                    audioEngine.playCrowdGasp()
                }
            }
            // Crossbar
            if (abs(ball.x - gx) < BALL_RADIUS + 0.12f && abs(ball.y - GOAL_HEIGHT) < BALL_RADIUS + 0.12f && abs(ball.z) < GOAL_HALF_WID) {
                ball.vx = -ball.vx * 0.7f
                ball.vy = -abs(ball.vy) * 0.6f
                audioEngine.playPostClang()
                audioEngine.playCrowdGasp()
            }
        }
    }

    private fun onGoalScored(homeScored: Boolean) {
        if (phase != MatchPhase.LIVE) return
        if (homeScored) {
            homeScore++
            netRippleRight = 1.0f
            lastEventCode = "GOAL_HOME"
        } else {
            awayScore++
            netRippleLeft = 1.0f
            lastEventCode = "GOAL_AWAY"
        }
        if (config.mode == GameMode.TRAINING) {
            if (config.trainingDrill == TrainingDrill.GOALKEEPER_TRAINING) {
                postBanner("CONCEDED!", "Saves: $drillScore / $drillAttempts", false, 1.8f)
            } else {
                drillScore++
                postBanner("GOAL!", "Drill Score: $drillScore / $drillAttempts", true, 2.0f)
            }
        } else {
            val scorer = players.getOrNull(ball.lastTouchIndex)?.attr?.name ?: "Striker"
            postBanner("GOAL!!", "$scorer scores for ${if (homeScored) homeTeam.name else awayTeam.name}", homeScored, 3.2f)
        }
        crowdExcitement = 1.0f
        audioEngine.playGoalCelebration()
        ball.vx *= 0.25f; ball.vz *= 0.25f; ball.vy = 0f
        phase = MatchPhase.GOAL_CELEBRATION
        celebrationTimer = 2.4f
    }

    private fun triggerThrowIn() {
        if (config.mode == GameMode.TRAINING) {
            setupTrainingDrill(config.trainingDrill)
            return
        }
        val homeGets = !ball.lastTouchHome
        val throwZ = if (ball.z > 0f) PITCH_HALF_WID - 0.5f else -PITCH_HALF_WID + 0.5f
        val throwX = Math3D.clamp(ball.x, -PITCH_HALF_LEN + 2f, PITCH_HALF_LEN - 2f)
        val takerIdx = findNearestTeammate(homeGets, -1)
        players[takerIdx].x = throwX
        players[takerIdx].z = throwZ
        ball.ownerIndex = takerIdx
        ball.vx = 0f; ball.vy = 0f; ball.vz = 0f
        phase = MatchPhase.SET_PIECE
        setPieceType = SetPieceType.THROW_IN
        setPieceHome = homeGets
        setPieceTimer = 1.1f
        audioEngine.playWhistle(false)
        postBanner("THROW IN", if (homeGets) homeTeam.shortName else awayTeam.shortName, homeGets, 1.5f)
        lastEventCode = "THROW_IN"
    }

    private fun triggerCornerOrGoalKick() {
        if (config.mode == GameMode.TRAINING) {
            setupTrainingDrill(config.trainingDrill)
            return
        }
        val offRight = ball.x > 0f
        val isCorner = (offRight && ball.lastTouchHome.not()) || (!offRight && ball.lastTouchHome)
        val homeGets = if (isCorner) !offRight else offRight
        if (isCorner) {
            val cx = if (offRight) PITCH_HALF_LEN - 0.6f else -PITCH_HALF_LEN + 0.6f
            val cz = if (ball.z >= 0f) PITCH_HALF_WID - 0.6f else -PITCH_HALF_WID + 0.6f
            val takerIdx = findNearestTeammate(homeGets, -1)
            players[takerIdx].x = cx; players[takerIdx].z = cz
            ball.ownerIndex = takerIdx
            ball.vx = 0f; ball.vy = 0f; ball.vz = 0f
            setPieceType = SetPieceType.CORNER_KICK
            postBanner("CORNER KICK", if (homeGets) homeTeam.shortName else awayTeam.shortName, homeGets, 1.8f)
            lastEventCode = "CORNER"
        } else {
            val gkIdx = if (homeGets) 0 else 11
            players[gkIdx].x = if (homeGets) -47f else 47f
            players[gkIdx].z = 0f
            ball.ownerIndex = gkIdx
            ball.vx = 0f; ball.vy = 0f; ball.vz = 0f
            setPieceType = SetPieceType.GOAL_KICK
            postBanner("GOAL KICK", if (homeGets) homeTeam.shortName else awayTeam.shortName, homeGets, 1.6f)
            lastEventCode = "GOAL_KICK"
        }
        phase = MatchPhase.SET_PIECE
        setPieceHome = homeGets
        setPieceTimer = 1.3f
        audioEngine.playWhistle(false)
    }

    private fun recordReplayFrame() {
        if (phase != MatchPhase.LIVE) return
        if (replayBuffer.size >= 150) replayBuffer.removeFirst()
        val xs = FloatArray(22) { players[it].x }
        val ys = FloatArray(22) { players[it].y }
        val zs = FloatArray(22) { players[it].z }
        val fs = FloatArray(22) { players[it].facing }
        val ans = IntArray(22) { players[it].animState.ordinal }
        replayBuffer.addLast(ReplayFrame(ball.x, ball.y, ball.z, xs, ys, zs, fs, ans))
    }

    fun getCurrentReplayFrame(): ReplayFrame? {
        if (phase != MatchPhase.GOAL_REPLAY || replayBuffer.isEmpty()) return null
        return replayBuffer.elementAtOrNull(replayIndex.coerceIn(0, replayBuffer.size - 1))
    }

    fun exportNetworkPositions(): List<Double> {
        val list = ArrayList<Double>(66)
        for (p in players) {
            list.add(p.x.toDouble())
            list.add(p.z.toDouble())
            list.add(p.facing.toDouble())
        }
        return list
    }

    fun applyNetworkState(room: MatchRoom) {
        if (config.mode != GameMode.ONLINE_GUEST) return
        homeScore = room.hostScore.toInt()
        awayScore = room.guestScore.toInt()
        half = room.matchHalf.toInt()
        realElapsedMatchSec = (room.matchSeconds / 60f) * totalHalfRealSec
        ball.x = Math3D.lerp(ball.x, room.ballX.toFloat(), 0.55f)
        ball.y = Math3D.lerp(ball.y, room.ballY.toFloat(), 0.55f)
        ball.z = Math3D.lerp(ball.z, room.ballZ.toFloat(), 0.55f)
        ball.vx = room.ballVx.toFloat()
        ball.vz = room.ballVz.toFloat()

        val pos = room.playerPositions
        for (i in players.indices) {
            val base = i * 3
            if (base + 2 < pos.size) {
                val tx = pos[base].toFloat()
                val tz = pos[base + 1].toFloat()
                val tf = pos[base + 2].toFloat()
                val moved = Math3D.dist2D(players[i].x, players[i].z, tx, tz)
                players[i].x = Math3D.lerp(players[i].x, tx, 0.55f)
                players[i].z = Math3D.lerp(players[i].z, tz, 0.55f)
                players[i].facing = Math3D.lerpAngle(players[i].facing, tf, 0.55f)
                players[i].animState = if (moved > 0.08f) AnimState.RUN else AnimState.IDLE
                players[i].animPhase += if (moved > 0.08f) 0.35f else 0.05f
            }
        }
        if (room.status == "finished") {
            phase = MatchPhase.FULL_TIME
        }
    }

    fun buildHudState(): HudMatchState {
        val totalMatchMinFloat = (realElapsedMatchSec / totalHalfRealSec) * 45f
        val totalSecInt = (totalMatchMinFloat * 60f).toInt().coerceAtLeast(0)
        val mm = (totalSecInt / 60).coerceIn(0, 120)
        val ss = totalSecInt % 60
        val totalTicks = (homePossessionTicks + awayPossessionTicks).coerceAtLeast(1)
        val homePoss = ((homePossessionTicks * 100f) / totalTicks).toInt().coerceIn(20, 80)

        return HudMatchState(
            homeScore = homeScore,
            awayScore = awayScore,
            matchMinute = mm,
            matchSecond = ss,
            half = half,
            phase = phase,
            p1Stamina = players[p1ControlledIdx].stamina,
            p2Stamina = players[p2ControlledIdx].stamina,
            p1PlayerName = players[p1ControlledIdx].attr.name,
            p2PlayerName = players[p2ControlledIdx].attr.name,
            homeYellowCards = players.take(11).sumOf { it.yellowCards },
            awayYellowCards = players.drop(11).sumOf { it.yellowCards },
            homeRedCards = players.take(11).count { it.redCard },
            awayRedCards = players.drop(11).count { it.redCard },
            homeShots = homeShots,
            awayShots = awayShots,
            homePossessionPct = homePoss,
            eventBanner = lastEventBanner,
            drillScore = drillScore,
            drillAttempts = drillAttempts,
            shootoutHomeScore = shootoutHomeScore,
            shootoutAwayScore = shootoutAwayScore,
            crowdExcitement = crowdExcitement,
            netRippleLeft = netRippleLeft,
            netRippleRight = netRippleRight
        )
    }

    fun currentMatchSecondsTotal(): Int {
        val totalMatchMinFloat = (realElapsedMatchSec / totalHalfRealSec) * 45f
        return (totalMatchMinFloat * 60f).toInt().coerceIn(0, 9000)
    }
}
