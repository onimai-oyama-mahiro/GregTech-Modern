package com.gregtechceu.gtceu.client.bloom;

import com.gregtechceu.gtceu.client.renderer.GTRenderTypes;
import com.gregtechceu.gtceu.client.util.TextureMetadataHelper;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.core.config.GTEarlyConfig;
import com.gregtechceu.gtceu.core.mixins.GTMixinPlugin;
import com.gregtechceu.gtceu.core.mixins.client.bloom.BufferBuilderAccessor;
import com.gregtechceu.gtceu.core.mixins.client.bloom.LevelRendererAccessor;
import com.gregtechceu.gtceu.utils.ScopedValue;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.AddSectionGeometryEvent;

import com.mojang.blaze3d.pipeline.RenderCall;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Consumer;

import static com.gregtechceu.gtceu.api.GTValues.MODID_ACEDIUM;
import static com.gregtechceu.gtceu.api.GTValues.MODID_EMBEDDIUM;
import static com.gregtechceu.gtceu.api.GTValues.MODID_SODIUM;
import static com.gregtechceu.gtceu.client.bloom.BloomShaderManager.BLOOM_TARGET;
import static com.gregtechceu.gtceu.core.config.GTEarlyConfig.isModLoaded;

/**
 * The actual rendering logic for bloom
 */
@ApiStatus.Internal
@UtilityClass
public class BloomRenderer {

    static final ReadWriteLock BLOOM_RENDER_LOCK = new ReentrantReadWriteLock();

    @Accessors(fluent = true)
    @Getter
    private static final ScopedValue.Object<SafeMode.BuildContext> bloomChunkContext = new ScopedValue.Object<>();

    public static boolean usesChunkPassBackend() {
        // Acedium cannot consume additional Sodium chunk render passes. Do not select the
        // chunk-pass backend while it is installed; renderBloom() also disables bloom capture there.
        return !SafeMode.enabled() && (isModLoaded(MODID_SODIUM) || isModLoaded(MODID_EMBEDDIUM)) &&
                !isModLoaded(MODID_ACEDIUM);
    }

    @ApiStatus.Internal
    static void renderBloom(Camera camera, PoseStack poseStack, Frustum frustum,
                            Matrix4f frustumMatrix, Matrix4f projectionMatrix, float partialTicks,
                            LevelRenderer levelRenderer, ProfilerFiller profilerFiller) {
        // GTM's chunk bloom depends on extra Sodium render passes (or the safe-mode geometry path
        // which Sodium never bakes). Acedium requires Sodium's default pass layout, so leave bloom
        // off while it is installed instead of risking a pass-layout crash or orphaned native buffers.
        if (isModLoaded(MODID_ACEDIUM)) return;
        if (!BloomShaderManager.isBloomActive()) return;

        Vec3 camPos = camera.getPosition();

        profilerFiller.popPush("gtceu:bloom");
        setupBloomShaderUniforms();
        BLOOM_TARGET.copyDepthFrom(Minecraft.getInstance().getMainRenderTarget());
        GTRenderTypes.bloom().setupRenderState();

        renderSpecialBloom(camera, poseStack, frustum, partialTicks, profilerFiller);

        // safe mode disabled -> use deeper, faster hackery
        if (usesChunkPassBackend()) {
            ((LevelRendererAccessor) levelRenderer).invokeRenderSectionLayer(GTRenderTypes.bloom(),
                    camPos.x, camPos.y, camPos.z, frustumMatrix, projectionMatrix);

            // have to re-setup here. so sad. very aw.
            GTRenderTypes.bloom().setupRenderState();
        }
        // safe mode enabled -> don't draw block bloom the 'normal' way; use BloomSafeMode.drawBlockBloom instead
        else {
            SafeMode.drawBlockBloom(camera, poseStack, frustum, frustumMatrix, projectionMatrix, levelRenderer,
                    profilerFiller);
        }

        processPostEffect(partialTicks, profilerFiller);

        // clear state. again.
        GTRenderTypes.bloom().clearRenderState();

        // profiler section is popped by popPush() in the calling function; don't pop it here
    }

    private static void renderSpecialBloom(Camera camera, PoseStack poseStack, Frustum frustum, float partialTicks,
                                           ProfilerFiller profilerFiller) {
        profilerFiller.push("special");

        // render state is set up & cleared in calling function

        BLOOM_RENDER_LOCK.writeLock().lock();
        try {
            BloomHandler.initializeScheduledRenders();
        } finally {
            BLOOM_RENDER_LOCK.writeLock().unlock();
        }
        if (!BloomHandler.BLOOM_RENDERS.isEmpty()) {
            EffectRenderContext context = EffectRenderContext.getInstance().update(camera, frustum, partialTicks);

            BLOOM_RENDER_LOCK.readLock().lock();
            try {
                BloomHandler.BLOOM_RENDERS.forEach((renderSetup, list) -> {
                    list.draw(poseStack, context);
                });
            } finally {
                BLOOM_RENDER_LOCK.readLock().unlock();
            }

            BLOOM_RENDER_LOCK.writeLock().lock();
            try {
                BloomHandler.removeInvalidatedRenders();
            } finally {
                BLOOM_RENDER_LOCK.writeLock().unlock();
            }
        }

        profilerFiller.pop();
    }

    private static void processPostEffect(float partialTicks, ProfilerFiller profilerFiller) {
        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget mainTarget = minecraft.getMainRenderTarget();

        profilerFiller.push("processPostEffect");

        BloomShaderManager.BLOOM_CHAIN.process(partialTicks);

        mainTarget.bindWrite(false);

        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ZERO,
                GlStateManager.DestFactor.ONE);

        BLOOM_TARGET.blitToScreen(mainTarget.width, mainTarget.height, false);
        BLOOM_TARGET.unbindRead();

        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();

        profilerFiller.pop();
    }

    private static void setupBloomShaderUniforms() {
        final var config = ConfigHolder.INSTANCE.client.bloom;

        // Forcefully insert config values to shader
        BloomShaderManager.BLOOM_CHAIN.setUniform("DepthNear", GameRenderer.PROJECTION_Z_NEAR);
        BloomShaderManager.BLOOM_CHAIN.setUniform("DepthFar", Minecraft.getInstance().gameRenderer.getDepthFar());

        BloomShaderManager.BLOOM_CHAIN.setUniform("SampleStep", config.blurSampleStep);

        BloomShaderManager.BLOOM_CHAIN.setUniform("BloomStrength", config.strength);
        BloomShaderManager.BLOOM_CHAIN.setUniform("BaseBrightness", config.baseBrightness);
        BloomShaderManager.BLOOM_CHAIN.setUniform("MinBrightness", config.minBrightness);
        BloomShaderManager.BLOOM_CHAIN.setUniform("MaxBrightness", config.maxBrightness);
    }

    /// Copies bloom-enabled quads drawn with non-bloom render types
    public static void copyBloomQuad(BakedQuad quad, int[] packedLights, @Nullable RenderType renderType,
                                     Consumer<VertexConsumer> drawConsumer) {
        if (renderType == GTRenderTypes.bloom()) {
            return;
        }

        if (TextureMetadataHelper.hasBloom(quad, packedLights)) {
            SafeMode.BuildContext buildContext = bloomChunkContext().getValue();
            if (buildContext == null) return;

            VertexConsumer vertexConsumer = buildContext.getVertexConsumer();
            if (vertexConsumer != null) {
                drawConsumer.accept(vertexConsumer);
            }
        }
    }

    /**
     * A 'safe mode' for bloom rendering that's less intrusive but slower than the normal implementation.
     */
    @ApiStatus.Internal
    @UtilityClass
    public static class SafeMode {

        /**
         * Bloom buffers used to be allocated at the full chunk-layer size (4 MiB) for every section, even though most
         * sections only contain a few emissive quads. {@link ByteBufferBuilder} grows on demand, so start small and let
         * it expand only for the rare sections that actually need it.
         */
        private static final int INITIAL_BUFFER_SIZE = 256 * 1024;
        private static volatile long levelGeneration;

        // These are only touched on the render thread, except for scheduling and invalidation which also happen there.
        public static Map<SectionPos, VertexBuffer> BLOOM_BUFFERS = new ConcurrentHashMap<>();
        // Legacy section-keyed builders are still used by the Sodium/Embeddium safe-mode block renderer mixins,
        // which do not go through SectionCompiler and therefore cannot use a per-compile BuildContext.
        public static Map<SectionPos, BufferBuilder> BLOOM_BUFFER_BUILDERS = new ConcurrentHashMap<>();
        public static Map<SectionPos, ByteBufferBuilder> BLOOM_BYTE_BUFFERS = new ConcurrentHashMap<>();
        private static final Map<SectionPos, Long> BLOOM_BUILD_GENERATIONS = new ConcurrentHashMap<>();
        private static final Map<SectionPos, Long> LATEST_SECTION_BUILDS = new ConcurrentHashMap<>();
        private static final AtomicLong SECTION_BUILD_SEQUENCE = new AtomicLong();
        private static final Map<SectionPos, AABB> BLOOM_BUFFER_BOUNDS = new ConcurrentHashMap<>();

        /**
         * One section build may be superseded by a newer rebuild task, but the old task keeps running until it
         * notices cancellation. Build state must therefore be private to each compile task/thread instead of being
         * shared by {@link SectionPos}. Sharing it lets two threads write the same buffer and corrupt the vertex
         * counts, which later makes {@link MeshData#sortQuads} read outside the vertex buffer.
         */
        public static final class BuildContext implements AutoCloseable {

            private final SectionPos sectionPos;
            private final long generation;
            private final long sectionBuild;
            private @Nullable BufferBuilder builder;
            private @Nullable ByteBufferBuilder byteBuffer;
            private boolean baked;
            private boolean closed;

            public BuildContext(SectionPos sectionPos) {
                this.sectionPos = sectionPos;
                this.generation = levelGeneration;
                BLOOM_RENDER_LOCK.writeLock().lock();
                try {
                    this.sectionBuild = SECTION_BUILD_SEQUENCE.incrementAndGet();
                    LATEST_SECTION_BUILDS.put(sectionPos, sectionBuild);
                } finally {
                    BLOOM_RENDER_LOCK.writeLock().unlock();
                }
            }

            private boolean isFor(SectionPos section) {
                return this.sectionPos.equals(section);
            }

            private @Nullable VertexConsumer getVertexConsumer() {
                if (closed) return null;
                if (builder == null) {
                    byteBuffer = new ByteBufferBuilder(
                            Math.min(GTRenderTypes.bloom().bufferSize(), INITIAL_BUFFER_SIZE));
                    builder = new BufferBuilder(byteBuffer, GTRenderTypes.bloom().mode(),
                            GTRenderTypes.bloom().format());
                }
                return builder;
            }

            public void bake(VertexSorting vertexSorting) {
                if (closed || baked) return;
                if (generation != levelGeneration || !isLatestSectionBuild(sectionPos, sectionBuild)) {
                    close();
                    return;
                }
                // AddSectionGeometryEvent renderers run after SectionCompiler has collected block geometry. The
                // first bake therefore sees every bloom vertex for this compile and the RETURN hook's second bake
                // must not invalidate the buffer the first one just uploaded.
                baked = true;
                if (builder == null) {
                    invalidateSectionDataIfLatest(sectionPos, sectionBuild);
                    return;
                }

                BufferBuilder currentBuilder = builder;
                ByteBufferBuilder currentBuffer = byteBuffer;
                builder = null;
                byteBuffer = null;

                if (!((BufferBuilderAccessor) currentBuilder).isBuilding()) {
                    if (currentBuffer != null) {
                        currentBuffer.close();
                    }
                    invalidateSectionDataIfLatest(sectionPos, sectionBuild);
                    return;
                }

                MeshData mesh = currentBuilder.build();
                if (mesh == null) {
                    if (currentBuffer != null) {
                        currentBuffer.close();
                    }
                    invalidateSectionDataIfLatest(sectionPos, sectionBuild);
                    return;
                }

                finishBloomBuffer(sectionPos, mesh, currentBuffer, vertexSorting, generation, sectionBuild);
            }

            @Override
            public void close() {
                if (closed) return;
                closed = true;
                builder = null;
                if (byteBuffer != null) {
                    byteBuffer.close();
                    byteBuffer = null;
                }
                if (!baked) {
                    removeLatestSectionBuildIfCurrent(sectionPos, sectionBuild);
                }
            }
        }

        public static boolean enabled() {
            return GTMixinPlugin.isOptionEnabled(GTEarlyConfig.BLOOM_SAFE_MODE);
        }

        @SubscribeEvent
        public static void registerSafeModeChunkGeometryRenderer(AddSectionGeometryEvent event) {
            if (BloomRenderer.usesChunkPassBackend()) return;
            if (!BloomShaderManager.isBloomActive()) return;

            final BlockPos sectionMinBlock = event.getSectionOrigin().immutable();
            final SectionPos sectionOrigin = SectionPos.of(sectionMinBlock);

            event.addRenderer(context -> {
                BuildContext buildContext = BloomRenderer.bloomChunkContext().getValue();
                if (buildContext != null && !buildContext.isFor(sectionOrigin)) return;

                Vector3f camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().toVector3f();
                camPos = camPos.sub(sectionMinBlock.getX(), sectionMinBlock.getY(), sectionMinBlock.getZ());
                VertexSorting vertexSorting = VertexSorting.byDistance(camPos);

                if (buildContext != null) {
                    buildContext.bake(vertexSorting);
                } else {
                    bakeBloomChunkBuffers(sectionOrigin, vertexSorting);
                }
            });
        }

        private static void drawBlockBloom(Camera camera, PoseStack poseStack, Frustum frustum,
                                           Matrix4f frustumMatrix, Matrix4f projectionMatrix,
                                           LevelRenderer levelRenderer, ProfilerFiller profilerFiller) {
            // re-setup in case someone touched-a my spaghetti
            GTRenderTypes.bloom().setupRenderState();

            Vec3 camPos = camera.getPosition();
            profilerFiller.push("safe_mode");

            ShaderInstance shader = setupBlockShaderUniforms(frustumMatrix, projectionMatrix);
            Uniform chunkOffset = shader.CHUNK_OFFSET;

            BLOOM_RENDER_LOCK.readLock().lock();
            try {
                for (var entry : BLOOM_BUFFERS.entrySet()) {
                    SectionPos sectionPos = entry.getKey();
                    VertexBuffer buffer = entry.getValue();

                    // noinspection ConstantValue it just isn't annotated :))
                    if (buffer.isInvalid() || buffer.getFormat() == null) {
                        // return early if buffer is invalid or has no vertex data
                        continue;
                    }
                    AABB sectionBounds = BLOOM_BUFFER_BOUNDS.get(sectionPos);
                    if (sectionBounds != null && !frustum.isVisible(sectionBounds)) {
                        continue;
                    }

                    if (chunkOffset != null) {
                        chunkOffset.set(sectionPos.minBlockX() - (float) camPos.x(),
                                sectionPos.minBlockY() - (float) camPos.y(),
                                sectionPos.minBlockZ() - (float) camPos.z());
                        chunkOffset.upload();
                    }

                    buffer.bind();
                    buffer.draw();
                }
            } finally {
                BLOOM_RENDER_LOCK.readLock().unlock();
            }

            if (chunkOffset != null) {
                chunkOffset.set(0.0f, 0.0f, 0.0f);
            }
            shader.clear();
            VertexBuffer.unbind();

            // pop the "safe_mode" profiler section before posting forge render stage event
            profilerFiller.pop();

            ClientHooks.dispatchRenderStage(BloomHandler.RenderStage.AFTER_BLOOM, levelRenderer,
                    poseStack, frustumMatrix, projectionMatrix, levelRenderer.getTicks(), camera, frustum);
        }

        private static void finishBloomBuffer(SectionPos sectionPos, MeshData mesh, @Nullable ByteBufferBuilder byteBuffer,
                                              VertexSorting vertexSorting, long buildGeneration,
                                              long sectionBuild) {
            BLOOM_RENDER_LOCK.writeLock().lock();
            try {
                long worldGeneration = levelGeneration;
                boolean isStillCurrent = buildGeneration == worldGeneration &&
                        isLatestSectionBuild(sectionPos, sectionBuild);
                if (byteBuffer != null && isStillCurrent) {
                    try {
                        mesh.sortQuads(byteBuffer, vertexSorting);
                    } catch (RuntimeException | Error e) {
                        mesh.close();
                        byteBuffer.close();
                        throw e;
                    }
                }
                if (!isStillCurrent) {
                    mesh.close();
                    if (byteBuffer != null) {
                        byteBuffer.close();
                    }
                    removeLatestSectionBuildLocked(sectionPos, sectionBuild);
                    return;
                }

                RenderCall upload = () -> {
                    try {
                        if (buildGeneration != levelGeneration || !isLatestSectionBuild(sectionPos, sectionBuild)) {
                            mesh.close();
                            if (byteBuffer != null) {
                                byteBuffer.close();
                            }
                            return;
                        }
                        try {
                            VertexBuffer vertexBuffer = BLOOM_BUFFERS.computeIfAbsent(sectionPos,
                                    $ -> new VertexBuffer(VertexBuffer.Usage.STATIC));
                            BLOOM_BUFFER_BOUNDS.computeIfAbsent(sectionPos,
                                    pos -> new AABB(pos.minBlockX(), pos.minBlockY(), pos.minBlockZ(),
                                            pos.minBlockX() + 16, pos.minBlockY() + 16, pos.minBlockZ() + 16));
                            uploadBloomBuffer(mesh, vertexBuffer);
                        } finally {
                            mesh.close();
                            // The sorted index data lives in the same native buffer as the vertices. Keep that buffer
                            // alive until VertexBuffer.upload has copied both buffers to the GPU, then always free it.
                            // Without this close, every section rebuild leaked a full native allocation.
                            if (byteBuffer != null) {
                                byteBuffer.close();
                            }
                        }
                    } finally {
                        // A section with no in-flight compile no longer needs its build marker. Older tasks that
                        // finish later see the missing marker and discard their stale bloom geometry.
                        removeLatestSectionBuildIfCurrent(sectionPos, sectionBuild);
                    }
                };
                if (RenderSystem.isOnRenderThread()) {
                    upload.execute();
                } else {
                    RenderSystem.recordRenderCall(upload);
                }
            } finally {
                BLOOM_RENDER_LOCK.writeLock().unlock();
            }
        }

        private static void uploadBloomBuffer(MeshData mesh, VertexBuffer buffer) {
            if (!buffer.isInvalid()) {
                buffer.bind();
                buffer.upload(mesh);
                VertexBuffer.unbind();
            }
        }

        public static BufferBuilder getOrStartBloomBuffer(SectionPos sectionPos) {
            BLOOM_RENDER_LOCK.writeLock().lock();
            try {
                return BLOOM_BUFFER_BUILDERS.computeIfAbsent(sectionPos, $ -> {
                    BLOOM_BUILD_GENERATIONS.putIfAbsent(sectionPos, levelGeneration);
                    ByteBufferBuilder byteBuffer = BLOOM_BYTE_BUFFERS.computeIfAbsent(sectionPos,
                            unused -> new ByteBufferBuilder(
                                    Math.min(GTRenderTypes.bloom().bufferSize(), INITIAL_BUFFER_SIZE)));

                    return new BufferBuilder(byteBuffer, GTRenderTypes.bloom().mode(), GTRenderTypes.bloom().format());
                });
            } finally {
                BLOOM_RENDER_LOCK.writeLock().unlock();
            }
        }

        public static void bakeBloomChunkBuffers(SectionPos sectionPos, VertexSorting vertexSorting) {
            if (!BloomShaderManager.isBloomActive()) return;

            BLOOM_RENDER_LOCK.writeLock().lock();
            try {
                BufferBuilder builder = BLOOM_BUFFER_BUILDERS.get(sectionPos);
                if (builder == null || !((BufferBuilderAccessor) builder).isBuilding()) {
                    discardBloomBuffer(sectionPos);
                    invalidateSectionDataLocked(sectionPos);
                    return;
                }

                MeshData mesh = builder.build();
                if (mesh == null) {
                    discardBloomBuffer(sectionPos);
                    invalidateSectionDataLocked(sectionPos);
                    return;
                }

                BLOOM_BUFFER_BUILDERS.remove(sectionPos);
                ByteBufferBuilder byteBuffer = BLOOM_BYTE_BUFFERS.remove(sectionPos);
                Long buildGeneration = BLOOM_BUILD_GENERATIONS.remove(sectionPos);
                finishBloomBuffer(sectionPos, mesh, byteBuffer, vertexSorting,
                        buildGeneration == null ? -1L : buildGeneration, 0L);
            } finally {
                BLOOM_RENDER_LOCK.writeLock().unlock();
            }
        }

        private static void discardBloomBuffer(SectionPos sectionPos) {
            BLOOM_BUFFER_BUILDERS.remove(sectionPos);
            BLOOM_BUILD_GENERATIONS.remove(sectionPos);
            ByteBufferBuilder byteBuffer = BLOOM_BYTE_BUFFERS.remove(sectionPos);
            if (byteBuffer != null) {
                byteBuffer.close();
            }
        }

        /// @return the shader to use for drawing block bloom.
        private static ShaderInstance setupBlockShaderUniforms(Matrix4f frustumMatrix, Matrix4f projectionMatrix) {
            ShaderInstance shader = RenderSystem.getShader();
            assert shader != null;

            shader.setDefaultUniforms(VertexFormat.Mode.QUADS, frustumMatrix, projectionMatrix,
                    Minecraft.getInstance().getWindow());
            shader.apply();

            return shader;
        }

        static void invalidateLevelData() {
            BLOOM_RENDER_LOCK.writeLock().lock();
            try {
                BLOOM_BUFFERS.values().forEach(VertexBuffer::close);
                BLOOM_BUFFERS.clear();
                BLOOM_BUFFER_BOUNDS.clear();
                BLOOM_BUILD_GENERATIONS.clear();
                LATEST_SECTION_BUILDS.clear();
                // Build buffers live in per-compile contexts and are owned by their compile thread. A new
                // generation makes those contexts discard their result if the world unloads while they are running.
                levelGeneration++;
            } finally {
                BLOOM_RENDER_LOCK.writeLock().unlock();
            }
        }

        static void invalidateSectionData(SectionPos sectionPos) {
            BLOOM_RENDER_LOCK.writeLock().lock();

            try {
                invalidateSectionDataLocked(sectionPos);
            } finally {
                BLOOM_RENDER_LOCK.writeLock().unlock();
            }
        }

        private static void invalidateSectionDataIfLatest(SectionPos sectionPos, long sectionBuild) {
            BLOOM_RENDER_LOCK.writeLock().lock();
            try {
                if (isLatestSectionBuild(sectionPos, sectionBuild)) {
                    invalidateSectionDataLocked(sectionPos);
                }
            } finally {
                BLOOM_RENDER_LOCK.writeLock().unlock();
            }
        }

        private static boolean isLatestSectionBuild(SectionPos sectionPos, long sectionBuild) {
            return sectionBuild == 0L ||
                    Long.valueOf(sectionBuild).equals(LATEST_SECTION_BUILDS.get(sectionPos));
        }

        private static void removeLatestSectionBuildIfCurrent(SectionPos sectionPos, long sectionBuild) {
            if (sectionBuild == 0L) return;
            BLOOM_RENDER_LOCK.writeLock().lock();
            try {
                removeLatestSectionBuildLocked(sectionPos, sectionBuild);
            } finally {
                BLOOM_RENDER_LOCK.writeLock().unlock();
            }
        }

        private static void removeLatestSectionBuildLocked(SectionPos sectionPos, long sectionBuild) {
            if (sectionBuild != 0L) {
                LATEST_SECTION_BUILDS.remove(sectionPos, sectionBuild);
            }
        }

        private static void invalidateSectionDataLocked(SectionPos sectionPos) {
            LATEST_SECTION_BUILDS.remove(sectionPos);
            VertexBuffer buffer = BLOOM_BUFFERS.remove(sectionPos);
            BLOOM_BUFFER_BOUNDS.remove(sectionPos);

            if (buffer != null) {
                if (!RenderSystem.isOnRenderThread()) {
                    RenderSystem.recordRenderCall(buffer::close);
                } else {
                    buffer.close();
                }
            }
        }
    }
}
