package com.draconicimpulse.compat.irons.entity;

import com.draconicimpulse.entity.DragonMagicCircleEntity;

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

public class DragonLanceEntity extends Entity {
    public static final int ELEMENT_FIRE = 0;
    public static final int ELEMENT_ICE = 1;
    public static final int ELEMENT_LIGHTNING = 2;

    public static final int MODE_PROJECTILE = 0;
    public static final int MODE_GROUND_ERUPT = 1;
    public static final int MODE_SKY_FALL = 2;

    private static final EntityDataAccessor<Integer> DATA_ELEMENT =
            SynchedEntityData.defineId(DragonLanceEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(DragonLanceEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_LENGTH =
            SynchedEntityData.defineId(DragonLanceEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(DragonLanceEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DURATION =
            SynchedEntityData.defineId(DragonLanceEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_YAW =
            SynchedEntityData.defineId(DragonLanceEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PITCH =
            SynchedEntityData.defineId(DragonLanceEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_SPIN_SPEED =
            SynchedEntityData.defineId(DragonLanceEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_VX =
            SynchedEntityData.defineId(DragonLanceEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_VY =
            SynchedEntityData.defineId(DragonLanceEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_VZ =
            SynchedEntityData.defineId(DragonLanceEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_IMPACT_TICK =
            SynchedEntityData.defineId(DragonLanceEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HAS_ARCS =
            SynchedEntityData.defineId(DragonLanceEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_SEED =
            SynchedEntityData.defineId(DragonLanceEntity.class, EntityDataSerializers.INT);

    public DragonLanceEntity(EntityType<? extends DragonLanceEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.noCulling = true;
    }

    public static DragonLanceEntity createProjectile(
            Level level,
            Vec3 origin,
            Vec3 velocity,
            int element,
            int mode,
            float length,
            float radius,
            float spinSpeedDegPerTick,
            int maxDurationTicks,
            boolean hasElectricArcs
    ) {
        DragonLanceEntity lance = new DragonLanceEntity(IronsMagicEntities.DRAGON_LANCE.get(), level);
        lance.setPos(origin.x, origin.y, origin.z);
        lance.xo = origin.x;
        lance.yo = origin.y;
        lance.zo = origin.z;
        Vec3 dir = velocity.lengthSqr() > 1.0E-6D ? velocity.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        lance.setElement(element);
        lance.setMode(mode);
        lance.setLanceLength(Math.max(0.8F, length));
        lance.setLanceRadius(Math.max(0.08F, radius));
        lance.setDuration(Math.max(4, maxDurationTicks));
        lance.setLanceYaw(DragonMagicCircleEntity.yawFromDirection(dir));
        lance.setLancePitch(DragonMagicCircleEntity.pitchFromDirection(dir));
        lance.setSpinSpeed(spinSpeedDegPerTick);
        lance.setFlightVelocity(velocity);
        lance.setImpactTick(-1);
        lance.setHasArcs(hasElectricArcs);
        lance.setVisualSeed(level.random.nextInt());
        return lance;
    }

    public static DragonLanceEntity createGroundEruption(
            Level level,
            Vec3 basePos,
            int element,
            float height,
            float radius,
            float yawDeg,
            float tiltPitchDeg,
            int durationTicks
    ) {
        DragonLanceEntity lance = new DragonLanceEntity(IronsMagicEntities.DRAGON_LANCE.get(), level);
        lance.setPos(basePos.x, basePos.y, basePos.z);
        lance.xo = basePos.x;
        lance.yo = basePos.y;
        lance.zo = basePos.z;
        lance.setElement(element);
        lance.setMode(MODE_GROUND_ERUPT);
        lance.setLanceLength(Math.max(1.2F, height));
        lance.setLanceRadius(Math.max(0.18F, radius));
        lance.setDuration(Math.max(8, durationTicks));
        lance.setLanceYaw(yawDeg);
        lance.setLancePitch(tiltPitchDeg);
        lance.setSpinSpeed(0.0F);
        lance.setFlightVelocity(Vec3.ZERO);
        lance.setImpactTick(-1);
        lance.setHasArcs(false);
        lance.setVisualSeed(level.random.nextInt());
        return lance;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_ELEMENT, ELEMENT_ICE);
        this.entityData.define(DATA_MODE, MODE_PROJECTILE);
        this.entityData.define(DATA_LENGTH, 4.0F);
        this.entityData.define(DATA_RADIUS, 0.45F);
        this.entityData.define(DATA_DURATION, 30);
        this.entityData.define(DATA_YAW, 0.0F);
        this.entityData.define(DATA_PITCH, 0.0F);
        this.entityData.define(DATA_SPIN_SPEED, 12.0F);
        this.entityData.define(DATA_VX, 0.0F);
        this.entityData.define(DATA_VY, 0.0F);
        this.entityData.define(DATA_VZ, 0.0F);
        this.entityData.define(DATA_IMPACT_TICK, -1);
        this.entityData.define(DATA_HAS_ARCS, false);
        this.entityData.define(DATA_SEED, 1);
    }

    public int getElement() {
        return this.entityData.get(DATA_ELEMENT);
    }

    public void setElement(int element) {
        this.entityData.set(DATA_ELEMENT, Mth.clamp(element, ELEMENT_FIRE, ELEMENT_LIGHTNING));
    }

    public int getMode() {
        return this.entityData.get(DATA_MODE);
    }

    public void setMode(int mode) {
        this.entityData.set(DATA_MODE, Mth.clamp(mode, MODE_PROJECTILE, MODE_SKY_FALL));
    }

    public float getLanceLength() {
        return this.entityData.get(DATA_LENGTH);
    }

    public void setLanceLength(float length) {
        this.entityData.set(DATA_LENGTH, Math.max(0.5F, length));
    }

    public float getLanceRadius() {
        return this.entityData.get(DATA_RADIUS);
    }

    public void setLanceRadius(float radius) {
        this.entityData.set(DATA_RADIUS, Math.max(0.06F, radius));
    }

    public int getDuration() {
        return this.entityData.get(DATA_DURATION);
    }

    public void setDuration(int duration) {
        this.entityData.set(DATA_DURATION, Math.max(2, duration));
    }

    public float getLanceYaw() {
        return this.entityData.get(DATA_YAW);
    }

    public void setLanceYaw(float yaw) {
        this.entityData.set(DATA_YAW, yaw);
    }

    public float getLancePitch() {
        return this.entityData.get(DATA_PITCH);
    }

    public void setLancePitch(float pitch) {
        this.entityData.set(DATA_PITCH, pitch);
    }

    public float getSpinSpeed() {
        return this.entityData.get(DATA_SPIN_SPEED);
    }

    public void setSpinSpeed(float speed) {
        this.entityData.set(DATA_SPIN_SPEED, speed);
    }

    public Vec3 getFlightVelocity() {
        return new Vec3(
                this.entityData.get(DATA_VX),
                this.entityData.get(DATA_VY),
                this.entityData.get(DATA_VZ)
        );
    }

    public void setFlightVelocity(Vec3 vel) {
        this.entityData.set(DATA_VX, (float) vel.x);
        this.entityData.set(DATA_VY, (float) vel.y);
        this.entityData.set(DATA_VZ, (float) vel.z);
    }

    public int getImpactTick() {
        return this.entityData.get(DATA_IMPACT_TICK);
    }

    public void setImpactTick(int tick) {
        this.entityData.set(DATA_IMPACT_TICK, tick);
    }

    public boolean hasArcs() {
        return this.entityData.get(DATA_HAS_ARCS);
    }

    public void setHasArcs(boolean hasArcs) {
        this.entityData.set(DATA_HAS_ARCS, hasArcs);
    }

    public int getVisualSeed() {
        return this.entityData.get(DATA_SEED);
    }

    public void setVisualSeed(int seed) {
        this.entityData.set(DATA_SEED, seed);
    }

    public void embedAt(Vec3 impactPos, int embedTicks) {
        this.setPos(impactPos.x, impactPos.y, impactPos.z);
        this.setFlightVelocity(Vec3.ZERO);
        this.setImpactTick(Math.max(1, this.tickCount));
        this.setDuration(this.tickCount + Math.max(3, embedTicks));
    }

    @Override
    public void tick() {
        super.tick();
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();

        int mode = getMode();
        if ((mode == MODE_PROJECTILE || mode == MODE_SKY_FALL) && getImpactTick() < 0) {
            double vx = this.entityData.get(DATA_VX);
            double vy = this.entityData.get(DATA_VY);
            double vz = this.entityData.get(DATA_VZ);
            if (vx * vx + vy * vy + vz * vz > 1.0E-8D) {
                this.setPos(this.getX() + vx, this.getY() + vy, this.getZ() + vz);
            }
        }

        if (!this.level().isClientSide && this.tickCount >= getDuration()) {
            this.discard();
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        if (getImpactTick() >= 0 || teleport) {
            this.setPos(x, y, z);
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double ext = Math.max(6.0D, getLanceLength() * 2.0D + getLanceRadius() * 3.0D);
        return new AABB(
                getX() - ext, getY() - ext, getZ() - ext,
                getX() + ext, getY() + ext, getZ() + ext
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
        setMode(tag.getInt("Mode"));
        setLanceLength(tag.contains("Length") ? tag.getFloat("Length") : 4.0F);
        setLanceRadius(tag.contains("Radius") ? tag.getFloat("Radius") : 0.45F);
        setDuration(tag.contains("Duration") ? tag.getInt("Duration") : 30);
        setLanceYaw(tag.getFloat("Yaw"));
        setLancePitch(tag.getFloat("Pitch"));
        setSpinSpeed(tag.getFloat("SpinSpeed"));
        setFlightVelocity(new Vec3(tag.getFloat("Vx"), tag.getFloat("Vy"), tag.getFloat("Vz")));
        setImpactTick(tag.contains("ImpactTick") ? tag.getInt("ImpactTick") : -1);
        setHasArcs(tag.getBoolean("HasArcs"));
        setVisualSeed(tag.getInt("Seed"));
        this.tickCount = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Element", getElement());
        tag.putInt("Mode", getMode());
        tag.putFloat("Length", getLanceLength());
        tag.putFloat("Radius", getLanceRadius());
        tag.putInt("Duration", getDuration());
        tag.putFloat("Yaw", getLanceYaw());
        tag.putFloat("Pitch", getLancePitch());
        tag.putFloat("SpinSpeed", getSpinSpeed());
        tag.putFloat("Vx", this.entityData.get(DATA_VX));
        tag.putFloat("Vy", this.entityData.get(DATA_VY));
        tag.putFloat("Vz", this.entityData.get(DATA_VZ));
        tag.putInt("ImpactTick", getImpactTick());
        tag.putBoolean("HasArcs", hasArcs());
        tag.putInt("Seed", getVisualSeed());
        tag.putInt("Age", this.tickCount);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
