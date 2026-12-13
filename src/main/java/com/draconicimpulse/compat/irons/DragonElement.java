package com.draconicimpulse.compat.irons;

import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;
import io.redspace.ironsspellbooks.damage.ISSDamageTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import org.joml.Vector4f;

import javax.annotation.Nullable;

public enum DragonElement {
    FIRE(
            "fire",
            0xFF6B2B,
            new Vector4f(1.0f, 0.56f, 0.22f, 1.0f),
            new Vector4f(0.16f, 0.04f, 0.02f, 0.68f),
            new Vector4f(0.95f, 0.42f, 0.14f, 0.78f),
            ISSDamageTypes.FIRE_MAGIC
    ),
    ICE(
            "ice",
            0x6CE4FF,
            new Vector4f(0.55f, 0.90f, 1.0f, 1.0f),
            new Vector4f(0.02f, 0.08f, 0.14f, 0.68f),
            new Vector4f(0.35f, 0.78f, 0.95f, 0.78f),
            ISSDamageTypes.ICE_MAGIC
    ),
    LIGHTNING(
            "lightning",
            0xB875FF,
            new Vector4f(0.76f, 0.50f, 1.0f, 1.0f),
            new Vector4f(0.09f, 0.03f, 0.16f, 0.68f),
            new Vector4f(0.68f, 0.36f, 0.95f, 0.78f),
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
