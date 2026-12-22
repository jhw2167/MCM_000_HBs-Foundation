package com.holybuckets.foundation.networking;

import com.holybuckets.foundation.LoggerBase;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;

import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;

public class Handlers {

    public static String CLASS_ID = "014";

    private static int RECEIVED = 0;
    private static final ThreadFactory THREAD_FACTORY = runnable -> {
        Thread thread = new Thread(runnable, "HBs-NetworkHandler");
        thread.setDaemon(true);
        return thread;
    };
    private static ThreadPoolExecutor POOL = new ThreadPoolExecutor(2, 2, 60L, java.util.concurrent.TimeUnit.SECONDS, new java.util.concurrent.LinkedBlockingQueue<Runnable>(), THREAD_FACTORY);

    public static void init() {
        //Initializing class
    }

    public static void handleClientInput(Player p, ClientInputMessage m) {
        RECEIVED++;
        POOL.submit(() -> ClientInputMessageHandler.handle(p, m));
    }

    public static void handleBlockStateUpdates(Player p, BlockStateUpdatesMessage m) {
        RECEIVED++;
        POOL.submit(() -> BlockStateUpdatesMessageHandler.handle(p, m));
    }

    public static void handleSimpleString(Player p, SimpleStringMessage.SimpleStringClientMessage m) {
        RECEIVED++;
        POOL.submit(() -> SimpleStringMessage.SimpleStringMessageHandler.handle(p, m));
    }

    public static void handleSimpleString(Player p, SimpleStringMessage.SimpleStringServerMessage m) {
        RECEIVED++;
        POOL.submit(() -> SimpleStringMessage.SimpleStringMessageHandler.handle(p, m));
    }

    public static void handleStructureInfo(Player p, StructureInfoMessage m) {
        RECEIVED++;
        POOL.submit(() -> StructureInfoMessage.StructureInfoMessageHandler.handle(p, m));
    }
}
