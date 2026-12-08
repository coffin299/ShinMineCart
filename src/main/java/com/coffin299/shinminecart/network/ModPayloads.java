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
        PayloadRegistrar registrar = event.registrar("5");
        registrar.playToClient(CartStatusPayload.TYPE, CartStatusPayload.STREAM_CODEC, ClientPayloadHandler::handle);
        registrar.playToServer(C2SToggleDriveModePayload.TYPE, C2SToggleDriveModePayload.STREAM_CODEC, ServerPayloadHandler::handleToggle);
        registrar.playToServer(C2SMasconNotchPayload.TYPE, C2SMasconNotchPayload.STREAM_CODEC, ServerPayloadHandler::handleMascon);
        registrar.playToServer(C2SEmergencyBrakePayload.TYPE, C2SEmergencyBrakePayload.STREAM_CODEC, ServerPayloadHandler::handleEmergency);
        registrar.playToServer(C2SToggleReversePayload.TYPE, C2SToggleReversePayload.STREAM_CODEC, ServerPayloadHandler::handleReverse);
    }
}
