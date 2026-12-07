package com.coffin299.shinminecart.network;

import com.coffin299.shinminecart.ShinMineCart;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 緊急停止の押下状態。速度は送らない。
 */
public record C2SEmergencyBrakePayload(int entityId, boolean held) implements CustomPacketPayload {
    public static final Type<C2SEmergencyBrakePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ShinMineCart.MOD_ID, "emergency_brake")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, C2SEmergencyBrakePayload> STREAM_CODEC = StreamCodec.of(
            C2SEmergencyBrakePayload::write,
            C2SEmergencyBrakePayload::read
    );

    private static void write(RegistryFriendlyByteBuf buf, C2SEmergencyBrakePayload payload) {
        buf.writeVarInt(payload.entityId);
        buf.writeBoolean(payload.held);
    }

    private static C2SEmergencyBrakePayload read(RegistryFriendlyByteBuf buf) {
        return new C2SEmergencyBrakePayload(buf.readVarInt(), buf.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
