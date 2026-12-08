package com.coffin299.shinminecart.client;

import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MinecartRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * 進行方向の正面にマーカーを出すトロッコ描画。
 */
public class ShinMineCartRenderer extends MinecartRenderer<ShinMineCartEntity> {
    private static final ItemStack FRONT_MARKER = new ItemStack(Items.GOLD_NUGGET);

    public ShinMineCartRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer) {
        super(context, layer);
    }

    @Override
    public void render(
            ShinMineCartEntity entity,
            float entityYaw,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight
    ) {
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
        Vec3 travel = entity.travelHeading();
        poseStack.pushPose();
        // 進行方向の前方に金色マーカーを置く
        poseStack.translate(travel.x * 0.72D, 0.42D, travel.z * 0.72D);
        poseStack.scale(0.55F, 0.55F, 0.55F);
        Minecraft.getInstance().getItemRenderer().renderStatic(
                FRONT_MARKER,
                ItemDisplayContext.GROUND,
                packedLight,
                OverlayTexture.NO_OVERLAY,
                poseStack,
                buffer,
                entity.level(),
                entity.getId()
        );
        poseStack.popPose();
    }
}
