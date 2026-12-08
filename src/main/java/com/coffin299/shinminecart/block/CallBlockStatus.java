package com.coffin299.shinminecart.block;

import net.minecraft.util.StringRepresentable;

/**
 * 呼び出しブロックの表示・動作状態。
 */
public enum CallBlockStatus implements StringRepresentable {
    IDLE("idle"),
    CALLING("calling"),
    DISPATCH("dispatch"),
    UNAVAILABLE("unavailable");

    private final String name;

    CallBlockStatus(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
