package com.coffin299.shinminecart.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * HUD と演出のクライアント設定。
 */
public final class ClientConfig {
    public static final ClientConfig CONFIG;
    public static final ModConfigSpec SPEC;

    static {
        // Builder と設定ホルダを同時に構築する
        var pair = new ModConfigSpec.Builder().configure(ClientConfig::new);
        CONFIG = pair.getLeft();
        SPEC = pair.getRight();
    }

    public final ModConfigSpec.BooleanValue hudEnabled;
    public final ModConfigSpec.DoubleValue hudScale;
    public final ModConfigSpec.EnumValue<HudPosition> hudPosition;
    public final ModConfigSpec.EnumValue<SpeedUnit> speedUnit;
    public final ModConfigSpec.BooleanValue particlesEnabled;

    private ClientConfig(ModConfigSpec.Builder builder) {
        builder.comment("ShinMineCart client HUD and effects").push("hud");
        // HUD 表示
        hudEnabled = builder.comment("Show the riding HUD.")
                .define("hudEnabled", true);
        // HUD 倍率
        hudScale = builder.comment("HUD scale.")
                .defineInRange("hudScale", 1.0D, 0.5D, 2.5D);
        // HUD 位置
        hudPosition = builder.comment("HUD anchor position.")
                .defineEnum("hudPosition", HudPosition.BOTTOM_RIGHT);
        // 速度単位
        speedUnit = builder.comment("Speed display unit.")
                .defineEnum("speedUnit", SpeedUnit.BLOCKS_PER_SECOND);
        builder.pop();

        builder.push("effects");
        // 粒子
        particlesEnabled = builder.comment("Show speed particles while riding.")
                .define("particlesEnabled", true);
        builder.pop();
    }

    /**
     * HUD の配置。
     */
    public enum HudPosition {
        BOTTOM_RIGHT,
        BOTTOM_LEFT,
        TOP_RIGHT,
        TOP_LEFT
    }

    /**
     * 速度表示単位。
     */
    public enum SpeedUnit {
        BLOCKS_PER_SECOND,
        KILOMETERS_PER_HOUR
    }
}
