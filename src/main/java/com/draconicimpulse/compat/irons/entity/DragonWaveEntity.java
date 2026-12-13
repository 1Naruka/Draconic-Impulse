package com.draconicimpulse.compat.irons.entity;

import com.draconicimpulse.compat.iaf.IafCompat;
import net.minecraft.world.entity.TamableAnimal;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.DragonSpellOrigin;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import javax.annotation.Nullable;

public class DragonWaveEntity extends Entity {
    public static final int ELEMENT_FIRE = 0;
    public static final int ELEMENT_ICE = 1;
    public static final int ELEMENT_LIGHTNING = 2;

    public static final int STYLE_SPHERE_DOME = 0;
    public static final int STYLE_DRAGON_COCOON = 1;
    public static final int STYLE_GUST_ARC = 3;
    public static final int STYLE_HELIX_PILLAR = 4;

    private static final EntityDataAccessor<Integer> DATA_ELEMENT =
            SynchedEntityData.defineId(DragonWaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STYLE =
            SynchedEntityData.defineId(DragonWaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(DragonWaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_SECONDARY =
            SynchedEntityData.defineId(DragonWaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DURATION =
            SynchedEntityData.defineId(DragonWaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_YAW =
            SynchedEntityData.defineId(DragonWaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PITCH =
            SynchedEntityData.defineId(DragonWaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_FOLLOW_DRAGON_ID =
            SynchedEntityData.defineId(DragonWaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_TRAVEL_DIST =
            SynchedEntityData.defineId(DragonWaveEntity.class, EntityDataSerializers.FLOAT);

    public DragonWaveEntity(EntityType<? extends DragonWaveEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.noCulling = true;
    }

    public static DragonWaveEntity createSphereDome(
            Level level,
            Vec3 center,
            int element,
            float maxRadius,
            int durationTicks,
            boolean hemisphereOnly
    ) {
        DragonWaveEntity wave = new DragonWaveEntity(IronsMagicEntities.DRAGON_WAVE.get(), level);
        wave.setPos(center.x, center.y, center.z);
        wave.xo = center.x;
        wave.yo = center.y;
        wave.zo = center.z;
        wave.setElement(element);
        wave.setStyle(STYLE_SPHERE_DOME);
        wave.setRadius(Math.max(1.0F, maxRadius));
        wave.setSecondarySize(hemisphereOnly ? 1.0F : 0.0F);
        wave.setDuration(Math.max(6, durationTicks));
        wave.setFollowDragonId(-1);
        return wave;
    }

    public static DragonWaveEntity createDragonCocoon(
            Level level,
            Vec3 anchor,
            int element,
            float radius,
            float length,
            int durationTicks,
            int followDragonId
    ) {
        DragonWaveEntity wave = new DragonWaveEntity(IronsMagicEntities.DRAGON_WAVE.get(), level);
        wave.setPos(anchor.x, anchor.y, anchor.z);
        wave.xo = anchor.x;
        wave.yo = anchor.y;
        wave.zo = anchor.z;
        wave.setElement(element);
        wave.setStyle(STYLE_DRAGON_COCOON);
        wave.setRadius(Math.max(0.9F, radius));
        wave.setSecondarySize(Math.max(1.2F, length));
        wave.setDuration(Math.max(10, durationTicks));
        wave.setFollowDragonId(followDragonId);
        return wave;
    }

    public static DragonWaveEntity createGustArc(
            Level level,
            Vec3 origin,
            Vec3 direction,
            int element,
            float startWidth,
            float endWidth,
            float travelDistance,
            int durationTicks
    ) {
        DragonWaveEntity wave = new DragonWaveEntity(IronsMagicEntities.DRAGON_WAVE.get(), level);
        wave.setPos(origin.x, origin.y, origin.z);
        wave.xo = origin.x;
        wave.yo = origin.y;
        wave.zo = origin.z;
        Vec3 dir = direction.lengthSqr() > 1.0E-6D ? direction.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        wave.setElement(element);
        wave.setStyle(STYLE_GUST_ARC);
        wave.setRadius(Math.max(0.8F, startWidth));
        wave.setSecondarySize(Math.max(1.5F, endWidth));
        wave.setTravelDist(Math.max(2.0F, travelDistance));
        wave.setDuration(Math.max(6, durationTicks));
        wave.setWaveYaw(DragonMagicCircleEntity.yawFromDirection(dir));
        wave.setWavePitch(DragonMagicCircleEntity.pitchFromDirection(dir));
        wave.setFollowDragonId(-1);
        return wave;
    }

    public static DragonWaveEntity createHelixPillar(
            Level level,
            Vec3 origin,
            int element,
            float helixRadius,
            float length,
            float yawDeg,
            float pitchDeg,
            int durationTicks,
            int followDragonId
    ) {
        DragonWaveEntity wave = new DragonWaveEntity(IronsMagicEntities.DRAGON_WAVE.get(), level);
        wave.setPos(origin.x, origin.y, origin.z);
        wave.xo = origin.x;
        wave.yo = origin.y;
        wave.zo = origin.z;
        wave.setElement(element);
        wave.setStyle(STYLE_HELIX_PILLAR);
        wave.setRadius(Math.max(0.5F, helixRadius));
        wave.setSecondarySize(Math.max(2.0F, length));
        wave.setTravelDist(Math.max(2.0F, length)); // maxRange when following dragon
        wave.setDuration(Math.max(6, durationTicks));
        wave.setWaveYaw(yawDeg);
        wave.setWavePitch(pitchDeg);
        wave.setFollowDragonId(followDragonId);
        return wave;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_ELEMENT, ELEMENT_FIRE);
        this.entityData.define(DATA_STYLE, STYLE_SPHERE_DOME);
        this.entityData.define(DATA_RADIUS, 4.0F);
        this.entityData.define(DATA_SECONDARY, 4.0F);
        this.entityData.define(DATA_DURATION, 20);
        this.entityData.define(DATA_YAW, 0.0F);
        this.entityData.define(DATA_PITCH, 0.0F);
        this.entityData.define(DATA_FOLLOW_DRAGON_ID, -1);
        this.entityData.define(DATA_TRAVEL_DIST, 14.0F);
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
        this.entityData.set(DATA_STYLE, Mth.clamp(style, STYLE_SPHERE_DOME, STYLE_HELIX_PILLAR));
    }

    public float getRadius() {
        return this.entityData.get(DATA_RADIUS);
    }

    public void setRadius(float radius) {
        this.entityData.set(DATA_RADIUS, Math.max(0.25F, radius));
    }

    public float getSecondarySize() {
        return this.entityData.get(DATA_SECONDARY);
    }

    public void setSecondarySize(float size) {
        this.entityData.set(DATA_SECONDARY, size);
    }

    public int getDuration() {
        return this.entityData.get(DATA_DURATION);
    }

    public void setDuration(int duration) {
        this.entityData.set(DATA_DURATION, Math.max(2, duration));
    }

    public float getWaveYaw() {
        return this.entityData.get(DATA_YAW);
    }

    public void setWaveYaw(float yaw) {
        this.entityData.set(DATA_YAW, yaw);
    }

    public float getWavePitch() {
        return this.entityData.get(DATA_PITCH);
    }

    public void setWavePitch(float pitch) {
        this.entityData.set(DATA_PITCH, pitch);
    }

    public int getFollowDragonId() {
        return this.entityData.get(DATA_FOLLOW_DRAGON_ID);
    }

    public void setFollowDragonId(int dragonId) {
        this.entityData.set(DATA_FOLLOW_DRAGON_ID, dragonId);
    }

    public float getTravelDist() {
        return this.entityData.get(DATA_TRAVEL_DIST);
    }

    public void setTravelDist(float travelDist) {
        this.entityData.set(DATA_TRAVEL_DIST, travelDist);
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
                if (!this.level().isClientSide && getStyle() == STYLE_HELIX_PILLAR) {
                    Vec3 aim = computeFollowedAimDirection(dragon, 1.0F);
                    setWaveYaw(DragonMagicCircleEntity.yawFromDirection(aim));
                    setWavePitch(DragonMagicCircleEntity.pitchFromDirection(aim));
                    setSecondarySize(raycastLength(dragon, anchor, aim));
                }
            } else if (!this.level().isClientSide && this.tickCount > 2) {
                beginFadeOut(5);
            }
        }

        if (!this.level().isClientSide && this.tickCount >= getDuration()) {
            this.discard();
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        this.setPos(x, y, z);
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
        if (getStyle() == STYLE_HELIX_PILLAR) {
            return DragonSpellOrigin.compute(
                    dragon, DragonSpellOrigin.findDragonPilot(dragon), null, DragonSpellOrigin.DEFAULT_CIRCLE_FORWARD, partialTick
            ).spellSpawnPos();
        }
        float scale = DragonSpellOrigin.getScale(dragon);
        Vec3 spine = DragonMath.computeSpinePivotPos(dragon, partialTick);
        Quaternionf quat = DragonMath.computeDragonBodyQuaternion(dragon, partialTick, 1.0F, 1.0F);
        Vector3f fwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(quat);
        return spine.add(fwd.x() * 0.35D * scale, fwd.y() * 0.35D * scale, fwd.z() * 0.35D * scale);
    }

    public Vec3 computeFollowedAimDirection(TamableAnimal dragon, float partialTick) {
        return DragonSpellOrigin.computeAimDirection(dragon, DragonSpellOrigin.findDragonPilot(dragon), null, partialTick);
    }

    public float raycastLength(TamableAnimal dragon, Vec3 origin, Vec3 aim) {
        double range = Math.max(2.0D, getTravelDist());
        Vec3 rayEnd = origin.add(aim.scale(range));
        Player pilot = findDragonPilot(dragon);
        BlockHitResult hit = this.level().clip(new ClipContext(
                origin, rayEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                pilot != null ? pilot : dragon
        ));
        if (hit.getType() != HitResult.Type.MISS) {
            return (float) Math.max(0.8D, origin.distanceTo(hit.getLocation()));
        }
        return (float) range;
    }

    @Nullable
    private static Player findDragonPilot(TamableAnimal dragon) {
        if (dragon.getControllingPassenger() instanceof Player p) {
            return p;
        }
        for (Entity passenger : dragon.getPassengers()) {
            if (passenger instanceof Player p) {
                return p;
            }
        }
        return null;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        int style = getStyle();
        if (style == STYLE_HELIX_PILLAR) {
            Vec3 start = this.position();
            Vec3 dir = DragonMagicCircleEntity.directionFromYawPitch(getWaveYaw(), getWavePitch());
            double len = Math.max(getSecondarySize(), getTravelDist());
            Vec3 end = start.add(dir.scale(len));
            double pad = Math.max(8.0D, getRadius() * 3.0D);
            return new AABB(start, end).inflate(pad);
        }
        if (style == STYLE_GUST_ARC) {
            Vec3 start = this.position();
            Vec3 dir = DragonMagicCircleEntity.directionFromYawPitch(getWaveYaw(), getWavePitch());
            Vec3 end = start.add(dir.scale(Math.max(4.0D, getTravelDist())));
            double pad = Math.max(5.0D, Math.max(getRadius(), getSecondarySize()) * 1.6D);
            return new AABB(start, end).inflate(pad);
        }
        double r = Math.max(8.0D, Math.max(getRadius(), getSecondarySize()) * 1.8D);
        return new AABB(
                getX() - r, getY() - r, getZ() - r,
                getX() + r, getY() + r, getZ() + r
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
        setRadius(tag.contains("Radius") ? tag.getFloat("Radius") : 4.0F);
        setSecondarySize(tag.contains("Secondary") ? tag.getFloat("Secondary") : 4.0F);
        setDuration(tag.contains("Duration") ? tag.getInt("Duration") : 20);
        setWaveYaw(tag.getFloat("Yaw"));
        setWavePitch(tag.getFloat("Pitch"));
        setFollowDragonId(tag.contains("FollowDragonId") ? tag.getInt("FollowDragonId") : -1);
        setTravelDist(tag.contains("TravelDist") ? tag.getFloat("TravelDist") : 14.0F);
        this.tickCount = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Element", getElement());
        tag.putInt("Style", getStyle());
        tag.putFloat("Radius", getRadius());
        tag.putFloat("Secondary", getSecondarySize());
        tag.putInt("Duration", getDuration());
        tag.putFloat("Yaw", getWaveYaw());
        tag.putFloat("Pitch", getWavePitch());
        tag.putInt("FollowDragonId", getFollowDragonId());
        tag.putFloat("TravelDist", getTravelDist());
        tag.putInt("Age", this.tickCount);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
