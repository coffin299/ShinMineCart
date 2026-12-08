package com.coffin299.shinminecart.block;

import com.coffin299.shinminecart.config.ServerConfig;
import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import com.coffin299.shinminecart.physics.CartCoupling;
import com.coffin299.shinminecart.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;
import java.util.UUID;

/**
 * 呼び出しブロックのサーバー側状態機械。
 */
public class CallBlockEntity extends BlockEntity {
    private static final int CALLING_TICKS = 15;
    private static final int DISPATCH_TICKS = 20;
    private static final int UNAVAILABLE_TICKS = 40;

    private int timer;
    private boolean wasPowered;
    private boolean pendingReturn;
    private UUID activeCartId;
    private BlockPos homeStablingPos;
    private BlockPos stationPos;
    private int unusedIdleTicks;

    public CallBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CALL_BLOCK.get(), pos, state);
    }

    /**
     * プレイヤー操作またはレッドストーンから呼び出し要求。
     */
    public void requestCall() {
        if (this.level == null || this.level.isClientSide) {
            return;
        }
        CallBlockStatus status = this.getBlockState().getValue(CallBlock.STATUS);
        if (status != CallBlockStatus.IDLE && status != CallBlockStatus.UNAVAILABLE) {
            // 動作中は再入しない
            return;
        }
        this.pendingReturn = false;
        this.setStatus(CallBlockStatus.CALLING);
        this.timer = CALLING_TICKS;
    }

    /**
     * スニーク右クリックでの留置線への帰還要求。
     */
    public void requestReturn() {
        if (this.level == null || this.level.isClientSide) {
            return;
        }
        CallBlockStatus status = this.getBlockState().getValue(CallBlock.STATUS);
        if (status != CallBlockStatus.IDLE && status != CallBlockStatus.UNAVAILABLE) {
            return;
        }
        this.pendingReturn = true;
        this.setStatus(CallBlockStatus.DISPATCH);
        this.timer = 1;
    }

    public void onRedstone(boolean powered) {
        if (powered && !this.wasPowered) {
            this.requestCall();
        }
        this.wasPowered = powered;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CallBlockEntity entity) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        CallBlockStatus status = state.getValue(CallBlock.STATUS);
        if (status == CallBlockStatus.IDLE) {
            // 駅で未使用なら自動帰還カウントを進める
            entity.tickUnusedAutoReturn(serverLevel);
            return;
        }
        if (entity.timer > 0) {
            entity.timer--;
            return;
        }
        switch (status) {
            case CALLING -> {
                CallService.CallResult result = CallService.callCartToStation(serverLevel, pos);
                if (result.success()) {
                    entity.activeCartId = result.cart().getUUID();
                    entity.homeStablingPos = result.homeStabling();
                    entity.stationPos = result.station();
                    entity.unusedIdleTicks = 0;
                    entity.setStatus(CallBlockStatus.DISPATCH);
                    entity.timer = DISPATCH_TICKS;
                    entity.setChanged();
                } else {
                    entity.setStatus(CallBlockStatus.UNAVAILABLE);
                    entity.timer = UNAVAILABLE_TICKS;
                }
            }
            case DISPATCH -> {
                if (entity.pendingReturn) {
                    boolean ok = entity.performReturn(serverLevel);
                    entity.pendingReturn = false;
                    if (!ok) {
                        entity.setStatus(CallBlockStatus.UNAVAILABLE);
                        entity.timer = UNAVAILABLE_TICKS;
                        return;
                    }
                }
                entity.setStatus(CallBlockStatus.IDLE);
            }
            case UNAVAILABLE -> entity.setStatus(CallBlockStatus.IDLE);
            default -> {
            }
        }
    }

    private void tickUnusedAutoReturn(ServerLevel level) {
        if (!ServerConfig.CONFIG.autoReturnEnabled.get()) {
            this.unusedIdleTicks = 0;
            return;
        }
        Optional<ShinMineCartEntity> cart = this.resolveActiveCart(level);
        if (cart.isEmpty()) {
            this.unusedIdleTicks = 0;
            return;
        }
        ShinMineCartEntity active = cart.get();
        // 連結編成は先頭基準で駅上・未使用を判定する
        boolean onStation = CallService.findStationUnder(level, active).isPresent();
        boolean unused = !CartCoupling.consistOccupied(active) && active.driveSpeed() < 0.2D;
        if (!onStation || !unused) {
            // 乗車中・走行中はカウントをリセットする
            this.unusedIdleTicks = 0;
            return;
        }
        this.unusedIdleTicks++;
        int limit = ServerConfig.CONFIG.autoReturnSeconds.get() * 20;
        if (this.unusedIdleTicks >= limit) {
            this.unusedIdleTicks = 0;
            this.requestReturn();
        }
        this.setChanged();
    }

    private boolean performReturn(ServerLevel level) {
        Optional<ShinMineCartEntity> cart = this.resolveActiveCart(level);
        if (cart.isEmpty()) {
            cart = CallService.findUnusedStationCart(level, this.worldPosition);
        }
        if (cart.isEmpty()) {
            return false;
        }
        boolean ok = CallService.returnCartToStabling(
                level,
                cart.get(),
                this.homeStablingPos,
                this.worldPosition
        );
        if (ok) {
            this.activeCartId = null;
            this.stationPos = null;
            this.unusedIdleTicks = 0;
            this.setChanged();
        }
        return ok;
    }

    private Optional<ShinMineCartEntity> resolveActiveCart(ServerLevel level) {
        return CallService.findCartById(level, this.activeCartId, this.worldPosition);
    }

    private void setStatus(CallBlockStatus status) {
        if (this.level == null) {
            return;
        }
        BlockState state = this.getBlockState();
        if (state.getValue(CallBlock.STATUS) == status) {
            return;
        }
        this.level.setBlock(this.worldPosition, state.setValue(CallBlock.STATUS, status), 3);
        this.setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Timer", this.timer);
        tag.putBoolean("WasPowered", this.wasPowered);
        tag.putBoolean("PendingReturn", this.pendingReturn);
        tag.putInt("UnusedIdleTicks", this.unusedIdleTicks);
        if (this.activeCartId != null) {
            tag.putUUID("ActiveCart", this.activeCartId);
        }
        if (this.homeStablingPos != null) {
            tag.putIntArray("HomeStabling", new int[]{
                    this.homeStablingPos.getX(),
                    this.homeStablingPos.getY(),
                    this.homeStablingPos.getZ()
            });
        }
        if (this.stationPos != null) {
            tag.putIntArray("StationPos", new int[]{
                    this.stationPos.getX(),
                    this.stationPos.getY(),
                    this.stationPos.getZ()
            });
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.timer = tag.getInt("Timer");
        this.wasPowered = tag.getBoolean("WasPowered");
        this.pendingReturn = tag.getBoolean("PendingReturn");
        this.unusedIdleTicks = tag.getInt("UnusedIdleTicks");
        this.activeCartId = tag.hasUUID("ActiveCart") ? tag.getUUID("ActiveCart") : null;
        this.homeStablingPos = readBlockPos(tag, "HomeStabling");
        this.stationPos = readBlockPos(tag, "StationPos");
    }

    private static BlockPos readBlockPos(CompoundTag tag, String key) {
        if (!tag.contains(key)) {
            return null;
        }
        int[] values = tag.getIntArray(key);
        if (values.length != 3) {
            return null;
        }
        return new BlockPos(values[0], values[1], values[2]);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }
}
