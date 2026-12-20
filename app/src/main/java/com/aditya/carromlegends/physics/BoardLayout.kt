package com.aditya.carromlegends.physics

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** The starting arrangement of the 19 coins: the queen in the middle, then an inner ring of 6 and an outer ring of 12. */
object BoardLayout {
    data class CoinSpec(val kind: BodyKind, val x: Double, val y: Double)

    fun initialCoins(config: PhysicsConfig): List<CoinSpec> {
        val d = 2 * config.coinRadius + config.layoutGap // distance between touching coin centres
        val out = ArrayList<CoinSpec>()
        out.add(CoinSpec(BodyKind.QUEEN, 0.0, 0.0))
        // Inner ring: 6 coins at distance d, colours alternate.
        for (i in 0 until 6) {
            val a = i * PI / 3
            out.add(CoinSpec(if (i % 2 == 0) BodyKind.WHITE else BodyKind.BLACK, d * cos(a), d * sin(a)))
        }
        // Outer ring: 12 positions every 30 degrees. Multiples of 60 degrees sit behind an inner coin (distance 2d),
        // the others sit in the gaps (distance d * sqrt(3)). Colours alternate around the ring.
        for (i in 0 until 12) {
            val a = i * PI / 6
            val dist = if (i % 2 == 0) 2 * d else d * sqrt(3.0)
            out.add(CoinSpec(if (i % 2 == 0) BodyKind.BLACK else BodyKind.WHITE, dist * cos(a), dist * sin(a)))
        }
        return out
    }

    /** Baseline y for the striker. [bottom] is the player who sits at the bottom of the screen. */
    fun baselineY(config: PhysicsConfig, bottom: Boolean): Double =
        (config.half - config.baselineInset) * if (bottom) -1.0 else 1.0
}
