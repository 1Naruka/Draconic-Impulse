package com.draconicimpulse.entity;

import com.draconicimpulse.compat.iaf.IafCompat;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

public class DragonMagicCircleEntity extends Entity {
    public static final int ELEMENT_FIRE = 0;
    public static final int ELEMENT_ICE = 1;
    public static final int ELEMENT_LIGHTNING = 2;

    public static final int STYLE_CAST_VERTICAL = 0;
    public static final int STYLE_GROUND_SEAL = 1;
    public static final int STYLE_EXPANDING_RING = 2;
    public static final int STYLE_MULTI_RING_PILLAR = 3;
    public static final int STYLE_FORMATION_VERTICAL = 4;

    private static final EntityDataAccessor<Integer> DATA_ELEMENT =
            SynchedEntityData.defineId(DragonMagicCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STYLE =
            SynchedEntityData.defineId(DragonMagicCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_TARGET_RADIUS =
            SynchedEntityData.defineId(DragonMagicCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DURATION =
            SynchedEntityData.defineId(DragonMagicCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_CIRCLE_YAW =
            SynchedEntityData.defineId(DragonMagicCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CIRCLE_PITCH =
            SynchedEntityData.defineId(DragonMagicCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DRAGON_ID =
            SynchedEntityData.defineId(DragonMagicCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_HEIGHT =
            SynchedEntityData.defineId(DragonMagicCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_FORWARD_OFFSET =
            SynchedEntityData.defineId(DragonMagicCircleEntity.class, EntityDataSerializers.FLOAT);

    public DragonMagicCircleEntity(EntityType<? extends DragonMagicCircleEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.noCulling = true;
    }

    public static DragonMagicCircleEntity create(
            Level level,
            Vec3 pos,
            int element,
            int style,
            float targetRadius,
            int durationTicks,
            float yawDeg,
            float pitchDeg,
            int followDragonId,
            float columnHeight
    ) {
        return create(level, pos, element, style, targetRadius, durationTicks, yawDeg, pitchDeg, followDragonId, columnHeight, 0.55F);
    }

    public static DragonMagicCircleEntity create(
            Level level,
            Vec3 pos,
            int element,
            int style,
            float targetRadius,
            int durationTicks,
            float yawDeg,
            float pitchDeg,
            int followDragonId,
            float columnHeight,
            float forwardOffset
    ) {
        DragonMagicCircleEntity circle = new DragonMagicCircleEntity(ModEntities.DRAGON_MAGIC_CIRCLE.get(), level);
        circle.setPos(pos.x, pos.y, pos.z);
        circle.xo = pos.x;
        circle.yo = pos.y;
        circle.zo = pos.z;
        circle.setElement(element);
        circle.setStyle(style);
        circle.setTargetRadius(Math.max(0.4F, targetRadius));
        circle.setDuration(Math.max(4, durationTicks));
        circle.setCircleYaw(yawDeg);
        circle.setCirclePitch(pitchDeg);
        circle.setFollowDragonId(followDragonId);
        circle.setColumnHeight(Math.max(1.0F, columnHeight));
        circle.setForwardOffset(forwardOffset);
        return circle;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_ELEMENT, ELEMENT_FIRE);
        this.entityData.define(DATA_STYLE, STYLE_GROUND_SEAL);
        this.entityData.define(DATA_TARGET_RADIUS, 3.0F);
        this.entityData.define(DATA_DURATION, 20);
        this.entityData.define(DATA_CIRCLE_YAW, 0.0F);
        this.entityData.define(DATA_CIRCLE_PITCH, 0.0F);
        this.entityData.define(DATA_DRAGON_ID, -1);
        this.entityData.define(DATA_HEIGHT, 8.0F);
        this.entityData.define(DATA_FORWARD_OFFSET, 0.55F);
    }

    public int getElement() {
        return this.entityData.get(DATA_ELEMENT);
    }

    public void setElement(int element) {
        this.entityData.set(DATA_ELEMENT, Mth.clamp(element, ELEMENT_FIRE, ELEMENT_LIGHTNING));
    }

    public int getStyle() {
        return this.entityData.get(DATA_STYLE);
    }

    public void setStyle(int style) {
        this.entityData.set(DATA_STYLE, Mth.clamp(style, STYLE_CAST_VERTICAL, STYLE_FORMATION_VERTICAL));
    }

    public float getTargetRadius() {
        return this.entityData.get(DATA_TARGET_RADIUS);
    }

    public void setTargetRadius(float radius) {
        this.entityData.set(DATA_TARGET_RADIUS, radius);
    }

    public int getDuration() {
        return this.entityData.get(DATA_DURATION);
    }

    public void setDuration(int duration) {
        this.entityData.set(DATA_DURATION, Math.max(2, duration));
    }

    public float getCircleYaw() {
        return this.entityData.get(DATA_CIRCLE_YAW);
    }

    public void setCircleYaw(float yaw) {
        this.entityData.set(DATA_CIRCLE_YAW, yaw);
    }

    public float getCirclePitch() {
        return this.entityData.get(DATA_CIRCLE_PITCH);
    }

    public void setCirclePitch(float pitch) {
        this.entityData.set(DATA_CIRCLE_PITCH, pitch);
    }

    public int getFollowDragonId() {
        return this.entityData.get(DATA_DRAGON_ID);
    }

    public void setFollowDragonId(int dragonId) {
        this.entityData.set(DATA_DRAGON_ID, dragonId);
    }

    public float getColumnHeight() {
        return this.entityData.get(DATA_HEIGHT);
    }

    public void setColumnHeight(float height) {
        this.entityData.set(DATA_HEIGHT, height);
    }

    public float getForwardOffset() {
        return this.entityData.get(DATA_FORWARD_OFFSET);
    }

    public void setForwardOffset(float offset) {
        this.entityData.set(DATA_FORWARD_OFFSET, offset);
    }

    public void extendToAtLeastRemaining(int remainingTicks) {
        int desired = this.tickCount + Math.max(4, remainingTicks);
        if (desired > getDuration()) {
            setDuration(desired);
        }
    }

    public void beginFadeOut(int fadeOutTicks) {
        int desired = this.tickCount + Math.max(2, fadeOutTicks);
        if (desired < getDuration()) {
            setDuration(desired);
        }
    }

    @Override
    public void tick() {
        super.tick();
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();

        int dragonId = getFollowDragonId();
        if (dragonId >= 0) {
            TamableAnimal dragon = resolveFollowedDragon();
            if (dragon != null && dragon.isAlive() && !dragon.isRemoved() && !IafCompat.dragon(dragon).iaf$isModelDead()) {
                Vec3 anchor = computeFollowedAnchor(dragon, 1.0F);
                this.setPos(anchor.x, anchor.y, anchor.z);
                if (!this.level().isClientSide && getStyle() == STYLE_CAST_VERTICAL) {
                    Vec3 aim = computeFollowedAimDirection(dragon, 1.0F);
                    setCircleYaw(yawFromDirection(aim));
                    setCirclePitch(pitchFromDirection(aim));
                }
            } else if (!this.level().isClientSide && this.tickCount > 2) {
                beginFadeOut(5);
            }
        }

        if (!this.level().isClientSide && this.tickCount >= getDuration()) {
            this.discard();
        }
    }

    @Nullable
    public TamableAnimal resolveFollowedDragon() {
        int dragonId = getFollowDragonId();
        if (dragonId < 0) {
            return null;
        }
        Entity entity = this.level().getEntity(dragonId);
        return IafCompat.asDragonObj(entity) instanceof TamableAnimal dragon ? dragon : null;
    }

    public Vec3 computeFollowedAnchor(TamableAnimal dragon, float partialTick) {
        int style = getStyle();
        if (style == STYLE_CAST_VERTICAL) {
            return DragonSpellOrigin.compute(
                    dragon, DragonSpellOrigin.findDragonPilot(dragon), null, getForwardOffset(), partialTick
            ).circlePos();
        }
        if (style == STYLE_FORMATION_VERTICAL) {
            int slot = Mth.clamp(Math.round(getForwardOffset()), 0, DragonSpellOrigin.BARRAGE_COUNT - 1);
            return DragonSpellOrigin.computeBarrageCirclePos(dragon, slot, partialTick);
        }
        float scale = DragonSpellOrigin.getScale(dragon);
        Vec3 spine = DragonMath.computeSpinePivotPos(dragon, partialTick);
        Quaternionf quat = DragonMath.computeDragonBodyQuaternion(dragon, partialTick, 1.0F, 1.0F);
        Vector3f fwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(quat);
        double yAdjust = (style == STYLE_MULTI_RING_PILLAR) ? -0.55D * scale : 0.0D;
        return spine.add(fwd.x() * 0.35D * scale, fwd.y() * 0.35D * scale + yAdjust, fwd.z() * 0.35D * scale);
    }

    public Vec3 computeFollowedAimDirection(TamableAnimal dragon, float partialTick) {
        return DragonSpellOrigin.computeAimDirection(dragon, DragonSpellOrigin.findDragonPilot(dragon), null, partialTick);
    }

    public static float yawFromDirection(Vec3 dir) {
        return (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
    }

    public static float pitchFromDirection(Vec3 dir) {
        double horiz = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        return (float) (Mth.atan2(-dir.y, horiz) * Mth.RAD_TO_DEG);
    }

    public static Vec3 directionFromYawPitch(float yawDeg, float pitchDeg) {
        float yawRad = yawDeg * Mth.DEG_TO_RAD;
        float pitchRad = pitchDeg * Mth.DEG_TO_RAD;
        float cosP = Mth.cos(pitchRad);
        return new Vec3(-Mth.sin(yawRad) * cosP, -Mth.sin(pitchRad), Mth.cos(yawRad) * cosP).normalize();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double r = Math.max(6.0D, getTargetRadius() * 1.85D + Math.abs(getForwardOffset()) * 2.0D);
        double h = getStyle() == STYLE_MULTI_RING_PILLAR
                ? Math.max(r, getColumnHeight() + 4.0D)
                : r;
        return new AABB(
                getX() - r, getY() - r, getZ() - r,
                getX() + r, getY() + h, getZ() + r
        );
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        return distanceSqr < 256.0D * 256.0D;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setElement(tag.getInt("Element"));
        setStyle(tag.getInt("Style"));
        setTargetRadius(tag.contains("Radius") ? tag.getFloat("Radius") : 3.0F);
        setDuration(tag.contains("Duration") ? tag.getInt("Duration") : 20);
        setCircleYaw(tag.getFloat("CircleYaw"));
        setCirclePitch(tag.getFloat("CirclePitch"));
        setFollowDragonId(tag.contains("FollowDragonId") ? tag.getInt("FollowDragonId") : -1);
        setColumnHeight(tag.contains("ColumnHeight") ? tag.getFloat("ColumnHeight") : 8.0F);
        setForwardOffset(tag.contains("ForwardOffset") ? tag.getFloat("ForwardOffset") : 0.55F);
        this.tickCount = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Element", getElement());
        tag.putInt("Style", getStyle());
        tag.putFloat("Radius", getTargetRadius());
        tag.putInt("Duration", getDuration());
        tag.putFloat("CircleYaw", getCircleYaw());
        tag.putFloat("CirclePitch", getCirclePitch());
        tag.putInt("FollowDragonId", getFollowDragonId());
        tag.putFloat("ColumnHeight", getColumnHeight());
        tag.putFloat("ForwardOffset", getForwardOffset());
        tag.putInt("Age", this.tickCount);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
