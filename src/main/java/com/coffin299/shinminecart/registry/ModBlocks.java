package com.coffin299.shinminecart.registry;

import com.coffin299.shinminecart.ShinMineCart;
import com.coffin299.shinminecart.block.CallBlock;
import com.coffin299.shinminecart.block.ShinRailBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * ブロック登録。
 */
public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ShinMineCart.MOD_ID);

    public static final DeferredBlock<ShinRailBlock> STABLING_RAIL = BLOCKS.register(
            "stabling_rail",
            () -> new ShinRailBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLUE)
                    .noCollission()
                    .noOcclusion()
                    .strength(0.7F)
                    .sound(SoundType.METAL))
    );

    public static final DeferredBlock<ShinRailBlock> STATION_RAIL = BLOCKS.register(
            "station_rail",
            () -> new ShinRailBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .noCollission()
                    .noOcclusion()
                    .strength(0.7F)
                    .sound(SoundType.METAL))
    );

    public static final DeferredBlock<CallBlock> CALL_BLOCK = BLOCKS.register(
            "call_block",
            () -> new CallBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL))
    );

    private ModBlocks() {
    }
}
