package com.coffin299.shinminecart.physics;

import com.coffin299.shinminecart.config.ServerConfig;
import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * レール追従位置に対するブロック・Entity 衝突。
 */
public final class SweptCollision {
    private SweptCollision() {
    }

    public record CollisionResult(Vec3 applied, boolean blocked) {
    }

    /**
     * 希望位置へ進め、衝突したら止める。坂の昇降はレール座標を優先する。
     */
    public static CollisionResult move(Entity cart, Vec3 desired) {
        Vec3 before = cart.position();
        Vec3 planned = before.add(desired);
        if (ServerConfig.CONFIG.collisionDetection.get()) {
            AABB box = cart.getBoundingBox().move(desired);
            // レール移動はバニラ同様、固体ブロック判定だけを見る
            if (!cart.level().noCollision(cart, box)) {
                return new CollisionResult(Vec3.ZERO, true);
            }
            List<Entity> hits = cart.level().getEntities(cart, box.inflate(0.05D), other ->
                    other.isAlive()
                            && other.isPickable()
                            && !cart.hasPassenger(other)
                            && other != cart.getVehicle()
                            && !sameTrain(cart, other)
            );
            if (!hits.isEmpty()) {
                return new CollisionResult(Vec3.ZERO, true);
            }
        }
        cart.setPos(planned.x, planned.y, planned.z);
        return new CollisionResult(desired, false);
    }

    private static boolean sameTrain(Entity cart, Entity other) {
        if (cart instanceof ShinMineCartEntity shin) {
            return CartCoupling.sameConsist(shin, other);
        }
        return false;
    }
}
