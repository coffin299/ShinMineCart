package com.coffin299.shinminecart.network;

import com.coffin299.shinminecart.ShinMineCart;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * マスコン段の増減要求。速度そのものは送らない。
 */
public record C2SMasconNotchPayload(int entityId, int delta) implements CustomPacketPayload {
    public static final Type<C2SMasconNotchPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ShinMineCart.MOD_ID, "mascon_notch")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, C2SMasconNotchPayload> STREAM_CODEC = StreamCodec.of(
            C2SMasconNotchPayload::write,
            C2SMasconNotchPayload::read
    );

    private static void write(RegistryFriendlyByteBuf buf, C2SMasconNotchPayload payload) {
        buf.writeVarInt(payload.entityId);
        buf.writeByte(payload.delta);
    }

    private static C2SMasconNotchPayload read(RegistryFriendlyByteBuf buf) {
        return new C2SMasconNotchPayload(buf.readVarInt(), buf.readByte());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
