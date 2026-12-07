package com.coffin299.shinminecart.physics;

import com.coffin299.shinminecart.config.ServerConfig;

/**
 * 乗車状態と障害から目標速度と加速度を決める。
 */
public final class AutoDriveController {
    private AutoDriveController() {
    }

    public record DriveCommand(double targetSpeed, double acceleration, DriveState state, boolean cruising) {
    }

    /**
     * 1tick 分の運転指令を計算する。
     */
    public static DriveCommand compute(
            double currentSpeed,
            boolean occupied,
            boolean railConnected,
            boolean blocked,
            boolean unloadedAhead,
            int coastTicks,
            DriveMode driveMode,
            int masconNotch,
            boolean emergencyBrake
    ) {
        double maxSpeed = ServerConfig.CONFIG.maxSpeed.get();
        double accel = ServerConfig.CONFIG.acceleration.get();
        double emptyDecel = ServerConfig.CONFIG.emptyCartDeceleration.get();
        boolean occupiedOnly = ServerConfig.CONFIG.occupiedOnly.get();

        if (occupied && emergencyBrake) {
            // スペース押下中は緊急減速する
            double emergency = ServerConfig.CONFIG.emergencyDeceleration.get();
            if (currentSpeed <= 0.01D) {
                return new DriveCommand(0.0D, 0.0D, DriveState.STOPPED, false);
            }
            return new DriveCommand(0.0D, -emergency, DriveState.EMERGENCY, false);
        }

        if (!railConnected || blocked || unloadedAhead) {
            // 走行不能なら安全減速
            double next = Math.max(0.0D, currentSpeed - emptyDecel / 20.0D * 2.0D);
            DriveState state = next <= 0.01D ? DriveState.STOPPED : DriveState.BRAKING;
            return new DriveCommand(0.0D, -emptyDecel * 2.0D, state, false);
        }

        if (occupied && driveMode == DriveMode.MANUAL) {
            // 手動時はマスコン段の目標速度へ寄せる
            double target = Math.min(maxSpeed, Mascon.targetSpeed(masconNotch));
            if (currentSpeed + 0.05D < target) {
                return new DriveCommand(target, accel, DriveState.ACCELERATING, false);
            }
            if (currentSpeed - 0.05D > target) {
                if (target <= 0.01D && currentSpeed <= 0.01D) {
                    return new DriveCommand(0.0D, 0.0D, DriveState.STOPPED, false);
                }
                return new DriveCommand(target, -emptyDecel * 2.0D, DriveState.BRAKING, false);
            }
            if (target <= 0.01D) {
                return new DriveCommand(0.0D, 0.0D, DriveState.STOPPED, false);
            }
            return new DriveCommand(target, 0.0D, DriveState.CRUISING, true);
        }

        boolean shouldDrive = occupied || !occupiedOnly;
        if (shouldDrive) {
            if (currentSpeed + 0.05D >= maxSpeed) {
                // 最高速到達後は巡航
                return new DriveCommand(maxSpeed, 0.0D, DriveState.CRUISING, true);
            }
            return new DriveCommand(maxSpeed, accel, DriveState.ACCELERATING, false);
        }

        if (coastTicks < 20 && currentSpeed > 0.05D) {
            // 降車直後は短い惰性
            return new DriveCommand(currentSpeed, 0.0D, DriveState.COASTING, false);
        }

        if (currentSpeed <= 0.01D) {
            return new DriveCommand(0.0D, 0.0D, DriveState.STOPPED, false);
        }
        return new DriveCommand(0.0D, -emptyDecel, DriveState.BRAKING, false);
    }

    /**
     * 現在速度を指令へ近づける。単位は blocks/s。
     */
    public static double integrate(double currentSpeed, DriveCommand command) {
        double dt = 1.0D / 20.0D;
        double next = currentSpeed + command.acceleration() * dt;
        if (command.acceleration() >= 0.0D) {
            next = Math.min(next, command.targetSpeed());
        } else {
            next = Math.max(next, command.targetSpeed());
        }
        return Math.max(0.0D, next);
    }
}
