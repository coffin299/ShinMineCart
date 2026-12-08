package com.coffin299.shinminecart.client;

import com.coffin299.shinminecart.ShinMineCart;
import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import com.coffin299.shinminecart.network.C2SEmergencyBrakePayload;
import com.coffin299.shinminecart.network.C2SMasconNotchPayload;
import com.coffin299.shinminecart.network.C2SToggleDriveModePayload;
import com.coffin299.shinminecart.network.C2SToggleReversePayload;
import com.coffin299.shinminecart.physics.DriveMode;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 運転入力。クライアント専用。中間車では何もしない。
 */
@EventBusSubscriber(modid = ShinMineCart.MOD_ID, value = Dist.CLIENT)
public final class CartInputHandler {
    private static boolean lastEmergencyHeld;

    private CartInputHandler() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null) {
            return;
        }
        Entity vehicle = minecraft.player.getVehicle();
        if (!(vehicle instanceof ShinMineCartEntity cart)) {
            lastEmergencyHeld = false;
            return;
        }
        if (!cart.canOperateDrive()) {
            // 中間車では全運転操作を無効化する
            lastEmergencyHeld = false;
            while (CartKeyMappings.TOGGLE_DRIVE_MODE.consumeClick()) {
            }
            while (CartKeyMappings.TOGGLE_REVERSE.consumeClick()) {
            }
            while (minecraft.options.keyUp.consumeClick()) {
            }
            while (minecraft.options.keyDown.consumeClick()) {
            }
            return;
        }
        boolean emergencyHeld = minecraft.options.keyJump.isDown();
        if (emergencyHeld != lastEmergencyHeld) {
            // スペースの押下変化だけサーバーへ送る
            PacketDistributor.sendToServer(new C2SEmergencyBrakePayload(cart.getId(), emergencyHeld));
            lastEmergencyHeld = emergencyHeld;
        }
        while (CartKeyMappings.TOGGLE_DRIVE_MODE.consumeClick()) {
            // 切替要求だけ送り、速度はサーバーが決める
            PacketDistributor.sendToServer(new C2SToggleDriveModePayload(cart.getId()));
        }
        while (CartKeyMappings.TOGGLE_REVERSE.consumeClick()) {
            // リバース切替もサーバー権威で行う
            PacketDistributor.sendToServer(new C2SToggleReversePayload(cart.getId()));
        }
        if (cart.driveMode() != DriveMode.MANUAL) {
            return;
        }
        while (minecraft.options.keyUp.consumeClick()) {
            // W でノッチを 1 段上げる
            PacketDistributor.sendToServer(new C2SMasconNotchPayload(cart.getId(), 1));
        }
        while (minecraft.options.keyDown.consumeClick()) {
            // S でノッチを 1 段下げる
            PacketDistributor.sendToServer(new C2SMasconNotchPayload(cart.getId(), -1));
        }
    }
}
