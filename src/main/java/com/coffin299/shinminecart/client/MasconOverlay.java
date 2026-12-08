package com.coffin299.shinminecart.client;

import com.coffin299.shinminecart.config.ClientConfig;
import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import com.coffin299.shinminecart.network.CartStatusPayload;
import com.coffin299.shinminecart.network.ClientCartStatus;
import com.coffin299.shinminecart.physics.DriveMode;
import com.coffin299.shinminecart.physics.Mascon;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/**
 * 左側マスコン GUI。端は操作、中間車は表示のみ。
 */
public final class MasconOverlay {
    private MasconOverlay() {
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) {
            return;
        }
        Entity vehicle = minecraft.player.getVehicle();
        if (!(vehicle instanceof ShinMineCartEntity cart)) {
            return;
        }
        CartStatusPayload payload = ClientCartStatus.get(cart.getId());
        DriveMode mode = payload != null ? DriveMode.byId(payload.driveMode()) : cart.driveMode();
        boolean canOperate = cart.canOperateDrive();
        if (canOperate && mode != DriveMode.MANUAL) {
            // 端の運転席は手動時だけマスコンを出す
            return;
        }

        int notch = payload != null ? payload.masconNotch() : cart.masconNotch();
        int maxNotch = payload != null ? payload.maxMasconNotch() : Mascon.maxNotch();
        float target = (float) Mascon.targetSpeed(notch);
        float speed = payload != null ? payload.speed() : (float) cart.driveSpeed();

        float scale = ClientConfig.CONFIG.hudScale.get().floatValue();
        int panelWidth = 118;
        int panelHeight = 168;
        int x = 8;
        int y = Math.max(8, (graphics.guiHeight() - (int) (panelHeight * scale)) / 2);

        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.fill(0, 0, panelWidth, panelHeight, 0xAA101010);
        graphics.fill(1, 1, panelWidth - 1, panelHeight - 1, 0xCC1C1C1C);

        Font font = minecraft.font;
        graphics.drawString(font, Component.translatable("hud.shinminecart.mascon"), 8, 6, 0xFFD24A, false);
        graphics.drawString(font, "N" + notch, 8, 18, 0xFFFFFF, false);
        graphics.drawString(font, formatSpeed(target), 8, 30, 0xA0E8FF, false);

        int railX = 28;
        int railTop = 48;
        int railBottom = 140;
        int railHeight = railBottom - railTop;
        graphics.fill(railX, railTop, railX + 16, railBottom, 0xFF2A2A2A);
        graphics.fill(railX + 6, railTop, railX + 10, railBottom, 0xFF555555);

        for (int i = 0; i <= maxNotch; i++) {
            int notchY = railBottom - (int) ((i / (float) maxNotch) * railHeight);
            boolean labeled = Mascon.labelNotch(i);
            int tickColor = labeled ? 0xFFCCCCCC : 0xFF777777;
            graphics.fill(railX - 6, notchY, railX + 22, notchY + 1, tickColor);
            if (labeled) {
                // 段ごとの目標速度を目盛に出す
                int labelSpeed = (int) Math.round(Mascon.targetSpeed(i));
                graphics.drawString(font, String.valueOf(labelSpeed), railX + 24, notchY - 3, 0xBBBBBB, false);
            }
        }

        int handleY = railBottom - (int) ((notch / (float) maxNotch) * railHeight);
        // 中間車は表示専用なのでハンドル色を抑える
        int handleOuter = canOperate ? 0xFFE0A020 : 0xFF777777;
        int handleInner = canOperate ? 0xFFFFD060 : 0xFFAAAAAA;
        graphics.fill(railX - 4, handleY - 4, railX + 20, handleY + 4, handleOuter);
        graphics.fill(railX - 2, handleY - 2, railX + 18, handleY + 2, handleInner);

        if (canOperate) {
            graphics.drawString(font, Component.translatable("hud.shinminecart.mascon.hint"), 4, 148, 0xAAAAAA, false);
        } else {
            graphics.drawString(font, Component.translatable("hud.shinminecart.mascon.display_only"), 4, 148, 0xFF8888, false);
        }
        if (payload != null ? payload.emergencyBrake() : cart.emergencyBrake()) {
            graphics.drawString(font, Component.translatable("hud.shinminecart.state.emergency"), 8, 136, 0xFF5555, false);
        }
        graphics.drawString(font, formatSpeed(speed), 8, 158, 0xFFFFFF, false);
        graphics.pose().popPose();
    }

    private static String formatSpeed(float blocksPerSecond) {
        if (ClientConfig.CONFIG.speedUnit.get() == ClientConfig.SpeedUnit.KILOMETERS_PER_HOUR) {
            return String.format("%.0f km/h", blocksPerSecond * 3.6F);
        }
        return String.format("%.0f b/s", blocksPerSecond);
    }
}
