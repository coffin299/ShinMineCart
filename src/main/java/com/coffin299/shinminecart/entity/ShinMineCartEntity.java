package com.coffin299.shinminecart.entity;

import com.coffin299.shinminecart.network.CartStatusPayload;
import com.coffin299.shinminecart.physics.CartCoupling;
import com.coffin299.shinminecart.physics.CartPhysicsEngine;
import com.coffin299.shinminecart.physics.DriveMode;
import com.coffin299.shinminecart.physics.DriveState;
import com.coffin299.shinminecart.physics.Mascon;
import com.coffin299.shinminecart.physics.RailPathAnalyzer;
import com.coffin299.shinminecart.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Optional;
import java.util.UUID;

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
    private static final EntityDataAccessor<Boolean> DATA_REVERSE =
            SynchedEntityData.defineId(ShinMineCartEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<UUID>> DATA_COUPLE_POS =
            SynchedEntityData.defineId(ShinMineCartEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Optional<UUID>> DATA_COUPLE_NEG =
            SynchedEntityData.defineId(ShinMineCartEntity.class, EntityDataSerializers.OPTIONAL_UUID);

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
    private boolean reverse;
    private Vec3 heading = new Vec3(0.0D, 0.0D, 1.0D);
    private int coastTicks;
    private int blockedTicks;
    // 乗車直後にマスコン入力を無視する残り tick
    private int masconInputLockTicks;
    // 未作動パワードレールまでの概算距離。無しは -1
    private double stopMarkerDistance = -1.0D;
    // 呼び出し元の留置線座標。帰還時の優先先
    private BlockPos homeStablingPos;
    private UUID coupledPositiveId;
    private UUID coupledNegativeId;
    private long consistHandledTick = Long.MIN_VALUE;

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
        builder.define(DATA_REVERSE, false);
        builder.define(DATA_COUPLE_POS, Optional.empty());
        builder.define(DATA_COUPLE_NEG, Optional.empty());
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
        if (player.getVehicle() instanceof ShinMineCartEntity ridden && ridden != this) {
            if (!this.level().isClientSide) {
                // 乗車中に別の Shinトロッコを触ると連結または解除する
                CartCoupling.toggleCouple(ridden, this);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        if (player.isSecondaryUseActive()) {
            if (!this.level().isClientSide && (this.coupledPositive() != null || this.coupledNegative() != null)) {
                // スニーク操作でこの車両の連結を外す
                this.clearCouplings();
            }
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
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide) {
            this.clearCouplings();
        }
        super.remove(reason);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        // 1 両あたり乗員は 1 人まで。
        return this.getPassengers().isEmpty();
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (!this.level().isClientSide && passenger instanceof Player) {
            // 乗車直後は必ず手動マスコン 0。歩行中の W 残留入力も無効化する
            this.driveMode = DriveMode.MANUAL;
            this.masconNotch = 0;
            this.emergencyBrake = false;
            this.masconInputLockTicks = 20;
            this.syncDriveData();
        }
    }

    /**
     * 乗車ロックを進め、その間はマスコンを 0 に保つ。
     */
    public void tickMasconInputLock() {
        if (this.masconInputLockTicks <= 0) {
            return;
        }
        this.masconInputLockTicks--;
        if (this.masconNotch != 0) {
            this.masconNotch = 0;
        }
    }

    public boolean masconInputLocked() {
        return this.masconInputLockTicks > 0;
    }

    /**
     * 加速減速は編成の先端と終端だけ。
     */
    public boolean canOperateDrive() {
        return CartCoupling.isDriveEnd(this);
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
        tag.putBoolean("Reverse", this.reverse);
        if (this.coupledPositiveId != null) {
            tag.putUUID("CoupledPositive", this.coupledPositiveId);
        }
        if (this.coupledNegativeId != null) {
            tag.putUUID("CoupledNegative", this.coupledNegativeId);
        }
        if (this.homeStablingPos != null) {
            // 帰還先留置座標を永続化する
            tag.putIntArray("HomeStabling", new int[]{
                    this.homeStablingPos.getX(),
                    this.homeStablingPos.getY(),
                    this.homeStablingPos.getZ()
            });
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.driveSpeed = tag.getDouble("DriveSpeed");
        this.heading = new Vec3(tag.getDouble("HeadingX"), tag.getDouble("HeadingY"), tag.getDouble("HeadingZ"));
        if (this.heading.lengthSqr() < 1.0E-6D) {
            this.heading = new Vec3(0.0D, 0.0D, 1.0D);
        }
        // 欠落時は手動 0 を既定にする
        this.driveMode = tag.contains("DriveMode") ? DriveMode.byId(tag.getInt("DriveMode")) : DriveMode.MANUAL;
        this.masconNotch = tag.contains("MasconNotch") ? Mascon.clamp(tag.getInt("MasconNotch")) : 0;
        this.reverse = tag.getBoolean("Reverse");
        this.coupledPositiveId = tag.hasUUID("CoupledPositive") ? tag.getUUID("CoupledPositive") : null;
        this.coupledNegativeId = tag.hasUUID("CoupledNegative") ? tag.getUUID("CoupledNegative") : null;
        this.homeStablingPos = null;
        if (tag.contains("HomeStabling")) {
            int[] values = tag.getIntArray("HomeStabling");
            if (values.length == 3) {
                this.homeStablingPos = new BlockPos(values[0], values[1], values[2]);
            }
        }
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
        this.entityData.set(DATA_REVERSE, this.reverse);
        this.entityData.set(DATA_COUPLE_POS, Optional.ofNullable(this.coupledPositiveId));
        this.entityData.set(DATA_COUPLE_NEG, Optional.ofNullable(this.coupledNegativeId));
        if (this.level() instanceof ServerLevel) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(this, CartStatusPayload.from(this));
        }
    }

    /**
     * 設置直後の停止状態へ戻す。
     */
    public void resetForPlacement(Vec3 preferredHeading) {
        this.driveSpeed = 0.0D;
        this.driveAcceleration = 0.0D;
        this.masconNotch = 0;
        this.driveMode = DriveMode.MANUAL;
        this.reverse = false;
        this.emergencyBrake = false;
        this.driveState = DriveState.STOPPED;
        if (preferredHeading != null && preferredHeading.lengthSqr() > 1.0E-6D) {
            RailPathAnalyzer.RailSample sample = RailPathAnalyzer.sample(
                    this.level(),
                    this.position(),
                    preferredHeading,
                    this
            );
            this.setHeading(sample.tangent());
        }
        this.setDeltaMovement(Vec3.ZERO);
        this.syncDriveData();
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
     * 乗車中だけモードを反転する。端の車両のみ。
     */
    public void toggleDriveMode() {
        if (!this.isVehicle() || !this.canOperateDrive()) {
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
     * 手動時だけノッチを増減する。端の車両のみ。
     */
    public void adjustMasconNotch(int delta) {
        if (this.driveMode != DriveMode.MANUAL || !this.isVehicle() || this.emergencyBrake || !this.canOperateDrive()) {
            return;
        }
        if (this.masconInputLocked()) {
            // 乗車直後の残留入力は捨てて 0 を維持する
            this.masconNotch = 0;
            this.syncDriveData();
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
     * 乗車中の緊急停止。端の車両のみ。開始時はマスコンを 0 に落とす。
     */
    public void setEmergencyBrakeHeld(boolean held) {
        if (!this.isVehicle() || !this.canOperateDrive()) {
            this.emergencyBrake = false;
            return;
        }
        this.emergencyBrake = held;
        if (held) {
            this.masconNotch = 0;
        }
        this.syncDriveData();
    }

    public boolean reverse() {
        return this.level().isClientSide ? this.entityData.get(DATA_REVERSE) : this.reverse;
    }

    public void setReverse(boolean reverse) {
        this.reverse = reverse;
    }

    /**
     * 低速時だけ進行方向を反転する。端の車両のみ。
     */
    public void toggleReverse() {
        if (!this.isVehicle() || !this.canOperateDrive() || this.driveSpeed > 1.0D) {
            return;
        }
        this.reverse = !this.reverse;
        this.syncDriveData();
    }

    public Vec3 heading() {
        return this.heading;
    }

    public Vec3 travelHeading() {
        Vec3 body = this.heading.lengthSqr() < 1.0E-6D ? new Vec3(0.0D, 0.0D, 1.0D) : this.heading;
        return this.reverse() ? body.scale(-1.0D) : body;
    }

    public void setHeading(Vec3 heading) {
        this.heading = heading.lengthSqr() < 1.0E-6D ? this.heading : heading.normalize();
        // 車体正面を見た目の向きへ反映する
        float yaw = (float) (Mth.atan2(-this.heading.x, this.heading.z) * Mth.RAD_TO_DEG);
        this.setYRot(yaw);
    }

    /**
     * 進行方向を合わせ、車体正面は維持または追従させる。
     */
    public void setTravelHeading(Vec3 travel) {
        if (travel.lengthSqr() < 1.0E-6D) {
            return;
        }
        Vec3 body = this.reverse ? travel.scale(-1.0D) : travel;
        this.setHeading(body);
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

    public double stopMarkerDistance() {
        return this.stopMarkerDistance;
    }

    public void setStopMarkerDistance(double stopMarkerDistance) {
        this.stopMarkerDistance = stopMarkerDistance;
    }

    public BlockPos homeStablingPos() {
        return this.homeStablingPos;
    }

    public void setHomeStablingPos(BlockPos homeStablingPos) {
        // 呼び出し元留置を更新する
        this.homeStablingPos = homeStablingPos;
    }

    public long consistHandledTick() {
        return this.consistHandledTick;
    }

    public void setConsistHandledTick(long consistHandledTick) {
        this.consistHandledTick = consistHandledTick;
    }

    public ShinMineCartEntity coupledPositive() {
        return resolveCoupled(this.level().isClientSide
                ? this.entityData.get(DATA_COUPLE_POS).orElse(null)
                : this.coupledPositiveId);
    }

    public ShinMineCartEntity coupledNegative() {
        return resolveCoupled(this.level().isClientSide
                ? this.entityData.get(DATA_COUPLE_NEG).orElse(null)
                : this.coupledNegativeId);
    }

    public void setCoupledPositive(ShinMineCartEntity other) {
        this.coupledPositiveId = other == null ? null : other.getUUID();
        this.syncDriveData();
    }

    public void setCoupledNegative(ShinMineCartEntity other) {
        this.coupledNegativeId = other == null ? null : other.getUUID();
        this.syncDriveData();
    }

    public void clearCouplings() {
        ShinMineCartEntity positive = this.coupledPositive();
        ShinMineCartEntity negative = this.coupledNegative();
        this.coupledPositiveId = null;
        this.coupledNegativeId = null;
        if (positive != null) {
            if (positive.coupledPositiveId != null && positive.coupledPositiveId.equals(this.getUUID())) {
                positive.coupledPositiveId = null;
            }
            if (positive.coupledNegativeId != null && positive.coupledNegativeId.equals(this.getUUID())) {
                positive.coupledNegativeId = null;
            }
            positive.syncDriveData();
        }
        if (negative != null) {
            if (negative.coupledPositiveId != null && negative.coupledPositiveId.equals(this.getUUID())) {
                negative.coupledPositiveId = null;
            }
            if (negative.coupledNegativeId != null && negative.coupledNegativeId.equals(this.getUUID())) {
                negative.coupledNegativeId = null;
            }
            negative.syncDriveData();
        }
        this.syncDriveData();
    }

    private ShinMineCartEntity resolveCoupled(UUID id) {
        if (id == null) {
            return null;
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            Entity entity = serverLevel.getEntity(id);
            return entity instanceof ShinMineCartEntity cart && cart.isAlive() ? cart : null;
        }
        for (Entity entity : this.level().getEntities(this, this.getBoundingBox().inflate(16.0D))) {
            if (entity instanceof ShinMineCartEntity cart && id.equals(cart.getUUID())) {
                return cart;
            }
        }
        return null;
    }

    public int consistSize() {
        return CartCoupling.consistSize(this);
    }

    /**
     * 設置ヘルパーから使う生成。
     */
    public static ShinMineCartEntity create(Level level, double x, double y, double z) {
        ShinMineCartEntity cart = new ShinMineCartEntity(level, x, y, z);
        cart.resetForPlacement(null);
        return cart;
    }
}
