package com.coffin299.shinminecart.network;

import com.coffin299.shinminecart.ShinMineCart;
import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * HUD 用のサーバー権威ステータス。クライアント計算値は使わない。
 */
public record CartStatusPayload(
        int entityId,
        float speed,
        float acceleration,
        int state,
        boolean railConnected,
        boolean cruising,
        float maxSpeed,
        int driveMode,
        int masconNotch,
        int maxMasconNotch,
        boolean emergencyBrake,
        boolean reverse,
        int consistSize,
        float stopMarkerDistance
) implements CustomPacketPayload {
    public static final Type<CartStatusPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ShinMineCart.MOD_ID, "cart_status")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, CartStatusPayload> STREAM_CODEC = StreamCodec.of(
            CartStatusPayload::write,
            CartStatusPayload::read
    );

    public static CartStatusPayload from(ShinMineCartEntity cart) {
        return new CartStatusPayload(
                cart.getId(),
                (float) cart.driveSpeed(),
                (float) cart.driveAcceleration(),
                cart.driveState().ordinal(),
                cart.railConnected(),
                cart.cruising(),
                com.coffin299.shinminecart.config.ServerConfig.CONFIG.maxSpeed.get().floatValue(),
                cart.driveMode().ordinal(),
                cart.masconNotch(),
                com.coffin299.shinminecart.physics.Mascon.maxNotch(),
                cart.emergencyBrake(),
                cart.reverse(),
                cart.consistSize(),
                (float) cart.stopMarkerDistance()
        );
    }

    private static void write(RegistryFriendlyByteBuf buf, CartStatusPayload payload) {
        buf.writeVarInt(payload.entityId);
        buf.writeFloat(payload.speed);
        buf.writeFloat(payload.acceleration);
        buf.writeVarInt(payload.state);
        buf.writeBoolean(payload.railConnected);
        buf.writeBoolean(payload.cruising);
        buf.writeFloat(payload.maxSpeed);
        buf.writeVarInt(payload.driveMode);
        buf.writeVarInt(payload.masconNotch);
        buf.writeVarInt(payload.maxMasconNotch);
        buf.writeBoolean(payload.emergencyBrake);
        buf.writeBoolean(payload.reverse);
        buf.writeVarInt(payload.consistSize);
        buf.writeFloat(payload.stopMarkerDistance);
    }

    private static CartStatusPayload read(RegistryFriendlyByteBuf buf) {
        return new CartStatusPayload(
                buf.readVarInt(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readFloat(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readFloat()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
