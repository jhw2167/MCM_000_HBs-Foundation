package com.holybuckets.foundation.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.holybuckets.foundation.Constants;
import com.holybuckets.foundation.GeneralConfig;
import com.holybuckets.foundation.HBUtil;
import com.holybuckets.foundation.datastore.DataStore;
import com.holybuckets.foundation.datastore.LevelSaveData;
import com.holybuckets.foundation.datastructure.ConcurrentSet;
import com.holybuckets.foundation.event.EventRegistrar;
import com.holybuckets.foundation.event.custom.DatastoreSaveEvent;
import com.holybuckets.foundation.event.custom.ServerTickEvent;
import com.holybuckets.foundation.event.custom.TickType;
import com.holybuckets.foundation.util.MixinManager;
import net.blay09.mods.balm.api.event.ChunkLoadingEvent;
import net.blay09.mods.balm.api.event.EventPriority;
import net.blay09.mods.balm.api.event.LevelLoadingEvent;
import net.blay09.mods.balm.api.event.server.ServerStoppedEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import static com.holybuckets.foundation.model.ManagedChunk.*;

public class ManagedChunkEvents {

    public static final String CLASS_ID = "0015";

    public static void init( EventRegistrar reg )
    {
        reg.registerOnServerStopped(ManagedChunkEvents::onServerStopped);

        reg.registerOnLevelLoad(ManagedChunkEvents::onWorldLoad, EventPriority.Highest);
        reg.registerOnLevelUnload(ManagedChunkEvents::onWorldUnload, EventPriority.Highest);

        reg.registerOnChunkLoad(ManagedChunkEvents::onChunkLoad);
        reg.registerOnChunkUnload(ManagedChunkEvents::onChunkUnload);

        TickType tickType = TickType.ON_1200_TICKS;
        reg.registerOnServerTick(tickType, ManagedChunkEvents::onServerTick1200);
        reg.registerOnServerTick(TickType.ON_SINGLE_TICK, ManagedChunkEvents::onServerTick);
    }

    private static void onServerStopped(final ServerStoppedEvent event) {
        LOADED_CHUNKS.clear();
        LOADED_CHUNKPOS.clear();
        INITIALIZED_LONG_CHUNKS.clear();
    }

    public static void onWorldLoad(final LevelLoadingEvent.Load event)
    {
        Level level = (Level) event.getLevel();
        LOADED_CHUNKS.putIfAbsent(level, new ConcurrentHashMap<>());
        LOADED_CHUNKPOS.putIfAbsent(level, new ConcurrentHashMap<>());

        INITIALIZED_LONG_CHUNKS.putIfAbsent(level, ManagedChunk.newLongSet());
        INITIALIZED_CHUNKS_JSON.putIfAbsent(level, new JsonArray());

        CHUNK_CACHE.putIfAbsent(level, new ConcurrentSet<>());

        if(level.isClientSide()) return;

        DataStore ds = GeneralConfig.getInstance().getDataStore();
        LevelSaveData levelData = ds.getOrCreateLevelSaveData( Constants.MOD_ID, level);

        readInitializedChunks(levelData, level);

        Consumer<DatastoreSaveEvent> save = (datastoreSaveEvent) -> ManagedChunk.save(datastoreSaveEvent, level);
        EventRegistrar.getInstance().registerOnDataSave( save, EventPriority.Highest);
    }

    private static void readInitializedChunks(LevelSaveData levelData, Level level)
    {
        JsonElement packed = levelData.get(ManagedChunk.INIT_CHUNKS_KEY);
        JsonElement legacy = levelData.get(ManagedChunk.INIT_CHUNKS_LEGACY_KEY);

        if (packed == null && legacy == null) {
            levelData.addProperty(ManagedChunk.INIT_CHUNKS_KEY, INITIALIZED_CHUNKS_JSON.get(level));
            return;
        }

        if (packed != null) {
            packed.getAsJsonArray().forEach(e ->
                ManagedChunk.markInitialized(level, e.getAsLong()));
        } else {
            legacy.getAsJsonArray().forEach(e -> {
                String id = e.getAsString();
                ManagedChunk.markInitialized(level, HBUtil.ChunkUtil.getChunkPos1DMap(id));
            });
        }

        levelData.addProperty(ManagedChunk.INIT_CHUNKS_KEY, INITIALIZED_CHUNKS_JSON.get(level));
    }

    private static void onWorldUnload( final LevelLoadingEvent.Unload event )
    {
        Level level = (Level) event.getLevel();
        if(level.isClientSide()) return;
        ManagedChunk.save(DatastoreSaveEvent.create(), level);
    }

    private static void onChunkLoad( final ChunkLoadingEvent.Load event )
    {
        LevelAccessor level = event.getLevel();
        if(LOADED_CHUNKS.get(level)==null) return;

        String chunkId = LOADED_CHUNKPOS.get(level).computeIfAbsent(event.getChunkPos(),
             k -> HBUtil.ChunkUtil.getId(event.getChunkPos()));
        ManagedChunk loadedChunk = LOADED_CHUNKS.get(level).get(chunkId);
        if(loadedChunk == null) {
            loadedChunk = new ManagedChunk(level, event.getChunkPos());
        }

        loadedChunk.handleChunkLoaded(event);
    }

    private static void onChunkUnload( final ChunkLoadingEvent.Unload event )
    {
        LevelAccessor level = event.getLevel();
        ChunkAccess chunk = event.getChunk();
        String id = HBUtil.ChunkUtil.getId(chunk);
        if(LOADED_CHUNKS.get(level) == null) return;
        ManagedChunk c = LOADED_CHUNKS.get(level).remove(id);
        LOADED_CHUNKPOS.get(level).remove(chunk.getPos());

        if( c == null ) return;
        c.handleChunkUnloaded(event);
    }

    public static void onWorldTickStart(Level level) {
        ManagedChunkBlockUpdates.onWorldTick(level);
    }

    public static void onServerTick1200(ServerTickEvent event) {
        try {
            if(MixinManager.isEnabled("ManagedChunkEvents::onServerTick1200")) {
                ManagedChunkUtility.INSTANCES.values()
                    .stream().filter( m -> !m.level.isClientSide())
                    .forEach( ManagedChunkUtility::startCull );
            }
        } catch (Exception e) {
            MixinManager.recordError("ManagedChunkEvents::onServerTick1200", e);
        }
    }

    public static void onServerTick(ServerTickEvent event) {
        ManagedChunkUtility.INSTANCES.values().forEach(ManagedChunkUtility::cullLevelChunks);
    }


}
//END CLASS