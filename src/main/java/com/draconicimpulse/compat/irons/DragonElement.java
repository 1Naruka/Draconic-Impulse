package com.draconicimpulse.compat.irons;

import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;

import io.redspace.ironsspellbooks.damage.ISSDamageTypes;
import org.joml.Vector4f;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;

import javax.annotation.Nullable;

public enum DragonElement {
    FIRE(
            "fire",
            0xFF6B2B,
            new Vector4f(1.0F, 0.56F, 0.22F, 1.0F),
            new Vector4f(0.16F, 0.04F, 0.02F, 0.68F),
            new Vector4f(0.95F, 0.42F, 0.14F, 0.78F),
            ISSDamageTypes.FIRE_MAGIC
    ),
    ICE(
            "ice",
            0x6CE4FF,
            new Vector4f(0.55F, 0.90F, 1.0F, 1.0F),
            new Vector4f(0.02F, 0.08F, 0.14F, 0.68F),
            new Vector4f(0.35F, 0.78F, 0.95F, 0.78F),
            ISSDamageTypes.ICE_MAGIC
    ),
    LIGHTNING(
            "lightning",
            0xB875FF,
            new Vector4f(0.76F, 0.50F, 1.0F, 1.0F),
            new Vector4f(0.09F, 0.03F, 0.16F, 0.68F),
            new Vector4f(0.68F, 0.36F, 0.95F, 0.78F),
            ISSDamageTypes.LIGHTNING_MAGIC
    );

    private final String id;
    private final int rgbColor;
    private final Vector4f wheelLineColor;
    private final Vector4f wheelBackgroundColor;
    private final Vector4f wheelHighlightColor;
    private final ResourceKey<DamageType> damageType;

    DragonElement(
            String id,
            int rgbColor,
            Vector4f wheelLineColor,
            Vector4f wheelBackgroundColor,
            Vector4f wheelHighlightColor,
            ResourceKey<DamageType> damageType
    ) {
        this.id = id;
        this.rgbColor = rgbColor;
        this.wheelLineColor = wheelLineColor;
        this.wheelBackgroundColor = wheelBackgroundColor;
        this.wheelHighlightColor = wheelHighlightColor;
        this.damageType = damageType;
    }

    public String getId() {
        return id;
    }

    public int getRgbColor() {
        return rgbColor;
    }

    public int getArgbColor(int alpha) {
        return ((alpha & 0xFF) << 24) | (rgbColor & 0xFFFFFF);
    }

    public Vector4f getWheelLineColor() {
        return wheelLineColor;
    }

    public Vector4f getWheelBackgroundColor() {
        return wheelBackgroundColor;
    }

    public Vector4f getWheelHighlightColor() {
        return wheelHighlightColor;
    }

    public ResourceKey<DamageType> getDamageType() {
        return damageType;
    }

    public MutableComponent getDisplayName() {
        return Component.translatable("element.draconicimpulse." + id)
                .withStyle(Style.EMPTY.withColor(rgbColor));
    }

    public static DragonElement fromDragon(@Nullable Entity dragon) {
        if (!IafCompat.isDragon(dragon)) {
            return FIRE;
        }
        DragonKind kind = IafCompat.dragon(dragon).iaf$getDragonKind();
        if (kind == DragonKind.ICE) {
            return ICE;
        }
        if (kind == DragonKind.LIGHTNING) {
            return LIGHTNING;
        }
        return FIRE;
    }
}
