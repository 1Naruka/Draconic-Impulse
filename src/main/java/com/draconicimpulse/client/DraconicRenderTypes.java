package com.draconicimpulse.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.function.Function;

public final class DraconicRenderTypes extends RenderType {
    private static final Function<ResourceLocation, RenderType> VANILLA_TRANSLUCENT_NO_DEPTH =
            Util.memoize(DraconicRenderTypes::createVanillaTranslucentNoDepth);
    private static final Function<ResourceLocation, RenderType> VANILLA_EMISSIVE_NO_DEPTH =
            Util.memoize(DraconicRenderTypes::createVanillaEmissiveNoDepth);
    private static final Function<ResourceLocation, RenderType> VANILLA_EMISSIVE_CULL_NO_DEPTH =
            Util.memoize(DraconicRenderTypes::createVanillaEmissiveCullNoDepth);
    private static final Function<ResourceLocation, RenderType> SHADER_ADDITIVE_NO_DEPTH =
            Util.memoize(DraconicRenderTypes::createShaderAdditiveNoDepth);
    private static final Function<ResourceLocation, RenderType> SHADER_ADDITIVE_CULL_NO_DEPTH =
            Util.memoize(DraconicRenderTypes::createShaderAdditiveCullNoDepth);

    private DraconicRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                                boolean affectsCrumbling, boolean sortOnUpload, Runnable setup, Runnable clear) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setup, clear);
    }

    public static RenderType translucentVfx(ResourceLocation texture) {
        return ShaderCompat.isShaderPackActive()
                ? SHADER_ADDITIVE_NO_DEPTH.apply(texture)
                : VANILLA_TRANSLUCENT_NO_DEPTH.apply(texture);
    }

    public static RenderType emissiveVfx(ResourceLocation texture) {
        return ShaderCompat.isShaderPackActive()
                ? SHADER_ADDITIVE_NO_DEPTH.apply(texture)
                : VANILLA_EMISSIVE_NO_DEPTH.apply(texture);
    }

    public static RenderType magicEmissive(ResourceLocation texture) {
        return ShaderCompat.isShaderPackActive()
                ? SHADER_ADDITIVE_NO_DEPTH.apply(texture)
                : VANILLA_EMISSIVE_NO_DEPTH.apply(texture);
    }

    public static RenderType solidCutout(ResourceLocation texture) {
        return RenderType.entityCutoutNoCull(texture);
    }

    public static RenderType sacrificeBody(ResourceLocation texture) {
        return RenderType.entityTranslucentCull(texture);
    }

    public static RenderType sacrificeSheen(ResourceLocation texture) {
        return ShaderCompat.isShaderPackActive()
                ? SHADER_ADDITIVE_CULL_NO_DEPTH.apply(texture)
                : VANILLA_EMISSIVE_CULL_NO_DEPTH.apply(texture);
    }

    public static void emitVfxVertex(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            float x, float y, float z,
            float r, float g, float b, float a,
            float u, float v,
            float nx, float ny, float nz,
            float shaderBloomScale
    ) {
        float nLenSq = nx * nx + ny * ny + nz * nz;
        if (!Float.isFinite(nLenSq) || nLenSq < 1.0E-8F) {
            nx = 0.0F;
            ny = 1.0F;
            nz = 0.0F;
        } else if (Math.abs(nLenSq - 1.0F) > 1.0E-3F) {
            float inv = 1.0F / Mth.sqrt(nLenSq);
            nx *= inv;
            ny *= inv;
            nz *= inv;
        }

        float cr = Mth.clamp(r, 0.0F, 1.0F);
        float cg = Mth.clamp(g, 0.0F, 1.0F);
        float cb = Mth.clamp(b, 0.0F, 1.0F);
        float ca = Mth.clamp(a, 0.0F, 1.0F);

        if (ShaderCompat.isShaderPackActive()) {
            // Premultiply RGB by alpha and lift curve slightly so gbuffers_spidereyes gamma-to-linear
            // conversion in deferred shaderpacks (Eclipse/BSL/Luminara) does not crush mid-alpha VFX below discard.
            float liftedAlpha = ca > 0.001F ? Mth.sqrt(ca) * 0.45F + ca * 0.55F : 0.0F;
            float scale = liftedAlpha * shaderBloomScale;
            float coolAtten = (cb > 0.55F && cb > cr) ? 0.88F : 1.0F;
            cr = Mth.clamp(cr * scale, 0.0F, 0.92F);
            cg = Mth.clamp(cg * scale * (coolAtten < 1.0F ? 0.94F : 1.0F), 0.0F, 0.92F);
            cb = Mth.clamp(cb * scale * coolAtten, 0.0F, 0.88F);
            ca = 1.0F;
        }

        buf.vertex(matrix, x, y, z)
                .color(cr, cg, cb, ca)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(normalMatrix, nx, ny, nz)
                .endVertex();
    }

    public static void emitSolidVertex(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            float x, float y, float z,
            float r, float g, float b, float a,
            float u, float v,
            float nx, float ny, float nz,
            int packedLight
    ) {
        float nLenSq = nx * nx + ny * ny + nz * nz;
        if (!Float.isFinite(nLenSq) || nLenSq < 1.0E-8F) {
            nx = 0.0F;
            ny = 1.0F;
            nz = 0.0F;
        } else if (Math.abs(nLenSq - 1.0F) > 1.0E-3F) {
            float inv = 1.0F / Mth.sqrt(nLenSq);
            nx *= inv;
            ny *= inv;
            nz *= inv;
        }

        buf.vertex(matrix, x, y, z)
                .color(Mth.clamp(r, 0.0F, 1.0F), Mth.clamp(g, 0.0F, 1.0F), Mth.clamp(b, 0.0F, 1.0F), Mth.clamp(a, 0.0F, 1.0F))
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(packedLight)
                .normal(normalMatrix, nx, ny, nz)
                .endVertex();
    }

    private static RenderType createVanillaTranslucentNoDepth(ResourceLocation texture) {
        CompositeState state = CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setCullState(NO_CULL)
                .setLightmapState(LIGHTMAP)
                .setOverlayState(OVERLAY)
                .setDepthTestState(LEQUAL_DEPTH_TEST)
                .setWriteMaskState(COLOR_WRITE)
                .createCompositeState(false);
        return create("draconicimpulse_vfx_translucent", DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 256, true, true, state);
    }

    private static RenderType createVanillaEmissiveNoDepth(ResourceLocation texture) {
        CompositeState state = CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setCullState(NO_CULL)
                .setLightmapState(LIGHTMAP)
                .setOverlayState(OVERLAY)
                .setDepthTestState(LEQUAL_DEPTH_TEST)
                .setWriteMaskState(COLOR_WRITE)
                .createCompositeState(false);
        return create("draconicimpulse_vfx_emissive", DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 256, false, true, state);
    }

    private static RenderType createVanillaEmissiveCullNoDepth(ResourceLocation texture) {
        CompositeState state = CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setCullState(CULL)
                .setLightmapState(LIGHTMAP)
                .setOverlayState(OVERLAY)
                .setDepthTestState(LEQUAL_DEPTH_TEST)
                .setWriteMaskState(COLOR_WRITE)
                .createCompositeState(false);
        return create("draconicimpulse_vfx_emissive_cull", DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 256, false, true, state);
    }

    // Routes through Iris/Oculus gbuffers_spidereyes: writes only to the forward emissive buffer without
    // touching depthtex0/depthtex1, water masks, or opaque G-buffers (where blend is disabled in deferred shaders).
    private static RenderType createShaderAdditiveNoDepth(ResourceLocation texture) {
        CompositeState state = CompositeState.builder()
                .setShaderState(RENDERTYPE_EYES_SHADER)
                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                .setTransparencyState(LIGHTNING_TRANSPARENCY)
                .setCullState(NO_CULL)
                .setLightmapState(LIGHTMAP)
                .setOverlayState(OVERLAY)
                .setDepthTestState(LEQUAL_DEPTH_TEST)
                .setWriteMaskState(COLOR_WRITE)
                .createCompositeState(false);
        return create("draconicimpulse_shader_additive", DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 256, false, false, state);
    }

    private static RenderType createShaderAdditiveCullNoDepth(ResourceLocation texture) {
        CompositeState state = CompositeState.builder()
                .setShaderState(RENDERTYPE_EYES_SHADER)
                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                .setTransparencyState(LIGHTNING_TRANSPARENCY)
                .setCullState(CULL)
                .setLightmapState(LIGHTMAP)
                .setOverlayState(OVERLAY)
                .setDepthTestState(LEQUAL_DEPTH_TEST)
                .setWriteMaskState(COLOR_WRITE)
                .createCompositeState(false);
        return create("draconicimpulse_shader_additive_cull", DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 256, false, false, state);
    }
}
