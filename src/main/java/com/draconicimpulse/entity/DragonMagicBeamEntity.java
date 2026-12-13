package com.draconicimpulse.entity;

import com.draconicimpulse.compat.iaf.IafCompat;
import net.minecraft.world.entity.TamableAnimal;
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

import javax.annotation.Nullable;

public class DragonMagicBeamEntity extends Entity {
    public static final int ELEMENT_FIRE = 0;
    public static final int ELEMENT_ICE = 1;
    public static final int ELEMENT_LIGHTNING = 2;

    public static final int STYLE_BEAM = 0;
    public static final int STYLE_PILLAR = 1;
    public static final int STYLE_RAPID = 2;

    private static final EntityDataAccessor<Integer> DATA_ELEMENT =
            SynchedEntityData.defineId(DragonMagicBeamEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STYLE =
            SynchedEntityData.defineId(DragonMagicBeamEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_BEAM_RADIUS =
            SynchedEntityData.defineId(DragonMagicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_BEAM_LENGTH =
            SynchedEntityData.defineId(DragonMagicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DURATION =
            SynchedEntityData.defineId(DragonMagicBeamEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_BEAM_YAW =
            SynchedEntityData.defineId(DragonMagicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_BEAM_PITCH =
            SynchedEntityData.defineId(DragonMagicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DRAGON_ID =
            SynchedEntityData.defineId(DragonMagicBeamEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_MAX_RANGE =
            SynchedEntityData.defineId(DragonMagicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_SHOW_IMPACT =
            SynchedEntityData.defineId(DragonMagicBeamEntity.class, EntityDataSerializers.BOOLEAN);

    private float prevBeamLength = -1.0F;

    public DragonMagicBeamEntity(EntityType<? extends DragonMagicBeamEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.noCulling = true;
    }

    public static DragonMagicBeamEntity create(
            Level level,
            Vec3 origin,
            int element,
            int style,
            float beamRadius,
            float beamLength,
            int durationTicks,
            float yawDeg,
            float pitchDeg,
            int followDragonId,
            float maxRange,
            boolean showImpact
    ) {
        DragonMagicBeamEntity beam = new DragonMagicBeamEntity(ModEntities.DRAGON_MAGIC_BEAM.get(), level);
        beam.setPos(origin.x, origin.y, origin.z);
        beam.xo = origin.x;
        beam.yo = origin.y;
        beam.zo = origin.z;
        beam.setElement(element);
        beam.setStyle(style);
        beam.setBeamRadius(Math.max(0.10F, beamRadius));
        beam.setBeamLength(Math.max(0.5F, beamLength));
        beam.setDuration(Math.max(4, durationTicks));
        beam.setBeamYaw(yawDeg);
        beam.setBeamPitch(pitchDeg);
        beam.setFollowDragonId(followDragonId);
        beam.setMaxRange(Math.max(1.0F, maxRange));
        beam.setShowImpact(showImpact);
        beam.prevBeamLength = Math.max(0.5F, beamLength);
        return beam;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_ELEMENT, ELEMENT_FIRE);
        this.entityData.define(DATA_STYLE, STYLE_BEAM);
        this.entityData.define(DATA_BEAM_RADIUS, 0.65F);
        this.entityData.define(DATA_BEAM_LENGTH, 24.0F);
        this.entityData.define(DATA_DURATION, 16);
        this.entityData.define(DATA_BEAM_YAW, 0.0F);
        this.entityData.define(DATA_BEAM_PITCH, 0.0F);
        this.entityData.define(DATA_DRAGON_ID, -1);
        this.entityData.define(DATA_MAX_RANGE, 48.0F);
        this.entityData.define(DATA_SHOW_IMPACT, true);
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
        this.entityData.set(DATA_STYLE, Mth.clamp(style, STYLE_BEAM, STYLE_RAPID));
    }

    public float getBeamRadius() {
        return this.entityData.get(DATA_BEAM_RADIUS);
    }

    public void setBeamRadius(float radius) {
        this.entityData.set(DATA_BEAM_RADIUS, Math.max(0.08F, radius));
    }

    public float getBeamLength() {
        return this.entityData.get(DATA_BEAM_LENGTH);
    }

    public void setBeamLength(float length) {
        this.entityData.set(DATA_BEAM_LENGTH, Math.max(0.25F, length));
    }

    public float getInterpolatedLength(float partialTick) {
        float current = getBeamLength();
        if (prevBeamLength < 0.0F) {
            return current;
        }
        return Mth.lerp(partialTick, prevBeamLength, current);
    }

    public int getDuration() {
        return this.entityData.get(DATA_DURATION);
    }

    public void setDuration(int duration) {
        this.entityData.set(DATA_DURATION, Math.max(2, duration));
    }

    public float getBeamYaw() {
        return this.entityData.get(DATA_BEAM_YAW);
    }

    public void setBeamYaw(float yaw) {
        this.entityData.set(DATA_BEAM_YAW, yaw);
    }

    public float getBeamPitch() {
        return this.entityData.get(DATA_BEAM_PITCH);
    }

    public void setBeamPitch(float pitch) {
        this.entityData.set(DATA_BEAM_PITCH, pitch);
    }

    public int getFollowDragonId() {
        return this.entityData.get(DATA_DRAGON_ID);
    }

    public void setFollowDragonId(int dragonId) {
        this.entityData.set(DATA_DRAGON_ID, dragonId);
    }

    public float getMaxRange() {
        return this.entityData.get(DATA_MAX_RANGE);
    }

    public void setMaxRange(float maxRange) {
        this.entityData.set(DATA_MAX_RANGE, Math.max(1.0F, maxRange));
    }

    public boolean shouldShowImpact() {
        return this.entityData.get(DATA_SHOW_IMPACT);
    }

    public void setShowImpact(boolean showImpact) {
        this.entityData.set(DATA_SHOW_IMPACT, showImpact);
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
        this.prevBeamLength = getBeamLength();

        int dragonId = getFollowDragonId();
        if (dragonId >= 0) {
            TamableAnimal dragon = resolveFollowedDragon();
            if (dragon != null && dragon.isAlive() && !dragon.isRemoved() && !IafCompat.dragon(dragon).iaf$isModelDead()) {
                Vec3 origin = computeFollowedOrigin(dragon, 1.0F);
                this.setPos(origin.x, origin.y, origin.z);
                if (!this.level().isClientSide) {
                    Vec3 aim = computeFollowedAimDirection(dragon, 1.0F);
                    setBeamYaw(DragonMagicCircleEntity.yawFromDirection(aim));
                    setBeamPitch(DragonMagicCircleEntity.pitchFromDirection(aim));

                    double range = getMaxRange();
                    Vec3 rayEnd = origin.add(aim.scale(range));
                    Player pilot = findDragonPilot(dragon);
                    BlockHitResult hit = this.level().clip(new ClipContext(
                            origin, rayEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                            pilot != null ? pilot : dragon
                    ));
                    double hitDist = hit.getType() != HitResult.Type.MISS ? origin.distanceTo(hit.getLocation()) : range;
                    setBeamLength((float) Math.max(0.5D, hitDist));
                    setShowImpact(hit.getType() != HitResult.Type.MISS || range > 4.0D);
                }
            } else if (!this.level().isClientSide && this.tickCount > 2) {
                beginFadeOut(4);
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

    public Vec3 computeFollowedOrigin(TamableAnimal dragon, float partialTick) {
        return DragonSpellOrigin.compute(
                dragon, DragonSpellOrigin.findDragonPilot(dragon), null, DragonSpellOrigin.DEFAULT_CIRCLE_FORWARD, partialTick
        ).spellSpawnPos();
    }

    public Vec3 computeFollowedAimDirection(TamableAnimal dragon, float partialTick) {
        return DragonSpellOrigin.computeAimDirection(dragon, DragonSpellOrigin.findDragonPilot(dragon), null, partialTick);
    }

    public float raycastLengthClient(TamableAnimal dragon, Vec3 origin, Vec3 aim) {
        double range = getMaxRange();
        Vec3 rayEnd = origin.add(aim.scale(range));
        Player pilot = findDragonPilot(dragon);
        BlockHitResult hit = this.level().clip(new ClipContext(
                origin, rayEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                pilot != null ? pilot : dragon
        ));
        if (hit.getType() != HitResult.Type.MISS) {
            return (float) Math.max(0.5D, origin.distanceTo(hit.getLocation()));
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
        Vec3 start = this.position();
        Vec3 dir = DragonMagicCircleEntity.directionFromYawPitch(getBeamYaw(), getBeamPitch());
        double len = Math.max(getBeamLength(), getMaxRange());
        Vec3 end = start.add(dir.scale(len));
        double pad = Math.max(8.0D, getBeamRadius() * 4.5D);
        return new AABB(start, end).inflate(pad);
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
        setBeamRadius(tag.contains("BeamRadius") ? tag.getFloat("BeamRadius") : 0.65F);
        setBeamLength(tag.contains("BeamLength") ? tag.getFloat("BeamLength") : 24.0F);
        setDuration(tag.contains("Duration") ? tag.getInt("Duration") : 16);
        setBeamYaw(tag.getFloat("BeamYaw"));
        setBeamPitch(tag.getFloat("BeamPitch"));
        setFollowDragonId(tag.contains("FollowDragonId") ? tag.getInt("FollowDragonId") : -1);
        setMaxRange(tag.contains("MaxRange") ? tag.getFloat("MaxRange") : 48.0F);
        setShowImpact(!tag.contains("ShowImpact") || tag.getBoolean("ShowImpact"));
        this.tickCount = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Element", getElement());
        tag.putInt("Style", getStyle());
        tag.putFloat("BeamRadius", getBeamRadius());
        tag.putFloat("BeamLength", getBeamLength());
        tag.putInt("Duration", getDuration());
        tag.putFloat("BeamYaw", getBeamYaw());
        tag.putFloat("BeamPitch", getBeamPitch());
        tag.putInt("FollowDragonId", getFollowDragonId());
        tag.putFloat("MaxRange", getMaxRange());
        tag.putBoolean("ShowImpact", shouldShowImpact());
        tag.putInt("Age", this.tickCount);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
