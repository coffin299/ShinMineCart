package com.coffin299.shinminecart.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * 運転モード切替キー。初期値は左 Ctrl。
 */
public final class CartKeyMappings {
    public static final KeyMapping TOGGLE_DRIVE_MODE = new KeyMapping(
            "key.shinminecart.toggle_drive",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT_CONTROL,
            "key.categories.shinminecart"
    );

    public static final KeyMapping TOGGLE_REVERSE = new KeyMapping(
            "key.shinminecart.toggle_reverse",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            "key.categories.shinminecart"
    );

    private CartKeyMappings() {
    }
}
