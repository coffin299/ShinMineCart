package com.coffin299.shinminecart.client;

import com.coffin299.shinminecart.ShinMineCart;
import com.coffin299.shinminecart.registry.ModBlocks;
import com.coffin299.shinminecart.registry.ModEntities;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

/**
 * クライアント専用登録。Dedicated Server からはロードされない。
 */
@EventBusSubscriber(modid = ShinMineCart.MOD_ID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            // レール透過を有効にして草地が見えるようにする
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.STABLING_RAIL.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.STATION_RAIL.get(), RenderType.cutout());
        });
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(
                ModEntities.SHIN_MINECART.get(),
                context -> new ShinMineCartRenderer(context, ModelLayers.MINECART)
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
        event.register(CartKeyMappings.TOGGLE_REVERSE);
    }
}
