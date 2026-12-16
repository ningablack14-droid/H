package com.example.data.model

object TeamDatabase {

    val stadiums: List<Stadium> = listOf(
        Stadium(
            id = "emerald_arena_night",
            name = "Emerald Crown Arena",
            city = "Madrid",
            style = "Modern European Bowl",
            capacity = 84000,
            lighting = LightingMode.NIGHT,
            grassPattern = GrassPattern.CLASSIC_STRIPES,
            crowdPrimaryArgb = 0xFF00E676,
            crowdSecondaryArgb = 0xFFFFFFFF
        ),
        Stadium(
            id = "sovereign_dome_day",
            name = "Sovereign Olympic Dome",
            city = "London",
            style = "Retractable Roof Arena",
            capacity = 76000,
            lighting = LightingMode.DAYLIGHT,
            grassPattern = GrassPattern.CHECKERED,
            crowdPrimaryArgb = 0xFFE53935,
            crowdSecondaryArgb = 0xFFFFFFFF
        ),
        Stadium(
            id = "bavaria_cathedral",
            name = "Bavaria Lumina Park",
            city = "Munich",
            style = "Illuminated Tiered Stadium",
            capacity = 75000,
            lighting = LightingMode.SUNSET,
            grassPattern = GrassPattern.CLASSIC_STRIPES,
            crowdPrimaryArgb = 0xFFD81B60,
            crowdSecondaryArgb = 0xFF1E88E5
        ),
        Stadium(
            id = "rio_carnival_bowl",
            name = "Maracana Star Bowl",
            city = "Rio de Janeiro",
            style = "Open-Air Grandstand",
            capacity = 78800,
            lighting = LightingMode.NIGHT,
            grassPattern = GrassPattern.CIRCULAR,
            crowdPrimaryArgb = 0xFFFFD600,
            crowdSecondaryArgb = 0xFF00C853
        ),
        Stadium(
            id = "nordic_rain_park",
            name = "Nordic Fortress Park",
            city = "Milan",
            style = "Classic European Concrete",
            capacity = 80000,
            lighting = LightingMode.NIGHT,
            grassPattern = GrassPattern.CHECKERED,
            crowdPrimaryArgb = 0xFF2979FF,
            crowdSecondaryArgb = 0xFF000000
        )
    )

    private fun buildSquad(
        prefix: String,
        baseRating: Int,
        starStriker: String,
        starWing: String,
        starMid: String,
        keeperName: String,
        bootColor: Long
    ): List<PlayerAttribute> {
        fun stat(delta: Int) = (baseRating + delta).coerceIn(60, 97)
        return listOf(
            PlayerAttribute("${prefix}_1", keeperName, 1, Position.GK, stat(-14), stat(-35), stat(-8), stat(-20), stat(4), stat(2), HairStyle.SHORT_FADE, 0xFFF1C27D, 0xFF3E2723, bootColor),
            PlayerAttribute("${prefix}_2", "$prefix Silva", 3, Position.LB, stat(2), stat(-14), stat(-2), stat(-3), stat(1), stat(-2), HairStyle.SPIKY, 0xFFE0AC69, 0xFF1B1B1B, bootColor),
            PlayerAttribute("${prefix}_3", "$prefix Dias", 4, Position.CB, stat(-5), stat(-24), stat(-5), stat(-10), stat(6), stat(6), HairStyle.SHORT_FADE, 0xFFC68642, 0xFF1B1B1B, bootColor),
            PlayerAttribute("${prefix}_4", "$prefix Bastoni", 5, Position.CB, stat(-6), stat(-22), stat(-3), stat(-9), stat(5), stat(5), HairStyle.LONG_FLOW, 0xFFF1C27D, 0xFF4E342E, bootColor),
            PlayerAttribute("${prefix}_5", "$prefix Hakimi", 2, Position.RB, stat(6), stat(-10), stat(-1), stat(0), stat(0), stat(-1), HairStyle.SHORT_FADE, 0xFFC68642, 0xFF1B1B1B, bootColor),
            PlayerAttribute("${prefix}_6", "$prefix Rodri", 6, Position.CDM, stat(-4), stat(-6), stat(5), stat(0), stat(4), stat(4), HairStyle.SHORT_FADE, 0xFFF1C27D, 0xFF2B2118, bootColor),
            PlayerAttribute("${prefix}_7", starMid, 8, Position.CM, stat(0), stat(-1), stat(7), stat(5), stat(-2), stat(-3), HairStyle.CURLY_AFRO, 0xFFE0AC69, 0xFF1A1A1A, bootColor),
            PlayerAttribute("${prefix}_8", "$prefix Jude", 10, Position.CAM, stat(3), stat(2), stat(5), stat(6), stat(-6), stat(1), HairStyle.SHORT_FADE, 0xFF8D5524, 0xFF111111, bootColor),
            PlayerAttribute("${prefix}_9", starWing, 7, Position.LW, stat(7), stat(4), stat(1), stat(8), stat(-22), stat(-5), HairStyle.SPIKY, 0xFF8D5524, 0xFF111111, bootColor),
            PlayerAttribute("${prefix}_10", starStriker, 9, Position.ST, stat(6), stat(8), stat(0), stat(5), stat(-25), stat(3), HairStyle.SHORT_FADE, 0xFFE0AC69, 0xFF2B2118, bootColor),
            PlayerAttribute("${prefix}_11", "$prefix Saka", 11, Position.RW, stat(5), stat(2), stat(3), stat(6), stat(-18), stat(-3), HairStyle.CURLY_AFRO, 0xFF6B3E26, 0xFF111111, bootColor)
        )
    }

    private val builtInTeams: List<Team> = listOf(
        Team(
            id = "madrid_royals",
            name = "Madrid Royals",
            shortName = "MDR",
            region = "Spain League",
            isNational = false,
            primaryColorArgb = 0xFFF5F7FA,
            secondaryColorArgb = 0xFFFFC107,
            accentColorArgb = 0xFF1E3A8A,
            awayPrimaryArgb = 0xFF141B2D,
            awaySecondaryArgb = 0xFFFFC107,
            formation = Formation.F_4_3_3,
            roster = buildSquad("Royals", 87, "K. Vance", "V. Junioris", "L. Modrican", "T. Courtois", 0xFFFFC107)
        ),
        Team(
            id = "catalonia_phoenix",
            name = "Catalonia Phoenix",
            shortName = "CAT",
            region = "Spain League",
            isNational = false,
            primaryColorArgb = 0xFF0B3B8C,
            secondaryColorArgb = 0xFFB71C1C,
            accentColorArgb = 0xFFFFD54F,
            awayPrimaryArgb = 0xFF1A1F2B,
            awaySecondaryArgb = 0xFF00E5FF,
            formation = Formation.F_4_3_3,
            roster = buildSquad("Phoenix", 86, "L. Messione", "L. Yamalix", "P. Pedrino", "M. Stegen", 0xFF00E5FF)
        ),
        Team(
            id = "manchester_blues",
            name = "Manchester Sky",
            shortName = "MNC",
            region = "England Premier",
            isNational = false,
            primaryColorArgb = 0xFF4FC3F7,
            secondaryColorArgb = 0xFFFFFFFF,
            accentColorArgb = 0xFF0D47A1,
            awayPrimaryArgb = 0xFF3E1126,
            awaySecondaryArgb = 0xFF4FC3F7,
            formation = Formation.F_4_2_3_1,
            roster = buildSquad("Sky", 87, "E. Haalvik", "P. Fodenix", "K. De Bruy", "E. Ederson", 0xFF00E676)
        ),
        Team(
            id = "london_cannons",
            name = "London Cannons",
            shortName = "LDN",
            region = "England Premier",
            isNational = false,
            primaryColorArgb = 0xFFD32F2F,
            secondaryColorArgb = 0xFFFFFFFF,
            accentColorArgb = 0xFF1C2541,
            awayPrimaryArgb = 0xFF101820,
            awaySecondaryArgb = 0xFFFFD600,
            formation = Formation.F_4_3_3,
            roster = buildSquad("Cannons", 85, "G. Jeson", "G. Martin", "M. Odegar", "D. Raya", 0xFFFF3D57)
        ),
        Team(
            id = "munich_titans",
            name = "Munich Titans",
            shortName = "MUN",
            region = "Germany League",
            isNational = false,
            primaryColorArgb = 0xFFC62828,
            secondaryColorArgb = 0xFF0D1B2A,
            accentColorArgb = 0xFFFFFFFF,
            awayPrimaryArgb = 0xFFF1F5F9,
            awaySecondaryArgb = 0xFFC62828,
            formation = Formation.F_4_2_3_1,
            roster = buildSquad("Titans", 86, "H. Kaner", "J. Musial", "J. Kimmich", "M. Neuer", 0xFFFFFFFF)
        ),
        Team(
            id = "paris_lumiere",
            name = "Paris Lumiere",
            shortName = "PAR",
            region = "France League",
            isNational = false,
            primaryColorArgb = 0xFF0F204B,
            secondaryColorArgb = 0xFFE53935,
            accentColorArgb = 0xFFFFFFFF,
            awayPrimaryArgb = 0xFFFFFFFF,
            awaySecondaryArgb = 0xFF0F204B,
            formation = Formation.F_4_3_3,
            roster = buildSquad("Paris", 85, "O. Dembele", "B. Barcola", "V. Vitinha", "G. Donnar", 0xFF00E5FF)
        ),
        Team(
            id = "milan_rossoneri",
            name = "Milan Flames",
            shortName = "MIL",
            region = "Italy Serie",
            isNational = false,
            primaryColorArgb = 0xFFB71C1C,
            secondaryColorArgb = 0xFF111111,
            accentColorArgb = 0xFFFFD54F,
            awayPrimaryArgb = 0xFFF8FAFC,
            awaySecondaryArgb = 0xFFB71C1C,
            formation = Formation.F_4_4_2,
            roster = buildSquad("Milan", 84, "R. Leao", "C. Pulisic", "T. Reijnd", "M. Maignan", 0xFFFF5252)
        ),
        Team(
            id = "rio_samba",
            name = "Rio Samba FC",
            shortName = "RIO",
            region = "South America",
            isNational = false,
            primaryColorArgb = 0xFF00A859,
            secondaryColorArgb = 0xFFFFD600,
            accentColorArgb = 0xFF002776,
            awayPrimaryArgb = 0xFF002776,
            awaySecondaryArgb = 0xFFFFD600,
            formation = Formation.F_4_3_3,
            roster = buildSquad("Samba", 83, "P. Henrique", "E. Estevao", "G. Gerson", "W. Rossi", 0xFFFFD600)
        ),
        // National Teams
        Team(
            id = "nat_argentina",
            name = "Argentina Stars",
            shortName = "ARG",
            region = "National Team",
            isNational = true,
            primaryColorArgb = 0xFF64B5F6,
            secondaryColorArgb = 0xFFFFFFFF,
            accentColorArgb = 0xFFFFD54F,
            awayPrimaryArgb = 0xFF0D1B4C,
            awaySecondaryArgb = 0xFF64B5F6,
            formation = Formation.F_4_3_3,
            roster = buildSquad("Albiceleste", 88, "L. Alvarez", "L. Messini", "E. Fernan", "E. Marti", 0xFFFFD54F)
        ),
        Team(
            id = "nat_portugal",
            name = "Portugal Navigators",
            shortName = "POR",
            region = "National Team",
            isNational = true,
            primaryColorArgb = 0xFFC62828,
            secondaryColorArgb = 0xFF1B5E20,
            accentColorArgb = 0xFFFFD54F,
            awayPrimaryArgb = 0xFFF5F5F5,
            awaySecondaryArgb = 0xFF1B5E20,
            formation = Formation.F_4_3_3,
            roster = buildSquad("Lusitano", 87, "C. Ronal", "R. Leaox", "B. Fernan", "D. Costa", 0xFF00E676)
        ),
        Team(
            id = "nat_brazil",
            name = "Brazil Selecao",
            shortName = "BRA",
            region = "National Team",
            isNational = true,
            primaryColorArgb = 0xFFFFD600,
            secondaryColorArgb = 0xFF009C3B,
            accentColorArgb = 0xFF002776,
            awayPrimaryArgb = 0xFF002776,
            awaySecondaryArgb = 0xFFFFD600,
            formation = Formation.F_4_3_3,
            roster = buildSquad("Selecao", 87, "R. Rodry", "V. Jinior", "B. Guimar", "A. Becker", 0xFFFFD600)
        ),
        Team(
            id = "nat_france",
            name = "France Tricolore",
            shortName = "FRA",
            region = "National Team",
            isNational = true,
            primaryColorArgb = 0xFF0D47A1,
            secondaryColorArgb = 0xFFFFFFFF,
            accentColorArgb = 0xFFD32F2F,
            awayPrimaryArgb = 0xFFF8FAFC,
            awaySecondaryArgb = 0xFF0D47A1,
            formation = Formation.F_4_2_3_1,
            roster = buildSquad("Bleus", 87, "K. Mbappex", "O. Dembo", "A. Griezm", "M. Maign", 0xFF00E5FF)
        )
    )

    private val customTeams = mutableListOf<Team>()

    val teams: List<Team>
        get() = builtInTeams + customTeams

    fun addCustomTeam(
        name: String,
        shortName: String,
        primaryColor: Long,
        secondaryColor: Long,
        formation: Formation
    ): Team {
        val id = "custom_${name.lowercase().replace(Regex("[^a-z0-9]"), "_")}_${customTeams.size + 1}"
        val team = Team(
            id = id,
            name = name.take(24),
            shortName = shortName.uppercase().take(3).padEnd(3, 'X'),
            region = "Custom Club",
            isNational = false,
            primaryColorArgb = primaryColor,
            secondaryColorArgb = secondaryColor,
            accentColorArgb = 0xFFFFC107,
            awayPrimaryArgb = 0xFF1A2233,
            awaySecondaryArgb = primaryColor,
            formation = formation,
            roster = buildSquad(shortName.uppercase().take(3), 82, "$shortName Striker", "$shortName Wing", "$shortName Playmaker", "$shortName Keeper", primaryColor)
        )
        customTeams.add(team)
        return team
    }

    fun getTeam(id: String): Team = teams.firstOrNull { it.id == id } ?: builtInTeams.first()

    fun getStadium(id: String): Stadium = stadiums.firstOrNull { it.id == id } ?: stadiums.first()
}
