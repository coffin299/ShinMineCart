package com.coffin299.shinminecart.physics;

import com.coffin299.shinminecart.config.ServerConfig;
import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * レール追従位置に対する衝突。
 */
public final class SweptCollision {
    private SweptCollision() {
    }

    public record CollisionResult(Vec3 applied, boolean blocked) {
    }

    /**
     * レール上移動。坂の支持ブロックへ食い込むため固体判定はしない。
     */
    public static CollisionResult moveOnRail(Entity cart, Vec3 desired) {
        Vec3 planned = cart.position().add(desired);
        if (ServerConfig.CONFIG.collisionDetection.get() && hitsBlockingEntity(cart, planned)) {
            return new CollisionResult(Vec3.ZERO, true);
        }
        // レール座標を権威としてそのまま置く
        cart.setPos(planned.x, planned.y, planned.z);
        return new CollisionResult(desired, false);
    }

    /**
     * 脱線時だけ固体ブロック衝突を見る。
     */
    public static CollisionResult moveOffRail(Entity cart, Vec3 desired) {
        Vec3 before = cart.position();
        Vec3 planned = before.add(desired);
        if (ServerConfig.CONFIG.collisionDetection.get()) {
            AABB box = cart.getBoundingBox().move(desired);
            if (!cart.level().noCollision(cart, box)) {
                return new CollisionResult(Vec3.ZERO, true);
            }
            if (hitsBlockingEntity(cart, planned)) {
                return new CollisionResult(Vec3.ZERO, true);
            }
        }
        cart.setPos(planned.x, planned.y, planned.z);
        return new CollisionResult(desired, false);
    }

    private static boolean hitsBlockingEntity(Entity cart, Vec3 planned) {
        AABB box = cart.getBoundingBox().move(planned.subtract(cart.position())).inflate(0.05D);
        List<Entity> hits = cart.level().getEntities(cart, box, other ->
                other.isAlive()
                        && other.isPickable()
                        && !cart.hasPassenger(other)
                        && other != cart.getVehicle()
                        && !sameTrain(cart, other)
        );
        return !hits.isEmpty();
    }

    private static boolean sameTrain(Entity cart, Entity other) {
        if (cart instanceof ShinMineCartEntity shin) {
            return CartCoupling.sameConsist(shin, other);
        }
        return false;
    }
}
