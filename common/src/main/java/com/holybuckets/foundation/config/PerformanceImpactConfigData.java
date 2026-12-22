package com.holybuckets.foundation.config;

import com.holybuckets.foundation.Constants;
import net.blay09.mods.balm.api.config.BalmConfigData;
import net.blay09.mods.balm.api.config.Comment;
import net.blay09.mods.balm.api.config.Config;
import net.blay09.mods.balm.api.config.ExpectedType;

import java.util.ArrayList;
import java.util.List;

@Config(Constants.MOD_ID)
public class PerformanceImpactConfigData implements BalmConfigData {
    public CPerformanceImpactConfig performanceImpactConfig = new CPerformanceImpactConfig();
    public ConfigFiles configFiles = new ConfigFiles();
    public CFeatures features = new CFeatures();
    public CHealingPowder healingPowder = new CHealingPowder();

    public static class CFeatures {

        //add a debug_mode flag
        @Comment("Enables debug mode. This is mostly additional loggers")
        public boolean debugMode = false;

        @Comment("Enables the Chunk Explorer, which pre-generates distant chunks around players in the background. Requires Chunk Pregenerator to be installed; ignored otherwise. Disabled by default: it generates world on the server thread while players are online.")
        public boolean enableChunkExplorer = false;

        @Comment("How many cycles are idled before next preload batch. In 6 seconds intervals. A rate of 1 means every 6 seconds. 100 is every 10 minutes.")
        public int chunkExploreIdleTime = 20;

        @Comment("Skips background chunk loading while the average heap allocation rate over the last 60 seconds exceeds this value. Lower it to make the explorer yield sooner under memory pressure. Takes integer value in megabytes per second")
        public int chunkExploreMaxAllocationRate = 800;

        @Comment("Disables background chunk loading once the chunk folder size on disk has exceed this size. Assumes 8KB per chunk. Takes integer value in Gigabytes")
        public int chunkExploreMaximumDiskSize = 8;

        @Comment("Skips background chunk loading while the server's average tick time is above this many milliseconds. A healthy server tick is 50ms or less. Raise it to let the explorer keep working on a busy server, lower it to make the explorer yield sooner. Takes integer value in milliseconds")
        public int chunkExploreMaxAllowedTickSize = 45;

        @Comment("Dimensions where the chunks each player has traveled to are tracked and saved")
        @ExpectedType(String.class)
        public List<String> trackPlayerMovementInDimensions = new ArrayList<>(List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"));
    }

    public static class CHealingPowder {

        @Comment("Hunger points of food needed for each health point (half heart) of Potency on Healing Powder; fractions round randomly")
        public int hungerPointsPerHealthPoint = 4;

        @Comment("Highest Potency a Healing Powder or Healing Potion can reach, at most 20")
        public int maxHealingPotency = 20;
    }

    public static class ConfigFiles {
        @Comment("File path to EnchantedEssence config file")
        public String essenceConfigFilePath = "config/HBEnchantedEssenceConfig.json";
    }

    public static class CPerformanceImpactConfig {

        @Comment("Dictates the performance impact of any Holy Buckets mods by controlling settings that influence operations per second or number of threads. Options are VERY_LOW, LOW, MEDIUM, HIGH, VERY_HIGH")
        public String performanceImpact = "MEDIUM";
    }
}
