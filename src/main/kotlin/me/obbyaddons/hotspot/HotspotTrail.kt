package me.obbyaddons.hotspot

import net.minecraft.world.phys.Vec3

class HotspotTrail(private val eye: Vec3) {
    private val points = ArrayList<Vec3>()

    fun add(point: Vec3): Boolean =
        accepts(point.x, point.y, point.z) && points.add(point)

    fun add(x: Double, y: Double, z: Double): Boolean =
        accepts(x, y, z) && points.add(Vec3(x, y, z))

    private fun accepts(x: Double, y: Double, z: Double): Boolean {
        if (points.size == MAX_POINTS || !x.isFinite() || !y.isFinite() || !z.isFinite()) return false
        if (points.isEmpty()) return !(eye.distanceToSqr(x, y, z) > FIRST_POINT_RANGE * FIRST_POINT_RANGE)
        if (points.last().distanceToSqr(x, y, z) > MAX_STEP * MAX_STEP) return false
        for (index in points.indices) {
            if (points[index].distanceToSqr(x, y, z) < DUPLICATE_DISTANCE_SQUARED) return false
        }
        return true
    }

    fun size(): Int = points.size

    fun estimate(): Vec3? {
        if (points.size < COEFFICIENTS) return null

        // Fit each axis against the same normalized sample index, relative to the first point.
        val origin = points.first()
        val equations = Array(COEFFICIENTS) { DoubleArray(COEFFICIENTS + 3) }
        val last = points.lastIndex
        for (index in points.indices) {
            val t = index.toDouble() / last
            val squared = t * t
            val cubed = squared * t
            val point = points[index]
            val dx = point.x - origin.x
            val dy = point.y - origin.y
            val dz = point.z - origin.z
            for (row in equations.indices) {
                val equation = equations[row]
                val power = when (row) {
                    0 -> 1.0
                    1 -> t
                    2 -> squared
                    else -> cubed
                }
                equation[0] += power
                equation[1] += power * t
                equation[2] += power * squared
                equation[3] += power * cubed
                equation[4] += power * dx
                equation[5] += power * dy
                equation[6] += power * dz
            }
        }
        for (pivot in equations.indices) {
            var best = pivot
            for (row in pivot + 1 until COEFFICIENTS) {
                if (Math.abs(equations[row][pivot]) > Math.abs(equations[best][pivot])) best = row
            }
            val swap = equations[pivot]
            equations[pivot] = equations[best]
            equations[best] = swap
            val divisor = equations[pivot][pivot]
            if (Math.abs(divisor) < 1e-10) return null
            for (column in pivot until equations[pivot].size) equations[pivot][column] /= divisor
            for (row in equations.indices) {
                if (row == pivot) continue
                val multiplier = equations[row][pivot]
                for (column in pivot until equations[row].size) {
                    equations[row][column] -= multiplier * equations[pivot][column]
                }
            }
        }

        val tangent = coefficient(equations[1])
        val speed = tangent.length()
        if (speed < 0.01) return null

        // Radar pitch calibration observed by SkyHanni, solved analytically.
        val slopeAngle = Math.atan2(-tangent.y, Math.hypot(tangent.x, tangent.z))
        val pitch = slopeAngle + Math.asin(0.75 * Math.cos(slopeAngle))
        val controlDistance = Math.sqrt(25 - 24 * Math.sin(pitch))
        val t = 3 * controlDistance / speed
        val target = coefficient(equations[3]).scale(t).add(coefficient(equations[2]))
            .scale(t).add(tangent).scale(t).add(coefficient(equations[0])).add(origin)
        return target.takeIf { finite(it) && it.distanceToSqr(eye) <= MAX_ESTIMATE_RANGE * MAX_ESTIMATE_RANGE }
    }

    private fun coefficient(row: DoubleArray) = Vec3(row[4], row[5], row[6])

    private fun finite(point: Vec3) = point.x.isFinite() && point.y.isFinite() && point.z.isFinite()

    private companion object {
        const val MAX_POINTS = 64
        const val FIRST_POINT_RANGE = 12.0
        const val MAX_STEP = 3.0
        const val DUPLICATE_DISTANCE_SQUARED = 0.0001
        const val MAX_ESTIMATE_RANGE = 1024.0
        const val COEFFICIENTS = 4
    }
}
