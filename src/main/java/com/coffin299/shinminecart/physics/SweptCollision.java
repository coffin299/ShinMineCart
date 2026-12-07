package com.coffin299.shinminecart.physics;

import com.coffin299.shinminecart.config.ServerConfig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Swept AABB によるブロック・Entity 衝突。
 */
public final class SweptCollision {
    private SweptCollision() {
    }

    public record CollisionResult(Vec3 applied, boolean blocked) {
    }

    /**
     * 希望移動量を連続衝突でクリップして適用する。
     */
    public static CollisionResult move(Entity cart, Vec3 desired) {
        if (!ServerConfig.CONFIG.collisionDetection.get()) {
            cart.setPos(cart.getX() + desired.x, cart.getY() + desired.y, cart.getZ() + desired.z);
            return new CollisionResult(desired, false);
        }

        Vec3 before = cart.position();
        // Entity.move は collideBoundingBox による掃引判定を行う
        cart.move(MoverType.SELF, desired);
        Vec3 applied = cart.position().subtract(before);
        boolean blocked = desired.horizontalDistanceSqr() > 1.0E-8D
                && applied.horizontalDistanceSqr() + 1.0E-6D < desired.horizontalDistanceSqr() * 0.25D;

        AABB swept = cart.getBoundingBox().inflate(0.05D);
        List<Entity> hits = cart.level().getEntities(cart, swept, other ->
                other.isAlive()
                        && other.isPickable()
                        && !cart.hasPassenger(other)
                        && other != cart.getVehicle()
        );
        if (!hits.isEmpty()) {
            blocked = true;
        }
        return new CollisionResult(applied, blocked);
    }
}
