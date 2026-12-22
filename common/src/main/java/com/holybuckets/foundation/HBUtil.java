package com.holybuckets.foundation;


import com.google.gson.*;
import com.holybuckets.foundation.block.ModBlocks;
import com.holybuckets.foundation.event.EventRegistrar;
import com.holybuckets.foundation.exception.NoDefaultConfig;
import com.holybuckets.foundation.mixin.ClientLevelAccessor;
import com.holybuckets.foundation.modelInterface.IStringSerializable;
import com.holybuckets.foundation.player.ManagedPlayer;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.JsonOps;
import io.netty.util.collection.LongObjectHashMap;
import io.netty.util.collection.LongObjectMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.blay09.mods.balm.api.Balm;
import net.blay09.mods.balm.api.event.EventPriority;
import net.blay09.mods.balm.api.event.PlayerLoginEvent;
import net.blay09.mods.balm.api.event.server.ServerStartedEvent;
import net.blay09.mods.balm.api.event.server.ServerStartingEvent;
import net.blay09.mods.balm.api.event.server.ServerStoppedEvent;
import net.blay09.mods.balm.api.network.BalmNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.tags.TagKey;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.blay09.mods.balm.api.BalmRegistries;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;
import org.apache.commons.lang3.tuple.Pair;

import javax.annotation.Nullable;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import com.holybuckets.foundation.util.ModContext;
import net.minecraft.ResourceLocationException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.stream.Collectors;

/**
* Class: HolyBucketsUtility
* Description: This class will contain utility methods amd objects that I find myself using frequently
*
 */
public class HBUtil {

    public static final String CLASS_ID = "004";

    public static void init(EventRegistrar reg) {
        NetworkUtil.init(reg);
        LevelUtil.init(reg);
    }

    public static ResourceLocation LOC(String namespace, String path) {
        if(namespace == null || namespace.isEmpty()) {
            namespace = "minecraft";
        }
        return new ResourceLocation(namespace, path);
    }

    public static String READ(String group, String modId, String enUsField) {
        return Component.translatable(group + "." + modId + "." + enUsField).getString();
    }

    public static ResourceLocation LOC(String qualified) {
        if(!qualified.contains(":")) {
            return LOC("minecraft", qualified);
        }
        String[] parts = qualified.split(":");
        return LOC(parts[0], parts[1]);
    }

    public enum JTYPE {
        STRING, NUMBER, BOOLEAN, OBJECT, ARRAY, NULL
    }
    public static boolean JCHECK(JsonObject json, String prop, JTYPE type) {
        if(json==null || prop==null || prop.isBlank()) return false;
        if(!json.has(prop)) return false;
        JsonElement element = json.get(prop);
        return switch (type) {
            case STRING -> element.isJsonPrimitive() && element.getAsJsonPrimitive().isString();
            case NUMBER -> element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber();
            case BOOLEAN -> element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean();
            case OBJECT -> element.isJsonObject();
            case ARRAY -> element.isJsonArray();
            case NULL -> element.isJsonNull();
        };
    }

    public static boolean JCHECK(JsonElement element, JTYPE type) {
        if(element==null) return false;
        return switch (type) {
            case STRING -> element.isJsonPrimitive() && element.getAsJsonPrimitive().isString();
            case NUMBER -> element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber();
            case BOOLEAN -> element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean();
            case OBJECT -> element.isJsonObject();
            case ARRAY -> element.isJsonArray();
            case NULL -> element.isJsonNull();
        };
    }

    public static class PlayerUtil {


        public static List<ServerPlayer> getAllPlayers() {
            MinecraftServer server = GeneralConfig.getInstance().getServer();
            if (server == null)
                return List.of();
            return server.getPlayerList().getPlayers();
        }

        public static List<ServerPlayer> getAllPlayers(Level l) {
            MinecraftServer server = GeneralConfig.getInstance().getServer();
            if (server == null)
                return List.of();
            List<ServerPlayer> players = new ArrayList<>();
            for(ServerPlayer p : server.getPlayerList().getPlayers()) {
                if(p.level().dimension() == l.dimension()) {
                    players.add(p);
                }
            }
            return players;
        }

        public static List<Player> getAllSidedPlayers() {
            MinecraftServer server = GeneralConfig.getInstance().getServer();
            if (GeneralConfig.getInstance().isServerSide()) {
                List<Player> players = new ArrayList<>();
                server.getPlayerList().getPlayers().forEach(p -> players.add(p) );
                return players;
            }
            return List.of(GeneralConfig.getLocalPlayer());
        }


        public static List<ServerPlayer> getAllPlayersInBlockRange(BlockPos center, int range) {
            if (range < 1)
                return Collections.emptyList();

            List<ServerPlayer> players = getAllPlayers();
            List<ServerPlayer> playersInRange = new ArrayList<>();
            for (ServerPlayer player : players) {
                if (player.blockPosition().distSqr(center) <= range * range) {
                    playersInRange.add(player);
                }
            }
            return playersInRange;
        }

        public static List<ServerPlayer> getAllPlayersInChunkRange(ChunkAccess center, int range) {
            List<ServerPlayer> players = getAllPlayers();
            List<ServerPlayer> playersInRange = new ArrayList<>();
            BlockPos centerPos = center.getPos().getWorldPosition();
            for (ServerPlayer player : players) {
                if (getAllPlayersInBlockRange(centerPos, range * 16).contains(player)) {
                    playersInRange.add(player);
                }
            }
            return playersInRange;
        }


        /**
         * Returns empty string if the gameProfile is not ready
         * @param p
         * @return
         */
        public static String getId(Player p)
        {
            if(p==null) return null;

            GameProfile gp = p.getGameProfile();
            if( gp == null ) {
                LoggerBase.logError( null, "004000", "Error getting player id, game profile is null");
                return null;
            }
            String prefix = "CLIENT:";
            if( p instanceof ServerPlayer || GeneralConfig.getInstance().isIntegrated() ) {
                prefix = "SERVER:";
            }
            return prefix + gp.getName().toString();
        }

        public static ServerPlayer getServerPlayer(Player p) {
            if (p == null) return null;
            if (p instanceof ServerPlayer) {
                return (ServerPlayer) p;
            }
            return (ServerPlayer) getPlayer(getId(p), PlayerNameSpace.SERVER);
        }

            public static ServerPlayer getRandomPlayer() {
                var players = getAllPlayers();
                if (players.isEmpty()) return null;
                int i = GeneralConfig.getRandom().nextInt(players.size());
                return players.get(i);
            }

            public static ServerPlayer getRandomPlayer(Level l)
            {
                var players = getAllPlayers(l);
                if (players.isEmpty()) return null;
                int i = GeneralConfig.getRandom().nextInt(players.size());
                return players.get(i);
            }

            //create a PlayerNameSpace for CLIENT and SERVER
        public enum PlayerNameSpace {
            SERVER,
            CLIENT
        }
        public static Player getPlayer(String id, PlayerNameSpace nameSpace) {

             if( id == null || id.isEmpty() || nameSpace == null ) {
                 return null;
             }
            String playerName = id.replace("CLIENT:", "").replace("SERVER:", "");
            if( nameSpace == PlayerNameSpace.CLIENT ) {
                ManagedPlayer mp = ManagedPlayer.PLAYERS.get("CLIENT:" + playerName);
                return mp == null ? null : mp.getPlayer();
            } else if( nameSpace == PlayerNameSpace.SERVER ) {
                ManagedPlayer mp = ManagedPlayer.PLAYERS.get("SERVER:" + playerName);
                return mp == null ? null : mp.getServerPlayer();
            }
            return null;
        }


        //Inventory stuff
        public static HashMap<ItemStack, Integer> parseInventory(Inventory inventory) {
            return ItemUtil.parseInventory(inventory);
        }

        public static Map<Block, Integer> parseInventoryBlocks(Inventory inventory) {
            Map<ItemStack, Integer> itemMap = ItemUtil.parseInventory(inventory);
            Map<Block, Integer> blockMap = new HashMap<>();
            for(Map.Entry<ItemStack, Integer> entry : itemMap.entrySet()) {
                ItemStack stack = entry.getKey();
                Block block = Block.byItem(stack.getItem());
                if(block==Blocks.AIR) continue;
                int idx = entry.getValue();
                blockMap.put(block, idx);
            }

            return blockMap;
        }

        public static Map<Item, Integer> getInventoryItemCounts(Inventory inventory) {
            Map<Item, Integer> counts = new HashMap<>();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack.isEmpty()) continue;
                counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
            return counts;
        }

        public static Map<Block, Integer> getInventoryBlockCounts(Inventory inventory) {
            Map<Block, Integer> counts = new HashMap<>();
            getInventoryItemCounts(inventory).forEach((item, count) -> {
                Block block = Block.byItem(item);
                if (block != Blocks.AIR) counts.merge(block, count, Integer::sum);
            });
            return counts;
        }

    }

    public static class EffectUtil {

        public static String effectToString(MobEffect effect) {
            if( effect == null ) {
                LoggerBase.logError( null, "004000", "Error parsing effect to string, effect is null");
                return null;
            }
            return effect.toString().replace("MobEffect{", "").replace("}", "");
        }

        //mobEffectNameToEffect
        public static MobEffect mobEffectNameToEffect(String qualifiedEffectName) {
            String[] parts = qualifiedEffectName.split(":");
            if( parts.length < 2 ) {
                return mobEffectNameToEffect("minecraft", qualifiedEffectName);
            }
            return mobEffectNameToEffect(parts[0], parts[1]);
        }

        public static MobEffect mobEffectNameToEffect(String nameSpace, String effectName) {
            ResourceLocation effectKey = new ResourceLocation(nameSpace.trim(), effectName.trim());
            return mobEffectNameToEffect(effectKey);
        }

        public static MobEffect mobEffectNameToEffect(ResourceLocation loc) {
            MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(loc);
            if(effect==null ) {
                LoggerBase.logError( null, "004002", "Error parsing effect name as string into a Minecraft MobEffect type, " +
                    "effect name provided was not found in Minecraft MobEffect registry: " + loc);
                return null;
            }

            return effect;
        }

    }

    public static class ItemUtil {

        public static String itemToString(Item item) {
            if( item == null ) {
                LoggerBase.logError( null, "004000", "Error parsing item to string, item is null");
                return null;
            }
            return item.toString().replace("Item{", "").replace("}", "");
        }

        public static Item toItem(ResourceLocation loc) {
            return itemNameToItem(loc.getNamespace(), loc.getPath());
        }

        public static Item itemNameToItem(String qualifiedItemName) {
            String[] parts = qualifiedItemName.split(":");
            if( parts.length < 2 ) {
             return itemNameToItemAnyNamespace(qualifiedItemName);
            }
            return itemNameToItem(parts[0], parts[1]);
        }

        /**
         * Looks up an item name without a namespace in minecraft first, then in every loaded mod's namespace
         * @return the first item found, or null
         */
        public static Item itemNameToItemAnyNamespace(String itemName)
        {
            if( itemName == null || itemName.isBlank() ) return itemNameToItem("minecraft", itemName);

            String path = itemName.trim();
            Item item = findItem("minecraft", path);
            if( item != null ) return item;

            for( String modId : ModContext.getInstance().getAll().keySet() ) {
                item = findItem(modId, path);
                if( item != null ) return item;
            }

            LoggerBase.logError( null, "004002", "Error parsing item name as string into a Minecraft Item type, " +
                "item name provided was not found under minecraft or any loaded mod: " + itemName);
            return null;
        }

        private static Item findItem(String nameSpace, String path) {
            try {
                Item item = BuiltInRegistries.ITEM.get(new ResourceLocation(nameSpace, path));
                return item.equals(Items.AIR) ? null : item;
            } catch (ResourceLocationException e) {
                return null;
            }
        }

        public static Item itemNameToItem(String nameSpace, String itemName)
        {
            if( itemName == null || itemName.isEmpty() ) {
                LoggerBase.logError( null, "004001", "Error parsing item name as string into a Minecraft Item type, " +
                    "type provided was null or provided as empty string");
                return null;
            }

            ResourceLocation itemKey = new ResourceLocation(nameSpace.trim(), itemName.trim());
            Item item = BuiltInRegistries.ITEM.get(itemKey);

            if(item.equals(Items.AIR) ) {
                LoggerBase.logError( null, "004002", "Error parsing item name as string into a Minecraft Item type, " +
                    "item name provided was not found in Minecraft Item registry: " + itemName);
                    return null;
            }

            return item;
        }


        public static int getItemId(Item item) {
            if( item == null ) return -1;
            return BuiltInRegistries.ITEM.getId(item);
        }

        @Nullable
        public static Item getItem(int regId) {
            if( regId < 0 || regId >= BuiltInRegistries.ITEM.size() ) return null;
            Item item = BuiltInRegistries.ITEM.byId(regId);
            return (item == null || item == Items.AIR) ? null : item;
        }

        public static String encodeMessageItem(Item item) {
            int id = getItemId(item);
            if( id < 0 ) return "";
            return "{I:" + id + "}";
        }


        public static final List<String> ENCHANT_LEVEL_STRINGS = List.of(
            "", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X",
            "XI", "XII", "XIII", "XIV", "XV", "XVI", "XVII", "XVIII", "XIX", "XX",
            "XXI", "XXII", "XXIII", "XXIV", "XXV"
        );

        @Nullable
        public static Enchantment enchantNameToEnchant(String qualifiedStringEnchant)
        {
            String nmspc;
            String enchantName = qualifiedStringEnchant;
            int lvl = 1;

            if( enchantName.contains("#") )
            {
                String[] parts = enchantName.split("#");
                enchantName = parts[0];
            }

            if( !qualifiedStringEnchant.contains(":") ) {
                nmspc = "minecraft";
            } else {
                nmspc = qualifiedStringEnchant.split(":")[0];
                enchantName = qualifiedStringEnchant.split(":")[1];
            }

            return enchantNameToEnchant(nmspc, enchantName);
        }


        @Nullable
        public static Enchantment enchantNameToEnchant(String namespace, String enchantName) {
         ResourceLocation key = new ResourceLocation(namespace.trim(), enchantName.trim());
         return BuiltInRegistries.ENCHANTMENT.get(key);
        }

        public static int getEnchantLevel(String enchant) {
            if( enchant.contains("#") )
            {
                String[] parts = enchant.split("#");
                enchant = parts[0];
                String eLevel = parts[1].trim();
                int lvl = ENCHANT_LEVEL_STRINGS.indexOf(eLevel);
                if(lvl > 0) return lvl;
            }
            return  1;
        }

        // Maps each non-empty ItemStack to the slot index it occupies (0-35 main, 36-39 armor, 40 offhand)
        public static HashMap<ItemStack, Integer> parseInventory(Inventory inventory) {
            HashMap<ItemStack, Integer> itemSlotMap = new HashMap<>();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack.isEmpty()) continue;
                itemSlotMap.put(stack, i);
            }
            return itemSlotMap;
        }

        public static boolean itemHasEnchant(ItemStack stack, Enchantment enchant) {
            if (stack == null || stack.isEmpty() || enchant == null) return false;
            return EnchantmentHelper.getItemEnchantmentLevel(enchant, stack) > 0;
        }

        public static boolean itemHasEnchant(ItemStack stack, String qualifiedEnchantName) {
            return itemHasEnchant(stack, enchantNameToEnchant(qualifiedEnchantName));
        }

        // Returns enchant level of item and enchant, 0 otherwise
        public static int getEnchantLevel(ItemStack stack, Enchantment enchant) {
            if (stack == null || stack.isEmpty() || enchant == null) return 0;
            int lvl = EnchantmentHelper.getItemEnchantmentLevel(enchant, stack);
            if (lvl < 1) return 0;
            return lvl;
        }

        public static int getEnchantLevel(ItemStack stack, String qualifiedEnchantName) {
            return getEnchantLevel(stack, enchantNameToEnchant(qualifiedEnchantName));
        }

        // Adds enchantment to an item, adding levels if it already exists
        public static void addEnchant(ItemStack stack, Enchantment enchant, int level) {
            if (stack == null || stack.isEmpty() || enchant == null || level < 1) return;
            int lvl = getEnchantLevel(stack, enchant);
            setEnchant(stack, enchant, lvl + level);
        }

        public static void removeEnchant(ItemStack stack, Enchantment enchant) {
            if (stack == null || stack.isEmpty() || enchant == null) return;
            Map<Enchantment, Integer> enchants = new HashMap<>(EnchantmentHelper.getEnchantments(stack));
            enchants.remove(enchant);
            EnchantmentHelper.setEnchantments(enchants, stack);
        }

        public static void setEnchant(ItemStack stack, Enchantment enchant, int level) {
            if (stack == null || stack.isEmpty() || enchant == null || level < 0) return;
            if (level == 0) {
                removeEnchant(stack, enchant);
                return;
            }
            Map<Enchantment, Integer> enchants = new HashMap<>(EnchantmentHelper.getEnchantments(stack));
            enchants.put(enchant, level);
            EnchantmentHelper.setEnchantments(enchants, stack);
        }

        public static boolean isTool(Item item) {
            return item instanceof TieredItem || item instanceof ShearsItem || item instanceof TridentItem;
        }

        public static boolean isTool(ItemStack stack) {
            return stack != null && !stack.isEmpty() && isTool(stack.getItem());
        }

        public static void setItemName(ItemStack stack, Component name) {
            if (stack == null || stack.isEmpty() || name == null) return;
            stack.setHoverName(Component.empty().withStyle(style -> style.withItalic(false)).append(name));
        }

        public static void setItemLore(ItemStack stack, List<Component> lore) {
            if (stack == null || stack.isEmpty() || lore == null) return;
            ListTag lines = new ListTag();
            lore.forEach(line -> lines.add(StringTag.valueOf(Component.Serializer.toJson(line))));
            stack.getOrCreateTagElement(ItemStack.TAG_DISPLAY).put(ItemStack.TAG_LORE, lines);
        }

    }

    public static class BlockUtil {

        public static final Vec3i[] NEIGHBOR_COORDS = {
            new Vec3i(1, 0, 0), new Vec3i(-1, 0, 0), new Vec3i(0, 1, 0),
            new Vec3i(0, -1, 0), new Vec3i(0, 0, 1), new Vec3i(0, 0, -1)
        };

        public static Vec3 toVec3(Vec3i pos ) {
            if( pos == null ) return null;
            return new Vec3(pos.getX(), pos.getY(), pos.getZ());
        }

        public static BlockPos toBlockPos(Vec3 pos) {
            if( pos == null ) return null;
            return new BlockPos((int) pos.x, (int) pos.y, (int) pos.z);
        }

        /**
         * Convert a block to its string name for formatting
         * @param blockType - Block object
         * @return String formatted like Block{minecraft:iron_ore}
         */
        public static String blockToString(Block blockType)
        {
            if( blockType == null)
            {
                LoggerBase.logError( null, "004000", "Error parsing blockType to string, blockType is null");
                return null;
            }

            return blockType.toString().replace("Block{", "").replace("}", "");
        }

        /**
         * Convert a block name as a string to a Minecraft Block Object: eg. "minecraft:iron_ore" to Blocks.IRON_ORE
         * @param blockName - String name of the block
         * @return Block object
         */
        public static Block blockNameToBlock(String blockName)
        {
            if( blockName == null || blockName.isEmpty() )
            {
                LoggerBase.logError( null, "004001", "Error parsing block name as string into a Minecraft Block type, " +
                    "type provided was null or provided as empty string");
                return ModBlocks.empty.get();
            }

            if( blockName.contains(":") )
            {
                String[] parts = blockName.split(":");
                return blockNameToBlock(parts[0], parts[1]);
            }

            return blockNameToBlock("minecraft", blockName);
        }

        /**
         * Convert a block name as a string to a Minecraft Block Object: eg. "minecraft:iron_ore" to Blocks.IRON_ORE
         * @param blockName - String name of the block
         * @param namespace - Namespace of the block
         * @return Block object
         */
        public static Block blockNameToBlock(String namespace, String blockName)
        {
            if( blockName == null || blockName.isEmpty() )
            {
                LoggerBase.logError( null, "004001", "Error parsing block name as string into a Minecraft Block type, " +
                    "type provided was null or provided as empty string");
                return null;
            }

            if( namespace == null || namespace.isEmpty() )
               namespace = "minecraft";

            BalmRegistries registries = Balm.getRegistries();
            ResourceLocation blockKey = new ResourceLocation(namespace.trim(), blockName.trim());
            Block b = registries.getBlock(blockKey);

            if( b == null )
            {
                LoggerBase.logError( null, "004002", "Error parsing block name as string into a Minecraft Block type, " +
                    "block name provided was not found in Minecraft Block registry: " + blockName);
            }

            return b;
        }

        /**
         * Gets the ResourceLocation for a block from a string identifier
         * @param blockId String block identifier (e.g. "minecraft:stone")
         * @return ResourceLocation for the block, or null if invalid
         */
        public static ResourceLocation getBlockResourceLocation(String blockId) {
            if (blockId == null || blockId.isEmpty()) {
                return null;
            }
            String[] parts = blockId.split(":");
            String namespace = parts.length > 1 ? parts[0] : "minecraft";
            String path = parts.length > 1 ? parts[1] : parts[0];
            return new ResourceLocation(namespace.trim(), path.trim());
        }

        /**
         * Gets the ResourceLocation for a block
         * @param block Block to get ResourceLocation for
         * @return ResourceLocation for the block, or null if block is null
         */
        public static ResourceLocation getBlockResourceLocation(Block block) {
            if (block == null) {
                return null;
            }
            return BuiltInRegistries.BLOCK.getKey(block);
        }

        public static String positionToString(Vec3i pos)
        {
            if( pos == null)
                return null;
            return "[" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + "]";
        }

        //write stringToBlockPos method to reverse the above, return Vec3i
        public static BlockPos stringToBlockPos(String posString)
        {
            if( posString == null || posString.isEmpty() )
                return null;

            posString = posString.replace("[", "").replace("]", "");
            String[] parts = posString.split(",");
            if( parts.length != 3 ) {
                return null;
            }

            int x = Integer.parseInt(parts[0].trim());
            int y = Integer.parseInt(parts[1].trim());
            int z = Integer.parseInt(parts[2].trim());

            return new BlockPos(x, y, z);
        }

        /**
         * If one or more coordinates are specified as null, any will match
         * @param all
         * @param x
         * @param y
         * @param z
         * @return
         */
        public static List<Pair<BlockState, BlockPos>> findBlockPos(List<Pair<BlockState, BlockPos>> all, Integer x, Integer y, Integer z) {
            List<Pair<BlockState, BlockPos>> found = new ArrayList<>();
            for(Pair<BlockState, BlockPos> p : all) {
                if( (x == null || p.getRight().getX() == x) &&
                    (y == null || p.getRight().getY() == y) &&
                    (z == null || p.getRight().getZ() == z) )
                {
                    found.add(p);
                }
            }
            return found;
        }

        /**
         * Returns true if the given pair is within the interger block range
         * @param p
         * @param center
         * @param radius
         * @return
         */
        public static boolean inRange(Pair<BlockState, BlockPos> p, BlockPos center,  int radius) {
            return inRange(p.getRight(), center, radius);
        }

        public static boolean inRange(BlockPos p, BlockPos center,  int radius) {
            if( p == null ) return false;
            if( center == null ) center = new BlockPos(0, 0, 0);
            return p.distSqr(center) <= radius * radius;
        }

        public static int distanceSqr(BlockPos p1, BlockPos p2) {
            return (int) p1.distSqr(p2);
        }

        public static Map<BlockState, List<BlockPos>> condenseBlockStates(List<Pair<BlockState,BlockPos>> blockStates)
        {
            Map<BlockState, List<BlockPos>> blocks = new HashMap<>();
            for(Pair<BlockState, BlockPos> pair : blockStates)
            {
                blocks.putIfAbsent(pair.getLeft(), new ArrayList<>());
                blocks.get(pair.getLeft()).add(pair.getRight());
            }
            return blocks;
        }

        public static List<Pair<BlockState, BlockPos>> expandBlockStates(Map<BlockState, List<BlockPos>> blocks)
        {
            List<Pair<BlockState, BlockPos>> blockStates = new ArrayList<>();
            for(BlockState block : blocks.keySet())
            {
                for(BlockPos pos : blocks.get(block))
                {
                    blockStates.add(Pair.of(block, pos));
                }
            }
            return blockStates;
        }

        public static String serializeBlockPos(List<BlockPos> list) {
            //hijack serialize BlockPairs and ModBlocks.Empty
            if( list == null || list.isEmpty() )
                return "[]";

            Map<Block, List<BlockPos>> blocks = new HashMap<>();
            blocks.putIfAbsent(ModBlocks.empty.get(), list);
            return serializeBlockPairs(blocks);
        }

        public static List<BlockPos> deserializeBlockPos(String data) {
            //hijack deserialize BlockPairs and ModBlocks.Empty
            if( data == null || data.isEmpty() || data.equals("[]") )
                return Collections.emptyList();

            Map<Block, List<BlockPos>> blocks = deserializeBlockPairs(data);
            if( blocks.isEmpty() )
                return Collections.emptyList();

            return blocks.getOrDefault(ModBlocks.empty.get(), Collections.emptyList());
        }

        /**
         * Serialize a map of blocks and their positions to a string
         * @param blocks - Map of blocks and their positions
         * @return serialized string of block, position collections
         */
        public static String serializeBlockPairs(Map<Block, List<BlockPos>> blocks)
        {
            StringBuilder blockUpdates = new StringBuilder();
            for(Block block : blocks.keySet())
            {
                blockUpdates.append("{");
                String blockName = BlockUtil.blockToString(block);
                blockUpdates.append(blockName);
                blockUpdates.append("=");

                List<BlockPos> positions = blocks.get(block);
                if( positions.isEmpty() )
                {
                    blockUpdates.append("[]}, ");
                    continue;
                }

                for(BlockPos pos : positions)
                {
                    TripleInt vec = new TripleInt(pos);
                    blockUpdates.append( ("[" + vec.x + "," + vec.y + "," + vec.z + "]") );
                    blockUpdates.append("&");
                }
                blockUpdates.deleteCharAt(blockUpdates.length() - 1);
                blockUpdates.append("}, ");
            }
            //remove trailing comma and space
            blockUpdates.deleteCharAt(blockUpdates.length() - 1);
            blockUpdates.deleteCharAt(blockUpdates.length() - 1);

            return blockUpdates.toString();
        }

        /**
         * Deserialize a string to a map of blocks and all their positions
         * @param data - serialized string of block, position collections
         * @return Map of blocks and their positions
         */
        public static Map<Block, List<BlockPos>> deserializeBlockPairs(String data)
        {
            Map<Block, List<BlockPos>> blockPairs = new HashMap<>();
            String[] blocks = data.split(", ");

            for (String pairs : blocks)
            {
                //remove curly braces
                pairs = pairs.substring(1, pairs.length() - 1);

                String[] parts = pairs.split("=");
                String[] blockParts = parts[0].split(":");
                Block blockType = BlockUtil.blockNameToBlock(blockParts[0], blockParts[1]);

                blockPairs.put(blockType, new ArrayList<>());
                String[] positions = parts[1].split("&");

                if( positions[0].contains("[]") )
                    continue;

                for( String pos : positions )
                {
                    String[] vec = pos.replace("[", "").replace("]","").split(",");
                    int x = Integer.parseInt(vec[0]);
                    int y = Integer.parseInt(vec[1]);
                    int z = Integer.parseInt(vec[2]);
                    BlockPos blockPos = new BlockPos(x, y, z);
                    blockPairs.get(blockType).add(blockPos);
                }

            }

            return blockPairs;
        }

        /**
         * Serialize a map of block states and their positions to an SNBT string, keeping every state property
         * @param blocks - Map of block states and their positions
         * @return {entries:[{state:{...}, pos:[I;x,y,z,...]}, ...]}
         */
        public static String serializeBlockStatePairs(Map<BlockState, List<BlockPos>> blocks) {
            ListTag entries = new ListTag();
            for (Map.Entry<BlockState, List<BlockPos>> entry : blocks.entrySet()) {
                List<BlockPos> positions = entry.getValue();
                int[] xyz = new int[positions.size() * 3];
                for (int i = 0; i < positions.size(); i++) {
                    BlockPos pos = positions.get(i);
                    xyz[i * 3] = pos.getX();
                    xyz[i * 3 + 1] = pos.getY();
                    xyz[i * 3 + 2] = pos.getZ();
                }

                CompoundTag tag = new CompoundTag();
                tag.put("state", NbtUtils.writeBlockState(entry.getKey()));
                tag.putIntArray("pos", xyz);
                entries.add(tag);
            }

            CompoundTag root = new CompoundTag();
            root.put("entries", entries);
            return root.toString();
        }

        /**
         * Deserialize a string from serializeBlockStatePairs back to block states and their positions
         * @param data - SNBT string from serializeBlockStatePairs
         * @return Map of block states and their positions, empty if the data cannot be parsed
         */
        public static Map<BlockState, List<BlockPos>> deserializeBlockStatePairs(String data) {
            Map<BlockState, List<BlockPos>> stateMap = new HashMap<>();
            if (data == null || data.isEmpty()) return stateMap;

            CompoundTag root;
            try {
                root = TagParser.parseTag(data);
            } catch (CommandSyntaxException e) {
                LoggerBase.logError(null, CLASS_ID + "010", "Error deserializing block state pairs: " + e.getMessage());
                return stateMap;
            }

            ListTag entries = root.getList("entries", Tag.TAG_COMPOUND);
            for (int i = 0; i < entries.size(); i++) {
                CompoundTag tag = entries.getCompound(i);
                BlockState state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("state"));
                int[] xyz = tag.getIntArray("pos");

                List<BlockPos> positions = stateMap.computeIfAbsent(state, s -> new ArrayList<>());
                for (int j = 0; j + 2 < xyz.length; j += 3) {
                    positions.add(new BlockPos(xyz[j], xyz[j + 1], xyz[j + 2]));
                }
            }
            return stateMap;
        }


        public static int mapTo1DNumber(TripleInt p) {
            return mapTo1DNumber(new BlockPos(p.x,p.y,p.z));
        }

        /**
         * Takes a blockPos - a 3D entity and maps it to a unique 1D number
         * @param p
         * @return
         */
        public static int mapTo1DNumber(BlockPos p) {
            // Zigzag encoding: turns negative numbers into unique positive integers
            int x = (p.getX() << 1) ^ (p.getX() >> 31);
            int y = (p.getY() << 1) ^ (p.getY() >> 31);
            int z = (p.getZ() << 1) ^ (p.getZ() >> 31);

            // Szudzik pairing function for combining two ints into one (no overflow worries)
            long pairXY = (x >= y) ? (long)x * x + x + y : (long)y * y + x;
            long pairXYZ = ((int)pairXY >= z) ? (long)((int)pairXY) * ((int)pairXY) + (int)pairXY + z
                : (long)z * z + (int)pairXY;

            // Compress to 32-bit int with simple folding (optional)
            return (int)(pairXYZ ^ (pairXYZ >>> 32));
        }


    }
    //END BLOCK UTIL

    private static Registry<Biome> BIOME_REGISTRY;
    private static Registry<Item> ITEM_REGISTRY;
    private static Registry<Structure> STRUCTURE_REGISTRY;

    public static void init(MinecraftServer server) {
        BIOME_REGISTRY = server.registryAccess().registryOrThrow(Registries.BIOME);
        ITEM_REGISTRY = server.registryAccess().registryOrThrow(Registries.ITEM);
        STRUCTURE_REGISTRY = server.registryAccess().registryOrThrow(Registries.STRUCTURE);
    }

    @Nullable
    private static Registry<Biome> getBiomeRegistry() {
        if( BIOME_REGISTRY != null ) return BIOME_REGISTRY;
        Level level = GeneralConfig.LOCAL_LEVEL;
        if( level == null ) return null;
        return level.registryAccess().registry(Registries.BIOME).orElse(null);
    }

    public static class LevelUtil {

        public static void init(EventRegistrar reg) {
            reg.registerOnBeforeServerStarted(LevelUtil::onServerStart, EventPriority.Highest);
        }

        private static void onServerStart(ServerStartingEvent event) {
            levelIdCache.clear();
        }


        public enum LevelNameSpace {
            CLIENT,
            SERVER
        }
        @Nullable
        public static Level toLevel(@Nullable LevelNameSpace nameSpace, String dimensionId)
        {
            String levelId = dimensionId.replace("CLIENT:", "").replace("SERVER:", "");

            if(!dimensionId.contains(":"))
                levelId = "minecraft:" + levelId;

            if( nameSpace == LevelNameSpace.CLIENT ) {
                levelId = "CLIENT:" + levelId;
            } else if( nameSpace == LevelNameSpace.SERVER ) {
                levelId = "SERVER:" + levelId;
            }
            if(nameSpace == null) {
                Level level = toLevel(LevelNameSpace.SERVER, dimensionId);
                if(level != null) return level;
                return toLevel(LevelNameSpace.CLIENT, dimensionId);
            }

            return (Level) toLevel(levelId);
        }

        public static Level toLevel(LevelNameSpace nameSpace, ResourceKey<Level> key) {
            return toLevel(nameSpace, key.location());
        }

        public static Level toLevel(LevelNameSpace nameSpace, ResourceLocation loc) {
            if (loc == null) {
                return null;
            }
            return toLevel(nameSpace, loc.toString());
        }


        public static ServerLevel toServerLevel(String id) {

            return (ServerLevel) toLevel(LevelNameSpace.SERVER, id.replace("CLIENT:", "").replace("SERVER:", ""));
        }

        public static Level toClientLevel(String id) {
            return toLevel(LevelNameSpace.CLIENT, id.replace("CLIENT:", "").replace("SERVER:", ""));
        }

        private static LevelAccessor toLevel(String id) {
            return GeneralConfig.getInstance().getLevel(id);
        }

        private static Map<LevelAccessor, String> levelIdCache = new ConcurrentHashMap<>();
        public static String toLevelId(LevelAccessor level)
        {
            if (level == null) return null;
            if (levelIdCache.containsKey(level)) return levelIdCache.get(level);

            String id;
            String levelName = ((Level) level).dimension().location().toString();
            if(level.isClientSide()) {
                id = "CLIENT:" + levelName;
            } else {
                id = "SERVER:" + levelName;
            }
            levelIdCache.put(level, id);
            return id;
        }


        public static String toLevelIdAgnostic(LevelAccessor level) {
            String id = toLevelId(level);
            return id.replace("CLIENT:", "").replace("SERVER:", "");
        }

        public static String toLevelId(LevelNameSpace nm, LevelAccessor level) {
          String id = toLevelId(level);
          String baseId = id.replace("CLIENT:", "").replace("SERVER:", "");
          if( nm == LevelNameSpace.CLIENT ) {
              return "CLIENT:" + baseId;
          } else if( nm == LevelNameSpace.SERVER ) {
                return "SERVER:" + baseId;
            }
            return baseId;
        }

        public static boolean testLevel(Level level, String levelNameSpace, String levelId) {
            return testLevel(level, new ResourceLocation(levelNameSpace + ":" + levelId));
        }

        public static boolean testLevel(Level level, ResourceLocation location) {
            return level.dimension().location().equals(location);
        }

        /**
         * Gets the ResourceLocation for a level from a string identifier
         * @param levelId String level identifier (e.g. "minecraft:overworld")
         * @return ResourceLocation for the level, or null if invalid
         */
        public static ResourceLocation getLevelResourceLocation(String levelId) {
            if (levelId == null || levelId.isEmpty()) {
                return null;
            }
            String[] parts = levelId.split(":");
            String namespace = parts.length > 1 ? parts[0] : "minecraft";
            String path = parts.length > 1 ? parts[1] : parts[0];
            return new ResourceLocation(namespace.trim(), path.trim());
        }

        /**
         * Gets the ResourceLocation for a level
         * @param level Level to get ResourceLocation for
         * @return ResourceLocation for the level, or null if level is null
         */
        public static ResourceLocation getLevelResourceLocation(Level level) {
            if (level == null) {
                return null;
            }
            return level.dimension().location();
        }

        /**
         * Gets a biome from the vanilla biome registry using a string ID
         * @param biomeName String biome identifier (e.g.minecraft:plains)
         * @return Holder<Biome> for the requested biome, or null if not found
         */
        public static Biome getBiome(String biomeName) {
            ResourceLocation biome = toBiomeResourceLocation(biomeName);
            return getBiome(biome);
        }

        public static ResourceLocation toBiomeResourceLocation(String biomeName)
        {
            if (biomeName == null) return null;
            MinecraftServer server = GeneralConfig.getInstance().getServer();
            if (server == null) return null;

            //try to split biomeName into namespace and path
            String biomeId = biomeName;
            String nmspace = "minecraft";
            if( biomeName.contains(":") ) {
                String[] parts = biomeName.split(":");
                nmspace = parts[0];
                biomeId = parts[1];
            }

            return new ResourceLocation(nmspace, biomeId);
        }

        public static ResourceLocation toBiomeResourceLocation(Biome biome) {
            Registry<Biome> registry = getBiomeRegistry();
            if (biome == null || registry == null) return null;
            return registry.getKey(biome);
        }

        public static String getBiomeNameString(Biome b) {
            Registry<Biome> registry = getBiomeRegistry();
            if (b == null || registry == null) return null;
            ResourceLocation key = registry.getKey(b);
            return key != null ? key.toString() : null;
        }

        public static ResourceLocation toBiomeResourceLocation(Holder<Biome> holderBiome) {
            if (holderBiome == null) return null;
            if( !holderBiome.unwrapKey().isPresent() ) return null;

            return holderBiome.unwrapKey().get().location();
        }

        /**
         * Gets a biome from the vanilla biome registry using a ResourceLocation
         * @param location ResourceLocation for the biome
         * @return Holder<Biome> for the requested biome, or null if not found
         */
        public static Biome getBiome(ResourceLocation location) {
            if (location == null) {
                return null;
            }
            MinecraftServer server = GeneralConfig.getInstance().getServer();
            if (server == null) {
                return null;
            }
            return BIOME_REGISTRY.get(location);
        }

        public static ResourceLocation getBiomeName(Biome b) {
            Registry<Biome> registry = getBiomeRegistry();
            if (b == null || registry == null) return null;
            return registry.getKey(b);
        }

        /**
         * Get biome from portion of section, coordinates 0-16
         * @param sec
         * @param x - section x
         * @param y - section y
         * @param z - section z
         * @return
         */
        public static Holder<Biome> getBiomeFromSection(LevelChunkSection sec, int x, int y, int z) {
            if (sec == null) return null;
            if (sec.getBiomes() == null) return null;
            return sec.getNoiseBiome(x, y, z);
        }

        public static String getBiomeSimpleName(Holder<Biome> h) {
            if( h == null ) return null;
            if( !h.unwrapKey().isPresent() ) return null;

            String name = h.unwrapKey().get().location().getPath();
            String[] parts = name.split("_");
            StringBuilder simpleName = new StringBuilder();
            for(String part : parts) {
                simpleName.append(part.substring(0, 1).toUpperCase()).append(part.substring(1)).append(" ");
            }
            return simpleName.toString().trim();
        }

        public static String getBiomeSimpleNames(Collection<Holder<Biome>> biomes) {
            StringBuilder sb = new StringBuilder();

            List<String> names = biomes.stream().map(LevelUtil::getBiomeSimpleName).collect(Collectors.toList());
            for(String name : names ) {
                if(name == null || name == "") continue;
                sb.append(name.toString().trim()).append(", ");
            }
                if( sb.length() > 2 )
                    sb.delete(sb.length() - 2, sb.length());
            return sb.toString();
        }

        public static List<String> getBiomeNames(Collection<Holder<Biome>> biomes) {
            StringBuilder sb = new StringBuilder();
            List<String> names = new ArrayList<>(biomes.size());
            Runnable empty = new Runnable() {
                @Override
                public void run() {}
            };
            for(Holder<Biome> h : biomes) {
                h.unwrapKey().ifPresentOrElse( key -> names.add(key.toString()), empty );
            }

            return names;
        }

        public static List<Biome> getBiomesFromNamesOrTag(Collection<String> biomeNames) {
            List<Biome> biomes = new ArrayList<>(biomeNames.size());
            for(String name : biomeNames) {
                if(isBiomeTag(name)) {
                    getBiomesInTag(name).forEach(hb -> biomes.add(hb.value()));
                    continue;
                }
                Biome b = getBiome(name);
                if(b != null) biomes.add(b);
            }
            return biomes;
        }

        public static boolean isBiomeTag(String biomeTag) {
            if (biomeTag == null || BIOME_REGISTRY == null) return false;
            ResourceLocation tagId = ResourceLocation.tryParse(biomeTag.startsWith("#") ? biomeTag.substring(1) : biomeTag);
            return tagId != null && BIOME_REGISTRY.getTag(TagKey.create(Registries.BIOME, tagId)).isPresent();
        }


            /**
             * Gets all biomes in a biome tag, e.g. "minecraft:is_forest" or "#c:is_hot"
             * @param biomeTag tag id, the leading # is optional
             * @return biome holders in the tag, empty if the tag is unknown or the registry is not ready
             */
        public static List<Holder<Biome>> getBiomesInTag(String biomeTag) {
            if (biomeTag == null || biomeTag.isEmpty()) return List.of();
            if (!isBiomeTag(biomeTag) ) return List.of();
            ResourceLocation tagId = ResourceLocation.tryParse(biomeTag.startsWith("#") ? biomeTag.substring(1) : biomeTag);
            return BIOME_REGISTRY.getTag(TagKey.create(Registries.BIOME, tagId))
                .map(set -> set.stream().toList())
                .orElse(List.of());
        }

        public static Holder<Biome> getBiomeAtChunk(ServerLevel level, ChunkPos pos) {
            BlockPos point = pos.getWorldPosition().atY(196);
            return getBiomeAtPoint(level, point);
        }

        public static Holder<Biome> getBiomeAtBlock(Level level, BlockPos pos) {
            return level.getBiome(pos);
        }

        /**
         *
         * Handles spots in unloaded Chunks. Server Only
         * @param level
         * @param pos
         * @return
         */
        public static Holder<Biome> getBiomeAtPoint(ServerLevel level, Vec3i pos) {
            BiomeSource source = level.getChunkSource().getGenerator().getBiomeSource();
            return source.getNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getY()),
                QuartPos.fromBlock(pos.getZ()), level.getChunkSource().randomState().sampler());
        }

        public static Holder<Biome> getBiomeAtSurface(ServerLevel level, Vec3i pos) {
            return getBiomeAtPoint(level, new Vec3i(pos.getX(), 196, pos.getZ()));
        }


        //Repeat above for Structures

        public static Structure getStructure(String structureName) {
            ResourceLocation structure = toStructureResourceLocation(structureName);
            return getStructure(structure);
        }

        public static Structure getStructure(ResourceLocation loc) {
            if (loc == null || STRUCTURE_REGISTRY == null) return null;
            return STRUCTURE_REGISTRY.get(loc);
        }

        public static ResourceLocation toStructureResourceLocation(String structureName)
        {
            if (structureName == null) return null;
            String structureId = structureName;
            String nmspace = "minecraft";
            if( structureName.contains(":") ) {
                String[] parts = structureName.split(":");
                nmspace = parts[0];
                structureId = parts[1];
            }

            return new ResourceLocation(nmspace, structureId);
        }

        public static ResourceLocation toStructureResourceLocation(Structure structure) {
            if (structure == null || STRUCTURE_REGISTRY == null) return null;
            return STRUCTURE_REGISTRY.getKey(structure);
        }

        public static String getStructureSimpleName(Structure structure) {
            if( structure == null ) return null;
            ResourceLocation loc = toStructureResourceLocation(structure);
            if( loc == null ) return null;

            String name = loc.getPath();
            String[] parts = name.split("_");
            StringBuilder simpleName = new StringBuilder();
            for(String part : parts) {
                simpleName.append(part.substring(0, 1).toUpperCase()).append(part.substring(1)).append(" ");
            }
            return simpleName.toString().trim();
        }

        public static Set<BlockPos> findInBox(Level level, BoundingBox box, Set<Block> blocks)
        {
            Set<BlockPos> found = new HashSet<>();
            if (level == null || box == null || blocks == null || blocks.isEmpty()) return found;

            int minY = Math.max(box.minY(), level.getMinBuildHeight());
            int maxY = Math.min(box.maxY(), level.getMaxBuildHeight() - 1);
            if (minY > maxY) return found;

            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                    LevelChunk chunk = level.getChunk(cx, cz);
                    int x0 = Math.max(box.minX(), cx << 4);
                    int x1 = Math.min(box.maxX(), (cx << 4) + 15);
                    int z0 = Math.max(box.minZ(), cz << 4);
                    int z1 = Math.min(box.maxZ(), (cz << 4) + 15);

                    for (int si = level.getSectionIndex(minY); si <= level.getSectionIndex(maxY); si++) {
                        LevelChunkSection section = chunk.getSection(si);
                        if (section.hasOnlyAir() || !section.maybeHas(state -> blocks.contains(state.getBlock()))) continue;

                        int baseY = level.getSectionYFromSectionIndex(si) << 4;
                        int y0 = Math.max(minY, baseY);
                        int y1 = Math.min(maxY, baseY + 15);
                        for (int y = y0; y <= y1; y++) {
                            for (int x = x0; x <= x1; x++) {
                                for (int z = z0; z <= z1; z++) {
                                    if (blocks.contains(section.getBlockState(x & 15, y & 15, z & 15).getBlock()))
                                        found.add(new BlockPos(x, y, z));
                                }
                            }
                        }
                    }
                }
            }
            return found;
        }

    }

    private static LevelChunk threadedChunkResult = null;

    public static class ChunkUtil {

        void init(EventRegistrar reg) {
            reg.registerOnBeforeServerStarted(this::onBeforeServerStart, EventPriority.Highest);
        }

        private void onBeforeServerStart(ServerStartingEvent event) {
            forceLoadedChunks.clear();
            forceLoadedChunkTicketIds.clear();
        }

        public static String getId(ChunkAccess chunk) {
            return chunk.getPos().x + "," + chunk.getPos().z;
        }

        public static String getId(int x, int z) {
            return x + "," + z;
        }

        public static String getId( ChunkPos pos ) {
            return pos.x + "," + pos.z;
        }

        public static String getId( BlockPos pos ) {
            return getId( getChunkPos(pos) );
        }

        public static BlockPos getWorldPos(String id) {
            return getChunkPos(id).getWorldPosition();
        }


        public static ChunkPos getChunkPos(String id) {
            String[] parts = id.split(",");
            return new ChunkPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
        }

        public static ChunkPos getChunkPos(BlockPos pos) {
            return new ChunkPos(pos);
        }

        public static ChunkPos getChunkPos(int x, int z) {
            return new ChunkPos(x, z);
        }

        /** Check if chunk is within [-x, x] and [-z, z] **/
        public static boolean checkInBounds(ChunkAccess chunk, int x, int z) {
            return chunk.getPos().x >= -x && chunk.getPos().x <= x && chunk.getPos().z >= -z && chunk.getPos().z <= z;
        }

        public static int chunkDistSquared(ChunkPos p1, ChunkPos p2) {
            return (p1.x - p2.x) * (p1.x - p2.x) + (p1.z - p2.z) * (p1.z - p2.z);
        }

        public static float chunkDist(ChunkPos p1, ChunkPos p2) {
            return (float) Math.sqrt(chunkDistSquared(p1, p2));
        }

        //override with string Id args
        public static float chunkDist(String id1, String id2) {
            return chunkDist(getChunkPos(id1), getChunkPos(id2));
        }

        public static ChunkPos posAdd(ChunkPos p, int x, int z) {
            return new ChunkPos(p.x + x, p.z + z);
        }

        public static ChunkPos posAdd(ChunkPos p1, ChunkPos p2) {
            return new ChunkPos(p1.x + p2.x, p1.z + p2.z);
        }

        public static ChunkPos posAdd(ChunkPos p1,  int[] dir ) {
            return new ChunkPos(p1.x + dir[0], p1.z + dir[1]);
        }

        public static long getChunkPos1DMap(String id) {
            String[] parts = id.split(",");
            return getChunkPos1DMap(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
        }

        public static long getChunkPos1DMap(ChunkPos pos ) {
            return getChunkPos1DMap(pos.x, pos.z);
        }

        //override with integer arguments
        public static long getChunkPos1DMap(int x, int z) {
           return ChunkPos.asLong(x, z);
        }

        public static ChunkPos getChunkPosFrom1DMap(long chunkPos) {
            return new ChunkPos(chunkPos);
        }

        /** Rebuilds the minimum corner block position of a packed chunk position at the given height. */
        public static BlockPos getWorldPosFrom1DMap(long chunkPos, int y) {
            return new ChunkPos(chunkPos).getBlockAt(0, y, 0);
        }

        /**
         * Gets all chunk ids for all chunks around the provided chunk
         * nearbyChunks, nearChunks, localChunks, adjacentChunks
         * @param radius
         * @param center
         * @return
         */
        public static List<String> getLocalChunkIds(ChunkPos center, int radius) {
            List<String> ids = new ArrayList<>();
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    ids.add(getId(posAdd(center, x, z)));
                }
            }
            return ids;
        }

        public static List<ChunkPos> getLocalChunkPos(ChunkPos center, int radius) {
            List<ChunkPos> ids = new ArrayList<>(4*radius*radius);
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    ids.add(posAdd(center, x, z));
                }
            }
            return ids;
        }

        public static Set<ChunkPos> getLocalAreaChunks(ChunkPos center, int radius) {
            return new HashSet<>(getLocalChunkPos(center, radius));
        }

        public static Set<ChunkPos> getLocalAreaChunks(Collection<ChunkPos> centers, int radius) {
            Set<ChunkPos> area = new HashSet<>();
            for (ChunkPos center : centers) {
                area.addAll(getLocalChunkPos(center, radius));
            }
            return area;
        }

        public static List<ChunkPos> condenseAreaChunks(Set<ChunkPos> chunks, int radius) {
            List<ChunkPos> centers = new ArrayList<>();
            if (chunks == null || chunks.isEmpty()) return centers;

            List<ChunkPos> ordered = new ArrayList<>(chunks);
            ordered.sort(Comparator.<ChunkPos>comparingInt(pos -> pos.x).thenComparingInt(pos -> pos.z));

            Set<ChunkPos> validCenters = findFullAreaCenters(ordered, radius);
            Set<ChunkPos> covered = new HashSet<>();
            for (ChunkPos pos : ordered) {
                if (covered.contains(pos)) continue;
                ChunkPos center = farthestAreaCenter(pos, validCenters, radius);
                if (center == null) continue;
                centers.add(center);
                covered.addAll(getLocalChunkPos(center, radius));
            }
            return centers;
        }

        private static Set<ChunkPos> findFullAreaCenters(List<ChunkPos> ordered, int radius) {
            int span = 2 * radius + 1;
            Map<ChunkPos, Integer> rowLengths = new HashMap<>();
            Map<ChunkPos, Integer> columnLengths = new HashMap<>();
            Set<ChunkPos> centers = new HashSet<>();
            for (ChunkPos pos : ordered) {
                int row = rowLengths.getOrDefault(posAdd(pos, -1, 0), 0) + 1;
                rowLengths.put(pos, row);
                if (row < span) continue;
                int column = columnLengths.getOrDefault(posAdd(pos, 0, -1), 0) + 1;
                columnLengths.put(pos, column);
                if (column >= span) centers.add(posAdd(pos, -radius, -radius));
            }
            return centers;
        }

        private static ChunkPos farthestAreaCenter(ChunkPos pos, Set<ChunkPos> validCenters, int radius) {
            for (int x = radius; x >= -radius; x--) {
                for (int z = radius; z >= -radius; z--) {
                    ChunkPos center = posAdd(pos, x, z);
                    if (validCenters.contains(center)) return center;
                }
            }
            return null;
        }


        /*
        public static String readNBT(ChunkAccess chunk, String property) {

            return "";
        }



        //public static String writeNBT(ChunkAccess chunk, String property, String value) {
            return "";
        }
        */


        /**
         * Loads the targeted chunk, forceloading if necessary. Force loading may
         * cause a circular dependency during worldLoad, first call is getChunkNow call
         * to protect against this. If not force loading, uses a threaded approach with
         * 10ms timeout to prevent deadlocks during world load.
         * @param level
         * @param x
         * @param z
         * @return
         */
        public static LevelChunk getLevelChunk(LevelAccessor level, int x, int z, boolean forceLoad)
        {

            if( level == null ) return null;
            if( level.getChunkSource() == null ) return null;
            if( level.getChunkSource().getLoadedChunksCount() == 0 ) return null;

            if( forceLoad )
            {
                return level.getChunkSource().getChunk( x, z, true);
            }

            // Try non-blocking getChunkNow first
            LevelChunk c = level.getChunkSource().getChunkNow( x, z );
            return c;

            /*
            if( c != null )
                return c;

            // If that fails, try getChunk in a separate thread with timeout
            threadedChunkResult = null;
            Thread chunkLoader = new Thread(() -> {
                threadedChunkResult = level.getChunkSource().getChunk( x, z, false);
            });
            chunkLoader.start();

            try {
                chunkLoader.join(10); // Wait up to 10ms
                if(chunkLoader.isAlive()) {
                    chunkLoader.interrupt();
                    return null;
                }
                return threadedChunkResult;
            } catch (InterruptedException e) {
                return null;
            }

             */
        }


        public static void unforceLoadChunk(ServerLevel level, String chunkId, String ticketId) {
            ChunkPos chunkPos = getChunkPos(chunkId);
            unforceLoadChunk(level, chunkPos, ticketId);
        }

        public static boolean isChunkForceLoaded(ServerLevel level, String chunkId) {
            return isChunkForceLoaded(level, getChunkPos(chunkId) );
        }

        public static boolean isChunkForceLoaded(ServerLevel level, ChunkPos chunkPos) {
            if(!forceLoadedChunks.containsKey(level))  return false;
            LongSet loadedChunkIds = forceLoadedChunks.get(level);
            return loadedChunkIds.contains( getChunkPos1DMap( chunkPos ) );
        }


        public static final int MAX_AXIS = 30_000_000;
        public static final int MAX_CHUNK_VALUE = MAX_AXIS / 16;

        // Assumed on disk footprint of a single generated chunk. Not measured, used to
        // convert a gigabyte budget into a chunk count.
        public static final long CHUNK_DISK_SIZE_BYTES = 8192L;
        public static final long BYTES_PER_GIGABYTE = 1024L * 1024L * 1024L;
        public static final long CHUNKS_PER_GIGABYTE = BYTES_PER_GIGABYTE / CHUNK_DISK_SIZE_BYTES;

        public static long gigabytesToChunkCount(int gigabytes) {
            if (gigabytes < 1) return CHUNKS_PER_GIGABYTE;
            return (long) gigabytes * CHUNKS_PER_GIGABYTE;
        }
        private static final TicketType<String> MOD_TICKET = TicketType.create("chunk_load",
         Comparator.comparingInt( s -> s.hashCode() ) );
        private static Map<ServerLevel, LongSet> forceLoadedChunks = new WeakHashMap<>();
        private static Map<ServerLevel, LongObjectMap<String>> forceLoadedChunkTicketIds = new WeakHashMap<>();

        private static LongObjectMap<String> ticketIds(ServerLevel level) {
            return forceLoadedChunkTicketIds.computeIfAbsent(level, k -> new LongObjectHashMap<>());
        }

        public static final int TICKET_RADIUS_FULL     = 0;
        public static final int TICKET_RADIUS_FEATURES = 2;

        public static void forceLoadChunk(ServerLevel level, ChunkPos chunkPos, String ticketId) {
          forceLoadChunk(level, chunkPos, ticketId, TICKET_RADIUS_FULL);
        }

        public static void forceLoadChunk(ServerLevel level, String chunkId, String ticketId) {
            ChunkPos chunkPos = getChunkPos(chunkId);
            forceLoadChunk(level, chunkPos, ticketId);
        }

        public static void forceLoadChunk(ServerLevel level, String chunkId, String ticketId, int chunkMinStatus) {
            ChunkPos chunkPos = getChunkPos(chunkId);
            forceLoadChunk(level, chunkPos, ticketId, chunkMinStatus);
        }

        public static void forceLoadChunk(ServerLevel level, ChunkPos chunkPos, String ticketId, int chunkMinStatus)
        {
            if (Math.abs(chunkPos.x) > MAX_CHUNK_VALUE || Math.abs(chunkPos.z) > MAX_CHUNK_VALUE) {
                return;
            }

            LongSet loadedChunkIds = ChunkUtil.forceLoadedChunks.computeIfAbsent(level, k -> new LongOpenHashSet());
            LongObjectMap<String> ticketIds = ticketIds(level);
            Long chunkId = getChunkPos1DMap(chunkPos);
            if (ticketIds.get(chunkId) == null) {}
            else if (ticketIds.get(chunkId).equals(ticketId)) return;
            else {
                // Remove orphaned ticket before overwriting
                String existingId = ticketIds.get(chunkId);
                level.getChunkSource().removeRegionTicket(MOD_TICKET, chunkPos, chunkMinStatus, existingId);
            }

            level.getChunkSource().addRegionTicket(MOD_TICKET, chunkPos, chunkMinStatus, ticketId);
            loadedChunkIds.add(chunkId);
            ticketIds.put(chunkId, ticketId);

            //Log total loaded chunks in chunkSource
            int totalChunks = level.getChunkSource().getLoadedChunksCount();
            int totalForceChunks = level.getForcedChunks().size();
            LoggerBase.logDebug(null, "004003", "LOAD: Total chunkSource loaded: " + totalChunks + ", total force loaded: " + totalForceChunks);
        }


        public static void unforceLoadChunk(ServerLevel level, ChunkPos chunkPos, String ticketId) {
            unforceLoadChunk(level, chunkPos, ticketId, TICKET_RADIUS_FULL);
        }


        public static void unforceLoadChunk(ServerLevel level, ChunkPos chunkPos, String ticketId, int chunkMinStatus)
        {
            if (Math.abs(chunkPos.x) > MAX_CHUNK_VALUE || Math.abs(chunkPos.z) > MAX_CHUNK_VALUE) {
                return;
            }

            LongSet loadedChunkIds = ChunkUtil.forceLoadedChunks.computeIfAbsent(level, k -> new LongOpenHashSet());
            Long chunkId = getChunkPos1DMap(chunkPos);
            if (!loadedChunkIds.contains(chunkId)) return;

            level.getChunkSource().removeRegionTicket(MOD_TICKET, chunkPos, chunkMinStatus, ticketId);

            LongObjectMap<String> ticketIds = ticketIds(level);
            if (ticketIds.containsKey(chunkId) && !ticketIds.get(chunkId).equals(ticketId)) {
                return;
            }
            loadedChunkIds.remove(chunkId);
            ticketIds.remove(chunkId);

            int totalChunks = level.getChunkSource().getLoadedChunksCount();
            int totalForceChunks = level.getForcedChunks().size();
            LoggerBase.logDebug(null, "004004", "UNLOAD: Total chunkSource loaded: " + totalChunks + ", total force loaded: " + totalForceChunks);
        }

        public static void unforceLoadChunk(ServerLevel level, String chunkId, String ticketId, int chunkMinStatus) {
            ChunkPos chunkPos = getChunkPos(chunkId);
            unforceLoadChunk(level, chunkPos, ticketId, chunkMinStatus);
        }

        public static CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> softLoadChunk(ServerLevel level, ChunkPos chunkPos) {
            return level.getChunkSource().getChunkFuture(chunkPos.x, chunkPos.z, ChunkStatus.FULL, false);
        }

    }

    public static class EntityUtil {

        //All entities: SuggestionProviders.SUMMONABLE_ENTITIES;

        public static EntityType<?> entityNameToEntityType(String qualifiedEntityName)
        {
            String nmspc;
            String entityName = qualifiedEntityName;

            if( !qualifiedEntityName.contains(":") ) {
                nmspc = "minecraft";
            } else {
                nmspc = qualifiedEntityName.split(":")[0];
                entityName = qualifiedEntityName.split(":")[1];
            }

            return entityNameToEntityType(nmspc, entityName);
        }

        public static EntityType<?> entityNameToEntityType(String namespace, String entityName) {
            ResourceLocation key = new ResourceLocation(namespace.trim(), entityName.trim());
            return BuiltInRegistries.ENTITY_TYPE.get(key);
        }

        public static String entityTypeToCommonName(EntityType<?> entityType) {
            String name = entityType.toShortString();
            String[] split = name.split("_");
            String commonName = Character.toUpperCase(split[0].charAt(0)) + split[0].substring(1);
            for(int i = 1; i < split.length; i++) {
                if(split[i].length()>1)
                    commonName += " " + Character.toUpperCase(split[i].charAt(0)) + split[i].substring(1);
                else if(split[i].length()>0)
                    commonName += " " + split[i];
            }
            return commonName;
        }


        /**
         * Desciption: - You can do entity create in place if you want, here the argument are described
         * public T create(
         *     ServerLevel world,                 // The server-level/world where the entity should be spawned
         *     @Nullable CompoundTag customNbt,   // Optional NBT data (e.g., from a spawn egg or saved entity)
         *     @Nullable Consumer<T> postProcess, // Optional function to customize the entity after creation
         *     BlockPos position,                 // The target block position for spawning the entity
         *     MobSpawnType spawnType,            // The reason/type of spawn (e.g., NATURAL, SPAWNER, COMMAND)
         *     boolean applyOffset,               // Whether to position the entity above the block center (usually true)
         *     boolean alignToGround              // Whether to adjust the entity’s Y offset based on the terrain
         * )
         *
         */
        public static <T extends Entity> T createEntityAtPosition(EntityType<T> entityType, ServerLevel world, BlockPos pos )
        {
            return entityType.create(
                world,
                null,               // Optional NBT data (e.g., from a spawn egg or saved entity)
                null,                   // Optional function to customize the entity after creation
                pos,                 // The target block position for spawning the entity
                MobSpawnType.COMMAND,            // The reason/type of spawn (e.g., NATURAL, SPAWNER, COMMAND)
            true,               // Whether to position the entity above the block center (usually true)
            true              // Whether to adjust the entity’s Y offset based on the terrain
            );
        }

        /**
         * Takes clientLevel or ServerLevel object, returns entity with matching UUID or null
         * @param level
         * @param uuid
         * @return
         */
        public static Entity getEntity(Level level, UUID uuid) {
            if (level == null || uuid == null) return null;
            if(level instanceof ServerLevel server) {
                server.getEntity(uuid);
            }
            else if( level instanceof ClientLevel client) {
                ((ClientLevelAccessor) client).getEntityGetter().get(uuid);
            }

        return null;
        }

    }



    public static class NetworkUtil {

        private static int SENT = 0;
        private static boolean CLIENT_STARTED = false;
        private static boolean USING_DEDICATED_SERVER = false;
        private static BalmNetworking networking = Balm.getNetworking();
        private static MinecraftServer server;

        private static final Queue<Runnable> PENDING_TASKS = new LinkedBlockingQueue<>();
        private static final ThreadFactory THREAD_FACTORY = runnable -> {
            Thread thread = new Thread(runnable, "HBs-NetworkUtil");
            thread.setDaemon(true);
            return thread;
        };
        public static volatile ThreadPoolExecutor POOL;

        //** SERVER TO CLIENT

        private static <T> void sendHandler(Runnable r)
        {
            if( CLIENT_STARTED ) {
                POOL.submit(r);
            }
            else {
                PENDING_TASKS.add(r);
            }
        }

        public static <T> void serverSendToAllPlayers(T message) {
            sendHandler(() -> networking.sendToAll(server, message));
        }

        public static <T> void serverSendToPlayer(Player player, T message) {
            sendHandler(() -> networking.sendTo(player, message));
        }

        public static void init(EventRegistrar reg) {
            reg.registerOnBeforeServerStarted(NetworkUtil::onBeforeServerStart, EventPriority.Highest);
            reg.registerOnServerStarted(NetworkUtil::onServerStart);
            reg.registerOnServerStopped(NetworkUtil::onServerStop, EventPriority.Lowest);
            reg.registerOnPlayerLogin(NetworkUtil::onPlayerLoginEvent);
        }

        private static void onBeforeServerStart(ServerStartingEvent event) {
            // Discards sends submitted after shutdown so late saves on server stop do not throw
            POOL = new ThreadPoolExecutor(1, 1, 60L, java.util.concurrent.TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(), THREAD_FACTORY, new ThreadPoolExecutor.DiscardPolicy());
        }

        private static void onServerStop(ServerStoppedEvent event) {
            if( POOL != null ) POOL.shutdown();
        }

        private static void onServerStart(ServerStartedEvent event) {
            if( event.getServer().isDedicatedServer() )
            {
                USING_DEDICATED_SERVER = true;
                CLIENT_STARTED  = true;
            }
            server = GeneralConfig.getInstance().getServer();
        }


        //** CLIENT NETWORKING
        private static void onPlayerLoginEvent(PlayerLoginEvent event)
        {
            CLIENT_STARTED = true;

            Runnable task;
            while ((task = PENDING_TASKS.poll()) != null) {
                POOL.submit(task);
            }
        }

        public static synchronized <T> void clientSendToServer(T message) {
            networking.sendToServer(message);
        }

        //** BASICS

        // CompoundTag → JSON String
        public static JsonElement tagToJson(CompoundTag tag) {
            return CompoundTag.CODEC
                .encodeStart(JsonOps.INSTANCE, tag)
                .result().orElse(new JsonObject());
        }

        // String → CompoundTag
        public static CompoundTag jsonToTag(JsonElement json) {
            return CompoundTag.CODEC
                .parse(JsonOps.INSTANCE, json)
                .result()
                .orElse(new CompoundTag());
        }

        //String to json, jsonToString, convert string to json
        public static JsonElement jsonToString(String jsonString) {
            return JsonParser.parseString(jsonString);
        }


    }

    public static class FileIO {


        /**
         * - Attempts to load the HBOreClustersAndRegenConfigs.json file from the config directory
         * - Provided string may be a relative path or a full path from the root directory.
         * - First checks if a config file exists in the serverDirectory/fileName
         * - returns string that can be Parsed into a json object
         * @param userConfigFile
         * @param defaultConfigFile
         * @param defaultData
         * @return String
         */
        public static String loadJsonConfigs(File userConfigFile, File defaultConfigFile, IStringSerializable defaultData)
        {
            //Use gson to serialize the default values and write to the file
            File configFile = userConfigFile;
            final String DEFAULT_DATA = defaultData.serialize();

            if( !configFile.exists() )  //User set file
            {
                final StringBuilder warnNoUserFile = new StringBuilder();
                warnNoUserFile.append("Could not find the provided  config file at path: ");
                warnNoUserFile.append(configFile.getAbsolutePath());
                warnNoUserFile.append(". Provided file name from serverConfig/hbs_ore_clusters_and_regen-server.toml: ");
                warnNoUserFile.append(configFile.getPath());
                warnNoUserFile.append(". Attempting to load the default file at default location: ");
                warnNoUserFile.append(configFile.getAbsolutePath());
                LoggerBase.logWarning( null,"000001",  warnNoUserFile.toString() );

                configFile = defaultConfigFile;
                if( !configFile.exists() )  //default file
                {
                    final StringBuilder warnNoDefaultFile = new StringBuilder();
                    warnNoDefaultFile.append("Could not find the default  JSON config file at path: ");
                    warnNoDefaultFile.append(configFile.getAbsolutePath());
                    warnNoDefaultFile.append(". A default file will be created for future reference.");
                    LoggerBase.logWarning( null, "000002", warnNoDefaultFile.toString());

                    try {
                        configFile.createNewFile();
                    }
                    catch (Exception e)
                    {
                        final StringBuilder error = new StringBuilder();
                        error.append("Could not create the default  JSON config file at path: ");
                        error.append(configFile.getAbsolutePath());
                        error.append(" due to an unknown exception. The game will still run using default values from memory.");
                        error.append("  You can try running the game as an administrator or update the file permissions to fix this issue.");
                        LoggerBase.logError( null, "000003", error.toString());

                        return DEFAULT_DATA;
                    }

                    serializeJsonConfigs(configFile, DEFAULT_DATA);
                }

            }

            /**
             * At this point, configFile exists in some capacity, lets check
             * if its valid JSON or not by reading it in.
             */
            String json = "";
            try {
                //Read line by line into a single string
                json = Files.readString(Paths.get(configFile.getAbsolutePath()));
            } catch (IOException e) {
                final StringBuilder error = new StringBuilder();
                error.append("Could not read the  JSON config file at path: ");
                error.append(configFile.getAbsolutePath());
                error.append(" due to an unknown exception. The game will still run using default values from memory.");
                LoggerBase.logError( null, "000004", error.toString());

                return DEFAULT_DATA;
            }

            return json;

        }
        //END loadJsonOreConfigs

        /**
         * Attempts to load a json file or a default alternative, short circuits
         * if the default isnt found
         * @param userConfigFile
         * @param defaultConfigFile
         * @return
         * @throws IOException
         * @throws NoDefaultConfig
         */
        public static JsonObject loadJsonOrDefault(File userConfigFile, File defaultConfigFile) throws IOException, NoDefaultConfig
        {
            // Fail fast if default isnt found
            JsonObject defaultJson;
            try (FileReader reader = new FileReader(defaultConfigFile)) {
                defaultJson = JsonParser.parseReader(reader).getAsJsonObject();
            } catch (Exception e) {
                throw new NoDefaultConfig("Failed to load or parse default config file: " + defaultConfigFile.getAbsolutePath(), e);
            }

            // Call your loadJsonConfigs with an anonymous IStringSerializable
            String jsonString = loadJsonConfigs(
                userConfigFile,
                defaultConfigFile,
                new IStringSerializable() {
                    @Override
                    public String serialize() { return "";}
                    @Override
                    public void deserialize(String jsonString) {}
                }
            );

            // Parse the returned JSON string into a JsonObject
            JsonObject configJson = JsonParser.parseString(jsonString).getAsJsonObject();

            return loadJsonOrDefault(configJson, defaultJson);
        }

        public static JsonObject loadJsonOrDefault(JsonObject config, JsonObject defaultConfig)
        {
            // Iterate through default properties, add missing ones
            for (String key : defaultConfig.keySet()) {
                if (!config.has(key)) {
                    JsonElement defaultVal = defaultConfig.get(key);
                    config.add(key, defaultVal);
                }
            }

            // Return merged config
            return config;
        }


        public static boolean serializeJsonConfigs(File configFile, String jsonData)
        {
            try {
                Files.write(Paths.get(configFile.getAbsolutePath()), jsonData.getBytes());
            } catch (IOException e) {
                final StringBuilder error = new StringBuilder();
                error.append("Could not write JSON data to config file at path: ");
                error.append(configFile.getAbsolutePath());
                error.append(" due to an unknown exception." );
                error.append("  You can try running the game as an administrator or check the file permissions.");
                LoggerBase.logError( null, "000004", error.toString());
                return false;
            }

            return true;
        }

        private static final Gson ARRAY_GSON = new GsonBuilder().serializeNulls().create();

        public static JsonElement arrayToJson(String[] arr) {
            return ARRAY_GSON.toJsonTree(arr);
        }

        public static JsonElement arrayToJson(long[] arr) {
            return ARRAY_GSON.toJsonTree(arr);
        }
    }
    //END FILE IO
    public static class TripleInt {
        public int x;
        public int y;
        public int z;

        public TripleInt(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public TripleInt(Vec3i vec) {
            this.x = vec.getX();
            this.y = vec.getY();
            this.z = vec.getZ();
        }

        public void set(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public void set(TripleInt other) {
            this.x = other.x;
            this.y = other.y;
            this.z = other.z;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (obj == null || getClass() != obj.getClass()) return false;

            TripleInt other = (TripleInt) obj;
            return x == other.x && y == other.y && z == other.z;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(x, y, z);
        }

        public static TripleInt of(int x, int y, int z) {
            return new TripleInt(x, y, z);
        }

        //override the toString method
        @Override
        public String toString() {
            return "[" + x + ", " + y + ", " + z + "]";
        }

    }


    public static class WorldPos {
        public BlockPos blockPos;
        public TripleInt sectionIndicies;
        public int sectionIndex;
        public static final int SECTION_SZ = 16;
        public static final float SECTION_SZ_INV = 0.0625f;
        public boolean DNE = false;

        public WorldPos(BlockPos pos, ChunkAccess chunk) {
            blockPos = pos;
            setWorldPos(pos, chunk);
        }

        public WorldPos(TripleInt indices, int section, ChunkAccess chunk) {
            sectionIndicies = indices;
            sectionIndex = section;
            setWorldPos(indices, section, chunk);
        }

        /** Setters **/

        public void setWorldPos(BlockPos pos, ChunkAccess chunk)
        {
            blockPos = pos;

            //Convert worldPos to sectionIndicies
            final BlockPos chunkPos = chunk.getPos().getWorldPosition();
            final Integer Y_MIN = chunk.getMinBuildHeight();
            final Integer Y_MAX = chunk.getMaxBuildHeight();

            int x = pos.getX() - chunkPos.getX();
            int z = pos.getZ() - chunkPos.getZ();
            this.sectionIndex = (pos.getY() - Y_MIN) / SECTION_SZ;
            int y = (pos.getY() - Y_MIN) % SECTION_SZ;

            this.sectionIndicies = new TripleInt(x, y, z);

        }


        public void setWorldPos(TripleInt indices, int section, ChunkAccess chunk)
        {
            final BlockPos chunkPos = chunk.getPos().getWorldPosition();
            final Integer Y_MIN = chunk.getMinBuildHeight();
            final Integer Y_MAX = chunk.getMaxBuildHeight();

             int x = chunkPos.getX() + indices.x;
             int y = Y_MIN + (SECTION_SZ * section) + indices.y;
             int z = chunkPos.getZ() + indices.z;

             this.blockPos = new BlockPos(x, y, z);
        }

        /** Getters **/

        public BlockPos getWorldPos() {
            return blockPos;
        }

        public TripleInt getIndices() {
            return sectionIndicies;
        }

        public Integer getSectionIndex() {
            return sectionIndex;
        }

        public int getX() {
            return blockPos.getX();
        }

        public int getY() {
            return blockPos.getY();
        }

        public int getZ() {
            return blockPos.getZ();
        }

        //sectionToString
        public String sectionToString() {
            return "Indicies{" +
                "x,y,z=" + sectionIndicies +
                ", sectionIndex=" + sectionIndex +
                '}';
        }

        //worldPosToString
        public String worldPosToString() {
            return "WorldPos{" +
                "blockPos=" + blockPos +
                '}';
        }

        public static int yToSectionIndex(int y, int yMin) {
            return (y - yMin) / SECTION_SZ;
        }

        public static int sectionIndexToY(int sectionIndex, int yMin) {
            return yMin + (SECTION_SZ * sectionIndex);
        }

    }
    //END WORLD POS


    public static class Validator
    {

        public static class ConfigNumber<T extends Number & Comparable<T>>
        {
            private final String name;
            private final T min;
            private final T max;
            private T current;

            public ConfigNumber(String name, T current, T min, T max) {
                if (min.compareTo(max) > 0) {
                    throw new IllegalArgumentException("Min value cannot be greater than max value.");
                }
                if (current.compareTo(min) < 0 || current.compareTo(max) > 0) {
                    throw new IllegalArgumentException("Current value must be within the range of min and max.");
                }
                this.name = name;
                this.min = min;
                this.max = max;
                this.current = current;
            }

            public T get() {
                return current;
            }

            public void set(T value) {
                if (test(value)) {
                    this.current = value;
                } else {
                    throw new IllegalArgumentException("Value is out of range: " + value);
                }
            }

            public boolean test(T value) {
                return value.compareTo(min) >= 0 && value.compareTo(max) <= 0;
            }

            @Override
            public String toString() {
                return "ConfigNumber{" +
                    "name='" + name + '\'' +
                    ", min=" + min +
                    ", max=" + max +
                    ", current=" + current +
                    '}';
            }
        }

        public static boolean validateNumber(Number value, ConfigNumber n, String element) {
            StringBuilder error = new StringBuilder();
            error.append("Error setting ");
            error.append(n.name);
            error.append(element);
            error.append(" using default value of ");
            error.append(n.current + " instead");

            if( value.doubleValue() >= n.min.doubleValue() && value.doubleValue() <= n.max.doubleValue() )
                return true;
            else {
                LoggerBase.logWarning( null, "001002",error.toString());
                return false;
            }
        }

        private static final HashSet<String> ACCEPTED_STRING_BOOLEAN_TRUE = new HashSet<>(Arrays.asList("TRUE", "true", "yes", "1"));
        public static Boolean parseBoolean(String value) {
            return ACCEPTED_STRING_BOOLEAN_TRUE.contains(value);
        }

    }
    //END VALIDATOR



    public static class HBMath {
        // Map to track existing UUIDs for collision detection
        private static final Map<ResourceLocation, Map<Integer,Set<Long>>> existingUUIDs = new ConcurrentHashMap<>();

        /**
         * Generates a unique ID of specified length from a string for a given namespace. Should chiefly
         * be used on initial startup because collision information is not persisted.
         * @param namespace ResourceLocation where this ID should be unique
         * @param input String to convert to unique ID
         * @param digits Maximum number of digits in resulting hash
         * @return Unique long ID
         */
        public static long getUUID(ResourceLocation namespace, String input, int digits) {
            if (input == null || input.isEmpty() || digits < 1) {
                return 0;
            }

            // Initialize set for this namespace if needed
            existingUUIDs.putIfAbsent(namespace, new ConcurrentHashMap<>());
            Map<Integer, Set<Long>> ids = existingUUIDs.get(namespace);
            ids.putIfAbsent(digits, ConcurrentHashMap.newKeySet());

            long hash = Math.abs(input.hashCode());
            long maxValue = (long)Math.pow(10, digits) - 1;
            hash = hash % maxValue;
            //handle collisions
            while (ids.get(digits).contains(hash) ) {
                hash = (hash + 1) % maxValue;
            }

            ids.get(digits).add(hash);
            return hash;
        }

        public static void clearUUIDs(ResourceLocation namespace) {
            existingUUIDs.remove(namespace);
        }

        /**
         * Clamps a value between a minimum and maximum
         * @param value Value to clamp
         * @param min Minimum allowed value
         * @param max Maximum allowed value
         * @return Clamped value
         */
        public static double clamp(double value, double min, double max) {
            return Math.max(min, Math.min(max, value));
        }

        /**
         * Clamps a value between a minimum and maximum
         * @param value Value to clamp
         * @param min Minimum allowed value
         * @param max Maximum allowed value
         * @return Clamped value
         */
        public static float clamp(float value, float min, float max) {
            return Math.max(min, Math.min(max, value));
        }

        /**
         * Clamps a value between a minimum and maximum
         * @param value Value to clamp
         * @param min Minimum allowed value
         * @param max Maximum allowed value
         * @return Clamped value
         */
        public static int clamp(int value, int min, int max) {
            return Math.max(min, Math.min(max, value));
        }

        /**
         * Gets a Block from a ResourceLocation
         * @param location ResourceLocation to look up
         * @return Block if found, null if not found or location is null
         */
        public static Block getBlockFromResourceLocation(ResourceLocation location) {
            if (location == null) {
                return null;
            }
            return Balm.getRegistries().getBlock(location);
        }

        /**
         * Mixes the world seed with a passed seed to get a unique Random
         *  ALG: worldSeed ^ seed
         * @param seed
         * @return
         */
        public static Random seededRandom(long seed) {
            long worldSeed = GeneralConfig.getInstance().getWorldSeed();
            if( worldSeed > -2 && worldSeed < 2 ) {
                worldSeed = (new Random(worldSeed)).nextLong(-1000000, 1000000);
            }
            return new Random(worldSeed ^ seed);
        }

    }

    /**
    * Class: Fast3DArray
    * Description: A 3D array that is optimized for fast access by avoiding NEW calls
     */
    public static class Fast3DArray {

        private int[] X;
        private int[] Y;
        private int[] Z;

        public int size;
        public final int MAX_SIZE;

        public Fast3DArray(int size) {
            this.size = 0;
            this.MAX_SIZE = size;
            X = new int[size];
            Y = new int[size];
            Z = new int[size];
        }
        //Write an add method for blockState and Block
        public void add(BlockPos pos) {
            this.add(pos.getX(), pos.getY(), pos.getZ());
        }

        public void add(int x, int y, int z)
        {
            if( size >= MAX_SIZE)
                return;

            X[size] = x;
            Y[size] = y;
            Z[size] = z;
            size++;
        }

        public void addAll(Fast3DArray other)
        {
            for( int i = 0; i < other.size; i++)
            {
                add(other.X[i], other.Y[i], other.Z[i]);
            }
        }


        /**
         * Returns a new 3D array of all
         * @param index
         * @return null if index is out of bounds
         */
        public int[][] get(int index) {

            if( index >= MAX_SIZE || index < 0)
                return null;
            return new int[][] { { X[index], Y[index], Z[index] } };
        }

        public int getX(int index) {
            return X[index];
        }

        public int getY(int index) {
            return Y[index];
        }

        public int getZ(int index) {
            return Z[index];
        }

        //implement forreach that takes 3 ints
        public TripleInt[] toArray() {
            TripleInt[] arr = new TripleInt[size];
            for( int i = 0; i < size; i++) {
                arr[i] = new TripleInt(X[i], Y[i], Z[i]);
            }
            return arr;
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder("Count: " + size + " ");
            String delimiter = "";
            for( int i = 0; i < size; i++)
            {
                sb.append(delimiter);
                sb.append("[" + X[i] + ", " + Y[i] + ", " + Z[i] + "]");
                delimiter = ", ";
            }
            return sb.toString();
        }
    }
}
