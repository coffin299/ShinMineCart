package com.coffin299.shinminecart.block;

import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import com.coffin299.shinminecart.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 呼び出しブロックの駅探索・留置線トロッコ探索・配置。
 */
public final class CallService {
    public static final int STATION_RADIUS = 16;
    public static final int STABLING_SEARCH_RADIUS = 64;

    private CallService() {
    }

    /**
     * 呼び出しブロック周辺の最寄り空駅レールを探す。
     */
    public static Optional<BlockPos> findNearestFreeStation(ServerLevel level, BlockPos origin) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = -STATION_RADIUS; y <= STATION_RADIUS; y++) {
            for (int x = -STATION_RADIUS; x <= STATION_RADIUS; x++) {
                for (int z = -STATION_RADIUS; z <= STATION_RADIUS; z++) {
                    cursor.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    BlockState state = level.getBlockState(cursor);
                    if (!state.is(ModBlocks.STATION_RAIL.get())) {
                        continue;
                    }
                    if (isCartOnRail(level, cursor.immutable())) {
                        continue;
                    }
                    double dist = origin.distSqr(cursor);
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = cursor.immutable();
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }

    /**
     * 留置線上の停止中・空車 Shinトロッコを探す。
     */
    public static Optional<ShinMineCartEntity> findStabledCart(ServerLevel level, BlockPos origin) {
        AABB box = new AABB(origin).inflate(STABLING_SEARCH_RADIUS);
        List<ShinMineCartEntity> carts = level.getEntitiesOfClass(
                ShinMineCartEntity.class,
                box,
                cart -> cart.isAlive()
                        && !cart.isVehicle()
                        && cart.driveSpeed() < 0.2D
                        && isOnStablingRail(level, cart)
        );
        return carts.stream()
                .min(Comparator.comparingDouble(cart -> cart.distanceToSqr(Vec3.atCenterOf(origin))));
    }

    /**
     * 留置線のトロッコを駅用レールへ呼び出す。
     */
    public static boolean callCartToStation(ServerLevel level, BlockPos callBlockPos) {
        Optional<BlockPos> station = findNearestFreeStation(level, callBlockPos);
        if (station.isEmpty()) {
            return false;
        }
        Optional<ShinMineCartEntity> cartOpt = findStabledCart(level, callBlockPos);
        if (cartOpt.isEmpty()) {
            return false;
        }
        ShinMineCartEntity cart = cartOpt.get();
        BlockPos dest = station.get();
        BlockState railState = level.getBlockState(dest);
        RailShape shape = railState.getBlock() instanceof BaseRailBlock rail
                ? rail.getRailDirection(railState, level, dest, cart)
                : RailShape.NORTH_SOUTH;
        double yOffset = shape.isAscending() ? 0.5D : 0.0625D;
        // 駅レール中央へ瞬時移動し、停止状態で着線させる
        cart.setPos(dest.getX() + 0.5D, dest.getY() + yOffset, dest.getZ() + 0.5D);
        cart.resetForPlacement(cart.heading());
        cart.setDriveSpeed(0.0D);
        cart.setMasconNotch(0);
        cart.setDriveMode(com.coffin299.shinminecart.physics.DriveMode.MANUAL);
        cart.setDeltaMovement(Vec3.ZERO);
        cart.hasImpulse = true;
        cart.syncDriveData();
        return true;
    }

    private static boolean isOnStablingRail(ServerLevel level, ShinMineCartEntity cart) {
        BlockPos at = BlockPos.containing(cart.position());
        if (level.getBlockState(at).is(ModBlocks.STABLING_RAIL.get())) {
            return true;
        }
        return level.getBlockState(at.below()).is(ModBlocks.STABLING_RAIL.get());
    }

    private static boolean isCartOnRail(ServerLevel level, BlockPos railPos) {
        AABB box = new AABB(railPos).inflate(0.2D, 0.6D, 0.2D);
        return !level.getEntitiesOfClass(ShinMineCartEntity.class, box, ShinMineCartEntity::isAlive).isEmpty();
    }
}
