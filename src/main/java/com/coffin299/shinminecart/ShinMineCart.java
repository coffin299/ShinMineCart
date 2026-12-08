package com.coffin299.shinminecart;

import com.coffin299.shinminecart.config.ClientConfig;
import com.coffin299.shinminecart.config.ServerConfig;
import com.coffin299.shinminecart.item.ShinMineCartItem;
import com.coffin299.shinminecart.network.ModPayloads;
import com.coffin299.shinminecart.registry.ModBlockEntities;
import com.coffin299.shinminecart.registry.ModBlocks;
import com.coffin299.shinminecart.registry.ModCreativeTabs;
import com.coffin299.shinminecart.registry.ModEntities;
import com.coffin299.shinminecart.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;

/**
 * ShinMineCart のエントリポイント。
 * 登録・設定・共通セットアップをここで束ねる。
 */
@Mod(ShinMineCart.MOD_ID)
public class ShinMineCart {
    // mods.toml と一致させる Mod ID
    public static final String MOD_ID = "shinminecart";
    // 共通ロガー
    public static final Logger LOGGER = LogUtils.getLogger();

    public ShinMineCart(IEventBus modEventBus, ModContainer modContainer) {
        // ブロック登録
        ModBlocks.BLOCKS.register(modEventBus);
        // BlockEntity 登録
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        // Entity 登録
        ModEntities.ENTITIES.register(modEventBus);
        // アイテム登録
        ModItems.ITEMS.register(modEventBus);
        // Creative Tab 登録
        ModCreativeTabs.TABS.register(modEventBus);
        // Payload 登録
        modEventBus.addListener(ModPayloads::register);
        // 共通セットアップ
        modEventBus.addListener(this::commonSetup);
        // サーバー権威の運転パラメータ
        modContainer.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        // HUD などのクライアント表示設定
        modContainer.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        // ディスペンサー設置はメインスレッドで登録する
        event.enqueueWork(() -> DispenserBlock.registerBehavior(
                ModItems.SHIN_MINECART.get(),
                ShinMineCartItem.DISPENSE_BEHAVIOR
        ));
    }
}
