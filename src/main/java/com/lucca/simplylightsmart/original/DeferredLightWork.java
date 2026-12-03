package com.lucca.simplylightsmart.original;

import com.lucca.simplylightsmart.SimplyLightSmart;
import com.lucca.simplylightsmart.smart.SmartSwitchBlockEntity;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Defers light writes until a server tick after the event that discovered
 * them. This prevents callbacks during chunk restoration from re-entering a
 * mod's chunk or lighting implementation.
 */
@EventBusSubscriber(modid = SimplyLightSmart.MOD_ID)
public final class DeferredLightWork {
    private static final Map<ServerLevel, Long2ObjectOpenHashMap<PendingChunk>> CHUNK_REFRESHES = new IdentityHashMap<>();
    private static final Map<ServerLevel, Long2LongOpenHashMap> POSITION_REFRESHES = new IdentityHashMap<>();
    private static final Map<ServerLevel, Long2ObjectOpenHashMap<PendingSwitch>> SWITCH_REFRESHES = new IdentityHashMap<>();

    private DeferredLightWork() {
    }

    /** Returns true if a deferred chunk refresh is already queued for this chunk. */
    public static boolean hasPendingChunkWork(ServerLevel level, long chunkPosLong) {
        if (CHUNK_REFRESHES.isEmpty()) {
            return false;
        }
        Long2ObjectOpenHashMap<PendingChunk> chunks = CHUNK_REFRESHES.get(level);
        return chunks != null && chunks.containsKey(chunkPosLong);
    }

    /** Records a fully loaded chunk without inspecting or modifying it. */
    public static void enqueueLoadedChunk(ServerLevel level, LevelChunk chunk) {
        Long2ObjectOpenHashMap<PendingChunk> chunks = CHUNK_REFRESHES.computeIfAbsent(
                level, ignored -> new Long2ObjectOpenHashMap<>());
        chunks.put(chunk.getPos().toLong(), new PendingChunk(chunk, nextTick(level.getServer())));
    }

    /** Records one known-light position for a later redstone refresh. */
    public static void enqueuePositionRefresh(ServerLevel level, BlockPos pos) {
        Long2LongOpenHashMap positions = POSITION_REFRESHES.computeIfAbsent(
                level, ignored -> new Long2LongOpenHashMap());
        positions.put(pos.asLong(), nextTick(level.getServer()));
    }

    /**
     * Defers a linked target without loading its chunk. The position refresh is
     * applied only if that chunk is still loaded when its turn arrives.
     */
    public static void enqueueLinkedTargetRefresh(ServerLevel sourceLevel, GlobalPos target) {
        ServerLevel targetLevel = sourceLevel.getServer().getLevel(target.dimension());
        if (targetLevel != null) {
            enqueuePositionRefresh(targetLevel, target.pos());
        }
    }

    /** Records a Switch whose persisted state has just become available. */
    public static void enqueueSwitchInitialization(ServerLevel level, BlockPos pos, SmartSwitchBlockEntity switchEntity) {
        Long2ObjectOpenHashMap<PendingSwitch> switches = SWITCH_REFRESHES.computeIfAbsent(
                level, ignored -> new Long2ObjectOpenHashMap<>());
        long posLong = pos.asLong();
        long eligibleTick = nextTick(level.getServer());
        PendingSwitch current = switches.get(posLong);
        if (current == null) {
            switches.put(posLong, new PendingSwitch(switchEntity, true, eligibleTick));
        } else {
            switches.put(posLong, new PendingSwitch(switchEntity, true, Math.min(current.eligibleTick(), eligibleTick)));
        }
    }

    /** Records a normal redstone-driven Switch refresh. */
    public static void enqueueSwitchRefresh(ServerLevel level, BlockPos pos, SmartSwitchBlockEntity switchEntity) {
        Long2ObjectOpenHashMap<PendingSwitch> switches = SWITCH_REFRESHES.computeIfAbsent(
                level, ignored -> new Long2ObjectOpenHashMap<>());
        long posLong = pos.asLong();
        long eligibleTick = nextTick(level.getServer());
        PendingSwitch current = switches.get(posLong);
        if (current == null) {
            switches.put(posLong, new PendingSwitch(switchEntity, false, eligibleTick));
        } else {
            switches.put(posLong, new PendingSwitch(
                    switchEntity, current.initialize(), Math.min(current.eligibleTick(), eligibleTick)));
        }
    }

    /** Drops any pending deferred work belonging to a chunk that is being unloaded. */
    public static void onChunkUnload(ServerLevel level, long chunkPosLong) {
        if (CHUNK_REFRESHES.isEmpty() && POSITION_REFRESHES.isEmpty() && SWITCH_REFRESHES.isEmpty()) {
            return;
        }
        Long2ObjectOpenHashMap<PendingChunk> chunks = CHUNK_REFRESHES.get(level);
        if (chunks != null) {
            chunks.remove(chunkPosLong);
            if (chunks.isEmpty()) {
                CHUNK_REFRESHES.remove(level);
            }
        }
        int chunkX = ChunkPos.getX(chunkPosLong);
        int chunkZ = ChunkPos.getZ(chunkPosLong);
        Long2LongOpenHashMap positions = POSITION_REFRESHES.get(level);
        if (positions != null) {
            ObjectIterator<Long2LongMap.Entry> iterator = positions.long2LongEntrySet().fastIterator();
            while (iterator.hasNext()) {
                long posLong = iterator.next().getLongKey();
                if ((BlockPos.getX(posLong) >> 4) == chunkX && (BlockPos.getZ(posLong) >> 4) == chunkZ) {
                    iterator.remove();
                }
            }
            if (positions.isEmpty()) {
                POSITION_REFRESHES.remove(level);
            }
        }
        Long2ObjectOpenHashMap<PendingSwitch> switches = SWITCH_REFRESHES.get(level);
        if (switches != null) {
            ObjectIterator<Long2ObjectMap.Entry<PendingSwitch>> iterator = switches.long2ObjectEntrySet().fastIterator();
            while (iterator.hasNext()) {
                long posLong = iterator.next().getLongKey();
                if ((BlockPos.getX(posLong) >> 4) == chunkX && (BlockPos.getZ(posLong) >> 4) == chunkZ) {
                    iterator.remove();
                }
            }
            if (switches.isEmpty()) {
                SWITCH_REFRESHES.remove(level);
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (CHUNK_REFRESHES.isEmpty() && POSITION_REFRESHES.isEmpty() && SWITCH_REFRESHES.isEmpty()) {
            return;
        }
        long currentTick = event.getServer().getTickCount();
        if (!CHUNK_REFRESHES.isEmpty()) {
            processChunks(currentTick);
        }
        if (!POSITION_REFRESHES.isEmpty()) {
            processPositions(currentTick);
        }
        if (!SWITCH_REFRESHES.isEmpty()) {
            processSwitches(currentTick);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        CHUNK_REFRESHES.clear();
        POSITION_REFRESHES.clear();
        SWITCH_REFRESHES.clear();
    }

    private static void processChunks(long currentTick) {
        List<ReadyChunk> ready = null;
        Iterator<Map.Entry<ServerLevel, Long2ObjectOpenHashMap<PendingChunk>>> levelIterator =
                CHUNK_REFRESHES.entrySet().iterator();
        while (levelIterator.hasNext()) {
            Map.Entry<ServerLevel, Long2ObjectOpenHashMap<PendingChunk>> levelEntry = levelIterator.next();
            ServerLevel level = levelEntry.getKey();
            Long2ObjectOpenHashMap<PendingChunk> chunks = levelEntry.getValue();
            ObjectIterator<Long2ObjectMap.Entry<PendingChunk>> chunkIterator =
                    chunks.long2ObjectEntrySet().fastIterator();
            while (chunkIterator.hasNext()) {
                Long2ObjectMap.Entry<PendingChunk> entry = chunkIterator.next();
                PendingChunk pending = entry.getValue();
                if (pending.eligibleTick() > currentTick) {
                    continue;
                }
                long chunkPosLong = entry.getLongKey();
                chunkIterator.remove();
                if (ready == null) {
                    ready = new ArrayList<>();
                }
                ready.add(new ReadyChunk(level, chunkPosLong, pending.chunk()));
            }
            if (chunks.isEmpty()) {
                levelIterator.remove();
            }
        }
        if (ready == null) {
            return;
        }
        for (ReadyChunk item : ready) {
            LevelChunk current = item.level().getChunkSource().getChunkNow(
                    ChunkPos.getX(item.chunkPos()), ChunkPos.getZ(item.chunkPos()));
            if (current == item.chunk()) {
                OriginalLightEvents.refreshLoadedChunk(item.level(), current);
            }
        }
    }

    private static void processPositions(long currentTick) {
        List<ReadyPosition> ready = null;
        Iterator<Map.Entry<ServerLevel, Long2LongOpenHashMap>> levelIterator =
                POSITION_REFRESHES.entrySet().iterator();
        while (levelIterator.hasNext()) {
            Map.Entry<ServerLevel, Long2LongOpenHashMap> levelEntry = levelIterator.next();
            ServerLevel level = levelEntry.getKey();
            Long2LongOpenHashMap positions = levelEntry.getValue();
            ObjectIterator<Long2LongMap.Entry> posIterator = positions.long2LongEntrySet().fastIterator();
            while (posIterator.hasNext()) {
                Long2LongMap.Entry entry = posIterator.next();
                if (entry.getLongValue() > currentTick) {
                    continue;
                }
                long posLong = entry.getLongKey();
                posIterator.remove();
                if (ready == null) {
                    ready = new ArrayList<>();
                }
                ready.add(new ReadyPosition(level, posLong));
            }
            if (positions.isEmpty()) {
                levelIterator.remove();
            }
        }
        if (ready == null) {
            return;
        }
        for (ReadyPosition item : ready) {
            BlockPos pos = BlockPos.of(item.pos());
            LevelChunk chunk = item.level().getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk != null) {
                OriginalLightAdapter.refreshLocal(item.level(), pos);
            }
        }
    }

    private static void processSwitches(long currentTick) {
        List<ReadySwitch> ready = null;
        Iterator<Map.Entry<ServerLevel, Long2ObjectOpenHashMap<PendingSwitch>>> levelIterator =
                SWITCH_REFRESHES.entrySet().iterator();
        while (levelIterator.hasNext()) {
            Map.Entry<ServerLevel, Long2ObjectOpenHashMap<PendingSwitch>> levelEntry = levelIterator.next();
            ServerLevel level = levelEntry.getKey();
            Long2ObjectOpenHashMap<PendingSwitch> switches = levelEntry.getValue();
            ObjectIterator<Long2ObjectMap.Entry<PendingSwitch>> switchIterator =
                    switches.long2ObjectEntrySet().fastIterator();
            while (switchIterator.hasNext()) {
                Long2ObjectMap.Entry<PendingSwitch> entry = switchIterator.next();
                PendingSwitch pending = entry.getValue();
                if (pending.eligibleTick() > currentTick) {
                    continue;
                }
                long posLong = entry.getLongKey();
                switchIterator.remove();
                if (ready == null) {
                    ready = new ArrayList<>();
                }
                ready.add(new ReadySwitch(level, posLong, pending.switchEntity(), pending.initialize()));
            }
            if (switches.isEmpty()) {
                levelIterator.remove();
            }
        }
        if (ready == null) {
            return;
        }
        for (ReadySwitch item : ready) {
            BlockPos pos = BlockPos.of(item.pos());
            if (item.level().getBlockEntity(pos) != item.switchEntity()) {
                continue;
            }
            if (item.initialize()) {
                item.switchEntity().initializeAfterLoad();
            } else {
                item.switchEntity().refreshSignal();
            }
        }
    }

    private static long nextTick(MinecraftServer server) {
        return (long) server.getTickCount() + 1L;
    }

    private record PendingChunk(LevelChunk chunk, long eligibleTick) {
    }

    private record PendingSwitch(SmartSwitchBlockEntity switchEntity, boolean initialize, long eligibleTick) {
    }

    private record ReadyChunk(ServerLevel level, long chunkPos, LevelChunk chunk) {
    }

    private record ReadyPosition(ServerLevel level, long pos) {
    }

    private record ReadySwitch(ServerLevel level, long pos, SmartSwitchBlockEntity switchEntity, boolean initialize) {
    }
}
