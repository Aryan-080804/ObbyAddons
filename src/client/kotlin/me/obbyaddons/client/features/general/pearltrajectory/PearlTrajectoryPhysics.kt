package me.obbyaddons.client.features.general.pearltrajectory

import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext

internal object PearlTrajectoryPhysics {
    private const val THROW_SPEED = 1.5
    private const val DRAG = 0.99
    private const val GRAVITY = 0.03
    private const val MAX_TICKS = 60
    private const val PEARL_COLLISION_RADIUS = 0.06
    private val collisionOffsets = arrayOf(
        Vec3.ZERO,
        Vec3(PEARL_COLLISION_RADIUS, 0.0, 0.0), Vec3(-PEARL_COLLISION_RADIUS, 0.0, 0.0),
        Vec3(0.0, PEARL_COLLISION_RADIUS, 0.0), Vec3(0.0, -PEARL_COLLISION_RADIUS, 0.0),
        Vec3(0.0, 0.0, PEARL_COLLISION_RADIUS), Vec3(0.0, 0.0, -PEARL_COLLISION_RADIUS),
    )

    @JvmStatic
    fun calculate(
        world: BlockGetter, collisionContext: CollisionContext, x: Double, y: Double, z: Double,
        eyeHeight: Float, yaw: Float, pitch: Float,
    ): Trajectory {
        val points = ArrayList<Vec3>()
        val yawRadians = Math.toRadians(yaw.toDouble())
        var position = Vec3(x + -Math.cos(yawRadians) * 0.16, y + eyeHeight - 0.1, z + -Math.sin(yawRadians) * 0.16)
        val motion = look(yaw, pitch).normalize().scale(THROW_SPEED)
        var dx = motion.x
        var dy = motion.y
        var dz = motion.z

        for (tick in 0 until MAX_TICKS) {
            points.add(position)
            val collision = findCollision(world, collisionContext, position, position.add(dx, dy, dz))
            if (collision != null) {
                points.add(collision.center)
                return Trajectory(points, collision.hit, collision.center)
            }
            // Raycast with the incoming velocity, then advance with the updated velocity.
            dx *= DRAG
            dy = (dy - GRAVITY) * DRAG
            dz *= DRAG
            position = position.add(dx, dy, dz)
        }
        return Trajectory(points, null, null)
    }

    private fun findCollision(world: BlockGetter, context: CollisionContext, start: Vec3, end: Vec3): Collision? {
        val travel = end.subtract(start)
        val segmentLength = travel.length()
        if (segmentLength <= 0.0000001) return null

        var best: BlockHitResult? = null
        var bestFraction = Double.POSITIVE_INFINITY
        for (offset in collisionOffsets) {
            val from = start.add(offset)
            val to = end.add(offset)
            val hit = world.clip(ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, context))
            if (hit.type != HitResult.Type.BLOCK) continue

            val distance = from.distanceTo(hit.location)
            val fraction = Math.max(0.0, Math.min(1.0, distance / segmentLength))
            if (fraction >= bestFraction) continue
            bestFraction = fraction
            best = hit
        }
        return if (best == null) null else Collision(best, start.add(travel.scale(bestFraction)))
    }

    private fun look(yaw: Float, pitch: Float): Vec3 {
        val pitchRadians = -pitch * 0.017453292
        val yawRadians = -yaw * 0.017453292 - Math.PI
        val horizontal = -Math.cos(pitchRadians)
        return Vec3(Math.sin(yawRadians) * horizontal, Math.sin(pitchRadians), Math.cos(yawRadians) * horizontal)
    }

    private class Collision(val hit: BlockHitResult, val center: Vec3)
    class Trajectory(val points: List<Vec3>, val hit: BlockHitResult?, val impactPosition: Vec3?)
}
