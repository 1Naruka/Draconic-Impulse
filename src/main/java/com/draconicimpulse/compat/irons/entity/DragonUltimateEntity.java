package com.draconicimpulse.compat.irons.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public class DragonUltimateEntity extends Entity {
    public static final int ELEMENT_FIRE = 0;
    public static final int ELEMENT_ICE = 1;
    public static final int ELEMENT_LIGHTNING = 2;

    private static final EntityDataAccessor<Integer> DATA_ELEMENT =
            SynchedEntityData.defineId(DragonUltimateEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(DragonUltimateEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DURATION =
            SynchedEntityData.defineId(DragonUltimateEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SKY_HEIGHT =
            SynchedEntityData.defineId(DragonUltimateEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_STAR_X =
            SynchedEntityData.defineId(DragonUltimateEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_STAR_Y =
            SynchedEntityData.defineId(DragonUltimateEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_STAR_Z =
            SynchedEntityData.defineId(DragonUltimateEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_SEED =
            SynchedEntityData.defineId(DragonUltimateEntity.class, EntityDataSerializers.INT);

    public DragonUltimateEntity(EntityType<? extends DragonUltimateEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.noCulling = true;
    }

    public static DragonUltimateEntity create(
            Level level,
            Vec3 groundCenter,
            int element,
            float radius,
            int durationTicks,
            float skyHeight,
            Vec3 focalOffset
    ) {
        DragonUltimateEntity entity = new DragonUltimateEntity(IronsMagicEntities.DRAGON_ULTIMATE.get(), level);
        entity.setPos(groundCenter.x, groundCenter.y, groundCenter.z);
        entity.xo = groundCenter.x;
        entity.yo = groundCenter.y;
        entity.zo = groundCenter.z;
        entity.setElement(element);
        entity.setRadius(radius);
        entity.setDuration(durationTicks);
        entity.setSkyHeight(skyHeight);
        entity.setFocalOffset(focalOffset);
        entity.setVisualSeed(level.random.nextInt());
        return entity;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_ELEMENT, ELEMENT_FIRE);
        this.entityData.define(DATA_RADIUS, 76.0F);
        this.entityData.define(DATA_DURATION, 215);
        this.entityData.define(DATA_SKY_HEIGHT, 64.0F);
        this.entityData.define(DATA_STAR_X, 0.0F);
        this.entityData.define(DATA_STAR_Y, 8.0F);
        this.entityData.define(DATA_STAR_Z, 0.0F);
        this.entityData.define(DATA_SEED, 1);
    }

    public int getElement() {
        return this.entityData.get(DATA_ELEMENT);
    }

    public void setElement(int element) {
        this.entityData.set(DATA_ELEMENT, Mth.clamp(element, ELEMENT_FIRE, ELEMENT_LIGHTNING));
    }

    public float getRadius() {
        return this.entityData.get(DATA_RADIUS);
    }

    public void setRadius(float radius) {
        this.entityData.set(DATA_RADIUS, Math.max(10.0F, radius));
    }

    public int getDuration() {
        return this.entityData.get(DATA_DURATION);
    }

    public void setDuration(int duration) {
        this.entityData.set(DATA_DURATION, Math.max(20, duration));
    }

    public float getSkyHeight() {
        return this.entityData.get(DATA_SKY_HEIGHT);
    }

    public void setSkyHeight(float skyHeight) {
        this.entityData.set(DATA_SKY_HEIGHT, Math.max(12.0F, skyHeight));
    }

    public float getFocalX() {
        return this.entityData.get(DATA_STAR_X);
    }

    public float getFocalY() {
        return this.entityData.get(DATA_STAR_Y);
    }

    public float getFocalZ() {
        return this.entityData.get(DATA_STAR_Z);
    }

    public void setFocalOffset(Vec3 offset) {
        this.entityData.set(DATA_STAR_X, (float) offset.x);
        this.entityData.set(DATA_STAR_Y, (float) offset.y);
        this.entityData.set(DATA_STAR_Z, (float) offset.z);
    }

    public int getVisualSeed() {
        return this.entityData.get(DATA_SEED);
    }

    public void setVisualSeed(int seed) {
        this.entityData.set(DATA_SEED, seed);
    }

    @Override
    public void tick() {
        super.tick();
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();

        if (!this.level().isClientSide && this.tickCount >= getDuration()) {
            this.discard();
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double focalPad = Math.max(Math.abs(getFocalX()), Math.abs(getFocalZ()));
        double r = Math.max(88.0D, getRadius() * 1.55D + focalPad);
        double h = Math.max(115.0D, Math.max(getSkyHeight() + 56.0D, getFocalY() + getRadius() * 1.25D));
        return new AABB(
                getX() - r, getY() - 56.0D, getZ() - r,
                getX() + r, getY() + h, getZ() + r
        );
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        return distanceSqr < 512.0D * 512.0D;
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
        setRadius(tag.contains("Radius") ? tag.getFloat("Radius") : 45.0F);
        setDuration(tag.contains("Duration") ? tag.getInt("Duration") : 175);
        setSkyHeight(tag.contains("SkyHeight") ? tag.getFloat("SkyHeight") : 46.0F);
        setFocalOffset(new Vec3(tag.getFloat("FocalX"), tag.getFloat("FocalY"), tag.getFloat("FocalZ")));
        setVisualSeed(tag.getInt("Seed"));
        this.tickCount = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Element", getElement());
        tag.putFloat("Radius", getRadius());
        tag.putInt("Duration", getDuration());
        tag.putFloat("SkyHeight", getSkyHeight());
        tag.putFloat("FocalX", getFocalX());
        tag.putFloat("FocalY", getFocalY());
        tag.putFloat("FocalZ", getFocalZ());
        tag.putInt("Seed", getVisualSeed());
        tag.putInt("Age", this.tickCount);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
