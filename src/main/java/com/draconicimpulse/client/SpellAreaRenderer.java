package com.draconicimpulse.client;

import com.draconicimpulse.client.particle.DragonFireSparkParticle;
import com.draconicimpulse.compat.irons.client.MagicMesh;
import com.draconicimpulse.compat.irons.spell.SpellVfx;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.DragonSpellEntity;
import com.draconicimpulse.network.S2CSpellAreaPacket;
import com.draconicimpulse.network.S2CSpellAreaPacket.Shape;
import com.draconicimpulse.particle.ModParticles;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import java.util.ArrayDeque;
import java.util.Deque;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class SpellAreaRenderer {
    private static final Deque<Pulse> ACTIVE = new ArrayDeque<>();
    private static long particleTick;
    private static int particles;

    private record Pulse(S2CSpellAreaPacket area, long born, int life, float floor) {
    }

    private SpellAreaRenderer() {
    }

    static void clear() {
        ACTIVE.clear();
        particles = 0;
    }

    public static void add(S2CSpellAreaPacket area) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || !level.dimension().location().equals(area.dimension())) {
            return;
        }
        Vec3 center = area.end();
        boolean segment = area.shape() == Shape.SEGMENT;
        float floor = 0.0F;
        if (!segment || area.element() == DragonSpellEntity.ELEMENT_LIGHTNING) {
            BlockHitResult hit = level.clip(new ClipContext(center.add(0.0D, 0.5D, 0.0D),
                    center.subtract(0.0D, Math.min(12.0D, area.radius()), 0.0D),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() == HitResult.Type.BLOCK) {
                floor = (float) (hit.getLocation().y - center.y);
            }
            floor += 0.085F;
        }
        if (ACTIVE.size() >= 128) {
            ACTIVE.removeFirst();
        }
        int life = switch (area.shape()) {
            case SEGMENT -> 3;
            case BAND -> 2;
            default -> 10;
        };
        ACTIVE.addLast(new Pulse(area, level.getGameTime(), life, floor));
        if (!segment || area.element() == DragonSpellEntity.ELEMENT_LIGHTNING) {
            burst(level, area, segment ? 2 : area.shape() == Shape.BAND ? 3 : 12);
        }
    }

    private static void burst(ClientLevel level, S2CSpellAreaPacket area, int count) {
        if (particleTick != level.getGameTime()) {
            particleTick = level.getGameTime();
            particles = 0;
        }
        Vec3 p = area.end();
        if (Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(p) > 9216.0D) {
            return;
        }
        for (int i = 0; i < count && particles < 72; i++, particles++) {
            float angle = level.random.nextFloat() * Mth.TWO_PI;
            double x = Mth.cos(angle);
            double z = Mth.sin(angle);
            double r = area.shape() == Shape.BAND ? area.radius() : level.random.nextDouble() * Math.min(1.5D, area.radius() * 0.4D);
            double speed = 0.12D + level.random.nextDouble() * 0.24D;
            double lift = 0.18D + level.random.nextDouble() * 0.25D;
            boolean ice = area.element() == DragonSpellEntity.ELEMENT_ICE;
            boolean fire = area.element() == DragonSpellEntity.ELEMENT_FIRE;
            boolean smoke = !ice && i % 4 == 1;
            ParticleOptions type = ice ? ((i & 1) == 0 ? SpellVfx.PACKED_ICE_SHARDS : SpellVfx.BLUE_ICE_SHARDS)
                    : smoke ? (fire ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE)
                    : fire ? ModParticles.DRAGON_FIRE_SPARK.get() : ParticleTypes.ELECTRIC_SPARK;
            if (smoke) {
                speed *= 0.15D;
                lift *= 0.4D;
            }
            Particle particle = Minecraft.getInstance().particleEngine.createParticle(type,
                    p.x + x * r, p.y + 0.22D, p.z + z * r, x * speed, lift, z * speed);
            if (particle != null) {
                if (particle instanceof DragonFireSparkParticle spark) {
                    spark.asEmber();
                }
                particle.setParticleSpeed(x * speed, lift, z * speed);
                particle.setLifetime((fire || ice ? 12 : 5) + level.random.nextInt(4));
            }
        }
    }

    static void enqueue(ClientLevel level, float partialTick) {
        long now = level.getGameTime();
        ACTIVE.removeIf(p -> now - p.born < 0 || now - p.born >= p.life
                || !p.area.dimension().equals(level.dimension().location()));
        for (Pulse pulse : ACTIVE) {
            Vec3 origin = pulse.area.start();
            float age = now - pulse.born + partialTick;
            int element = pulse.area.element();
            int light = element == DragonSpellEntity.ELEMENT_ICE
                    ? MagicMesh.packMinLight(LevelRenderer.getLightColor(level, BlockPos.containing(origin)), 12)
                    : LightTexture.FULL_BRIGHT;
            float time = now % 1200L + partialTick;
            DragonPostVfxRenderer.enqueue(origin.x, origin.y, origin.z,
                    (pose, buffers) -> draw(pulse, age, time, light, pose, buffers));
        }
    }

    private static void draw(Pulse pulse, float age, float time, int light, PoseStack pose, MultiBufferSource buffers) {
        S2CSpellAreaPacket area = pulse.area;
        VertexConsumer buf = buffers.getBuffer(DraconicRenderTypes.magicTranslucent(MagicMesh.TEX_MAGIC_BEAM, area.element()));
        float radius = (float) area.radius();
        boolean segment = area.shape() == Shape.SEGMENT;
        boolean band = area.shape() == Shape.BAND;
        float alpha = 1.0F - DragonMath.smoothstep(age / pulse.life);
        float open = age / Math.min(4.0F, pulse.life * 0.4F);
        float size = radius * DragonMath.easeOutBack(open);
        float opacity = alpha * DragonMath.smoothstep(open);
        float[] color = MagicMesh.getPrimaryRgb(area.element());
        int seed = area.start().hashCode() ^ (int) area.tick();
        int phase = (int) ((area.tick() + Mth.floor(age)) >> 1);
        Vec3 axis = area.end().subtract(area.start());
        if (area.element() == DragonSpellEntity.ELEMENT_LIGHTNING) {
            Vector3f center = axis.toVector3f();
            for (Vec3 target : area.targets()) {
                MagicMesh.emitJaggedBolt(pose, buf, center, target.subtract(area.start()).toVector3f(),
                        0.105F, Math.min(1.4F, radius * 0.22F), 8, 2, seed ^ target.hashCode(), phase, alpha);
            }
            if (segment) {
                pose.pushPose();
                pose.translate(axis.x, axis.y, axis.z);
                rim(pose, buf, area, light, radius * DragonMath.easeOutCubic(age / 1.5F), pulse.floor, age, color, alpha);
                pose.popPose();
            }
            int rays = segment || band ? 3 : 8;
            for (int i = 0; i < rays; i++) {
                float a = Mth.TWO_PI * (i + DragonMath.hash01(seed + phase, i)) / rays;
                Vector3f edge = new Vector3f(center).add(radius * Mth.cos(a), pulse.floor, radius * Mth.sin(a));
                MagicMesh.emitJaggedBolt(pose, buf, center, edge, 0.09F, Math.min(1.6F, radius * 0.18F),
                        8, 2, seed + i, phase, alpha);
            }
        }
        if (segment) {
            float length = (float) axis.length();
            if (length > 0.001F) {
                pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), axis.toVector3f()));
            }
            for (int i = 0; i < 4; i++) {
                float a = i * Mth.HALF_PI;
                Vector3f start = new Vector3f(radius * Mth.cos(a), 0.0F, radius * Mth.sin(a));
                Vector3f end = new Vector3f(start).add(0.0F, length, 0.0F);
                if (area.element() == DragonSpellEntity.ELEMENT_LIGHTNING) {
                    MagicMesh.emitJaggedBolt(pose, buf, start, end, 0.07F, radius * 0.22F,
                            8, 2, seed + i, phase, alpha);
                } else {
                    MagicMesh.emitCrossedRibbonSeg(buf, pose.last().pose(), pose.last().normal(), start, end,
                            0.05F, 0.0F, length, color[0], color[1], color[2], 0.42F * alpha, false, light);
                }
            }
            rim(pose, buf, area, light, radius, 0.0F, age, color, alpha);
            rim(pose, buf, area, light, radius, length, age, color, alpha);
            MagicMesh.emitCircle(pose, buffers, area.element(), size, 0.0F, time, 1.5F, opacity * 0.48F);
            MagicMesh.emitCircle(pose, buffers, area.element(), size, length, time, -1.5F, opacity * 0.48F);
        } else {
            float reach = band ? radius : radius * DragonMath.easeOutCubic(age / 4.0F);
            rim(pose, buf, area, light, reach, pulse.floor, age, color, alpha);
            if (area.innerRadius() > 0.0D) {
                rim(pose, buf, area, light, (float) area.innerRadius(), pulse.floor, age, color, alpha * 0.65F);
            }
            if (area.shape() != Shape.BOX) {
                MagicMesh.emitCircle(pose, buffers, area.element(), size, pulse.floor + 0.018F,
                        time, 1.5F, opacity * (band ? 0.44F : 0.72F));
            }
        }
    }

    private static void rim(PoseStack pose, VertexConsumer buf, S2CSpellAreaPacket area, int light, float radius,
                            float y, float age, float[] color, float alpha) {
        boolean square = area.shape() == Shape.BOX;
        boolean fire = area.element() == DragonSpellEntity.ELEMENT_FIRE;
        boolean broken = area.element() == DragonSpellEntity.ELEMENT_LIGHTNING;
        int steps = square ? 4 : Mth.clamp(Mth.ceil(radius * 4.0F), 24, 96);
        float width = Math.min(radius, fire ? 0.38F : 0.14F);
        PoseStack.Pose frame = pose.last();
        for (int i = 0; i < steps; i++) {
            if (broken && (i + Mth.floor(age * 0.5F)) % 5 == 0) {
                continue;
            }
            float a = Mth.TWO_PI * i / steps;
            float b = Mth.TWO_PI * (i + 1) / steps;
            float x0 = square ? (i < 2 ? 1.0F : -1.0F) : Mth.cos(a);
            float z0 = square ? (i == 0 || i == 3 ? -1.0F : 1.0F) : Mth.sin(a);
            float x1 = square ? -z0 : Mth.cos(b);
            float z1 = square ? x0 : Mth.sin(b);
            float inner = radius - width;
            float crest = fire ? 0.36F + 0.24F * Mth.sin(3.0F * age + i * 2.4F) : 0.06F;
            MagicMesh.emitQuad(buf, frame.pose(), frame.normal(),
                    x0 * inner, y + crest, z0 * inner, 0.0F, 0.0F,
                    x0 * radius, y, z0 * radius, 1.0F, 0.0F,
                    x1 * radius, y, z1 * radius, 1.0F, 1.0F,
                    x1 * inner, y + crest, z1 * inner, 0.0F, 1.0F,
                    color[0], color[1], color[2], alpha, false, false, light);
        }
    }
}
