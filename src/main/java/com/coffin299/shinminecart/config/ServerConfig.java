package com.coffin299.shinminecart.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * サーバー権威の運転・物理設定。
 */
public final class ServerConfig {
    public static final ServerConfig CONFIG;
    public static final ModConfigSpec SPEC;

    static {
        // Builder と設定ホルダを同時に構築する
        var pair = new ModConfigSpec.Builder().configure(ServerConfig::new);
        CONFIG = pair.getLeft();
        SPEC = pair.getRight();
    }

    public final ModConfigSpec.DoubleValue maxSpeed;
    public final ModConfigSpec.DoubleValue acceleration;
    public final ModConfigSpec.DoubleValue emptyCartDeceleration;
    public final ModConfigSpec.BooleanValue occupiedOnly;
    public final ModConfigSpec.DoubleValue emergencyDeceleration;
    public final ModConfigSpec.DoubleValue substepDistance;
    public final ModConfigSpec.IntValue maxSubsteps;
    public final ModConfigSpec.BooleanValue collisionDetection;
    public final ModConfigSpec.BooleanValue railFollowing;
    public final ModConfigSpec.BooleanValue curveSpeedLimit;
    public final ModConfigSpec.BooleanValue preventUnloadedChunkEntry;
    public final ModConfigSpec.BooleanValue stopMarkerEnabled;
    public final ModConfigSpec.DoubleValue stopMarkerLookAhead;
    public final ModConfigSpec.BooleanValue autoReturnEnabled;
    public final ModConfigSpec.IntValue autoReturnSeconds;

    private ServerConfig(ModConfigSpec.Builder builder) {
        builder.comment("ShinMineCart server-authoritative driving and physics").push("drive");
        // 最高速度 blocks/s
        maxSpeed = builder.comment("Maximum speed in blocks per second.")
                .defineInRange("maxSpeed", 256.0D, 1.0D, 512.0D);
        // 乗車中の加速度 blocks/s^2
        acceleration = builder.comment("Acceleration in blocks per second squared.")
                .defineInRange("acceleration", 8.0D, 0.1D, 128.0D);
        // 空車時の減速度 blocks/s^2
        emptyCartDeceleration = builder.comment("Deceleration of an empty cart in blocks per second squared.")
                .defineInRange("emptyCartDeceleration", 4.0D, 0.1D, 128.0D);
        // 乗車中のみ自動加速するか
        occupiedOnly = builder.comment("If true, auto acceleration only happens while occupied.")
                .define("occupiedOnly", true);
        // 緊急停止の減速度 blocks/s^2
        emergencyDeceleration = builder.comment("Emergency brake deceleration in blocks per second squared.")
                .defineInRange("emergencyDeceleration", 64.0D, 1.0D, 512.0D);
        builder.pop();

        builder.push("physics");
        // サブステップ距離
        substepDistance = builder.comment("Swept movement substep distance in blocks.")
                .defineInRange("substepDistance", 0.25D, 0.05D, 1.0D);
        // 1tick あたりの最大サブステップ数
        maxSubsteps = builder.comment("Maximum substeps per tick.")
                .defineInRange("maxSubsteps", 64, 8, 256);
        // 衝突検出
        collisionDetection = builder.comment("Enable swept block and entity collision.")
                .define("collisionDetection", true);
        // レール追従
        railFollowing = builder.comment("Follow vanilla rail shapes.")
                .define("railFollowing", true);
        // カーブ速度制限
        curveSpeedLimit = builder.comment("Limit speed on curves based on curvature.")
                .define("curveSpeedLimit", true);
        // 未ロードチャンク侵入禁止
        preventUnloadedChunkEntry = builder.comment("Brake before entering unloaded chunks.")
                .define("preventUnloadedChunkEntry", true);
        // 未作動パワードレールを停車指標にする
        stopMarkerEnabled = builder.comment("Show approximate distance to the next unpowered powered rail.")
                .define("stopMarkerEnabled", true);
        // 停車指標の先読み距離
        stopMarkerLookAhead = builder.comment("Look-ahead distance in blocks for the stop marker.")
                .defineInRange("stopMarkerLookAhead", 128.0D, 8.0D, 512.0D);
        builder.pop();

        builder.push("call");
        // 駅で未使用のまま放置したら自動帰還するか
        autoReturnEnabled = builder.comment("Automatically return an unused station cart to stabling.")
                .define("autoReturnEnabled", true);
        // 自動帰還までの秒数
        autoReturnSeconds = builder.comment("Seconds of unused idle on a station rail before auto-return.")
                .defineInRange("autoReturnSeconds", 60, 5, 3600);
        builder.pop();
    }

    private ServerConfig() {
        throw new UnsupportedOperationException();
    }
}
