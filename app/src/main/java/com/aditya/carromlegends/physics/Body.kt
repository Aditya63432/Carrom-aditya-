package com.aditya.carromlegends.physics

enum class BodyKind { WHITE, BLACK, QUEEN, STRIKER }

/** One round object on the board. Position and velocity are mutable: only [PhysicsWorld] changes them. */
class Body(
    val id: Int,
    val kind: BodyKind,
    val radius: Double,
    val mass: Double,
    var x: Double,
    var y: Double,
) {
    var vx: Double = 0.0
    var vy: Double = 0.0

    /** False once the body has fallen into a pocket. */
    var active: Boolean = true

    val speed: Double get() = Math.hypot(vx, vy)
}

/** Things that happened during a step. The game and the sound/effects layers read these. */
sealed class PhysicsEvent {
    data class BodyHit(val a: BodyKind, val b: BodyKind, val impactSpeed: Double) : PhysicsEvent()
    data class WallHit(val kind: BodyKind, val impactSpeed: Double) : PhysicsEvent()
    data class Pocketed(val body: Body, val pocket: Int) : PhysicsEvent()
}
