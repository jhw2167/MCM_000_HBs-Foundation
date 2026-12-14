package com.holybuckets.foundation.config;

import com.holybuckets.foundation.HBUtil;
import com.holybuckets.foundation.config.model.EssenceDataJsonConfig;
import com.holybuckets.foundation.core.EssenceType;
import com.holybuckets.foundation.enchantment.PotencyEnchantment;
import com.holybuckets.foundation.event.EventRegistrar;
import net.blay09.mods.balm.api.event.EventPriority;
import net.blay09.mods.balm.api.event.server.ServerStartingEvent;
import net.blay09.mods.balm.api.event.server.ServerStoppedEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import javax.annotation.Nullable;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Singleton configuration class for mod settings and data
 */
public class ModConfig {
    
    private static ModConfig INSTANCE;
    public final Map<String, Set<ResourceLocation>> essenceData;
    public final Map<Item, String> enchantedEssenceItemMap;

    /** 1 in every N loaded chunks is analyzed by ChunkAnalyzerManager; 0 disables it. Set at runtime by command. */
    private int analyzeRate = 0;
    
    public static ModConfig getInstance() {
        if (INSTANCE == null) {
            INSTANCE = new ModConfig();
        }
        return INSTANCE;
    }
    
    private ModConfig() {
        this.essenceData = new ConcurrentHashMap<>();
        this.enchantedEssenceItemMap = new HashMap<>();
    }

    public static void init(EventRegistrar registrar)
    {
        INSTANCE = ModConfig.getInstance();
        registrar.registerOnBeforeServerStarted(ModConfig::onBeforeServerStarted, EventPriority.Lowest);
        registrar.registerOnServerStopped(ModConfig::onServerStopped, EventPriority.Lowest);
    }
    public int getHungerPointsPerHealthPoint() {
        return Math.max(1, PerformanceImpactConfig.getActive().healingPowder.hungerPointsPerHealthPoint);
    }

    public int getMaxHealingPotency() {
        int max = PerformanceImpactConfig.getActive().healingPowder.maxHealingPotency;
        return Math.max(1, Math.min(max, PotencyEnchantment.MAX_LEVEL));
    }

    private void onServerStopped() {
        INSTANCE = null;
    }

    private void onBeforeServerStarted()
    {
        // Load essence data from config
        String pathName =  PerformanceImpactConfig.getActive().configFiles.essenceConfigFilePath;
        File configFile = new File( pathName );
        File defaultConfigFile = new File(EssenceDataJsonConfig.DEF_ESSENCE_FILE_CONFIG_PATH );
        String jsonEssenceData = HBUtil.FileIO.loadJsonConfigs( configFile, defaultConfigFile, EssenceDataJsonConfig.DEFAULT_CONFIG );

        EssenceDataJsonConfig essenceDataConfig = new EssenceDataJsonConfig(jsonEssenceData);
        loadEssenceData(essenceDataConfig);

        EssenceType.init();
    }

    private void loadEssenceData(EssenceDataJsonConfig configJson)
    {
        Set<String> essenceIds = configJson.getAllEssenceIds();
        for( String id : essenceIds ) {
            EssenceDataJsonConfig.EssenceConfig entry = configJson.getConfig( id );
            if(entry.all.isEmpty()) continue;
            essenceData.put( id, entry.all.stream().map(this::toResourceLocation).collect( Collectors.toSet() ) );
            if(entry.items==null || entry.items.isEmpty()) continue;
            for( String itemName : entry.items ) {
                Item item = HBUtil.ItemUtil.itemNameToItem( addNameSpaceMap(itemName) );
                if( item != null ) enchantedEssenceItemMap.put( item, id );
            }
        }
    }
        private String addNameSpaceMap(String name) {
            return (!name.contains(":")) ? "minecraft:" + name : name;
        }

        private ResourceLocation toResourceLocation(String name) {
            return new ResourceLocation(addNameSpaceMap(name));
        }

    public int getAnalyzeRate() {
        return analyzeRate;
    }

    public void setAnalyzeRate(int analyzeRate) {
        this.analyzeRate = Math.max(0, analyzeRate);
    }

    @Nullable
    public Set<ResourceLocation> getEssenceData(String key) {
        return essenceData.get(key);
    }

    @Nullable
    public String getEssence(ResourceLocation loc) {
        for (Map.Entry<String, Set<ResourceLocation>> entry : essenceData.entrySet()) {
            if (entry.getValue().contains(loc)) {
                return entry.getKey();
            }
        }
        return null;
    }

    @Nullable
    public String getEssence(Item item) {
        return enchantedEssenceItemMap.get(item);
    }

    @Nullable
    public boolean hasEssence(String essenceName, ResourceLocation loc) {
        Set<ResourceLocation> essenceSet = essenceData.get(essenceName);
        if(essenceSet != null) return essenceSet.contains(loc);
        return false;
    }


    //** Events
    private static void onServerStopped(ServerStoppedEvent event) {
        getInstance().onServerStopped();
    }

    private static void onBeforeServerStarted(ServerStartingEvent event) {
        getInstance().onBeforeServerStarted();
    }




}
