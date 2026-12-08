package com.coffin299.shinminecart.client;

import com.coffin299.shinminecart.config.ClientConfig;
import com.coffin299.shinminecart.config.ServerConfig;
import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import com.coffin299.shinminecart.network.CartStatusPayload;
import com.coffin299.shinminecart.network.ClientCartStatus;
import com.coffin299.shinminecart.physics.DriveMode;
import com.coffin299.shinminecart.physics.DriveState;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/**
 * 乗車中の速度 HUD。
 */
public final class CartHudOverlay {
    private CartHudOverlay() {
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        if (!ClientConfig.CONFIG.hudEnabled.get()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) {
            return;
        }
        Entity vehicle = minecraft.player.getVehicle();
        if (!(vehicle instanceof ShinMineCartEntity cart)) {
            return;
        }

        CartStatusPayload payload = ClientCartStatus.get(cart.getId());
        float speed = payload != null ? payload.speed() : (float) cart.driveSpeed();
        float maxSpeed = payload != null ? payload.maxSpeed() : ServerConfig.CONFIG.maxSpeed.get().floatValue();
        boolean cruising = payload != null ? payload.cruising() : cart.cruising();
        boolean rail = payload != null ? payload.railConnected() : cart.railConnected();
        DriveState state = payload != null ? DriveState.byId(payload.state()) : cart.driveState();
        float accel = payload != null ? payload.acceleration() : (float) cart.driveAcceleration();
        DriveMode mode = payload != null ? DriveMode.byId(payload.driveMode()) : cart.driveMode();
        boolean emergency = payload != null ? payload.emergencyBrake() : cart.emergencyBrake();
        boolean reverse = payload != null ? payload.reverse() : cart.reverse();
        int consist = payload != null ? payload.consistSize() : cart.consistSize();
        float stopMarker = payload != null ? payload.stopMarkerDistance() : (float) cart.stopMarkerDistance();

        float scale = ClientConfig.CONFIG.hudScale.get().floatValue();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int boxWidth = 160;
        int boxHeight = 150;
        int x = switch (ClientConfig.CONFIG.hudPosition.get()) {
            case BOTTOM_RIGHT, TOP_RIGHT -> width - (int) (boxWidth * scale) - 8;
            case BOTTOM_LEFT, TOP_LEFT -> 8;
        };
        int y = switch (ClientConfig.CONFIG.hudPosition.get()) {
            case BOTTOM_RIGHT, BOTTOM_LEFT -> height - (int) (boxHeight * scale) - 8;
            case TOP_RIGHT, TOP_LEFT -> 8;
        };

        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.fill(0, 0, boxWidth, boxHeight, 0x88000000);
        Font font = minecraft.font;
        int line = 4;
        graphics.drawString(font, Component.translatable("hud.shinminecart.speed", formatSpeed(speed)), 6, line, 0xFFFFFF, false);
        line += 12;
        graphics.drawString(font, Component.translatable("hud.shinminecart.max_speed", formatSpeed(maxSpeed)), 6, line, 0xFFFFFF, false);
        line += 12;
        graphics.drawString(font, Component.translatable(
                "hud.shinminecart.mode",
                Component.translatable(mode == DriveMode.MANUAL ? "hud.shinminecart.mode.manual" : "hud.shinminecart.mode.auto")
        ), 6, line, 0xFFFFFF, false);
        line += 12;
        graphics.drawString(font, Component.translatable(
                "hud.shinminecart.cruise",
                Component.translatable(cruising ? "hud.shinminecart.on" : "hud.shinminecart.off")
        ), 6, line, 0xFFFFFF, false);
        line += 12;
        graphics.drawString(font, Component.translatable(
                "hud.shinminecart.accel",
                Component.translatable(stateKey(state)).getString() + " (" + String.format("%.1f", accel) + ")"
        ), 6, line, 0xFFFFFF, false);
        line += 12;
        graphics.drawString(font, Component.translatable(
                "hud.shinminecart.rail",
                Component.translatable(rail ? "hud.shinminecart.connected" : "hud.shinminecart.disconnected")
        ), 6, line, 0xFFFFFF, false);
        line += 12;
        graphics.drawString(font, Component.translatable(
                "hud.shinminecart.emergency",
                Component.translatable(emergency ? "hud.shinminecart.on" : "hud.shinminecart.off")
        ), 6, line, emergency ? 0xFF5555 : 0xFFFFFF, false);
        line += 12;
        graphics.drawString(font, Component.translatable(
                "hud.shinminecart.reverse",
                Component.translatable(reverse ? "hud.shinminecart.on" : "hud.shinminecart.off")
        ), 6, line, reverse ? 0xFFD24A : 0xFFFFFF, false);
        line += 12;
        graphics.drawString(font, Component.translatable(
                "hud.shinminecart.heading",
                headingLabel(cart)
        ), 6, line, 0xA0E8FF, false);
        line += 12;
        graphics.drawString(font, Component.translatable("hud.shinminecart.consist", consist), 6, line, 0xFFFFFF, false);
        line += 12;
        if (stopMarker >= 0.0F) {
            // 未作動パワードレールまでの概算距離を停車指標として出す
            int color = stopMarker <= 16.0F ? 0xFF5555 : stopMarker <= 48.0F ? 0xFFD24A : 0xFFFFFF;
            graphics.drawString(font, Component.translatable(
                    "hud.shinminecart.stop_marker",
                    formatDistance(stopMarker)
            ), 6, line, color, false);
        } else {
            graphics.drawString(font, Component.translatable("hud.shinminecart.stop_marker.none"), 6, line, 0x888888, false);
        }
        graphics.pose().popPose();
    }

    private static String formatDistance(float blocks) {
        if (ClientConfig.CONFIG.speedUnit.get() == ClientConfig.SpeedUnit.KILOMETERS_PER_HOUR) {
            return String.format("約 %.0f m", blocks);
        }
        return String.format("約 %.0f b", blocks);
    }

    private static String formatSpeed(float blocksPerSecond) {
        if (ClientConfig.CONFIG.speedUnit.get() == ClientConfig.SpeedUnit.KILOMETERS_PER_HOUR) {
            return String.format("%.1f km/h", blocksPerSecond * 3.6F);
        }
        return String.format("%.1f blocks/s", blocksPerSecond);
    }

    private static String headingLabel(ShinMineCartEntity cart) {
        var travel = cart.travelHeading();
        if (Math.abs(travel.x) > Math.abs(travel.z)) {
            return Component.translatable(travel.x >= 0.0D ? "hud.shinminecart.dir.east" : "hud.shinminecart.dir.west").getString();
        }
        return Component.translatable(travel.z >= 0.0D ? "hud.shinminecart.dir.south" : "hud.shinminecart.dir.north").getString();
    }

    private static String stateKey(DriveState state) {
        return switch (state) {
            case IDLE -> "hud.shinminecart.state.idle";
            case ACCELERATING -> "hud.shinminecart.state.accelerating";
            case CRUISING -> "hud.shinminecart.state.cruising";
            case COASTING -> "hud.shinminecart.state.coasting";
            case BRAKING -> "hud.shinminecart.state.braking";
            case EMERGENCY -> "hud.shinminecart.state.emergency";
            case STOPPED -> "hud.shinminecart.state.stopped";
        };
    }
}
