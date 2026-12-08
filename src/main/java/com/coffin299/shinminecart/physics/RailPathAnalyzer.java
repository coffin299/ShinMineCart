package com.coffin299.shinminecart.physics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * バニラレール形状を解析し、接線・曲率・次位置を返す。
 */
public final class RailPathAnalyzer {
    private RailPathAnalyzer() {
    }

    public record RailSample(
            BlockPos railPos,
            RailShape shape,
            Vec3 snapped,
            Vec3 tangent,
            double curvature,
            boolean connected
    ) {
    }

    /**
     * カート位置からレールを探す。未ロードなら空。
     */
    public static Optional<BlockPos> findRail(Level level, Vec3 pos) {
        BlockPos base = BlockPos.containing(pos.x, pos.y, pos.z);
        // 坂の上下遷移で Y がずれるため近傍を広く探す
        BlockPos[] candidates = new BlockPos[]{
                base,
                base.below(),
                base.above(),
                base.below(2),
                base.above(2)
        };
        for (BlockPos candidate : candidates) {
            if (isRail(level, candidate)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    public static boolean isRail(Level level, BlockPos pos) {
        if (!ChunkSafetyGate.isLoaded(level, pos)) {
            return false;
        }
        return level.getBlockState(pos).is(BlockTags.RAILS);
    }

    /**
     * 現在位置のレールサンプルを作る。
     */
    public static RailSample sample(Level level, Vec3 pos, Vec3 heading, AbstractMinecart cart) {
        Optional<BlockPos> railPos = findRail(level, pos);
        if (railPos.isEmpty()) {
            return new RailSample(BlockPos.containing(pos), RailShape.NORTH_SOUTH, pos, heading, 0.0D, false);
        }
        BlockPos at = railPos.get();
        BlockState state = level.getBlockState(at);
        RailShape shape = readShape(level, at, state, cart);
        Vec3 tangent = tangentFor(shape, heading, at, pos);
        Vec3 snapped = snapToRail(at, shape, pos, tangent);
        // 坂は曲率制限の対象にしない
        double curvature = isCurve(shape) ? 1.0D / 0.5D : 0.0D;
        boolean connected = hasExit(level, at, shape, tangent, cart);
        return new RailSample(at, shape, snapped, tangent, curvature, connected);
    }

    /**
     * 先読みしてカーブ曲率の最大を返す。
     */
    public static double lookAheadCurvature(Level level, Vec3 pos, Vec3 heading, AbstractMinecart cart, double distance) {
        double max = sample(level, pos, heading, cart).curvature();
        Vec3 cursor = pos;
        Vec3 travel = heading;
        double remain = Math.max(0.0D, distance);
        while (remain > 1.0E-4D) {
            double step = Math.min(0.5D, remain);
            cursor = advance(level, cursor, travel, step, cart);
            RailSample sample = sample(level, cursor, travel, cart);
            travel = sample.tangent();
            max = Math.max(max, sample.curvature());
            remain -= step;
        }
        return max;
    }

    /**
     * 進行方向の未作動パワードレールまでのおおよその距離。無ければ -1。
     */
    public static double lookAheadUnpoweredPoweredRail(
            Level level,
            Vec3 pos,
            Vec3 heading,
            AbstractMinecart cart,
            double maxDistance
    ) {
        RailSample current = sample(level, pos, heading, cart);
        if (isUnpoweredPoweredRail(level, current.railPos())) {
            // 直下にあれば停車指標は 0
            return 0.0D;
        }
        Vec3 cursor = pos;
        Vec3 travel = heading.lengthSqr() < 1.0E-6D ? current.tangent() : heading.normalize();
        double traveled = 0.0D;
        BlockPos lastRail = current.connected() ? current.railPos() : null;
        double remain = Math.max(0.0D, maxDistance);
        while (remain > 1.0E-4D) {
            double step = Math.min(0.5D, remain);
            Vec3 next = advance(level, cursor, travel, step, cart);
            if (next.distanceToSqr(cursor) < 1.0E-8D) {
                break;
            }
            traveled += cursor.distanceTo(next);
            cursor = next;
            RailSample sample = sample(level, cursor, travel, cart);
            travel = sample.tangent();
            if (sample.connected() && (lastRail == null || !sample.railPos().equals(lastRail))) {
                lastRail = sample.railPos();
                if (isUnpoweredPoweredRail(level, lastRail)) {
                    // レール中心までの概算距離を返す
                    return Math.max(0.0D, traveled);
                }
            }
            remain -= step;
        }
        return -1.0D;
    }

    /**
     * バニラの未作動パワードレールか判定する。アクティベーターは除外する。
     */
    public static boolean isUnpoweredPoweredRail(Level level, BlockPos pos) {
        if (!ChunkSafetyGate.isLoaded(level, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.POWERED_RAIL)) {
            return false;
        }
        return !state.getValue(PoweredRailBlock.POWERED);
    }

    /**
     * サブステップ分だけレールに沿って進めた位置を返す。
     */
    public static Vec3 advance(Level level, Vec3 pos, Vec3 heading, double distance, AbstractMinecart cart) {
        RailSample sample = sample(level, pos, heading, cart);
        if (!sample.connected() && findRail(level, pos).isEmpty()) {
            return pos;
        }
        if (isCurve(sample.shape())) {
            // カーブは円弧に沿って進める
            return advanceOnCurve(level, sample, heading, distance, cart);
        }
        Vec3 tangent = sample.tangent();
        Vec3 next = sample.snapped().add(tangent.scale(distance));
        Optional<BlockPos> currentRail = findRail(level, sample.snapped());
        Optional<BlockPos> nextRail = findRail(level, next);
        if (currentRail.isPresent() && (nextRail.isEmpty() || shouldPreferNeighbor(sample, nextRail.get(), tangent))) {
            // ブロック境界や坂の上下で次レールを出口方向から探す
            BlockPos exit = neighborRail(level, currentRail.get(), sample.shape(), tangent, cart);
            if (exit != null) {
                nextRail = Optional.of(exit);
                next = snapToRail(exit, readShape(level, exit, level.getBlockState(exit), cart), next, tangent);
            }
        }
        if (nextRail.isPresent()) {
            BlockPos at = nextRail.get();
            RailShape shape = readShape(level, at, level.getBlockState(at), cart);
            Vec3 nextTangent = tangentFor(shape, tangent, at, next);
            return snapToRail(at, shape, next, nextTangent);
        }
        return next;
    }

    /**
     * 坂の端では同じレールに張り付かず、隣接へ移す。
     */
    private static boolean shouldPreferNeighbor(RailSample sample, BlockPos nextRail, Vec3 tangent) {
        if (!sample.shape().isAscending() || !nextRail.equals(sample.railPos())) {
            return false;
        }
        Vec3 local = sample.snapped().subtract(sample.railPos().getX(), sample.railPos().getY(), sample.railPos().getZ());
        double progress = switch (sample.shape()) {
            case ASCENDING_EAST -> local.x;
            case ASCENDING_WEST -> 1.0D - local.x;
            case ASCENDING_NORTH -> 1.0D - local.z;
            case ASCENDING_SOUTH -> local.z;
            default -> 0.5D;
        };
        // 上りなら高端、下りなら低端で次レールを優先する
        if (tangent.y > 0.0D) {
            return progress >= 0.85D;
        }
        return progress <= 0.15D;
    }

    public static RailShape readShape(Level level, BlockPos pos, BlockState state, AbstractMinecart cart) {
        if (state.getBlock() instanceof BaseRailBlock rail) {
            return rail.getRailDirection(state, level, pos, cart);
        }
        return RailShape.NORTH_SOUTH;
    }

    public static Vec3 tangentFor(RailShape shape, Vec3 heading) {
        return tangentFor(shape, heading, BlockPos.ZERO, Vec3.ZERO);
    }

    public static Vec3 tangentFor(RailShape shape, Vec3 heading, BlockPos railPos, Vec3 pos) {
        Vec3 preferred = heading.horizontalDistanceSqr() < 1.0E-6D && Math.abs(heading.y) < 1.0E-6D
                ? defaultTangent(shape)
                : heading.normalize();
        return switch (shape) {
            case NORTH_SOUTH -> preferred.z >= 0.0D ? new Vec3(0.0D, 0.0D, 1.0D) : new Vec3(0.0D, 0.0D, -1.0D);
            case EAST_WEST -> preferred.x >= 0.0D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(-1.0D, 0.0D, 0.0D);
            case ASCENDING_EAST -> preferred.x >= 0.0D
                    ? new Vec3(1.0D, 1.0D, 0.0D).normalize()
                    : new Vec3(-1.0D, -1.0D, 0.0D).normalize();
            case ASCENDING_WEST -> preferred.x <= 0.0D
                    ? new Vec3(-1.0D, 1.0D, 0.0D).normalize()
                    : new Vec3(1.0D, -1.0D, 0.0D).normalize();
            case ASCENDING_NORTH -> preferred.z <= 0.0D
                    ? new Vec3(0.0D, 1.0D, -1.0D).normalize()
                    : new Vec3(0.0D, -1.0D, 1.0D).normalize();
            case ASCENDING_SOUTH -> preferred.z >= 0.0D
                    ? new Vec3(0.0D, 1.0D, 1.0D).normalize()
                    : new Vec3(0.0D, -1.0D, -1.0D).normalize();
            case SOUTH_EAST, SOUTH_WEST, NORTH_WEST, NORTH_EAST -> curveTangent(shape, preferred, railPos, pos);
        };
    }

    private static Vec3 defaultTangent(RailShape shape) {
        return switch (shape) {
            case EAST_WEST, ASCENDING_EAST, ASCENDING_WEST -> new Vec3(1.0D, 0.0D, 0.0D);
            default -> new Vec3(0.0D, 0.0D, 1.0D);
        };
    }

    private static Vec3 curveTangent(RailShape shape, Vec3 heading, BlockPos railPos, Vec3 pos) {
        Vec3 center = curveCenter(shape, railPos);
        double dx = pos.x - center.x;
        double dz = pos.z - center.z;
        if (dx * dx + dz * dz < 1.0E-6D) {
            return curveExitTangent(shape, heading);
        }
        // 半径方向に直交する接線を進行向きへ合わせる
        Vec3 left = new Vec3(-dz, 0.0D, dx).normalize();
        Vec3 right = left.scale(-1.0D);
        return heading.dot(left) >= heading.dot(right) ? left : right;
    }

    private static Vec3 curveExitTangent(RailShape shape, Vec3 heading) {
        Vec3i[] exits = exits(shape);
        Vec3 a = new Vec3(exits[0].getX(), 0.0D, exits[0].getZ());
        Vec3 b = new Vec3(exits[1].getX(), 0.0D, exits[1].getZ());
        Vec3 chosen = heading.dot(a) >= heading.dot(b) ? a : b;
        if (chosen.lengthSqr() < 1.0E-6D) {
            chosen = a;
        }
        return chosen.normalize();
    }

    private static Vec3 advanceOnCurve(Level level, RailSample sample, Vec3 heading, double distance, AbstractMinecart cart) {
        Vec3 center = curveCenter(sample.shape(), sample.railPos());
        Vec3 snapped = sample.snapped();
        double dx = snapped.x - center.x;
        double dz = snapped.z - center.z;
        double radius = Math.max(0.5D, Math.sqrt(dx * dx + dz * dz));
        double angle = Math.atan2(dz, dx);
        Vec3 tangent = sample.tangent();
        // 接線方向へ角度を進める
        double cross = dx * tangent.z - dz * tangent.x;
        double signed = (cross >= 0.0D ? 1.0D : -1.0D) * (distance / radius);
        double nextAngle = angle + signed;
        Vec3 next = new Vec3(
                center.x + Math.cos(nextAngle) * 0.5D,
                sample.railPos().getY() + 0.0625D,
                center.z + Math.sin(nextAngle) * 0.5D
        );
        Optional<BlockPos> nextRail = findRail(level, next);
        if (nextRail.isEmpty()) {
            BlockPos exit = neighborRail(level, sample.railPos(), sample.shape(), tangent, cart);
            if (exit != null) {
                RailShape shape = readShape(level, exit, level.getBlockState(exit), cart);
                Vec3 nextTangent = tangentFor(shape, tangent, exit, next);
                return snapToRail(exit, shape, next, nextTangent);
            }
        }
        if (nextRail.isPresent() && !nextRail.get().equals(sample.railPos())) {
            BlockPos at = nextRail.get();
            RailShape shape = readShape(level, at, level.getBlockState(at), cart);
            Vec3 nextTangent = tangentFor(shape, tangent, at, next);
            return snapToRail(at, shape, next, nextTangent);
        }
        return next;
    }

    private static Vec3 curveCenter(RailShape shape, BlockPos railPos) {
        return switch (shape) {
            case SOUTH_EAST -> new Vec3(railPos.getX() + 1.0D, railPos.getY(), railPos.getZ() + 1.0D);
            case SOUTH_WEST -> new Vec3(railPos.getX(), railPos.getY(), railPos.getZ() + 1.0D);
            case NORTH_WEST -> new Vec3(railPos.getX(), railPos.getY(), railPos.getZ());
            case NORTH_EAST -> new Vec3(railPos.getX() + 1.0D, railPos.getY(), railPos.getZ());
            default -> new Vec3(railPos.getX() + 0.5D, railPos.getY(), railPos.getZ() + 0.5D);
        };
    }

    private static Vec3 snapToRail(BlockPos railPos, RailShape shape, Vec3 pos, Vec3 tangent) {
        double x = pos.x;
        double z = pos.z;
        double y = railPos.getY() + 0.0625D;
        double localX = x - railPos.getX();
        double localZ = z - railPos.getZ();
        switch (shape) {
            case NORTH_SOUTH, ASCENDING_NORTH, ASCENDING_SOUTH -> x = railPos.getX() + 0.5D;
            case EAST_WEST, ASCENDING_EAST, ASCENDING_WEST -> z = railPos.getZ() + 0.5D;
            case SOUTH_EAST -> {
                Vec3 snapped = snapArc(x, z, railPos.getX() + 1.0D, railPos.getZ() + 1.0D);
                x = snapped.x;
                z = snapped.z;
            }
            case SOUTH_WEST -> {
                Vec3 snapped = snapArc(x, z, railPos.getX(), railPos.getZ() + 1.0D);
                x = snapped.x;
                z = snapped.z;
            }
            case NORTH_WEST -> {
                Vec3 snapped = snapArc(x, z, railPos.getX(), railPos.getZ());
                x = snapped.x;
                z = snapped.z;
            }
            case NORTH_EAST -> {
                Vec3 snapped = snapArc(x, z, railPos.getX() + 1.0D, railPos.getZ());
                x = snapped.x;
                z = snapped.z;
            }
        }
        if (shape.isAscending()) {
            double t = switch (shape) {
                case ASCENDING_EAST -> localX;
                case ASCENDING_WEST -> 1.0D - localX;
                case ASCENDING_NORTH -> 1.0D - localZ;
                case ASCENDING_SOUTH -> localZ;
                default -> 0.0D;
            };
            t = Math.max(0.0D, Math.min(1.0D, t));
            y = railPos.getY() + 0.0625D + t;
        }
        return new Vec3(x, y, z);
    }

    private static Vec3 snapArc(double x, double z, double cx, double cz) {
        double dx = x - cx;
        double dz = z - cz;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-4D) {
            return new Vec3(cx - 0.5D, 0.0D, cz);
        }
        double radius = 0.5D;
        return new Vec3(cx + dx / len * radius, 0.0D, cz + dz / len * radius);
    }

    public static boolean isCurve(RailShape shape) {
        return shape == RailShape.SOUTH_EAST
                || shape == RailShape.SOUTH_WEST
                || shape == RailShape.NORTH_WEST
                || shape == RailShape.NORTH_EAST;
    }

    private static boolean hasExit(Level level, BlockPos railPos, RailShape shape, Vec3 tangent, AbstractMinecart cart) {
        return neighborRail(level, railPos, shape, tangent, cart) != null
                || neighborRail(level, railPos, shape, tangent.scale(-1.0D), cart) != null;
    }

    /**
     * 進行方向の隣接レールを探す。坂の上下も見る。
     */
    public static BlockPos neighborRail(Level level, BlockPos railPos, RailShape shape, Vec3 tangent, AbstractMinecart cart) {
        Direction dir = Direction.getNearest(tangent.x, 0.0D, tangent.z);
        BlockPos ahead = railPos.relative(dir);
        // 坂の出口は上下 1 段のレールも候補にする
        BlockPos[] candidates = new BlockPos[]{
                ahead,
                ahead.above(),
                ahead.below(),
                railPos.above(),
                railPos.below()
        };
        BlockPos best = null;
        double bestScore = -1.0D;
        Vec3 travel = tangent.lengthSqr() < 1.0E-6D ? defaultTangent(shape) : tangent.normalize();
        for (BlockPos candidate : candidates) {
            if (!isRail(level, candidate) || candidate.equals(railPos)) {
                continue;
            }
            RailShape nextShape = readShape(level, candidate, level.getBlockState(candidate), cart);
            Vec3 nextTangent = tangentFor(nextShape, travel, candidate, Vec3.atCenterOf(candidate));
            double score = nextTangent.dot(travel);
            // 高さ差がある坂遷移は少し加点する
            if (candidate.getY() != railPos.getY()) {
                score += 0.05D;
            }
            if (score > bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }

    public static Vec3i[] exits(RailShape shape) {
        return switch (shape) {
            case NORTH_SOUTH -> new Vec3i[]{new Vec3i(0, 0, -1), new Vec3i(0, 0, 1)};
            case EAST_WEST -> new Vec3i[]{new Vec3i(-1, 0, 0), new Vec3i(1, 0, 0)};
            case ASCENDING_EAST -> new Vec3i[]{new Vec3i(-1, 0, 0), new Vec3i(1, 1, 0)};
            case ASCENDING_WEST -> new Vec3i[]{new Vec3i(1, 0, 0), new Vec3i(-1, 1, 0)};
            case ASCENDING_NORTH -> new Vec3i[]{new Vec3i(0, 0, 1), new Vec3i(0, 1, -1)};
            case ASCENDING_SOUTH -> new Vec3i[]{new Vec3i(0, 0, -1), new Vec3i(0, 1, 1)};
            case SOUTH_EAST -> new Vec3i[]{new Vec3i(0, 0, 1), new Vec3i(1, 0, 0)};
            case SOUTH_WEST -> new Vec3i[]{new Vec3i(0, 0, 1), new Vec3i(-1, 0, 0)};
            case NORTH_WEST -> new Vec3i[]{new Vec3i(0, 0, -1), new Vec3i(-1, 0, 0)};
            case NORTH_EAST -> new Vec3i[]{new Vec3i(0, 0, -1), new Vec3i(1, 0, 0)};
        };
    }

    /**
     * 曲率から許容速度を出す。カーブでも極端に落とさない。
     */
    public static double curveLimitedSpeed(double requested, double curvature) {
        if (curvature <= 1.0E-4D) {
            return requested;
        }
        double radius = 1.0D / curvature;
        double limited = Math.sqrt(2048.0D * radius);
        double floor = Math.min(requested, 48.0D);
        return Math.min(requested, Math.max(floor, limited));
    }
}
