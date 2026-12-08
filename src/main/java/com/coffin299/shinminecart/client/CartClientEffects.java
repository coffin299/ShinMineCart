package com.coffin299.shinminecart.client;

import com.coffin299.shinminecart.ShinMineCart;
import com.coffin299.shinminecart.config.ClientConfig;
import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * 乗車中の粒子と効果音。クライアント専用。
 */
@EventBusSubscriber(modid = ShinMineCart.MOD_ID, value = Dist.CLIENT)
public final class CartClientEffects {
    private static int soundCooldown;

    private CartClientEffects() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.isPaused()) {
            return;
        }
        Entity vehicle = minecraft.player.getVehicle();
        if (!(vehicle instanceof ShinMineCartEntity cart)) {
            soundCooldown = 0;
            return;
        }
        if (ClientConfig.CONFIG.particlesEnabled.get()) {
            var travel = cart.travelHeading();
            // 進行方向の正面を常に粒子で示す
            minecraft.level.addParticle(
                    ParticleTypes.END_ROD,
                    cart.getX() + travel.x * 0.8D,
                    cart.getY() + 0.45D,
                    cart.getZ() + travel.z * 0.8D,
                    0.0D,
                    0.01D,
                    0.0D
            );
        }
        if (ClientConfig.CONFIG.particlesEnabled.get() && cart.driveSpeed() > 8.0D) {
            minecraft.level.addParticle(
                    ParticleTypes.CRIT,
                    cart.getX(),
                    cart.getY() + 0.2D,
                    cart.getZ(),
                    0.0D,
                    0.02D,
                    0.0D
            );
        }
        if (soundCooldown <= 0 && cart.driveSpeed() > 1.0D) {
            float pitch = (float) Math.min(2.0D, 0.6D + cart.driveSpeed() / 128.0D);
            minecraft.level.playLocalSound(
                    cart.getX(),
                    cart.getY(),
                    cart.getZ(),
                    SoundEvents.MINECART_RIDING,
                    SoundSource.NEUTRAL,
                    0.4F,
                    pitch,
                    false
            );
            soundCooldown = 8;
        } else if (soundCooldown > 0) {
            soundCooldown--;
        }
    }
}
