package com.draconicimpulse.compat.irons.spell;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.DragonMagicTier;
import com.draconicimpulse.compat.irons.PrimitiveSchoolRegistry;
import com.draconicimpulse.compat.irons.entity.DragonConstructEntity;
import com.draconicimpulse.compat.irons.entity.DragonLanceEntity;
import com.draconicimpulse.compat.irons.entity.DragonVortexEntity;
import com.draconicimpulse.compat.irons.entity.DragonWaveEntity;
import com.draconicimpulse.entity.DragonFriendlyFire;
import com.draconicimpulse.entity.DragonMagicBeamEntity;
import com.draconicimpulse.entity.DragonMagicCircleEntity;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.DragonSpellOrigin;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastResult;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

public abstract class AbstractPrimitiveDragonSpell extends AbstractSpell {
    public static final double DRAGON_MANA_COST_MULTIPLIER = 2.8D;
    public static final float DRAGON_SPELL_DAMAGE_MULTIPLIER = 1.5F;

    public abstract int getRequiredTier();

    @Nullable
    public abstract DragonElement getRequiredElement();

    @Override
    public int getManaCost(int level) {
        double mult = DraconicImpulseConfig.getDragonSkillManaCostMultiplier();
        if (mult <= 0.0D) {
            return 0;
        }
        return Math.max(1, (int) Math.round(super.getManaCost(level) * DRAGON_MANA_COST_MULTIPLIER * mult));
    }

    @Override
    public float getSpellPower(int spellLevel, Entity sourceEntity) {
        return super.getSpellPower(spellLevel, sourceEntity)
                * DRAGON_SPELL_DAMAGE_MULTIPLIER
                * DraconicImpulseConfig.getDragonSkillDamageMultiplier();
    }

    @Override
    public SchoolType getSchoolType() {
        SchoolType configured = super.getSchoolType();
        if (configured != null) {
            return configured;
        }
        return PrimitiveSchoolRegistry.PRIMITIVE.get();
    }

    @Override
    public boolean isEnabled() {
        return DraconicImpulseConfig.isDragonSpellsEnabled() && super.isEnabled();
    }

    @Override
    public CastResult canBeCastedBy(int spellLevel, CastSource castSource, MagicData playerMagicData, Player player) {
        if (!DraconicImpulseConfig.isDragonSpellsEnabled()) {
            return new CastResult(CastResult.Type.FAILURE, null);
        }
        TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
        if (dragon == null) {
            return new CastResult(
                    CastResult.Type.FAILURE,
                    Component.translatable("ui.draconicimpulse.cast_error_not_piloting").withStyle(ChatFormatting.RED)
            );
        }

        DragonElement requiredElement = getRequiredElement();
        if (requiredElement != null && DragonElement.fromDragon(dragon) != requiredElement) {
            return new CastResult(
                    CastResult.Type.FAILURE,
                    Component.translatable("ui.draconicimpulse.cast_error_wrong_element", requiredElement.getDisplayName())
                            .withStyle(ChatFormatting.RED)
            );
        }

        DragonMagicTier tier = DragonMagicTier.fromDragon(dragon);
        if (!tier.unlocksTier(getRequiredTier())) {
            return new CastResult(
                    CastResult.Type.FAILURE,
                    Component.translatable("ui.draconicimpulse.cast_error_tier", getRequiredTier())
                            .withStyle(ChatFormatting.RED)
            );
        }

        return super.canBeCastedBy(spellLevel, castSource, playerMagicData, player);
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData playerMagicData) {
        if (!DraconicImpulseConfig.isDragonSpellsEnabled()) {
            return false;
        }
        if (entity instanceof Player player) {
            TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
            if (dragon == null) {
                return false;
            }
            DragonElement requiredElement = getRequiredElement();
            if (requiredElement != null && DragonElement.fromDragon(dragon) != requiredElement) {
                return false;
            }
            return DragonMagicTier.fromDragon(dragon).unlocksTier(getRequiredTier());
        }
        return false;
    }

    @Override
    public boolean allowLooting() {
        return false;
    }

    @Override
    public boolean allowCrafting() {
        return false;
    }

    @Override
    public boolean canBeCraftedBy(Player player) {
        return false;
    }

    @Override
    public AnimationHolder getCastStartAnimation() {
        return AnimationHolder.none();
    }

    @Override
    public AnimationHolder getCastFinishAnimation() {
        return AnimationHolder.none();
    }

    public static float getDragonScale(TamableAnimal dragon) {
        return Math.max(0.5F, IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F);
    }

    public static Vec3 getDragonMouthOrigin(TamableAnimal dragon, Player owner) {
        return DragonSpellOrigin.fromMounted(dragon, owner).mouthPos();
    }

    public static DragonSpellOrigin.CastOrigin getDragonCastOrigin(TamableAnimal dragon, Player owner) {
        return DragonSpellOrigin.fromMounted(dragon, owner);
    }

    public static Vec3 getDragonChestOrigin(TamableAnimal dragon) {
        float scale = getDragonScale(dragon);
        Vec3 spine = DragonMath.computeSpinePivotPos(dragon, 1.0F);
        Quaternionf quat = DragonMath.computeDragonBodyQuaternion(dragon, 1.0F, 1.0F, 1.0F);
        Vector3f fwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(quat);
        return spine.add(fwd.x() * 0.42D * scale, fwd.y() * 0.42D * scale, fwd.z() * 0.42D * scale);
    }

    public static Vec3[] getDragonWingOrigins(TamableAnimal dragon) {
        float scale = getDragonScale(dragon);
        Vec3 spine = DragonMath.computeSpinePivotPos(dragon, 1.0F);
        Quaternionf quat = DragonMath.computeDragonBodyQuaternion(dragon, 1.0F, 1.0F, 1.0F);
        Vector3f left = new Vector3f(1.0F, 0.0F, 0.0F).rotate(quat);
        Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F).rotate(quat);
        double wingSpan = 1.35D * scale;
        double wingUp = 0.22D * scale;
        Vec3 leftWing = spine.add(left.x() * wingSpan + up.x() * wingUp,
                left.y() * wingSpan + up.y() * wingUp,
                left.z() * wingSpan + up.z() * wingUp);
        Vec3 rightWing = spine.add(-left.x() * wingSpan + up.x() * wingUp,
                -left.y() * wingSpan + up.y() * wingUp,
                -left.z() * wingSpan + up.z() * wingUp);
        return new Vec3[]{leftWing, rightWing};
    }

    public static boolean isValidDragonSpellTarget(TamableAnimal dragon, @Nullable Player owner, @Nullable LivingEntity target) {
        if (target == null || !target.isAlive() || target.isRemoved() || target.isSpectator()) {
            return false;
        }
        if (target == dragon || target == owner) {
            return false;
        }
        if (dragon.hasPassenger(target) || target.getVehicle() == dragon) {
            return false;
        }
        if (owner != null && (target.isAlliedTo(owner) || target.isAlliedTo(dragon))) {
            return false;
        }
        if (DragonFriendlyFire.isProtectedAlly(dragon, owner, owner != null ? owner.getUUID() : dragon.getOwnerUUID(), target)) {
            return false;
        }
        return true;
    }

    public static Vec3 findAimedGroundTarget(Level level, Player owner, double maxRange, boolean snapToGround) {
        Vec3 eye = owner.getEyePosition();
        Vec3 look = owner.getLookAngle().normalize();
        Vec3 end = eye.add(look.scale(maxRange));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        Vec3 pos = hit.getType() != HitResult.Type.MISS ? hit.getLocation() : end;
        if (!snapToGround) {
            return pos;
        }
        BlockPos.MutableBlockPos cursor = BlockPos.containing(pos).mutable();
        int minY = level.getMinBuildHeight();
        int maxDrop = 40;
        for (int i = 0; i < maxDrop && cursor.getY() > minY; i++) {
            if (!level.getBlockState(cursor).getCollisionShape(level, cursor).isEmpty()) {
                return new Vec3(pos.x, cursor.getY() + 1.0D, pos.z);
            }
            cursor.move(0, -1, 0);
        }
        return pos;
    }

    public static void sendDraconicParticles(
            ServerLevel level,
            ParticleOptions particle,
            double x,
            double y,
            double z,
            int count,
            double dx,
            double dy,
            double dz,
            double speed
    ) {
        final double maxDistSq = 128.0D * 128.0D;
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(x, y, z) <= maxDistSq) {
                level.sendParticles(viewer, particle, true, x, y, z, count, dx, dy, dz, speed);
            }
        }
    }

    protected static List<LivingEntity> findTargetsAlongDragonBeam(
            Level level,
            TamableAnimal dragon,
            Player owner,
            Vec3 origin,
            Vec3 direction,
            double range,
            double radius
    ) {
        Vec3 rawEnd = origin.add(direction.scale(range));
        BlockHitResult blockHit = level.clip(new ClipContext(origin, rawEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        Vec3 end = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : rawEnd;
        AABB searchBox = new AABB(origin, end).inflate(radius + 1.5D);
        List<LivingEntity> hits = new ArrayList<>();
        double radiusSq = radius * radius;

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, searchBox)) {
            if (!isValidDragonSpellTarget(dragon, owner, target)) {
                continue;
            }
            if (SpellEffects.distanceToAabbSegmentSq(target.getBoundingBox(), origin, end) <= radiusSq) {
                hits.add(target);
            }
        }
        return hits;
    }

    public static int toCircleElement(@Nullable DragonElement element) {
        if (element == null) {
            return DragonMagicCircleEntity.ELEMENT_FIRE;
        }
        return switch (element) {
            case ICE -> DragonMagicCircleEntity.ELEMENT_ICE;
            case LIGHTNING -> DragonMagicCircleEntity.ELEMENT_LIGHTNING;
            default -> DragonMagicCircleEntity.ELEMENT_FIRE;
        };
    }

    public static DragonMagicCircleEntity spawnMouthCastCircle(
            ServerLevel level,
            TamableAnimal dragon,
            Player owner,
            DragonElement element,
            float radiusMultiplier,
            int durationTicks,
            boolean followDragon
    ) {
        return spawnMouthCastCircle(level, dragon, owner, element, radiusMultiplier, durationTicks, followDragon, DragonSpellOrigin.DEFAULT_CIRCLE_FORWARD);
    }

    public static DragonMagicCircleEntity spawnMouthCastCircle(
            ServerLevel level,
            TamableAnimal dragon,
            Player owner,
            DragonElement element,
            float radiusMultiplier,
            int durationTicks,
            boolean followDragon,
            float forwardOffset
    ) {
        DragonSpellOrigin.CastOrigin origin = DragonSpellOrigin.fromMounted(dragon, owner, forwardOffset);
        float radius = Math.max(0.95F, (1.25F * origin.scale()) * radiusMultiplier);
        DragonMagicCircleEntity circle = DragonMagicCircleEntity.create(
                level,
                origin.circlePos(),
                toCircleElement(element),
                DragonMagicCircleEntity.STYLE_CAST_VERTICAL,
                radius,
                durationTicks,
                DragonMagicCircleEntity.yawFromDirection(origin.aimDir()),
                DragonMagicCircleEntity.pitchFromDirection(origin.aimDir()),
                followDragon ? dragon.getId() : -1,
                radius * 2.0F,
                forwardOffset
        );
        level.addFreshEntity(circle);
        return circle;
    }

    public static DragonMagicCircleEntity spawnFormationCircle(
            ServerLevel level,
            TamableAnimal dragon,
            int slotIndex,
            Vec3 pos,
            Vec3 direction,
            int element,
            float radius,
            int durationTicks
    ) {
        Vec3 dir = direction.lengthSqr() > 1.0E-6D ? direction.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        DragonMagicCircleEntity circle = DragonMagicCircleEntity.create(
                level,
                pos,
                element,
                DragonMagicCircleEntity.STYLE_FORMATION_VERTICAL,
                radius,
                durationTicks,
                DragonMagicCircleEntity.yawFromDirection(dir),
                DragonMagicCircleEntity.pitchFromDirection(dir),
                dragon.getId(),
                radius * 2.0F,
                slotIndex
        );
        level.addFreshEntity(circle);
        return circle;
    }

    public static DragonMagicCircleEntity spawnDirectedVerticalCircle(
            ServerLevel level,
            Vec3 pos,
            Vec3 direction,
            int element,
            float radius,
            int durationTicks
    ) {
        Vec3 dir = direction.lengthSqr() > 1.0E-6D ? direction.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        DragonMagicCircleEntity circle = DragonMagicCircleEntity.create(
                level,
                pos,
                element,
                DragonMagicCircleEntity.STYLE_CAST_VERTICAL,
                radius,
                durationTicks,
                DragonMagicCircleEntity.yawFromDirection(dir),
                DragonMagicCircleEntity.pitchFromDirection(dir),
                -1,
                radius * 2.0F
        );
        level.addFreshEntity(circle);
        return circle;
    }

    public static DragonMagicCircleEntity spawnGroundSeal(
            ServerLevel level,
            Vec3 center,
            int element,
            float targetRadius,
            int durationTicks,
            int followDragonId
    ) {
        DragonMagicCircleEntity circle = DragonMagicCircleEntity.create(
                level,
                center,
                element,
                DragonMagicCircleEntity.STYLE_GROUND_SEAL,
                targetRadius,
                durationTicks,
                0.0F,
                0.0F,
                followDragonId,
                targetRadius
        );
        level.addFreshEntity(circle);
        return circle;
    }

    public static DragonMagicCircleEntity spawnExpandingRing(
            ServerLevel level,
            Vec3 center,
            int element,
            float maxRadius,
            int durationTicks,
            int followDragonId
    ) {
        DragonMagicCircleEntity circle = DragonMagicCircleEntity.create(
                level,
                center,
                element,
                DragonMagicCircleEntity.STYLE_EXPANDING_RING,
                maxRadius,
                durationTicks,
                0.0F,
                0.0F,
                followDragonId,
                maxRadius
        );
        level.addFreshEntity(circle);
        return circle;
    }

    public static DragonMagicCircleEntity spawnMultiRingPillar(
            ServerLevel level,
            Vec3 baseCenter,
            int element,
            float targetRadius,
            float columnHeight,
            int durationTicks,
            int followDragonId
    ) {
        DragonMagicCircleEntity circle = DragonMagicCircleEntity.create(
                level,
                baseCenter,
                element,
                DragonMagicCircleEntity.STYLE_MULTI_RING_PILLAR,
                targetRadius,
                durationTicks,
                0.0F,
                0.0F,
                followDragonId,
                columnHeight
        );
        level.addFreshEntity(circle);
        return circle;
    }

    public static DragonMagicBeamEntity spawnFollowedMouthBeam(
            ServerLevel level,
            TamableAnimal dragon,
            Player owner,
            int element,
            int style,
            float beamRadius,
            float maxRange,
            int durationTicks
    ) {
        DragonSpellOrigin.CastOrigin cast = DragonSpellOrigin.fromMounted(dragon, owner);
        Vec3 origin = cast.spellSpawnPos();
        Vec3 dir = cast.aimDir();
        Vec3 rayEnd = origin.add(dir.scale(maxRange));
        BlockHitResult hit = level.clip(new ClipContext(origin, rayEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        float initialLen = (float) (hit.getType() != HitResult.Type.MISS ? origin.distanceTo(hit.getLocation()) : maxRange);

        DragonMagicBeamEntity beam = DragonMagicBeamEntity.create(
                level,
                origin,
                element,
                style,
                beamRadius,
                Math.max(0.5F, initialLen),
                durationTicks,
                DragonMagicCircleEntity.yawFromDirection(dir),
                DragonMagicCircleEntity.pitchFromDirection(dir),
                dragon.getId(),
                maxRange,
                true
        );
        level.addFreshEntity(beam);
        return beam;
    }

    public static DragonMagicBeamEntity spawnDirectedBeam(
            ServerLevel level,
            Vec3 origin,
            Vec3 direction,
            float maxRange,
            int element,
            int style,
            float beamRadius,
            int durationTicks,
            @Nullable Entity clipEntity
    ) {
        Vec3 dir = direction.lengthSqr() > 1.0E-6D ? direction.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        Vec3 rayEnd = origin.add(dir.scale(maxRange));
        BlockHitResult hit = level.clip(new ClipContext(origin, rayEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, clipEntity));
        boolean hitBlock = hit.getType() != HitResult.Type.MISS;
        float length = (float) (hitBlock ? origin.distanceTo(hit.getLocation()) : maxRange);

        DragonMagicBeamEntity beam = DragonMagicBeamEntity.create(
                level,
                origin,
                element,
                style,
                beamRadius,
                Math.max(0.5F, length),
                durationTicks,
                DragonMagicCircleEntity.yawFromDirection(dir),
                DragonMagicCircleEntity.pitchFromDirection(dir),
                -1,
                Math.max(0.5F, length),
                hitBlock || style != DragonMagicBeamEntity.STYLE_RAPID
        );
        level.addFreshEntity(beam);
        return beam;
    }

    public static DragonMagicBeamEntity spawnPointToPointBeam(
            ServerLevel level,
            Vec3 start,
            Vec3 end,
            int element,
            int style,
            float beamRadius,
            int durationTicks,
            boolean showImpact
    ) {
        Vec3 delta = end.subtract(start);
        float length = (float) Math.max(0.5D, delta.length());
        Vec3 dir = delta.lengthSqr() > 1.0E-6D ? delta.normalize() : new Vec3(0.0D, 0.0D, 1.0D);

        DragonMagicBeamEntity beam = DragonMagicBeamEntity.create(
                level,
                start,
                element,
                style,
                beamRadius,
                length,
                durationTicks,
                DragonMagicCircleEntity.yawFromDirection(dir),
                DragonMagicCircleEntity.pitchFromDirection(dir),
                -1,
                length,
                showImpact
        );
        level.addFreshEntity(beam);
        return beam;
    }

    public static DragonMagicBeamEntity spawnVerticalPillarBeam(
            ServerLevel level,
            Vec3 anchorPos,
            float height,
            boolean downward,
            int element,
            float beamRadius,
            int durationTicks
    ) {
        float pitch = downward ? 90.0F : -90.0F;
        DragonMagicBeamEntity beam = DragonMagicBeamEntity.create(
                level,
                anchorPos,
                element,
                DragonMagicBeamEntity.STYLE_PILLAR,
                beamRadius,
                Math.max(2.0F, height),
                durationTicks,
                0.0F,
                pitch,
                -1,
                Math.max(2.0F, height),
                true
        );
        level.addFreshEntity(beam);
        return beam;
    }

    public static DragonVortexEntity spawnVortex(
            ServerLevel level,
            Vec3 basePos,
            int element,
            int style,
            float baseRadius,
            float topRadius,
            float height,
            int durationTicks,
            int followDragonId,
            float yOffset
    ) {
        DragonVortexEntity vortex = DragonVortexEntity.create(
                level, basePos, element, style, baseRadius, topRadius, height, durationTicks, followDragonId, yOffset
        );
        level.addFreshEntity(vortex);
        return vortex;
    }

    public static DragonLanceEntity spawnLanceProjectile(
            ServerLevel level,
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
        DragonLanceEntity lance = DragonLanceEntity.createProjectile(
                level, origin, velocity, element, mode, length, radius, spinSpeedDegPerTick, maxDurationTicks, hasElectricArcs
        );
        level.addFreshEntity(lance);
        return lance;
    }

    public static DragonLanceEntity spawnGroundSpire(
            ServerLevel level,
            Vec3 basePos,
            int element,
            float height,
            float radius,
            float yawDeg,
            float tiltPitchDeg,
            int durationTicks
    ) {
        DragonLanceEntity spire = DragonLanceEntity.createGroundEruption(
                level, basePos, element, height, radius, yawDeg, tiltPitchDeg, durationTicks
        );
        level.addFreshEntity(spire);
        return spire;
    }

    public static DragonConstructEntity spawnGlacierBlock(
            ServerLevel level,
            Vec3 spawnPos,
            double groundTargetY,
            float radius,
            int hoverTicks,
            int maxDurationTicks
    ) {
        DragonConstructEntity glacier = DragonConstructEntity.createGlacierBlock(
                level, spawnPos, groundTargetY, radius, hoverTicks, maxDurationTicks
        );
        level.addFreshEntity(glacier);
        return glacier;
    }

    public static DragonConstructEntity spawnMeteor(
            ServerLevel level,
            Vec3 startPos,
            Vec3 initialVel,
            float radius,
            float gravity,
            float drag,
            int maxDurationTicks,
            boolean solarVariant
    ) {
        DragonConstructEntity meteor = DragonConstructEntity.createMeteor(
                level, startPos, initialVel, radius, gravity, drag, maxDurationTicks, solarVariant
        );
        level.addFreshEntity(meteor);
        return meteor;
    }

    public static DragonConstructEntity spawnFulminatingOrb(
            ServerLevel level,
            Vec3 startPos,
            Vec3 velocity,
            float radius,
            int durationTicks
    ) {
        DragonConstructEntity orb = DragonConstructEntity.createFulminatingOrb(
                level, startPos, velocity, radius, durationTicks
        );
        level.addFreshEntity(orb);
        return orb;
    }

    public static DragonConstructEntity spawnTempestCage(
            ServerLevel level,
            Vec3 center,
            float cageRadius,
            float pillarHeight,
            int pillarCount,
            int durationTicks
    ) {
        DragonConstructEntity cage = DragonConstructEntity.createTempestCage(
                level, center, cageRadius, pillarHeight, pillarCount, durationTicks
        );
        level.addFreshEntity(cage);
        return cage;
    }

    public static DragonConstructEntity spawnLightningBolt(
            ServerLevel level,
            Vec3 start,
            Vec3 end,
            float thickness,
            int durationTicks,
            int branchCount
    ) {
        DragonConstructEntity bolt = DragonConstructEntity.createLightningBolt(
                level, start, end, thickness, durationTicks, branchCount
        );
        level.addFreshEntity(bolt);
        return bolt;
    }

    public static DragonConstructEntity spawnImplosionCore(
            ServerLevel level,
            Vec3 center,
            float radius,
            int suctionTicks,
            int totalDurationTicks
    ) {
        DragonConstructEntity core = DragonConstructEntity.createImplosionCore(
                level, center, radius, suctionTicks, totalDurationTicks
        );
        level.addFreshEntity(core);
        return core;
    }

    public static DragonConstructEntity spawnEmberBrand(
            ServerLevel level,
            Entity target,
            float radius,
            int durationTicks
    ) {
        DragonConstructEntity brand = DragonConstructEntity.createEmberBrand(
                level, target, radius, durationTicks
        );
        level.addFreshEntity(brand);
        return brand;
    }

    public static DragonConstructEntity spawnAvalancheSlab(
            ServerLevel level,
            Vec3 spawnPos,
            Vec3 initialVel,
            double groundTargetY,
            float radius,
            float gravity,
            int maxDurationTicks
    ) {
        DragonConstructEntity slab = DragonConstructEntity.createAvalancheSlab(
                level, spawnPos, initialVel, groundTargetY, radius, gravity, maxDurationTicks
        );
        level.addFreshEntity(slab);
        return slab;
    }

    public static DragonWaveEntity spawnSphereDome(
            ServerLevel level,
            Vec3 center,
            int element,
            float maxRadius,
            int durationTicks,
            boolean hemisphereOnly
    ) {
        DragonWaveEntity dome = DragonWaveEntity.createSphereDome(
                level, center, element, maxRadius, durationTicks, hemisphereOnly
        );
        level.addFreshEntity(dome);
        return dome;
    }

    public static DragonWaveEntity spawnDragonCocoon(
            ServerLevel level,
            Vec3 anchor,
            int element,
            float radius,
            float length,
            int durationTicks,
            int followDragonId
    ) {
        DragonWaveEntity cocoon = DragonWaveEntity.createDragonCocoon(
                level, anchor, element, radius, length, durationTicks, followDragonId
        );
        level.addFreshEntity(cocoon);
        return cocoon;
    }

    public static DragonWaveEntity spawnGustArc(
            ServerLevel level,
            Vec3 origin,
            Vec3 direction,
            int element,
            float startWidth,
            float endWidth,
            float travelDistance,
            int durationTicks
    ) {
        DragonWaveEntity arc = DragonWaveEntity.createGustArc(
                level, origin, direction, element, startWidth, endWidth, travelDistance, durationTicks
        );
        level.addFreshEntity(arc);
        return arc;
    }

    public static DragonWaveEntity spawnHelixPillar(
            ServerLevel level,
            Vec3 origin,
            int element,
            float helixRadius,
            float length,
            float yawDeg,
            float pitchDeg,
            int durationTicks,
            int followDragonId
    ) {
        DragonWaveEntity helix = DragonWaveEntity.createHelixPillar(
                level, origin, element, helixRadius, length, yawDeg, pitchDeg, durationTicks, followDragonId
        );
        level.addFreshEntity(helix);
        return helix;
    }
}
