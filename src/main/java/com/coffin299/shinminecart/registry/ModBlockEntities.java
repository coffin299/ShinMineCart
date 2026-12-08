package com.coffin299.shinminecart.registry;

import com.coffin299.shinminecart.ShinMineCart;
import com.coffin299.shinminecart.block.CallBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * BlockEntity 登録。
 */
public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ShinMineCart.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CallBlockEntity>> CALL_BLOCK =
            BLOCK_ENTITIES.register(
                    "call_block",
                    () -> BlockEntityType.Builder.of(CallBlockEntity::new, ModBlocks.CALL_BLOCK.get()).build(null)
            );

    private ModBlockEntities() {
    }
}
