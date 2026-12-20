package com.aditya.carromlegends.physics

/**
 * Every number that decides how the game feels lives here, so balancing never touches core code.
 * Units: centimetres, seconds, grams. The board is a square centred on (0, 0), +y pointing up the screen.
 *
 * The default sizes follow a standard 74 cm playing surface with a 3.18 cm coin and a 4.13 cm striker.
 * Friction and bounce values are a first estimate and must be tuned by playing on a phone.
 */
data class PhysicsConfig(
    // ----- board and bodies -----
    val boardSize: Double = 74.0,
    val coinRadius: Double = 1.59,
    val strikerRadius: Double = 2.065,
    val coinMass: Double = 5.0,
    val queenMass: Double = 5.0,
    val strikerMass: Double = 15.0,

    // ----- pockets -----
    /** Distance from the board edge to the pocket centre. */
    val pocketInset: Double = 1.6,
    /** A body falls in when its centre comes this close to a pocket centre. */
    val pocketCaptureRadius: Double = 2.6,

    // ----- collisions -----
    val coinRestitution: Double = 0.88,
    val strikerRestitution: Double = 0.85,
    val wallRestitution: Double = 0.72,

    // ----- friction -----
    /** Constant (Coulomb) slow-down in cm/s^2, from the powdered board surface. */
    val slidingDecel: Double = 85.0,
    /** Speed-proportional drag in 1/s. Makes fast coins lose speed quicker than slow ones. */
    val viscousDamping: Double = 0.45,
    /** Below this speed (cm/s) a body stops completely, so nothing creeps forever. */
    val stopSpeed: Double = 0.8,

    // ----- shooting -----
    val maxShotSpeed: Double = 260.0,
    /** Hard cap for any body after a collision, so one bad impulse can never fire a coin through a wall. */
    val maxBodySpeed: Double = 340.0,
    val minShotPower: Double = 0.06,

    // ----- stepping -----
    val fixedStep: Double = 1.0 / 240.0,
    /** A body may move at most this fraction of the smallest radius per sub-step, which prevents tunnelling. */
    val maxMoveFraction: Double = 0.45,
    val maxSubSteps: Int = 24,
    val solverIterations: Int = 4,
    /** If a shot has not settled after this many seconds, everything is stopped. Safety net against endless motion. */
    val maxShotSeconds: Double = 25.0,
    /** Impact speed (cm/s) below which a collision does not produce a sound/effect event. */
    val minEventSpeed: Double = 6.0,

    // ----- layout -----
    /** Distance from the board edge to the baseline the striker slides on. */
    val baselineInset: Double = 9.5,
    /** The striker centre may move this far left and right of the board centre. */
    val baselineHalfLength: Double = 21.0,
    val centreCircleRadius: Double = 8.5,
    /** Tiny gap between coins at the start so nothing begins in contact. */
    val layoutGap: Double = 0.02,
) {
    val half: Double get() = boardSize / 2.0
    val pocketCentre: Double get() = half - pocketInset
}
