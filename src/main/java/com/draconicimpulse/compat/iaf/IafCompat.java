package com.draconicimpulse.compat.iaf;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.entity.DragonMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;

public final class IafCompat {
    private static final boolean CE = detectCe();
    private static final IafAdapter ADAPTER = loadAdapter();

    private IafCompat() {
    }

    private static boolean hasClass(String className, String resourcePath) {
        ClassLoader cl = IafCompat.class.getClassLoader();
        if (cl != null && cl.getResource(resourcePath) != null) {
            return true;
        }
        try {
            Class.forName(className, false, cl);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private static boolean detectCe() {
        if (hasClass("com.iafenvoy.iceandfire.IceAndFire", "com/iafenvoy/iceandfire/IceAndFire.class")) {
            return true;
        }
        if (hasClass("com.github.alexthe666.iceandfire.IceAndFire", "com/github/alexthe666/iceandfire/IceAndFire.class")) {
            return false;
        }
        throw new IllegalStateException("Neither Ice and Fire: Community Edition nor Ice and Fire was found on the classpath");
    }

    private static IafAdapter loadAdapter() {
        String name = CE
                ? "com.draconicimpulse.compat.iaf.ce.CeIafAdapter"
                : "com.draconicimpulse.compat.iaf.legacy.LegacyIafAdapter";
        try {
            return (IafAdapter) Class.forName(name).getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to initialize Ice and Fire compat adapter: " + name, e);
        }
    }

    public static boolean isCommunityEdition() {
        return CE;
    }

    public static boolean isDragon(@Nullable Entity e) {
        return e instanceof IafDragon;
    }

    @Nullable
    public static TamableAnimal asDragon(@Nullable Entity e) {
        return (e instanceof IafDragon && e instanceof TamableAnimal t) ? t : null;
    }

    @Nullable
    public static Object asDragonObj(@Nullable Entity e) {
        return (e instanceof IafDragon) ? e : null;
    }

    public static IafDragon dragon(Entity e) {
        return (IafDragon) e;
    }

    public static boolean isAmphithere(@Nullable Entity e) {
        return e instanceof IafAmphithere;
    }

    @Nullable
    public static TamableAnimal asAmphithere(@Nullable Entity e) {
        return (e instanceof IafAmphithere && e instanceof TamableAnimal t) ? t : null;
    }

    @Nullable
    public static Object asAmphithereObj(@Nullable Entity e) {
        return (e instanceof IafAmphithere) ? e : null;
    }

    public static IafAmphithere amphithere(Entity e) {
        return (IafAmphithere) e;
    }

    public static boolean isHippogryph(@Nullable Entity e) {
        return e instanceof IafHippogryph;
    }

    @Nullable
    public static TamableAnimal asHippogryph(@Nullable Entity e) {
        return (e instanceof IafHippogryph && e instanceof TamableAnimal t) ? t : null;
    }

    @Nullable
    public static Object asHippogryphObj(@Nullable Entity e) {
        return (e instanceof IafHippogryph) ? e : null;
    }

    public static IafHippogryph hippogryph(Entity e) {
        return (IafHippogryph) e;
    }

    public static boolean isHippocampus(@Nullable Entity e) {
        return e instanceof IafHippocampus;
    }

    @Nullable
    public static TamableAnimal asHippocampus(@Nullable Entity e) {
        return (e instanceof IafHippocampus && e instanceof TamableAnimal t) ? t : null;
    }

    @Nullable
    public static Object asHippocampusObj(@Nullable Entity e) {
        return (e instanceof IafHippocampus) ? e : null;
    }

    public static IafHippocampus hippocampus(Entity e) {
        return (IafHippocampus) e;
    }

    public static boolean isCyclops(@Nullable Entity e) {
        return e instanceof IafCyclops;
    }

    @Nullable
    public static Mob asCyclops(@Nullable Entity e) {
        return (e instanceof IafCyclops && e instanceof Mob m) ? m : null;
    }

    @Nullable
    public static Object asCyclopsObj(@Nullable Entity e) {
        return (e instanceof IafCyclops) ? e : null;
    }

    public static IafCyclops cyclops(Entity e) {
        return (IafCyclops) e;
    }

    public static boolean isPixie(@Nullable Entity e) {
        return e instanceof IafPixie;
    }

    @Nullable
    public static TamableAnimal asPixie(@Nullable Entity e) {
        return (e instanceof IafPixie && e instanceof TamableAnimal t) ? t : null;
    }

    @Nullable
    public static Object asPixieObj(@Nullable Entity e) {
        return (e instanceof IafPixie) ? e : null;
    }

    public static IafPixie pixie(Entity e) {
        return (IafPixie) e;
    }

    public static List<TamableAnimal> getDragons(Level level, AABB box, Predicate<TamableAnimal> filter) {
        return ADAPTER.getDragons(level, box, filter);
    }

    public static boolean isMultipart(@Nullable Entity entity) {
        return entity != null && ADAPTER.isMultipart(entity);
    }

    @Nullable
    public static Entity getMultipartParent(@Nullable Entity entity) {
        return entity != null ? ADAPTER.getMultipartParent(entity) : null;
    }

    @Nullable
    public static UUID getMultipartParentId(@Nullable Entity entity) {
        return entity != null ? ADAPTER.getMultipartParentId(entity) : null;
    }

    public static boolean isChainedInEntityData(LivingEntity entity) {
        return ADAPTER.isChainedInEntityData(entity);
    }

    public static int getFoodPoints(ItemStack stack, boolean meatOnly, boolean piscivore) {
        return ADAPTER.getFoodPoints(stack, meatOnly, piscivore);
    }

    public static void broadcastStartRiding(Entity mount, boolean ride, boolean baby) {
        ADAPTER.broadcastStartRiding(mount, ride, baby);
    }

    public static boolean isWearingEarplugs(LivingEntity entity) {
        return ADAPTER.isWearingEarplugs(entity);
    }

    @Nullable
    public static LivingEntity getActiveCharmingSiren(Player player) {
        return ADAPTER.getActiveCharmingSiren(player);
    }

    public static boolean isDreadQueen(@Nullable Entity entity) {
        return entity != null && ADAPTER.isDreadQueen(entity);
    }

    public static boolean isDragonCharge(@Nullable Entity entity) {
        return entity != null && ADAPTER.isDragonCharge(entity);
    }

    public static float[] getPixieColorRgb(int colorIndex) {
        return ADAPTER.getPixieColorRgb(colorIndex);
    }

    @Nullable
    public static DragonKind resolveDragonKindForBiome(Holder<Biome> biome, RandomSource random) {
        return ADAPTER.resolveDragonKindForBiome(biome, random);
    }

    @Nullable
    public static TamableAnimal createWildSkyDragon(
            ServerLevel level,
            DragonKind kind,
            int stage,
            double x,
            double y,
            double z,
            RandomSource random
    ) {
        return ADAPTER.createWildSkyDragon(level, kind, stage, x, y, z, random);
    }

    public static int rollAgeForStage(int stage, RandomSource random) {
        return switch (Mth.clamp(stage, 1, 5)) {
            case 1 -> 1 + random.nextInt(24);
            case 2 -> 25 + random.nextInt(25);
            case 4 -> 75 + random.nextInt(25);
            case 5 -> 100 + random.nextInt(26);
            default -> 50 + random.nextInt(25);
        };
    }

    public static boolean canDragonGrief(TamableAnimal dragon) {
        return ADAPTER.canDragonGrief(dragon);
    }

    public static boolean canDragonAffectBlock(TamableAnimal dragon, BlockPos pos, BlockState state) {
        return ADAPTER.canDragonAffectBlock(dragon, pos, state);
    }

    @Nullable
    public static BlockState transformBreathBlock(DragonKind kind, BlockState in) {
        return ADAPTER.transformBreathBlock(kind, in);
    }

    public static void tickIceSpike(ServerLevel level, BlockPos pos, RandomSource random) {
        DraconicImpulseConfig.Common config = DraconicImpulseConfig.COMMON;
        if (level.isClientSide || !config.enableIceSpikeMelting.get()) {
            return;
        }

        double chance = config.iceSpikeMeltChance.get();
        if (level.isDay() && level.canSeeSky(pos.above())) {
            float sunlight = 1.0F - DragonMath.smoothstep(0.0F, 0.5F, level.getRainLevel(1.0F));
            chance *= Mth.lerp(sunlight, 1.0D, config.iceSpikeSunlightMultiplier.get());
        }
        if (random.nextDouble() < chance) {
            level.removeBlock(pos, false);
        }
    }

    public static double getDragonCameraBaseDistance(boolean frontView, float scale) {
        return ADAPTER.getDragonCameraBaseDistance(frontView, scale);
    }
}
