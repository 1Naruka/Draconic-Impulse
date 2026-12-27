package com.draconicimpulse.compat.irons.entity;

import com.draconicimpulse.entity.DragonSpellEntity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class DragonConstructEntity extends DragonSpellEntity {
    public static final int STYLE_GLACIER_BLOCK = 0;
    public static final int STYLE_MAGMA_METEOR = 1;
    public static final int STYLE_FULMINATING_ORB = 2;
    public static final int STYLE_TEMPEST_CAGE = 3;
    public static final int STYLE_LIGHTNING_BOLT = 4;
    public static final int STYLE_IMPLOSION_CORE = 5;
    public static final int STYLE_EMBER_BRAND = 6;
    public static final int STYLE_AVALANCHE_SLAB = 7;

    private static final EntityDataAccessor<Integer> DATA_ELEMENT =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STYLE =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HEIGHT =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_IMPACT =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_DURATION =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_TARGET_X =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TARGET_Y =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TARGET_Z =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_VX =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_VY =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_VZ =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_GRAVITY =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DRAG =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_EXTRA_INT =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEED =
            SynchedEntityData.defineId(DragonConstructEntity.class, EntityDataSerializers.INT);

    private double simVx;
    private double simVy;
    private double simVz;
    private boolean simVelInitialized = false;
    private double glacierFallSpeed = 0.0D;

    public DragonConstructEntity(EntityType<? extends DragonConstructEntity> type, Level level) {
        super(type, level);
    }

    public static DragonConstructEntity createGlacierBlock(
            Level level,
            Vec3 spawnPos,
            double groundTargetY,
            float radius,
            int hoverTicks,
            int maxDurationTicks
    ) {
        DragonConstructEntity e = new DragonConstructEntity(IronsMagicEntities.DRAGON_CONSTRUCT.get(), level);
        e.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        e.xo = spawnPos.x;
        e.yo = spawnPos.y;
        e.zo = spawnPos.z;
        e.setElement(ELEMENT_ICE);
        e.setStyle(STYLE_GLACIER_BLOCK);
        e.setRadius(Math.max(0.8F, radius));
        e.setConstructHeight(Math.max(1.2F, radius * 1.45F));
        e.setDuration(Math.max(hoverTicks + 12, maxDurationTicks));
        e.setTargetPos(new Vec3(spawnPos.x, groundTargetY, spawnPos.z));
        e.setInitialVelocity(Vec3.ZERO);
        e.setMotionParams(0.52F, 3.40F); // accel, maxFallSpeed
        e.setExtraInt(hoverTicks);
        e.setVisualSeed(level.random.nextInt());
        return e;
    }

    public static DragonConstructEntity createMeteor(
            Level level,
            Vec3 startPos,
            Vec3 initialVel,
            float radius,
            float gravity,
            float drag,
            int maxDurationTicks,
            boolean solarVariant
    ) {
        DragonConstructEntity e = new DragonConstructEntity(IronsMagicEntities.DRAGON_CONSTRUCT.get(), level);
        e.setPos(startPos.x, startPos.y, startPos.z);
        e.xo = startPos.x;
        e.yo = startPos.y;
        e.zo = startPos.z;
        e.setElement(ELEMENT_FIRE);
        e.setStyle(STYLE_MAGMA_METEOR);
        e.setRadius(Math.max(0.35F, radius));
        e.setConstructHeight(radius * 2.0F);
        e.setDuration(Math.max(8, maxDurationTicks));
        e.setInitialVelocity(initialVel);
        e.setMotionParams(gravity, drag);
        e.setExtraInt(solarVariant ? 1 : 0);
        e.setVisualSeed(level.random.nextInt());
        return e;
    }

    public static DragonConstructEntity createFulminatingOrb(
            Level level,
            Vec3 startPos,
            Vec3 velocity,
            float radius,
            int durationTicks
    ) {
        DragonConstructEntity e = new DragonConstructEntity(IronsMagicEntities.DRAGON_CONSTRUCT.get(), level);
        e.setPos(startPos.x, startPos.y, startPos.z);
        e.xo = startPos.x;
        e.yo = startPos.y;
        e.zo = startPos.z;
        e.setElement(ELEMENT_LIGHTNING);
        e.setStyle(STYLE_FULMINATING_ORB);
        e.setRadius(Math.max(0.5F, radius));
        e.setConstructHeight(radius * 2.0F);
        e.setDuration(Math.max(10, durationTicks));
        e.setInitialVelocity(velocity);
        e.setMotionParams(0.0F, 1.0F);
        e.setVisualSeed(level.random.nextInt());
        return e;
    }

    public static DragonConstructEntity createTempestCage(
            Level level,
            Vec3 center,
            float cageRadius,
            float pillarHeight,
            int pillarCount,
            int durationTicks
    ) {
        DragonConstructEntity e = new DragonConstructEntity(IronsMagicEntities.DRAGON_CONSTRUCT.get(), level);
        e.setPos(center.x, center.y, center.z);
        e.xo = center.x;
        e.yo = center.y;
        e.zo = center.z;
        e.setElement(ELEMENT_LIGHTNING);
        e.setStyle(STYLE_TEMPEST_CAGE);
        e.setRadius(Math.max(2.0F, cageRadius));
        e.setConstructHeight(Math.max(3.0F, pillarHeight));
        e.setDuration(Math.max(12, durationTicks));
        e.setInitialVelocity(Vec3.ZERO);
        e.setMotionParams(0.0F, 1.0F);
        e.setExtraInt(Mth.clamp(pillarCount, 4, 12));
        e.setVisualSeed(level.random.nextInt());
        return e;
    }

    public static DragonConstructEntity createLightningBolt(
            Level level,
            Vec3 start,
            Vec3 end,
            float thickness,
            int durationTicks,
            int branchCount
    ) {
        DragonConstructEntity e = new DragonConstructEntity(IronsMagicEntities.DRAGON_CONSTRUCT.get(), level);
        e.setPos(start.x, start.y, start.z);
        e.xo = start.x;
        e.yo = start.y;
        e.zo = start.z;
        e.setElement(ELEMENT_LIGHTNING);
        e.setStyle(STYLE_LIGHTNING_BOLT);
        e.setRadius(Math.max(0.06F, thickness));
        e.setConstructHeight((float) Math.max(0.5D, start.distanceTo(end)));
        e.setDuration(Math.max(4, durationTicks));
        e.setTargetPos(end);
        e.setInitialVelocity(Vec3.ZERO);
        e.setMotionParams(0.0F, 1.0F);
        e.setExtraInt(Mth.clamp(branchCount, 0, 5));
        e.setVisualSeed(level.random.nextInt());
        return e;
    }

    public static DragonConstructEntity createImplosionCore(
            Level level,
            Vec3 center,
            float radius,
            int suctionTicks,
            int totalDurationTicks
    ) {
        DragonConstructEntity e = new DragonConstructEntity(IronsMagicEntities.DRAGON_CONSTRUCT.get(), level);
        e.setPos(center.x, center.y, center.z);
        e.xo = center.x;
        e.yo = center.y;
        e.zo = center.z;
        e.setElement(ELEMENT_FIRE);
        e.setStyle(STYLE_IMPLOSION_CORE);
        e.setRadius(Math.max(1.5F, radius));
        e.setConstructHeight(Math.max(2.0F, radius * 2.0F));
        e.setDuration(Math.max(suctionTicks + 8, totalDurationTicks));
        e.setInitialVelocity(Vec3.ZERO);
        e.setMotionParams(0.0F, 1.0F);
        e.setExtraInt(Math.max(4, suctionTicks));
        e.setVisualSeed(level.random.nextInt());
        return e;
    }

    public static DragonConstructEntity createEmberBrand(
            Level level,
            Entity target,
            float radius,
            int durationTicks
    ) {
        DragonConstructEntity e = new DragonConstructEntity(IronsMagicEntities.DRAGON_CONSTRUCT.get(), level);
        double cy = target.getY() + target.getBbHeight() * 0.45D;
        e.setPos(target.getX(), cy, target.getZ());
        e.xo = target.getX();
        e.yo = cy;
        e.zo = target.getZ();
        e.setElement(ELEMENT_FIRE);
        e.setStyle(STYLE_EMBER_BRAND);
        e.setRadius(Math.max(0.65F, radius));
        e.setConstructHeight(Math.max(1.0F, target.getBbHeight()));
        e.setDuration(Math.max(8, durationTicks));
        e.setInitialVelocity(Vec3.ZERO);
        e.setMotionParams(0.0F, 1.0F);
        e.setExtraInt(target.getId());
        e.setVisualSeed(level.random.nextInt());
        return e;
    }

    public static DragonConstructEntity createAvalancheSlab(
            Level level,
            Vec3 spawnPos,
            Vec3 initialVel,
            double groundTargetY,
            float radius,
            float gravity,
            int maxDurationTicks
    ) {
        DragonConstructEntity e = new DragonConstructEntity(IronsMagicEntities.DRAGON_CONSTRUCT.get(), level);
        e.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        e.xo = spawnPos.x;
        e.yo = spawnPos.y;
        e.zo = spawnPos.z;
        e.setElement(ELEMENT_ICE);
        e.setStyle(STYLE_AVALANCHE_SLAB);
        e.setRadius(Math.max(0.65F, radius));
        e.setConstructHeight(Math.max(1.0F, radius * 1.35F));
        e.setDuration(Math.max(12, maxDurationTicks));
        e.setTargetPos(new Vec3(spawnPos.x, groundTargetY, spawnPos.z));
        e.setInitialVelocity(initialVel);
        e.setMotionParams(gravity, 0.99F);
        e.setVisualSeed(level.random.nextInt());
        return e;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_ELEMENT, ELEMENT_FIRE);
        this.entityData.define(DATA_STYLE, STYLE_MAGMA_METEOR);
        this.entityData.define(DATA_RADIUS, 1.0F);
        this.entityData.define(DATA_HEIGHT, 2.0F);
        this.entityData.define(DATA_DURATION, 40);
        this.entityData.define(DATA_IMPACT, false);
        this.entityData.define(DATA_TARGET_X, 0.0F);
        this.entityData.define(DATA_TARGET_Y, 0.0F);
        this.entityData.define(DATA_TARGET_Z, 0.0F);
        this.entityData.define(DATA_VX, 0.0F);
        this.entityData.define(DATA_VY, 0.0F);
        this.entityData.define(DATA_VZ, 0.0F);
        this.entityData.define(DATA_GRAVITY, 0.0F);
        this.entityData.define(DATA_DRAG, 1.0F);
        this.entityData.define(DATA_EXTRA_INT, 0);
        this.entityData.define(DATA_SEED, 1);
    }

    @Override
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
        this.entityData.set(DATA_STYLE, Mth.clamp(style, STYLE_GLACIER_BLOCK, STYLE_AVALANCHE_SLAB));
    }

    public float getRadius() {
        return this.entityData.get(DATA_RADIUS);
    }

    public void setRadius(float radius) {
        this.entityData.set(DATA_RADIUS, Math.max(0.05F, radius));
    }

    public float getConstructHeight() {
        return this.entityData.get(DATA_HEIGHT);
    }

    public void setConstructHeight(float height) {
        this.entityData.set(DATA_HEIGHT, Math.max(0.2F, height));
    }

    @Override
    public int getDuration() {
        return this.entityData.get(DATA_DURATION);
    }

    public void setDuration(int duration) {
        this.entityData.set(DATA_DURATION, Math.max(2, duration));
    }

    public Vec3 getTargetPos() {
        return new Vec3(
                this.entityData.get(DATA_TARGET_X),
                this.entityData.get(DATA_TARGET_Y),
                this.entityData.get(DATA_TARGET_Z)
        );
    }

    public void setTargetPos(Vec3 target) {
        this.entityData.set(DATA_TARGET_X, (float) target.x);
        this.entityData.set(DATA_TARGET_Y, (float) target.y);
        this.entityData.set(DATA_TARGET_Z, (float) target.z);
    }

    public Vec3 getInitialVelocity() {
        return new Vec3(
                this.entityData.get(DATA_VX),
                this.entityData.get(DATA_VY),
                this.entityData.get(DATA_VZ)
        );
    }

    public Vec3 getCurrentSimVelocity() {
        if (!simVelInitialized) {
            return getInitialVelocity();
        }
        return new Vec3(simVx, simVy, simVz);
    }

    public void setInitialVelocity(Vec3 vel) {
        this.entityData.set(DATA_VX, (float) vel.x);
        this.entityData.set(DATA_VY, (float) vel.y);
        this.entityData.set(DATA_VZ, (float) vel.z);
        this.simVx = vel.x;
        this.simVy = vel.y;
        this.simVz = vel.z;
        this.simVelInitialized = true;
    }

    public float getGravityParam() {
        return this.entityData.get(DATA_GRAVITY);
    }

    public float getDragParam() {
        return this.entityData.get(DATA_DRAG);
    }

    public void setMotionParams(float gravity, float drag) {
        this.entityData.set(DATA_GRAVITY, gravity);
        this.entityData.set(DATA_DRAG, drag);
    }

    public int getExtraInt() {
        return this.entityData.get(DATA_EXTRA_INT);
    }

    public void setExtraInt(int extra) {
        this.entityData.set(DATA_EXTRA_INT, extra);
    }

    public int getVisualSeed() {
        return this.entityData.get(DATA_SEED);
    }

    public void setVisualSeed(int seed) {
        this.entityData.set(DATA_SEED, seed);
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf buf) {
        super.writeSpawnData(buf);
        Vec3 velocity = getCurrentSimVelocity();
        buf.writeDouble(velocity.x);
        buf.writeDouble(velocity.y);
        buf.writeDouble(velocity.z);
        buf.writeDouble(glacierFallSpeed);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buf) {
        super.readSpawnData(buf);
        simVx = buf.readDouble();
        simVy = buf.readDouble();
        simVz = buf.readDouble();
        glacierFallSpeed = buf.readDouble();
        simVelInitialized = true;
    }

    public void finishAtImpact(Vec3 impactPos) {
        setTargetPos(impactPos);
        setPos(impactPos);
        entityData.set(DATA_IMPACT, true);
        setDuration(tickCount + 5);
    }

    @Override
    public void tick() {
        super.tick();

        int style = getStyle();
        if (entityData.get(DATA_IMPACT)) {
            if (level().isClientSide) {
                setPos(getTargetPos());
            }
            simVx = simVy = simVz = 0.0D;
            simVelInitialized = true;
        } else if (style == STYLE_MAGMA_METEOR || style == STYLE_FULMINATING_ORB) {
            if (!simVelInitialized) {
                simVx = this.entityData.get(DATA_VX);
                simVy = this.entityData.get(DATA_VY);
                simVz = this.entityData.get(DATA_VZ);
                simVelInitialized = true;
            }
            this.setPos(this.getX() + simVx, this.getY() + simVy, this.getZ() + simVz);
            if (style == STYLE_MAGMA_METEOR) {
                double drag = getDragParam();
                double grav = getGravityParam();
                simVx *= drag;
                simVy = simVy * drag - grav;
                simVz *= drag;
            }
        } else if (style == STYLE_GLACIER_BLOCK) {
            int hoverTicks = Math.max(1, getExtraInt());
            if (this.tickCount > hoverTicks) {
                double accel = Math.max(0.1D, getGravityParam());
                double maxSpeed = Math.max(1.0D, getDragParam());
                glacierFallSpeed = Math.min(maxSpeed, glacierFallSpeed + accel);
                double floorY = this.entityData.get(DATA_TARGET_Y) + 0.8D;
                double nextY = Math.max(floorY, this.getY() - glacierFallSpeed);
                this.setPos(this.getX(), nextY, this.getZ());
            }
        } else if (style == STYLE_EMBER_BRAND) {
            int followId = getExtraInt();
            Entity tracked = followId >= 0 ? this.level().getEntity(followId) : null;
            if (tracked != null && tracked.isAlive() && !tracked.isRemoved()) {
                this.setPos(tracked.getX(), tracked.getY() + tracked.getBbHeight() * 0.45D, tracked.getZ());
            } else if (!this.level().isClientSide && this.tickCount > 1) {
                finishAtImpact(position());
            }
        } else if (style == STYLE_AVALANCHE_SLAB) {
            if (!simVelInitialized) {
                simVx = this.entityData.get(DATA_VX);
                simVy = this.entityData.get(DATA_VY);
                simVz = this.entityData.get(DATA_VZ);
                simVelInitialized = true;
            }
            double floorY = this.entityData.get(DATA_TARGET_Y) + getRadius() * 0.42D;
            double nextY = Math.max(floorY, this.getY() + simVy);
            this.setPos(this.getX() + simVx, nextY, this.getZ() + simVz);
            simVy = Math.max(-3.6D, simVy - Math.max(0.05D, getGravityParam()));
        }

        finishTick(style == STYLE_MAGMA_METEOR || style == STYLE_FULMINATING_ORB
                    || style == STYLE_AVALANCHE_SLAB || style == STYLE_GLACIER_BLOCK);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        int style = getStyle();
        // Self-simulated styles ignore routine server packet jitter; stationary styles stay locked
        if (teleport || style == STYLE_TEMPEST_CAGE || style == STYLE_LIGHTNING_BOLT || style == STYLE_IMPLOSION_CORE || style == STYLE_EMBER_BRAND) {
            this.setPos(x, y, z);
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        int style = getStyle();
        if (style == STYLE_LIGHTNING_BOLT) {
            Vec3 start = this.position();
            Vec3 end = getTargetPos();
            return new AABB(start, end).inflate(Math.max(4.0D, getRadius() * 8.0D));
        }
        double r = style == STYLE_MAGMA_METEOR
                ? Math.max(8.0D, getRadius() * 6.0D)
                : Math.max(6.0D, getRadius() * 3.0D);
        double h = Math.max(r, Math.max(getConstructHeight() + 4.0D, getRadius() * 4.2D));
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
        setRadius(tag.contains("Radius") ? tag.getFloat("Radius") : 1.0F);
        setConstructHeight(tag.contains("Height") ? tag.getFloat("Height") : 2.0F);
        entityData.set(DATA_IMPACT, tag.getBoolean("Impact"));
        setDuration(tag.contains("Duration") ? tag.getInt("Duration") : 40);
        setTargetPos(new Vec3(tag.getFloat("TargetX"), tag.getFloat("TargetY"), tag.getFloat("TargetZ")));
        setInitialVelocity(new Vec3(tag.getFloat("Vx"), tag.getFloat("Vy"), tag.getFloat("Vz")));
        setMotionParams(tag.getFloat("Gravity"), tag.contains("Drag") ? tag.getFloat("Drag") : 1.0F);
        setExtraInt(tag.getInt("ExtraInt"));
        setVisualSeed(tag.getInt("Seed"));
        this.tickCount = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Element", getElement());
        tag.putInt("Style", getStyle());
        tag.putFloat("Radius", getRadius());
        tag.putFloat("Height", getConstructHeight());
        tag.putBoolean("Impact", entityData.get(DATA_IMPACT));
        tag.putInt("Duration", getDuration());
        tag.putFloat("TargetX", this.entityData.get(DATA_TARGET_X));
        tag.putFloat("TargetY", this.entityData.get(DATA_TARGET_Y));
        tag.putFloat("TargetZ", this.entityData.get(DATA_TARGET_Z));
        tag.putFloat("Vx", this.entityData.get(DATA_VX));
        tag.putFloat("Vy", this.entityData.get(DATA_VY));
        tag.putFloat("Vz", this.entityData.get(DATA_VZ));
        tag.putFloat("Gravity", getGravityParam());
        tag.putFloat("Drag", getDragParam());
        tag.putInt("ExtraInt", getExtraInt());
        tag.putInt("Seed", getVisualSeed());
        tag.putInt("Age", this.tickCount);
    }
}
