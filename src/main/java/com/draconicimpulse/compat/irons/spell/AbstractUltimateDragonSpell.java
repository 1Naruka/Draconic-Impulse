package com.draconicimpulse.compat.irons.spell;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.spell.lightning.LightningSpells;
import com.draconicimpulse.entity.DragonSacrificeAccess;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.CastResult;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.util.Utils;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public abstract class AbstractUltimateDragonSpell extends AbstractPrimitiveDragonSpell {
    public static final double ULTIMATE_RADIUS = 76.0D;
    private static final String TAG_ULTIMATE_COOLDOWN_UNTIL = "di_ultimate_cd_until";
    private static final int NON_LETHAL_COOLDOWN_TICKS = 6000;
    private static final float NON_LETHAL_HP_RATIO = 0.20F;
    private static final int NON_LETHAL_WEAKNESS_TICKS = 400;

    @Override
    public int getRequiredTier() {
        return 5;
    }

    @Override
    public CastType getCastType() {
        return CastType.INSTANT;
    }

    @Override
    public boolean isEnabled() {
        return DraconicImpulseConfig.isUltimateSacrificeSpellsEnabled() && super.isEnabled();
    }

    @Override
    public int getManaCost(int level) {
        double mult = DraconicImpulseConfig.getDragonSkillManaCostMultiplier();
        if (mult <= 0.0D) {
            return 0;
        }
        return Math.max(1, (int) Math.round(DraconicImpulseConfig.getUltimateSpellManaCost() * mult));
    }

    @Override
    public int getSpellCooldown() {
        int base = super.getSpellCooldown();
        return DraconicImpulseConfig.isUltimateKillsDragonEnabled()
                ? base
                : Math.max(base, NON_LETHAL_COOLDOWN_TICKS);
    }

    public float getUltimateDamage() {
        return DraconicImpulseConfig.getUltimateSpellDamage()
                * DraconicImpulseConfig.getDragonSkillDamageMultiplier();
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        MutableComponent costLine = DraconicImpulseConfig.isUltimateKillsDragonEnabled()
                ? Component.translatable("ui.draconicimpulse.ultimate_sacrifice_cost").withStyle(ChatFormatting.RED)
                : Component.translatable("ui.draconicimpulse.ultimate_nonlethal_cost").withStyle(ChatFormatting.GOLD);
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage", Utils.stringTruncation(getUltimateDamage(), 1)),
                Component.translatable("ui.draconicimpulse.element", getRequiredElement().getDisplayName()),
                costLine
        );
    }

    @Override
    public CastResult canBeCastedBy(int spellLevel, CastSource castSource, MagicData playerMagicData, Player player) {
        if (!DraconicImpulseConfig.isUltimateSacrificeSpellsEnabled()) {
            return new CastResult(
                    CastResult.Type.FAILURE,
                    Component.translatable("ui.draconicimpulse.cast_error_ultimate_disabled").withStyle(ChatFormatting.RED)
            );
        }
        TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
        if (dragon == null || !dragon.isTame()) {
            return new CastResult(
                    CastResult.Type.FAILURE,
                    Component.translatable("ui.draconicimpulse.cast_error_not_piloting").withStyle(ChatFormatting.RED)
            );
        }
        if (dragon instanceof DragonSacrificeAccess sac && sac.draconicimpulse$isSacrificing()) {
            return new CastResult(
                    CastResult.Type.FAILURE,
                    Component.translatable("ui.draconicimpulse.cast_error_not_piloting").withStyle(ChatFormatting.RED)
            );
        }
        return super.canBeCastedBy(spellLevel, castSource, playerMagicData, player);
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData playerMagicData) {
        if (!DraconicImpulseConfig.isUltimateSacrificeSpellsEnabled()) {
            return false;
        }
        if (!(entity instanceof Player player)) {
            return false;
        }
        TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
        if (dragon == null || !dragon.isTame() || IafCompat.dragon(dragon).iaf$getDragonStage() < 5) {
            return false;
        }
        if (dragon instanceof DragonSacrificeAccess sac && sac.draconicimpulse$isSacrificing()) {
            return false;
        }
        if (!DraconicImpulseConfig.isUltimateKillsDragonEnabled() && !level.isClientSide) {
            long remaining = getRemainingDragonCooldownTicks(dragon, level.getGameTime());
            if (remaining > 0L) {
                if (player instanceof ServerPlayer serverPlayer) {
                    long seconds = (remaining + 19L) / 20L;
                    serverPlayer.displayClientMessage(
                            Component.translatable("ui.draconicimpulse.cast_error_ultimate_cooldown", seconds)
                                    .withStyle(ChatFormatting.RED),
                            true
                    );
                }
                return false;
            }
        }
        return super.checkPreCastConditions(level, spellLevel, entity, playerMagicData);
    }

    protected static Set<UUID> collectProtectedIds(TamableAnimal dragon, Player owner) {
        Set<UUID> protectedIds = new HashSet<>();
        protectedIds.add(dragon.getUUID());
        protectedIds.add(owner.getUUID());
        for (Entity passenger : dragon.getPassengers()) {
            protectedIds.add(passenger.getUUID());
        }
        return protectedIds;
    }

    protected static void startDragonSacrifice(TamableAnimal dragon, Player owner) {
        LightningSpells.cancelOvercharge(dragon.getUUID());
        if (DraconicImpulseConfig.isUltimateKillsDragonEnabled()) {
            if (dragon instanceof DragonSacrificeAccess sac) {
                sac.draconicimpulse$beginSacrifice(owner);
            }
            return;
        }
        float maxHp = dragon.getMaxHealth();
        float floorHp = Math.min(maxHp, Math.max(1.0F, maxHp * NON_LETHAL_HP_RATIO));
        if (dragon.getHealth() > floorHp) {
            dragon.setHealth(floorHp);
        }
        dragon.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, NON_LETHAL_WEAKNESS_TICKS, 1, false, true, true));
        dragon.getPersistentData().putLong(TAG_ULTIMATE_COOLDOWN_UNTIL, dragon.level().getGameTime() + NON_LETHAL_COOLDOWN_TICKS);
    }

    private static long getRemainingDragonCooldownTicks(TamableAnimal dragon, long now) {
        long until = dragon.getPersistentData().getLong(TAG_ULTIMATE_COOLDOWN_UNTIL);
        if (until <= now) {
            return 0L;
        }
        long remaining = until - now;
        if (remaining > NON_LETHAL_COOLDOWN_TICKS) {
            dragon.getPersistentData().putLong(TAG_ULTIMATE_COOLDOWN_UNTIL, now + NON_LETHAL_COOLDOWN_TICKS);
            return NON_LETHAL_COOLDOWN_TICKS;
        }
        return remaining;
    }

    protected static Vec3 resolveGroundCenter(ServerLevel level, TamableAnimal dragon) {
        Vec3 pos = dragon.position();
        int bx = Mth.floor(pos.x);
        int bz = Mth.floor(pos.z);
        int startY = Mth.clamp(Mth.floor(pos.y) + 2, level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 2);
        int minY = Math.max(level.getMinBuildHeight() + 1, Mth.floor(pos.y) - 64);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(bx, startY, bz);

        for (int y = startY; y >= minY; y--) {
            cursor.setY(y);
            if (!level.getBlockState(cursor).getCollisionShape(level, cursor).isEmpty()) {
                return new Vec3(pos.x, y + 1.0D, pos.z);
            }
        }
        return new Vec3(pos.x, Math.max(level.getMinBuildHeight() + 4.0D, pos.y - 6.0D), pos.z);
    }
}
