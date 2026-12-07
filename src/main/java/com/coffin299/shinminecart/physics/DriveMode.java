package com.coffin299.shinminecart.physics;

/**
 * 自動運転と手動運転の切替状態。
 */
public enum DriveMode {
    AUTO,
    MANUAL;

    public static DriveMode byId(int id) {
        DriveMode[] values = values();
        if (id < 0 || id >= values.length) {
            return MANUAL;
        }
        return values[id];
    }

    public DriveMode toggle() {
        return this == AUTO ? MANUAL : AUTO;
    }
}
