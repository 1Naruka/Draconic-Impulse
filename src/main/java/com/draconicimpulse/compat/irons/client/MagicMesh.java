package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.client.DraconicRenderTypes;
import com.draconicimpulse.client.ShaderCompat;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.DragonSpellEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class MagicMesh {
    public static final float DOUBLE_FACE_EPS = 0.004F;

    private static final ResourceLocation FIRE_OUTER = tex("fire_circle_outer.png");
    private static final ResourceLocation FIRE_INNER = tex("fire_circle_inner.png");
    private static final ResourceLocation ICE_OUTER = tex("ice_circle_outer.png");
    private static final ResourceLocation ICE_INNER = tex("ice_circle_inner.png");
    private static final ResourceLocation LIGHTNING_OUTER = tex("lightning_circle_outer.png");
    private static final ResourceLocation LIGHTNING_INNER = tex("lightning_circle_inner.png");
    public static final ResourceLocation TEX_MAGIC_BEAM = tex("magic_beam.png");
    public static final ResourceLocation TEX_VORTEX_FIRE = tex("vortex_fire.png");
    public static final ResourceLocation TEX_VORTEX_ICE = tex("vortex_ice.png");

    public static final ResourceLocation TEX_FIRE_COMET_BOLT = tex("fire_comet_bolt.png");
    public static final ResourceLocation TEX_ICE_LANCE = tex("ice_lance.png");
    public static final ResourceLocation TEX_FIRE_MAGMA_PILLAR = tex("fire_magma_pillar.png");
    public static final ResourceLocation TEX_ICE_CRYSTAL_PILLAR = tex("ice_crystal_pillar.png");
    public static final ResourceLocation TEX_FIRE_SOLAR_ORB = tex("fire_solar_orb.png");
    public static final ResourceLocation TEX_ICE_FROST_ORB = tex("ice_frost_orb.png");
    public static final ResourceLocation TEX_LIGHTNING_STORM_ORB = tex("lightning_storm_orb.png");
    public static final ResourceLocation TEX_FIRE_MAGMA_METEOR = tex("fire_magma_meteor.png");
    public static final ResourceLocation TEX_ICE_GLACIER_CHUNK = tex("ice_glacier_chunk.png");
    public static final ResourceLocation TEX_FIRE_FLAME_WAVE = tex("fire_flame_wave.png");
    public static final ResourceLocation TEX_ICE_BLIZZARD_WING = tex("ice_blizzard_wing.png");
    public static final ResourceLocation TEX_FIRE_ULTIMATE = tex("fire_ultimate.png");
    public static final ResourceLocation TEX_ICE_ULTIMATE = tex("ice_ultimate.png");
    public static final ResourceLocation TEX_LIGHTNING_ULTIMATE = tex("lightning_ultimate.png");

    private MagicMesh() {
    }

    private static ResourceLocation tex(String fileName) {
        return ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/magic/" + fileName);
    }

    public static ResourceLocation getCircleTexture(int element, boolean inner) {
        return switch (element) {
            case DragonSpellEntity.ELEMENT_ICE -> inner ? ICE_INNER : ICE_OUTER;
            case DragonSpellEntity.ELEMENT_LIGHTNING -> inner ? LIGHTNING_INNER : LIGHTNING_OUTER;
            default -> inner ? FIRE_INNER : FIRE_OUTER;
        };
    }

    public static ResourceLocation getRibbonTexture(int element) {
        return switch (element) {
            case 1 -> TEX_VORTEX_ICE;
            default -> TEX_VORTEX_FIRE;
        };
    }

    public static ResourceLocation getLanceTexture(int element) {
        return switch (element) {
            case 1 -> TEX_ICE_LANCE;
            case 2 -> TEX_MAGIC_BEAM;
            default -> TEX_FIRE_COMET_BOLT;
        };
    }

    public static ResourceLocation getCrystalTexture(int element) {
        return switch (element) {
            case 1 -> TEX_ICE_CRYSTAL_PILLAR;
            case 2 -> TEX_MAGIC_BEAM;
            default -> TEX_FIRE_MAGMA_PILLAR;
        };
    }

    public static ResourceLocation getOrbTexture(int element) {
        return switch (element) {
            case 1 -> TEX_ICE_FROST_ORB;
            case 2 -> TEX_LIGHTNING_STORM_ORB;
            default -> TEX_FIRE_SOLAR_ORB;
        };
    }

    public static ResourceLocation getMeteorTexture(int element) {
        return element == 1 ? TEX_ICE_GLACIER_CHUNK : TEX_FIRE_MAGMA_METEOR;
    }

    public static ResourceLocation getSlashTexture(int element) {
        return switch (element) {
            case 1 -> TEX_ICE_BLIZZARD_WING;
            case 2 -> TEX_MAGIC_BEAM;
            default -> TEX_FIRE_FLAME_WAVE;
        };
    }

    public static float[] getCoreRgb(int element) {
        return switch (element) {
            case 1 -> new float[]{0.90F, 0.98F, 1.00F};
            case 2 -> new float[]{1.00F, 1.00F, 1.00F};
            default -> new float[]{1.00F, 0.82F, 0.40F};
        };
    }

    public static float[] getPrimaryRgb(int element) {
        return switch (element) {
            case 1 -> new float[]{0.48F, 0.84F, 1.00F};
            case 2 -> new float[]{0.40F, 0.94F, 1.00F};
            default -> new float[]{1.00F, 0.48F, 0.10F};
        };
    }

    public static float[] getAccentRgb(int element) {
        return switch (element) {
            case 1 -> new float[]{0.72F, 0.94F, 1.00F};
            case 2 -> new float[]{0.75F, 0.98F, 1.00F};
            default -> new float[]{1.00F, 0.68F, 0.22F};
        };
    }

    public static int magicLight(int element, int packedLight) {
        return element == DragonSpellEntity.ELEMENT_ICE ? packMinLight(packedLight, 12) : LightTexture.FULL_BRIGHT;
    }

    public static int packMinLight(int packedLight, int minLevel) {
        return LightTexture.pack(
                Math.max(minLevel, LightTexture.block(packedLight)),
                LightTexture.sky(packedLight)
        );
    }

    private static void emitVertex(
            VertexConsumer buf, Matrix4f matrix, Matrix3f normalMatrix,
            float x, float y, float z, float r, float g, float b, float a,
            float u, float v, float nx, float ny, float nz,
            boolean additive, int packedLight
    ) {
        DraconicRenderTypes.emitSolidVertex(buf, matrix, normalMatrix, x, y, z, r, g, b, a, u, v, nx, ny, nz,
                additive ? LightTexture.FULL_BRIGHT : packedLight);
    }

    public static void emitQuad(
            VertexConsumer buf, Matrix4f matrix, Matrix3f normalMatrix,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            float r, float g, float b, float a,
            boolean doubleSided, boolean additive, int packedLight
    ) {
        float e1x = x1 - x0, e1y = y1 - y0, e1z = z1 - z0;
        float e2x = x2 - x0, e2y = y2 - y0, e2z = z2 - z0;
        float nx = e1y * e2z - e1z * e2y;
        float ny = e1z * e2x - e1x * e2z;
        float nz = e1x * e2y - e1y * e2x;
        float lenSq = nx * nx + ny * ny + nz * nz;
        if (lenSq < 1.0E-8F) {
            float f1x = x2 - x0, f1y = y2 - y0, f1z = z2 - z0;
            float f2x = x3 - x0, f2y = y3 - y0, f2z = z3 - z0;
            nx = f1y * f2z - f1z * f2y;
            ny = f1z * f2x - f1x * f2z;
            nz = f1x * f2y - f1y * f2x;
            lenSq = nx * nx + ny * ny + nz * nz;
        }
        if (lenSq < 1.0E-8F) {
            nx = 0.0F;
            ny = 1.0F;
            nz = 0.0F;
        } else {
            float inv = 1.0F / Mth.sqrt(lenSq);
            nx *= inv;
            ny *= inv;
            nz *= inv;
        }

        if (!doubleSided) {
            emitVertex(buf, matrix, normalMatrix, x0, y0, z0, r, g, b, a, u0, v0, nx, ny, nz, additive, packedLight);
            emitVertex(buf, matrix, normalMatrix, x1, y1, z1, r, g, b, a, u1, v1, nx, ny, nz, additive, packedLight);
            emitVertex(buf, matrix, normalMatrix, x2, y2, z2, r, g, b, a, u2, v2, nx, ny, nz, additive, packedLight);
            emitVertex(buf, matrix, normalMatrix, x3, y3, z3, r, g, b, a, u3, v3, nx, ny, nz, additive, packedLight);
            return;
        }

        float ox = nx * DOUBLE_FACE_EPS;
        float oy = ny * DOUBLE_FACE_EPS;
        float oz = nz * DOUBLE_FACE_EPS;

        emitVertex(buf, matrix, normalMatrix, x0 + ox, y0 + oy, z0 + oz, r, g, b, a, u0, v0, nx, ny, nz, additive, packedLight);
        emitVertex(buf, matrix, normalMatrix, x1 + ox, y1 + oy, z1 + oz, r, g, b, a, u1, v1, nx, ny, nz, additive, packedLight);
        emitVertex(buf, matrix, normalMatrix, x2 + ox, y2 + oy, z2 + oz, r, g, b, a, u2, v2, nx, ny, nz, additive, packedLight);
        emitVertex(buf, matrix, normalMatrix, x3 + ox, y3 + oy, z3 + oz, r, g, b, a, u3, v3, nx, ny, nz, additive, packedLight);

        emitVertex(buf, matrix, normalMatrix, x3 - ox, y3 - oy, z3 - oz, r, g, b, a, u3, v3, -nx, -ny, -nz, additive, packedLight);
        emitVertex(buf, matrix, normalMatrix, x2 - ox, y2 - oy, z2 - oz, r, g, b, a, u2, v2, -nx, -ny, -nz, additive, packedLight);
        emitVertex(buf, matrix, normalMatrix, x1 - ox, y1 - oy, z1 - oz, r, g, b, a, u1, v1, -nx, -ny, -nz, additive, packedLight);
        emitVertex(buf, matrix, normalMatrix, x0 - ox, y0 - oy, z0 - oz, r, g, b, a, u0, v0, -nx, -ny, -nz, additive, packedLight);
    }

    public static void emitTri(
            VertexConsumer buf, Matrix4f matrix, Matrix3f normalMatrix,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float r, float g, float b, float a,
            boolean doubleSided, boolean additive, int packedLight
    ) {
        emitQuad(buf, matrix, normalMatrix,
                x0, y0, z0, u0, v0, x1, y1, z1, u1, v1,
                x2, y2, z2, u2, v2, x2, y2, z2, u2, v2,
                r, g, b, a, doubleSided, additive, packedLight);
    }

    public static void emitCrossedPlanesZ(
            PoseStack poseStack, VertexConsumer buf,
            float zTail, float zTip, float halfW,
            float vTip, float vTail,
            float r, float g, float b, float a,
            boolean doubleSided, boolean additive, int packedLight
    ) {
        emitStarPlanesZ(poseStack, buf, 2, zTail, zTip, halfW, halfW, vTip, vTail,
                r, g, b, a, doubleSided, additive, packedLight);
    }

    public static void emitStarPlanesZ(
            PoseStack poseStack, VertexConsumer buf, int planeCount,
            float zTail, float zTip, float halfWTail, float halfWTip,
            float vTip, float vTail,
            float r, float g, float b, float a,
            boolean doubleSided, boolean additive, int packedLight
    ) {
        if (a <= 0.008F || (halfWTail <= 0.005F && halfWTip <= 0.005F)) {
            return;
        }
        int planes = Mth.clamp(planeCount, 2, 3);
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        for (int p = 0; p < planes; p++) {
            float ang = (Mth.PI * p) / planes;
            float cx = Mth.cos(ang);
            float cy = Mth.sin(ang);
            float shade = 0.86F + 0.14F * (p == 0 ? 1.0F : 0.5F);
            emitQuad(buf, mat, nm,
                    -cx * halfWTip, -cy * halfWTip, zTip, 0.0F, vTip,
                     cx * halfWTip,  cy * halfWTip, zTip, 1.0F, vTip,
                     cx * halfWTail, cy * halfWTail, zTail, 1.0F, vTail,
                    -cx * halfWTail, -cy * halfWTail, zTail, 0.0F, vTail,
                    r * shade, g * shade, b * shade, a, doubleSided, additive, packedLight);
        }
    }

    public static void emitSquarePrismZ(
            PoseStack poseStack, VertexConsumer buf,
            float z0, float r0, float z1, float r1,
            float v0, float v1,
            float r, float g, float b, float a,
            boolean doubleSided, boolean additive, int packedLight
    ) {
        emitPolygonalPrismZ(poseStack, buf, 4, z0, r0, z1, r1, v0, v1, Mth.HALF_PI * 0.5F, Mth.HALF_PI * 0.5F,
                0, 0.0F, r, g, b, a, doubleSided, additive, packedLight);
    }

    public static void emitPolygonalPrismZ(
            PoseStack poseStack, VertexConsumer buf, int sides,
            float z0, float r0, float z1, float r1,
            float v0, float v1, float twistRad0, float twistRad1,
            int seed, float irregularity,
            float r, float g, float b, float a,
            boolean doubleSided, boolean additive, int packedLight
    ) {
        if (a <= 0.008F || (r0 <= 1.0E-4F && r1 <= 1.0E-4F)) {
            return;
        }
        int clampedSides = Mth.clamp(sides, 4, 8);
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        for (int i = 0; i < clampedSides; i++) {
            int next = (i + 1) % clampedSides;
            float u0 = (float) i / clampedSides;
            float u1 = (float) (i + 1) / clampedSides;
            float a00 = Mth.TWO_PI * u0 + twistRad0;
            float a10 = Mth.TWO_PI * u1 + twistRad0;
            float a01 = Mth.TWO_PI * u0 + twistRad1;
            float a11 = Mth.TWO_PI * u1 + twistRad1;

            float j0 = irregularity > 0.0F ? (1.0F + DragonMath.hashSigned(seed, i * 13 + 3) * irregularity) : 1.0F;
            float j1 = irregularity > 0.0F ? (1.0F + DragonMath.hashSigned(seed, next * 13 + 3) * irregularity) : 1.0F;
            float j2 = irregularity > 0.0F ? (1.0F + DragonMath.hashSigned(seed, i * 13 + 29) * irregularity) : 1.0F;
            float j3 = irregularity > 0.0F ? (1.0F + DragonMath.hashSigned(seed, next * 13 + 29) * irregularity) : 1.0F;

            float x00 = Mth.cos(a00) * r0 * j0, y00 = Mth.sin(a00) * r0 * j0;
            float x10 = Mth.cos(a10) * r0 * j1, y10 = Mth.sin(a10) * r0 * j1;
            float x01 = Mth.cos(a01) * r1 * j2, y01 = Mth.sin(a01) * r1 * j2;
            float x11 = Mth.cos(a11) * r1 * j3, y11 = Mth.sin(a11) * r1 * j3;

            float midA = (a00 + a10) * 0.5F;
            float shade = 0.76F + 0.24F * (0.5F + 0.5F * Mth.cos(midA - 0.55F));
            float fr = r * shade, fg = g * shade, fb = b * shade;

            if (r1 <= 1.0E-4F) {
                emitTri(buf, mat, nm,
                        x00, y00, z0, 0.0F, v0,
                        x10, y10, z0, 1.0F, v0,
                        0.0F, 0.0F, z1, 0.5F, v1,
                        fr, fg, fb, a, doubleSided, additive, packedLight);
            } else if (r0 <= 1.0E-4F) {
                emitTri(buf, mat, nm,
                        0.0F, 0.0F, z0, 0.5F, v0,
                        x11, y11, z1, 1.0F, v1,
                        x01, y01, z1, 0.0F, v1,
                        fr, fg, fb, a, doubleSided, additive, packedLight);
            } else {
                emitQuad(buf, mat, nm,
                        x00, y00, z0, 0.0F, v0,
                        x10, y10, z0, 1.0F, v0,
                        x11, y11, z1, 1.0F, v1,
                        x01, y01, z1, 0.0F, v1,
                        fr, fg, fb, a, doubleSided, additive, packedLight);
            }
        }
    }

    public static void emitCircle(
            PoseStack poseStack, MultiBufferSource buffers, int element,
            float radius, float height, float age, float speed, float opacity
    ) {
        if (radius <= 0.02F || opacity <= 0.008F) {
            return;
        }
        float alpha = opacity * (0.94F + 0.06F * Mth.sin(age * 0.32F));
        if (ShaderCompat.isShaderPackActive()) {
            alpha *= 0.82F;
        }
        float spin = age * speed;
        emitCircleLayer(poseStack, buffers, getCircleTexture(element, false), radius, height, spin, alpha);
        emitCircleLayer(poseStack, buffers, getCircleTexture(element, true), radius, height + 0.018F, -spin * 1.8F, alpha);
    }

    private static void emitCircleLayer(
            PoseStack poseStack, MultiBufferSource buffers, ResourceLocation texture,
            float radius, float height, float spin, float alpha
    ) {
        VertexConsumer buf = buffers.getBuffer(DraconicRenderTypes.magicCircle(texture));
        poseStack.pushPose();
        poseStack.translate(0.0D, height, 0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        PoseStack.Pose pose = poseStack.last();
        emitQuad(buf, pose.pose(), pose.normal(),
                -radius, 0.0F, -radius, 0.0F, 0.0F,
                -radius, 0.0F,  radius, 0.0F, 1.0F,
                 radius, 0.0F,  radius, 1.0F, 1.0F,
                 radius, 0.0F, -radius, 1.0F, 0.0F,
                1.0F, 1.0F, 1.0F, alpha, false, false, LightTexture.FULL_BRIGHT);
        poseStack.popPose();
    }

    public static void emitJaggedBolt(
            PoseStack poseStack, VertexConsumer buf,
            Vector3f start, Vector3f end,
            float halfWidth, float jitterScale,
            int segments, int branchCount, int seed, int phaseTick,
            float alpha
    ) {
        if (alpha <= 0.008F || halfWidth <= 0.005F) {
            return;
        }
        Vector3f delta = new Vector3f(end).sub(start);
        float totalLen = delta.length();
        if (totalLen < 0.08F) {
            return;
        }
        Vector3f dir = delta.div(totalLen);
        Vector3f ref = Math.abs(dir.y) > 0.90F ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
        Vector3f right = new Vector3f(dir).cross(ref).normalize();
        Vector3f up = new Vector3f(right).cross(dir).normalize();

        int segs = Mth.clamp(segments, 3, 32);
        Vector3f[] pts = new Vector3f[segs + 1];
        pts[0] = start;
        pts[segs] = end;

        int combined = seed ^ (phaseTick * 1103515245 + 12345);
        for (int i = 1; i < segs; i++) {
            float t = (float) i / segs;
            float env = Mth.sin(t * Mth.PI);
            float jx = DragonMath.hashSigned(combined, i * 19 + 1) * jitterScale * env;
            float jy = DragonMath.hashSigned(combined, i * 19 + 7) * jitterScale * env;
            pts[i] = new Vector3f(start).fma(t * totalLen, dir).fma(jx, right).fma(jy, up);
        }

        PoseStack.Pose pose = poseStack.last();
        Vector3f view = pose.normal().getRow(2, new Vector3f());
        for (int i = 0; i < segs; i++) {
            float w = halfWidth * (0.85F + 0.30F * DragonMath.hash01(combined, i * 17 + 3));
            boltSegment(buf, pose, view, pts[i], pts[i + 1], w, alpha, false);
        }

        int branches = Mth.clamp(branchCount, 2, Math.min(4, segs - 1));
        int offset = Math.floorMod(combined, segs - 1);
        for (int b = 0; b < branches; b++) {
            int anchor = 1 + (offset + b * (segs - 1) / branches) % (segs - 1);
            Vector3f bStart = pts[anchor];
            float angle = Mth.TWO_PI * (b + DragonMath.hash01(combined, 200 + b)) / branches;
            float bLen = totalLen * (0.16F + 0.14F * DragonMath.hash01(combined, 211 + b * 13));
            Vector3f bDir = new Vector3f(dir).fma(Mth.cos(angle), right).fma(Mth.sin(angle), up).normalize();
            Vector3f bMid = new Vector3f(bStart)
                    .fma(bLen * 0.52F, bDir)
                    .fma(DragonMath.hashSigned(combined, 220 + b) * jitterScale * 0.5F, right)
                    .fma(DragonMath.hashSigned(combined, 225 + b) * jitterScale * 0.5F, up);
            Vector3f bEnd = new Vector3f(bStart).fma(bLen, bDir);

            float bw = halfWidth * 0.48F;
            boltSegment(buf, pose, view, bStart, bMid, bw, alpha, true);
            boltSegment(buf, pose, view, bMid, bEnd, bw * 0.52F, alpha, true);
        }
    }

    private static void boltSegment(
            VertexConsumer buf, PoseStack.Pose pose, Vector3f view,
            Vector3f start, Vector3f end, float width, float alpha, boolean branch
    ) {
        Vector3f axis = new Vector3f(end).sub(start);
        Vector3f side = new Vector3f(axis).cross(view);
        if (side.lengthSquared() < 1.0E-8F) {
            return;
        }
        side.normalize(width);
        axis.normalize(Math.min(width * 0.32F, axis.length() * 0.12F));
        Vector3f p = new Vector3f(start).sub(axis);
        Vector3f q = new Vector3f(end).add(axis);
        float red = (branch ? 59.0F : 76.0F) / 255.0F;
        float green = (branch ? 130.0F : 235.0F) / 255.0F;
        // Sample the white center of magic_beam so the vertex colors define both layers.
        for (int layer = 0; layer < 2; layer++) {
            boolean core = layer == 1;
            if (core) {
                side.mul(0.36F);
            }
            emitQuad(buf, pose.pose(), pose.normal(),
                    p.x - side.x, p.y - side.y, p.z - side.z, 0.5F, 0.5F,
                    p.x + side.x, p.y + side.y, p.z + side.z, 0.5F, 0.5F,
                    q.x + side.x, q.y + side.y, q.z + side.z, 0.5F, 0.5F,
                    q.x - side.x, q.y - side.y, q.z - side.z, 0.5F, 0.5F,
                    core ? 1.0F : red, core ? 1.0F : green, 1.0F,
                    alpha * (core ? 0.95F : 0.56F), false, false, LightTexture.FULL_BRIGHT);
        }
    }

    public static void emitCrossedRibbonSeg(
            VertexConsumer buf, Matrix4f mat, Matrix3f nm,
            Vector3f p0, Vector3f p1, float halfW,
            float v0, float v1, float r, float g, float b, float a,
            boolean additive, int packedLight
    ) {
        Vector3f seg = new Vector3f(p1).sub(p0);
        float len = seg.length();
        if (len < 1.0E-4F) {
            return;
        }
        seg.div(len);
        Vector3f ref = Math.abs(seg.y) > 0.90F ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
        Vector3f uAx = new Vector3f(seg).cross(ref).normalize();
        Vector3f vAx = new Vector3f(uAx).cross(seg).normalize();

        emitQuad(buf, mat, nm,
                p0.x - uAx.x * halfW, p0.y - uAx.y * halfW, p0.z - uAx.z * halfW, 0.0F, v0,
                p0.x + uAx.x * halfW, p0.y + uAx.y * halfW, p0.z + uAx.z * halfW, 1.0F, v0,
                p1.x + uAx.x * halfW, p1.y + uAx.y * halfW, p1.z + uAx.z * halfW, 1.0F, v1,
                p1.x - uAx.x * halfW, p1.y - uAx.y * halfW, p1.z - uAx.z * halfW, 0.0F, v1,
                r, g, b, a, true, additive, packedLight);

        emitQuad(buf, mat, nm,
                p0.x - vAx.x * halfW, p0.y - vAx.y * halfW, p0.z - vAx.z * halfW, 0.0F, v0,
                p0.x + vAx.x * halfW, p0.y + vAx.y * halfW, p0.z + vAx.z * halfW, 1.0F, v0,
                p1.x + vAx.x * halfW, p1.y + vAx.y * halfW, p1.z + vAx.z * halfW, 1.0F, v1,
                p1.x - vAx.x * halfW, p1.y - vAx.y * halfW, p1.z - vAx.z * halfW, 0.0F, v1,
                r * 0.92F, g * 0.92F, b * 0.92F, a, true, additive, packedLight);
    }

    public static void emitHelicalRibbonZ(
            PoseStack poseStack, VertexConsumer buf,
            float zStart, float zEnd, float radiusStart, float radiusEnd,
            float ribbonHalfWidth, float turns, float phaseRad,
            int steps, float vScroll, float r, float g, float b, float a,
            boolean additive, int packedLight
    ) {
        if (a <= 0.008F || zEnd <= zStart + 0.05F) {
            return;
        }
        int segs = Mth.clamp(steps, 6, 12);
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        float span = zEnd - zStart;
        for (int i = 0; i < segs; i++) {
            float t0 = (float) i / segs;
            float t1 = (float) (i + 1) / segs;
            float z0 = Mth.lerp(t0, zStart, zEnd);
            float z1 = Mth.lerp(t1, zStart, zEnd);
            float rad0 = Mth.lerp(t0, radiusStart, radiusEnd) * ((i & 1) == 0 ? 1.04F : 0.94F);
            float rad1 = Mth.lerp(t1, radiusStart, radiusEnd) * (((i + 1) & 1) == 0 ? 1.04F : 0.94F);
            float ang0 = phaseRad + t0 * turns * Mth.TWO_PI;
            float ang1 = phaseRad + t1 * turns * Mth.TWO_PI;
            float c0 = Mth.cos(ang0), s0 = Mth.sin(ang0);
            float c1 = Mth.cos(ang1), s1 = Mth.sin(ang1);

            float env0 = Mth.sin(t0 * Mth.PI);
            float env1 = Mth.sin(t1 * Mth.PI);
            float hw0 = ribbonHalfWidth * (0.38F + 0.62F * env0);
            float hw1 = ribbonHalfWidth * (0.38F + 0.62F * env1);
            float segAlpha = a * (0.38F + 0.62F * Math.max(env0, env1));
            float tv0 = t0 * (span * 0.20F) + vScroll;
            float tv1 = t1 * (span * 0.20F) + vScroll;
            float shade = 0.84F + 0.16F * ((i & 1) == 0 ? 1.0F : 0.5F);

            emitQuad(buf, mat, nm,
                    c0 * rad0, s0 * rad0, z0 - hw0, 0.0F, tv0,
                    c0 * (rad0 + hw0 * 0.24F), s0 * (rad0 + hw0 * 0.24F), z0 + hw0, 1.0F, tv0,
                    c1 * (rad1 + hw1 * 0.24F), s1 * (rad1 + hw1 * 0.24F), z1 + hw1, 1.0F, tv1,
                    c1 * rad1, s1 * rad1, z1 - hw1, 0.0F, tv1,
                    r * shade, g * shade, b * shade, segAlpha, true, additive, packedLight);
        }
    }
}
