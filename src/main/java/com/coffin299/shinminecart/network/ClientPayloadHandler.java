package com.coffin299.shinminecart.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * S2C 受信。専用サーバーでは呼ばれない。
 */
public final class ClientPayloadHandler {
    private ClientPayloadHandler() {
    }

    public static void handle(CartStatusPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientCartStatus.accept(payload));
    }
}
