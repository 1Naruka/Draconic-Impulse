package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.client.DraconicRenderTypes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class MagicMesh {
    public static final float DOUBLE_FACE_EPS = 0.004F;
    private static final float MAGIC_SHADER_BLOOM = 0.44F;

    public static final ResourceLocation TEX_CIRCLE_FIRE = tex("circle_fire.png");
    public static final ResourceLocation TEX_CIRCLE_ICE = tex("circle_ice.png");
    public static final ResourceLocation TEX_CIRCLE_LIGHTNING = tex("circle_lightning.png");
    public static final ResourceLocation TEX_RING_SHOCKWAVE = tex("ring_shockwave.png");
    public static final ResourceLocation TEX_MAGIC_BEAM = tex("magic_beam.png");
    public static final ResourceLocation TEX_VORTEX_FIRE = tex("vortex_fire.png");
    public static final ResourceLocation TEX_VORTEX_ICE = tex("vortex_ice.png");
    public static final ResourceLocation TEX_LANCE_ICE = tex("lance_ice.png");
    public static final ResourceLocation TEX_ICE_CRYSTAL = tex("ice_crystal.png");
    public static final ResourceLocation TEX_MAGMA_METEOR = tex("magma_meteor.png");
    public static final ResourceLocation TEX_GLACIER_CHUNK = tex("glacier_chunk.png");
    public static final ResourceLocation TEX_ENERGY_DOME = tex("energy_dome.png");
    public static final ResourceLocation TEX_AVALANCHE_ICE = tex("avalanche_ice.png");
    public static final ResourceLocation TEX_SLASH_ARC = tex("slash_arc.png");
    public static final ResourceLocation TEX_PYLON_LIGHTNING = tex("pylon_lightning.png");
    public static final ResourceLocation TEX_FIRE_CORE = tex("fire_core.png");
    public static final ResourceLocation TEX_LANCE_FIRE_CORE = tex("lance_fire_core.png");

    public static final ResourceLocation[] TEX_FIRE_SHELL = frames("fire_shell", 4);
    public static final ResourceLocation[] TEX_LANCE_FIRE = frames("lance_fire", 4);
    public static final ResourceLocation[] TEX_LANCE_LIGHTNING = frames("lance_lightning", 4);
    public static final ResourceLocation[] TEX_LIGHTNING_ARC = frames("lightning_arc", 4);
    public static final ResourceLocation[] TEX_LIGHTNING_ORB = frames("lightning_orb", 4);
    public static final ResourceLocation[] TEX_IMPLOSION_CORE = frames("implosion_core", 4);

    private MagicMesh() {
    }

    private static ResourceLocation tex(String fileName) {
        return ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/magic/" + fileName);
    }

    private static ResourceLocation[] frames(String prefix, int count) {
        ResourceLocation[] out = new ResourceLocation[count];
        for (int i = 0; i < count; i++) {
            out[i] = tex(prefix + "_" + i + ".png");
        }
        return out;
    }

    public static ResourceLocation frame(ResourceLocation[] set, float age, float ticksPerFrame, int offset) {
        int idx = Math.floorMod((int) (age / Math.max(0.5F, ticksPerFrame)) + offset, set.length);
        return set[idx];
    }

    public static float[] getCoreRgb(int element) {
        return switch (element) {
            case 1 -> new float[]{0.94F, 0.99F, 1.00F};
            case 2 -> new float[]{0.96F, 0.95F, 1.00F};
            default -> new float[]{1.00F, 0.86F, 0.46F};
        };
    }

    public static float[] getPrimaryRgb(int element) {
        return switch (element) {
            case 1 -> new float[]{0.34F, 0.86F, 1.00F};
            case 2 -> new float[]{0.56F, 0.36F, 1.00F};
            default -> new float[]{1.00F, 0.46F, 0.09F};
        };
    }

    public static float[] getAccentRgb(int element) {
        return switch (element) {
            case 1 -> new float[]{0.74F, 0.96F, 1.00F};
            case 2 -> new float[]{0.34F, 0.90F, 1.00F};
            default -> new float[]{1.00F, 0.70F, 0.20F};
        };
    }

    public static float smoothstep(float t) {
        float c = Mth.clamp(t, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    public static float easeOutCubic(float t) {
        float inv = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - inv * inv * inv;
    }

    public static float easeOutBack(float t) {
        float c1 = 1.45F;
        float c3 = c1 + 1.0F;
        float x = Mth.clamp(t, 0.0F, 1.0F) - 1.0F;
        return 1.0F + c3 * x * x * x + c1 * x * x;
    }

    public static float hashSigned(int seed, int salt) {
        int h = seed * 374761393 + salt * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= (h >>> 16);
        return ((h & 0xFFFF) / 32767.5F) - 1.0F;
    }

    public static float hash01(int seed, int salt) {
        return hashSigned(seed, salt) * 0.5F + 0.5F;
    }

    public static void emitVertex(
            VertexConsumer buf, Matrix4f matrix, Matrix3f normalMatrix,
            float x, float y, float z, float r, float g, float b, float a,
            float u, float v, float nx, float ny, float nz
    ) {
        DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix, x, y, z, r, g, b, a, u, v, nx, ny, nz, MAGIC_SHADER_BLOOM);
    }

    private static void emitAnyVertex(
            VertexConsumer buf, Matrix4f matrix, Matrix3f normalMatrix,
            float x, float y, float z, float r, float g, float b, float a,
            float u, float v, float nx, float ny, float nz, boolean solid, int packedLight
    ) {
        if (solid) {
            DraconicRenderTypes.emitSolidVertex(buf, matrix, normalMatrix, x, y, z, r, g, b, a, u, v, nx, ny, nz, packedLight);
        } else {
            DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix, x, y, z, r, g, b, a, u, v, nx, ny, nz, MAGIC_SHADER_BLOOM);
        }
    }

    public static void emitQuad(
            VertexConsumer buf, Matrix4f matrix, Matrix3f normalMatrix,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            float r, float g, float b, float a, boolean doubleSided
    ) {
        emitQuadEx(buf, matrix, normalMatrix, x0, y0, z0, u0, v0, x1, y1, z1, u1, v1,
                x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, r, g, b, a, doubleSided, false, LightTexture.FULL_BRIGHT);
    }

    public static void emitQuadEx(
            VertexConsumer buf, Matrix4f matrix, Matrix3f normalMatrix,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            float r, float g, float b, float a,
            boolean doubleSided, boolean solid, int packedLight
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
            emitAnyVertex(buf, matrix, normalMatrix, x0, y0, z0, r, g, b, a, u0, v0, nx, ny, nz, solid, packedLight);
            emitAnyVertex(buf, matrix, normalMatrix, x1, y1, z1, r, g, b, a, u1, v1, nx, ny, nz, solid, packedLight);
            emitAnyVertex(buf, matrix, normalMatrix, x2, y2, z2, r, g, b, a, u2, v2, nx, ny, nz, solid, packedLight);
            emitAnyVertex(buf, matrix, normalMatrix, x3, y3, z3, r, g, b, a, u3, v3, nx, ny, nz, solid, packedLight);
            return;
        }

        float ox = nx * DOUBLE_FACE_EPS;
        float oy = ny * DOUBLE_FACE_EPS;
        float oz = nz * DOUBLE_FACE_EPS;

        emitAnyVertex(buf, matrix, normalMatrix, x0 + ox, y0 + oy, z0 + oz, r, g, b, a, u0, v0, nx, ny, nz, solid, packedLight);
        emitAnyVertex(buf, matrix, normalMatrix, x1 + ox, y1 + oy, z1 + oz, r, g, b, a, u1, v1, nx, ny, nz, solid, packedLight);
        emitAnyVertex(buf, matrix, normalMatrix, x2 + ox, y2 + oy, z2 + oz, r, g, b, a, u2, v2, nx, ny, nz, solid, packedLight);
        emitAnyVertex(buf, matrix, normalMatrix, x3 + ox, y3 + oy, z3 + oz, r, g, b, a, u3, v3, nx, ny, nz, solid, packedLight);

        emitAnyVertex(buf, matrix, normalMatrix, x3 - ox, y3 - oy, z3 - oz, r, g, b, a, u3, v3, -nx, -ny, -nz, solid, packedLight);
        emitAnyVertex(buf, matrix, normalMatrix, x2 - ox, y2 - oy, z2 - oz, r, g, b, a, u2, v2, -nx, -ny, -nz, solid, packedLight);
        emitAnyVertex(buf, matrix, normalMatrix, x1 - ox, y1 - oy, z1 - oz, r, g, b, a, u1, v1, -nx, -ny, -nz, solid, packedLight);
        emitAnyVertex(buf, matrix, normalMatrix, x0 - ox, y0 - oy, z0 - oz, r, g, b, a, u0, v0, -nx, -ny, -nz, solid, packedLight);
    }

    public static void emitTriEx(
            VertexConsumer buf, Matrix4f matrix, Matrix3f normalMatrix,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float r, float g, float b, float a,
            boolean doubleSided, boolean solid, int packedLight
    ) {
        emitQuadEx(buf, matrix, normalMatrix,
                x0, y0, z0, u0, v0, x1, y1, z1, u1, v1,
                x2, y2, z2, u2, v2, x2, y2, z2, u2, v2,
                r, g, b, a, doubleSided, solid, packedLight);
    }

    public static void emitBox(
            PoseStack poseStack, VertexConsumer buf,
            float hx, float hy, float hz,
            float r, float g, float b, float a,
            boolean solid, int packedLight
    ) {
        emitUvBox(poseStack, buf, hx, hy, hz, false, r, g, b, a, true, solid, packedLight);
    }

    public static void emitUvBox(
            PoseStack poseStack, VertexConsumer buf,
            float hx, float hy, float hz, boolean proportionalUv,
            float r, float g, float b, float a,
            boolean shadeFaces, boolean solid, int packedLight
    ) {
        if (a <= 0.008F || hx <= 0.005F || hy <= 0.005F || hz <= 0.005F) {
            return;
        }
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        float ref = proportionalUv ? Math.max(0.01F, Math.min(hx, Math.min(hy, hz))) : 1.0F;
        float ux = proportionalUv ? hx / ref : 1.0F;
        float uy = proportionalUv ? hy / ref : 1.0F;
        float uz = proportionalUv ? hz / ref : 1.0F;

        float sBot = shadeFaces ? 0.72F : 1.0F;
        float sFb = shadeFaces ? 0.88F : 1.0F;
        float sLr = shadeFaces ? 0.80F : 1.0F;

        emitFaceUv(buf, mat, nm, -hx, hy, -hz, -hx, hy, hz, hx, hy, hz, hx, hy, -hz, uz, ux, 0, 1, 0, r, g, b, a, solid, packedLight);
        emitFaceUv(buf, mat, nm, -hx, -hy, hz, -hx, -hy, -hz, hx, -hy, -hz, hx, -hy, hz, uz, ux, 0, -1, 0, r * sBot, g * sBot, b * sBot, a, solid, packedLight);
        emitFaceUv(buf, mat, nm, -hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz, ux, uy, 0, 0, 1, r * sFb, g * sFb, b * sFb, a, solid, packedLight);
        emitFaceUv(buf, mat, nm, hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz, hx, hy, -hz, ux, uy, 0, 0, -1, r * sFb, g * sFb, b * sFb, a, solid, packedLight);
        emitFaceUv(buf, mat, nm, hx, -hy, hz, hx, -hy, -hz, hx, hy, -hz, hx, hy, hz, uz, uy, 1, 0, 0, r * sLr, g * sLr, b * sLr, a, solid, packedLight);
        emitFaceUv(buf, mat, nm, -hx, -hy, -hz, -hx, -hy, hz, -hx, hy, hz, -hx, hy, -hz, uz, uy, -1, 0, 0, r * sLr, g * sLr, b * sLr, a, solid, packedLight);
    }

    private static void emitFaceUv(
            VertexConsumer buf, Matrix4f mat, Matrix3f nm,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float x2, float y2, float z2, float x3, float y3, float z3,
            float uMax, float vMax,
            float nx, float ny, float nz,
            float r, float g, float b, float a, boolean solid, int packedLight
    ) {
        emitAnyVertex(buf, mat, nm, x0, y0, z0, r, g, b, a, 0.0F, vMax, nx, ny, nz, solid, packedLight);
        emitAnyVertex(buf, mat, nm, x1, y1, z1, r, g, b, a, uMax, vMax, nx, ny, nz, solid, packedLight);
        emitAnyVertex(buf, mat, nm, x2, y2, z2, r, g, b, a, uMax, 0.0F, nx, ny, nz, solid, packedLight);
        emitAnyVertex(buf, mat, nm, x3, y3, z3, r, g, b, a, 0.0F, 0.0F, nx, ny, nz, solid, packedLight);
    }

    public static void emitCrossedPlanesZ(
            PoseStack poseStack, VertexConsumer buf,
            float zTail, float zTip, float halfW,
            float vTip, float vTail,
            float r, float g, float b, float a,
            boolean solid, int packedLight
    ) {
        if (a <= 0.008F || halfW <= 0.005F) {
            return;
        }
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        emitQuadEx(buf, mat, nm,
                -halfW, 0.0F, zTip, 0.0F, vTip,
                 halfW, 0.0F, zTip, 1.0F, vTip,
                 halfW, 0.0F, zTail, 1.0F, vTail,
                -halfW, 0.0F, zTail, 0.0F, vTail,
                r, g, b, a, !solid, solid, packedLight);

        emitQuadEx(buf, mat, nm,
                0.0F, -halfW, zTip, 0.0F, vTip,
                0.0F,  halfW, zTip, 1.0F, vTip,
                0.0F,  halfW, zTail, 1.0F, vTail,
                0.0F, -halfW, zTail, 0.0F, vTail,
                r, g, b, a, !solid, solid, packedLight);
    }

    public static void emitSquarePrismZ(
            PoseStack poseStack, VertexConsumer buf,
            float z0, float r0, float z1, float r1,
            float v0, float v1,
            float r, float g, float b, float a,
            boolean solid, int packedLight
    ) {
        emitPolygonalPrismZ(poseStack, buf, 4, z0, r0, z1, r1, v0, v1, Mth.HALF_PI * 0.5F, Mth.HALF_PI * 0.5F,
                r, g, b, a, !solid, solid, packedLight);
    }

    public static void emitPolygonalPrismZ(
            PoseStack poseStack, VertexConsumer buf, int sides,
            float z0, float r0, float z1, float r1,
            float v0, float v1, float twistRad0, float twistRad1,
            float r, float g, float b, float a,
            boolean doubleSided, boolean solid, int packedLight
    ) {
        if (a <= 0.008F || (r0 <= 1.0E-4F && r1 <= 1.0E-4F)) {
            return;
        }
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        for (int i = 0; i < sides; i++) {
            float u0 = (float) i / sides;
            float u1 = (float) (i + 1) / sides;
            float a00 = Mth.TWO_PI * u0 + twistRad0;
            float a10 = Mth.TWO_PI * u1 + twistRad0;
            float a01 = Mth.TWO_PI * u0 + twistRad1;
            float a11 = Mth.TWO_PI * u1 + twistRad1;

            float x00 = Mth.cos(a00) * r0, y00 = Mth.sin(a00) * r0;
            float x10 = Mth.cos(a10) * r0, y10 = Mth.sin(a10) * r0;
            float x01 = Mth.cos(a01) * r1, y01 = Mth.sin(a01) * r1;
            float x11 = Mth.cos(a11) * r1, y11 = Mth.sin(a11) * r1;

            float shade = 0.80F + 0.20F * (0.5F + 0.5F * Mth.cos(a00 + 0.6F));
            float fr = r * shade, fg = g * shade, fb = b * shade;

            if (r1 <= 1.0E-4F) {
                emitTriEx(buf, mat, nm,
                        x00, y00, z0, 0.0F, v0,
                        x10, y10, z0, 1.0F, v0,
                        0.0F, 0.0F, z1, 0.5F, v1,
                        fr, fg, fb, a, doubleSided, solid, packedLight);
            } else if (r0 <= 1.0E-4F) {
                emitTriEx(buf, mat, nm,
                        0.0F, 0.0F, z0, 0.5F, v0,
                        x11, y11, z1, 1.0F, v1,
                        x01, y01, z1, 0.0F, v1,
                        fr, fg, fb, a, doubleSided, solid, packedLight);
            } else {
                emitQuadEx(buf, mat, nm,
                        x00, y00, z0, 0.0F, v0,
                        x10, y10, z0, 1.0F, v0,
                        x11, y11, z1, 1.0F, v1,
                        x01, y01, z1, 0.0F, v1,
                        fr, fg, fb, a, doubleSided, solid, packedLight);
            }
        }
    }

    public static void emitIcePrismZ(
            PoseStack poseStack, VertexConsumer buf, int sides,
            float z0, float r0, float z1, float r1,
            float v0, float v1, float twistRad,
            float r, float g, float b, int packedLight
    ) {
        if (r0 <= 1.0E-4F && r1 <= 1.0E-4F) {
            return;
        }
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        for (int i = 0; i < sides; i++) {
            float a0 = Mth.TWO_PI * i / sides + twistRad;
            float a1 = Mth.TWO_PI * (i + 1) / sides + twistRad;
            float midA = (a0 + a1) * 0.5F;

            float x00 = Mth.cos(a0) * r0, y00 = Mth.sin(a0) * r0;
            float x10 = Mth.cos(a1) * r0, y10 = Mth.sin(a1) * r0;
            float x01 = Mth.cos(a0) * r1, y01 = Mth.sin(a0) * r1;
            float x11 = Mth.cos(a1) * r1, y11 = Mth.sin(a1) * r1;

            float shade = 0.78F + 0.22F * (0.5F + 0.5F * Mth.cos(midA - 0.65F));
            float fr = r * shade * (0.92F + 0.08F * shade);
            float fg = g * shade * (0.96F + 0.04F * shade);
            float fb = b * Math.min(1.0F, shade * 1.04F);

            if (r1 <= 1.0E-4F) {
                emitTriEx(buf, mat, nm,
                        x00, y00, z0, 0.0F, v0,
                        x10, y10, z0, 1.0F, v0,
                        0.0F, 0.0F, z1, 0.5F, v1,
                        fr, fg, fb, 1.0F, false, true, packedLight);
            } else if (r0 <= 1.0E-4F) {
                emitTriEx(buf, mat, nm,
                        0.0F, 0.0F, z0, 0.5F, v0,
                        x11, y11, z1, 1.0F, v1,
                        x01, y01, z1, 0.0F, v1,
                        fr, fg, fb, 1.0F, false, true, packedLight);
            } else {
                emitQuadEx(buf, mat, nm,
                        x00, y00, z0, 0.0F, v0,
                        x10, y10, z0, 1.0F, v0,
                        x11, y11, z1, 1.0F, v1,
                        x01, y01, z1, 0.0F, v1,
                        fr, fg, fb, 1.0F, false, true, packedLight);
            }
        }
    }

    public static void emitCrystalShardY(
            PoseStack poseStack, VertexConsumer buf,
            float halfLength, float radius,
            float r, float g, float b, float a,
            boolean solid, int packedLight
    ) {
        if (a <= 0.008F || halfLength <= 0.02F || radius <= 0.01F) {
            return;
        }
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();
        int sides = 4;
        float waistY = halfLength * 0.14F;
        for (int i = 0; i < sides; i++) {
            float a0 = (Mth.TWO_PI * i) / sides + 0.785F;
            float a1 = (Mth.TWO_PI * (i + 1)) / sides + 0.785F;
            float midA = (a0 + a1) * 0.5F;
            float x0 = Mth.cos(a0) * radius, z0 = Mth.sin(a0) * radius;
            float x1 = Mth.cos(a1) * radius, z1 = Mth.sin(a1) * radius;
            float shade = 0.76F + 0.24F * (0.5F + 0.5F * Mth.cos(midA - 0.55F));
            float fr = r * shade, fg = g * shade, fb = b * Math.min(1.0F, shade * 1.04F);

            emitQuadEx(buf, mat, nm,
                    x1, -waistY, z1, 0.0F, 0.62F,
                    x0, -waistY, z0, 1.0F, 0.62F,
                    x0,  waistY, z0, 1.0F, 0.42F,
                    x1,  waistY, z1, 0.0F, 0.42F,
                    fr, fg, fb, a, false, solid, packedLight);

            emitTriEx(buf, mat, nm,
                    x1, waistY, z1, 0.0F, 0.42F,
                    x0, waistY, z0, 1.0F, 0.42F,
                    0.0F, halfLength, 0.0F, 0.5F, 0.0F,
                    Math.min(1.0F, fr * 1.04F), Math.min(1.0F, fg * 1.03F), Math.min(1.0F, fb * 1.02F), a, false, solid, packedLight);

            emitTriEx(buf, mat, nm,
                    x0, -waistY, z0, 1.0F, 0.62F,
                    x1, -waistY, z1, 0.0F, 0.62F,
                    0.0F, -halfLength, 0.0F, 0.5F, 1.0F,
                    fr * 0.76F, fg * 0.82F, fb * 0.92F, a, false, solid, packedLight);
        }
    }

    public static void emitFacetedIceSlab(
            PoseStack poseStack, VertexConsumer buf,
            float rx, float ry, float rz, float shearX,
            float r, float g, float b, int packedLight
    ) {
        if (rx <= 0.02F || ry <= 0.02F || rz <= 0.02F) {
            return;
        }
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        int sides = 6;
        float topScale = 0.68F;
        float botScale = 0.72F;
        float midYTop = ry * 0.40F;
        float midYBot = -ry * 0.42F;
        float faceW = (rx + rz) * 0.5F;
        float uSpan = Mth.clamp(faceW / Math.max(0.35F, ry * 1.15F), 0.60F, 1.35F);
        float uTopInset = uSpan * 0.16F;
        float uBotInset = uSpan * 0.14F;

        for (int i = 0; i < sides; i++) {
            float a0 = (Mth.TWO_PI * i) / sides + 0.28F;
            float a1 = (Mth.TWO_PI * (i + 1)) / sides + 0.28F;
            float midA = (a0 + a1) * 0.5F;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

            float mx0 = c0 * rx, mz0 = s0 * rz;
            float mx1 = c1 * rx, mz1 = s1 * rz;
            float tx0 = c0 * rx * topScale + shearX, tz0 = s0 * rz * topScale;
            float tx1 = c1 * rx * topScale + shearX, tz1 = s1 * rz * topScale;
            float bx0 = c0 * rx * botScale - shearX * 0.5F, bz0 = s0 * rz * botScale;
            float bx1 = c1 * rx * botScale - shearX * 0.5F, bz1 = s1 * rz * botScale;

            float shade = 0.78F + 0.22F * (0.5F + 0.5F * Mth.cos(midA - 0.6F));
            float fr = r * shade, fg = g * shade, fb = b * Math.min(1.0F, shade + 0.06F);

            emitQuadEx(buf, mat, nm,
                    mx1, midYBot, mz1, 0.0F, 0.85F,
                    mx0, midYBot, mz0, uSpan, 0.85F,
                    mx0, midYTop, mz0, uSpan, 0.15F,
                    mx1, midYTop, mz1, 0.0F, 0.15F,
                    fr, fg, fb, 1.0F, false, true, packedLight);

            emitQuadEx(buf, mat, nm,
                    mx1, midYTop, mz1, 0.0F, 0.62F,
                    mx0, midYTop, mz0, uSpan, 0.62F,
                    tx0, ry, tz0, uSpan - uTopInset, 0.04F,
                    tx1, ry, tz1, uTopInset, 0.04F,
                    Math.min(1.0F, fr * 1.10F), Math.min(1.0F, fg * 1.07F), Math.min(1.0F, fb * 1.03F), 1.0F, false, true, packedLight);

            emitQuadEx(buf, mat, nm,
                    bx1, -ry, bz1, uBotInset, 0.96F,
                    bx0, -ry, bz0, uSpan - uBotInset, 0.96F,
                    mx0, midYBot, mz0, uSpan, 0.38F,
                    mx1, midYBot, mz1, 0.0F, 0.38F,
                    fr * 0.78F, fg * 0.84F, fb * 0.92F, 1.0F, false, true, packedLight);

            emitTriEx(buf, mat, nm,
                    tx1, ry, tz1, 0.14F, 0.80F,
                    tx0, ry, tz0, 0.86F, 0.80F,
                    shearX * 1.1F, ry * 1.14F, 0.0F, 0.50F, 0.12F,
                    Math.min(1.0F, r * 1.04F), Math.min(1.0F, g * 1.03F), 1.0F, 1.0F, false, true, packedLight);

            emitTriEx(buf, mat, nm,
                    bx0, -ry, bz0, 0.86F, 0.20F,
                    bx1, -ry, bz1, 0.14F, 0.20F,
                    -shearX * 0.6F, -ry * 1.10F, 0.0F, 0.50F, 0.88F,
                    r * 0.66F, g * 0.76F, b * 0.92F, 1.0F, false, true, packedLight);
        }
    }

    public static void emitFlatXZ(
            PoseStack poseStack, VertexConsumer buf,
            float radius, float yOffset, float spinDeg,
            float r, float g, float b, float a
    ) {
        if (radius <= 0.02F || a <= 0.008F) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0D, yOffset, 0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(spinDeg));
        PoseStack.Pose pose = poseStack.last();
        emitQuad(buf, pose.pose(), pose.normal(),
                -radius, 0.0F, -radius, 0.0F, 0.0F,
                -radius, 0.0F,  radius, 0.0F, 1.0F,
                 radius, 0.0F,  radius, 1.0F, 1.0F,
                 radius, 0.0F, -radius, 1.0F, 0.0F,
                r, g, b, a, true);
        poseStack.popPose();
    }

    public static void emitFlatXY(
            PoseStack poseStack, VertexConsumer buf,
            float halfW, float halfH, float zOffset, float spinDeg,
            float r, float g, float b, float a
    ) {
        if (halfW <= 0.02F || halfH <= 0.02F || a <= 0.008F) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.0D, zOffset);
        poseStack.mulPose(Axis.ZP.rotationDegrees(spinDeg));
        PoseStack.Pose pose = poseStack.last();
        emitQuad(buf, pose.pose(), pose.normal(),
                -halfW, -halfH, 0.0F, 0.0F, 1.0F,
                 halfW, -halfH, 0.0F, 1.0F, 1.0F,
                 halfW,  halfH, 0.0F, 1.0F, 0.0F,
                -halfW,  halfH, 0.0F, 0.0F, 0.0F,
                r, g, b, a, true);
        poseStack.popPose();
    }

    public static void emitFacetedDome(
            PoseStack poseStack, VertexConsumer buf,
            float rx, float ry, float rz, boolean hemisphereOnly,
            float uScroll, float vScroll, float uTile, float vTile,
            float r, float g, float b, float a
    ) {
        if (a <= 0.008F || rx <= 0.02F) {
            return;
        }
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        int lonSegs = 8;
        int latRings = hemisphereOnly ? 4 : 6;
        float minPhi = hemisphereOnly ? 0.0F : -Mth.HALF_PI;
        float maxPhi = Mth.HALF_PI;

        for (int lat = 0; lat < latRings; lat++) {
            float f0 = (float) lat / latRings;
            float f1 = (float) (lat + 1) / latRings;
            float phi0 = Mth.lerp(f0, minPhi, maxPhi);
            float phi1 = Mth.lerp(f1, minPhi, maxPhi);
            float sinP0 = Mth.sin(phi0), cosP0 = Mth.cos(phi0);
            float sinP1 = Mth.sin(phi1), cosP1 = Mth.cos(phi1);
            float tv0 = f0 * vTile + vScroll;
            float tv1 = f1 * vTile + vScroll;

            for (int lon = 0; lon < lonSegs; lon++) {
                float g0 = (float) lon / lonSegs;
                float g1 = (float) (lon + 1) / lonSegs;
                float th0 = g0 * Mth.TWO_PI;
                float th1 = g1 * Mth.TWO_PI;
                float c0 = Mth.cos(th0), s0 = Mth.sin(th0);
                float c1 = Mth.cos(th1), s1 = Mth.sin(th1);

                emitQuad(buf, mat, nm,
                        cosP0 * c0 * rx, sinP0 * ry, cosP0 * s0 * rz, g0 * uTile + uScroll, tv0,
                        cosP1 * c0 * rx, sinP1 * ry, cosP1 * s0 * rz, g0 * uTile + uScroll, tv1,
                        cosP1 * c1 * rx, sinP1 * ry, cosP1 * s1 * rz, g1 * uTile + uScroll, tv1,
                        cosP0 * c1 * rx, sinP0 * ry, cosP0 * s1 * rz, g1 * uTile + uScroll, tv0,
                        r, g, b, a, true);
            }
        }
    }

    public static void emitJaggedBolt(
            PoseStack poseStack, VertexConsumer buf,
            Vector3f start, Vector3f end,
            float halfWidth, float jitterScale,
            int segments, int branchCount, int seed, int phaseTick,
            float vScroll, float outerR, float outerG, float outerB, float alpha
    ) {
        if (alpha <= 0.008F || halfWidth <= 0.005F) {
            return;
        }
        Vector3f delta = new Vector3f(end).sub(start);
        float totalLen = delta.length();
        if (totalLen < 0.08F) {
            return;
        }
        Vector3f dir = new Vector3f(delta).div(totalLen);
        Vector3f ref = Math.abs(dir.y) > 0.90F ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
        Vector3f right = new Vector3f(dir).cross(ref).normalize();
        Vector3f up = new Vector3f(right).cross(dir).normalize();

        int segs = Math.max(3, segments);
        Vector3f[] pts = new Vector3f[segs + 1];
        pts[0] = new Vector3f(start);
        pts[segs] = new Vector3f(end);

        int combined = seed ^ (phaseTick * 1103515245 + 12345);
        for (int i = 1; i < segs; i++) {
            float t = (float) i / segs;
            float env = Mth.sin(t * Mth.PI);
            float jx = hashSigned(combined, i * 19 + 1) * jitterScale * env;
            float jy = hashSigned(combined, i * 19 + 7) * jitterScale * env;
            pts[i] = new Vector3f(start).fma(t * totalLen, dir).fma(jx, right).fma(jy, up);
        }

        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        for (int i = 0; i < segs; i++) {
            float v0 = i * 0.55F + vScroll;
            float v1 = (i + 1) * 0.55F + vScroll;
            emitCrossedRibbonSeg(buf, mat, nm, pts[i], pts[i + 1], halfWidth * 1.45F, v0, v1, outerR, outerG, outerB, alpha * 0.85F);
            emitCrossedRibbonSeg(buf, mat, nm, pts[i], pts[i + 1], halfWidth * 0.65F, v0, v1, 0.98F, 0.98F, 1.00F, alpha);
        }

        for (int b = 0; b < branchCount; b++) {
            int anchor = 1 + Math.floorMod(combined + b * 7, Math.max(1, segs - 1));
            if (anchor >= segs) {
                anchor = segs - 1;
            }
            Vector3f bStart = pts[anchor];
            float sideA = hashSigned(combined, 200 + b * 13) * 0.95F;
            float sideB = hashSigned(combined, 205 + b * 13) * 0.95F;
            float bLen = totalLen * (0.16F + 0.14F * hash01(combined, 211 + b * 13));
            Vector3f bDir = new Vector3f(dir).fma(sideA, right).fma(sideB, up).normalize();
            Vector3f bMid = new Vector3f(bStart)
                    .fma(bLen * 0.52F, bDir)
                    .fma(hashSigned(combined, 220 + b) * jitterScale * 0.5F, right)
                    .fma(hashSigned(combined, 225 + b) * jitterScale * 0.5F, up);
            Vector3f bEnd = new Vector3f(bStart).fma(bLen, bDir);

            float bw = halfWidth * 0.68F;
            emitCrossedRibbonSeg(buf, mat, nm, bStart, bMid, bw, vScroll, vScroll + 0.55F, outerR, outerG, outerB, alpha * 0.78F);
            emitCrossedRibbonSeg(buf, mat, nm, bMid, bEnd, bw * 0.55F, vScroll + 0.55F, vScroll + 1.1F, 0.96F, 0.98F, 1.00F, alpha * 0.72F);
        }
    }

    public static void emitCrossedRibbonSeg(
            VertexConsumer buf, Matrix4f mat, Matrix3f nm,
            Vector3f p0, Vector3f p1, float halfW,
            float v0, float v1, float r, float g, float b, float a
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
                r, g, b, a, true);

        emitQuad(buf, mat, nm,
                p0.x - vAx.x * halfW, p0.y - vAx.y * halfW, p0.z - vAx.z * halfW, 0.0F, v0,
                p0.x + vAx.x * halfW, p0.y + vAx.y * halfW, p0.z + vAx.z * halfW, 1.0F, v0,
                p1.x + vAx.x * halfW, p1.y + vAx.y * halfW, p1.z + vAx.z * halfW, 1.0F, v1,
                p1.x - vAx.x * halfW, p1.y - vAx.y * halfW, p1.z - vAx.z * halfW, 0.0F, v1,
                r, g, b, a, true);
    }

    public static void emitHelicalRibbonZ(
            PoseStack poseStack, VertexConsumer buf,
            float zStart, float zEnd, float radiusStart, float radiusEnd,
            float ribbonHalfWidth, float turns, float phaseRad,
            int steps, float vScroll, float r, float g, float b, float a
    ) {
        if (a <= 0.008F || zEnd <= zStart + 0.05F) {
            return;
        }
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        float span = zEnd - zStart;
        for (int i = 0; i < steps; i++) {
            float t0 = (float) i / steps;
            float t1 = (float) (i + 1) / steps;
            float z0 = Mth.lerp(t0, zStart, zEnd);
            float z1 = Mth.lerp(t1, zStart, zEnd);
            float rad0 = Mth.lerp(t0, radiusStart, radiusEnd);
            float rad1 = Mth.lerp(t1, radiusStart, radiusEnd);
            float ang0 = phaseRad + t0 * turns * Mth.TWO_PI;
            float ang1 = phaseRad + t1 * turns * Mth.TWO_PI;
            float c0 = Mth.cos(ang0), s0 = Mth.sin(ang0);
            float c1 = Mth.cos(ang1), s1 = Mth.sin(ang1);

            float env0 = Mth.sin(t0 * Mth.PI);
            float env1 = Mth.sin(t1 * Mth.PI);
            float hw0 = ribbonHalfWidth * (0.35F + 0.65F * env0);
            float hw1 = ribbonHalfWidth * (0.35F + 0.65F * env1);
            float segAlpha = a * (0.35F + 0.65F * Math.max(env0, env1));
            float tv0 = t0 * (span * 0.20F) + vScroll;
            float tv1 = t1 * (span * 0.20F) + vScroll;

            emitQuad(buf, mat, nm,
                    c0 * rad0, s0 * rad0, z0 - hw0, 0.0F, tv0,
                    c0 * (rad0 + hw0 * 0.22F), s0 * (rad0 + hw0 * 0.22F), z0 + hw0, 1.0F, tv0,
                    c1 * (rad1 + hw1 * 0.22F), s1 * (rad1 + hw1 * 0.22F), z1 + hw1, 1.0F, tv1,
                    c1 * rad1, s1 * rad1, z1 - hw1, 0.0F, tv1,
                    r, g, b, segAlpha, true);
        }
    }

    public static void emitCrescentSlash(
            PoseStack poseStack, VertexConsumer buf,
            float arcRadius, float slashDepth, float zOffset,
            float r, float g, float b, float a
    ) {
        if (a <= 0.008F || arcRadius <= 0.05F) {
            return;
        }
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        int segs = 8;
        float maxAz = 62.0F * Mth.DEG_TO_RAD;
        for (int i = 0; i < segs; i++) {
            float u0 = (float) i / segs;
            float u1 = (float) (i + 1) / segs;
            float az0 = Mth.lerp(u0, -maxAz, maxAz);
            float az1 = Mth.lerp(u1, -maxAz, maxAz);

            float x0 = Mth.sin(az0) * arcRadius;
            float z0 = zOffset + Mth.cos(az0) * arcRadius * 0.65F;
            float x1 = Mth.sin(az1) * arcRadius;
            float z1 = zOffset + Mth.cos(az1) * arcRadius * 0.65F;

            float bx0 = Mth.sin(az0) * (arcRadius - slashDepth);
            float bz0 = zOffset + Mth.cos(az0) * (arcRadius - slashDepth) * 0.65F - slashDepth * 0.35F;
            float bx1 = Mth.sin(az1) * (arcRadius - slashDepth);
            float bz1 = zOffset + Mth.cos(az1) * (arcRadius - slashDepth) * 0.65F - slashDepth * 0.35F;

            emitQuad(buf, mat, nm,
                    x0, 0.0F, z0, u0, 0.0F,
                    x1, 0.0F, z1, u1, 0.0F,
                    bx1, 0.0F, bz1, u1, 1.0F,
                    bx0, 0.0F, bz0, u0, 1.0F,
                    r, g, b, a, true);
        }
    }
}
