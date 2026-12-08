package com.coffin299.shinminecart.network;

import com.coffin299.shinminecart.ShinMineCart;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * リバース切替要求。速度や位置は載せない。
 */
public record C2SToggleReversePayload(int entityId) implements CustomPacketPayload {
    public static final Type<C2SToggleReversePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ShinMineCart.MOD_ID, "toggle_reverse")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, C2SToggleReversePayload> STREAM_CODEC = StreamCodec.of(
            C2SToggleReversePayload::write,
            C2SToggleReversePayload::read
    );

    private static void write(RegistryFriendlyByteBuf buf, C2SToggleReversePayload payload) {
        buf.writeVarInt(payload.entityId);
    }

    private static C2SToggleReversePayload read(RegistryFriendlyByteBuf buf) {
        return new C2SToggleReversePayload(buf.readVarInt());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
