package com.coffin299.shinminecart.physics;

/**
 * 自動運転の状態。
 */
public enum DriveState {
    IDLE,
    ACCELERATING,
    CRUISING,
    COASTING,
    BRAKING,
    EMERGENCY,
    STOPPED;

    public static DriveState byId(int id) {
        DriveState[] values = values();
        if (id < 0 || id >= values.length) {
            return STOPPED;
        }
        return values[id];
    }
}
