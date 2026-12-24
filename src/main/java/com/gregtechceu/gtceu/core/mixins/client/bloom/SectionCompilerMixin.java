package com.gregtechceu.gtceu.core.mixins.client.bloom;

import com.gregtechceu.gtceu.client.bloom.BloomRenderer;
import com.gregtechceu.gtceu.client.bloom.BloomShaderManager;

import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.SectionPos;

import com.mojang.blaze3d.vertex.VertexSorting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {

    @Inject(method = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;",
            at = @At(value = "INVOKE",
                     target = "Lnet/minecraft/util/RandomSource;create()Lnet/minecraft/util/RandomSource;"))
    private void gtceu$initBloomContextData(SectionPos sectionPos, RenderChunkRegion region,
                                            VertexSorting vertexSorting, SectionBufferBuilderPack builders,
                                            List<?> additionalRenderers,
                                            CallbackInfoReturnable<SectionCompiler.Results> cir) {
        if (!BloomShaderManager.isBloomActive()) return;

        // A previous compile on this worker may have died before its return hook. Discard that context first.
        var previous = BloomRenderer.bloomChunkContext().getValue();
        if (previous != null) {
            previous.close();
            BloomRenderer.bloomChunkContext().close();
        }

        // intentionally no 'try'-with-resources statement; closed in 'gtceu$clearBloomContextData'
        BloomRenderer.bloomChunkContext()
                .with(new BloomRenderer.SafeMode.BuildContext(sectionPos));
    }

    @Inject(method = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;",
            at = @At("RETURN"))
    private void gtceu$clearBloomContextData(SectionPos sectionPos, RenderChunkRegion region,
                                             VertexSorting vertexSorting, SectionBufferBuilderPack builders,
                                             List<?> additionalRenderers,
                                             CallbackInfoReturnable<SectionCompiler.Results> cir) {
        var buildContext = BloomRenderer.bloomChunkContext().getValue();
        try {
            if (buildContext != null && BloomShaderManager.isBloomActive()) {
                buildContext.bake(vertexSorting);
            }
        } finally {
            if (buildContext != null) {
                buildContext.close();
            }
            BloomRenderer.bloomChunkContext().close();
        }
    }
}
