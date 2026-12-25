package com.gregtechceu.gtceu.api.item.spoilage;

import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.common.block.ItemPipeBlock;
import com.gregtechceu.gtceu.utils.GTUtil;
import com.gregtechceu.gtceu.utils.LevelAttached;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.ticks.*;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import lombok.Getter;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * Handles spoilage updates for block entities that aren't GT machines.<br>
 */
public class BlockSpoilTicker {

    private static final LevelAttached<BlockSpoilTicker> TICKERS = new LevelAttached<>(
            BlockSpoilTicker::new);

    public static final int MAX_TICKS_PER_UPDATE = 128;
    public static final long UPDATE_FREQUENCY = 10;
    public static final long INITIAL_TICK_DELAY = 5;

    private static final Set<Class<? extends Block>> BLACKLISTED_BLOCKS = ReferenceOpenHashSet
            .of(MetaMachineBlock.class, ItemPipeBlock.class);

    public static BlockSpoilTicker get(ServerLevel level) {
        return TICKERS.get(level);
    }

    private final ServerLevel level;
    @Getter
    private final LevelTicks<Block> blockTicks;

    private BlockSpoilTicker(LevelAccessor levelAccessor) {
        if (!(levelAccessor instanceof ServerLevel sLvl)) {
            throw new IllegalArgumentException("BlockSpoilTicker only works on servers!");
        }

        this.level = sLvl;
        this.blockTicks = new LevelTicks<>(this::isPositionTickingWithEntitiesLoaded, level.getProfilerSupplier());
    }

    public static void blacklistBlockClass(Class<? extends Block> clazz) {
        BLACKLISTED_BLOCKS.add(clazz);
    }

    private ScheduledTick<Block> createTick(Block block, BlockPos pos, long delay, TickPriority priority) {
        return new ScheduledTick<>(block, pos, level.getGameTime() + delay, priority, level.nextSubTickCount());
    }

    @ApiStatus.Internal
    public void scheduleInitialTick(BlockState state, BlockPos pos) {
        // assume this method is only called on positions that are loaded because it's internal and all callers check the position is loaded
        if (!canAddBlockTicker(state)) return;

        Block block = state.getBlock();
        if (this.blockTicks.hasScheduledTick(pos, block)) {
            return;
        }

        this.innerScheduleInitialTick(block, pos);
    }

    private void innerScheduleInitialTick(Block block, BlockPos pos) {
        this.scheduleTick(block, pos, BlockSpoilTicker.INITIAL_TICK_DELAY, TickPriority.EXTREMELY_HIGH);
    }

    @ApiStatus.Internal
    public void scheduleTick(Block block, BlockPos pos, long delay, TickPriority priority) {
        this.blockTicks.schedule(this.createTick(block, pos, delay, priority));
    }

    // region event listeners

    @ApiStatus.Internal
    public void tick() {
        long gameTime = this.level.getGameTime();
        this.blockTicks.tick(gameTime, MAX_TICKS_PER_UPDATE, (pos, block) -> {
            if (!level.getBlockState(pos).is(block)) {
                return;
            }
            IItemHandlerModifiable handler;
            boolean anyHandlerPresent = false;

            for (Direction side : GTUtil.DIRECTIONS) {
                handler = resolveHandler(level, pos, side);
                if (handler != null) {
                    anyHandlerPresent = true;
                    SpoilUtils.updateBlockItemHandler(handler, level, pos);
                }
            }

            handler = resolveHandler(level, pos, null);
            if (handler != null) {
                anyHandlerPresent = true;
                SpoilUtils.updateBlockItemHandler(handler, level, pos);
            }

            if (!anyHandlerPresent) return;

            // reschedule another update
            this.scheduleTick(block, pos, UPDATE_FREQUENCY, TickPriority.NORMAL);
        });
    }

    private @Nullable IItemHandlerModifiable resolveHandler(Level level, BlockPos pos, @Nullable Direction side) {
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
        return handler instanceof IItemHandlerModifiable m ? m : null;
    }

    @SuppressWarnings("RedundantIfStatement") // neater this way
    private static boolean canAddBlockTicker(BlockState state) {
        if (state.isAir()) return false;

        final Block block = state.getBlock();
        if (BLACKLISTED_BLOCKS.stream().anyMatch(v -> v.isAssignableFrom(block.getClass()))) return false;
        if (!GTCapabilityHelper.isBlockRegistered(Capabilities.ItemHandler.BLOCK, block)) return false;

        return true;
    }

    @ApiStatus.Internal
    public void chunkLoaded(LevelChunk chunk) {
        // This is a transient set of scheduled ticks, not world data. Rebuilding it from the chunk's
        // containers on load is cheaper than serializing a tick list into every saved chunk.
        this.blockTicks.addContainer(chunk.getPos(), new LevelChunkTicks<>());
    }

    @ApiStatus.Internal
    public void chunkUnloaded(LevelChunk chunk) {
        this.blockTicks.removeContainer(chunk.getPos());
    }

    @ApiStatus.Internal
    public void unpackChunkTicks(LevelChunk chunk) {
        // Item handlers live on block entities. Scanning all ~100k block states in a chunk just to
        // find those few handlers was one of the hottest server-thread paths during chunk ticks.
        for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
            BlockState state = blockEntity.getBlockState();
            if (!canAddBlockTicker(state)) continue;

            BlockPos pos = blockEntity.getBlockPos();
            if (!this.blockTicks.hasScheduledTick(pos, state.getBlock())) {
                this.innerScheduleInitialTick(state.getBlock(), pos);
            }
        }
    }

    private boolean isPositionTickingWithEntitiesLoaded(long chunkPos) {
        return level.areEntitiesLoaded(chunkPos) && level.getChunkSource().isPositionTicking(chunkPos);
    }

    /**
     * Reads (and then discards on the next save) ticks persisted by older GTM versions. Keeping the
     * serializer registered avoids unknown-attachment warnings when loading those worlds.
     */
    public static class LegacyChunkTickSerializer implements IAttachmentSerializer<ListTag, LevelChunkTicks<Block>> {

        public static final LegacyChunkTickSerializer INSTANCE = new LegacyChunkTickSerializer();

        @Override
        public LevelChunkTicks<Block> read(IAttachmentHolder holder, ListTag tag, HolderLookup.Provider provider) {
            return new LevelChunkTicks<>();
        }

        @Override
        public @Nullable ListTag write(LevelChunkTicks<Block> attachment, HolderLookup.Provider provider) {
            return null;
        }
    }
}
