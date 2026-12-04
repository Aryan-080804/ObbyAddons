package me.obbyaddons.client.features.general.pearltrajectory;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PearlTrajectoryPhysicsTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void matchesJavaLaunchAndPostDragPositionsInEmptyWorld() {
        var path = PearlTrajectoryPhysics.calculate(new TestWorld(), CollisionContext.empty(), 0, 0, 0, 1.62f, 0, 0);
        var points = path.getPoints();
        assertEquals(60, points.size());
        assertEquals(-0.16, points.getFirst().x, 1e-12);
        assertEquals(1.5200000047683715, points.getFirst().y, 1e-12);
        assertEquals(1.4849999999999999, points.get(1).z, 1e-12);
        assertEquals(1.4903000047683714, points.get(1).y, 1e-12);
        assertEquals(2.9551499999999997, points.get(2).z, 1e-12);
        assertEquals(1.4311970047683715, points.get(2).y, 1e-12);
        assertNull(path.getHit());
        assertNull(path.getImpactPosition());
    }

    @Test
    void keepsClosestOffsetRayAndCenterEndpointForWallCollision() {
        var wall = new BlockPos(-1, 1, 1);
        var path = PearlTrajectoryPhysics.calculate(new TestWorld(wall), CollisionContext.empty(), 0, 0, 0, 1.62f, 0, 0);
        assertEquals(2, path.getPoints().size());
        assertEquals(wall, path.getHit().getBlockPos());
        assertEquals(Direction.NORTH, path.getHit().getDirection());
        assertEquals(1.0, path.getHit().getLocation().z, 1e-12);
        assertEquals(0.94, path.getImpactPosition().z, 1e-12);
        assertEquals(path.getPoints().getLast(), path.getImpactPosition());
    }

    @Test
    void catchesSideCollisionAndRecalculatesAfterWorldChange() {
        var side = new BlockPos(0, 1, 1);
        var first = PearlTrajectoryPhysics.calculate(new TestWorld(side), CollisionContext.empty(), 0.12, 0, 0, 1.62f, 0, 0);
        assertEquals(side, first.getHit().getBlockPos());
        assertEquals(1.0, first.getImpactPosition().z, 1e-12);
        assertEquals(-0.04, first.getImpactPosition().x, 1e-12);
        var next = PearlTrajectoryPhysics.calculate(new TestWorld(), CollisionContext.empty(), 0.12, 0, 0, 1.62f, 0, 0);
        assertNull(next.getHit());
        assertEquals(60, next.getPoints().size());
        assertEquals(2, first.getPoints().size());
    }

    @Test
    void usesTheSuppliedCollisionContextForScaffolding() {
        var block = new BlockPos(-1, 1, 1);
        var world = new TestWorld(Set.of(block), Blocks.SCAFFOLDING.defaultBlockState());
        var above = PearlTrajectoryPhysics.calculate(world, CollisionContext.positionContext(3), 0, 0.43, 0, 1.62f, 0, 0);
        var below = PearlTrajectoryPhysics.calculate(world, CollisionContext.positionContext(0), 0, 0.43, 0, 1.62f, 0, 0);
        assertEquals(block, above.getHit().getBlockPos());
        assertNull(below.getHit());
    }

    private record TestWorld(Set<BlockPos> solids, BlockState solidState) implements BlockGetter {
        TestWorld(BlockPos... solids) { this(Set.of(solids), Blocks.STONE.defaultBlockState()); }

        @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        @Override public BlockState getBlockState(BlockPos pos) {
            return solids.contains(pos) ? solidState : Blocks.AIR.defaultBlockState();
        }
        @Override public FluidState getFluidState(BlockPos pos) { return Fluids.EMPTY.defaultFluidState(); }
        @Override public int getHeight() { return 384; }
        @Override public int getMinY() { return -64; }
    }
}
