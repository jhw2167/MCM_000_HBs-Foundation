package com.holybuckets.foundation.player;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.holybuckets.foundation.Constants;
import com.holybuckets.foundation.GeneralConfig;
import com.holybuckets.foundation.HBUtil;
import com.holybuckets.foundation.config.PerformanceImpactConfig;
import com.holybuckets.foundation.datastore.DataStore;
import com.holybuckets.foundation.event.EventRegistrar;
import com.holybuckets.foundation.event.custom.DatastoreSaveEvent;
import com.holybuckets.foundation.event.custom.ServerTickEvent;
import com.holybuckets.foundation.event.custom.TickType;
import net.blay09.mods.balm.api.event.LevelLoadingEvent;
import net.blay09.mods.balm.api.event.server.ServerStoppedEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class PlayerTravelManager {

    public static final int TRAVEL_CHUNK_RADIUS = 8;
    private static final String DATA_KEY = "playerTravels";

    private static final Map<ResourceKey<Level>, PlayerTravelManager> MANAGERS = new HashMap<>();

    private final ServerLevel level;
    private final Map<String, Set<ChunkPos>> playerTravels = new HashMap<>();
    private final Map<String, List<ChunkPos>> condensedTravels = new HashMap<>();

    private PlayerTravelManager(ServerLevel level) {
        this.level = level;
        load(GeneralConfig.getInstance().getDataStore());
    }

    //** GETTERS

    @Nullable
    public static PlayerTravelManager get(Level level) {
        if (!(level instanceof ServerLevel serverLevel) || !isTrackedDimension(level)) return null;
        return MANAGERS.computeIfAbsent(level.dimension(), k -> new PlayerTravelManager(serverLevel));
    }

    public static boolean isTrackedDimension(Level level) {
        ResourceLocation dimension = level.dimension().location();
        for (String id : PerformanceImpactConfig.getActive().features.trackPlayerMovementInDimensions) {
            if (dimension.equals(ResourceLocation.tryParse(id))) return true;
        }
        return false;
    }

    public Set<ChunkPos> getTraveledChunks(ServerPlayer player) {
        return getTraveledChunks(HBUtil.PlayerUtil.getId(player));
    }

    public Set<ChunkPos> getTraveledChunks(String playerId) {
        return Collections.unmodifiableSet(playerTravels.getOrDefault(playerId, Set.of()));
    }

    public boolean hasTraveled(ServerPlayer player, ChunkPos pos) {
        return getTraveledChunks(player).contains(pos);
    }

    //** CORE

    private void recordTravel(ServerPlayer player) {
        String playerId = HBUtil.PlayerUtil.getId(player);
        if (playerId == null) return;
        Set<ChunkPos> area = HBUtil.ChunkUtil.getLocalAreaChunks(player.chunkPosition(), TRAVEL_CHUNK_RADIUS);
        boolean changed = playerTravels.computeIfAbsent(playerId, k -> new HashSet<>()).addAll(area);
        if (changed) condensedTravels.remove(playerId);
    }

    //** PERSISTENCE

    private void load(DataStore ds) {
        JsonElement root = ds.getOrCreateLevelSaveData(Constants.MOD_ID, level).get(DATA_KEY);
        if (root == null || !root.isJsonObject()) return;

        for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject().entrySet()) {
            if (!entry.getValue().isJsonArray()) continue;
            List<ChunkPos> centers = new ArrayList<>();
            for (JsonElement chunk : entry.getValue().getAsJsonArray()) {
                centers.add(HBUtil.ChunkUtil.getChunkPosFrom1DMap(chunk.getAsLong()));
            }
            condensedTravels.put(entry.getKey(), centers);
            playerTravels.put(entry.getKey(), HBUtil.ChunkUtil.getLocalAreaChunks(centers, TRAVEL_CHUNK_RADIUS));
        }
    }

    private void save(DataStore ds) {
        JsonObject root = new JsonObject();
        for (Map.Entry<String, Set<ChunkPos>> entry : playerTravels.entrySet()) {
            List<ChunkPos> centers = condensedTravels.computeIfAbsent(entry.getKey(),
                k -> HBUtil.ChunkUtil.condenseAreaChunks(entry.getValue(), TRAVEL_CHUNK_RADIUS));
            JsonArray chunks = new JsonArray();
            for (ChunkPos center : centers) {
                chunks.add(HBUtil.ChunkUtil.getChunkPos1DMap(center));
            }
            root.add(entry.getKey(), chunks);
        }
        ds.getOrCreateLevelSaveData(Constants.MOD_ID, level).addProperty(DATA_KEY, root);
    }

    //** EVENTS

    public static void init(EventRegistrar reg) {
        reg.registerOnLevelLoad(PlayerTravelManager::onLevelLoad);
        reg.registerOnServerTick(TickType.ON_1200_TICKS, PlayerTravelManager::on1200Ticks);
        reg.registerOnDataSave(PlayerTravelManager::onDataSave);
        reg.registerOnServerStopped(PlayerTravelManager::onServerStopped);
    }

    private static void onLevelLoad(LevelLoadingEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) get(level);
    }

    private static void on1200Ticks(ServerTickEvent event) {
        for (ServerPlayer player : HBUtil.PlayerUtil.getAllPlayers()) {
            PlayerTravelManager manager = get(player.level());
            if (manager != null) manager.recordTravel(player);
        }
    }

    private static void onDataSave(DatastoreSaveEvent event) {
        saveAll(event.getDataStore());
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        saveAll(GeneralConfig.getInstance().getDataStore());
        MANAGERS.clear();
    }

    private static void saveAll(DataStore ds) {
        MANAGERS.values().forEach(manager -> manager.save(ds));
    }
}
