package com.coffin299.shinminecart.physics;

import com.coffin299.shinminecart.config.ServerConfig;
import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * サーバー側の独自物理。バニラのレール移動とは独立して動かす。
 */
public final class CartPhysicsEngine {
    private CartPhysicsEngine() {
    }

    /**
     * 1tick のサーバー物理を進める。編成は制御車だけが動かす。
     */
    public static void serverTick(ShinMineCartEntity cart) {
        long time = cart.level().getGameTime();
        if (cart.consistHandledTick() == time) {
            // 同じ編成は 1tick に一度だけ処理する
            return;
        }
        ShinMineCartEntity control = CartCoupling.controlCart(cart);
        for (ShinMineCartEntity member : CartCoupling.chain(control)) {
            member.setConsistHandledTick(time);
        }
        tickControl(control);
        CartCoupling.placeFollowers(control);
    }

    private static void tickControl(ShinMineCartEntity cart) {
        if (!ServerConfig.CONFIG.railFollowing.get()) {
            // 追従無効なら安全停止
            cart.setDriveSpeed(0.0D);
            cart.setDriveState(DriveState.STOPPED);
            cart.setRailConnected(false);
            cart.setDeltaMovement(Vec3.ZERO);
            cart.syncDriveData();
            return;
        }

        Vec3 travel = cart.travelHeading();
        RailPathAnalyzer.RailSample sample = RailPathAnalyzer.sample(
                cart.level(),
                cart.position(),
                travel,
                cart
        );
        boolean connected = sample.connected() || RailPathAnalyzer.findRail(cart.level(), cart.position()).isPresent();
        cart.setRailConnected(connected);

        boolean unloadedAhead = ChunkSafetyGate.unloadedAhead(
                cart.level(),
                cart.position(),
                sample.tangent(),
                cart.driveSpeed()
        );
        boolean blocked = cart.blockedTicks() > 0;
        boolean occupied = CartCoupling.consistOccupied(cart);
        // 乗車直後の残留マスコン入力を落とす
        cart.tickMasconInputLock();
        // 中間車に乗っているだけなら加速減速できない
        DriveMode mode = cart.canOperateDrive() ? cart.driveMode() : DriveMode.MANUAL;
        int notch = cart.canOperateDrive() && !cart.masconInputLocked() ? cart.masconNotch() : 0;
        if (cart.masconInputLocked()) {
            cart.setMasconNotch(0);
        }
        AutoDriveController.DriveCommand command = AutoDriveController.compute(
                cart.driveSpeed(),
                occupied,
                connected,
                blocked,
                unloadedAhead,
                cart.coastTicks(),
                mode,
                notch,
                CartCoupling.consistEmergency(cart)
        );

        double targetCap = ServerConfig.CONFIG.maxSpeed.get();
        if (ServerConfig.CONFIG.curveSpeedLimit.get()) {
            double look = Math.max(2.0D, cart.driveSpeed() / 20.0D * 2.0D);
            double curvature = RailPathAnalyzer.lookAheadCurvature(
                    cart.level(),
                    cart.position(),
                    sample.tangent(),
                    cart,
                    look
            );
            targetCap = RailPathAnalyzer.curveLimitedSpeed(targetCap, curvature);
        }
        double nextSpeed = AutoDriveController.integrate(cart.driveSpeed(), command);
        nextSpeed = Math.min(nextSpeed, targetCap);
        cart.setDriveSpeed(nextSpeed);
        cart.setDriveAcceleration(command.acceleration());
        cart.setDriveState(command.state());
        cart.setCruising(command.cruising() && nextSpeed + 0.05D >= targetCap);
        if (ServerConfig.CONFIG.stopMarkerEnabled.get()) {
            // 未作動パワードレールまでの概算距離を停車指標にする
            cart.setStopMarkerDistance(RailPathAnalyzer.lookAheadUnpoweredPoweredRail(
                    cart.level(),
                    cart.position(),
                    sample.tangent(),
                    cart,
                    ServerConfig.CONFIG.stopMarkerLookAhead.get()
            ));
        } else {
            cart.setStopMarkerDistance(-1.0D);
        }

        if (!connected) {
            applyOffRail(cart, nextSpeed);
            cart.syncDriveData();
            return;
        }

        cart.setPos(sample.snapped().x, sample.snapped().y, sample.snapped().z);
        Vec3 tangent = sample.tangent();
        cart.setTravelHeading(tangent);

        double remaining = nextSpeed / 20.0D;
        double substep = ServerConfig.CONFIG.substepDistance.get();
        int maxSubsteps = ServerConfig.CONFIG.maxSubsteps.get();
        int used = 0;
        boolean hit = false;
        while (remaining > 1.0E-4D && used < maxSubsteps) {
            double step = Math.min(substep, remaining);
            Vec3 current = cart.position();
            Vec3 planned = RailPathAnalyzer.advance(cart.level(), current, cart.travelHeading(), step, cart);
            if (ChunkSafetyGate.wouldEnterUnloaded(cart.level(), planned)) {
                // 未ロード手前で止める
                nextSpeed = 0.0D;
                cart.setDriveSpeed(0.0D);
                cart.setDriveState(DriveState.STOPPED);
                break;
            }
            Vec3 desired = planned.subtract(current);
            // 坂では支持ブロックと AABB が交差するためレール専用移動を使う
            SweptCollision.CollisionResult result = SweptCollision.moveOnRail(cart, desired);
            if (result.blocked()) {
                hit = true;
                cart.setDriveSpeed(0.0D);
                cart.setDriveState(DriveState.BRAKING);
                break;
            }
            // レール接線を進行方向として維持する
            RailPathAnalyzer.RailSample after = RailPathAnalyzer.sample(
                    cart.level(),
                    cart.position(),
                    cart.travelHeading(),
                    cart
            );
            if (after.connected() || RailPathAnalyzer.findRail(cart.level(), cart.position()).isPresent()) {
                cart.setTravelHeading(after.tangent());
            } else if (result.applied().lengthSqr() > 1.0E-8D) {
                cart.setTravelHeading(result.applied().normalize());
            }
            remaining -= step;
            used++;
        }

        if (hit) {
            cart.setBlockedTicks(8);
        } else if (cart.blockedTicks() > 0) {
            cart.setBlockedTicks(cart.blockedTicks() - 1);
        }

        if (!occupied) {
            cart.setCoastTicks(cart.coastTicks() + 1);
            // 空車に戻ったら次回乗車用に手動へ戻す
            cart.setDriveMode(DriveMode.MANUAL);
            cart.setMasconNotch(0);
            cart.setEmergencyBrake(false);
        } else {
            cart.setCoastTicks(0);
        }

        cart.setDeltaMovement(cart.travelHeading().scale(cart.driveSpeed() / 20.0D));
        notifyRailPass(cart);
        cart.syncDriveData();
    }

    private static void applyOffRail(ShinMineCartEntity cart, double speed) {
        Vec3 motion = cart.travelHeading().scale(speed / 20.0D).add(0.0D, -0.04D, 0.0D);
        SweptCollision.moveOffRail(cart, motion);
        cart.setDriveSpeed(Math.max(0.0D, speed - ServerConfig.CONFIG.emptyCartDeceleration.get() / 20.0D));
        if (cart.onGround() || cart.driveSpeed() < 0.05D) {
            cart.setDriveSpeed(0.0D);
            cart.setDriveState(DriveState.STOPPED);
        } else {
            cart.setDriveState(DriveState.BRAKING);
        }
        cart.setDeltaMovement(Vec3.ZERO);
    }

    private static void notifyRailPass(ShinMineCartEntity cart) {
        BlockPos pos = BlockPos.containing(cart.position());
        BlockState state = cart.level().getBlockState(pos);
        if (!(state.getBlock() instanceof BaseRailBlock) && cart.level().getBlockState(pos.below()).getBlock() instanceof BaseRailBlock) {
            pos = pos.below();
            state = cart.level().getBlockState(pos);
        }
        if (state.getBlock() instanceof BaseRailBlock rail) {
            rail.onMinecartPass(state, cart.level(), pos, cart);
        }
    }
}
