package com.holybuckets.foundation.structure;

import com.google.common.collect.Maps;
import com.google.gson.*;
import com.holybuckets.foundation.Constants;
import com.holybuckets.foundation.GeneralConfig;
import com.holybuckets.foundation.HBUtil;
import com.holybuckets.foundation.LoggerBase;
import com.holybuckets.foundation.api.WaystonesCompat;
import com.holybuckets.foundation.datastore.DataStore;
import com.holybuckets.foundation.event.EventRegistrar;
import com.holybuckets.foundation.event.custom.*;
import com.holybuckets.foundation.model.ManagedChunkUtility;
import com.holybuckets.foundation.modelInterface.IManagedPlayer;
import com.holybuckets.foundation.networking.SimpleStringMessage;
import com.holybuckets.foundation.networking.StructureInfoMessage;
import com.holybuckets.foundation.player.ManagedPlayer;
import net.blay09.mods.balm.api.event.ChunkLoadingEvent;
import net.blay09.mods.balm.api.event.EventPriority;
import net.blay09.mods.balm.api.event.LevelLoadingEvent;
import net.blay09.mods.balm.api.event.server.ServerStartingEvent;
import net.blay09.mods.balm.api.event.server.ServerStoppedEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import javax.annotation.Nullable;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import com.holybuckets.foundation.util.ModContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import static com.holybuckets.foundation.player.ManagedPlayer.registerManagedPlayerData;

public class StructureManager {

    private Level level;
    private Registry<Structure> structureRegistry; // Nullable - only available on server side
    private Map<BlockPos, StructureInfo> structures;
    private Map<ResourceLocation, Set<BlockPos>> structuresByType;
    private Map<BlockPos, StructureStart> currentlyLoadedStructures;
    private Map<String, BlockPos> existingStructures; //join chunkPos and name into a string to combat duplicate entries where blockPos are slightly different


    private static Map<Level, StructureManager> managers = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, String> structureConcepts = new ConcurrentHashMap<>();
    private static final Map<String, ResourceLocation[]> structureConceptStages = new ConcurrentHashMap<>();
    private Iterator<StructureInfo> syncIterator;

    private StructureManager(Level level) {
        this.level = level;
        this.structures = new ConcurrentHashMap<>();
        this.structuresByType = new ConcurrentHashMap<>();
        this.currentlyLoadedStructures = new ConcurrentHashMap<>();
        this.existingStructures = new ConcurrentHashMap<>();
        // Only initialize structure registry on server side
        if (!level.isClientSide()) {
            this.structureRegistry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        }
    }

    //** GETTERS

    public static ResourceLocation toLocation(String stringStruct) {
        return new ResourceLocation(stringStruct);
    }

    public Set<ResourceLocation> getAllStructures() {
        return structureRegistry.keySet();
    }


    public Map<BlockPos, StructureInfo> getStructures() {
        return Maps.newHashMap(structures);
    }

    public List<BlockPos> getStructurePosByType(ResourceLocation location) {
        if (location == null) return List.of();
        Set<BlockPos> positions = structuresByType.get(location);
        if (positions == null) return List.of();
        return List.copyOf(positions);
    }

    public List<BlockPos> getStructurePosByType(Structure structure) {
        if (structureRegistry == null) return List.of();
        ResourceLocation location = structureRegistry.getKey(structure);
        if (location == null) return List.of();
        return getStructurePosByType(location);
    }

    public List<StructureInfo> getStructuresByType(ResourceLocation location) {
        if (location == null) return List.of();
        Set<BlockPos> positions = structuresByType.get(location);
        if (positions == null) return List.of();
        return positions.stream().map(structures::get).filter(Objects::nonNull).toList();
    }

    public List<StructureInfo> getStructuresByType(Structure structure) {
        if (structureRegistry == null) return List.of();
        ResourceLocation location = structureRegistry.getKey(structure);
        if (location == null) return List.of();
        return getStructuresByType(location);
    }

    public List<StructureInfo> getNearestStructures(BlockPos center, double maxDistance) {
        double maxDistSq = maxDistance * maxDistance;
        return structures.values().stream()
            .filter(info -> info.origin.distSqr(center) <= maxDistSq)
            .sorted(Comparator.comparingDouble(a -> a.origin.distSqr(center)))
            .toList();
    }

    public List<StructureInfo> getNearestStructures(BlockPos center, int limit) {
        if(limit < 1) limit = structures.size();
        return structures.values().stream()
            .sorted(Comparator.comparingDouble(a -> a.origin.distSqr(center)))
            .limit(limit)
            .toList();
    }

    public List<StructureInfo> getNearestWhitelistedStructuresServerOnly(Set<Structure> whiteList,
                                                                         BlockPos center, int limit) {
        if (structureRegistry == null) return List.of();
        if(limit < 1) limit = structures.size();
        List<StructureInfo> allStructs = new LinkedList<>();
        for( Structure structure : whiteList ) {
            var strs = getStructuresByType(structure);
            if(strs == null) continue;
            allStructs.addAll( strs );
        }

        return allStructs.stream()
            .sorted(Comparator.comparingDouble(a -> a.origin.distSqr(center)))
            .limit(limit)
            .toList();
    }

    public List<StructureInfo> getNearestWhitelistedStructures(Set<ResourceLocation> whiteList,
                                                               BlockPos center, int limit) {
        if(limit < 1) limit = structures.size();
        List<StructureInfo> allStructs = new LinkedList<>();
        for( ResourceLocation location : whiteList ) {
            var strs = getStructuresByType(location);
            if(strs == null) continue;
            allStructs.addAll( strs );
        }

        return allStructs.stream()
            .sorted(Comparator.comparingDouble(a -> a.origin.distSqr(center)))
            .limit(limit)
            .toList();
    }


    //Returns structures NOT in the blacklist
    public List<StructureInfo> getNearestBlackListedStructuresServerOnly(Set<Structure> blackList,
                                                                         BlockPos center, int limit) {
        if (structureRegistry == null) return List.of();
        if(limit < 1) limit = structures.size();
        List<StructureInfo> allStructs = new LinkedList<>();
        for( StructureInfo info : structures.values() ) {
            Structure structure = structureRegistry.byId(info.registryId);
            if( !blackList.contains( structure ) ) {
                allStructs.add(info);
            }
        }
        return allStructs.stream()
            .sorted(Comparator.comparingDouble(a -> a.origin.distSqr(center)))
            .limit(limit)
            .toList();
    }

    //Returns structures NOT in the blacklist
    public List<StructureInfo> getNearestBlackListedStructures(Set<ResourceLocation> blackList,
                                                               BlockPos center, int limit) {
        if(limit < 1) limit = structures.size();
        List<StructureInfo> allStructs = new LinkedList<>();
        for( StructureInfo info : structures.values() ) {
            ResourceLocation structureLocation = info.getStructureLocation();
            if( structureLocation != null && !blackList.contains( structureLocation ) ) {
                allStructs.add(info);
            }
        }
        return allStructs.stream()
            .sorted(Comparator.comparingDouble(a -> a.origin.distSqr(center)))
            .limit(limit)
            .toList();
    }



    public List<StructureInfo> getStructuresInBand(BlockPos center, double minDistance, double maxDistance, int limit) {
        double minSq = minDistance * minDistance;
        double maxSq = maxDistance * maxDistance;
        if(limit < 1) limit = structures.size();
        return structures.values().stream()
            .filter(info -> {
                double d = info.origin.distSqr(center);
                return d >= minSq && d <= maxSq;
            })
            .sorted(Comparator.comparingDouble(a -> a.origin.distSqr(center)))
            .limit(limit)
            .toList();
    }

    public List<StructureInfo> getWhitelistedStructuresInBand(Set<ResourceLocation> whiteList, BlockPos center,
                                                              double minDistance, double maxDistance, int limit) {
        double minSq = minDistance * minDistance;
        double maxSq = maxDistance * maxDistance;
        if(limit < 1) limit = structures.size();
        List<StructureInfo> allStructs = new LinkedList<>();
        for( ResourceLocation location : whiteList ) {
            var strs = getStructuresByType(location);
            if(strs == null) continue;
            allStructs.addAll( strs );
        }

        return allStructs.stream()
            .filter(info -> {
                double d = info.origin.distSqr(center);
                return d >= minSq && d <= maxSq;
            })
            .sorted(Comparator.comparingDouble(a -> a.origin.distSqr(center)))
            .limit(limit)
            .toList();
    }

    public List<StructureInfo> getBlacklistedStructuresInBand(Set<ResourceLocation> blackList, BlockPos center,
                                                              double minDistance, double maxDistance, int limit) {
        double minSq = minDistance * minDistance;
        double maxSq = maxDistance * maxDistance;
        if(limit < 1) limit = structures.size();
        return structures.values().stream()
            .filter(info -> {
                ResourceLocation loc = info.getStructureLocation();
                if(loc == null || blackList.contains(loc)) return false;
                double d = info.origin.distSqr(center);
                return d >= minSq && d <= maxSq;
            })
            .sorted(Comparator.comparingDouble(a -> a.origin.distSqr(center)))
            .limit(limit)
            .toList();
    }

    public int getDiscoveredCount() {
        return structures.size();
    }

    public int getDiscoveredCount(ResourceLocation location) {
        if (location == null) return 0;
        Set<BlockPos> positions = structuresByType.get(location);
        return positions == null ? 0 : positions.size();
    }

    public boolean isDiscovered(ResourceLocation location) {
        if (location == null) return false;
        Set<BlockPos> positions = structuresByType.get(location);
        return positions != null && !positions.isEmpty();
    }

    public Set<ResourceLocation> getDiscoveredTypes() {
        return Set.copyOf(structuresByType.keySet());
    }

    public @javax.annotation.Nullable StructureInfo getStructureAt(BlockPos pos) {
        return pos == null ? null : structures.get(pos);
    }

    /**
     * Finds a structure by its bounding box center and original type, tolerating the small
     * center shifts that processStructureLoad canonicalizes.
     */
    public @javax.annotation.Nullable StructureInfo getStructureAt(BlockPos center, ResourceLocation loc) {
        if (center == null || loc == null) return null;
        BlockPos canonical = existingStructures.get("" + new ChunkPos(center) + ":" + loc);
        return structures.get(canonical != null ? canonical : center);
    }

    public boolean isStructureLoaded(BlockPos pos) {
        return pos != null && currentlyLoadedStructures.containsKey(pos);
    }

    public Set<BlockPos> getCurrentlyLoadedStructurePositions() {
        return Set.copyOf(currentlyLoadedStructures.keySet());
    }

    /**
     * Returns the StructureStart of a currently loaded structure keyed by its StructureInfo origin, re-pulling it from loaded chunks when only a placeholder is held.
     */
    public @Nullable StructureStart getLoadedStructureStart(BlockPos pos) {
        if (pos == null) return null;
        StructureStart start = currentlyLoadedStructures.get(pos);
        if (start == null) return null;
        if (start != StructureStart.INVALID_START && start.isValid()) return start;

        StructureStart pulled = pullStartFromLoadedChunks(pos);
        if (pulled != null) currentlyLoadedStructures.replace(pos, start, pulled);
        return pulled;
    }

    private @Nullable StructureStart pullStartFromLoadedChunks(BlockPos pos) {
        if (structureRegistry == null) return null;
        StructureInfo info = structures.get(pos);
        if (info == null || info.isPseudo() || info.getStructureLocation() == null) return null;
        ResourceLocation loc = info.getStructureLocation();
        Structure structure = structureRegistry.get(loc);
        if (structure == null) return null;

        LevelChunk chunk = ManagedChunkUtility.getLevelChunk(level, pos);
        if (chunk == null) return null;
        StructureStart start = chunk.getStartForStructure(structure);
        if (matchesCanonicalPos(loc, start, pos)) return start;

        for (long ref : chunk.getReferencesForStructure(structure)) {
            LevelChunk startChunk = ManagedChunkUtility.getLevelChunk(level, new ChunkPos(ref));
            if (startChunk == null) continue;
            start = startChunk.getStartForStructure(structure);
            if (matchesCanonicalPos(loc, start, pos)) return start;
        }
        return null;
    }

    private boolean matchesCanonicalPos(ResourceLocation loc, @Nullable StructureStart start, BlockPos pos) {
        return start != null && start.isValid() && pos.equals(canonicalPos(loc, start));
    }

    private BlockPos canonicalPos(ResourceLocation loc, StructureStart start) {
        BlockPos center = start.getBoundingBox().getCenter();
        return existingStructures.getOrDefault("" + new ChunkPos(center) + ":" + loc, center);
    }

    //** STRUCTURE CONCEPTS
    public static void structureUpgraded(String concept, int newStage) {
        if (concept == null) return;
        ResourceLocation[] stages = structureConceptStages.get(concept);
        if (stages == null || newStage < 0 || newStage >= stages.length) return;

        //iterate over all structures
        for (StructureManager manager : managers.values()) {
            for (StructureInfo info : manager.structures.values()) {
                if (concept.equals(info.getStructureConcept())) {
                    info.setCurrentStage(newStage);
                }
            }
        }
    }

    public static boolean structureUpgraded(Level level, Collection<BoundingBox> areas, String concept, int newStage)
    {
        if (level == null || areas == null || areas.isEmpty() || concept == null) return false;
        ResourceLocation[] stages = structureConceptStages.get(concept);
        StructureManager manager = managers.get(level);
        if (stages == null || manager == null) return false;

        boolean found = false;
        for (ResourceLocation loc : stages) {
            if (loc == null) continue;
            Set<BlockPos> positions = manager.structuresByType.get(loc);
            if (positions == null) continue;
            for (BlockPos pos : positions) {
                if (areas.stream().noneMatch(box -> box.isInside(pos))) continue;
                StructureInfo info = manager.structures.get(pos);
                if (info == null) continue;
                info.setStructureConcept(concept);
                info.setAsUpgradableStructure(newStage, stages);
                found = true;
            }
        }
        return found;
    }

    /**
     * Registers all structure concepts from Structures Over Time mod
     * so our StructureAPI can track structures that have upgraded
     */
    public static void setAllStructureConcepts(Map<String, ResourceLocation[]> conceptStages)
    {
        if (conceptStages == null) return;
        for(Map.Entry<String, ResourceLocation[]> entry : conceptStages.entrySet()) {
            String concept = entry.getKey();
            ResourceLocation[] stages = entry.getValue();
            if (concept == null || stages == null) continue;
            structureConceptStages.put(concept, stages);
            for(ResourceLocation stage : stages) {
                if (stage == null) continue;
                structureConcepts.put(stage, concept);
            }
        }

        for (StructureManager manager : managers.values()) {
            for (StructureInfo info : manager.structures.values()) {
                hydrateStructureConcept(info);
            }
        }
    }

    public static Map<ResourceLocation, String> getAllStructureConcepts() {
        return Collections.unmodifiableMap(structureConcepts);
    }

    public static @Nullable ResourceLocation[] getStructureConceptStages(String concept) {
        return concept == null ? null : structureConceptStages.get(concept);
    }

    private static void hydrateStructureConcept(StructureInfo info) {
        String concept = info.getStructureConcept();
        if (concept == null && info.getStructureLocation() != null) concept = structureConcepts.get(info.getStructureLocation());
        if (concept == null) return;

        info.setStructureConcept(concept);
        ResourceLocation[] stages = structureConceptStages.get(concept);
        if (stages == null) return;
        info.setStructureStages(stages);
        if (info.getCurrentStage() < 0) info.setCurrentStage(Arrays.asList(stages).indexOf(info.getStructureLocation()));
    }

    //** EVENT HANDLERS


    //Send all structures to the client to they know the position - fires once per second
    private void syncServerStructuresToClient()
    {
        if(this.syncIterator == null) {
            this.syncIterator = this.structures.values().stream().toList().iterator();
        }
        List<StructureInfo> data = new ArrayList<>();
        for(int i = 0; i < StructureInfoMessage.MAX_STRUCTURES; i++) {
            if(!this.syncIterator.hasNext()) {
                this.syncIterator = null; break;
            }
            data.add(this.syncIterator.next());
        }

        for(ServerPlayer p : HBUtil.PlayerUtil.getAllPlayers())
        {
            if (p.level() != this.level) continue;
            IManagedPlayer pData = ManagedPlayer.getManagedPlayer(p).getSubclass(PlayerStructureData.class);
            if(pData != null && (pData instanceof PlayerStructureData psData) ) {
                if (psData.getCount(level) >= this.structures.size()) continue;
                StructureInfoMessage.createAndFire(p, this.level, data);
            }
        }

    }

    public static final double NEAR_STRUCTURE_THRESHOLD = 100.0; // Define what "near" means (100 blocks)
    private void checkPlayersNearStructures() {
        if (level.isClientSide()) return;

        for (ServerPlayer player : HBUtil.PlayerUtil.getAllPlayers()) {
            if (!player.level().equals(level)) continue;
            BlockPos playerPos = player.blockPosition();

            for(BlockPos pos : currentlyLoadedStructures.keySet()) {
                if (playerPos.distSqr(pos) <= NEAR_STRUCTURE_THRESHOLD * NEAR_STRUCTURE_THRESHOLD) {
                    StructureInfo info = structures.get(pos);
                    Structure s = structureRegistry.get(info.getStructureLocation());
                    LevelChunk chunk = ManagedChunkUtility.getLevelChunk(level, pos);
                    PlayerNearStructureEvent event = new PlayerNearStructureEvent(player,
                         info, s, chunk);
                    EventRegistrar.getInstance().onPlayerNearStructure(event);
                }
            }
        }
    }

    private void onChunkLoad(ChunkAccess chunk) {
        if(chunk.getAllStarts()==null || chunk.getAllStarts().isEmpty()) return;
        for (var entry : chunk.getAllStarts().entrySet()) {
            processStructureLoad(entry.getKey(), entry.getValue());
        }
    }

    private void onChunkUnload(ChunkAccess chunk) {
        if(chunk.getAllStarts()==null || chunk.getAllStarts().isEmpty()) return;
        for (var entry : chunk.getAllStarts().entrySet()) {
            processStructureUnload(entry.getKey(), entry.getValue());
        }
    }

    public void processStructureLoad(Structure structure, StructureStart start)
    {
        if (start==null || !start.isValid()) return;
        if (structureRegistry == null) return;

        ResourceLocation structureLocation = structureRegistry.getKey(structure);
        ChunkPos cp = new ChunkPos(start.getBoundingBox().getCenter());

        if (structureLocation == null) return;
        String key = "" + cp + ":" + structureLocation;
        BlockPos structStartPos = start.getBoundingBox().getCenter();
        if( existingStructures.containsKey(key) )
            structStartPos = existingStructures.get(key);

        //Canonicalize this chunk+type to the first position we saw for it, so a bounding box
        //center that shifts slightly between loads resolves to the same entry.
        existingStructures.putIfAbsent(key, structStartPos);
        currentlyLoadedStructures.put(structStartPos, start);

        if (structures.containsKey(structStartPos)) {
            StructureInfo info = structures.get(structStartPos);
            StructureLoadedEvent event = new StructureLoadedEvent(level, info, false);
            EventRegistrar.getInstance().onStructureLoaded(event);
            return;
        }


        ResourceKey<Structure> structureKey = ResourceKey.create(Registries.STRUCTURE, structureLocation);
        Holder<Structure> holder = structureRegistry.getHolder(structureKey).orElse(null);
        if (holder == null) return;

        StructureInfo structureInfo = StructureInfo.of(holder, structStartPos, structureRegistry, structureLocation);
        hydrateStructureConcept(structureInfo);
        this.structures.put(structStartPos, structureInfo);
        this.structuresByType.computeIfAbsent(structureLocation, k -> ConcurrentHashMap.newKeySet()).add(structStartPos);

        StructureLoadedEvent event = new StructureLoadedEvent(level, structureInfo, true);
        LoggerBase.logDebug(null, "050012", "Structure loaded: " + structureLocation
            + " chunk " + cp + " total, " + this.structures.size() );
        EventRegistrar.getInstance().onStructureLoaded(event);
    }

    public void processStructureUnload(Structure structure, StructureStart start) {
        if (start == null || !start.isValid()) return;

        ResourceLocation loc = (structureRegistry == null) ? null : structureRegistry.getKey(structure);
        BlockPos structStartPos = (loc == null) ? start.getBoundingBox().getCenter() : canonicalPos(loc, start);
        currentlyLoadedStructures.remove(structStartPos);
    }

    public void addPseudoStructure(ResourceLocation loc, BlockPos pos)
    {
        if (loc == null || pos == null) return;
        if (this.structures.containsKey(pos)) return;

        // Synthesize a negative registry id from the location so pseudo structures never collide with real ones
        int rId = -1 - (loc.hashCode() & Integer.MAX_VALUE);
        StructureInfo info = new StructureInfo(pos, loc, rId, loc.getPath(), loc);

        this.structures.put(pos, info);
        this.structuresByType.computeIfAbsent(loc, k -> ConcurrentHashMap.newKeySet()).add(pos);
        this.currentlyLoadedStructures.put(pos, StructureStart.INVALID_START);
        this.existingStructures.put(new ChunkPos(pos) + ":" + loc, pos);
    }

    public void removePseudoStructure(BlockPos pos)
    {
        if(pos == null) return;
        if(!this.structures.containsKey(pos)) return;

        StructureInfo info = this.structures.get(pos);
        ResourceLocation loc = info.getStructureLocation();
        this.structures.remove(pos);
        if(loc != null && this.structuresByType.containsKey(loc)) {
            this.structuresByType.get(loc).remove(pos);
            if(this.structuresByType.get(loc).isEmpty()) {
                this.structuresByType.remove(loc);
            }
        }
        this.currentlyLoadedStructures.remove(pos);
        this.existingStructures.remove(new ChunkPos(pos) + ":" + loc);
    }

    public void syncPseudoStructures(Predicate<ResourceLocation> ownsType, Map<BlockPos, ResourceLocation> entries)
    {
        if(ownsType == null || entries == null) return;
        Set<BlockPos> stale = new HashSet<>();
        structures.forEach((pos, info) -> {
            if(info.isPseudo() && info.structureLocation != null && ownsType.test(info.structureLocation))
                stale.add(pos);
        });
        entries.forEach((pos, loc) -> {
            if(pos == null || loc == null) return;
            if(structures.containsKey(pos)) {
                stale.remove(pos);
                return;
            }
            addPseudoStructure(loc, pos);
        });
        stale.forEach(this::removePseudoStructure);
    }

    private void load(DataStore ds)
    {
        if(!GeneralConfig.getInstance().isServerSide()) return;
        JsonElement root = ds.getOrCreateLevelSaveData(Constants.MOD_ID, this.level).get("structures");
        if(root == null || root.isJsonNull()) return;

        JsonObject rootObj = root.getAsJsonObject();
        for(String key : rootObj.keySet())
        {
            JsonArray arr = rootObj.getAsJsonArray(key);

            ResourceLocation structureLocation = resolveSavedKey(key);
            if(structureLocation == null) {
                LoggerBase.logWarning(null, "050010", "Dropping saved structures under unresolvable key " + key);
                continue;
            }

            Structure struct = structureRegistry.get(structureLocation);
            if(struct == null) {
                LoggerBase.logWarning(null, "050011", "Structure " + structureLocation
                    + " is no longer in the registry, dropping " + arr.size() + " saved entries");
                continue;
            }
            int registryId = structureRegistry.getId(struct);

            for(JsonElement elem : arr)
            {
                StructureInfo info;
                if(elem.isJsonArray()) {
                    JsonArray pair = elem.getAsJsonArray();
                    if(pair.size() < 2) continue;
                    info = StructureInfo.of(registryId, pair.get(0).getAsLong(), pair.get(1).getAsInt(), structureRegistry, structureLocation);
                    if(pair.size() > 2) info.currentStage = pair.get(2).getAsInt();
                    if(pair.size() > 3 && !pair.get(3).isJsonNull()) info.structureConcept = pair.get(3).getAsString();
                } else {
                    info = StructureInfo.of(registryId, elem.getAsString(), structureRegistry, structureLocation);
                }
                if(structures.containsKey(info.origin)) continue;
                hydrateStructureConcept(info);
                this.structures.put(info.origin, info);
                this.structuresByType.computeIfAbsent(structureLocation, k -> ConcurrentHashMap.newKeySet()).add(info.origin);
                this.currentlyLoadedStructures.putIfAbsent(info.origin, StructureStart.INVALID_START); // Mark as previously loaded
                ChunkPos cp = new ChunkPos(info.origin);
                this.existingStructures.put( "" + cp + ":" + structureLocation, info.origin );
            }
        }

        loadPseudoStructures(ds);
    }

    /**
     * Pseudo structures are saved separately with exact block positions and are restored without a registry lookup.
     */
    private void loadPseudoStructures(DataStore ds)
    {
        JsonElement root = ds.getOrCreateLevelSaveData(Constants.MOD_ID, this.level).get("pseudoStructures");
        if(root == null || !root.isJsonObject()) return;

        JsonObject rootObj = root.getAsJsonObject();
        for(String key : rootObj.keySet())
        {
            ResourceLocation loc = ResourceLocation.tryParse(key);
            JsonElement arr = rootObj.get(key);
            if(loc == null || arr == null || !arr.isJsonArray()) continue;
            for(JsonElement elem : arr.getAsJsonArray()) {
                addPseudoStructure(loc, BlockPos.of(elem.getAsLong()));
            }
        }
    }

    /**
     * Save keys are the structure's ResourceLocation. Worlds saved before that change used the
     * registry id, which is read here on a best effort basis: the id may now point at a
     * different structure or none at all.
     */
    private ResourceLocation resolveSavedKey(String key)
    {
        if(key == null || key.isEmpty()) return null;

        if(key.matches("-?\\d+")) {
            Structure legacy = structureRegistry.byId(Integer.parseInt(key));
            return (legacy == null) ? null : structureRegistry.getKey(legacy);
        }

        try {
            return new ResourceLocation(key);
        } catch (Exception e) {
            return null;
        }
    }

    private void save(DataStore ds) {
        JsonObject root = new JsonObject();

        JsonObject pseudoRoot = new JsonObject();

        for(StructureInfo struct : structures.values() )
        {
            if(struct.isPseudo()) {
                ResourceLocation loc = struct.getStructureLocation();
                if(loc == null || struct.getOrigin() == null) continue;
                String pseudoKey = loc.toString();
                if(!pseudoRoot.has(pseudoKey)) pseudoRoot.add(pseudoKey, new JsonArray());
                pseudoRoot.getAsJsonArray(pseudoKey).add(struct.getOrigin().asLong());
                continue;
            }

            CompoundTag tag = struct.serialize();
            String key = tag.getString("structureLocation");
            if(key == null || key.isEmpty()) continue;
            if(!tag.contains("chunkPos")) continue;
            if(!root.has(key)) { root.add(key, new JsonArray()); }
            JsonArray pair = new JsonArray();
            pair.add(tag.getLong("chunkPos"));
            pair.add(tag.getInt("y"));
            if(struct.currentStage != -1 || struct.structureConcept != null) {
                pair.add(struct.currentStage);
                pair.add(struct.structureConcept);
            }
            root.getAsJsonArray(key).add(pair);
        }

        ds.getOrCreateLevelSaveData(Constants.MOD_ID, this.level).addProperty("structures", root);
        ds.getOrCreateLevelSaveData(Constants.MOD_ID, this.level).addProperty("pseudoStructures", pseudoRoot);
    }



    //** Statics
    private static StructureManager init(Level level) {
        if (!managers.containsKey(level)) {
            managers.put(level, new StructureManager(level));
        }
        return managers.get(level);
    }


    public static StructureManager get(Level level) {
        if(GeneralConfig.getInstance().isIntegrated()) {
            level = HBUtil.LevelUtil.toLevel(HBUtil.LevelUtil.LevelNameSpace.SERVER, level.dimension());
        }
        if(level == null) return null;
        if(!managers.containsKey(level))
            init(level);
        return managers.get(level);
    }

    public static void init(EventRegistrar reg) {
        reg.registerOnBeforeServerStarted(StructureManager::onServerStart);
        reg.registerOnServerStopped(StructureManager::onServerStopped);
        reg.registerOnLevelLoad(StructureManager::onLevelLoad, EventPriority.High);
        reg.registerOnChunkLoad(StructureManager::onChunkLoad);
        reg.registerOnChunkUnload(StructureManager::onChunkUnload);

        reg.registerOnServerTick(TickType.ON_20_TICKS, StructureManager::on20Ticks);
        // Locate all custom structures every minute
        reg.registerOnServerTick(TickType.ON_1200_TICKS, StructureManager::on1200Ticks);

        reg.registerOnSimpleMessage(STRUCTURE_MSG_ID, (e) ->
            handleSyncStructureCountsFromClient(e.getPlayer(), e.getContent())
        );

        reg.registerOnDataSave(StructureManager::onDataSave);
        PlayerStructureData.init();
    }

    public static String STRUCTURE_MSG_ID = "sync_structure_count";
    private static void handleSyncStructureCountsFromClient(Player player, String content)
    {

        IManagedPlayer pData = getStructureData(player);
        if(pData != null && (pData instanceof PlayerStructureData psData) )
        {
            Map<Level, Integer> deserialized = PlayerStructureData.deserialize(content);
            for(var entry : deserialized.entrySet()) {
                psData.put(entry.getKey(), entry.getValue());
            }
        }
    }

    //** Events
    private static void onServerStart(ServerStartingEvent event) {
        managers.clear();
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        for(StructureManager manager : managers.values()) {
            manager.structures.clear();
            manager.structuresByType.clear();
            manager.currentlyLoadedStructures.clear();
        }
        managers.clear();
    }

    private static void onLevelLoad(LevelLoadingEvent.Load event) {
        StructureManager manager = StructureManager.init((Level) event.getLevel());
        if( (manager!=null) && !event.getLevel().isClientSide())
            manager.load(GeneralConfig.getInstance().getDataStore());
    }

    private static void onChunkLoad(ChunkLoadingEvent.Load event) {
        if(event.getLevel().isClientSide()) return;
        StructureManager.get((Level) event.getLevel()).onChunkLoad(event.getChunk());
    }

    private static void onChunkUnload(ChunkLoadingEvent.Unload event) {
        if(event.getLevel().isClientSide()) return;
        StructureManager.get((Level) event.getLevel()).onChunkUnload(event.getChunk());
    }

    private static void on1200Ticks(ServerTickEvent event) {
        if (ModContext.getInstance().isLoaded(WAYSTONES_MOD_ID)) addAllWaystones();
    }

    //** CUSTOM STRUCTURES - WAYSTONES

    public static final String WAYSTONES_MOD_ID = "waystones";
    private static boolean waystonesIntegrationFailed = false;

    /**
     * Pulls all waystones from Waystones API and adds them to structures if they dont
     * exist. For the time being, ignores if waystones are moved
     */
    public static void addAllWaystones()
    {
        if (waystonesIntegrationFailed) return;
        MinecraftServer server = GeneralConfig.getInstance().getServer();
        if (server == null) return;

        var wystnPos = WaystonesCompat.collectWaystones(server);
        if(wystnPos == null || wystnPos.isEmpty()) return;
        for (ServerLevel level : server.getAllLevels()) {
            StructureManager manager = StructureManager.get(level);
            if (manager == null) continue;
            manager.syncWaystones(wystnPos);
        }
    }


    private void syncWaystones(List<WaystonesCompat.WaystoneEntry> waystones)
    {
        Map<BlockPos, ResourceLocation> entries = new HashMap<>();
        for (WaystonesCompat.WaystoneEntry entry : waystones) {
            if(entry.level == this.level) entries.put(entry.pos, entry.type);
        }
        syncPseudoStructures(WaystonesCompat::isWaystone, entries);
    }

    private static void on20Ticks(ServerTickEvent event) {
        for(StructureManager manager : managers.values()) {
            if(manager.structures.size() > 0) {
                manager.syncServerStructuresToClient();
                manager.checkPlayersNearStructures();
            }
        }
    }

    private static void onDataSave(DatastoreSaveEvent event) {
        for(StructureManager manager : managers.values()) {
            manager.save(event.getDataStore());
        }
    }


    //** CLIENT

    public static void clientInit() {
        //PlayerStructureData.init();
    }


    public static void fireSyncClientStructureCountsToServer(Player player)
    {
        //LoggerBase.logInfo(null, "050002", "fireSyncClientStructureCountsToServer");
        IManagedPlayer pData = getStructureData(player);
        if(pData != null && (pData instanceof PlayerStructureData psData) ) {
            String serializedCounts = psData.serialize();
            if(GeneralConfig.getInstance().isIntegrated())
                handleSyncStructureCountsFromClient(psData.p, serializedCounts);
            else
                SimpleStringMessage.createAndFire(player, STRUCTURE_MSG_ID, serializedCounts);
        }
    }

    public static void handleStructureInfoFromServer(Player player, StructureInfoMessage message)
    {
        if(GeneralConfig.getInstance().isIntegrated()) return;
        //LoggerBase.logInfo(null, "050004", "handleStructureInfoFromServer message: " + message.structures.size() + " structures");
        if(player == null) return;
        String playerLevelId = StructureInfoMessage.levelId(player.level());
        if(message.levelId != null && !message.levelId.isEmpty() && !message.levelId.equals(playerLevelId)) return;
        for(StructureInfo info : message.structures )
        {
            if(info == null || info.origin == null) continue;
            StructureManager sm = StructureManager.get(player.level());
            ResourceLocation structureLocation = info.getStructureLocation();
            if(structureLocation != null) {
                StructureInfo existing = sm.structures.get(info.origin);
                if(existing != null) {
                    existing.setStructureConcept(info.getStructureConcept());
                    existing.setCurrentStage(info.getCurrentStage());
                    continue;
                }
                sm.structures.put(info.origin, info);
                sm.structuresByType.computeIfAbsent(structureLocation, k -> ConcurrentHashMap.newKeySet()).add(info.origin);
                IManagedPlayer playerStructureData = getStructureData(player);
                if(playerStructureData != null && (playerStructureData instanceof PlayerStructureData psData) ) {
                    psData.increment( (Level) player.level() );
                }
            }

        }

    }

    private static IManagedPlayer getStructureData(Player player) {
        ManagedPlayer mp = ManagedPlayer.getManagedPlayer(player);
        return mp == null ? null : mp.getSubclass(PlayerStructureData.class);
    }

    public static void onConnectedToServer(Player player) {

        if(GeneralConfig.getInstance().isServerSide()) return;
        managers.clear();
        IManagedPlayer pData = getStructureData(player);
        if(pData != null && (pData instanceof PlayerStructureData psData) ) {
            psData.clearAll();
        }
    }

    //** Classes

    static class PlayerStructureData implements IManagedPlayer {

        Map<Level, Integer> syncedStructureCounts;
        Player p;

        static void init() {
            registerManagedPlayerData(PlayerStructureData.class, () -> new PlayerStructureData(null));
        }
        public PlayerStructureData(Player player) {
            this.syncedStructureCounts = new HashMap<>();
            setPlayer(player);
        }

        @Override
        public boolean isInit(String subclass) { return true; }

        @Override
        public IManagedPlayer getStaticInstance(Player player, String id) {
            return null;
        }

        @Override
        public void handlePlayerJoin(Player player) {
            StructureManager.onConnectedToServer(player);
        }

        public int getCount(Level level) {
            return this.syncedStructureCounts.getOrDefault(level, 0);
        }

        public void put(Level level, int count) {
            this.syncedStructureCounts.computeIfAbsent(level, lvl -> 0);
            this.syncedStructureCounts.put(level, count);
        }

        public void increment(Level level) {
            this.syncedStructureCounts.computeIfAbsent(level, lvl -> 0);
            this.syncedStructureCounts.put(level, this.syncedStructureCounts.get(level) + 1);
        }

        public void clear(Level level) {
            this.syncedStructureCounts.put(level, 0);
        }

        public void clearAll() {
            this.syncedStructureCounts.clear();
        }

        public String serialize() {

            if(p == null || p.level() == null) return "{}";
            else if( !syncedStructureCounts.containsKey(p.level())) {
                put(p.level(), 0);
            }

            JsonObject structCounts = new JsonObject();
            for(var entry : this.syncedStructureCounts.entrySet()) {
                structCounts.addProperty( HBUtil.LevelUtil.toLevelId(entry.getKey()) , entry.getValue() );
            }
            return structCounts.toString();
        }

        @Override
        public CompoundTag serializeNBT() {
            CompoundTag tag = new CompoundTag();
            tag.putString ("syncedStructuresCount", serialize() );
            return tag;
        }

        @Override
        public void deserializeNBT(CompoundTag nbt) {
            String json = nbt.getString("syncedStructuresCount");
            for(var entry : deserialize(json).entrySet()) {
                this.syncedStructureCounts.put(entry.getKey(), entry.getValue());
            }
        }

        public static Map<Level, Integer> deserialize(String json)
        {
            Map<Level, Integer> data = Maps.newHashMap();
            if(json == null || json.isEmpty()) return data;
            for(var entry : JsonParser.parseString(json).getAsJsonObject().entrySet()) {
                Level level = HBUtil.LevelUtil.toLevel(null, entry.getKey());
                if(level == null) continue;
                int count = entry.getValue().getAsInt();
                data.put(level, count);
            }
            return data;
        }

        @Override
        public void setId(String id) {}

        @Override
        public void setPlayer(Player player) { this.p = player; }


    }
}
