package com.lucca.simplylightsmart.original;

import com.lucca.simplylightsmart.SimplyLightSmart;
import com.lucca.simplylightsmart.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;

/** Server-authoritative lifecycle hooks for enabled original-light families. */
@EventBusSubscriber(modid = SimplyLightSmart.MOD_ID)
public final class OriginalLightEvents {
    private OriginalLightEvents() {
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            OriginalLightChunkIndexes.indexPlacedLight(level, event.getPos());
            OriginalLightAdapter.refreshLocal(level, event.getPos());
        }
    }

    @SubscribeEvent
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        for (Direction direction : event.getNotifiedSides()) {
            BlockPos target = event.getPos().relative(direction);
            // A neighbour notification can cross into a chunk still being
            // promoted to FULL. Never make the server thread wait for it:
            // that chunk's own load hook will refresh the lamp when ready.
            LevelChunk targetChunk = level.getChunkSource().getChunkNow(target.getX() >> 4, target.getZ() >> 4);
            if (targetChunk != null && OriginalLightAdapter.isLocallyEnabled(targetChunk.getBlockState(target))) {
                DeferredLightWork.enqueuePositionRefresh(level, target);
            }
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            OriginalLightChunkIndexes.removeBrokenLight(level, event.getPos(), event.getState());
            OriginalLightAdapter.removeTarget(level, event.getPos(), event.getState());
        }
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!(event.getChunk() instanceof LevelChunk chunk)) {
            return;
        }
        if (!chunk.hasData(ModAttachments.ORIGINAL_LIGHT_INDEX)) {
            if (!DeferredLightWork.hasPendingChunkWork(level, chunk.getPos().toLong())) {
                return;
            }
            DeferredLightWork.enqueueLoadedChunk(level, chunk);
            return;
        }
        OriginalLightChunkIndex index = chunk.getData(ModAttachments.ORIGINAL_LIGHT_INDEX);
        if (index.isEmpty() && !index.needsRebuild()) {
            chunk.removeData(ModAttachments.ORIGINAL_LIGHT_INDEX);
            if (!DeferredLightWork.hasPendingChunkWork(level, chunk.getPos().toLong())) {
                return;
            }
        }
        DeferredLightWork.enqueueLoadedChunk(level, chunk);
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            DeferredLightWork.onChunkUnload(level, chunk.getPos().toLong());
        }
    }

    /** Invoked only by {@link DeferredLightWork} after the load tick completes. */
    static void refreshLoadedChunk(ServerLevel level, LevelChunk chunk) {
        OriginalLightChunkIndexes.refreshLoadedChunk(level, chunk);
    }
}
