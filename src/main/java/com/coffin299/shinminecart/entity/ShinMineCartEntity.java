package com.coffin299.shinminecart.entity;

import com.coffin299.shinminecart.network.CartStatusPayload;
import com.coffin299.shinminecart.physics.CartPhysicsEngine;
import com.coffin299.shinminecart.physics.DriveMode;
import com.coffin299.shinminecart.physics.DriveState;
import com.coffin299.shinminecart.physics.Mascon;
import com.coffin299.shinminecart.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 専用高速トロッコ。サーバーが物理を権威管理する。
 */
public class ShinMineCartEntity extends AbstractMinecart {
    private static final EntityDataAccessor<Float> DATA_SPEED =
            SynchedEntityData.defineId(ShinMineCartEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ACCEL =
            SynchedEntityData.defineId(ShinMineCartEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(ShinMineCartEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_RAIL =
            SynchedEntityData.defineId(ShinMineCartEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_CRUISE =
            SynchedEntityData.defineId(ShinMineCartEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(ShinMineCartEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_NOTCH =
            SynchedEntityData.defineId(ShinMineCartEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_EMERGENCY =
            SynchedEntityData.defineId(ShinMineCartEntity.class, EntityDataSerializers.BOOLEAN);

    private double driveSpeed;
    private double driveAcceleration;
    private DriveState driveState = DriveState.STOPPED;
    private boolean railConnected;
    private boolean cruising;
    private DriveMode driveMode = DriveMode.MANUAL;
    // クライアント補間用。サーバー座標を権威として追従する
    private double clientLerpX;
    private double clientLerpY;
    private double clientLerpZ;
    private float clientLerpYRot;
    private float clientLerpXRot;
    private int clientLerpSteps;
    private int masconNotch;
    private boolean emergencyBrake;
    private Vec3 heading = new Vec3(0.0D, 0.0D, 1.0D);
    private int coastTicks;
    private int blockedTicks;

    public ShinMineCartEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    public ShinMineCartEntity(Level level, double x, double y, double z) {
        super(com.coffin299.shinminecart.registry.ModEntities.SHIN_MINECART.get(), level, x, y, z);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SPEED, 0.0F);
        builder.define(DATA_ACCEL, 0.0F);
        builder.define(DATA_STATE, DriveState.STOPPED.ordinal());
        builder.define(DATA_RAIL, false);
        builder.define(DATA_CRUISE, false);
        builder.define(DATA_MODE, DriveMode.MANUAL.ordinal());
        builder.define(DATA_NOTCH, 0);
        builder.define(DATA_EMERGENCY, false);
    }

    @Override
    public void tick() {
        // 描画補間の起点を現在座標へ進める
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
        // VehicleEntity の被弾表示だけ進め、バニラのレール移動は呼ばない
        if (this.getHurtTime() > 0) {
            this.setHurtTime(this.getHurtTime() - 1);
        }
        if (this.getDamage() > 0.0F) {
            this.setDamage(this.getDamage() - 1.0F);
        }
        this.baseTick();
        if (this.level().isClientSide) {
            // バニラ tick を呼ばないので、ここでサーバー座標へ補間する
            this.tickClientInterpolation();
            return;
        }
        CartPhysicsEngine.serverTick(this);
        // トラッカーへ毎 tick 位置更新を強制する
        this.hasImpulse = true;
    }

    /**
     * 乗車クライアントでもサーバー位置を無視しない。
     */
    @Override
    public boolean isControlledByLocalInstance() {
        return false;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        super.lerpTo(x, y, z, yRot, xRot, steps);
        this.clientLerpX = x;
        this.clientLerpY = y;
        this.clientLerpZ = z;
        this.clientLerpYRot = yRot;
        this.clientLerpXRot = xRot;
        // 高速時は遅れを減らすため短い補間にする
        this.clientLerpSteps = Math.max(1, Math.min(steps, 2));
    }

    /**
     * 受信したサーバー座標へ近づける。
     */
    private void tickClientInterpolation() {
        if (this.clientLerpSteps <= 0) {
            // 未受信なら前回座標を維持する
            return;
        }
        // 残りステップで目標座標へ等分する
        double nextX = this.getX() + (this.clientLerpX - this.getX()) / this.clientLerpSteps;
        double nextY = this.getY() + (this.clientLerpY - this.getY()) / this.clientLerpSteps;
        double nextZ = this.getZ() + (this.clientLerpZ - this.getZ()) / this.clientLerpSteps;
        float yawDelta = Mth.wrapDegrees(this.clientLerpYRot - this.getYRot());
        float nextYaw = this.getYRot() + yawDelta / this.clientLerpSteps;
        float nextPitch = this.getXRot() + (this.clientLerpXRot - this.getXRot()) / this.clientLerpSteps;
        this.setPos(nextX, nextY, nextZ);
        this.setRot(nextYaw, nextPitch);
        this.clientLerpSteps--;
    }

    /**
     * バニラ移動との二重実行を防ぐ。
     */
    @Override
    public void moveMinecartOnRail(BlockPos ignored) {
        // 独自物理だけを使う
    }

    @Override
    protected double getMaxSpeed() {
        return com.coffin299.shinminecart.config.ServerConfig.CONFIG.maxSpeed.get() / 20.0D;
    }

    @Override
    public double getMaxSpeedWithRail() {
        return getMaxSpeed();
    }

    @Override
    public float getMaxCartSpeedOnRail() {
        return (float) getMaxSpeed();
    }

    @Override
    public boolean isPoweredCart() {
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        if (this.isVehicle()) {
            return InteractionResult.PASS;
        }
        if (!this.level().isClientSide) {
            return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void activateMinecart(int x, int y, int z, boolean powered) {
        if (powered) {
            this.ejectPassengers();
        }
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        // 複数人乗車。初期値は 2 人。
        return this.getPassengers().size() < 2;
    }

    @Override
    protected Item getDropItem() {
        return ModItems.SHIN_MINECART.get();
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(ModItems.SHIN_MINECART.get());
    }

    @Override
    public Type getMinecartType() {
        return Type.RIDEABLE;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("DriveSpeed", this.driveSpeed);
        tag.putDouble("HeadingX", this.heading.x);
        tag.putDouble("HeadingY", this.heading.y);
        tag.putDouble("HeadingZ", this.heading.z);
        tag.putInt("DriveMode", this.driveMode.ordinal());
        tag.putInt("MasconNotch", this.masconNotch);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.driveSpeed = tag.getDouble("DriveSpeed");
        this.heading = new Vec3(tag.getDouble("HeadingX"), tag.getDouble("HeadingY"), tag.getDouble("HeadingZ"));
        if (this.heading.lengthSqr() < 1.0E-6D) {
            this.heading = new Vec3(0.0D, 0.0D, 1.0D);
        }
        this.driveMode = DriveMode.byId(tag.getInt("DriveMode"));
        this.masconNotch = Mascon.clamp(tag.getInt("MasconNotch"));
    }

    public void syncDriveData() {
        this.entityData.set(DATA_SPEED, (float) this.driveSpeed);
        this.entityData.set(DATA_ACCEL, (float) this.driveAcceleration);
        this.entityData.set(DATA_STATE, this.driveState.ordinal());
        this.entityData.set(DATA_RAIL, this.railConnected);
        this.entityData.set(DATA_CRUISE, this.cruising);
        this.entityData.set(DATA_MODE, this.driveMode.ordinal());
        this.entityData.set(DATA_NOTCH, this.masconNotch);
        this.entityData.set(DATA_EMERGENCY, this.emergencyBrake);
        if (this.level() instanceof ServerLevel) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(this, CartStatusPayload.from(this));
        }
    }

    public double driveSpeed() {
        return this.level().isClientSide ? this.entityData.get(DATA_SPEED) : this.driveSpeed;
    }

    public void setDriveSpeed(double driveSpeed) {
        this.driveSpeed = Math.max(0.0D, driveSpeed);
    }

    public double driveAcceleration() {
        return this.level().isClientSide ? this.entityData.get(DATA_ACCEL) : this.driveAcceleration;
    }

    public void setDriveAcceleration(double driveAcceleration) {
        this.driveAcceleration = driveAcceleration;
    }

    public DriveState driveState() {
        return this.level().isClientSide ? DriveState.byId(this.entityData.get(DATA_STATE)) : this.driveState;
    }

    public void setDriveState(DriveState driveState) {
        this.driveState = driveState;
    }

    public boolean railConnected() {
        return this.level().isClientSide ? this.entityData.get(DATA_RAIL) : this.railConnected;
    }

    public void setRailConnected(boolean railConnected) {
        this.railConnected = railConnected;
    }

    public boolean cruising() {
        return this.level().isClientSide ? this.entityData.get(DATA_CRUISE) : this.cruising;
    }

    public void setCruising(boolean cruising) {
        this.cruising = cruising;
    }

    public DriveMode driveMode() {
        return this.level().isClientSide ? DriveMode.byId(this.entityData.get(DATA_MODE)) : this.driveMode;
    }

    public void setDriveMode(DriveMode driveMode) {
        this.driveMode = driveMode;
    }

    /**
     * 乗車中だけモードを反転する。
     */
    public void toggleDriveMode() {
        if (!this.isVehicle()) {
            return;
        }
        this.driveMode = this.driveMode.toggle();
        if (this.driveMode == DriveMode.MANUAL) {
            // 手動へ入った瞬間の速度を最寄りノッチへ合わせる
            this.masconNotch = Mascon.fromSpeed(this.driveSpeed);
        }
        this.syncDriveData();
    }

    public int masconNotch() {
        return this.level().isClientSide ? this.entityData.get(DATA_NOTCH) : this.masconNotch;
    }

    public void setMasconNotch(int masconNotch) {
        this.masconNotch = Mascon.clamp(masconNotch);
    }

    /**
     * 手動時だけノッチを増減する。
     */
    public void adjustMasconNotch(int delta) {
        if (this.driveMode != DriveMode.MANUAL || !this.isVehicle() || this.emergencyBrake) {
            return;
        }
        if (delta != 1 && delta != -1) {
            return;
        }
        this.masconNotch = Mascon.clamp(this.masconNotch + delta);
        this.syncDriveData();
    }

    public boolean emergencyBrake() {
        return this.level().isClientSide ? this.entityData.get(DATA_EMERGENCY) : this.emergencyBrake;
    }

    public void setEmergencyBrake(boolean emergencyBrake) {
        this.emergencyBrake = emergencyBrake;
    }

    /**
     * 乗車中の緊急停止。開始時はマスコンを 0 に落とす。
     */
    public void setEmergencyBrakeHeld(boolean held) {
        if (!this.isVehicle()) {
            this.emergencyBrake = false;
            return;
        }
        this.emergencyBrake = held;
        if (held) {
            this.masconNotch = 0;
        }
        this.syncDriveData();
    }

    public Vec3 heading() {
        return this.heading;
    }

    public void setHeading(Vec3 heading) {
        this.heading = heading.lengthSqr() < 1.0E-6D ? this.heading : heading.normalize();
        // 進行方向を見た目の向きへ反映する
        float yaw = (float) (Mth.atan2(-this.heading.x, this.heading.z) * Mth.RAD_TO_DEG);
        this.setYRot(yaw);
    }

    public int coastTicks() {
        return this.coastTicks;
    }

    public void setCoastTicks(int coastTicks) {
        this.coastTicks = coastTicks;
    }

    public int blockedTicks() {
        return this.blockedTicks;
    }

    public void setBlockedTicks(int blockedTicks) {
        this.blockedTicks = blockedTicks;
    }

    /**
     * 設置ヘルパーから使う生成。
     */
    public static ShinMineCartEntity create(Level level, double x, double y, double z) {
        return new ShinMineCartEntity(level, x, y, z);
    }
}
