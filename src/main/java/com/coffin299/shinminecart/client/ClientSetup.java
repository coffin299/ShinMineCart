package com.coffin299.shinminecart.client;

import com.coffin299.shinminecart.ShinMineCart;
import com.coffin299.shinminecart.registry.ModEntities;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.MinecartRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.minecraft.resources.ResourceLocation;

/**
 * クライアント専用登録。Dedicated Server からはロードされない。
 */
@EventBusSubscriber(modid = ShinMineCart.MOD_ID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(
                ModEntities.SHIN_MINECART.get(),
                context -> new MinecartRenderer<>(context, ModelLayers.MINECART)
        );
    }

    @SubscribeEvent
    public static void registerHud(RegisterGuiLayersEvent event) {
        event.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath(ShinMineCart.MOD_ID, "cart_hud"),
                CartHudOverlay::render
        );
        event.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath(ShinMineCart.MOD_ID, "mascon"),
                MasconOverlay::render
        );
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(CartKeyMappings.TOGGLE_DRIVE_MODE);
    }
}
