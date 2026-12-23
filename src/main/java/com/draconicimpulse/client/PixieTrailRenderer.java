package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, value = Dist.CLIENT)
public final class PixieTrailRenderer {
    private static final ResourceLocation RIBBON_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/wind_trail.png");

    private static final int RING_CAPACITY = 20;
    private static final float MAX_POINT_AGE = 15.0F;
    private static final double MIN_PUSH_DIST_SQR = 0.00025D;
    private static final double MAX_JUMP_DIST_SQR = 16.0D;
    private static final int MAX_GLINTS_PER_PIXIE = 3;

    private static final Map<Integer, PixieTrailState> TRAILS = new HashMap<>();
    private static ClientLevel lastLevel;
    private static long tickCounter;

    private static final float OUTER_SHADER_BLOOM = 0.36F;
    private static final float CORE_SHADER_BLOOM = 0.46F;
    private static float activeShaderBloom = OUTER_SHADER_BLOOM;

    private static final Vec3[] SCRATCH_POS = new Vec3[RING_CAPACITY + 1];
    private static final float[] SCRATCH_AGE = new float[RING_CAPACITY + 1];

    private PixieTrailRenderer() {
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clearAll();
    }

    public static void clearAll() {
        TRAILS.clear();
        lastLevel = null;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            if (!TRAILS.isEmpty() || lastLevel != null) {
                clearAll();
            }
            return;
        }
        if (level != lastLevel) {
            TRAILS.clear();
            lastLevel = level;
        }
        if (mc.isPaused()) {
            return;
        }
        if (!DraconicImpulseConfig.isPixieCustomTrailEnabled()) {
            if (!TRAILS.isEmpty()) {
                TRAILS.clear();
            }
            return;
        }

        tickCounter++;

        for (Entity entity : level.entitiesForRendering()) {
            TamableAnimal pixie = IafCompat.asPixie(entity);
            if (pixie == null) {
                continue;
            }
            if (!pixie.isAlive() || pixie.isRemoved()) {
                TRAILS.remove(pixie.getId());
                continue;
            }

            PixieTrailState state = TRAILS.get(pixie.getId());
            boolean flying = !IafCompat.pixie(pixie).iaf$isPixieSitting();

            if (flying) {
                if (state == null) {
                    state = new PixieTrailState(pixie.getRandom());
                    TRAILS.put(pixie.getId(), state);
                }
                state.lastSeenTick = tickCounter;
                state.colorIndex = IafCompat.pixie(pixie).iaf$getColor();
                state.tickGlints();

                Vec3 anchor = new Vec3(pixie.getX(), pixie.getY() + 0.34D, pixie.getZ());
                boolean moved = state.ring.pushIfMoved(anchor);
                state.ring.advanceAges(moved ? 1.0F : 1.45F);

                if (moved) {
                    state.trySpawnGlint(anchor, pixie.getRandom());
                }
            } else if (state != null) {
                state.lastSeenTick = tickCounter;
                state.ring.advanceAges(1.8F);
                state.tickGlints();
                if (state.isEmpty()) {
                    TRAILS.remove(pixie.getId());
                }
            }
        }

        if (!TRAILS.isEmpty()) {
            Iterator<Map.Entry<Integer, PixieTrailState>> it = TRAILS.entrySet().iterator();
            while (it.hasNext()) {
                PixieTrailState state = it.next().getValue();
                if (tickCounter - state.lastSeenTick > 1L) {
                    state.ring.advanceAges(1.8F);
                    state.tickGlints();
                }
                if (state.isEmpty()) {
                    it.remove();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (!DraconicImpulseConfig.isPixieCustomTrailEnabled() || TRAILS.isEmpty()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }

        float partialTick = mc.getPartialTick();
        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        Vector3f camLeft = camera.getLeftVector();
        Vector3f camUp = camera.getUpVector();
        Vec3 rightVec = new Vec3(-camLeft.x(), -camLeft.y(), -camLeft.z());
        Vec3 upVec = new Vec3(camUp.x(), camUp.y(), camUp.z());

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        try {
            PoseStack.Pose pose = poseStack.last();
            Matrix4f matrix = pose.pose();
            Matrix3f normalMatrix = pose.normal();

            RenderType outerType = DraconicRenderTypes.translucentVfx(RIBBON_TEXTURE);
            RenderType coreType = DraconicRenderTypes.emissiveVfx(RIBBON_TEXTURE);

            activeShaderBloom = OUTER_SHADER_BLOOM;
            VertexConsumer outerBuf = bufferSource.getBuffer(outerType);
            for (Map.Entry<Integer, PixieTrailState> entry : TRAILS.entrySet()) {
                PixieTrailState state = entry.getValue();
                if (state.ring.size < 2) {
                    continue;
                }
                Vec3 liveHead = resolveLiveHead(level, entry.getKey(), partialTick);
                float[] rgb = IafCompat.getPixieColorRgb(state.colorIndex);
                emitRibbon(outerBuf, matrix, normalMatrix, camPos, state.ring, liveHead, partialTick,
                        0.046F, 0.48F, rgb[0], rgb[1], rgb[2]);
            }

            activeShaderBloom = CORE_SHADER_BLOOM;
            VertexConsumer coreBuf = bufferSource.getBuffer(coreType);
            for (Map.Entry<Integer, PixieTrailState> entry : TRAILS.entrySet()) {
                PixieTrailState state = entry.getValue();
                float[] rgb = IafCompat.getPixieColorRgb(state.colorIndex);
                float cr = Mth.lerp(0.55F, rgb[0], 1.0F);
                float cg = Mth.lerp(0.55F, rgb[1], 1.0F);
                float cb = Mth.lerp(0.55F, rgb[2], 1.0F);

                if (state.ring.size >= 2) {
                    Vec3 liveHead = resolveLiveHead(level, entry.getKey(), partialTick);
                    emitRibbon(coreBuf, matrix, normalMatrix, camPos, state.ring, liveHead, partialTick,
                            0.017F, 0.58F, cr, cg, cb);
                }

                for (int i = 0; i < state.glints.size(); i++) {
                    emitGlint(coreBuf, matrix, normalMatrix, camPos, rightVec, upVec,
                            state.glints.get(i), partialTick, cr, cg, cb);
                }
            }

            bufferSource.endBatch(outerType);
            if (coreType != outerType) {
                bufferSource.endBatch(coreType);
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static Vec3 resolveLiveHead(ClientLevel level, int entityId, float partialTick) {
        TamableAnimal pixie = IafCompat.asPixie(level.getEntity(entityId));
        if (pixie != null && pixie.isAlive() && !IafCompat.pixie(pixie).iaf$isPixieSitting()) {
            return pixie.getPosition(partialTick).add(0.0D, 0.34D, 0.0D);
        }
        return null;
    }

    private static void emitRibbon(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            Vec3 camPos,
            TrailRing ring,
            Vec3 liveHead,
            float partialTick,
            float baseHalfWidth,
            float maxAlpha,
            float r, float g, float b
    ) {
        int count = 0;
        if (liveHead != null) {
            TrailSample newest = ring.getFromNewest(0);
            if (newest != null && liveHead.distanceToSqr(newest.pos) > 1.0E-5D && liveHead.distanceToSqr(newest.pos) < MAX_JUMP_DIST_SQR) {
                SCRATCH_POS[count] = liveHead;
                SCRATCH_AGE[count] = 0.0F;
                count++;
            }
        }
        for (int i = 0; i < ring.size && count < SCRATCH_POS.length; i++) {
            TrailSample s = ring.getFromNewest(i);
            float age = s.age + partialTick;
            if (age >= MAX_POINT_AGE) {
                break;
            }
            SCRATCH_POS[count] = s.pos;
            SCRATCH_AGE[count] = age;
            count++;
        }
        if (count < 2) {
            return;
        }

        Vec3 prevSide = null;
        for (int i = 0; i < count - 1; i++) {
            Vec3 p0 = SCRATCH_POS[i];
            Vec3 p1 = SCRATCH_POS[i + 1];
            if (p0.distanceToSqr(p1) > MAX_JUMP_DIST_SQR) {
                prevSide = null;
                continue;
            }

            Vec3 tan0 = (i == 0) ? p0.subtract(p1) : SCRATCH_POS[i - 1].subtract(p1);
            Vec3 tan1 = (i + 2 < count) ? p0.subtract(SCRATCH_POS[i + 2]) : p0.subtract(p1);

            Vec3 side0 = computeBillboardSide(tan0, p0, camPos, prevSide);
            Vec3 side1 = computeBillboardSide(tan1, p1, camPos, side0);
            prevSide = side1;

            float t0 = Mth.clamp(SCRATCH_AGE[i] / MAX_POINT_AGE, 0.0F, 1.0F);
            float t1 = Mth.clamp(SCRATCH_AGE[i + 1] / MAX_POINT_AGE, 0.0F, 1.0F);

            float a0 = computeRibbonAlpha(t0) * maxAlpha;
            float a1 = computeRibbonAlpha(t1) * maxAlpha;
            if (a0 < 0.004F && a1 < 0.004F) {
                continue;
            }

            double w0 = baseHalfWidth * (1.0F - t0 * 0.80F);
            double w1 = baseHalfWidth * (1.0F - t1 * 0.80F);

            Vec3 l0 = p0.subtract(side0.scale(w0));
            Vec3 r0 = p0.add(side0.scale(w0));
            Vec3 l1 = p1.subtract(side1.scale(w1));
            Vec3 r1 = p1.add(side1.scale(w1));

            emitVertex(buf, matrix, normalMatrix, l0, camPos, r, g, b, a0, t0, 0.0F);
            emitVertex(buf, matrix, normalMatrix, r0, camPos, r, g, b, a0, t0, 1.0F);
            emitVertex(buf, matrix, normalMatrix, r1, camPos, r, g, b, a1, t1, 1.0F);
            emitVertex(buf, matrix, normalMatrix, l1, camPos, r, g, b, a1, t1, 0.0F);
        }
    }

    private static void emitGlint(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            Vec3 camPos,
            Vec3 camRight,
            Vec3 camUp,
            Glint glint,
            float partialTick,
            float r, float g, float b
    ) {
        float age = Mth.lerp(partialTick, glint.prevAge, glint.age);
        float t = Mth.clamp(age / glint.maxAge, 0.0F, 1.0F);
        if (t <= 0.0F || t >= 1.0F) {
            return;
        }

        float env = Mth.sin(t * Mth.PI) * (1.0F - t * 0.35F);
        float twinkle = 0.84F + 0.16F * Mth.sin(age * 0.55F + glint.phase);
        float alpha = env * twinkle * 0.72F;
        if (alpha < 0.01F) {
            return;
        }

        Vec3 center = new Vec3(
                Mth.lerp(partialTick, glint.prevX, glint.x),
                Mth.lerp(partialTick, glint.prevY, glint.y),
                Mth.lerp(partialTick, glint.prevZ, glint.z)
        );

        double len = glint.radius * (0.65F + 0.35F * env);
        double thick = len * 0.28D;

        emitStarRay(buf, matrix, normalMatrix, center, camPos, camRight.scale(len), camUp.scale(thick), r, g, b, alpha);
        emitStarRay(buf, matrix, normalMatrix, center, camPos, camUp.scale(len), camRight.scale(thick), r, g, b, alpha);
    }

    private static void emitStarRay(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            Vec3 center,
            Vec3 camPos,
            Vec3 axisLong,
            Vec3 axisThin,
            float r, float g, float b, float alpha
    ) {
        Vec3 a = center.subtract(axisLong);
        Vec3 bPos = center.add(axisThin);
        Vec3 c = center.add(axisLong);
        Vec3 d = center.subtract(axisThin);

        emitVertex(buf, matrix, normalMatrix, a, camPos, r, g, b, 0.0F, 0.0F, 0.5F);
        emitVertex(buf, matrix, normalMatrix, bPos, camPos, r, g, b, alpha, 0.5F, 0.5F);
        emitVertex(buf, matrix, normalMatrix, c, camPos, r, g, b, 0.0F, 1.0F, 0.5F);
        emitVertex(buf, matrix, normalMatrix, d, camPos, r, g, b, alpha, 0.5F, 0.5F);
    }

    private static float computeRibbonAlpha(float t) {
        float headIn = Mth.clamp(t / 0.14F, 0.0F, 1.0F);
        headIn = headIn * headIn * (3.0F - 2.0F * headIn);
        float tailOut = (1.0F - t) * (1.0F - t);
        return headIn * tailOut;
    }

    private static Vec3 computeBillboardSide(Vec3 tangent, Vec3 pos, Vec3 camPos, Vec3 fallback) {
        Vec3 toCam = camPos.subtract(pos);
        Vec3 side = tangent.cross(toCam);
        double lenSqr = side.lengthSqr();
        if (lenSqr > 1.0E-8D) {
            side = side.scale(1.0D / Math.sqrt(lenSqr));
            if (fallback != null && side.dot(fallback) < 0.0D) {
                side = side.scale(-1.0D);
            }
            return side;
        }
        return fallback != null ? fallback : new Vec3(0.0D, 1.0D, 0.0D);
    }

    private static void emitVertex(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            Vec3 worldPos,
            Vec3 camPos,
            float r, float g, float b, float a,
            float u, float v
    ) {
        float dx = (float) (worldPos.x - camPos.x);
        float dy = (float) (worldPos.y - camPos.y);
        float dz = (float) (worldPos.z - camPos.z);
        DraconicRenderTypes.emitVfxVertex(
                buf, matrix, normalMatrix,
                dx, dy, dz,
                r, g, b, a,
                u, v,
                -dx, -dy, -dz,
                activeShaderBloom
        );
    }

    private static final class TrailSample {
        Vec3 pos = Vec3.ZERO;
        float age;
    }

    private static final class TrailRing {
        private final TrailSample[] samples = new TrailSample[RING_CAPACITY];
        private int head;
        private int size;

        TrailRing() {
            for (int i = 0; i < RING_CAPACITY; i++) {
                this.samples[i] = new TrailSample();
            }
        }

        boolean pushIfMoved(Vec3 pos) {
            if (this.size > 0) {
                double distSqr = this.samples[this.head].pos.distanceToSqr(pos);
                if (distSqr > MAX_JUMP_DIST_SQR) {
                    this.size = 0;
                } else if (distSqr < MIN_PUSH_DIST_SQR) {
                    return false;
                }
            }
            this.head = (this.head + 1) % RING_CAPACITY;
            TrailSample slot = this.samples[this.head];
            slot.pos = pos;
            slot.age = 0.0F;
            if (this.size < RING_CAPACITY) {
                this.size++;
            }
            return true;
        }

        void advanceAges(float delta) {
            int valid = 0;
            for (int i = 0; i < this.size; i++) {
                TrailSample s = getFromNewest(i);
                s.age += delta;
                if (s.age < MAX_POINT_AGE) {
                    valid = i + 1;
                }
            }
            this.size = valid;
        }

        TrailSample getFromNewest(int offset) {
            int idx = (this.head - offset + RING_CAPACITY) % RING_CAPACITY;
            return this.samples[idx];
        }

        boolean isEmpty() {
            return this.size == 0;
        }
    }

    private static final class Glint {
        double x, y, z;
        double prevX, prevY, prevZ;
        double vx, vy, vz;
        float age;
        float prevAge;
        final float maxAge;
        final float radius;
        final float phase;

        Glint(Vec3 pos, RandomSource rng) {
            this.x = this.prevX = pos.x + (rng.nextDouble() - 0.5D) * 0.16D;
            this.y = this.prevY = pos.y + (rng.nextDouble() - 0.5D) * 0.14D;
            this.z = this.prevZ = pos.z + (rng.nextDouble() - 0.5D) * 0.16D;
            this.vx = (rng.nextDouble() - 0.5D) * 0.006D;
            this.vy = 0.0025D + rng.nextDouble() * 0.004D;
            this.vz = (rng.nextDouble() - 0.5D) * 0.006D;
            this.maxAge = 18.0F + rng.nextFloat() * 10.0F;
            this.radius = 0.024F + rng.nextFloat() * 0.016F;
            this.phase = rng.nextFloat() * Mth.TWO_PI;
        }

        boolean tick() {
            this.prevX = this.x;
            this.prevY = this.y;
            this.prevZ = this.z;
            this.prevAge = this.age;
            this.x += this.vx;
            this.y += this.vy;
            this.z += this.vz;
            this.vx *= 0.94D;
            this.vy *= 0.96D;
            this.vz *= 0.94D;
            this.age += 1.0F;
            return this.age < this.maxAge;
        }
    }

    private static final class PixieTrailState {
        final TrailRing ring = new TrailRing();
        final List<Glint> glints = new ArrayList<>(MAX_GLINTS_PER_PIXIE);
        long lastSeenTick;
        int colorIndex;
        int glintCooldown;

        PixieTrailState(RandomSource rng) {
            this.glintCooldown = 6 + rng.nextInt(10);
        }

        void trySpawnGlint(Vec3 anchor, RandomSource rng) {
            if (this.glintCooldown > 0) {
                this.glintCooldown--;
                return;
            }
            if (this.glints.size() < MAX_GLINTS_PER_PIXIE) {
                this.glints.add(new Glint(anchor, rng));
                this.glintCooldown = 10 + rng.nextInt(11);
            }
        }

        void tickGlints() {
            for (int i = this.glints.size() - 1; i >= 0; i--) {
                if (!this.glints.get(i).tick()) {
                    this.glints.remove(i);
                }
            }
        }

        boolean isEmpty() {
            return this.ring.isEmpty() && this.glints.isEmpty();
        }
    }
}
