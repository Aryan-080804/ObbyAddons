package me.obbyaddons.hotspot;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class HotspotTrail {

    private static final int MAX_POINTS = 64;
    private static final double FIRST_POINT_RANGE = 12;
    private static final double MAX_STEP = 3;
    private static final double DUPLICATE_DISTANCE_SQUARED = 0.0001;
    private static final double MAX_ESTIMATE_RANGE = 1024;
    private static final int COEFFICIENTS = 4;

    private final Vec3 eye;
    private final List<Vec3> points = new ArrayList<>();

    public HotspotTrail(Vec3 eye) {
        this.eye = eye;
    }

    public boolean add(Vec3 point) {
        if (!finite(point) || points.size() == MAX_POINTS) {
            return false;
        }
        if (points.isEmpty()) {
            if (point.distanceToSqr(eye) > FIRST_POINT_RANGE * FIRST_POINT_RANGE) {
                return false;
            }
        } else {
            if (point.distanceToSqr(points.getLast()) > MAX_STEP * MAX_STEP) {
                return false;
            }
            for (Vec3 seen : points) {
                if (point.distanceToSqr(seen) < DUPLICATE_DISTANCE_SQUARED) {
                    return false;
                }
            }
        }
        points.add(point);
        return true;
    }

    public int size() {
        return points.size();
    }

    public Vec3 estimate() {
        if (points.size() < COEFFICIENTS) {
            return null;
        }

        // Fit all three axes against the same normalized sample index, relative to the first point.
        Vec3 origin = points.getFirst();
        double[][] equations = new double[COEFFICIENTS][COEFFICIENTS + 3];
        for (int i = 0; i < points.size(); i++) {
            double t = (double) i / (points.size() - 1);
            double[] powers = {1, t, t * t, t * t * t};
            Vec3 offset = points.get(i).subtract(origin);
            for (int row = 0; row < COEFFICIENTS; row++) {
                for (int column = 0; column < COEFFICIENTS; column++) {
                    equations[row][column] += powers[row] * powers[column];
                }
                equations[row][4] += powers[row] * offset.x;
                equations[row][5] += powers[row] * offset.y;
                equations[row][6] += powers[row] * offset.z;
            }
        }
        for (int pivot = 0; pivot < COEFFICIENTS; pivot++) {
            int best = pivot;
            for (int row = pivot + 1; row < COEFFICIENTS; row++) {
                if (Math.abs(equations[row][pivot]) > Math.abs(equations[best][pivot])) {
                    best = row;
                }
            }
            double[] swap = equations[pivot];
            equations[pivot] = equations[best];
            equations[best] = swap;
            double divisor = equations[pivot][pivot];
            if (Math.abs(divisor) < 1e-10) {
                return null;
            }
            for (int column = pivot; column < equations[pivot].length; column++) {
                equations[pivot][column] /= divisor;
            }
            for (int row = 0; row < COEFFICIENTS; row++) {
                if (row == pivot) {
                    continue;
                }
                double multiplier = equations[row][pivot];
                for (int column = pivot; column < equations[row].length; column++) {
                    equations[row][column] -= multiplier * equations[pivot][column];
                }
            }
        }

        Vec3 tangent = coefficient(equations[1]);
        double speed = tangent.length();
        if (speed < 0.01) {
            return null;
        }

        // Radar pitch calibration observed by SkyHanni. Solve its pitch equation analytically.
        double slopeAngle = Math.atan2(-tangent.y, Math.hypot(tangent.x, tangent.z));
        double pitch = slopeAngle + Math.asin(0.75 * Math.cos(slopeAngle));
        double controlDistance = Math.sqrt(25 - 24 * Math.sin(pitch));
        double t = 3 * controlDistance / speed;
        Vec3 target = coefficient(equations[3]).scale(t).add(coefficient(equations[2]))
                .scale(t).add(tangent).scale(t).add(coefficient(equations[0])).add(origin);
        return finite(target) && target.distanceToSqr(eye) <= MAX_ESTIMATE_RANGE * MAX_ESTIMATE_RANGE
                ? target : null;
    }

    private static Vec3 coefficient(double[] row) {
        return new Vec3(row[4], row[5], row[6]);
    }

    private static boolean finite(Vec3 point) {
        return Double.isFinite(point.x) && Double.isFinite(point.y) && Double.isFinite(point.z);
    }
}
