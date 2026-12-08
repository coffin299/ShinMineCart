package com.coffin299.shinminecart.physics;

import com.coffin299.shinminecart.config.ServerConfig;

import java.util.ArrayList;
import java.util.List;

/**
 * 手動運転のマスコン段。低速は 2 / 4、以降は 8 blocks/s 刻み。
 */
public final class Mascon {
    /** 低速ノッチ以降の粗刻み。 */
    public static final int STEP = 8;

    private Mascon() {
    }

    /**
     * 設定最高速からノッチ数（0 除く）を求める。
     */
    public static int maxNotch() {
        return Math.max(1, speeds().length - 1);
    }

    public static int clamp(int notch) {
        return Math.max(0, Math.min(maxNotch(), notch));
    }

    public static double targetSpeed(int notch) {
        double[] speeds = speeds();
        return speeds[clamp(notch)];
    }

    /**
     * 現在速度を最寄りのマスコン段へ寄せる。
     */
    public static int fromSpeed(double speed) {
        double[] speeds = speeds();
        int best = 0;
        double bestDiff = Double.MAX_VALUE;
        for (int i = 0; i < speeds.length; i++) {
            double diff = Math.abs(speeds[i] - speed);
            if (diff < bestDiff) {
                bestDiff = diff;
                best = i;
            }
        }
        return best;
    }

    /**
     * GUI 目盛に速度ラベルを出す段か。
     */
    public static boolean labelNotch(int notch) {
        double speed = targetSpeed(notch);
        if (speed <= 4.0D) {
            // 0 / 2 / 4 は必ず表示する
            return true;
        }
        return ((int) Math.round(speed)) % (STEP * 4) == 0;
    }

    /**
     * 0, 2, 4 のあと 8 刻みで最高速までの段表を作る。
     */
    private static double[] speeds() {
        double maxSpeed = Math.max(0.0D, ServerConfig.CONFIG.maxSpeed.get());
        List<Double> list = new ArrayList<>();
        list.add(0.0D);
        if (maxSpeed <= 0.0D) {
            return toArray(list);
        }
        if (maxSpeed < 2.0D) {
            list.add(maxSpeed);
            return toArray(list);
        }
        list.add(2.0D);
        if (maxSpeed < 4.0D) {
            if (maxSpeed > 2.0D) {
                list.add(maxSpeed);
            }
            return toArray(list);
        }
        list.add(4.0D);
        if (maxSpeed < (double) STEP) {
            if (maxSpeed > 4.0D) {
                list.add(maxSpeed);
            }
            return toArray(list);
        }
        // 8 から最高速未満まで STEP 刻みで積み、最後に最高速を足す
        for (int value = STEP; value < maxSpeed; value += STEP) {
            list.add((double) value);
        }
        if (list.get(list.size() - 1) + 1.0E-6D < maxSpeed) {
            list.add(maxSpeed);
        }
        return toArray(list);
    }

    private static double[] toArray(List<Double> list) {
        double[] speeds = new double[list.size()];
        for (int i = 0; i < list.size(); i++) {
            speeds[i] = list.get(i);
        }
        return speeds;
    }
}
