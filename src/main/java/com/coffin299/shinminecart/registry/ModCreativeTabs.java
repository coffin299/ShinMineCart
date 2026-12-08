package com.coffin299.shinminecart.registry;

import com.coffin299.shinminecart.ShinMineCart;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 専用クリエイティブタブ。
 */
public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ShinMineCart.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.shinminecart"))
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .icon(() -> ModItems.SHIN_MINECART.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.SHIN_MINECART.get());
                        output.accept(ModItems.STABLING_RAIL.get());
                        output.accept(ModItems.STATION_RAIL.get());
                        output.accept(ModItems.CALL_BLOCK.get());
                    })
                    .build()
    );

    private ModCreativeTabs() {
    }
}
