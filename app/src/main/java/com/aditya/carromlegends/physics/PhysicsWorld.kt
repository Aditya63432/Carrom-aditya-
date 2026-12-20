package com.aditya.carromlegends.physics

import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The carrom physics simulation: round bodies on a square board with four corner pockets.
 *
 * How one sub-step works:
 *  1. Friction: constant slow-down plus drag, and a full stop below a small speed.
 *  2. Move every body.
 *  3. Walls: push the body back inside and reflect the speed component with wall restitution.
 *  4. Body-body collisions: impulse along the contact line (restitution, mass aware) plus a position
 *     correction so bodies never stay overlapped. Repeated a few times so stacks of coins resolve.
 *  5. Pockets: a body whose centre is inside a pocket's capture circle is removed.
 *
 * Tunnelling is avoided by splitting each fixed step into smaller sub-steps so no body moves more than a
 * fraction of its radius at once. The result depends only on the starting state, so it is deterministic.
 */
class PhysicsWorld(val config: PhysicsConfig = PhysicsConfig()) {
    val bodies = ArrayList<Body>()
    private val events = ArrayList<PhysicsEvent>()
    private var nextId = 0

    /** Pocket centres in the order bottom-left, bottom-right, top-left, top-right. */
    val pockets: List<Pair<Double, Double>> = run {
        val c = config.pocketCentre
        listOf(-c to -c, c to -c, -c to c, c to c)
    }

    fun addBody(kind: BodyKind, x: Double, y: Double): Body {
        val (r, m) = when (kind) {
            BodyKind.STRIKER -> config.strikerRadius to config.strikerMass
            BodyKind.QUEEN -> config.coinRadius to config.queenMass
            else -> config.coinRadius to config.coinMass
        }
        val b = Body(nextId++, kind, r, m, x, y)
        bodies.add(b)
        return b
    }

    /** An independent copy of this world's current state. The AI uses it to try shots without touching the real game. */
    fun copyOf(): PhysicsWorld {
        val w = PhysicsWorld(config)
        for (b in bodies) {
            if (!b.active) continue
            val c = w.addBody(b.kind, b.x, b.y)
            c.vx = b.vx
            c.vy = b.vy
        }
        return w
    }

    fun remove(body: Body) {
        bodies.remove(body)
    }

    fun clear() {
        bodies.clear()
        events.clear()
    }

    /** Returns and clears the events collected since the last call. */
    fun drainEvents(): List<PhysicsEvent> {
        if (events.isEmpty()) return emptyList()
        val out = ArrayList(events)
        events.clear()
        return out
    }

    fun isSettled(): Boolean = bodies.none { it.active && (it.vx != 0.0 || it.vy != 0.0) }

    fun stopAll() {
        for (b in bodies) {
            b.vx = 0.0
            b.vy = 0.0
        }
    }

    /** Advance the world by exactly [dt] seconds (normally [PhysicsConfig.fixedStep]). */
    fun step(dt: Double = config.fixedStep) {
        var fastest = 0.0
        var smallest = Double.MAX_VALUE
        for (b in bodies) {
            if (!b.active) continue
            fastest = max(fastest, b.speed)
            smallest = min(smallest, b.radius)
        }
        if (fastest == 0.0) return
        val subs = min(
            config.maxSubSteps,
            max(1, ceil(fastest * dt / (smallest * config.maxMoveFraction)).toInt()),
        )
        val h = dt / subs
        repeat(subs) { subStep(h) }
    }

    private fun subStep(h: Double) {
        applyFriction(h)
        for (b in bodies) {
            if (!b.active) continue
            b.x += b.vx * h
            b.y += b.vy * h
        }
        for (b in bodies) if (b.active) bounceOffWalls(b)
        repeat(config.solverIterations) { resolveCollisions(it == 0) }
        for (b in bodies) if (b.active) bounceOffWalls(b)
        checkPockets()
    }

    private fun applyFriction(h: Double) {
        val drag = exp(-config.viscousDamping * h)
        for (b in bodies) {
            if (!b.active) continue
            val s = b.speed
            if (s == 0.0) continue
            var ns = (s - config.slidingDecel * h) * drag
            if (ns < config.stopSpeed) ns = 0.0
            val k = ns / s
            b.vx *= k
            b.vy *= k
        }
    }

    private fun bounceOffWalls(b: Body) {
        val limit = config.half - b.radius
        if (b.x > limit) {
            b.x = limit
            if (b.vx > 0) hitWall(b, b.vx).also { b.vx = -b.vx * config.wallRestitution }
        } else if (b.x < -limit) {
            b.x = -limit
            if (b.vx < 0) hitWall(b, -b.vx).also { b.vx = -b.vx * config.wallRestitution }
        }
        if (b.y > limit) {
            b.y = limit
            if (b.vy > 0) hitWall(b, b.vy).also { b.vy = -b.vy * config.wallRestitution }
        } else if (b.y < -limit) {
            b.y = -limit
            if (b.vy < 0) hitWall(b, -b.vy).also { b.vy = -b.vy * config.wallRestitution }
        }
    }

    private fun hitWall(b: Body, impact: Double) {
        if (impact >= config.minEventSpeed) events.add(PhysicsEvent.WallHit(b.kind, impact))
    }

    private fun resolveCollisions(emitEvents: Boolean) {
        val n = bodies.size
        for (i in 0 until n) {
            val a = bodies[i]
            if (!a.active) continue
            for (j in i + 1 until n) {
                val b = bodies[j]
                if (!b.active) continue
                val dx = b.x - a.x
                val dy = b.y - a.y
                val minDist = a.radius + b.radius
                if (dx > minDist || dx < -minDist || dy > minDist || dy < -minDist) continue
                val d2 = dx * dx + dy * dy
                if (d2 >= minDist * minDist) continue
                var d = sqrt(d2)
                val nx: Double
                val ny: Double
                if (d < 1e-9) { // exactly on top of each other: separate along an arbitrary axis
                    nx = 1.0; ny = 0.0; d = 0.0
                } else {
                    nx = dx / d; ny = dy / d
                }
                val invA = 1.0 / a.mass
                val invB = 1.0 / b.mass
                // Separate so the bodies just touch, shared by inverse mass.
                val overlap = minDist - d
                val share = overlap / (invA + invB)
                a.x -= nx * share * invA
                a.y -= ny * share * invA
                b.x += nx * share * invB
                b.y += ny * share * invB
                // Impulse only when they are moving towards each other.
                val rvn = (b.vx - a.vx) * nx + (b.vy - a.vy) * ny
                if (rvn < 0) {
                    val e = if (a.kind == BodyKind.STRIKER || b.kind == BodyKind.STRIKER) config.strikerRestitution else config.coinRestitution
                    val jImp = -(1 + e) * rvn / (invA + invB)
                    a.vx -= jImp * invA * nx
                    a.vy -= jImp * invA * ny
                    b.vx += jImp * invB * nx
                    b.vy += jImp * invB * ny
                    capSpeed(a)
                    capSpeed(b)
                    if (emitEvents && -rvn >= config.minEventSpeed) events.add(PhysicsEvent.BodyHit(a.kind, b.kind, -rvn))
                }
            }
        }
    }

    private fun capSpeed(b: Body) {
        val s = b.speed
        if (s > config.maxBodySpeed) {
            val k = config.maxBodySpeed / s
            b.vx *= k
            b.vy *= k
        }
    }

    private fun checkPockets() {
        val r2 = config.pocketCaptureRadius * config.pocketCaptureRadius
        for (b in bodies) {
            if (!b.active) continue
            for ((idx, p) in pockets.withIndex()) {
                val dx = b.x - p.first
                val dy = b.y - p.second
                if (dx * dx + dy * dy <= r2) {
                    b.active = false
                    b.vx = 0.0
                    b.vy = 0.0
                    events.add(PhysicsEvent.Pocketed(b, idx))
                    break
                }
            }
        }
    }

    /**
     * Where a body of [radius] starting at ([x], [y]) and travelling along the unit vector ([dx], [dy])
     * first touches another active body or a wall. Used for the aiming guide. Ignores friction and bounces.
     */
    fun firstContact(x: Double, y: Double, dx: Double, dy: Double, radius: Double, ignore: Body? = null): Contact {
        var bestT = Double.MAX_VALUE
        var hit: Body? = null
        for (b in bodies) {
            if (!b.active || b === ignore) continue
            val fx = x - b.x
            val fy = y - b.y
            val rr = radius + b.radius
            val bq = fx * dx + fy * dy
            val c = fx * fx + fy * fy - rr * rr
            val disc = bq * bq - c
            if (disc < 0) continue
            val t = -bq - sqrt(disc)
            if (t in 0.0..bestT) {
                bestT = t
                hit = b
            }
        }
        val lim = config.half - radius
        var wallT = Double.MAX_VALUE
        if (dx > 1e-9) wallT = min(wallT, (lim - x) / dx)
        if (dx < -1e-9) wallT = min(wallT, (-lim - x) / dx)
        if (dy > 1e-9) wallT = min(wallT, (lim - y) / dy)
        if (dy < -1e-9) wallT = min(wallT, (-lim - y) / dy)
        return if (hit != null && bestT <= wallT) {
            Contact(x + dx * bestT, y + dy * bestT, bestT, hit)
        } else {
            Contact(x + dx * wallT, y + dy * wallT, wallT, null)
        }
    }

    data class Contact(val x: Double, val y: Double, val distance: Double, val body: Body?)

    /** True if a circle of [radius] at ([x], [y]) overlaps any active body other than [ignore]. */
    fun overlapsAny(x: Double, y: Double, radius: Double, ignore: Body? = null): Boolean {
        for (b in bodies) {
            if (!b.active || b === ignore) continue
            if (hypot(x - b.x, y - b.y) < radius + b.radius - 1e-9) return true
        }
        return false
    }
}
