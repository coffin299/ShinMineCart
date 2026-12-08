package com.coffin299.shinminecart.client;

import com.coffin299.shinminecart.ShinMineCart;
import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import com.coffin299.shinminecart.network.C2SEmergencyBrakePayload;
import com.coffin299.shinminecart.network.C2SMasconNotchPayload;
import com.coffin299.shinminecart.network.C2SToggleDriveModePayload;
import com.coffin299.shinminecart.network.C2SToggleReversePayload;
import com.coffin299.shinminecart.physics.DriveMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 運転入力。クライアント専用。
 * 乗車前に押していた W/S がマスコンへ流れないようにする。
 */
@EventBusSubscriber(modid = ShinMineCart.MOD_ID, value = Dist.CLIENT)
public final class CartInputHandler {
    private static boolean lastEmergencyHeld;
    private static int lastVehicleId = Integer.MIN_VALUE;
    // 乗車直後はキーを一度離すまでマスコン入力を受け付けない
    private static boolean awaitMasconRelease = true;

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
            lastVehicleId = Integer.MIN_VALUE;
            awaitMasconRelease = true;
            return;
        }
        Options options = minecraft.options;
        if (cart.getId() != lastVehicleId) {
            // 乗車切替時は溜まったクリックを捨ててマスコン 0 を守る
            lastVehicleId = cart.getId();
            awaitMasconRelease = true;
            lastEmergencyHeld = false;
            drainMovementClicks(options);
            drainDriveClicks();
        }
        if (!cart.canOperateDrive()) {
            lastEmergencyHeld = false;
            drainMovementClicks(options);
            drainDriveClicks();
            return;
        }
        boolean emergencyHeld = options.keyJump.isDown();
        if (emergencyHeld != lastEmergencyHeld) {
            // スペースの押下変化だけサーバーへ送る
            PacketDistributor.sendToServer(new C2SEmergencyBrakePayload(cart.getId(), emergencyHeld));
            lastEmergencyHeld = emergencyHeld;
        }
        while (CartKeyMappings.TOGGLE_DRIVE_MODE.consumeClick()) {
            PacketDistributor.sendToServer(new C2SToggleDriveModePayload(cart.getId()));
        }
        while (CartKeyMappings.TOGGLE_REVERSE.consumeClick()) {
            PacketDistributor.sendToServer(new C2SToggleReversePayload(cart.getId()));
        }
        if (cart.driveMode() != DriveMode.MANUAL) {
            drainMovementClicks(options);
            return;
        }
        if (awaitMasconRelease) {
            // 乗車前から押しっぱなしの W/S をノッチ入力にしない
            drainMovementClicks(options);
            if (!options.keyUp.isDown() && !options.keyDown.isDown()) {
                awaitMasconRelease = false;
            }
            return;
        }
        while (options.keyUp.consumeClick()) {
            PacketDistributor.sendToServer(new C2SMasconNotchPayload(cart.getId(), 1));
        }
        while (options.keyDown.consumeClick()) {
            PacketDistributor.sendToServer(new C2SMasconNotchPayload(cart.getId(), -1));
        }
    }

    private static void drainMovementClicks(Options options) {
        while (options.keyUp.consumeClick()) {
        }
        while (options.keyDown.consumeClick()) {
        }
    }

    private static void drainDriveClicks() {
        while (CartKeyMappings.TOGGLE_DRIVE_MODE.consumeClick()) {
        }
        while (CartKeyMappings.TOGGLE_REVERSE.consumeClick()) {
        }
    }
}
