package com.coffin299.shinminecart.physics;

import com.coffin299.shinminecart.config.ServerConfig;

/**
 * 手動運転のマスコン段。速度は 8 blocks/s 刻み。
 */
public final class Mascon {
    public static final int STEP = 8;

    private Mascon() {
    }

    /**
     * 設定最高速から最大ノッチを求める。
     */
    public static int maxNotch() {
        return Math.max(1, (int) Math.round(ServerConfig.CONFIG.maxSpeed.get() / STEP));
    }

    public static int clamp(int notch) {
        return Math.max(0, Math.min(maxNotch(), notch));
    }

    public static double targetSpeed(int notch) {
        return clamp(notch) * (double) STEP;
    }

    /**
     * 現在速度を最寄りの 8 の倍数ノッチへ寄せる。
     */
    public static int fromSpeed(double speed) {
        return clamp((int) Math.round(speed / STEP));
    }
}
