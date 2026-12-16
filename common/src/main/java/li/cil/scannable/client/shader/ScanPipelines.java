/* SPDX-License-Identifier: MIT */

package li.cil.scannable.client.shader;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import li.cil.scannable.api.API;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class ScanPipelines {
    // See scan_effect.fsh.
    public static final String SCAN_EFFECT_UNIFORM = "ScanEffect";
    public static final String SCAN_EFFECT_DEPTH_SAMPLER = "depthTexSampler";

    // See scan_result.fsh.
    public static final String SCAN_RESULT_UNIFORM = "ScanResult";

    // --------------------------------------------------------------------- //

    public static final RenderPipeline SCAN_EFFECT = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
        .withLocation(id("pipeline/scan_effect"))
        .withVertexShader(id("core/scan_effect"))
        .withFragmentShader(id("core/scan_effect"))
        .withBindGroupLayout(BindGroupLayout.builder()
            .withUniform(SCAN_EFFECT_UNIFORM, UniformType.UNIFORM_BUFFER)
            .withSampler(SCAN_EFFECT_DEPTH_SAMPLER)
            .build())
        .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
        .withCull(false)
        .build();

    public static final RenderPipeline SCAN_RESULT = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
        .withLocation(id("pipeline/scan_result"))
        .withVertexShader(id("core/scan_result"))
        .withFragmentShader(id("core/scan_result"))
        .withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION)
        .withBindGroupLayout(BindGroupLayout.builder()
            .withUniform(SCAN_RESULT_UNIFORM, UniformType.UNIFORM_BUFFER)
            .build())
        .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
        .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    public static final RenderPipeline SCANNER_PROGRESS = RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
        .withLocation(id("pipeline/scanner_progress"))
        .withCull(false)
        .build();

    // --------------------------------------------------------------------- //

    private static Identifier id(final String path) {
        return Identifier.fromNamespaceAndPath(API.MOD_ID, path);
    }

    private ScanPipelines() {
    }
}
