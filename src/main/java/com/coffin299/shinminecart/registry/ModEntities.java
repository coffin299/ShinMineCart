package com.coffin299.shinminecart.registry;

import com.coffin299.shinminecart.ShinMineCart;
import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 専用トロッコ Entity の登録。
 */
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ShinMineCart.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<ShinMineCartEntity>> SHIN_MINECART =
            ENTITIES.register("shin_minecart", () -> EntityType.Builder
                    .<ShinMineCartEntity>of(ShinMineCartEntity::new, MobCategory.MISC)
                    .sized(0.98F, 0.7F)
                    .fireImmune()
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build("shin_minecart"));

    private ModEntities() {
    }
}
