package com.coffin299.shinminecart.network;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * クライアントが受け取った HUD 用ステータス。Minecraft クライアントクラスは持たない。
 */
public final class ClientCartStatus {
    private static final Map<Integer, CartStatusPayload> LAST = new ConcurrentHashMap<>();

    private ClientCartStatus() {
    }

    public static void accept(CartStatusPayload payload) {
        LAST.put(payload.entityId(), payload);
    }

    public static CartStatusPayload get(int entityId) {
        return LAST.get(entityId);
    }
}
