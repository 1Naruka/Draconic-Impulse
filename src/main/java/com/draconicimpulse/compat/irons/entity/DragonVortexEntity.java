package com.draconicimpulse.compat.irons.entity;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonMath;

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

public class DragonVortexEntity extends Entity {
    public static final int ELEMENT_FIRE = 0;
    public static final int ELEMENT_ICE = 1;
    public static final int ELEMENT_LIGHTNING = 2;

    public static final int STYLE_FLAME_VORTEX = 0;
    public static final int STYLE_BLIZZARD_WING = 1;
    public static final int STYLE_THERMAL_UPDRAFT = 2;
    public static final int STYLE_FLAME_CYCLONE = 3;

    private static final EntityDataAccessor<Integer> DATA_ELEMENT =
            SynchedEntityData.defineId(DragonVortexEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STYLE =
            SynchedEntityData.defineId(DragonVortexEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_BASE_RADIUS =
            SynchedEntityData.defineId(DragonVortexEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TOP_RADIUS =
            SynchedEntityData.defineId(DragonVortexEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HEIGHT =
            SynchedEntityData.defineId(DragonVortexEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DURATION =
            SynchedEntityData.defineId(DragonVortexEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FOLLOW_DRAGON_ID =
            SynchedEntityData.defineId(DragonVortexEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_Y_OFFSET =
            SynchedEntityData.defineId(DragonVortexEntity.class, EntityDataSerializers.FLOAT);

    private int lerpSteps = 0;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    public DragonVortexEntity(EntityType<? extends DragonVortexEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.noCulling = true;
    }

    public static DragonVortexEntity create(
            Level level,
            Vec3 pos,
            int element,
            int style,
            float baseRadius,
            float topRadius,
            float height,
            int durationTicks,
            int followDragonId,
            float yOffset
    ) {
        DragonVortexEntity vortex = new DragonVortexEntity(IronsMagicEntities.DRAGON_VORTEX.get(), level);
        vortex.setPos(pos.x, pos.y, pos.z);
        vortex.xo = pos.x;
        vortex.yo = pos.y;
        vortex.zo = pos.z;
        vortex.setElement(element);
        vortex.setStyle(style);
        vortex.setBaseRadius(Math.max(0.4F, baseRadius));
        vortex.setTopRadius(Math.max(0.5F, topRadius));
        vortex.setHeight(Math.max(1.5F, height));
        vortex.setDuration(Math.max(6, durationTicks));
        vortex.setFollowDragonId(followDragonId);
        vortex.setYOffset(yOffset);
        return vortex;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_ELEMENT, ELEMENT_FIRE);
        this.entityData.define(DATA_STYLE, STYLE_FLAME_VORTEX);
        this.entityData.define(DATA_BASE_RADIUS, 2.2F);
        this.entityData.define(DATA_TOP_RADIUS, 5.5F);
        this.entityData.define(DATA_HEIGHT, 10.0F);
        this.entityData.define(DATA_DURATION, 80);
        this.entityData.define(DATA_FOLLOW_DRAGON_ID, -1);
        this.entityData.define(DATA_Y_OFFSET, 0.0F);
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
        this.entityData.set(DATA_STYLE, Mth.clamp(style, STYLE_FLAME_VORTEX, STYLE_FLAME_CYCLONE));
    }

    public float getBaseRadius() {
        return this.entityData.get(DATA_BASE_RADIUS);
    }

    public void setBaseRadius(float radius) {
        this.entityData.set(DATA_BASE_RADIUS, Math.max(0.25F, radius));
    }

    public float getTopRadius() {
        return this.entityData.get(DATA_TOP_RADIUS);
    }

    public void setTopRadius(float radius) {
        this.entityData.set(DATA_TOP_RADIUS, Math.max(0.25F, radius));
    }

    public float getVortexHeight() {
        return this.entityData.get(DATA_HEIGHT);
    }

    public void setHeight(float height) {
        this.entityData.set(DATA_HEIGHT, Math.max(1.0F, height));
    }

    public int getDuration() {
        return this.entityData.get(DATA_DURATION);
    }

    public void setDuration(int duration) {
        this.entityData.set(DATA_DURATION, Math.max(4, duration));
    }

    public int getFollowDragonId() {
        return this.entityData.get(DATA_FOLLOW_DRAGON_ID);
    }

    public void setFollowDragonId(int dragonId) {
        this.entityData.set(DATA_FOLLOW_DRAGON_ID, dragonId);
    }

    public float getYOffset() {
        return this.entityData.get(DATA_Y_OFFSET);
    }

    public void setYOffset(float offset) {
        this.entityData.set(DATA_Y_OFFSET, offset);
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

        if (this.level().isClientSide && this.lerpSteps > 0) {
            double nx = this.getX() + (this.lerpX - this.getX()) / (double) this.lerpSteps;
            double ny = this.getY() + (this.lerpY - this.getY()) / (double) this.lerpSteps;
            double nz = this.getZ() + (this.lerpZ - this.getZ()) / (double) this.lerpSteps;
            this.lerpSteps--;
            this.setPos(nx, ny, nz);
        }

        int dragonId = getFollowDragonId();
        if (dragonId >= 0) {
            TamableAnimal dragon = resolveFollowedDragon();
            if (dragon != null && dragon.isAlive() && !dragon.isRemoved() && !IafCompat.dragon(dragon).iaf$isModelDead()) {
                Vec3 anchor = computeFollowedAnchor(dragon, 1.0F);
                this.setPos(anchor.x, anchor.y, anchor.z);
            } else if (!this.level().isClientSide && this.tickCount > 2) {
                beginFadeOut(6);
            }
        }

        if (!this.level().isClientSide && this.tickCount >= getDuration()) {
            this.discard();
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        if (getStyle() == STYLE_FLAME_CYCLONE && !teleport) {
            this.lerpX = x;
            this.lerpY = y;
            this.lerpZ = z;
            this.lerpSteps = Math.max(1, Math.min(3, steps));
        } else {
            this.setPos(x, y, z);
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
        Vec3 spine = DragonMath.computeSpinePivotPos(dragon, partialTick);
        return new Vec3(spine.x, spine.y + getYOffset(), spine.z);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double r = Math.max(8.0D, Math.max(getBaseRadius(), getTopRadius()) * 2.2D);
        double down = Math.max(4.0D, getVortexHeight() * 0.65D);
        double h = Math.max(8.0D, getVortexHeight() + 4.0D);
        return new AABB(
                getX() - r, getY() - down, getZ() - r,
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
        setBaseRadius(tag.contains("BaseRadius") ? tag.getFloat("BaseRadius") : 2.2F);
        setTopRadius(tag.contains("TopRadius") ? tag.getFloat("TopRadius") : 5.5F);
        setHeight(tag.contains("Height") ? tag.getFloat("Height") : 10.0F);
        setDuration(tag.contains("Duration") ? tag.getInt("Duration") : 80);
        setFollowDragonId(tag.contains("FollowDragonId") ? tag.getInt("FollowDragonId") : -1);
        setYOffset(tag.getFloat("YOffset"));
        this.tickCount = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Element", getElement());
        tag.putInt("Style", getStyle());
        tag.putFloat("BaseRadius", getBaseRadius());
        tag.putFloat("TopRadius", getTopRadius());
        tag.putFloat("Height", getVortexHeight());
        tag.putInt("Duration", getDuration());
        tag.putInt("FollowDragonId", getFollowDragonId());
        tag.putFloat("YOffset", getYOffset());
        tag.putInt("Age", this.tickCount);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
