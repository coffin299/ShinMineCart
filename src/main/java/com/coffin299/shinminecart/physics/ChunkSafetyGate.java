package com.coffin299.shinminecart.physics;

import com.coffin299.shinminecart.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 未ロードチャンクへの侵入を防ぐ。強制ロードは行わない。
 */
public final class ChunkSafetyGate {
    private ChunkSafetyGate() {
    }

    /**
     * 指定座標のチャンクが既にロード済みか判定する。
     */
    public static boolean isLoaded(Level level, BlockPos pos) {
        // 強制ロードせず、既に存在するチャンクだけを見る
        return level.isLoaded(pos);
    }

    /**
     * 進行方向を先読みし、未ロード領域が近いか返す。
     */
    public static boolean unloadedAhead(Level level, Vec3 position, Vec3 tangent, double speedBlocksPerSecond) {
        if (!ServerConfig.CONFIG.preventUnloadedChunkEntry.get()) {
            return false;
        }
        Vec3 dir = tangent.lengthSqr() < 1.0E-6D ? new Vec3(0.0D, 0.0D, 1.0D) : tangent.normalize();
        double look = Math.max(8.0D, speedBlocksPerSecond * 0.35D);
        int steps = Math.max(4, (int) Math.ceil(look / 2.0D));
        for (int i = 1; i <= steps; i++) {
            Vec3 sample = position.add(dir.scale(i * (look / steps)));
            BlockPos pos = BlockPos.containing(sample);
            if (!isLoaded(level, pos)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 次の移動先が未ロードなら true。
     */
    public static boolean wouldEnterUnloaded(Level level, Vec3 next) {
        if (!ServerConfig.CONFIG.preventUnloadedChunkEntry.get()) {
            return false;
        }
        return !isLoaded(level, BlockPos.containing(next));
    }
}
