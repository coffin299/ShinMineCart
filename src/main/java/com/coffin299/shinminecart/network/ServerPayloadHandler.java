package com.coffin299.shinminecart.network;

import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * クライアント要求のサーバー側検証。
 */
public final class ServerPayloadHandler {
    private ServerPayloadHandler() {
    }

    public static void handleToggle(C2SToggleDriveModePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            Entity vehicle = player.getVehicle();
            if (!(vehicle instanceof ShinMineCartEntity cart)) {
                // 乗車中以外の切替は捨てる
                return;
            }
            if (cart.getId() != payload.entityId()) {
                // 別 Entity への偽装要求は捨てる
                return;
            }
            if (!cart.hasPassenger(player)) {
                return;
            }
            cart.toggleDriveMode();
        });
    }

    public static void handleMascon(C2SMasconNotchPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            Entity vehicle = player.getVehicle();
            if (!(vehicle instanceof ShinMineCartEntity cart)) {
                return;
            }
            if (cart.getId() != payload.entityId() || !cart.hasPassenger(player)) {
                return;
            }
            cart.adjustMasconNotch(payload.delta());
        });
    }

    public static void handleEmergency(C2SEmergencyBrakePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            Entity vehicle = player.getVehicle();
            if (!(vehicle instanceof ShinMineCartEntity cart)) {
                return;
            }
            if (cart.getId() != payload.entityId() || !cart.hasPassenger(player)) {
                return;
            }
            cart.setEmergencyBrakeHeld(payload.held());
        });
    }

    public static void handleReverse(C2SToggleReversePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            Entity vehicle = player.getVehicle();
            if (!(vehicle instanceof ShinMineCartEntity cart)) {
                return;
            }
            if (cart.getId() != payload.entityId() || !cart.hasPassenger(player)) {
                return;
            }
            cart.toggleReverse();
        });
    }
}
