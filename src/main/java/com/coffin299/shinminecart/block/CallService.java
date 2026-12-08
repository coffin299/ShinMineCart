package com.coffin299.shinminecart.block;

import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import com.coffin299.shinminecart.physics.DriveMode;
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
import java.util.UUID;

/**
 * 呼び出しブロックの駅探索・留置線トロッコ探索・配置・帰還。
 */
public final class CallService {
    public static final int STATION_RADIUS = 16;
    public static final int STABLING_SEARCH_RADIUS = 64;

    private CallService() {
    }

    public record CallResult(boolean success, ShinMineCartEntity cart, BlockPos homeStabling, BlockPos station) {
        public static CallResult fail() {
            return new CallResult(false, null, null, null);
        }
    }

    /**
     * 呼び出しブロック周辺の最寄り空駅レールを探す。
     */
    public static Optional<BlockPos> findNearestFreeStation(ServerLevel level, BlockPos origin) {
        return findNearestFreeRail(level, origin, STATION_RADIUS, true);
    }

    /**
     * 最寄り空き留置線レールを探す。
     */
    public static Optional<BlockPos> findNearestFreeStabling(ServerLevel level, BlockPos origin) {
        return findNearestFreeRail(level, origin, STABLING_SEARCH_RADIUS, false);
    }

    private static Optional<BlockPos> findNearestFreeRail(
            ServerLevel level,
            BlockPos origin,
            int radius,
            boolean station
    ) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = -radius; y <= radius; y++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    cursor.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    BlockState state = level.getBlockState(cursor);
                    boolean match = station
                            ? state.is(ModBlocks.STATION_RAIL.get())
                            : state.is(ModBlocks.STABLING_RAIL.get());
                    if (!match) {
                        continue;
                    }
                    BlockPos immutable = cursor.immutable();
                    if (isCartOnRail(level, immutable)) {
                        continue;
                    }
                    double dist = origin.distSqr(cursor);
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = immutable;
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
                        && findStablingUnder(level, cart).isPresent()
        );
        return carts.stream()
                .min(Comparator.comparingDouble(cart -> cart.distanceToSqr(Vec3.atCenterOf(origin))));
    }

    /**
     * 駅用レール上の未使用トロッコを探す。
     */
    public static Optional<ShinMineCartEntity> findUnusedStationCart(ServerLevel level, BlockPos origin) {
        AABB box = new AABB(origin).inflate(STATION_RADIUS);
        List<ShinMineCartEntity> carts = level.getEntitiesOfClass(
                ShinMineCartEntity.class,
                box,
                cart -> cart.isAlive()
                        && !cart.isVehicle()
                        && cart.driveSpeed() < 0.2D
                        && findStationUnder(level, cart).isPresent()
        );
        return carts.stream()
                .min(Comparator.comparingDouble(cart -> cart.distanceToSqr(Vec3.atCenterOf(origin))));
    }

    /**
     * 留置線のトロッコを駅用レールへ呼び出す。
     */
    public static CallResult callCartToStation(ServerLevel level, BlockPos callBlockPos) {
        Optional<BlockPos> station = findNearestFreeStation(level, callBlockPos);
        if (station.isEmpty()) {
            return CallResult.fail();
        }
        Optional<ShinMineCartEntity> cartOpt = findStabledCart(level, callBlockPos);
        if (cartOpt.isEmpty()) {
            return CallResult.fail();
        }
        ShinMineCartEntity cart = cartOpt.get();
        Optional<BlockPos> home = findStablingUnder(level, cart);
        if (home.isEmpty()) {
            return CallResult.fail();
        }
        placeCartOnRail(level, cart, station.get());
        // 呼び出し元留置を記憶する
        cart.setHomeStablingPos(home.get());
        return new CallResult(true, cart, home.get(), station.get());
    }

    /**
     * トロッコを留置線へ戻す。呼び出し元を優先し、だめなら最寄り空き留置。
     */
    public static boolean returnCartToStabling(
            ServerLevel level,
            ShinMineCartEntity cart,
            BlockPos preferredHome,
            BlockPos searchOrigin
    ) {
        if (cart.isVehicle() || !cart.isAlive()) {
            return false;
        }
        BlockPos dest = null;
        if (preferredHome != null && isUsableStabling(level, preferredHome)) {
            dest = preferredHome;
        } else if (cart.homeStablingPos() != null && isUsableStabling(level, cart.homeStablingPos())) {
            dest = cart.homeStablingPos();
        } else {
            dest = findNearestFreeStabling(level, searchOrigin).orElse(null);
        }
        if (dest == null) {
            return false;
        }
        placeCartOnRail(level, cart, dest);
        cart.setHomeStablingPos(dest);
        return true;
    }

    public static Optional<ShinMineCartEntity> findCartById(ServerLevel level, UUID id, BlockPos origin) {
        if (id == null) {
            return Optional.empty();
        }
        AABB box = new AABB(origin).inflate(STABLING_SEARCH_RADIUS);
        return level.getEntitiesOfClass(ShinMineCartEntity.class, box, cart -> cart.isAlive() && id.equals(cart.getUUID()))
                .stream()
                .findFirst();
    }

    public static Optional<BlockPos> findStablingUnder(ServerLevel level, ShinMineCartEntity cart) {
        return findRailUnder(level, cart, false);
    }

    public static Optional<BlockPos> findStationUnder(ServerLevel level, ShinMineCartEntity cart) {
        return findRailUnder(level, cart, true);
    }

    private static Optional<BlockPos> findRailUnder(ServerLevel level, ShinMineCartEntity cart, boolean station) {
        BlockPos at = BlockPos.containing(cart.position());
        BlockPos[] candidates = new BlockPos[]{at, at.below()};
        for (BlockPos candidate : candidates) {
            BlockState state = level.getBlockState(candidate);
            boolean match = station
                    ? state.is(ModBlocks.STATION_RAIL.get())
                    : state.is(ModBlocks.STABLING_RAIL.get());
            if (match) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    private static boolean isUsableStabling(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        if (!level.getBlockState(pos).is(ModBlocks.STABLING_RAIL.get())) {
            return false;
        }
        return !isCartOnRail(level, pos);
    }

    private static void placeCartOnRail(ServerLevel level, ShinMineCartEntity cart, BlockPos dest) {
        BlockState railState = level.getBlockState(dest);
        RailShape shape = railState.getBlock() instanceof BaseRailBlock rail
                ? rail.getRailDirection(railState, level, dest, cart)
                : RailShape.NORTH_SOUTH;
        double yOffset = shape.isAscending() ? 0.5D : 0.0625D;
        cart.setPos(dest.getX() + 0.5D, dest.getY() + yOffset, dest.getZ() + 0.5D);
        cart.resetForPlacement(cart.heading());
        cart.setDriveSpeed(0.0D);
        cart.setMasconNotch(0);
        cart.setDriveMode(DriveMode.MANUAL);
        cart.setDeltaMovement(Vec3.ZERO);
        cart.hasImpulse = true;
        cart.syncDriveData();
    }

    private static boolean isCartOnRail(ServerLevel level, BlockPos railPos) {
        AABB box = new AABB(railPos).inflate(0.2D, 0.6D, 0.2D);
        return !level.getEntitiesOfClass(ShinMineCartEntity.class, box, ShinMineCartEntity::isAlive).isEmpty();
    }
}
