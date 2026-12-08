package com.coffin299.shinminecart.physics;

import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Shinトロッコ同士の連結。最大 12 両まで扱う。
 */
public final class CartCoupling {
    public static final int MAX_CONSIST = 12;
    public static final double COUPLE_RANGE = 2.6D;
    public static final double SPACING = 1.15D;

    private CartCoupling() {
    }

    /**
     * 負側端から正側端までの編成を返す。
     */
    public static List<ShinMineCartEntity> chain(ShinMineCartEntity start) {
        ShinMineCartEntity negativeEnd = start;
        Set<UUID> seen = new HashSet<>();
        seen.add(start.getUUID());
        // 負側の端まで辿る
        while (true) {
            ShinMineCartEntity next = negativeEnd.coupledNegative();
            if (next == null || !seen.add(next.getUUID())) {
                break;
            }
            negativeEnd = next;
        }
        List<ShinMineCartEntity> chain = new ArrayList<>();
        ShinMineCartEntity cursor = negativeEnd;
        seen.clear();
        // 正側へ向かって編成を並べる
        while (cursor != null && seen.add(cursor.getUUID()) && chain.size() < MAX_CONSIST) {
            chain.add(cursor);
            cursor = cursor.coupledPositive();
        }
        return chain;
    }

    public static int consistSize(ShinMineCartEntity cart) {
        return chain(cart).size();
    }

    public static boolean sameConsist(ShinMineCartEntity a, Entity b) {
        if (!(b instanceof ShinMineCartEntity other)) {
            return false;
        }
        if (a == other) {
            return true;
        }
        for (ShinMineCartEntity member : chain(a)) {
            if (member == other) {
                return true;
            }
        }
        return false;
    }

    /**
     * 近い 2 両を連結する。既に繋がっていれば外す。
     */
    public static boolean toggleCouple(ShinMineCartEntity a, ShinMineCartEntity b) {
        if (a == b || a.level().isClientSide) {
            return false;
        }
        if (a.distanceTo(b) > COUPLE_RANGE) {
            return false;
        }
        if (sameConsist(a, b)) {
            // 同じ編成なら近い連結を解除する
            return uncouplePair(a, b);
        }
        int size = consistSize(a) + consistSize(b);
        if (size > MAX_CONSIST) {
            return false;
        }
        return coupleEnds(a, b);
    }

    /**
     * 近い端同士を繋ぐ。
     */
    private static boolean coupleEnds(ShinMineCartEntity a, ShinMineCartEntity b) {
        boolean aPositiveFree = a.coupledPositive() == null;
        boolean aNegativeFree = a.coupledNegative() == null;
        boolean bPositiveFree = b.coupledPositive() == null;
        boolean bNegativeFree = b.coupledNegative() == null;
        if ((!aPositiveFree && !aNegativeFree) || (!bPositiveFree && !bNegativeFree)) {
            // 両端が埋まっている車両は新規連結できない
            return false;
        }
        Vec3 delta = b.position().subtract(a.position());
        boolean bOnPositive = delta.dot(a.heading()) >= 0.0D;
        if (bOnPositive) {
            if (!aPositiveFree || !pickFreeEnd(b, a, false)) {
                return tryAlternate(a, b);
            }
            a.setCoupledPositive(b);
            attachOpposite(b, a);
            return true;
        }
        if (!aNegativeFree || !pickFreeEnd(b, a, true)) {
            return tryAlternate(a, b);
        }
        a.setCoupledNegative(b);
        attachOpposite(b, a);
        return true;
    }

    private static boolean tryAlternate(ShinMineCartEntity a, ShinMineCartEntity b) {
        if (a.coupledPositive() == null && b.coupledNegative() == null) {
            a.setCoupledPositive(b);
            b.setCoupledNegative(a);
            return true;
        }
        if (a.coupledNegative() == null && b.coupledPositive() == null) {
            a.setCoupledNegative(b);
            b.setCoupledPositive(a);
            return true;
        }
        return false;
    }

    private static boolean pickFreeEnd(ShinMineCartEntity target, ShinMineCartEntity other, boolean otherOnPositive) {
        Vec3 delta = other.position().subtract(target.position());
        boolean otherTowardPositive = delta.dot(target.heading()) >= 0.0D;
        if (otherOnPositive) {
            otherTowardPositive = !otherTowardPositive;
        }
        if (otherTowardPositive) {
            return target.coupledPositive() == null;
        }
        return target.coupledNegative() == null;
    }

    private static void attachOpposite(ShinMineCartEntity target, ShinMineCartEntity other) {
        Vec3 delta = other.position().subtract(target.position());
        if (delta.dot(target.heading()) >= 0.0D) {
            if (target.coupledPositive() == null) {
                target.setCoupledPositive(other);
                return;
            }
        }
        if (target.coupledNegative() == null) {
            target.setCoupledNegative(other);
            return;
        }
        if (target.coupledPositive() == null) {
            target.setCoupledPositive(other);
        }
    }

    private static boolean uncouplePair(ShinMineCartEntity a, ShinMineCartEntity b) {
        boolean changed = false;
        if (a.coupledPositive() == b) {
            a.setCoupledPositive(null);
            changed = true;
        }
        if (a.coupledNegative() == b) {
            a.setCoupledNegative(null);
            changed = true;
        }
        if (b.coupledPositive() == a) {
            b.setCoupledPositive(null);
            changed = true;
        }
        if (b.coupledNegative() == a) {
            b.setCoupledNegative(null);
            changed = true;
        }
        return changed;
    }

    /**
     * 制御車の移動後、残り車両をレール上の定間隔へ置く。
     */
    public static void placeFollowers(ShinMineCartEntity control) {
        placeSide(control, true);
        placeSide(control, false);
    }

    private static void placeSide(ShinMineCartEntity control, boolean positive) {
        ShinMineCartEntity previous = control;
        ShinMineCartEntity next = positive ? control.coupledPositive() : control.coupledNegative();
        int guard = 0;
        while (next != null && guard++ < MAX_CONSIST) {
            Vec3 toward = next.position().subtract(previous.position());
            if (toward.lengthSqr() < 1.0E-6D) {
                toward = positive ? previous.heading() : previous.heading().scale(-1.0D);
            }
            Vec3 placed = previous.position();
            double remain = SPACING;
            Vec3 travel = toward.normalize();
            // 連結間隔ぶんだけレールに沿って置く
            while (remain > 1.0E-4D) {
                double step = Math.min(0.25D, remain);
                placed = RailPathAnalyzer.advance(next.level(), placed, travel, step, next);
                remain -= step;
            }
            next.setPos(placed.x, placed.y, placed.z);
            next.setHeading(travel);
            next.setDriveSpeed(control.driveSpeed());
            next.setDriveAcceleration(control.driveAcceleration());
            next.setDriveState(control.driveState());
            next.setDriveMode(control.driveMode());
            next.setMasconNotch(control.masconNotch());
            next.setReverse(control.reverse());
            next.setRailConnected(control.railConnected());
            next.setStopMarkerDistance(control.stopMarkerDistance());
            next.setDeltaMovement(next.travelHeading().scale(control.driveSpeed() / 20.0D));
            next.hasImpulse = true;
            next.syncDriveData();
            previous = next;
            next = positive ? next.coupledPositive() : next.coupledNegative();
        }
    }

    /**
     * 編成の制御車を選ぶ。運転可能な端の乗車車両を優先する。
     */
    public static ShinMineCartEntity controlCart(ShinMineCartEntity any) {
        ShinMineCartEntity fallback = any;
        ShinMineCartEntity firstOccupied = null;
        for (ShinMineCartEntity member : chain(any)) {
            if (member.isVehicle()) {
                if (firstOccupied == null) {
                    firstOccupied = member;
                }
                // 先端・終端の乗車車両があればそれを制御車にする
                if (member.canOperateDrive()) {
                    return member;
                }
            }
            fallback = member;
        }
        return firstOccupied != null ? firstOccupied : fallback;
    }

    /**
     * 先端または終端なら運転操作できる。
     */
    public static boolean isDriveEnd(ShinMineCartEntity cart) {
        return cart.coupledPositive() == null || cart.coupledNegative() == null;
    }

    public static boolean consistOccupied(ShinMineCartEntity any) {
        for (ShinMineCartEntity member : chain(any)) {
            if (member.isVehicle()) {
                return true;
            }
        }
        return false;
    }

    public static boolean consistEmergency(ShinMineCartEntity any) {
        for (ShinMineCartEntity member : chain(any)) {
            if (member.emergencyBrake()) {
                return true;
            }
        }
        return false;
    }
}
