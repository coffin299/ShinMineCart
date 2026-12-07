package com.coffin299.shinminecart.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Payload 登録。
 */
public final class ModPayloads {
    private ModPayloads() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(CartStatusPayload.TYPE, CartStatusPayload.STREAM_CODEC, ClientPayloadHandler::handle);
    }
}
