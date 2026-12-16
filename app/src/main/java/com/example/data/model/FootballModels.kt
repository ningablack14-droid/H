package com.example.data.model

enum class Position(val code: String) {
    GK("GK"),
    LB("LB"),
    CB("CB"),
    RB("RB"),
    CDM("CDM"),
    CM("CM"),
    CAM("CAM"),
    LW("LW"),
    ST("ST"),
    RW("RW")
}

enum class HairStyle {
    SHORT_FADE,
    CURLY_AFRO,
    SPIKY,
    LONG_FLOW
}

enum class Formation(val label: String) {
    F_4_3_3("4-3-3"),
    F_4_4_2("4-4-2"),
    F_4_2_3_1("4-2-3-1"),
    F_3_5_2("3-5-2")
}

data class PlayerAttribute(
    val id: String,
    val name: String,
    val number: Int,
    val position: Position,
    val speed: Int,
    val shooting: Int,
    val passing: Int,
    val dribbling: Int,
    val defense: Int,
    val physical: Int,
    val hairStyle: HairStyle = HairStyle.SHORT_FADE,
    val skinColorArgb: Long = 0xFFE0AC69,
    val hairColorArgb: Long = 0xFF1F1B18,
    val bootColorArgb: Long = 0xFF00E676
) {
    val overall: Int
        get() = when (position) {
            Position.GK -> (defense * 3 + physical * 2 + passing) / 6
            Position.LB, Position.CB, Position.RB -> (defense * 3 + physical * 2 + speed + passing) / 7
            Position.CDM, Position.CM, Position.CAM -> (passing * 3 + dribbling * 2 + speed + defense) / 7
            Position.LW, Position.ST, Position.RW -> (shooting * 3 + speed * 2 + dribbling * 2 + physical) / 8
        }
}

data class Team(
    val id: String,
    val name: String,
    val shortName: String,
    val region: String,
    val isNational: Boolean,
    val primaryColorArgb: Long,
    val secondaryColorArgb: Long,
    val accentColorArgb: Long,
    val awayPrimaryArgb: Long,
    val awaySecondaryArgb: Long,
    val formation: Formation,
    val roster: List<PlayerAttribute>
) {
    val attackRating: Int
        get() = roster.filter { it.position in listOf(Position.LW, Position.ST, Position.RW, Position.CAM) }
            .map { it.overall }.average().toInt().coerceIn(50, 99)

    val midfieldRating: Int
        get() = roster.filter { it.position in listOf(Position.CDM, Position.CM, Position.CAM) }
            .map { it.overall }.average().toInt().coerceIn(50, 99)

    val defenseRating: Int
        get() = roster.filter { it.position in listOf(Position.GK, Position.LB, Position.CB, Position.RB) }
            .map { it.overall }.average().toInt().coerceIn(50, 99)

    val overallRating: Int
        get() = (attackRating + midfieldRating + defenseRating) / 3
}

enum class LightingMode(val label: String) {
    DAYLIGHT("Daylight"),
    SUNSET("Sunset"),
    NIGHT("Floodlit Night")
}

enum class GrassPattern(val label: String) {
    CLASSIC_STRIPES("Classic Stripes"),
    CHECKERED("Checkered Turf"),
    CIRCULAR("Royal Rings")
}

enum class WeatherMode(val label: String) {
    CLEAR("Clear"),
    RAIN("Heavy Rain"),
    NIGHT_MIST("Stadium Mist")
}

data class Stadium(
    val id: String,
    val name: String,
    val city: String,
    val style: String,
    val capacity: Int,
    val lighting: LightingMode,
    val grassPattern: GrassPattern,
    val crowdPrimaryArgb: Long,
    val crowdSecondaryArgb: Long
)

enum class GraphicsQuality(val label: String, val renderScale: Float, val crowdDensity: Int) {
    LOW("Low", 0.55f, 1),
    MEDIUM("Medium", 0.72f, 2),
    HIGH("High", 0.88f, 3),
    ULTRA("Ultra", 1.0f, 4),
    ULTRA_4K("4K Ultra", 1.0f, 5)
}

enum class CameraMode(val label: String) {
    BROADCAST("Broadcast"),
    WIDE("Wide Tactical"),
    DYNAMIC("Dynamic TV"),
    PLAYER_FOLLOW("Pro Follow"),
    GOAL_REPLAY("Goal Replay"),
    CELEBRATION("Celebration")
}

enum class Difficulty(val label: String, val aiReactionFactor: Float, val aiAccuracy: Float) {
    EASY("Easy", 0.58f, 0.62f),
    PROFESSIONAL("Professional", 0.84f, 0.84f),
    LEGENDARY("Legendary", 1.05f, 0.98f)
}

enum class GameMode {
    SINGLE_PLAYER,
    LOCAL_2P,
    ONLINE_HOST,
    ONLINE_GUEST,
    CAREER,
    TRAINING
}

enum class TrainingDrill(val title: String, val subtitle: String) {
    FREE_PRACTICE("Free Practice", "Open pitch 11vGK dribbling, passing, and finishing"),
    PENALTY_TRAINING("Penalty Shootout", "1v1 spot kicks against the diving keeper"),
    FREE_KICK_TRAINING("Free-Kick Wall", "Bend shots over the 4-man defensive wall"),
    SHOOTING_CHALLENGE("Shooting Targets", "Beat the keeper under time pressure"),
    PASSING_EXERCISE("Tiki-Taka Passing", "Chain crisp passes between teammates"),
    GOALKEEPER_TRAINING("Goalkeeper Saves", "Control the keeper directly and dive to save shots")
}

data class GameSettings(
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val targetFps: Int = 60,
    val cameraMode: CameraMode = CameraMode.BROADCAST,
    val weatherMode: WeatherMode = WeatherMode.CLEAR,
    val matchDurationMinutes: Int = 4, // Real minutes for full 90' match
    val audioEnabled: Boolean = true,
    val sfxVolume: Float = 0.9f,
    val crowdVolume: Float = 0.75f,
    val musicVolume: Float = 0.5f,
    val controlSizeScale: Float = 1.0f,
    val controlTransparency: Float = 0.85f,
    val controlEdgePadding: Float = 1.0f
)

data class MatchConfig(
    val mode: GameMode = GameMode.SINGLE_PLAYER,
    val homeTeamId: String = "madrid_royals",
    val awayTeamId: String = "catalonia_phoenix",
    val stadiumId: String = "emerald_arena_night",
    val difficulty: Difficulty = Difficulty.PROFESSIONAL,
    val weather: WeatherMode = WeatherMode.CLEAR,
    val trainingDrill: TrainingDrill = TrainingDrill.FREE_PRACTICE,
    val onlineRoomCode: String = "",
    val careerTier: Int = 1,
    val extraTimeEnabled: Boolean = true
)
