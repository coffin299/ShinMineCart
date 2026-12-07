package com.coffin299.shinminecart.registry;

import com.coffin299.shinminecart.ShinMineCart;
import com.coffin299.shinminecart.item.ShinMineCartItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 専用トロッコアイテムの登録。
 */
public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ShinMineCart.MOD_ID);

    public static final DeferredItem<ShinMineCartItem> SHIN_MINECART = ITEMS.register(
            "shin_minecart",
            () -> new ShinMineCartItem(new Item.Properties().stacksTo(1))
    );

    private ModItems() {
    }
}
