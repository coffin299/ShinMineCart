package com.coffin299.shinminecart.network;

import com.coffin299.shinminecart.ShinMineCart;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 運転モード切替要求。速度や位置は載せない。
 */
public record C2SToggleDriveModePayload(int entityId) implements CustomPacketPayload {
    public static final Type<C2SToggleDriveModePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ShinMineCart.MOD_ID, "toggle_drive_mode")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, C2SToggleDriveModePayload> STREAM_CODEC = StreamCodec.of(
            C2SToggleDriveModePayload::write,
            C2SToggleDriveModePayload::read
    );

    private static void write(RegistryFriendlyByteBuf buf, C2SToggleDriveModePayload payload) {
        buf.writeVarInt(payload.entityId);
    }

    private static C2SToggleDriveModePayload read(RegistryFriendlyByteBuf buf) {
        return new C2SToggleDriveModePayload(buf.readVarInt());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
