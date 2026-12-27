package com.draconicimpulse;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.util.thread.SidedThreadGroups;

public final class DraconicImpulseConfig {
    public enum SkillHudAnchor {
        BOTTOM_RIGHT,
        BOTTOM_LEFT,
        TOP_RIGHT,
        TOP_LEFT,
        CENTER_RIGHT,
        CENTER_LEFT
    }

    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    public static final ForgeConfigSpec COMMON_SPEC;
    public static final Common COMMON;

    private static volatile boolean hasSyncedServerConfig = false;
    private static volatile boolean syncedDragonSpellsEnabled = true;
    private static volatile double syncedDamageMultiplier = 1.0D;
    private static volatile double syncedManaCostMultiplier = 1.0D;
    private static volatile int syncedUltimateManaCost = 25000;
    private static volatile double syncedUltimateDamage = 1230.0D;
    private static volatile boolean syncedUltimateEnabled = true;
    private static volatile boolean syncedUltimateKillsDragon = true;
    private static volatile double syncedBreathRangeMultiplier = 1.0D;

    static {
        ForgeConfigSpec.Builder clientBuilder = new ForgeConfigSpec.Builder();
        CLIENT = new Client(clientBuilder);
        CLIENT_SPEC = clientBuilder.build();

        ForgeConfigSpec.Builder commonBuilder = new ForgeConfigSpec.Builder();
        COMMON = new Common(commonBuilder);
        COMMON_SPEC = commonBuilder.build();
    }

    private DraconicImpulseConfig() {
    }

    public static final class Client {
        public final ForgeConfigSpec.BooleanValue enableFree360Flight;
        public final ForgeConfigSpec.BooleanValue enableFirstPersonHeadFollow;
        public final ForgeConfigSpec.DoubleValue cameraRollIntensity;
        public final ForgeConfigSpec.BooleanValue enableScreenshake;
        public final ForgeConfigSpec.DoubleValue dragonShakeIntensity;
        public final ForgeConfigSpec.DoubleValue dragonCameraDistance;
        public final ForgeConfigSpec.BooleanValue enableSpeedLines;
        public final ForgeConfigSpec.BooleanValue enableWindTrails;
        public final ForgeConfigSpec.BooleanValue enableDragonDownwash;
        public final ForgeConfigSpec.BooleanValue enableHeavyLandingShockwave;
        public final ForgeConfigSpec.BooleanValue enableSleepingParticles;
        public final ForgeConfigSpec.BooleanValue showDragonMouthMagicCircle;
        public final ForgeConfigSpec.DoubleValue dragonMagicCircleScale;
        public final ForgeConfigSpec.DoubleValue dragonMagicCircleOpacity;
        public final ForgeConfigSpec.BooleanValue showDragonSpeedHalo;
        public final ForgeConfigSpec.DoubleValue wingFlapSpeedMultiplier;
        public final ForgeConfigSpec.BooleanValue enableDragonWalkAnimationOverhaul;
        public final ForgeConfigSpec.DoubleValue walkAnimationSpeedMultiplier;
        public final ForgeConfigSpec.BooleanValue enableCyclopsAnimationOverhaul;
        public final ForgeConfigSpec.BooleanValue enableHippocampusAnimationOverhaul;
        public final ForgeConfigSpec.BooleanValue enablePixieAnimationOverhaul;
        public final ForgeConfigSpec.BooleanValue enablePixieCustomTrail;
        public final ForgeConfigSpec.BooleanValue enableAmphithereAnimationOverhaul;
        public final ForgeConfigSpec.BooleanValue enableHippogryphAnimationOverhaul;
        public final ForgeConfigSpec.BooleanValue enableLightMountFlightEffects;
        public final ForgeConfigSpec.EnumValue<SkillHudAnchor> skillHudAnchor;
        public final ForgeConfigSpec.IntValue skillHudOffsetX;
        public final ForgeConfigSpec.IntValue skillHudOffsetY;
        public final ForgeConfigSpec.DoubleValue skillHudScale;

        Client(ForgeConfigSpec.Builder builder) {
            builder.comment("Client settings for Draconic Impulse.").push("flight_and_camera");

            enableFree360Flight = builder
                    .comment("Allow full 360-degree loops and inverted flight while riding a dragon.")
                    .define("enableFree360Flight", true);

            enableFirstPersonHeadFollow = builder
                    .comment("First-person riding camera follows the dragon's neck and head.")
                    .define("enableFirstPersonHeadFollow", true);

            cameraRollIntensity = builder
                    .comment("Camera roll multiplier during turns, walking, and barrel rolls (0.0 disables).")
                    .defineInRange("cameraRollIntensity", 1.0D, 0.0D, 1.5D);

            enableScreenshake = builder
                    .comment("Enable camera shake on heavy landings, impacts, breath, and spells.")
                    .define("enableScreenshake", true);

            dragonShakeIntensity = builder
                    .comment("Intensity multiplier for dragon camera shake (0.0 disables, default 0.15).")
                    .defineInRange("dragonShakeIntensity", 0.15D, 0.0D, 2.0D);

            dragonCameraDistance = builder
                    .comment("Extra third-person camera pullback in blocks while riding a dragon (0.0 disables, default 2.5).")
                    .defineInRange("dragonCameraDistance", 2.5D, 0.0D, 12.0D);

            builder.pop().push("visual_effects");

            enableSpeedLines = builder
                    .comment("Show HUD speed lines during fast dives and aerial rescues.")
                    .define("enableSpeedLines", true);

            enableWindTrails = builder
                    .comment("Render wingtip wind trails and arcs during fast flight and rescues.")
                    .define("enableWindTrails", true);

            enableDragonDownwash = builder
                    .comment("Spawn dust, wind rings, and water wakes when dragons fly or hover low.")
                    .define("enableDragonDownwash", true);

            enableHeavyLandingShockwave = builder
                    .comment("Show shockwave rings, debris, and screen shake on heavy landings.")
                    .define("enableHeavyLandingShockwave", true);

            enableSleepingParticles = builder
                    .comment("Spawn elemental breath particles from sleeping dragons.")
                    .define("enableSleepingParticles", true);

            showDragonMouthMagicCircle = builder
                    .comment("Render a magic circle in front of the dragon's mouth when casting.")
                    .define("showDragonMouthMagicCircle", true);

            dragonMagicCircleScale = builder
                    .comment("Size multiplier for dragon magic circles (default 1.0).")
                    .defineInRange("dragonMagicCircleScale", 1.0D, 0.25D, 1.5D);

            dragonMagicCircleOpacity = builder
                    .comment("Opacity multiplier for dragon magic circles (0.0 hides them).")
                    .defineInRange("dragonMagicCircleOpacity", 1.0D, 0.0D, 1.0D);

            showDragonSpeedHalo = builder
                    .comment("Show wind cone around dragons during fast flight and dives.")
                    .define("showDragonSpeedHalo", false);

            builder.pop().push("animations");

            wingFlapSpeedMultiplier = builder
                    .comment("Dragon wing flap animation speed multiplier (default 0.6).")
                    .defineInRange("wingFlapSpeedMultiplier", 0.6D, 0.3D, 2.0D);

            enableDragonWalkAnimationOverhaul = builder
                    .comment("Use custom ground walk animation for dragons (false keeps Ice and Fire default).")
                    .define("enableDragonWalkAnimationOverhaul", true);

            walkAnimationSpeedMultiplier = builder
                    .comment("Dragon ground walk animation speed multiplier (default 0.6).")
                    .defineInRange("walkAnimationSpeedMultiplier", 0.6D, 0.3D, 2.0D);

            builder.pop().push("creatures");

            enableCyclopsAnimationOverhaul = builder
                    .comment("Custom heavy walk and grab-eating animations for Cyclopes.")
                    .define("enableCyclopsAnimationOverhaul", true);

            enableHippocampusAnimationOverhaul = builder
                    .comment("Custom tail wave, turn banking, and swim animations for Hippocampi.")
                    .define("enableHippocampusAnimationOverhaul", true);

            enablePixieAnimationOverhaul = builder
                    .comment("Custom hover, lean, and wingbeat animations for Pixies.")
                    .define("enablePixieAnimationOverhaul", true);

            enablePixieCustomTrail = builder
                    .comment("Replace default Pixie dust particles with a light ribbon trail.")
                    .define("enablePixieCustomTrail", true);

            enableAmphithereAnimationOverhaul = builder
                    .comment("Custom wingbeat, body wave, glide, and ground animations for Amphitheres.")
                    .define("enableAmphithereAnimationOverhaul", true);

            enableHippogryphAnimationOverhaul = builder
                    .comment("Custom flight, glide, dive tuck, and gait animations for Hippogryphs.")
                    .define("enableHippogryphAnimationOverhaul", true);

            enableLightMountFlightEffects = builder
                    .comment("Dynamic camera, wingtip trails, downwash, and wakes for Amphitheres and Hippogryphs.")
                    .define("enableLightMountFlightEffects", true);

            builder.pop().push("dragon_skill_hud");

            skillHudAnchor = builder
                    .comment("Screen anchor for the Dragon Skill HUD.")
                    .defineEnum("skillHudAnchor", SkillHudAnchor.BOTTOM_RIGHT);

            skillHudOffsetX = builder
                    .comment("Horizontal pixel offset for the Dragon Skill HUD.")
                    .defineInRange("skillHudOffsetX", 0, -1000, 1000);

            skillHudOffsetY = builder
                    .comment("Vertical pixel offset for the Dragon Skill HUD.")
                    .defineInRange("skillHudOffsetY", 0, -1000, 1000);

            skillHudScale = builder
                    .comment("Scale multiplier for the Dragon Skill HUD (default 1.0).")
                    .defineInRange("skillHudScale", 1.0D, 0.4D, 2.0D);

            builder.pop();
        }
    }

    public static final class Common {
        public final ForgeConfigSpec.BooleanValue enableWalkableDragonBack;
        public final ForgeConfigSpec.BooleanValue enableAerialWhistleRescue;
        public final ForgeConfigSpec.IntValue whistleMaxRange;
        public final ForgeConfigSpec.BooleanValue enableLandingKnockback;
        public final ForgeConfigSpec.BooleanValue enableElementalFlightAdvantages;
        public final ForgeConfigSpec.BooleanValue enableSprintFoliageBreak;
        public final ForgeConfigSpec.BooleanValue enableLandingImpactDamage;
        public final ForgeConfigSpec.BooleanValue enableIntimidatingRoar;
        public final ForgeConfigSpec.BooleanValue dragonFriendlyFireProtection;
        public final ForgeConfigSpec.BooleanValue enableDragonAerialDeathCrash;
        public final ForgeConfigSpec.BooleanValue dragonDeathCrashBreaksBlocks;
        public final ForgeConfigSpec.BooleanValue enableDragonBoneDecay;
        public final ForgeConfigSpec.IntValue dragonBoneDecayMinutes;
        public final ForgeConfigSpec.BooleanValue enableIceSpikeMelting;
        public final ForgeConfigSpec.DoubleValue iceSpikeMeltChance;
        public final ForgeConfigSpec.DoubleValue iceSpikeSunlightMultiplier;
        public final ForgeConfigSpec.DoubleValue dragonBreathDamageMultiplier;
        public final ForgeConfigSpec.DoubleValue dragonBreathRangeMultiplier;
        public final ForgeConfigSpec.BooleanValue enableDragonSpells;
        public final ForgeConfigSpec.DoubleValue dragonSkillDamageMultiplier;
        public final ForgeConfigSpec.DoubleValue dragonSkillManaCostMultiplier;
        public final ForgeConfigSpec.BooleanValue tamedDragonsCastSpells;
        public final ForgeConfigSpec.BooleanValue tamedDragonSpellGriefing;
        public final ForgeConfigSpec.BooleanValue enableWildDragonSpells;
        public final ForgeConfigSpec.IntValue wildDragonSpellCooldownSeconds;
        public final ForgeConfigSpec.DoubleValue wildDragonSpellDamageMultiplier;
        public final ForgeConfigSpec.BooleanValue wildDragonSpellGriefing;
        public final ForgeConfigSpec.BooleanValue enableUltimateSacrificeSpells;
        public final ForgeConfigSpec.BooleanValue ultimateKillsDragon;
        public final ForgeConfigSpec.IntValue ultimateSpellManaCost;
        public final ForgeConfigSpec.DoubleValue ultimateSpellDamage;
        public final ForgeConfigSpec.DoubleValue supremeTerrainDestructionScale;
        public final ForgeConfigSpec.BooleanValue enableCyclopsEatGrabSmoothing;
        public final ForgeConfigSpec.DoubleValue cyclopsGrabEscapeDamage;
        public final ForgeConfigSpec.DoubleValue cyclopsGrabCooldownSeconds;
        public final ForgeConfigSpec.BooleanValue enableHippocampusSubmergedBehavior;
        public final ForgeConfigSpec.BooleanValue enableMountainPeakRoosts;
        public final ForgeConfigSpec.IntValue roostMinY;
        public final ForgeConfigSpec.IntValue roostMinProminence;
        public final ForgeConfigSpec.BooleanValue enableSkyRoamingDragons;
        public final ForgeConfigSpec.IntValue skyDragonMinY;
        public final ForgeConfigSpec.IntValue skyDragonMaxY;
        public final ForgeConfigSpec.IntValue skyDragonSpawnCheckSeconds;
        public final ForgeConfigSpec.DoubleValue skyDragonSpawnChance;
        public final ForgeConfigSpec.IntValue skyDragonMaxNearby;
        public final ForgeConfigSpec.IntValue skySpawnStage1Weight;
        public final ForgeConfigSpec.IntValue skySpawnStage2Weight;
        public final ForgeConfigSpec.IntValue skySpawnStage3Weight;
        public final ForgeConfigSpec.IntValue skySpawnStage4Weight;
        public final ForgeConfigSpec.IntValue skySpawnStage5Weight;
        public final ForgeConfigSpec.IntValue skyDragonCalmReturnSeconds;
        public final ForgeConfigSpec.BooleanValue enableSkyDragonAirFights;
        public final ForgeConfigSpec.BooleanValue skyDragonFightSameType;
        public final ForgeConfigSpec.IntValue skyDragonFightRange;

        Common(ForgeConfigSpec.Builder builder) {
            builder.comment("Common gameplay settings for Draconic Impulse.").push("gameplay");

            enableWalkableDragonBack = builder
                    .comment("Allow walking on adult dragons and dismounting mid-air onto a hovering dragon.")
                    .define("enableWalkableDragonBack", true);

            enableLandingKnockback = builder
                    .comment("Push nearby mobs away when a dragon lands hard from flight.")
                    .define("enableLandingKnockback", true);

            enableElementalFlightAdvantages = builder
                    .comment("Weather and biome flight bonuses: Lightning flies faster in rain/storms, Ice glides longer in cold biomes, Fire climbs faster in hot biomes and the Nether.")
                    .define("enableElementalFlightAdvantages", true);

            enableSprintFoliageBreak = builder
                    .comment("Break leaves, snow layers, and vines during Aerial Sprint (respects mobGriefing).")
                    .define("enableSprintFoliageBreak", true);

            enableLandingImpactDamage = builder
                    .comment("Deal AoE damage on heavy landings scaled by fall height (max 80, skips owner and riders).")
                    .define("enableLandingImpactDamage", true);

            enableIntimidatingRoar = builder
                    .comment("Tamed adult dragons roar to scare off weak mobs (<= 20 HP) targeting nearby players.")
                    .define("enableIntimidatingRoar", true);

            dragonFriendlyFireProtection = builder
                    .comment("Prevent dragon abilities from damaging or knocking back allies, pets, and mounts.")
                    .define("dragonFriendlyFireProtection", false);

            enableDragonAerialDeathCrash = builder
                    .comment("Dragons killed mid-air fall and crash into the ground.")
                    .define("enableDragonAerialDeathCrash", true);

            dragonDeathCrashBreaksBlocks = builder
                    .comment("Allow aerial death crashes to carve a crater (respects mobGriefing).")
                    .define("dragonDeathCrashBreaksBlocks", false);

            enableDragonBoneDecay = builder
                    .comment("Gradually remove dead dragon corpses and skeletons over time.")
                    .define("enableDragonBoneDecay", true);

            dragonBoneDecayMinutes = builder
                    .comment("Minutes before dead dragon corpses and skeletons decay.")
                    .defineInRange("dragonBoneDecayMinutes", 20, 1, 240);

            enableIceSpikeMelting = builder
                    .comment("Let dragon ice spikes melt.")
                    .define("enableIceSpikeMelting", true);

            iceSpikeMeltChance = builder
                    .comment("Melt chance per random tick.")
                    .defineInRange("iceSpikeMeltChance", 0.2D, 0.0D, 1.0D);

            iceSpikeSunlightMultiplier = builder
                    .comment("Melt chance multiplier in direct sunlight.")
                    .defineInRange("iceSpikeSunlightMultiplier", 3.0D, 1.0D, 100.0D);

            dragonBreathDamageMultiplier = builder
                    .comment("Multiplier applied to dragon breath damage (0.0 deals no breath damage).")
                    .defineInRange("dragonBreathDamageMultiplier", 1.0D, 0.0D, 5.0D);

            dragonBreathRangeMultiplier = builder
                    .comment("Scales dragon breath reach in blocks; synced with clients.")
                    .defineInRange("dragonBreathRangeMultiplier", 1.0D, 0.25D, 2.0D);

            builder.pop().push("dragon_whistle");

            enableAerialWhistleRescue = builder
                    .comment("Allow using a bound Dragon Whistle while falling to summon a mid-air catch.")
                    .define("enableAerialWhistleRescue", true);

            whistleMaxRange = builder
                    .comment("Max block range for Dragon Whistle calls and aerial rescues.")
                    .defineInRange("whistleMaxRange", 160, 32, 512);

            builder.pop().push("dragon_skills");

            enableDragonSpells = builder
                    .comment("Master toggle for dragon spells, casting, wild dragon spells, and skill HUD.")
                    .define("enableDragonSpells", true);

            dragonSkillDamageMultiplier = builder
                    .comment("Global damage multiplier for dragon spells.")
                    .defineInRange("dragonSkillDamageMultiplier", 1.0D, 0.1D, 20.0D);

            dragonSkillManaCostMultiplier = builder
                    .comment("Global mana cost multiplier for dragon spells (0.0 = free).")
                    .defineInRange("dragonSkillManaCostMultiplier", 1.0D, 0.0D, 10.0D);

            tamedDragonsCastSpells = builder
                    .comment("Lets unpiloted tamed dragons cast Primitive spells in combat when Iron's Spellbooks is installed.")
                    .define("tamedDragonsCastSpells", false);

            tamedDragonSpellGriefing = builder
                    .comment("If false, autonomous tamed dragon spells will not ignite fires or alter blocks.")
                    .define("tamedDragonSpellGriefing", false);

            builder.pop().push("wild_dragon_magic");

            enableWildDragonSpells = builder
                    .comment("Allow wild dragons to cast Primitive spells matching their element and stage (requires Iron's Spellbooks).")
                    .define("enableWildDragonSpells", false);

            wildDragonSpellCooldownSeconds = builder
                    .comment("Cooldown in seconds between wild dragon spell casts.")
                    .defineInRange("wildDragonSpellCooldownSeconds", 12, 4, 60);

            wildDragonSpellDamageMultiplier = builder
                    .comment("Damage multiplier for spells cast by wild dragons.")
                    .defineInRange("wildDragonSpellDamageMultiplier", 0.6D, 0.0D, 5.0D);

            wildDragonSpellGriefing = builder
                    .comment("When false, wild dragon spells cannot set blocks on fire or destroy terrain.")
                    .define("wildDragonSpellGriefing", true);

            builder.pop().push("ultimate_sacrifice_spells");

            enableUltimateSacrificeSpells = builder
                    .comment("Enable Tier 5 sacrifice ultimates (Draconic Supernova, Eternal Winter, Heaven's Ruin).")
                    .define("enableUltimateSacrificeSpells", true);

            ultimateKillsDragon = builder
                    .comment("True sacrifices the dragon on cast; false leaves it alive at low health with a long cooldown.")
                    .define("ultimateKillsDragon", true);

            ultimateSpellManaCost = builder
                    .comment("Mana cost to cast a Tier 5 dragon ultimate.")
                    .defineInRange("ultimateSpellManaCost", 25000, 1, 1000000);

            ultimateSpellDamage = builder
                    .comment("Area damage dealt by Tier 5 dragon ultimates.")
                    .defineInRange("ultimateSpellDamage", 1230.0D, 1.0D, 100000.0D);

            supremeTerrainDestructionScale = builder
                    .comment("Terrain destruction scale for Tier 5 ultimates (0.0 disables).")
                    .defineInRange("supremeTerrainDestructionScale", 1.0D, 0.0D, 3.0D);

            builder.pop().push("creatures");

            enableCyclopsEatGrabSmoothing = builder
                    .comment("Smooth the grab path when a Cyclops lifts a mob to eat it.")
                    .define("enableCyclopsEatGrabSmoothing", true);

            cyclopsGrabEscapeDamage = builder
                    .comment("Damage needed while grabbed by a Cyclops to break free.")
                    .defineInRange("cyclopsGrabEscapeDamage", 18.0D, 1.0D, 200.0D);

            cyclopsGrabCooldownSeconds = builder
                    .comment("Cooldown in seconds before a Cyclops can grab a target again.")
                    .defineInRange("cyclopsGrabCooldownSeconds", 3.0D, 0.0D, 60.0D);

            enableHippocampusSubmergedBehavior = builder
                    .comment("Disable upward buoyancy so Hippocampi stay submerged underwater.")
                    .define("enableHippocampusSubmergedBehavior", true);

            builder.pop().push("world_and_sky_dragons");

            enableMountainPeakRoosts = builder
                    .comment("Restrict surface dragon roosts to mountain peaks at or above roostMinY.")
                    .define("enableMountainPeakRoosts", true);

            roostMinY = builder
                    .comment("Minimum Y level for surface dragon roosts.")
                    .defineInRange("roostMinY", 120, 64, 300);

            roostMinProminence = builder
                    .comment("Minimum height above surrounding terrain for roosts (0 disables).")
                    .defineInRange("roostMinProminence", 0, 0, 64);

            enableSkyRoamingDragons = builder
                    .comment("Spawn wild stage 3 dragons flying at high altitude in the Overworld.")
                    .define("enableSkyRoamingDragons", true);

            skyDragonMinY = builder
                    .comment("Minimum cruising Y level for sky-roaming dragons.")
                    .defineInRange("skyDragonMinY", 220, 140, 360);

            skyDragonMaxY = builder
                    .comment("Maximum cruising Y level for sky-roaming dragons.")
                    .defineInRange("skyDragonMaxY", 330, 160, 380);

            skyDragonSpawnCheckSeconds = builder
                    .comment("Interval in seconds between sky dragon spawn checks.")
                    .defineInRange("skyDragonSpawnCheckSeconds", 45, 10, 600);

            skyDragonSpawnChance = builder
                    .comment("Chance per check to spawn a sky dragon when below the nearby cap.")
                    .defineInRange("skyDragonSpawnChance", 0.35D, 0.01D, 1.0D);

            skyDragonMaxNearby = builder
                    .comment("Max sky-roaming dragons allowed near a player.")
                    .defineInRange("skyDragonMaxNearby", 2, 1, 12);

            skySpawnStage1Weight = builder
                    .comment("Relative weight for Stage 1 sky spawns (0 disables).")
                    .defineInRange("skySpawnStage1Weight", 0, 0, 10000);

            skySpawnStage2Weight = builder
                    .comment("Weight for Stage 2 dragons in the sky spawner.")
                    .defineInRange("skySpawnStage2Weight", 0, 0, 10000);

            skySpawnStage3Weight = builder
                    .comment("Stage 3 spawn weight; used as fallback if all stage weights are 0.")
                    .defineInRange("skySpawnStage3Weight", 100, 0, 10000);

            skySpawnStage4Weight = builder
                    .comment("Relative chance weight for Stage 4 sky dragons.")
                    .defineInRange("skySpawnStage4Weight", 0, 0, 10000);

            skySpawnStage5Weight = builder
                    .comment("Weight for Stage 5 dragons spawning in the sky.")
                    .defineInRange("skySpawnStage5Weight", 0, 0, 10000);

            skyDragonCalmReturnSeconds = builder
                    .comment("Idle seconds before a provoked sky dragon returns to cruising altitude.")
                    .defineInRange("skyDragonCalmReturnSeconds", 45, 10, 300);

            enableSkyDragonAirFights = builder
                    .comment("Allow wild airborne dragons to fight each other.")
                    .define("enableSkyDragonAirFights", true);

            skyDragonFightSameType = builder
                    .comment("Allow wild airborne dragons of the same element to fight.")
                    .define("skyDragonFightSameType", false);

            skyDragonFightRange = builder
                    .comment("Block range for wild airborne dragon fight detection.")
                    .defineInRange("skyDragonFightRange", 72, 24, 160);

            builder.pop();
        }
    }

    public static boolean isFree360FlightEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.enableFree360Flight.get();
    }

    public static boolean isFirstPersonHeadFollowEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.enableFirstPersonHeadFollow.get();
    }

    public static float getCameraRollIntensity() {
        if (!CLIENT_SPEC.isLoaded()) {
            return 1.0F;
        }
        return CLIENT.cameraRollIntensity.get().floatValue();
    }

    public static boolean isScreenshakeEnabled() {
        if (!CLIENT_SPEC.isLoaded()) {
            return true;
        }
        return CLIENT.enableScreenshake.get() && CLIENT.dragonShakeIntensity.get() > 0.0D;
    }

    public static float getDragonShakeIntensity() {
        if (!CLIENT_SPEC.isLoaded()) {
            return 0.15F;
        }
        if (!CLIENT.enableScreenshake.get()) {
            return 0.0F;
        }
        return CLIENT.dragonShakeIntensity.get().floatValue();
    }

    public static double getDragonCameraDistance() {
        if (!CLIENT_SPEC.isLoaded()) {
            return 2.5D;
        }
        return CLIENT.dragonCameraDistance.get();
    }

    public static boolean isSpeedLinesEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.enableSpeedLines.get();
    }

    public static boolean isWindTrailsEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.enableWindTrails.get();
    }

    public static boolean isDragonDownwashEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.enableDragonDownwash.get();
    }

    public static boolean isHeavyLandingShockwaveEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.enableHeavyLandingShockwave.get();
    }

    public static boolean isSleepingParticlesEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.enableSleepingParticles.get();
    }

    public static boolean isDragonMouthMagicCircleEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.showDragonMouthMagicCircle.get();
    }

    public static float getDragonMagicCircleScale() {
        if (!CLIENT_SPEC.isLoaded()) {
            return 1.0F;
        }
        return CLIENT.dragonMagicCircleScale.get().floatValue();
    }

    public static float getDragonMagicCircleOpacity() {
        if (!CLIENT_SPEC.isLoaded()) {
            return 1.0F;
        }
        return CLIENT.dragonMagicCircleOpacity.get().floatValue();
    }

    public static boolean isDragonSpeedHaloEnabled() {
        return CLIENT_SPEC.isLoaded() && CLIENT.showDragonSpeedHalo.get();
    }

    public static float getWingFlapSpeedMultiplier() {
        if (!CLIENT_SPEC.isLoaded()) {
            return 0.6F;
        }
        return CLIENT.wingFlapSpeedMultiplier.get().floatValue();
    }

    public static boolean isDragonWalkAnimationOverhaulEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.enableDragonWalkAnimationOverhaul.get();
    }

    public static float getWalkAnimationSpeedMultiplier() {
        if (!CLIENT_SPEC.isLoaded()) {
            return 0.6F;
        }
        return CLIENT.walkAnimationSpeedMultiplier.get().floatValue();
    }

    public static boolean isWalkableDragonBackEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableWalkableDragonBack.get();
    }

    public static boolean isAerialWhistleRescueEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableAerialWhistleRescue.get();
    }

    public static int getWhistleMaxRange() {
        if (!COMMON_SPEC.isLoaded()) {
            return 160;
        }
        return COMMON.whistleMaxRange.get();
    }

    public static boolean isLandingKnockbackEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableLandingKnockback.get();
    }

    public static boolean isElementalFlightAdvantagesEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableElementalFlightAdvantages.get();
    }

    public static boolean isSprintFoliageBreakEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableSprintFoliageBreak.get();
    }

    public static boolean isLandingImpactDamageEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableLandingImpactDamage.get();
    }

    public static boolean isIntimidatingRoarEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableIntimidatingRoar.get();
    }

    public static boolean isDragonFriendlyFireProtectionEnabled() {
        return COMMON_SPEC.isLoaded() && COMMON.dragonFriendlyFireProtection.get();
    }

    public static boolean isDragonSpellsEnabled() {
        if (useSyncedClientValues()) {
            return syncedDragonSpellsEnabled;
        }
        return !COMMON_SPEC.isLoaded() || COMMON.enableDragonSpells.get();
    }

    public static boolean isDragonSpellsEnabledRaw() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableDragonSpells.get();
    }

    public static boolean isWildDragonSpellsEnabled() {
        return isDragonSpellsEnabled() && COMMON_SPEC.isLoaded() && COMMON.enableWildDragonSpells.get();
    }

    public static int getWildDragonSpellCooldownSeconds() {
        if (!COMMON_SPEC.isLoaded()) {
            return 12;
        }
        return COMMON.wildDragonSpellCooldownSeconds.get();
    }

    public static float getWildDragonSpellDamageMultiplier() {
        if (!COMMON_SPEC.isLoaded()) {
            return 0.6F;
        }
        return COMMON.wildDragonSpellDamageMultiplier.get().floatValue();
    }

    public static boolean isWildDragonSpellGriefingEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.wildDragonSpellGriefing.get();
    }

    public static boolean isTamedDragonsCastSpellsEnabled() {
        return isDragonSpellsEnabled() && COMMON_SPEC.isLoaded() && COMMON.tamedDragonsCastSpells.get();
    }

    public static boolean isTamedDragonSpellGriefingEnabled() {
        return COMMON_SPEC.isLoaded() && COMMON.tamedDragonSpellGriefing.get();
    }

    public static float getDragonBreathDamageMultiplier() {
        if (!COMMON_SPEC.isLoaded()) {
            return 1.0F;
        }
        return COMMON.dragonBreathDamageMultiplier.get().floatValue();
    }

    public static double getDragonBreathRangeMultiplier() {
        if (useSyncedClientValues()) {
            return syncedBreathRangeMultiplier;
        }
        return COMMON_SPEC.isLoaded() ? COMMON.dragonBreathRangeMultiplier.get() : 1.0D;
    }

    public static double getDragonBreathRangeMultiplierRaw() {
        return COMMON_SPEC.isLoaded() ? COMMON.dragonBreathRangeMultiplier.get() : 1.0D;
    }

    public static void applySyncedServerConfig(
            boolean dragonSpellsEnabled,
            double damageMultiplier,
            double manaCostMultiplier,
            int ultimateManaCost,
            double ultimateDamage,
            boolean ultimateEnabled,
            boolean ultimateKillsDragon,
            double breathRangeMultiplier
    ) {
        syncedDragonSpellsEnabled = dragonSpellsEnabled;
        syncedDamageMultiplier = damageMultiplier;
        syncedManaCostMultiplier = manaCostMultiplier;
        syncedUltimateManaCost = ultimateManaCost;
        syncedUltimateDamage = ultimateDamage;
        syncedUltimateEnabled = ultimateEnabled;
        syncedUltimateKillsDragon = ultimateKillsDragon;
        syncedBreathRangeMultiplier = breathRangeMultiplier;
        hasSyncedServerConfig = true;
    }

    public static void clearSyncedServerConfig() {
        hasSyncedServerConfig = false;
    }

    private static boolean useSyncedClientValues() {
        return hasSyncedServerConfig && Thread.currentThread().getThreadGroup() != SidedThreadGroups.SERVER;
    }

    public static float getDragonSkillDamageMultiplier() {
        if (useSyncedClientValues()) {
            return (float) syncedDamageMultiplier;
        }
        return COMMON_SPEC.isLoaded() ? COMMON.dragonSkillDamageMultiplier.get().floatValue() : 1.0F;
    }

    public static double getDragonSkillDamageMultiplierRaw() {
        return COMMON_SPEC.isLoaded() ? COMMON.dragonSkillDamageMultiplier.get() : 1.0D;
    }

    public static double getDragonSkillManaCostMultiplier() {
        if (useSyncedClientValues()) {
            return syncedManaCostMultiplier;
        }
        return COMMON_SPEC.isLoaded() ? COMMON.dragonSkillManaCostMultiplier.get() : 1.0D;
    }

    public static double getDragonSkillManaCostMultiplierRaw() {
        return COMMON_SPEC.isLoaded() ? COMMON.dragonSkillManaCostMultiplier.get() : 1.0D;
    }

    public static boolean isUltimateSacrificeSpellsEnabled() {
        if (!isDragonSpellsEnabled()) {
            return false;
        }
        if (useSyncedClientValues()) {
            return syncedUltimateEnabled;
        }
        return !COMMON_SPEC.isLoaded() || COMMON.enableUltimateSacrificeSpells.get();
    }

    public static boolean isUltimateSacrificeSpellsEnabledRaw() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableUltimateSacrificeSpells.get();
    }

    public static boolean isUltimateKillsDragonEnabled() {
        if (useSyncedClientValues()) {
            return syncedUltimateKillsDragon;
        }
        return !COMMON_SPEC.isLoaded() || COMMON.ultimateKillsDragon.get();
    }

    public static boolean isUltimateKillsDragonEnabledRaw() {
        return !COMMON_SPEC.isLoaded() || COMMON.ultimateKillsDragon.get();
    }

    public static int getUltimateSpellManaCost() {
        if (useSyncedClientValues()) {
            return syncedUltimateManaCost;
        }
        if (!COMMON_SPEC.isLoaded()) {
            return 25000;
        }
        return COMMON.ultimateSpellManaCost.get();
    }

    public static int getUltimateSpellManaCostRaw() {
        return COMMON_SPEC.isLoaded() ? COMMON.ultimateSpellManaCost.get() : 25000;
    }

    public static float getUltimateSpellDamage() {
        if (useSyncedClientValues()) {
            return (float) syncedUltimateDamage;
        }
        if (!COMMON_SPEC.isLoaded()) {
            return 1230.0F;
        }
        return COMMON.ultimateSpellDamage.get().floatValue();
    }

    public static double getUltimateSpellDamageRaw() {
        return COMMON_SPEC.isLoaded() ? COMMON.ultimateSpellDamage.get() : 1230.0D;
    }

    public static double getSupremeTerrainDestructionScale() {
        return COMMON_SPEC.isLoaded() ? COMMON.supremeTerrainDestructionScale.get() : 1.0D;
    }

    public static SkillHudAnchor getSkillHudAnchor() {
        return CLIENT_SPEC.isLoaded() ? CLIENT.skillHudAnchor.get() : SkillHudAnchor.BOTTOM_RIGHT;
    }

    public static int getSkillHudOffsetX() {
        return CLIENT_SPEC.isLoaded() ? CLIENT.skillHudOffsetX.get() : 0;
    }

    public static int getSkillHudOffsetY() {
        return CLIENT_SPEC.isLoaded() ? CLIENT.skillHudOffsetY.get() : 0;
    }

    public static float getSkillHudScale() {
        return CLIENT_SPEC.isLoaded() ? CLIENT.skillHudScale.get().floatValue() : 1.0F;
    }

    public static boolean isCyclopsAnimationOverhaulEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.enableCyclopsAnimationOverhaul.get();
    }

    public static boolean isHippocampusAnimationOverhaulEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.enableHippocampusAnimationOverhaul.get();
    }

    public static boolean isPixieAnimationOverhaulEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.enablePixieAnimationOverhaul.get();
    }

    public static boolean isPixieCustomTrailEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.enablePixieCustomTrail.get();
    }

    public static boolean isAmphithereAnimationOverhaulEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.enableAmphithereAnimationOverhaul.get();
    }

    public static boolean isHippogryphAnimationOverhaulEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.enableHippogryphAnimationOverhaul.get();
    }

    public static boolean isLightMountFlightEffectsEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.enableLightMountFlightEffects.get();
    }

    public static boolean isCyclopsEatGrabSmoothingEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableCyclopsEatGrabSmoothing.get();
    }

    public static double getCyclopsGrabEscapeDamage() {
        return COMMON_SPEC.isLoaded() ? COMMON.cyclopsGrabEscapeDamage.get() : 18.0D;
    }

    public static double getCyclopsGrabCooldownSeconds() {
        return COMMON_SPEC.isLoaded() ? COMMON.cyclopsGrabCooldownSeconds.get() : 3.0D;
    }

    public static boolean isHippocampusSubmergedBehaviorEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableHippocampusSubmergedBehavior.get();
    }

    public static boolean isMountainPeakRoostsEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableMountainPeakRoosts.get();
    }

    public static int getRoostMinY() {
        return COMMON_SPEC.isLoaded() ? COMMON.roostMinY.get() : 120;
    }

    public static int getRoostMinProminence() {
        return COMMON_SPEC.isLoaded() ? COMMON.roostMinProminence.get() : 0;
    }

    public static boolean isSkyRoamingDragonsEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableSkyRoamingDragons.get();
    }

    public static int getSkyDragonMinY() {
        if (!COMMON_SPEC.isLoaded()) {
            return 220;
        }
        return Math.min(COMMON.skyDragonMinY.get(), COMMON.skyDragonMaxY.get());
    }

    public static int getSkyDragonMaxY() {
        if (!COMMON_SPEC.isLoaded()) {
            return 330;
        }
        return Math.max(COMMON.skyDragonMinY.get(), COMMON.skyDragonMaxY.get());
    }

    public static int getSkyDragonSpawnCheckSeconds() {
        return COMMON_SPEC.isLoaded() ? COMMON.skyDragonSpawnCheckSeconds.get() : 45;
    }

    public static double getSkyDragonSpawnChance() {
        return COMMON_SPEC.isLoaded() ? COMMON.skyDragonSpawnChance.get() : 0.35D;
    }

    public static int getSkyDragonMaxNearby() {
        return COMMON_SPEC.isLoaded() ? COMMON.skyDragonMaxNearby.get() : 2;
    }

    public static int getSkySpawnStage1Weight() {
        return COMMON_SPEC.isLoaded() ? COMMON.skySpawnStage1Weight.get() : 0;
    }

    public static int getSkySpawnStage2Weight() {
        return COMMON_SPEC.isLoaded() ? COMMON.skySpawnStage2Weight.get() : 0;
    }

    public static int getSkySpawnStage3Weight() {
        return COMMON_SPEC.isLoaded() ? COMMON.skySpawnStage3Weight.get() : 100;
    }

    public static int getSkySpawnStage4Weight() {
        return COMMON_SPEC.isLoaded() ? COMMON.skySpawnStage4Weight.get() : 0;
    }

    public static int getSkySpawnStage5Weight() {
        return COMMON_SPEC.isLoaded() ? COMMON.skySpawnStage5Weight.get() : 0;
    }

    public static boolean isSkyDragonAirFightsEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableSkyDragonAirFights.get();
    }

    public static boolean isSkyDragonFightSameTypeEnabled() {
        return COMMON_SPEC.isLoaded() && COMMON.skyDragonFightSameType.get();
    }

    public static int getSkyDragonFightRange() {
        return COMMON_SPEC.isLoaded() ? COMMON.skyDragonFightRange.get() : 72;
    }

    public static int getSkyDragonCalmReturnSeconds() {
        return COMMON_SPEC.isLoaded() ? COMMON.skyDragonCalmReturnSeconds.get() : 45;
    }

    public static boolean isDragonAerialDeathCrashEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableDragonAerialDeathCrash.get();
    }

    public static boolean isDragonDeathCrashBreaksBlocksEnabled() {
        return COMMON_SPEC.isLoaded() && COMMON.dragonDeathCrashBreaksBlocks.get();
    }

    public static boolean isDragonBoneDecayEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.enableDragonBoneDecay.get();
    }

    public static int getDragonBoneDecayMinutes() {
        return COMMON_SPEC.isLoaded() ? COMMON.dragonBoneDecayMinutes.get() : 20;
    }
}
