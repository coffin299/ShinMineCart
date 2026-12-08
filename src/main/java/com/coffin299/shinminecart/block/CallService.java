package com.coffin299.shinminecart.block;

import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import com.coffin299.shinminecart.physics.CartCoupling;
import com.coffin299.shinminecart.physics.DriveMode;
import com.coffin299.shinminecart.physics.RailPathAnalyzer;
import com.coffin299.shinminecart.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 呼び出しブロックの駅探索・留置線トロッコ探索・配置・帰還。
 * 連結編成は両数ぶんの連続レールへ一括で出す・戻す。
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
        return findNearestFreeRail(level, origin, STATION_RADIUS, true, Set.of());
    }

    /**
     * 最寄り空き留置線レールを探す。
     */
    public static Optional<BlockPos> findNearestFreeStabling(ServerLevel level, BlockPos origin) {
        return findNearestFreeRail(level, origin, STABLING_SEARCH_RADIUS, false, Set.of());
    }

    private static Optional<BlockPos> findNearestFreeRail(
            ServerLevel level,
            BlockPos origin,
            int radius,
            boolean station,
            Set<UUID> ignoreCarts
    ) {
        return findNearestFreeStretch(level, origin, radius, station, 1, ignoreCarts)
                .map(stretch -> stretch.get(0));
    }

    /**
     * 留置線上の停止中・空車編成を探す。
     */
    public static Optional<ShinMineCartEntity> findStabledCart(ServerLevel level, BlockPos origin) {
        return findConsistSeed(level, origin, STABLING_SEARCH_RADIUS, false);
    }

    /**
     * 駅用レール上の未使用編成を探す。
     */
    public static Optional<ShinMineCartEntity> findUnusedStationCart(ServerLevel level, BlockPos origin) {
        return findConsistSeed(level, origin, STATION_RADIUS, true);
    }

    private static Optional<ShinMineCartEntity> findConsistSeed(
            ServerLevel level,
            BlockPos origin,
            int radius,
            boolean station
    ) {
        AABB box = new AABB(origin).inflate(radius);
        List<ShinMineCartEntity> carts = level.getEntitiesOfClass(
                ShinMineCartEntity.class,
                box,
                cart -> cart.isAlive()
                        && cart.driveSpeed() < 0.2D
                        && (station
                        ? findStationUnder(level, cart).isPresent()
                        : findStablingUnder(level, cart).isPresent())
        );
        Set<UUID> seenHeads = new HashSet<>();
        ShinMineCartEntity best = null;
        double bestDist = Double.MAX_VALUE;
        Vec3 originCenter = Vec3.atCenterOf(origin);
        for (ShinMineCartEntity cart : carts) {
            List<ShinMineCartEntity> consist = CartCoupling.chain(cart);
            if (consist.isEmpty()) {
                continue;
            }
            // 同じ編成は先頭 UUID で一度だけ評価する
            UUID headId = consist.get(0).getUUID();
            if (!seenHeads.add(headId)) {
                continue;
            }
            if (!isConsistCallable(consist)) {
                continue;
            }
            double dist = consist.get(0).distanceToSqr(originCenter);
            if (dist < bestDist) {
                bestDist = dist;
                best = consist.get(0);
            }
        }
        return Optional.ofNullable(best);
    }

    private static boolean isConsistCallable(List<ShinMineCartEntity> consist) {
        if (consist.isEmpty() || CartCoupling.consistOccupied(consist.get(0))) {
            return false;
        }
        for (ShinMineCartEntity member : consist) {
            if (!member.isAlive() || member.driveSpeed() >= 0.2D) {
                return false;
            }
        }
        return true;
    }

    /**
     * 留置線の編成を駅用レールへ呼び出す。
     */
    public static CallResult callCartToStation(ServerLevel level, BlockPos callBlockPos) {
        Optional<ShinMineCartEntity> cartOpt = findStabledCart(level, callBlockPos);
        if (cartOpt.isEmpty()) {
            return CallResult.fail();
        }
        List<ShinMineCartEntity> consist = CartCoupling.chain(cartOpt.get());
        if (!isConsistCallable(consist)) {
            return CallResult.fail();
        }
        Set<UUID> ignore = consistIds(consist);
        Optional<List<BlockPos>> stretch = findNearestFreeStretch(
                level,
                callBlockPos,
                STATION_RADIUS,
                true,
                consist.size(),
                ignore
        );
        if (stretch.isEmpty()) {
            return CallResult.fail();
        }
        BlockPos home = findStablingUnder(level, consist.get(0))
                .orElseGet(() -> findAnyStablingInConsist(level, consist).orElse(null));
        if (home == null) {
            return CallResult.fail();
        }
        placeConsistOnRails(level, consist, stretch.get());
        // 編成全体に呼び出し元留置を記憶する
        for (ShinMineCartEntity member : consist) {
            member.setHomeStablingPos(home);
        }
        return new CallResult(true, consist.get(0), home, stretch.get().get(0));
    }

    /**
     * 編成を留置線へ戻す。呼び出し元を優先し、だめなら最寄り空き留置。
     */
    public static boolean returnCartToStabling(
            ServerLevel level,
            ShinMineCartEntity cart,
            BlockPos preferredHome,
            BlockPos searchOrigin
    ) {
        if (!cart.isAlive()) {
            return false;
        }
        List<ShinMineCartEntity> consist = CartCoupling.chain(cart);
        if (!isConsistCallable(consist)) {
            return false;
        }
        Set<UUID> ignore = consistIds(consist);
        List<BlockPos> dest = null;
        if (preferredHome != null) {
            dest = findStretchFromAnchor(
                    level,
                    preferredHome,
                    false,
                    consist.size(),
                    ignore
            ).orElse(null);
        }
        if (dest == null) {
            for (ShinMineCartEntity member : consist) {
                BlockPos home = member.homeStablingPos();
                if (home == null) {
                    continue;
                }
                dest = findStretchFromAnchor(level, home, false, consist.size(), ignore).orElse(null);
                if (dest != null) {
                    break;
                }
            }
        }
        if (dest == null) {
            dest = findNearestFreeStretch(
                    level,
                    searchOrigin,
                    STABLING_SEARCH_RADIUS,
                    false,
                    consist.size(),
                    ignore
            ).orElse(null);
        }
        if (dest == null) {
            return false;
        }
        placeConsistOnRails(level, consist, dest);
        for (ShinMineCartEntity member : consist) {
            member.setHomeStablingPos(dest.get(0));
        }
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

    private static Optional<BlockPos> findAnyStablingInConsist(ServerLevel level, List<ShinMineCartEntity> consist) {
        for (ShinMineCartEntity member : consist) {
            Optional<BlockPos> home = findStablingUnder(level, member);
            if (home.isPresent()) {
                return home;
            }
        }
        return Optional.empty();
    }

    private static Set<UUID> consistIds(List<ShinMineCartEntity> consist) {
        Set<UUID> ids = new HashSet<>();
        for (ShinMineCartEntity member : consist) {
            ids.add(member.getUUID());
        }
        return ids;
    }

    /**
     * 原点に近い、長さ length の連続空きレール列を探す。
     */
    private static Optional<List<BlockPos>> findNearestFreeStretch(
            ServerLevel level,
            BlockPos origin,
            int radius,
            boolean station,
            int length,
            Set<UUID> ignoreCarts
    ) {
        if (length <= 0) {
            return Optional.empty();
        }
        List<BlockPos> best = null;
        double bestDist = Double.MAX_VALUE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = -radius; y <= radius; y++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    cursor.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    if (!isMatchingRail(level, cursor, station)) {
                        continue;
                    }
                    if (isCartOnRail(level, cursor.immutable(), ignoreCarts)) {
                        continue;
                    }
                    BlockPos start = cursor.immutable();
                    for (Vec3 dir : stretchDirections(level, start)) {
                        Optional<List<BlockPos>> stretch = growStretch(
                                level,
                                start,
                                dir,
                                station,
                                length,
                                ignoreCarts
                        );
                        if (stretch.isEmpty()) {
                            continue;
                        }
                        double dist = origin.distSqr(start);
                        if (dist < bestDist) {
                            bestDist = dist;
                            best = stretch.get();
                        }
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }

    /**
     * 指定アンカーから編成両数ぶんの連続空きレールを取る。
     */
    private static Optional<List<BlockPos>> findStretchFromAnchor(
            ServerLevel level,
            BlockPos anchor,
            boolean station,
            int length,
            Set<UUID> ignoreCarts
    ) {
        if (!level.isLoaded(anchor) || !isMatchingRail(level, anchor, station)) {
            return Optional.empty();
        }
        if (isCartOnRail(level, anchor, ignoreCarts)) {
            return Optional.empty();
        }
        if (length <= 1) {
            return Optional.of(List.of(anchor));
        }
        List<BlockPos> best = null;
        for (Vec3 dir : stretchDirections(level, anchor)) {
            Optional<List<BlockPos>> stretch = growStretch(level, anchor, dir, station, length, ignoreCarts);
            if (stretch.isPresent()) {
                best = stretch.get();
                break;
            }
        }
        return Optional.ofNullable(best);
    }

    private static List<Vec3> stretchDirections(ServerLevel level, BlockPos railPos) {
        BlockState state = level.getBlockState(railPos);
        RailShape shape = state.getBlock() instanceof BaseRailBlock rail
                ? rail.getRailDirection(state, level, railPos, null)
                : RailShape.NORTH_SOUTH;
        Vec3 tangent = RailPathAnalyzer.tangentFor(shape, new Vec3(0.0D, 0.0D, 1.0D), railPos, Vec3.atCenterOf(railPos));
        List<Vec3> dirs = new ArrayList<>(2);
        dirs.add(tangent);
        dirs.add(tangent.scale(-1.0D));
        return dirs;
    }

    private static Optional<List<BlockPos>> growStretch(
            ServerLevel level,
            BlockPos start,
            Vec3 direction,
            boolean station,
            int length,
            Set<UUID> ignoreCarts
    ) {
        List<BlockPos> out = new ArrayList<>(length);
        out.add(start);
        BlockPos current = start;
        Vec3 travel = direction.lengthSqr() < 1.0E-6D ? new Vec3(0.0D, 0.0D, 1.0D) : direction.normalize();
        while (out.size() < length) {
            BlockState state = level.getBlockState(current);
            RailShape shape = state.getBlock() instanceof BaseRailBlock rail
                    ? rail.getRailDirection(state, level, current, null)
                    : RailShape.NORTH_SOUTH;
            BlockPos next = RailPathAnalyzer.neighborRail(level, current, shape, travel, null);
            if (next == null || !isMatchingRail(level, next, station)) {
                return Optional.empty();
            }
            if (isCartOnRail(level, next, ignoreCarts) || out.contains(next)) {
                return Optional.empty();
            }
            // 次レールへ向かう向きを更新する
            travel = Vec3.atCenterOf(next).subtract(Vec3.atCenterOf(current));
            if (travel.lengthSqr() < 1.0E-6D) {
                return Optional.empty();
            }
            travel = travel.normalize();
            out.add(next);
            current = next;
        }
        return Optional.of(out);
    }

    private static boolean isMatchingRail(ServerLevel level, BlockPos pos, boolean station) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return station ? state.is(ModBlocks.STATION_RAIL.get()) : state.is(ModBlocks.STABLING_RAIL.get());
    }

    private static void placeConsistOnRails(
            ServerLevel level,
            List<ShinMineCartEntity> consist,
            List<BlockPos> stretch
    ) {
        if (consist.isEmpty() || stretch.size() < consist.size()) {
            return;
        }
        Vec3 heading;
        if (stretch.size() >= 2) {
            heading = Vec3.atCenterOf(stretch.get(1)).subtract(Vec3.atCenterOf(stretch.get(0)));
        } else {
            BlockState state = level.getBlockState(stretch.get(0));
            RailShape shape = state.getBlock() instanceof BaseRailBlock rail
                    ? rail.getRailDirection(state, level, stretch.get(0), consist.get(0))
                    : RailShape.NORTH_SOUTH;
            heading = RailPathAnalyzer.tangentFor(
                    shape,
                    consist.get(0).heading(),
                    stretch.get(0),
                    Vec3.atCenterOf(stretch.get(0))
            );
        }
        if (heading.lengthSqr() < 1.0E-6D) {
            heading = new Vec3(0.0D, 0.0D, 1.0D);
        } else {
            heading = heading.normalize();
        }
        for (int i = 0; i < consist.size(); i++) {
            placeCartOnRail(level, consist.get(i), stretch.get(i), heading);
        }
    }

    private static void placeCartOnRail(
            ServerLevel level,
            ShinMineCartEntity cart,
            BlockPos dest,
            Vec3 heading
    ) {
        BlockState railState = level.getBlockState(dest);
        RailShape shape = railState.getBlock() instanceof BaseRailBlock rail
                ? rail.getRailDirection(railState, level, dest, cart)
                : RailShape.NORTH_SOUTH;
        double yOffset = shape.isAscending() ? 0.5D : 0.0625D;
        cart.setPos(dest.getX() + 0.5D, dest.getY() + yOffset, dest.getZ() + 0.5D);
        cart.resetForPlacement(heading);
        cart.setDriveSpeed(0.0D);
        cart.setMasconNotch(0);
        cart.setDriveMode(DriveMode.MANUAL);
        cart.setDeltaMovement(Vec3.ZERO);
        cart.hasImpulse = true;
        cart.syncDriveData();
    }

    private static boolean isCartOnRail(ServerLevel level, BlockPos railPos, Set<UUID> ignoreCarts) {
        AABB box = new AABB(railPos).inflate(0.2D, 0.6D, 0.2D);
        return level.getEntitiesOfClass(
                ShinMineCartEntity.class,
                box,
                cart -> cart.isAlive() && (ignoreCarts == null || !ignoreCarts.contains(cart.getUUID()))
        ).stream().findAny().isPresent();
    }
}
