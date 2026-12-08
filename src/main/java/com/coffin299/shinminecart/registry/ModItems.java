package com.coffin299.shinminecart.registry;

import com.coffin299.shinminecart.ShinMineCart;
import com.coffin299.shinminecart.item.ShinMineCartItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * アイテム登録。
 */
public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ShinMineCart.MOD_ID);

    public static final DeferredItem<ShinMineCartItem> SHIN_MINECART = ITEMS.register(
            "shin_minecart",
            () -> new ShinMineCartItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<BlockItem> STABLING_RAIL = ITEMS.register(
            "stabling_rail",
            () -> new BlockItem(ModBlocks.STABLING_RAIL.get(), new Item.Properties())
    );

    public static final DeferredItem<BlockItem> STATION_RAIL = ITEMS.register(
            "station_rail",
            () -> new BlockItem(ModBlocks.STATION_RAIL.get(), new Item.Properties())
    );

    public static final DeferredItem<BlockItem> CALL_BLOCK = ITEMS.register(
            "call_block",
            () -> new BlockItem(ModBlocks.CALL_BLOCK.get(), new Item.Properties())
    );

    private ModItems() {
    }
}
