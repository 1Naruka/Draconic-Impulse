package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.entity.DragonMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class DragonMagicModels {
    public static final ModelLayerLocation FIRE_COMET_BOLT = layer("fire_comet_bolt");
    public static final ModelLayerLocation FIRE_MAGMA_PILLAR = layer("fire_magma_pillar");
    public static final ModelLayerLocation FIRE_FLAME_WAVE = layer("fire_flame_wave");
    public static final ModelLayerLocation FIRE_SOLAR_ORB = layer("fire_solar_orb");
    public static final ModelLayerLocation FIRE_MAGMA_METEOR = layer("fire_magma_meteor");
    public static final ModelLayerLocation LIGHTNING_STORM_ORB = layer("lightning_storm_orb");
    public static final ModelLayerLocation ICE_BLIZZARD_WING = layer("ice_blizzard_wing");
    public static final ModelLayerLocation ICE_ULTIMATE = layer("ice_ultimate");
    public static final ModelLayerLocation ICE_LANCE = layer("ice_lance");
    public static final ModelLayerLocation ICE_CRYSTAL_PILLAR = layer("ice_crystal_pillar");
    public static final ModelLayerLocation ICE_GLACIER_CHUNK = layer("ice_glacier_chunk");
    public static final ModelLayerLocation ICE_FROST_ORB = layer("ice_frost_orb");
    public static final ModelLayerLocation FIRE_ULTIMATE = layer("fire_ultimate");
    public static final ModelLayerLocation LIGHTNING_ULTIMATE = layer("lightning_ultimate");

    private DragonMagicModels() {
    }

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, name), "main");
    }

    public static LayerDefinition createFireCometBoltLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition cometCore = root.addOrReplaceChild("comet_core", CubeListBuilder.create().texOffs(24, 0).addBox(-1.0F, -1.0F, -4.0F, 2.0F, 2.0F, 4.0F), PartPose.offset(0.0F, 0.0F, 3.0F));
        cometCore.addOrReplaceChild("nose_mid", CubeListBuilder.create()
                .texOffs(11, 0).addBox(-1.0F, -1.0F, -1.5F, 2.0F, 2.0F, 4.0F)
                .texOffs(0, 0).addBox(-0.5F, -0.5F, 1.0F, 1.0F, 1.0F, 4.0F), PartPose.rotation(0.0F, 0.0F, 0.7854F));

        PartDefinition cometFlares = root.addOrReplaceChild("comet_flares", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 3.0F));
        cometFlares.addOrReplaceChild("flare_top", CubeListBuilder.create().texOffs(37, 0).addBox(-0.5F, -2.5F, -5.5F, 1.0F, 3.0F, 6.0F), PartPose.offsetAndRotation(0.0F, -1.0F, 0.5F, -0.384F, 0.0F, 0.0F));
        cometFlares.addOrReplaceChild("flare_bot", CubeListBuilder.create().texOffs(0, 10).addBox(-0.5F, -0.5F, -5.5F, 1.0F, 3.0F, 6.0F), PartPose.offsetAndRotation(0.0F, 1.0F, 0.5F, 0.384F, 0.0F, 0.0F));
        cometFlares.addOrReplaceChild("flare_left", CubeListBuilder.create().texOffs(15, 10).addBox(-2.5F, -0.5F, -5.5F, 3.0F, 1.0F, 6.0F), PartPose.offsetAndRotation(-1.0F, 0.0F, 0.5F, 0.0F, 0.384F, 0.0F));
        cometFlares.addOrReplaceChild("flare_right", CubeListBuilder.create().texOffs(34, 10).addBox(-0.5F, -0.5F, -5.5F, 3.0F, 1.0F, 6.0F), PartPose.offsetAndRotation(1.0F, 0.0F, 0.5F, 0.0F, -0.384F, 0.0F));

        PartDefinition flameCrown = root.addOrReplaceChild("flame_crown", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 1.0F));
        flameCrown.addOrReplaceChild("ribbon_diag_a", CubeListBuilder.create().texOffs(0, 20).addBox(-0.5F, -1.5F, -5.0F, 1.0F, 3.0F, 6.0F), PartPose.rotation(-0.2094F, 0.2094F, 0.7854F));
        flameCrown.addOrReplaceChild("ribbon_diag_b", CubeListBuilder.create().texOffs(15, 20).addBox(-0.5F, -1.5F, -5.0F, 1.0F, 3.0F, 6.0F), PartPose.rotation(0.2094F, -0.2094F, -0.7854F));

        PartDefinition flameTail = root.addOrReplaceChild("flame_tail", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, -2.0F));
        flameTail.addOrReplaceChild("tail_cross", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-1.5F, -0.5F, -7.0F, 3.0F, 1.0F, 8.0F)
                .texOffs(30, 20).addBox(-0.5F, -1.5F, -7.0F, 1.0F, 3.0F, 8.0F), PartPose.rotation(0.0F, 0.0F, 0.3491F));
        flameTail.addOrReplaceChild("tail_whip", CubeListBuilder.create().texOffs(23, 32).addBox(-0.5F, -1.0F, -5.0F, 1.0F, 2.0F, 5.0F), PartPose.offsetAndRotation(0.0F, 0.0F, -5.5F, -0.1047F, 0.1396F, -0.5585F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createFireMagmaPillarLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition flameCore = root.addOrReplaceChild("flame_core", CubeListBuilder.create(), PartPose.ZERO);
        flameCore.addOrReplaceChild("inner_ribbon_a", CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, -13.0F, -1.5F, 1.0F, 13.0F, 3.0F), PartPose.rotation(-0.0873F, -0.384F, -0.1222F));
        flameCore.addOrReplaceChild("inner_ribbon_b", CubeListBuilder.create().texOffs(9, 0).addBox(-1.5F, -13.0F, -0.5F, 3.0F, 13.0F, 1.0F), PartPose.rotation(0.1047F, 0.4887F, 0.1222F));

        PartDefinition risingFlames = root.addOrReplaceChild("rising_flames", CubeListBuilder.create(), PartPose.ZERO);
        risingFlames.addOrReplaceChild("base_tongue_1", CubeListBuilder.create().texOffs(18, 0).addBox(-0.5F, -9.0F, -1.5F, 1.0F, 9.0F, 3.0F), PartPose.offsetAndRotation(-1.75F, 0.0F, -0.75F, -0.3068F, -0.3313F, -0.3328F));
        risingFlames.addOrReplaceChild("base_tongue_2", CubeListBuilder.create().texOffs(27, 0).addBox(-0.5F, -9.0F, -1.5F, 1.0F, 9.0F, 3.0F), PartPose.offsetAndRotation(0.75F, 0.0F, -1.75F, 2.0188F, -1.1055F, -2.3819F));
        risingFlames.addOrReplaceChild("base_tongue_3", CubeListBuilder.create().texOffs(36, 0).addBox(-0.5F, -9.0F, -1.5F, 1.0F, 9.0F, 3.0F), PartPose.offsetAndRotation(1.75F, 0.0F, 0.75F, 2.8348F, 0.3313F, -2.8088F));
        risingFlames.addOrReplaceChild("base_tongue_4", CubeListBuilder.create().texOffs(45, 0).addBox(-0.5F, -9.0F, -1.5F, 1.0F, 9.0F, 3.0F), PartPose.offsetAndRotation(-0.75F, 0.0F, 1.75F, -1.1228F, 1.1055F, -0.7597F));

        PartDefinition flameSpiral = root.addOrReplaceChild("flame_spiral", CubeListBuilder.create(), PartPose.ZERO);
        flameSpiral.addOrReplaceChild("spiral_ribbon_1", CubeListBuilder.create().texOffs(54, 0).addBox(-0.5F, -7.0F, -1.5F, 1.0F, 9.0F, 3.0F), PartPose.offsetAndRotation(-2.25F, -2.0F, 0.0F, -0.4887F, 0.0F, -0.1745F));
        flameSpiral.addOrReplaceChild("spiral_ribbon_2", CubeListBuilder.create().texOffs(0, 17).addBox(-0.5F, -7.0F, -1.5F, 1.0F, 9.0F, 3.0F), PartPose.offsetAndRotation(-1.0F, -3.5F, -1.75F, -0.2663F, -1.0325F, -0.2574F));
        flameSpiral.addOrReplaceChild("spiral_ribbon_3", CubeListBuilder.create().texOffs(9, 17).addBox(-0.5F, -7.0F, -1.5F, 1.0F, 9.0F, 3.0F), PartPose.offsetAndRotation(1.0F, -5.0F, -1.75F, 2.5032F, -1.0406F, -2.9685F));
        flameSpiral.addOrReplaceChild("spiral_ribbon_4", CubeListBuilder.create().texOffs(18, 17).addBox(-0.5F, -7.0F, -1.5F, 1.0F, 9.0F, 3.0F), PartPose.offsetAndRotation(1.75F, -6.5F, 0.0F, 2.6529F, 0.0F, -3.098F));
        flameSpiral.addOrReplaceChild("spiral_ribbon_5", CubeListBuilder.create().texOffs(27, 17).addBox(-0.5F, -7.0F, -1.5F, 1.0F, 9.0F, 3.0F), PartPose.offsetAndRotation(1.0F, -8.0F, 1.5F, 2.6529F, 1.0472F, 3.1416F));
        flameSpiral.addOrReplaceChild("spiral_ribbon_6", CubeListBuilder.create().texOffs(36, 17).addBox(-0.5F, -7.0F, -1.5F, 1.0F, 9.0F, 3.0F), PartPose.offsetAndRotation(-0.75F, -9.5F, 1.5F, -0.4133F, 1.0456F, 0.0871F));

        PartDefinition eruptionEmbers = root.addOrReplaceChild("eruption_embers", CubeListBuilder.create(), PartPose.offset(0.0F, -13.0F, 0.0F));
        eruptionEmbers.addOrReplaceChild("crown_plume_a", CubeListBuilder.create().texOffs(45, 17).addBox(-0.5F, -5.0F, -1.5F, 1.0F, 7.0F, 3.0F), PartPose.rotation(-0.1745F, -0.5585F, -0.2094F));
        eruptionEmbers.addOrReplaceChild("crown_plume_b", CubeListBuilder.create().texOffs(54, 17).addBox(-1.5F, -4.5F, -0.5F, 3.0F, 6.0F, 1.0F), PartPose.rotation(0.1745F, 0.6632F, 0.2094F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createFireFlameWaveLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition flameCrest = root.addOrReplaceChild("flame_crest", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 3.0F));
        flameCrest.addOrReplaceChild("crest_main", CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, -0.5F, -2.0F, 5.0F, 1.0F, 4.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 1.5F, 0.1745F, 0.0F, 0.0F));
        flameCrest.addOrReplaceChild("crest_lip", CubeListBuilder.create().texOffs(19, 0).addBox(-2.0F, -0.5F, -1.5F, 4.0F, 1.0F, 3.0F), PartPose.offsetAndRotation(0.0F, -0.75F, 0.5F, 0.4189F, 0.0F, 0.0F));

        PartDefinition wingLeft = root.addOrReplaceChild("wing_left", CubeListBuilder.create(), PartPose.offset(2.5F, 0.0F, 3.8F));
        wingLeft.addOrReplaceChild("wl_blade_1", CubeListBuilder.create().texOffs(24, 6).addBox(-1.0F, -0.5F, -1.5F, 4.0F, 1.0F, 3.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.2F, 0.1396F, -0.384F, -0.1047F));
        wingLeft.addOrReplaceChild("wl_blade_2", CubeListBuilder.create().texOffs(39, 6).addBox(-1.0F, -0.5F, -1.5F, 4.0F, 1.0F, 3.0F), PartPose.offsetAndRotation(2.75F, 0.0F, -1.3F, 0.1745F, -0.7679F, -0.1745F));
        wingLeft.addOrReplaceChild("wl_blade_3", CubeListBuilder.create().texOffs(0, 11).addBox(-1.0F, -0.5F, -1.0F, 4.0F, 1.0F, 2.0F), PartPose.offsetAndRotation(4.75F, 0.0F, -4.3F, 0.2094F, -1.1868F, -0.2094F));
        wingLeft.addOrReplaceChild("wl_tip", CubeListBuilder.create().texOffs(13, 11).addBox(-0.75F, -0.5F, -1.0F, 3.0F, 1.0F, 2.0F), PartPose.offsetAndRotation(5.25F, -0.25F, -6.8F, 0.2793F, -1.501F, -0.2443F));

        PartDefinition wingRight = root.addOrReplaceChild("wing_right", CubeListBuilder.create(), PartPose.offset(-2.5F, 0.0F, 3.8F));
        wingRight.addOrReplaceChild("wr_blade_1", CubeListBuilder.create().texOffs(34, 0).addBox(-3.0F, -0.5F, -1.5F, 4.0F, 1.0F, 3.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.2F, 0.1396F, 0.384F, 0.1047F));
        wingRight.addOrReplaceChild("wr_blade_2", CubeListBuilder.create().texOffs(49, 0).addBox(-3.0F, -0.5F, -1.5F, 4.0F, 1.0F, 3.0F), PartPose.offsetAndRotation(-2.75F, 0.0F, -1.3F, 0.1745F, 0.7679F, 0.1745F));
        wingRight.addOrReplaceChild("wr_blade_3", CubeListBuilder.create().texOffs(0, 6).addBox(-3.0F, -0.5F, -1.0F, 4.0F, 1.0F, 2.0F), PartPose.offsetAndRotation(-4.75F, 0.0F, -4.3F, 0.2094F, 1.1868F, 0.2094F));
        wingRight.addOrReplaceChild("wr_tip", CubeListBuilder.create().texOffs(13, 6).addBox(-2.25F, -0.5F, -1.0F, 3.0F, 1.0F, 2.0F), PartPose.offsetAndRotation(-5.25F, -0.25F, -6.8F, 0.2793F, 1.501F, 0.2443F));

        PartDefinition emberBase = root.addOrReplaceChild("ember_base", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 1.5F));
        emberBase.addOrReplaceChild("trail_tongue_a", CubeListBuilder.create().texOffs(24, 11).addBox(-1.5F, -0.5F, -2.5F, 3.0F, 1.0F, 4.0F), PartPose.offsetAndRotation(-1.0F, 0.25F, 0.5F, -0.1745F, 0.2443F, -0.1396F));
        emberBase.addOrReplaceChild("trail_tongue_b", CubeListBuilder.create().texOffs(39, 11).addBox(-1.5F, -0.5F, -2.5F, 3.0F, 1.0F, 4.0F), PartPose.offsetAndRotation(1.0F, 0.25F, 0.5F, -0.1745F, -0.2443F, 0.1396F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createFireSolarOrbLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition solarCore = root.addOrReplaceChild("solar_core", CubeListBuilder.create(), PartPose.ZERO);
        solarCore.addOrReplaceChild("sun_star_a", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -2.0F, -0.5F, 3.0F, 4.0F, 1.0F), PartPose.rotation(0.0F, -0.5236F, 0.6109F));
        solarCore.addOrReplaceChild("sun_star_b", CubeListBuilder.create().texOffs(9, 0).addBox(-0.5F, -2.0F, -1.5F, 1.0F, 4.0F, 3.0F), PartPose.rotation(-0.6109F, 0.5236F, 0.0F));
        solarCore.addOrReplaceChild("sun_star_c", CubeListBuilder.create().texOffs(18, 0).addBox(-1.5F, -0.5F, -1.5F, 3.0F, 1.0F, 3.0F), PartPose.rotation(-0.5585F, -0.7854F, -0.5585F));

        PartDefinition orbitalEmberRing = root.addOrReplaceChild("orbital_ember_ring", CubeListBuilder.create(), PartPose.ZERO);
        orbitalEmberRing.addOrReplaceChild("ring_arc_1", CubeListBuilder.create().texOffs(31, 0).addBox(-0.5F, -1.0F, -2.5F, 1.0F, 2.0F, 5.0F), PartPose.offsetAndRotation(-4.5F, -0.25F, 0.0F, -0.2443F, 0.0F, -0.3142F));
        orbitalEmberRing.addOrReplaceChild("ring_arc_2", CubeListBuilder.create().texOffs(44, 0).addBox(-0.5F, -1.0F, -2.5F, 1.0F, 2.0F, 5.0F), PartPose.offsetAndRotation(-2.25F, 0.25F, -4.0F, -0.7358F, -0.9678F, 0.5763F));
        orbitalEmberRing.addOrReplaceChild("ring_arc_3", CubeListBuilder.create().texOffs(0, 8).addBox(-0.5F, -1.0F, -2.5F, 1.0F, 2.0F, 5.0F), PartPose.offsetAndRotation(2.25F, -0.25F, -4.0F, 2.4058F, -0.9678F, -2.5653F));
        orbitalEmberRing.addOrReplaceChild("ring_arc_4", CubeListBuilder.create().texOffs(13, 8).addBox(-0.5F, -1.0F, -2.5F, 1.0F, 2.0F, 5.0F), PartPose.offsetAndRotation(4.5F, 0.25F, 0.0F, 2.8972F, 0.0F, 2.8274F));
        orbitalEmberRing.addOrReplaceChild("ring_arc_5", CubeListBuilder.create().texOffs(26, 8).addBox(-0.5F, -1.0F, -2.5F, 1.0F, 2.0F, 5.0F), PartPose.offsetAndRotation(2.25F, -0.25F, 4.0F, -2.8945F, 0.9678F, -2.5653F));
        orbitalEmberRing.addOrReplaceChild("ring_arc_6", CubeListBuilder.create().texOffs(39, 8).addBox(-0.5F, -1.0F, -2.5F, 1.0F, 2.0F, 5.0F), PartPose.offsetAndRotation(-2.25F, 0.25F, 4.0F, 0.2471F, 0.9678F, 0.5763F));

        PartDefinition outerFlames = root.addOrReplaceChild("outer_flames", CubeListBuilder.create(), PartPose.ZERO);
        outerFlames.addOrReplaceChild("corona_flare_1", CubeListBuilder.create().texOffs(52, 8).addBox(-0.5F, -5.0F, -1.0F, 1.0F, 6.0F, 2.0F), PartPose.offsetAndRotation(-1.0F, 0.0F, -1.0F, 0.2203F, -0.4929F, -1.0039F));
        outerFlames.addOrReplaceChild("corona_flare_2", CubeListBuilder.create().texOffs(0, 17).addBox(-0.5F, -5.0F, -1.0F, 1.0F, 6.0F, 2.0F), PartPose.offsetAndRotation(1.0F, 0.0F, -1.0F, 2.0836F, 0.4929F, -1.0039F));
        outerFlames.addOrReplaceChild("corona_flare_3", CubeListBuilder.create().texOffs(7, 17).addBox(-0.5F, -5.0F, -1.0F, 1.0F, 6.0F, 2.0F), PartPose.offsetAndRotation(1.0F, 0.0F, 1.0F, -2.9213F, 0.4929F, -2.1377F));
        outerFlames.addOrReplaceChild("corona_flare_4", CubeListBuilder.create().texOffs(14, 17).addBox(-0.5F, -5.0F, -1.0F, 1.0F, 6.0F, 2.0F), PartPose.offsetAndRotation(-1.0F, 0.0F, 1.0F, -1.058F, -0.4929F, -2.1377F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createFireMagmaMeteorLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition fireHeart = root.addOrReplaceChild("fire_heart", CubeListBuilder.create(), PartPose.ZERO);
        fireHeart.addOrReplaceChild("heart_blade_a", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -2.0F, -0.5F, 3.0F, 4.0F, 1.0F), PartPose.rotation(-0.2618F, -0.4363F, 0.6981F));
        fireHeart.addOrReplaceChild("heart_blade_b", CubeListBuilder.create().texOffs(9, 0).addBox(-0.5F, -2.0F, -1.5F, 1.0F, 4.0F, 3.0F), PartPose.rotation(0.4363F, -0.7854F, -0.3491F));
        fireHeart.addOrReplaceChild("heart_blade_c", CubeListBuilder.create().texOffs(18, 0).addBox(-1.5F, -0.5F, -1.5F, 3.0F, 1.0F, 3.0F), PartPose.rotation(-0.4887F, -0.5236F, -0.4887F));

        PartDefinition orbitingFlames = root.addOrReplaceChild("orbiting_flames", CubeListBuilder.create(), PartPose.ZERO);
        orbitingFlames.addOrReplaceChild("swirl_petal_1", CubeListBuilder.create().texOffs(0, 10).addBox(-0.5F, -1.0F, -2.5F, 1.0F, 2.0F, 5.0F), PartPose.offsetAndRotation(-3.25F, -1.0F, 0.0F, -0.4887F, 0.0F, 0.4189F));
        orbitingFlames.addOrReplaceChild("swirl_petal_2", CubeListBuilder.create().texOffs(13, 10).addBox(-0.5F, -1.0F, -2.5F, 1.0F, 2.0F, 5.0F), PartPose.offsetAndRotation(-1.75F, 1.0F, -2.75F, 1.1023F, -0.9126F, -0.7275F));
        orbitingFlames.addOrReplaceChild("swirl_petal_3", CubeListBuilder.create().texOffs(26, 10).addBox(-0.5F, -1.0F, -2.5F, 1.0F, 2.0F, 5.0F), PartPose.offsetAndRotation(1.5F, -1.0F, -2.75F, -3.0166F, -0.9126F, 2.4141F));
        orbitingFlames.addOrReplaceChild("swirl_petal_4", CubeListBuilder.create().texOffs(39, 10).addBox(-0.5F, -1.0F, -2.5F, 1.0F, 2.0F, 5.0F), PartPose.offsetAndRotation(3.25F, 1.0F, 0.0F, -2.6529F, 0.0F, -2.7227F));
        orbitingFlames.addOrReplaceChild("swirl_petal_5", CubeListBuilder.create().texOffs(52, 10).addBox(-0.5F, -1.0F, -2.5F, 1.0F, 2.0F, 5.0F), PartPose.offsetAndRotation(1.75F, -1.0F, 2.75F, 2.0392F, 0.9126F, 2.4141F));
        orbitingFlames.addOrReplaceChild("swirl_petal_6", CubeListBuilder.create().texOffs(0, 18).addBox(-0.5F, -1.0F, -2.5F, 1.0F, 2.0F, 5.0F), PartPose.offsetAndRotation(-1.75F, 1.0F, 2.75F, -0.125F, 0.9126F, -0.7275F));

        PartDefinition fissureFlames = root.addOrReplaceChild("fissure_flames", CubeListBuilder.create(), PartPose.ZERO);
        fissureFlames.addOrReplaceChild("flare_tongue_1", CubeListBuilder.create().texOffs(31, 0).addBox(-0.5F, -6.0F, -1.0F, 1.0F, 7.0F, 2.0F), PartPose.offsetAndRotation(-1.25F, 0.0F, -0.75F, -0.1276F, -0.3297F, -0.7468F));
        fissureFlames.addOrReplaceChild("flare_tongue_2", CubeListBuilder.create().texOffs(38, 0).addBox(-0.5F, -6.0F, -1.0F, 1.0F, 7.0F, 2.0F), PartPose.offsetAndRotation(0.75F, 0.0F, -1.25F, 1.7795F, 0.7674F, -1.1043F));
        fissureFlames.addOrReplaceChild("flare_tongue_3", CubeListBuilder.create().texOffs(45, 0).addBox(-0.5F, -6.0F, -1.0F, 1.0F, 7.0F, 2.0F), PartPose.offsetAndRotation(1.25F, 0.0F, 0.75F, 3.014F, 0.3297F, -2.3948F));
        fissureFlames.addOrReplaceChild("flare_tongue_4", CubeListBuilder.create().texOffs(52, 0).addBox(-0.5F, -6.0F, -1.0F, 1.0F, 7.0F, 2.0F), PartPose.offsetAndRotation(-0.75F, 0.0F, 1.25F, -1.3621F, -0.7674F, -2.0373F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createLightningStormOrbLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition core = root.addOrReplaceChild("core", CubeListBuilder.create(), PartPose.ZERO);
        core.addOrReplaceChild("core_spire", CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, -2.5F, -0.5F, 1.0F, 5.0F, 1.0F), PartPose.rotation(0.0F, -0.7854F, 0.0F));
        core.addOrReplaceChild("core_facet_a", CubeListBuilder.create().texOffs(5, 0).addBox(-1.5F, -1.5F, -0.5F, 3.0F, 3.0F, 1.0F), PartPose.rotation(-0.4887F, 0.5585F, 0.7854F));
        core.addOrReplaceChild("core_facet_b", CubeListBuilder.create().texOffs(14, 0).addBox(-0.5F, -1.5F, -1.5F, 1.0F, 3.0F, 3.0F), PartPose.rotation(0.5585F, -0.4887F, -0.7854F));

        PartDefinition orbitalA = root.addOrReplaceChild("orbital_a", CubeListBuilder.create()
                .texOffs(0, 8).addBox(-5.9F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.rotation(-0.3142F, 0.0F, 0.5934F));
        orbitalA.addOrReplaceChild("ring_a_2", CubeListBuilder.create().texOffs(12, 8).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.offsetAndRotation(-1.669F, 0.0F, 5.136F, 0.0F, 1.2566F, 0.0F));
        orbitalA.addOrReplaceChild("ring_a_3", CubeListBuilder.create().texOffs(24, 8).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.offsetAndRotation(4.369F, 0.0F, 3.174F, 0.0F, 2.5133F, 0.0F));
        orbitalA.addOrReplaceChild("ring_a_4", CubeListBuilder.create().texOffs(36, 8).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.offsetAndRotation(4.369F, 0.0F, -3.174F, 0.0F, 3.7699F, 0.0F));
        orbitalA.addOrReplaceChild("ring_a_5", CubeListBuilder.create().texOffs(48, 8).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.offsetAndRotation(-1.669F, 0.0F, -5.136F, 0.0F, 5.0265F, 0.0F));

        PartDefinition orbitalB = root.addOrReplaceChild("orbital_b", CubeListBuilder.create(), PartPose.rotation(0.384F, 0.0F, -0.6632F));
        orbitalB.addOrReplaceChild("ring_b_1", CubeListBuilder.create().texOffs(0, 15).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.offsetAndRotation(-5.016F, 0.0F, 3.644F, 0.0F, 0.6283F, 0.0F));
        orbitalB.addOrReplaceChild("ring_b_2", CubeListBuilder.create().texOffs(12, 15).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.offsetAndRotation(1.916F, 0.0F, 5.897F, 0.0F, 1.885F, 0.0F));
        orbitalB.addOrReplaceChild("ring_b_3", CubeListBuilder.create().texOffs(24, 15).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.offsetAndRotation(6.2F, 0.0F, 0.0F, 0.0F, 3.1416F, 0.0F));
        orbitalB.addOrReplaceChild("ring_b_4", CubeListBuilder.create().texOffs(36, 15).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.offsetAndRotation(1.916F, 0.0F, -5.897F, 0.0F, 4.3982F, 0.0F));
        orbitalB.addOrReplaceChild("ring_b_5", CubeListBuilder.create().texOffs(48, 15).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.offsetAndRotation(-5.016F, 0.0F, -3.644F, 0.0F, 5.6549F, 0.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createLightningUltimateLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition stormCore = root.addOrReplaceChild("storm_core", CubeListBuilder.create(), PartPose.ZERO);
        stormCore.addOrReplaceChild("core_needle", CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, -5.0F, -0.5F, 1.0F, 10.0F, 1.0F), PartPose.rotation(0.0F, -0.7854F, 0.0F));
        stormCore.addOrReplaceChild("core_diamond_a", CubeListBuilder.create().texOffs(5, 0).addBox(-1.5F, -2.5F, -0.5F, 3.0F, 5.0F, 1.0F), PartPose.rotation(-0.2793F, 0.6109F, 0.4189F));
        stormCore.addOrReplaceChild("core_diamond_b", CubeListBuilder.create().texOffs(14, 0).addBox(-0.5F, -2.5F, -1.5F, 1.0F, 5.0F, 3.0F), PartPose.rotation(0.3142F, -0.6109F, -0.384F));

        PartDefinition stormCrown = stormCore.addOrReplaceChild("storm_crown", CubeListBuilder.create(), PartPose.ZERO);
        stormCrown.addOrReplaceChild("crown_blade_1", CubeListBuilder.create().texOffs(0, 12).addBox(-0.5F, -6.5F, 0.5F, 1.0F, 7.0F, 3.0F), PartPose.rotation(-0.5934F, 0.0F, 0.0F));
        stormCrown.addOrReplaceChild("crown_blade_2", CubeListBuilder.create().texOffs(9, 12).addBox(-0.5F, -0.5F, 0.5F, 1.0F, 7.0F, 3.0F), PartPose.rotation(0.5934F, -1.0472F, 0.0F));
        stormCrown.addOrReplaceChild("crown_blade_3", CubeListBuilder.create().texOffs(18, 12).addBox(-0.5F, -6.5F, 0.5F, 1.0F, 7.0F, 3.0F), PartPose.rotation(-0.5934F, -2.0944F, 0.0F));
        stormCrown.addOrReplaceChild("crown_blade_4", CubeListBuilder.create().texOffs(27, 12).addBox(-0.5F, -0.5F, 0.5F, 1.0F, 7.0F, 3.0F), PartPose.rotation(0.5934F, -3.1416F, 0.0F));
        stormCrown.addOrReplaceChild("crown_blade_5", CubeListBuilder.create().texOffs(36, 12).addBox(-0.5F, -6.5F, 0.5F, 1.0F, 7.0F, 3.0F), PartPose.rotation(-0.5934F, -4.1888F, 0.0F));
        stormCrown.addOrReplaceChild("crown_blade_6", CubeListBuilder.create().texOffs(45, 12).addBox(-0.5F, -0.5F, 0.5F, 1.0F, 7.0F, 3.0F), PartPose.rotation(0.5934F, -5.236F, 0.0F));

        PartDefinition orbital = root.addOrReplaceChild("orbital", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-7.7F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.rotation(-0.2443F, 0.0F, -0.384F));
        orbital.addOrReplaceChild("orbital_arc_2", CubeListBuilder.create().texOffs(12, 24).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.offsetAndRotation(-3.6F, 0.0F, 6.235F, 0.0F, 1.0472F, 0.0F));
        orbital.addOrReplaceChild("orbital_arc_3", CubeListBuilder.create().texOffs(24, 24).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.offsetAndRotation(3.6F, 0.0F, 6.235F, 0.0F, 2.0944F, 0.0F));
        orbital.addOrReplaceChild("orbital_arc_4", CubeListBuilder.create().texOffs(36, 24).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.offsetAndRotation(7.2F, 0.0F, 0.0F, 0.0F, 3.1416F, 0.0F));
        orbital.addOrReplaceChild("orbital_arc_5", CubeListBuilder.create().texOffs(48, 24).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.offsetAndRotation(3.6F, 0.0F, -6.235F, 0.0F, 4.1888F, 0.0F));
        orbital.addOrReplaceChild("orbital_arc_6", CubeListBuilder.create().texOffs(0, 31).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F), PartPose.offsetAndRotation(-3.6F, 0.0F, -6.235F, 0.0F, 5.236F, 0.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createIceBlizzardWingLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition wingCore = root.addOrReplaceChild("wing_core", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 3.0F));
        wingCore.addOrReplaceChild("core_keel", CubeListBuilder.create().texOffs(44, 23).addBox(-1.0F, -1.0F, -4.0F, 2.0F, 2.0F, 6.0F), PartPose.rotation(0.0F, 0.0F, 0.7854F));

        PartDefinition wingAInner = root.addOrReplaceChild("wing_a_inner", CubeListBuilder.create(), PartPose.offset(-1.0F, 0.0F, 3.0F));
        wingAInner.addOrReplaceChild("la_feather_2", CubeListBuilder.create().texOffs(0, 23).addBox(-1.5F, -0.5F, -8.0F, 3.0F, 1.0F, 8.0F), PartPose.offsetAndRotation(-6.007F, -1.704F, 1.256F, -0.0873F, 0.3142F, 0.1047F));
        wingAInner.addOrReplaceChild("la_feather_1", CubeListBuilder.create().texOffs(0, 32).addBox(-1.5F, -0.5F, -6.0F, 3.0F, 1.0F, 6.0F), PartPose.offsetAndRotation(-2.215F, -0.72F, 0.581F, -0.0698F, 0.1396F, 0.1745F));
        wingAInner.addOrReplaceChild("la_spar_2", CubeListBuilder.create().texOffs(28, 39).addBox(-5.0F, -0.5F, -0.5F, 5.0F, 1.0F, 1.0F), PartPose.offsetAndRotation(-4.337F, -1.409F, 1.137F, 0.0F, 0.0698F, 0.1745F));
        wingAInner.addOrReplaceChild("la_spar_1", CubeListBuilder.create().texOffs(36, 32).addBox(-5.0F, -0.5F, -1.0F, 5.0F, 1.0F, 2.0F), PartPose.rotation(0.0F, 0.2443F, 0.3142F));

        PartDefinition wingAOuter = wingAInner.addOrReplaceChild("wing_a_outer", CubeListBuilder.create(), PartPose.offset(-8.955F, -2.223F, 1.465F));
        wingAOuter.addOrReplaceChild("la_feather_4", CubeListBuilder.create().texOffs(0, 12).addBox(-1.5F, -0.5F, -10.0F, 3.0F, 1.0F, 10.0F), PartPose.offsetAndRotation(-2.698F, 0.673F, -1.124F, -0.1222F, 0.8378F, -0.1745F));
        wingAOuter.addOrReplaceChild("la_feather_3", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -0.5F, -11.0F, 3.0F, 1.0F, 11.0F), PartPose.rotation(-0.1047F, 0.5585F, -0.0349F));
        wingAOuter.addOrReplaceChild("la_spar_3", CubeListBuilder.create().texOffs(0, 39).addBox(-6.0F, -0.5F, -0.5F, 6.0F, 1.0F, 1.0F), PartPose.rotation(0.0F, -0.384F, -0.2443F));

        PartDefinition wingBInner = root.addOrReplaceChild("wing_b_inner", CubeListBuilder.create(), PartPose.offset(1.0F, 0.0F, 3.0F));
        wingBInner.addOrReplaceChild("rb_feather_2", CubeListBuilder.create().texOffs(22, 23).addBox(-1.5F, -0.5F, -8.0F, 3.0F, 1.0F, 8.0F), PartPose.offsetAndRotation(6.007F, -1.704F, 1.256F, -0.0873F, -0.3142F, -0.1047F));
        wingBInner.addOrReplaceChild("rb_feather_1", CubeListBuilder.create().texOffs(18, 32).addBox(-1.5F, -0.5F, -6.0F, 3.0F, 1.0F, 6.0F), PartPose.offsetAndRotation(2.215F, -0.72F, 0.581F, -0.0698F, -0.1396F, -0.1745F));
        wingBInner.addOrReplaceChild("rb_spar_2", CubeListBuilder.create().texOffs(40, 39).addBox(0.0F, -0.5F, -0.5F, 5.0F, 1.0F, 1.0F), PartPose.offsetAndRotation(4.337F, -1.409F, 1.137F, 0.0F, -0.0698F, -0.1745F));
        wingBInner.addOrReplaceChild("rb_spar_1", CubeListBuilder.create().texOffs(50, 32).addBox(0.0F, -0.5F, -1.0F, 5.0F, 1.0F, 2.0F), PartPose.rotation(0.0F, -0.2443F, -0.3142F));

        PartDefinition wingBOuter = wingBInner.addOrReplaceChild("wing_b_outer", CubeListBuilder.create(), PartPose.offset(8.955F, -2.223F, 1.465F));
        wingBOuter.addOrReplaceChild("rb_feather_4", CubeListBuilder.create().texOffs(26, 12).addBox(-1.5F, -0.5F, -10.0F, 3.0F, 1.0F, 10.0F), PartPose.offsetAndRotation(2.698F, 0.673F, -1.124F, -0.1222F, -0.8378F, 0.1745F));
        wingBOuter.addOrReplaceChild("rb_feather_3", CubeListBuilder.create().texOffs(28, 0).addBox(-1.5F, -0.5F, -11.0F, 3.0F, 1.0F, 11.0F), PartPose.rotation(-0.1047F, -0.5585F, 0.0349F));
        wingBOuter.addOrReplaceChild("rb_spar_3", CubeListBuilder.create().texOffs(14, 39).addBox(0.0F, -0.5F, -0.5F, 6.0F, 1.0F, 1.0F), PartPose.rotation(0.0F, 0.384F, 0.2443F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createIceUltimateLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition centralSpire = root.addOrReplaceChild("central_spire", CubeListBuilder.create(), PartPose.ZERO);
        centralSpire.addOrReplaceChild("spire_tip", CubeListBuilder.create().texOffs(50, 0).addBox(-0.5F, -9.0F, -0.5F, 1.0F, 9.0F, 1.0F), PartPose.offsetAndRotation(0.0F, -17.0F, 0.0F, 0.0F, -1.0821F, 0.0F));
        centralSpire.addOrReplaceChild("spire_mid", CubeListBuilder.create().texOffs(30, 0).addBox(-1.0F, -9.0F, -1.0F, 2.0F, 9.0F, 2.0F), PartPose.offsetAndRotation(0.0F, -9.0F, 0.0F, 0.0F, -0.3142F, 0.0F));
        centralSpire.addOrReplaceChild("spire_base", CubeListBuilder.create().texOffs(18, 0).addBox(-1.5F, -10.0F, -1.5F, 3.0F, 10.0F, 3.0F), PartPose.rotation(0.0F, -0.7854F, 0.0F));

        PartDefinition innerCrown = root.addOrReplaceChild("inner_crown", CubeListBuilder.create(), PartPose.ZERO);
        innerCrown.addOrReplaceChild("prism_3", CubeListBuilder.create().texOffs(6, 0).addBox(-1.0F, -14.0F, -0.5F, 2.0F, 14.0F, 1.0F), PartPose.offsetAndRotation(0.402F, 0.0F, 1.236F, -1.6252F, 1.239F, -1.5164F));
        innerCrown.addOrReplaceChild("prism_2", CubeListBuilder.create().texOffs(12, 0).addBox(-1.0F, -13.0F, -0.5F, 2.0F, 13.0F, 1.0F), PartPose.offsetAndRotation(0.955F, 0.0F, -0.955F, 2.7989F, -0.3962F, -2.6727F));
        innerCrown.addOrReplaceChild("prism_1", CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, -15.0F, -0.5F, 2.0F, 15.0F, 1.0F), PartPose.offsetAndRotation(-1.32F, 0.0F, -0.281F, 0.0892F, -0.5071F, -0.4198F));

        PartDefinition outerCrown = root.addOrReplaceChild("outer_crown", CubeListBuilder.create(), PartPose.ZERO);
        outerCrown.addOrReplaceChild("buttress_2", CubeListBuilder.create().texOffs(44, 0).addBox(-1.0F, -9.0F, -0.5F, 2.0F, 9.0F, 1.0F), PartPose.offsetAndRotation(1.346F, 0.0F, 0.386F, -2.9359F, 0.5211F, -2.3593F));
        outerCrown.addOrReplaceChild("buttress_1", CubeListBuilder.create().texOffs(38, 0).addBox(-1.0F, -10.0F, -0.5F, 2.0F, 10.0F, 1.0F), PartPose.offsetAndRotation(-0.339F, 0.0F, -1.358F, 1.5927F, -0.9637F, -1.7715F));

        PartDefinition floatingShards = root.addOrReplaceChild("floating_shards", CubeListBuilder.create(), PartPose.offset(0.0F, -14.0F, 0.0F));
        floatingShards.addOrReplaceChild("shard_3", CubeListBuilder.create().texOffs(58, 0).addBox(-0.5F, -2.5F, -0.5F, 1.0F, 5.0F, 1.0F), PartPose.offsetAndRotation(-1.294F, -3.0F, 4.83F, -0.381F, 0.4766F, -0.2757F));
        floatingShards.addOrReplaceChild("shard_2", CubeListBuilder.create().texOffs(0, 16).addBox(-0.5F, -2.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(4.347F, -4.5F, -1.165F, 3.0638F, 0.5308F, -2.9278F));
        floatingShards.addOrReplaceChild("shard_1", CubeListBuilder.create().texOffs(54, 0).addBox(-0.5F, -2.5F, -0.5F, 1.0F, 5.0F, 1.0F), PartPose.offsetAndRotation(-3.677F, -2.0F, -3.085F, 1.0674F, -1.342F, -1.3001F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createIceLanceLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition shaft = root.addOrReplaceChild("shaft", CubeListBuilder.create().texOffs(18, 20).addBox(-0.5F, -0.5F, -12.0F, 1.0F, 1.0F, 6.0F), PartPose.ZERO);
        shaft.addOrReplaceChild("shaft_collar", CubeListBuilder.create()
                .texOffs(46, 20).addBox(-1.0F, -1.0F, -2.0F, 2.0F, 2.0F, 3.0F)
                .texOffs(0, 0).addBox(-0.5F, -0.5F, -9.0F, 1.0F, 1.0F, 10.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 3.0F, 0.0F, 0.0F, 0.7854F));

        PartDefinition spearhead = root.addOrReplaceChild("spearhead", CubeListBuilder.create()
                .texOffs(0, 20).addBox(-1.5F, -0.5F, 0.0F, 3.0F, 1.0F, 6.0F)
                .texOffs(0, 11).addBox(-0.5F, -1.5F, 0.0F, 1.0F, 3.0F, 6.0F), PartPose.offset(0.0F, 0.0F, 3.0F));
        spearhead.addOrReplaceChild("head_tip", CubeListBuilder.create().texOffs(32, 20).addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 6.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 5.0F, 0.0F, 0.0F, 0.7854F));

        PartDefinition guardFins = root.addOrReplaceChild("guard_fins", CubeListBuilder.create(), PartPose.ZERO);
        guardFins.addOrReplaceChild("fin_b", CubeListBuilder.create().texOffs(32, 11).addBox(0.0F, -0.5F, -7.0F, 2.0F, 1.0F, 7.0F), PartPose.offsetAndRotation(0.5F, 0.0F, 3.0F, 0.0F, -0.4189F, 0.0F));
        guardFins.addOrReplaceChild("fin_a", CubeListBuilder.create().texOffs(14, 11).addBox(-2.0F, -0.5F, -7.0F, 2.0F, 1.0F, 7.0F), PartPose.offsetAndRotation(-0.5F, 0.0F, 3.0F, 0.0F, 0.4189F, 0.0F));
        guardFins.addOrReplaceChild("fin_bot", CubeListBuilder.create().texOffs(38, 0).addBox(-0.5F, 0.0F, -7.0F, 1.0F, 2.0F, 7.0F), PartPose.offsetAndRotation(0.0F, 0.5F, 3.0F, 0.4189F, 0.0F, 0.0F));
        guardFins.addOrReplaceChild("fin_top", CubeListBuilder.create().texOffs(22, 0).addBox(-0.5F, -2.0F, -7.0F, 1.0F, 2.0F, 7.0F), PartPose.offsetAndRotation(0.0F, -0.5F, 3.0F, -0.4189F, 0.0F, 0.0F));

        PartDefinition frostShards = root.addOrReplaceChild("frost_shards", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, -5.0F));
        frostShards.addOrReplaceChild("wake_3", CubeListBuilder.create().texOffs(20, 27).addBox(-0.5F, -0.5F, -2.0F, 1.0F, 1.0F, 4.0F), PartPose.offsetAndRotation(0.0F, -2.7F, 0.5F, 0.1745F, 0.0F, 0.7854F));
        frostShards.addOrReplaceChild("wake_2", CubeListBuilder.create().texOffs(10, 27).addBox(-0.5F, -0.5F, -2.0F, 1.0F, 1.0F, 4.0F), PartPose.offsetAndRotation(-2.3F, 1.3F, 1.0F, -0.1396F, 0.1745F, 0.7854F));
        frostShards.addOrReplaceChild("wake_1", CubeListBuilder.create().texOffs(0, 27).addBox(-0.5F, -0.5F, -2.0F, 1.0F, 1.0F, 4.0F), PartPose.offsetAndRotation(2.3F, 1.3F, 0.0F, -0.1396F, -0.1745F, 0.7854F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createIceCrystalPillarLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition mainSpire = root.addOrReplaceChild("main_spire", CubeListBuilder.create(), PartPose.ZERO);
        mainSpire.addOrReplaceChild("pillar_tip", CubeListBuilder.create().texOffs(38, 0).addBox(-0.5F, -6.0F, -0.5F, 1.0F, 6.0F, 1.0F), PartPose.offsetAndRotation(0.0F, -13.0F, 0.0F, 0.0F, -1.0472F, 0.0F));
        mainSpire.addOrReplaceChild("pillar_mid", CubeListBuilder.create().texOffs(30, 0).addBox(-1.0F, -7.0F, -1.0F, 2.0F, 7.0F, 2.0F), PartPose.offsetAndRotation(0.0F, -7.0F, 0.0F, 0.0F, -0.3142F, 0.0F));
        mainSpire.addOrReplaceChild("pillar_base", CubeListBuilder.create().texOffs(6, 0).addBox(-1.5F, -8.0F, -1.5F, 3.0F, 8.0F, 3.0F), PartPose.rotation(0.0F, -0.7854F, 0.0F));

        PartDefinition sideSpires = root.addOrReplaceChild("side_spires", CubeListBuilder.create(), PartPose.ZERO);
        sideSpires.addOrReplaceChild("side_3", CubeListBuilder.create().texOffs(24, 0).addBox(-1.0F, -9.0F, -0.5F, 2.0F, 9.0F, 1.0F), PartPose.offsetAndRotation(0.208F, 0.0F, 1.182F, -1.3744F, 1.2027F, -1.2941F));
        sideSpires.addOrReplaceChild("side_2", CubeListBuilder.create().texOffs(18, 0).addBox(-1.0F, -10.0F, -0.5F, 2.0F, 10.0F, 1.0F), PartPose.offsetAndRotation(0.985F, 0.0F, -0.77F, 2.8516F, -0.3369F, -2.6763F));
        sideSpires.addOrReplaceChild("side_1", CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, -11.0F, -0.5F, 2.0F, 11.0F, 1.0F), PartPose.offsetAndRotation(-1.175F, 0.0F, -0.428F, 0.1604F, -0.5792F, -0.4678F));

        PartDefinition baseSpurs = root.addOrReplaceChild("base_spurs", CubeListBuilder.create(), PartPose.ZERO);
        baseSpurs.addOrReplaceChild("spur_3", CubeListBuilder.create().texOffs(46, 0).addBox(-0.5F, -6.0F, -0.5F, 1.0F, 6.0F, 1.0F), PartPose.offsetAndRotation(-0.985F, 0.0F, 0.77F, -0.3862F, 0.2808F, -0.6322F));
        baseSpurs.addOrReplaceChild("spur_2", CubeListBuilder.create().texOffs(50, 0).addBox(-0.5F, -5.0F, -0.5F, 1.0F, 5.0F, 1.0F), PartPose.offsetAndRotation(1.222F, 0.0F, 0.445F, -2.8762F, 0.5106F, -2.3073F));
        baseSpurs.addOrReplaceChild("spur_1", CubeListBuilder.create().texOffs(42, 0).addBox(-0.5F, -6.0F, -0.5F, 1.0F, 6.0F, 1.0F), PartPose.offsetAndRotation(-0.226F, 0.0F, -1.28F, 1.6254F, -0.9183F, -1.7743F));

        PartDefinition hoverSplinters = root.addOrReplaceChild("hover_splinters", CubeListBuilder.create(), PartPose.offset(0.0F, -11.0F, 0.0F));
        hoverSplinters.addOrReplaceChild("splinter_3", CubeListBuilder.create().texOffs(0, 12).addBox(-0.5F, -2.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(-1.386F, -1.8F, 3.431F, -0.3455F, 0.3588F, -0.2613F));
        hoverSplinters.addOrReplaceChild("splinter_2", CubeListBuilder.create().texOffs(58, 0).addBox(-0.5F, -2.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(3.367F, -3.0F, -0.473F, 3.0963F, 0.65F, -2.9096F));
        hoverSplinters.addOrReplaceChild("splinter_1", CubeListBuilder.create().texOffs(54, 0).addBox(-0.5F, -2.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(-2.314F, -1.2F, -2.758F, 1.8216F, -1.3239F, -2.035F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createIceGlacierChunkLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition glacierCore = root.addOrReplaceChild("glacier_core", CubeListBuilder.create(), PartPose.ZERO);
        glacierCore.addOrReplaceChild("core_b", CubeListBuilder.create().texOffs(12, 0).addBox(-2.0F, -2.0F, -1.5F, 4.0F, 4.0F, 3.0F), PartPose.rotation(0.384F, 0.6981F, 0.3491F));
        glacierCore.addOrReplaceChild("core_a", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -2.5F, -1.5F, 3.0F, 5.0F, 3.0F), PartPose.rotation(-0.3491F, -0.6109F, -0.2793F));

        PartDefinition upperCrest = root.addOrReplaceChild("upper_crest", CubeListBuilder.create(), PartPose.offset(0.0F, -3.0F, 0.0F));
        upperCrest.addOrReplaceChild("crest_b", CubeListBuilder.create().texOffs(6, 8).addBox(-1.0F, -5.0F, -0.5F, 2.0F, 5.0F, 1.0F), PartPose.offsetAndRotation(1.3F, 1.5F, 0.3F, -3.0117F, -0.0335F, -2.6372F));
        upperCrest.addOrReplaceChild("crest_a", CubeListBuilder.create().texOffs(0, 8).addBox(-1.0F, -5.0F, -0.5F, 2.0F, 5.0F, 1.0F), PartPose.offsetAndRotation(-1.3F, 1.5F, 0.0F, 0.1346F, -0.4383F, -0.5319F));
        upperCrest.addOrReplaceChild("crest_tip", CubeListBuilder.create().texOffs(12, 8).addBox(-0.5F, -5.0F, -0.5F, 1.0F, 5.0F, 1.0F), PartPose.offsetAndRotation(0.0F, -2.5F, 0.0F, -0.1047F, 0.2618F, -0.1396F));
        upperCrest.addOrReplaceChild("crest_main", CubeListBuilder.create().texOffs(26, 0).addBox(-1.0F, -4.5F, -1.0F, 2.0F, 5.0F, 2.0F), PartPose.offsetAndRotation(0.0F, 1.0F, 0.0F, -0.1047F, -0.5236F, -0.1396F));

        PartDefinition lowerFangs = root.addOrReplaceChild("lower_fangs", CubeListBuilder.create(), PartPose.offset(0.0F, 3.0F, 0.0F));
        lowerFangs.addOrReplaceChild("fang_b", CubeListBuilder.create().texOffs(24, 8).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 5.0F, 1.0F), PartPose.offsetAndRotation(1.3F, -1.5F, -0.5F, 0.2443F, 0.5236F, -0.3491F));
        lowerFangs.addOrReplaceChild("fang_a", CubeListBuilder.create().texOffs(20, 8).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 5.0F, 1.0F), PartPose.offsetAndRotation(-1.3F, -1.5F, 0.3F, -0.2094F, -0.3491F, 0.3142F));
        lowerFangs.addOrReplaceChild("fang_tip", CubeListBuilder.create().texOffs(16, 8).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 5.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 2.5F, 0.0F, 0.0F, -0.2618F, 0.0F));
        lowerFangs.addOrReplaceChild("fang_main", CubeListBuilder.create().texOffs(34, 0).addBox(-1.0F, -0.5F, -1.0F, 2.0F, 5.0F, 2.0F), PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, 0.0F, -0.7854F, 0.0F));

        PartDefinition outerPlates = root.addOrReplaceChild("outer_plates", CubeListBuilder.create(), PartPose.ZERO);
        outerPlates.addOrReplaceChild("plate_3", CubeListBuilder.create().texOffs(54, 0).addBox(-0.5F, -2.5F, -1.0F, 1.0F, 5.0F, 2.0F), PartPose.offsetAndRotation(0.427F, -0.7F, 4.881F, -0.841F, 1.1935F, -0.7797F));
        outerPlates.addOrReplaceChild("plate_2", CubeListBuilder.create().texOffs(48, 0).addBox(-0.5F, -2.5F, -1.0F, 1.0F, 5.0F, 2.0F), PartPose.offsetAndRotation(4.014F, 0.0F, -2.811F, 2.9781F, -0.2402F, -2.8717F));
        outerPlates.addOrReplaceChild("plate_1", CubeListBuilder.create().texOffs(42, 0).addBox(-0.5F, -2.5F, -1.0F, 1.0F, 5.0F, 2.0F), PartPose.offsetAndRotation(-4.441F, 0.7F, -2.071F, 0.162F, -0.7639F, -0.3668F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createIceFrostOrbLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition orbCore = root.addOrReplaceChild("orb_core", CubeListBuilder.create(), PartPose.ZERO);
        orbCore.addOrReplaceChild("core_oct_c", CubeListBuilder.create().texOffs(8, 7).addBox(-2.5F, -1.0F, -1.0F, 5.0F, 2.0F, 2.0F), PartPose.rotation(-0.7854F, 0.0F, 0.0F));
        orbCore.addOrReplaceChild("core_oct_b", CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, -2.5F, -1.0F, 2.0F, 5.0F, 2.0F), PartPose.rotation(0.0F, -0.7854F, 0.0F));
        orbCore.addOrReplaceChild("core_oct_a", CubeListBuilder.create().texOffs(8, 0).addBox(-1.5F, -1.5F, -1.5F, 3.0F, 3.0F, 3.0F), PartPose.rotation(-0.7854F, -0.7854F, 0.0F));

        PartDefinition frostFins = root.addOrReplaceChild("frost_fins", CubeListBuilder.create()
                .texOffs(20, 0).addBox(-0.5F, -1.0F, -5.0F, 1.0F, 2.0F, 4.0F)
                .texOffs(30, 0).addBox(-0.5F, -1.0F, 1.0F, 1.0F, 2.0F, 4.0F)
                .texOffs(22, 7).addBox(1.0F, -1.0F, -0.5F, 4.0F, 2.0F, 1.0F)
                .texOffs(32, 7).addBox(-5.0F, -1.0F, -0.5F, 4.0F, 2.0F, 1.0F), PartPose.ZERO);
        frostFins.addOrReplaceChild("fin_poles", CubeListBuilder.create()
                .texOffs(4, 7).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F)
                .texOffs(0, 7).addBox(-0.5F, -7.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 1.5F, 0.0F, 0.0F, -0.7854F, 0.0F));

        PartDefinition frostRing = root.addOrReplaceChild("frost_ring", CubeListBuilder.create(), PartPose.ZERO);
        frostRing.addOrReplaceChild("shield_4", CubeListBuilder.create().texOffs(58, 0).addBox(-0.5F, -2.0F, -1.0F, 1.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(-3.818F, 0.5F, 3.818F, -1.0544F, 0.7474F, -0.3852F));
        frostRing.addOrReplaceChild("shield_3", CubeListBuilder.create().texOffs(52, 0).addBox(-0.5F, -2.0F, -1.0F, 1.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(3.818F, -0.5F, 3.818F, 2.6251F, 0.7474F, -2.7563F));
        frostRing.addOrReplaceChild("shield_2", CubeListBuilder.create().texOffs(46, 0).addBox(-0.5F, -2.0F, -1.0F, 1.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(3.818F, 0.5F, -3.818F, 2.0872F, -0.7474F, -2.7563F));
        frostRing.addOrReplaceChild("shield_1", CubeListBuilder.create().texOffs(40, 0).addBox(-0.5F, -2.0F, -1.0F, 1.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(-3.818F, -0.5F, -3.818F, -0.5164F, -0.7474F, -0.3852F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createFireUltimateLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition core = root.addOrReplaceChild("core", CubeListBuilder.create(), PartPose.ZERO);
        core.addOrReplaceChild("core_diamond", CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, -2.0F, -1.0F, 2.0F, 4.0F, 2.0F), PartPose.rotation(-0.6109F, -0.7854F, 0.6109F));
        core.addOrReplaceChild("core_star_a", CubeListBuilder.create().texOffs(9, 0).addBox(-1.5F, -2.5F, -0.5F, 3.0F, 5.0F, 1.0F), PartPose.rotation(0.0F, -0.7854F, 0.7854F));
        core.addOrReplaceChild("core_star_b", CubeListBuilder.create().texOffs(18, 0).addBox(-0.5F, -2.5F, -1.5F, 1.0F, 5.0F, 3.0F), PartPose.rotation(-0.7854F, -0.7854F, 0.0F));

        PartDefinition flameCrown = core.addOrReplaceChild("flame_crown", CubeListBuilder.create(), PartPose.ZERO);
        flameCrown.addOrReplaceChild("crown_tongue_1", CubeListBuilder.create().texOffs(27, 0).addBox(-0.5F, -9.0F, -1.5F, 1.0F, 10.0F, 3.0F), PartPose.offsetAndRotation(-1.35F, 1.5F, -0.36F, -0.1655F, -0.2162F, -0.6096F));
        flameCrown.addOrReplaceChild("crown_tongue_2", CubeListBuilder.create().texOffs(36, 0).addBox(-0.5F, -9.0F, -1.5F, 1.0F, 10.0F, 3.0F), PartPose.offsetAndRotation(0.36F, 1.5F, -1.35F, 1.7034F, -0.9287F, -1.9371F));
        flameCrown.addOrReplaceChild("crown_tongue_3", CubeListBuilder.create().texOffs(45, 0).addBox(-0.5F, -9.0F, -1.5F, 1.0F, 10.0F, 3.0F), PartPose.offsetAndRotation(1.35F, 1.5F, 0.36F, 2.9761F, 0.2162F, -2.5319F));
        flameCrown.addOrReplaceChild("crown_tongue_4", CubeListBuilder.create().texOffs(54, 0).addBox(-0.5F, -9.0F, -1.5F, 1.0F, 10.0F, 3.0F), PartPose.offsetAndRotation(-0.36F, 1.5F, 1.35F, -1.4382F, 0.9287F, -1.2045F));

        PartDefinition orbital = root.addOrReplaceChild("orbital", CubeListBuilder.create(), PartPose.ZERO);
        orbital.addOrReplaceChild("orbital_petal_1", CubeListBuilder.create().texOffs(0, 14).addBox(-0.5F, -6.0F, -1.5F, 1.0F, 8.0F, 3.0F), PartPose.offsetAndRotation(-5.6F, 2.5F, 0.0F, -0.4538F, 0.0F, -0.7679F));
        orbital.addOrReplaceChild("orbital_petal_2", CubeListBuilder.create().texOffs(9, 14).addBox(-0.5F, -6.0F, -1.5F, 1.0F, 8.0F, 3.0F), PartPose.offsetAndRotation(-2.8F, 0.5F, -4.85F, 0.229F, -0.8706F, -0.8161F));
        orbital.addOrReplaceChild("orbital_petal_3", CubeListBuilder.create().texOffs(18, 14).addBox(-0.5F, -6.0F, -1.5F, 1.0F, 8.0F, 3.0F), PartPose.offsetAndRotation(2.8F, 2.5F, -4.85F, 1.8104F, -0.6725F, -2.0485F));
        orbital.addOrReplaceChild("orbital_petal_4", CubeListBuilder.create().texOffs(27, 14).addBox(-0.5F, -6.0F, -1.5F, 1.0F, 8.0F, 3.0F), PartPose.offsetAndRotation(5.6F, 0.5F, 0.0F, 2.6878F, 0.0F, -2.6529F));
        orbital.addOrReplaceChild("orbital_petal_5", CubeListBuilder.create().texOffs(36, 14).addBox(-0.5F, -6.0F, -1.5F, 1.0F, 8.0F, 3.0F), PartPose.offsetAndRotation(2.8F, 2.5F, 4.85F, -2.718F, 0.6725F, -2.0485F));
        orbital.addOrReplaceChild("orbital_petal_6", CubeListBuilder.create().texOffs(45, 14).addBox(-0.5F, -6.0F, -1.5F, 1.0F, 8.0F, 3.0F), PartPose.offsetAndRotation(-2.8F, 0.5F, 4.85F, -1.1366F, 0.8706F, -0.8161F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void renderModelPart(
            ModelPart root, PoseStack poseStack, VertexConsumer buf, int packedLight,
            float r, float g, float b, float a
    ) {
        poseStack.pushPose();
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        root.render(poseStack, buf, packedLight, OverlayTexture.NO_OVERLAY, r, g, b, a);
        poseStack.popPose();
    }

    public static final class FireCometBoltModel {
        private final ModelPart root;
        private final ModelPart cometCore;
        private final ModelPart cometFlares;
        private final ModelPart flameCrown;
        private final ModelPart flameTail;

        public FireCometBoltModel(ModelPart root) {
            this.root = root;
            this.cometCore = root.getChild("comet_core");
            this.cometFlares = root.getChild("comet_flares");
            this.flameCrown = root.getChild("flame_crown");
            this.flameTail = root.getChild("flame_tail");
        }

        public void pose(float age, float spinRad, float flareRad, float recoil) {
            this.root.resetPose();
            this.cometCore.resetPose();
            this.cometFlares.resetPose();
            this.flameCrown.resetPose();
            this.flameTail.resetPose();

            this.root.zRot = spinRad * 0.65F;
            float corePulse = 1.0F + 0.06F * Mth.sin(age * 1.8F);
            this.cometCore.z += recoil;
            this.cometCore.xScale = corePulse;
            this.cometCore.yScale = corePulse;
            this.cometCore.zScale = corePulse;

            float flareSpread = 1.0F + flareRad * 0.45F;
            this.cometFlares.z += recoil * 0.75F;
            this.cometFlares.zRot = -spinRad * 0.35F;
            this.cometFlares.xScale = flareSpread;
            this.cometFlares.yScale = flareSpread;

            float crownFlare = 1.0F + flareRad * 0.85F + 0.07F * Mth.sin(age * 3.6F);
            this.flameCrown.zRot = spinRad * 0.85F;
            this.flameCrown.xScale = crownFlare;
            this.flameCrown.yScale = crownFlare;
            this.flameCrown.zScale = 0.94F + 0.12F * Mth.cos(age * 3.1F);

            float tailStretch = 0.92F + 0.14F * Mth.sin(age * 2.8F);
            this.flameTail.zRot = -spinRad * 1.45F;
            this.flameTail.zScale = tailStretch;
            this.flameTail.xScale = 0.95F + 0.08F * Mth.cos(age * 3.4F);
            this.flameTail.yScale = this.flameTail.xScale;
        }

        public void render(
                PoseStack poseStack, VertexConsumer buf, int packedLight,
                float r, float g, float b, float a
        ) {
            renderModelPart(this.root, poseStack, buf, packedLight, r, g, b, a);
        }
    }

    public static final class FireMagmaPillarModel {
        private final ModelPart root;
        private final ModelPart flameCore;
        private final ModelPart risingFlames;
        private final ModelPart flameSpiral;
        private final ModelPart eruptionEmbers;

        public FireMagmaPillarModel(ModelPart root) {
            this.root = root;
            this.flameCore = root.getChild("flame_core");
            this.risingFlames = root.getChild("rising_flames");
            this.flameSpiral = root.getChild("flame_spiral");
            this.eruptionEmbers = root.getChild("eruption_embers");
        }

        public void poseErupt(float age, float eruptTicks, float outScale, float vibrationRad) {
            this.root.resetPose();
            this.flameCore.resetPose();
            this.risingFlames.resetPose();
            this.flameSpiral.resetPose();
            this.eruptionEmbers.resetPose();

            float coreGrow = DragonMath.easeOutBack(Mth.clamp(age / Math.max(1.0F, eruptTicks), 0.0F, 1.0F)) * outScale;
            float shellGrow = DragonMath.easeOutBack(Mth.clamp((age - eruptTicks * 0.12F) / Math.max(1.0F, eruptTicks * 0.92F), 0.0F, 1.0F)) * outScale;
            float flameGrow = DragonMath.easeOutCubic(Mth.clamp((age - eruptTicks * 0.18F) / Math.max(1.0F, eruptTicks * 0.88F), 0.0F, 1.0F)) * outScale;
            float emberGrow = DragonMath.easeOutBack(Mth.clamp((age - eruptTicks * 0.28F) / Math.max(1.0F, eruptTicks * 0.90F), 0.0F, 1.0F)) * outScale;

            float coreClamped = Math.max(0.001F, coreGrow);
            float corePulse = 0.96F + 0.06F * Mth.sin(age * 2.4F);
            this.flameCore.yScale = coreClamped;
            this.flameCore.xScale = (0.62F + 0.38F * Math.min(1.0F, coreClamped)) * corePulse;
            this.flameCore.zScale = this.flameCore.xScale;
            this.flameCore.zRot = vibrationRad;

            float shellClamped = Math.max(0.001F, shellGrow);
            this.risingFlames.yScale = shellClamped;
            this.risingFlames.xScale = 0.65F + 0.35F * Math.min(1.0F, shellClamped);
            this.risingFlames.zScale = this.risingFlames.xScale;
            this.risingFlames.zRot = -vibrationRad * 0.80F;

            float flameClamped = Math.max(0.001F, flameGrow);
            float flamePulse = 0.94F + 0.10F * Mth.sin(age * 3.8F);
            this.flameSpiral.yScale = flameClamped * (0.96F + 0.08F * Mth.cos(age * 3.2F));
            this.flameSpiral.xScale = flameClamped * flamePulse;
            this.flameSpiral.zScale = flameClamped * flamePulse;
            this.flameSpiral.yRot = age * 0.22F;

            float emberClamped = Math.max(0.001F, emberGrow);
            this.eruptionEmbers.y = -13.0F * coreClamped + Mth.sin(age * 0.32F) * 0.70F;
            this.eruptionEmbers.yRot = -age * 0.16F;
            this.eruptionEmbers.xScale = emberClamped;
            this.eruptionEmbers.yScale = emberClamped;
            this.eruptionEmbers.zScale = emberClamped;
        }

        public void render(
                PoseStack poseStack, VertexConsumer buf, int packedLight,
                float r, float g, float b, float a
        ) {
            renderModelPart(this.root, poseStack, buf, packedLight, r, g, b, a);
        }
    }

    public static final class FireFlameWaveModel {
        private final ModelPart root;
        private final ModelPart flameCrest;
        private final ModelPart wingLeft;
        private final ModelPart wingRight;
        private final ModelPart emberBase;

        public FireFlameWaveModel(ModelPart root) {
            this.root = root;
            this.flameCrest = root.getChild("flame_crest");
            this.wingLeft = root.getChild("wing_left");
            this.wingRight = root.getChild("wing_right");
            this.emberBase = root.getChild("ember_base");
        }

        public void pose(float age, float wingSweepRad, float bankRad) {
            this.root.resetPose();
            this.flameCrest.resetPose();
            this.wingLeft.resetPose();
            this.wingRight.resetPose();
            this.emberBase.resetPose();

            float flicker = Mth.sin(age * 4.2F) * 0.07F;
            this.root.zRot = bankRad;
            this.flameCrest.z += Mth.cos(age * 3.8F) * 0.22F;
            this.flameCrest.zScale = 0.96F + 0.09F * Mth.sin(age * 4.6F);

            this.wingLeft.yRot -= wingSweepRad;
            this.wingLeft.zRot += flicker;
            this.wingRight.yRot += wingSweepRad;
            this.wingRight.zRot -= flicker;

            this.emberBase.z -= 0.18F + 0.24F * Mth.sin(age * 3.4F);
            this.emberBase.y += Mth.cos(age * 4.8F) * 0.16F;
        }

        public void render(
                PoseStack poseStack, VertexConsumer buf, int packedLight,
                float r, float g, float b, float a
        ) {
            renderModelPart(this.root, poseStack, buf, packedLight, r, g, b, a);
        }
    }

    public static final class FireSolarOrbModel {
        private final ModelPart root;
        private final ModelPart solarCore;
        private final ModelPart emberRingInner;
        private final ModelPart outerFlames;

        public FireSolarOrbModel(ModelPart root) {
            this.root = root;
            this.solarCore = root.getChild("solar_core");
            this.emberRingInner = root.getChild("orbital_ember_ring");
            this.outerFlames = root.getChild("outer_flames");
        }

        public void pose(float age, float speedMul, float corePulse, float ringSpread) {
            this.root.resetPose();
            this.solarCore.resetPose();
            this.emberRingInner.resetPose();
            this.outerFlames.resetPose();

            float s = age * speedMul;
            float pulse = corePulse * (1.0F + 0.05F * Mth.sin(age * 2.2F));
            this.solarCore.y += Mth.sin(age * 0.42F) * 0.55F;
            this.solarCore.yRot = s * 0.16F;
            this.solarCore.xRot = s * 0.11F;
            this.solarCore.xScale = pulse;
            this.solarCore.yScale = pulse;
            this.solarCore.zScale = pulse;

            this.emberRingInner.yRot = -s * 0.26F;
            this.emberRingInner.zRot = 0.36F + Mth.sin(age * 0.18F) * 0.12F;
            this.emberRingInner.xScale = ringSpread;
            this.emberRingInner.yScale = ringSpread;
            this.emberRingInner.zScale = ringSpread;

            float outerScale = ringSpread * 1.05F;
            this.outerFlames.xRot = s * 0.22F;
            this.outerFlames.yRot = 0.68F + s * 0.16F;
            this.outerFlames.xScale = outerScale;
            this.outerFlames.yScale = outerScale;
            this.outerFlames.zScale = outerScale;
        }

        public void render(
                PoseStack poseStack, VertexConsumer buf, int packedLight,
                float r, float g, float b, float a
        ) {
            renderModelPart(this.root, poseStack, buf, packedLight, r, g, b, a);
        }
    }

    public static final class FireMagmaMeteorModel {
        private final ModelPart root;
        private final ModelPart fireHeart;
        private final ModelPart orbitingFlames;
        private final ModelPart fissureFlames;

        public FireMagmaMeteorModel(ModelPart root) {
            this.root = root;
            this.fireHeart = root.getChild("fire_heart");
            this.orbitingFlames = root.getChild("orbiting_flames");
            this.fissureFlames = root.getChild("fissure_flames");
        }

        public void pose(float age, float shudderX, float shudderY, float flareScale) {
            this.root.resetPose();
            this.fireHeart.resetPose();
            this.orbitingFlames.resetPose();
            this.fissureFlames.resetPose();

            float heartPulse = 1.0F + 0.05F * Mth.sin(age * 1.9F);
            this.fireHeart.y += Mth.sin(age * 0.48F) * 0.48F;
            this.fireHeart.xScale = heartPulse;
            this.fireHeart.yScale = heartPulse;
            this.fireHeart.zScale = heartPulse;

            this.orbitingFlames.yRot = -age * 0.12F;
            this.orbitingFlames.x = shudderX;
            this.orbitingFlames.y = shudderY;
            this.orbitingFlames.xScale = flareScale;
            this.orbitingFlames.yScale = flareScale;
            this.orbitingFlames.zScale = flareScale;

            float flameFlare = flareScale * (0.94F + 0.12F * Mth.sin(age * 3.8F));
            this.fissureFlames.yRot = age * 0.09F;
            this.fissureFlames.xScale = flameFlare;
            this.fissureFlames.yScale = flameFlare;
            this.fissureFlames.zScale = flameFlare;
        }

        public void render(
                PoseStack poseStack, VertexConsumer buf, int packedLight,
                float r, float g, float b, float a
        ) {
            renderModelPart(this.root, poseStack, buf, packedLight, r, g, b, a);
        }
    }

    public static final class LightningStormOrbModel {
        private final ModelPart root;
        private final ModelPart core;
        private final ModelPart orbitalA;
        private final ModelPart orbitalB;

        public LightningStormOrbModel(ModelPart root) {
            this.root = root;
            this.core = root.getChild("core");
            this.orbitalA = root.getChild("orbital_a");
            this.orbitalB = root.getChild("orbital_b");
        }

        public void pose(float age, float speedMul, float corePulse) {
            this.root.resetPose();
            this.core.resetPose();
            this.orbitalA.resetPose();
            this.orbitalB.resetPose();

            float s = age * speedMul;
            float crackle = Mth.sin(age * 10.2F) * 0.12F;

            this.core.yRot = s * 0.24F;
            this.core.xRot = -s * 0.18F;
            this.core.x = crackle;
            this.core.y = Mth.cos(age * 0.52F) * 0.48F + Mth.cos(age * 11.8F) * 0.12F;
            this.core.xScale = corePulse;
            this.core.yScale = corePulse;
            this.core.zScale = corePulse;

            this.orbitalA.yRot = s * 0.42F;
            this.orbitalA.zRot += Mth.sin(age * 0.34F) * 0.08F;

            this.orbitalB.yRot = -s * 0.52F;
            this.orbitalB.zRot += Mth.cos(age * 0.38F) * 0.08F;
        }

        public void render(
                PoseStack poseStack, VertexConsumer buf, int packedLight,
                float r, float g, float b, float a
        ) {
            renderModelPart(this.root, poseStack, buf, packedLight, r, g, b, a);
        }
    }

    public static final class LightningUltimateModel {
        private final ModelPart root;
        private final ModelPart stormCore;
        private final ModelPart stormCrown;
        private final ModelPart orbital;

        public LightningUltimateModel(ModelPart root) {
            this.root = root;
            this.stormCore = root.getChild("storm_core");
            this.stormCrown = this.stormCore.getChild("storm_crown");
            this.orbital = root.getChild("orbital");
        }

        public void poseCharge(float age, float chargeT) {
            this.root.resetPose();
            this.stormCore.resetPose();
            this.stormCrown.resetPose();
            this.orbital.resetPose();

            float speed = 0.14F + 0.24F * chargeT;
            float corePulse = 1.0F + 0.08F * Mth.sin(age * 1.4F) + 0.10F * chargeT * Mth.sin(age * 5.8F);
            this.stormCore.yRot = age * speed;
            this.stormCore.xRot = -age * speed * 0.35F;
            this.stormCore.xScale = corePulse;
            this.stormCore.yScale = corePulse;
            this.stormCore.zScale = corePulse;

            float crownSpread = 0.94F + 0.16F * chargeT + 0.04F * Mth.sin(age * 4.2F);
            this.stormCrown.yRot = age * speed * 0.45F;
            this.stormCrown.xScale = crownSpread;
            this.stormCrown.yScale = crownSpread;
            this.stormCrown.zScale = crownSpread;

            float orbitScale = 1.08F - 0.12F * chargeT;
            this.orbital.yRot = -age * (0.28F + 0.38F * chargeT);
            this.orbital.xScale = orbitScale;
            this.orbital.yScale = orbitScale;
            this.orbital.zScale = orbitScale;
        }

        public void poseStrike(float age, float strikeOut) {
            this.root.resetPose();
            this.stormCore.resetPose();
            this.stormCrown.resetPose();
            this.orbital.resetPose();

            float corePulse = (1.06F + 0.10F * Mth.sin(age * 4.8F)) * (0.45F + 0.55F * strikeOut);
            this.stormCore.yRot = age * 0.36F;
            this.stormCore.xRot = age * 0.18F;
            this.stormCore.xScale = corePulse;
            this.stormCore.yScale = corePulse;
            this.stormCore.zScale = corePulse;

            float crownScale = (1.08F + 0.08F * Mth.sin(age * 5.2F)) * (0.50F + 0.50F * strikeOut);
            this.stormCrown.yRot = age * 0.28F;
            this.stormCrown.xScale = crownScale;
            this.stormCrown.yScale = crownScale;
            this.stormCrown.zScale = crownScale;

            float orbitScale = 0.55F + 0.55F * strikeOut;
            this.orbital.yRot = -age * 0.62F;
            this.orbital.xScale = orbitScale;
            this.orbital.yScale = orbitScale;
            this.orbital.zScale = orbitScale;
        }

        public void render(
                PoseStack poseStack, VertexConsumer buf, int packedLight,
                float r, float g, float b, float a
        ) {
            renderModelPart(this.root, poseStack, buf, packedLight, r, g, b, a);
        }
    }

    public static final class FireUltimateModel {
        private final ModelPart root;
        private final ModelPart core;
        private final ModelPart flameCrown;
        private final ModelPart orbital;

        public FireUltimateModel(ModelPart root) {
            this.root = root;
            this.core = root.getChild("core");
            this.flameCrown = this.core.getChild("flame_crown");
            this.orbital = root.getChild("orbital");
        }

        public void pose(float age, float chargeT, float pinchT) {
            this.root.resetPose();
            this.core.resetPose();
            this.flameCrown.resetPose();
            this.orbital.resetPose();

            float spin = age * (0.045F + 0.085F * chargeT);
            float corePulse = 1.0F + 0.05F * Mth.sin(age * 0.42F) + 0.10F * pinchT * Mth.sin(age * 3.2F);
            this.core.yRot = spin * 0.70F;
            this.core.xRot = spin * 0.42F;
            this.core.xScale = corePulse;
            this.core.yScale = corePulse;
            this.core.zScale = corePulse;

            float crownSpread = Mth.lerp(pinchT, 1.02F + 0.12F * chargeT, 0.84F) * (0.96F + 0.06F * Mth.sin(age * 2.8F));
            this.flameCrown.yRot = spin * 0.35F;
            this.flameCrown.xRot = 0.14F * Mth.sin(age * 0.08F);
            this.flameCrown.zRot = 0.10F * Mth.cos(age * 0.07F);
            this.flameCrown.xScale = crownSpread;
            this.flameCrown.yScale = crownSpread;
            this.flameCrown.zScale = crownSpread;

            float strain = 0.06F + 0.20F * chargeT + 0.24F * pinchT;
            float orbitScale = Mth.lerp(pinchT, 1.12F - 0.08F * chargeT, 0.80F);
            this.orbital.yRot = -spin * 1.15F;
            this.orbital.zRot = 0.22F + 0.12F * Mth.sin(age * 0.11F);
            this.orbital.x = Mth.sin(age * 3.1F) * strain;
            this.orbital.y = Mth.cos(age * 2.7F) * strain;
            this.orbital.xScale = orbitScale;
            this.orbital.yScale = orbitScale;
            this.orbital.zScale = orbitScale;
        }

        public void render(
                PoseStack poseStack, VertexConsumer buf, int packedLight,
                float r, float g, float b, float a
        ) {
            renderModelPart(this.root, poseStack, buf, packedLight, r, g, b, a);
        }
    }

    public static final class IceBlizzardWingModel {
        private final ModelPart root;
        private final ModelPart wingCore;
        private final ModelPart wingAInner;
        private final ModelPart wingAOuter;
        private final ModelPart wingBInner;
        private final ModelPart wingBOuter;

        public IceBlizzardWingModel(ModelPart root) {
            this.root = root;
            this.wingCore = root.getChild("wing_core");
            this.wingAInner = root.getChild("wing_a_inner");
            this.wingAOuter = this.wingAInner.getChild("wing_a_outer");
            this.wingBInner = root.getChild("wing_b_inner");
            this.wingBOuter = this.wingBInner.getChild("wing_b_outer");
        }

        public void pose(float age, float flapRad, float sweepRad, float bankRad) {
            this.root.resetPose();
            this.wingCore.resetPose();
            this.wingAInner.resetPose();
            this.wingAOuter.resetPose();
            this.wingBInner.resetPose();
            this.wingBOuter.resetPose();

            float whip = Mth.sin(age * 0.46F - 0.75F) * 0.12F;
            this.root.zRot = bankRad;
            this.wingCore.y += Mth.sin(age * 0.36F) * 0.20F;
            float fold = 0.85F * (1.0F - DragonMath.smoothstep(1.0F, 5.0F, age));
            this.wingAInner.zRot = -flapRad;
            this.wingAInner.yRot = -sweepRad;
            this.wingAOuter.zRot = -flapRad * 0.65F - whip;
            this.wingAOuter.yRot = -sweepRad * 0.55F + fold;

            this.wingBInner.zRot = flapRad;
            this.wingBInner.yRot = sweepRad;
            this.wingBOuter.zRot = flapRad * 0.65F + whip;
            this.wingBOuter.yRot = sweepRad * 0.55F - fold;
        }

        public void render(
                PoseStack poseStack, VertexConsumer buf, int packedLight,
                float r, float g, float b, float a
        ) {
            renderModelPart(this.root, poseStack, buf, packedLight, r, g, b, a);
        }
    }

    public static final class IceUltimateModel {
        private final ModelPart root;
        private final ModelPart centralSpire;
        private final ModelPart innerCrown;
        private final ModelPart outerCrown;
        private final ModelPart floatingShards;

        public IceUltimateModel(ModelPart root) {
            this.root = root;
            this.centralSpire = root.getChild("central_spire");
            this.innerCrown = root.getChild("inner_crown");
            this.outerCrown = root.getChild("outer_crown");
            this.floatingShards = root.getChild("floating_shards");
        }

        public void poseDescent(float age, float formT, float fallT) {
            this.root.resetPose();
            this.centralSpire.resetPose();
            this.innerCrown.resetPose();
            this.outerCrown.resetPose();
            this.floatingShards.resetPose();

            float tremble = fallT * 0.045F;
            float innerSpread = Mth.lerp(formT, 0.55F, 1.00F);
            float outerSpread = Mth.lerp(formT, 0.45F, 1.00F);

            this.centralSpire.zRot = Mth.sin(age * 4.2F) * tremble;
            this.centralSpire.xRot = Mth.cos(age * 3.8F) * tremble;

            this.innerCrown.xScale = innerSpread;
            this.innerCrown.yScale = innerSpread;
            this.innerCrown.zScale = innerSpread;
            this.innerCrown.yRot = age * 0.025F;

            this.outerCrown.xScale = outerSpread;
            this.outerCrown.yScale = outerSpread;
            this.outerCrown.zScale = outerSpread;
            this.outerCrown.yRot = -age * 0.020F;

            float haloScale = Mth.lerp(fallT, 1.12F, 0.90F);
            this.floatingShards.y += Mth.sin(age * 0.22F) * 0.65F;
            this.floatingShards.yRot = age * (0.09F + 0.18F * fallT);
            this.floatingShards.xScale = haloScale;
            this.floatingShards.yScale = haloScale;
            this.floatingShards.zScale = haloScale;
        }

        public void poseErupt(float age, float eruptTicks, float outScale, float vibrationRad) {
            this.root.resetPose();
            this.centralSpire.resetPose();
            this.innerCrown.resetPose();
            this.outerCrown.resetPose();
            this.floatingShards.resetPose();

            float mainGrow = DragonMath.easeOutBack(Mth.clamp(age / Math.max(1.0F, eruptTicks), 0.0F, 1.0F)) * outScale;
            float innerGrow = DragonMath.easeOutBack(Mth.clamp((age - 1.5F) / Math.max(1.0F, eruptTicks * 0.92F), 0.0F, 1.0F)) * outScale;
            float outerGrow = DragonMath.easeOutCubic(Mth.clamp((age - 3.0F) / Math.max(1.0F, eruptTicks * 0.85F), 0.0F, 1.0F)) * outScale;
            float shardGrow = DragonMath.easeOutBack(Mth.clamp((age - 4.5F) / Math.max(1.0F, eruptTicks * 0.90F), 0.0F, 1.0F)) * outScale;

            float mainClamped = Math.max(0.001F, mainGrow);
            this.centralSpire.yScale = mainClamped;
            this.centralSpire.xScale = 0.65F + 0.35F * Math.min(1.0F, mainClamped);
            this.centralSpire.zScale = this.centralSpire.xScale;
            this.centralSpire.zRot = vibrationRad;

            float innerClamped = Math.max(0.001F, innerGrow);
            this.innerCrown.yScale = innerClamped;
            this.innerCrown.xScale = 0.60F + 0.40F * Math.min(1.0F, innerClamped);
            this.innerCrown.zScale = this.innerCrown.xScale;
            this.innerCrown.yRot = age * 0.035F;
            this.innerCrown.zRot = -vibrationRad * 0.7F;

            float outerClamped = Math.max(0.001F, outerGrow);
            this.outerCrown.yRot = -age * 0.022F;
            this.outerCrown.xScale = outerClamped;
            this.outerCrown.yScale = outerClamped;
            this.outerCrown.zScale = outerClamped;

            float shardClamped = Math.max(0.001F, shardGrow);
            this.floatingShards.y = -14.0F * mainClamped + Mth.sin(age * 0.16F) * 0.85F;
            this.floatingShards.yRot = age * 0.08F;
            this.floatingShards.xScale = shardClamped;
            this.floatingShards.yScale = shardClamped;
            this.floatingShards.zScale = shardClamped;
        }

        public void render(
                PoseStack poseStack, VertexConsumer buf, int packedLight,
                float r, float g, float b, float a
        ) {
            renderModelPart(this.root, poseStack, buf, packedLight, r, g, b, a);
        }
    }

    public static final class IceLanceModel {
        private final ModelPart root;
        private final ModelPart spearhead;
        private final ModelPart guardFins;
        private final ModelPart frostShards;

        public IceLanceModel(ModelPart root) {
            this.root = root;
            this.spearhead = root.getChild("spearhead");
            this.guardFins = root.getChild("guard_fins");
            this.frostShards = root.getChild("frost_shards");
        }

        public void pose(float age, float spinRad, float flareRad, float recoil) {
            this.root.resetPose();
            this.spearhead.resetPose();
            this.guardFins.resetPose();
            this.frostShards.resetPose();

            this.root.zRot = spinRad;
            this.spearhead.z += recoil;

            float finSpread = 1.0F + flareRad * 0.65F;
            this.guardFins.xScale = finSpread;
            this.guardFins.yScale = finSpread;

            float wakePulse = 0.94F + 0.08F * Mth.sin(age * 1.4F);
            this.frostShards.zRot = -spinRad * 1.85F;
            this.frostShards.xScale = wakePulse;
            this.frostShards.yScale = wakePulse;
        }

        public void render(
                PoseStack poseStack, VertexConsumer buf, int packedLight,
                float r, float g, float b, float a
        ) {
            renderModelPart(this.root, poseStack, buf, packedLight, r, g, b, a);
        }
    }

    public static final class IceCrystalPillarModel {
        private final ModelPart root;
        private final ModelPart mainSpire;
        private final ModelPart sideSpires;
        private final ModelPart baseSpurs;
        private final ModelPart hoverSplinters;

        public IceCrystalPillarModel(ModelPart root) {
            this.root = root;
            this.mainSpire = root.getChild("main_spire");
            this.sideSpires = root.getChild("side_spires");
            this.baseSpurs = root.getChild("base_spurs");
            this.hoverSplinters = root.getChild("hover_splinters");
        }

        public void poseErupt(float age, float eruptTicks, float outScale, float vibrationRad) {
            this.root.resetPose();
            this.mainSpire.resetPose();
            this.sideSpires.resetPose();
            this.baseSpurs.resetPose();
            this.hoverSplinters.resetPose();

            float mainGrow = DragonMath.easeOutBack(Mth.clamp(age / Math.max(1.0F, eruptTicks), 0.0F, 1.0F)) * outScale;
            float sideGrow = DragonMath.easeOutBack(Mth.clamp((age - 1.5F) / Math.max(1.0F, eruptTicks * 0.90F), 0.0F, 1.0F)) * outScale;
            float spurGrow = DragonMath.easeOutCubic(Mth.clamp((age - 3.0F) / Math.max(1.0F, eruptTicks * 0.85F), 0.0F, 1.0F)) * outScale;

            float mainClamped = Math.max(0.001F, mainGrow);
            this.mainSpire.yScale = mainClamped;
            this.mainSpire.xScale = 0.62F + 0.38F * Math.min(1.0F, mainClamped);
            this.mainSpire.zScale = this.mainSpire.xScale;
            this.mainSpire.zRot = vibrationRad;

            float sideClamped = Math.max(0.001F, sideGrow);
            this.sideSpires.yScale = sideClamped;
            this.sideSpires.xScale = 0.60F + 0.40F * Math.min(1.0F, sideClamped);
            this.sideSpires.zScale = this.sideSpires.xScale;
            this.sideSpires.zRot = -vibrationRad * 0.75F;

            float spurClamped = Math.max(0.001F, spurGrow);
            this.baseSpurs.xScale = spurClamped;
            this.baseSpurs.yScale = spurClamped;
            this.baseSpurs.zScale = spurClamped;

            this.hoverSplinters.y = -11.0F * mainClamped + Mth.sin(age * 0.22F) * 0.55F;
            this.hoverSplinters.yRot = age * 0.11F;
            this.hoverSplinters.xScale = spurClamped;
            this.hoverSplinters.yScale = spurClamped;
            this.hoverSplinters.zScale = spurClamped;
        }

        public void render(
                PoseStack poseStack, VertexConsumer buf, int packedLight,
                float r, float g, float b, float a
        ) {
            renderModelPart(this.root, poseStack, buf, packedLight, r, g, b, a);
        }
    }

    public static final class IceGlacierChunkModel {
        private final ModelPart root;
        private final ModelPart upperCrest;
        private final ModelPart lowerFangs;
        private final ModelPart outerPlates;

        public IceGlacierChunkModel(ModelPart root) {
            this.root = root;
            this.upperCrest = root.getChild("upper_crest");
            this.lowerFangs = root.getChild("lower_fangs");
            this.outerPlates = root.getChild("outer_plates");
        }

        public void pose(float age, float shudderX, float shudderY, float plateSpread) {
            this.root.resetPose();
            this.upperCrest.resetPose();
            this.lowerFangs.resetPose();
            this.outerPlates.resetPose();

            this.upperCrest.x += shudderX * 0.65F;
            this.upperCrest.y += shudderY * 0.65F;
            this.lowerFangs.x -= shudderX * 0.55F;
            this.lowerFangs.y -= shudderY * 0.55F;

            float spread = plateSpread * (1.0F + 0.04F * Mth.sin(age * 0.35F));
            this.upperCrest.yRot = -age * 0.045F;
            this.lowerFangs.y += Mth.sin(age * 0.55F) * 0.42F;
            this.outerPlates.yRot = age * 0.075F;
            this.outerPlates.xScale = spread;
            this.outerPlates.yScale = spread;
            this.outerPlates.zScale = spread;
        }

        public void render(
                PoseStack poseStack, VertexConsumer buf, int packedLight,
                float r, float g, float b, float a
        ) {
            renderModelPart(this.root, poseStack, buf, packedLight, r, g, b, a);
        }
    }

    public static final class IceFrostOrbModel {
        private final ModelPart root;
        private final ModelPart orbCore;
        private final ModelPart frostFins;
        private final ModelPart frostRing;

        public IceFrostOrbModel(ModelPart root) {
            this.root = root;
            this.orbCore = root.getChild("orb_core");
            this.frostFins = root.getChild("frost_fins");
            this.frostRing = root.getChild("frost_ring");
        }

        public void pose(float age, float spinSpeed, float pulse, float ringSpread) {
            this.root.resetPose();
            this.orbCore.resetPose();
            this.frostFins.resetPose();
            this.frostRing.resetPose();

            float s = Math.max(0.01F, pulse);
            this.orbCore.xScale = s;
            this.orbCore.yScale = s;
            this.orbCore.zScale = s;
            this.orbCore.yRot = age * 0.09F * spinSpeed;
            this.orbCore.xRot = age * 0.05F * spinSpeed;

            this.frostFins.yRot = -age * 0.06F * spinSpeed;
            this.frostFins.xScale = s;
            this.frostFins.yScale = s;
            this.frostFins.zScale = s;

            float ring = Math.max(0.01F, ringSpread * (1.0F + 0.05F * Mth.sin(age * 0.45F)));
            this.frostRing.yRot = -age * 0.14F * spinSpeed;
            this.frostRing.zRot = Mth.sin(age * 0.18F) * 0.16F;
            this.frostRing.xScale = ring;
            this.frostRing.yScale = ring;
            this.frostRing.zScale = ring;
        }

        public void render(
                PoseStack poseStack, VertexConsumer buf, int packedLight,
                float r, float g, float b, float a
        ) {
            renderModelPart(this.root, poseStack, buf, packedLight, r, g, b, a);
        }
    }
}
