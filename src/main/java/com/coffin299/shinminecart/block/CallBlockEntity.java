package com.coffin299.shinminecart.block;

import com.coffin299.shinminecart.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 呼び出しブロックのサーバー側状態機械。
 */
public class CallBlockEntity extends BlockEntity {
    private static final int CALLING_TICKS = 15;
    private static final int DISPATCH_TICKS = 20;
    private static final int UNAVAILABLE_TICKS = 40;

    private int timer;
    private boolean wasPowered;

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
        this.setStatus(CallBlockStatus.CALLING);
        this.timer = CALLING_TICKS;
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
            return;
        }
        if (entity.timer > 0) {
            entity.timer--;
            return;
        }
        switch (status) {
            case CALLING -> {
                boolean ok = CallService.callCartToStation(serverLevel, pos);
                if (ok) {
                    entity.setStatus(CallBlockStatus.DISPATCH);
                    entity.timer = DISPATCH_TICKS;
                } else {
                    entity.setStatus(CallBlockStatus.UNAVAILABLE);
                    entity.timer = UNAVAILABLE_TICKS;
                }
            }
            case DISPATCH, UNAVAILABLE -> entity.setStatus(CallBlockStatus.IDLE);
            default -> {
            }
        }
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
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.timer = tag.getInt("Timer");
        this.wasPowered = tag.getBoolean("WasPowered");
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
