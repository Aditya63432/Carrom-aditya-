package com.aditya.carromlegends.catalog

/** How rare an item is. Rarer items unlock at higher levels and cost more. */
enum class Rarity(val label: String, val argb: Long) {
    COMMON("Common", 0xFF9FB1C9),
    RARE("Rare", 0xFF4DA3FF),
    EPIC("Epic", 0xFFB66BFF),
    LEGENDARY("Legendary", 0xFFFFC23C),
    MYTHIC("Mythic", 0xFFFF5C8A),
}

enum class StrikerPattern { PLAIN, RINGS, SPOKES, STAR, DIAMOND, FLAME, SNOW, BOLT, SWIRL, SCALES }

/** Purely visual extras. They never change how the striker moves. */
enum class StrikerEffect { NONE, GLOW, TRAIL, SPARKS, FLAMES }

/**
 * A striker design. [power] and [precision] have a very small effect in casual play against the computer
 * (see [StrikerStats]); [speed] and [control] only change how it looks and feels (animation speed, trail length).
 * Ranked and online play will ignore all four and use the standard striker, so skill decides those matches.
 */
data class StrikerDef(
    val id: String,
    val name: String,
    val rarity: Rarity,
    val unlockLevel: Int,
    val price: Long,
    val c1: Long,
    val c2: Long,
    val c3: Long,
    val pattern: StrikerPattern,
    val effect: StrikerEffect,
    val speed: Int,
    val power: Int,
    val control: Int,
    val precision: Int,
)

enum class BoardDeco { SKYLINE, MANDALA, NONE, STARS, EMBERS, FROST, NEON, DIAMONDS, FILIGREE, MARBLE }

/** A board look. Every board has identical physics. */
data class BoardDef(
    val id: String,
    val name: String,
    val rarity: Rarity,
    val unlockLevel: Int,
    val price: Long,
    val surfaceA: Long,
    val surfaceB: Long,
    val grain: Long,
    val lines: Long,
    val frame: Long,
    val trim1: Long,
    val trim2: Long,
    val pocketRing: Long,
    val bgTop: Long,
    val bgMid: Long,
    val bgBottom: Long,
    val deco: BoardDeco,
)

/** The standard small effect of striker stats in casual matches. Kept tiny on purpose: a few percent at most. */
object StrikerStats {
    /** Each point of power above or below 5 changes the shot speed by this fraction. 10 power = +3%. */
    const val POWER_STEP = 0.006
    fun shotSpeedMultiplier(def: StrikerDef): Double = 1.0 + (def.power - 5) * POWER_STEP
    /** Precision lengthens the part of the aim guide after the first bounce. It does not change the physics. */
    fun guideBounceLength(def: StrikerDef): Double = 6.0 + def.precision * 2.0
}

/** Coin (puck) look: colours for the white and black sets. Purely visual. Priced in coins, or in gems when [gemPrice] > 0. */
data class PuckDef(
    val id: String, val name: String, val rarity: Rarity, val unlockLevel: Int, val price: Long, val gemPrice: Long,
    val whiteHi: Long, val whiteLo: Long, val whiteEdge: Long, val blackHi: Long, val blackLo: Long, val blackEdge: Long,
)

object Catalog {
    val pucks: List<PuckDef> = listOf(
        PuckDef("classic", "Classic", Rarity.COMMON, 1, 0, 0, 0xFFFFFFFF, 0xFFE2D8C4, 0xFFA89C84, 0xFF4A4642, 0xFF161412, 0xFF000000),
        PuckDef("marble", "Marble", Rarity.COMMON, 3, 400, 0, 0xFFF4F1EC, 0xFFC9C4BA, 0xFF8C867A, 0xFF3A3F4A, 0xFF12151C, 0xFF05070B),
        PuckDef("ice", "Frost", Rarity.RARE, 8, 900, 0, 0xFFF0FAFF, 0xFFB5DDF2, 0xFF5A9CC0, 0xFF3C6A8A, 0xFF10304A, 0xFF05182A),
        PuckDef("neon", "Neon", Rarity.RARE, 12, 1200, 0, 0xFFE6FFF9, 0xFF3FE0C5, 0xFF0F7A6B, 0xFFB45CFF, 0xFF4A1A8A, 0xFF1A0838),
        PuckDef("royal", "Royal", Rarity.EPIC, 20, 2500, 0, 0xFFFFF4C2, 0xFFE0B040, 0xFF8A5A06, 0xFF5A1A2E, 0xFF22070F, 0xFF0F0307),
        PuckDef("fire", "Ember", Rarity.EPIC, 30, 4000, 0, 0xFFFFE9B0, 0xFFFF9A3A, 0xFF9A3406, 0xFF7A2A1A, 0xFF2A0C06, 0xFF120401),
        PuckDef("galaxy", "Galaxy", Rarity.LEGENDARY, 15, 0, 40, 0xFFE6D9FF, 0xFF8A6AE8, 0xFF3A2290, 0xFF2A3A8A, 0xFF0A0F3A, 0xFF03051A),
        PuckDef("diamond", "Diamond", Rarity.MYTHIC, 25, 0, 90, 0xFFFFFFFF, 0xFF9FE8FF, 0xFF3E8FB8, 0xFF4A5A70, 0xFF141B2A, 0xFF070A12),
    )
    fun puck(id: String): PuckDef = pucks.firstOrNull { it.id == id } ?: pucks[0]
    fun findPuck(id: String): PuckDef? = pucks.firstOrNull { it.id == id }

    private fun s(
        id: String, name: String, r: Rarity, lvl: Int, price: Long, c1: Long, c2: Long, c3: Long,
        p: StrikerPattern, e: StrikerEffect, speed: Int, power: Int, control: Int, precision: Int,
    ) = StrikerDef(id, name, r, lvl, price, c1, c2, c3, p, e, speed, power, control, precision)

    val strikers: List<StrikerDef> = listOf(
        s("classic", "Classic Wooden", Rarity.COMMON, 1, 0, 0xFFE9C58B, 0xFFB5803F, 0xFF6B3E14, StrikerPattern.RINGS, StrikerEffect.NONE, 5, 5, 5, 5),
        s("silver", "Silver", Rarity.COMMON, 5, 300, 0xFFF2F4F8, 0xFFA9B2C0, 0xFF5B6574, StrikerPattern.RINGS, StrikerEffect.NONE, 5, 5, 6, 5),
        s("golden", "Golden", Rarity.RARE, 10, 800, 0xFFFFF0A8, 0xFFF0B429, 0xFF8A5A06, StrikerPattern.STAR, StrikerEffect.GLOW, 5, 6, 5, 5),
        s("ice", "Ice", Rarity.RARE, 12, 1000, 0xFFE4F7FF, 0xFF6FCBEF, 0xFF1D6E96, StrikerPattern.SNOW, StrikerEffect.GLOW, 5, 5, 6, 6),
        s("lightning", "Lightning", Rarity.RARE, 14, 1200, 0xFFFFF7B0, 0xFFFFD21F, 0xFF6B5A00, StrikerPattern.BOLT, StrikerEffect.SPARKS, 6, 5, 5, 5),
        s("neon", "Neon", Rarity.RARE, 16, 1500, 0xFFB6FFF2, 0xFF1FE0C0, 0xFF0A5E52, StrikerPattern.RINGS, StrikerEffect.TRAIL, 6, 5, 6, 5),
        s("shadow", "Shadow", Rarity.RARE, 18, 1800, 0xFF6D6A78, 0xFF2D2B38, 0xFF0B0A12, StrikerPattern.SPOKES, StrikerEffect.TRAIL, 6, 6, 5, 6),
        s("diamond", "Diamond", Rarity.EPIC, 20, 3000, 0xFFFFFFFF, 0xFF9FE8FF, 0xFF3E8FB8, StrikerPattern.DIAMOND, StrikerEffect.SPARKS, 6, 6, 6, 6),
        s("crystal", "Crystal", Rarity.EPIC, 22, 2800, 0xFFF3E1FF, 0xFFB18CFF, 0xFF5B34B8, StrikerPattern.DIAMOND, StrikerEffect.GLOW, 6, 6, 6, 6),
        s("galaxy", "Galaxy", Rarity.EPIC, 24, 3500, 0xFFC7A8FF, 0xFF5B2FBF, 0xFF1A0B4A, StrikerPattern.SWIRL, StrikerEffect.TRAIL, 6, 6, 7, 6),
        s("royal", "Royal", Rarity.EPIC, 26, 4000, 0xFFFFE9A0, 0xFFC0392B, 0xFF5A0F18, StrikerPattern.STAR, StrikerEffect.GLOW, 7, 6, 6, 7),
        s("thunder", "Thunder", Rarity.EPIC, 28, 4500, 0xFFD8E4FF, 0xFF4A6BFF, 0xFF0F1D6B, StrikerPattern.BOLT, StrikerEffect.SPARKS, 7, 7, 6, 6),
        s("fire", "Fire", Rarity.EPIC, 30, 5000, 0xFFFFE08A, 0xFFFF6A1A, 0xFF7A1A06, StrikerPattern.FLAME, StrikerEffect.FLAMES, 7, 7, 6, 6),
        s("dragon", "Dragon", Rarity.LEGENDARY, 32, 7000, 0xFFA8F0A0, 0xFF22A04A, 0xFF0B4A1F, StrikerPattern.SCALES, StrikerEffect.FLAMES, 7, 7, 7, 7),
        s("phantom", "Phantom", Rarity.LEGENDARY, 34, 8000, 0xFFEAE6FF, 0xFF8F86C9, 0xFF2B2558, StrikerPattern.SWIRL, StrikerEffect.TRAIL, 8, 7, 7, 7),
        s("cyber", "Cyber", Rarity.LEGENDARY, 36, 8500, 0xFF9AF6FF, 0xFF0E8FB5, 0xFF04304A, StrikerPattern.SPOKES, StrikerEffect.SPARKS, 8, 7, 7, 8),
        s("legendary", "Legendary", Rarity.LEGENDARY, 40, 10000, 0xFFFFF4C2, 0xFFFFB400, 0xFF7A3F00, StrikerPattern.STAR, StrikerEffect.SPARKS, 8, 8, 8, 7),
        s("inferno", "Inferno", Rarity.MYTHIC, 44, 15000, 0xFFFFF1B0, 0xFFFF3D0A, 0xFF4A0600, StrikerPattern.FLAME, StrikerEffect.FLAMES, 9, 8, 8, 8),
        s("mythic", "Mythic", Rarity.MYTHIC, 48, 20000, 0xFFFFD6F0, 0xFFFF4FA8, 0xFF4A0A3A, StrikerPattern.SWIRL, StrikerEffect.TRAIL, 9, 9, 9, 9),
        s("champion", "Champion", Rarity.MYTHIC, 50, 12000, 0xFFFFFBE0, 0xFFE8B923, 0xFF6B2A00, StrikerPattern.STAR, StrikerEffect.FLAMES, 10, 10, 10, 10),
    )

    private fun b(
        id: String, name: String, r: Rarity, lvl: Int, price: Long,
        sa: Long, sb: Long, grain: Long, lines: Long, frame: Long, t1: Long, t2: Long, pocket: Long,
        bt: Long, bm: Long, bb: Long, deco: BoardDeco,
    ) = BoardDef(id, name, r, lvl, price, sa, sb, grain, lines, frame, t1, t2, pocket, bt, bm, bb, deco)

    val boards: List<BoardDef> = listOf(
        b("wood", "Classic Wooden", Rarity.COMMON, 1, 0, 0xFFE1BC82, 0xFFB98A55, 0xFF7A4B2A, 0xFF7B2D1F, 0xFF4A2A12, 0xFFC98B3A, 0xFF7A4A12, 0xFF2A1608, 0xFF2B1A0E, 0xFF4A2D18, 0xFF24150A, BoardDeco.NONE),
        b("brown", "Premium Brown", Rarity.COMMON, 3, 400, 0xFFC99A66, 0xFF92643A, 0xFF5A3418, 0xFF4A1F12, 0xFF3A1D0C, 0xFFE0A64A, 0xFF8A5A1A, 0xFF1C0F05, 0xFF1F140C, 0xFF3B2514, 0xFF190E06, BoardDeco.NONE),
        b("neon", "Neon Purple", Rarity.RARE, 15, 1500, 0xFF2A1458, 0xFF120830, 0xFFB45CFF, 0xFFE06BFF, 0xFF16082E, 0xFFE06BFF, 0xFF8A2BE2, 0xFF07031A, 0xFF1A0838, 0xFF3A1280, 0xFF0A0420, BoardDeco.NEON),
        b("diamond", "Diamond Arena", Rarity.EPIC, 18, 3000, 0xFFEAF6FF, 0xFFB9D8EE, 0xFF8FB5D1, 0xFF3E7FA6, 0xFF2E4A66, 0xFFFFFFFF, 0xFF7FC4EA, 0xFF14263A, 0xFF10304A, 0xFF1F5A86, 0xFF0A1F33, BoardDeco.DIAMONDS),
        b("ice", "Ice Arena", Rarity.RARE, 22, 2500, 0xFFDDF4FF, 0xFFA6D8F2, 0xFF7FB8D8, 0xFF2F7FA8, 0xFF2A5A7A, 0xFFBFEFFF, 0xFF5AB5E0, 0xFF0F2A3C, 0xFF0F2F4A, 0xFF1D5A80, 0xFF0A1F30, BoardDeco.FROST),
        b("royal", "Royal Gold", Rarity.EPIC, 25, 4000, 0xFFF0D58A, 0xFFC9962E, 0xFF8A5A06, 0xFF7A2A10, 0xFF5A1018, 0xFFFFE08A, 0xFFB9761A, 0xFF2A0A0E, 0xFF3A0A1A, 0xFF6A1530, 0xFF2A0610, BoardDeco.FILIGREE),
        b("fire", "Fire Arena", Rarity.EPIC, 30, 5000, 0xFFFFC27A, 0xFFE0661A, 0xFF8A2A06, 0xFF6A1406, 0xFF4A1206, 0xFFFFB02E, 0xFFE0440A, 0xFF1F0804, 0xFF3A0E04, 0xFF7A2208, 0xFF220804, BoardDeco.EMBERS),
        b("mumbai", "Mumbai Arena", Rarity.LEGENDARY, 35, 7000, 0xFF3B4A7A, 0xFF1A2145, 0xFF8FA3D9, 0xFFFFD27A, 0xFF121830, 0xFFFFB347, 0xFFB5651D, 0xFF05070F, 0xFF1A2145, 0xFFE0703A, 0xFF0A0D1F, BoardDeco.SKYLINE),
        b("maharaja", "Maharaja Arena", Rarity.LEGENDARY, 40, 9000, 0xFF8A1E2B, 0xFF4A0A14, 0xFFFFC23C, 0xFFFFD866, 0xFF3A0610, 0xFFFFC23C, 0xFFB57A10, 0xFF1A0206, 0xFF3A0610, 0xFF7A1224, 0xFF1F0408, BoardDeco.MANDALA),
        b("champ", "Championship Arena", Rarity.MYTHIC, 45, 14000, 0xFFF4DE9C, 0xFFD6A93E, 0xFF8A6010, 0xFF1F5AA8, 0xFF1A2A5A, 0xFFFFD84A, 0xFFB98A10, 0xFF0A1230, 0xFF0F1A4A, 0xFF28409A, 0xFF08102E, BoardDeco.FILIGREE),
    )

    fun striker(id: String): StrikerDef = strikers.firstOrNull { it.id == id } ?: strikers[0]
    fun board(id: String): BoardDef = boards.firstOrNull { it.id == id } ?: boards[0]
    fun findStriker(id: String): StrikerDef? = strikers.firstOrNull { it.id == id }
    fun findBoard(id: String): BoardDef? = boards.firstOrNull { it.id == id }
}
