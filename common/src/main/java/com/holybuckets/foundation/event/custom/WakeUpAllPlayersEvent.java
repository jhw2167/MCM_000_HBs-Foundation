package com.holybuckets.foundation.event.custom;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collections;
import java.util.Set;

public class WakeUpAllPlayersEvent {
    private final ServerLevel level;
    private final int totalSleeps;
    private final Set<ServerPlayer> sleepingPlayers;

    public WakeUpAllPlayersEvent(ServerLevel level, int totalSleeps, Set<ServerPlayer> sleepingPlayers) {
        this.level = level;
        this.totalSleeps = totalSleeps;
        this.sleepingPlayers = Collections.unmodifiableSet(sleepingPlayers);
    }

    public ServerLevel getLevel() {
        return level;
    }

    public int getTotalSleeps() {
        return totalSleeps;
    }

    public Set<ServerPlayer> getSleepingPlayers() {
        return sleepingPlayers;
    }

    public long getDimensionTicks() {
        return level.getGameTime();
    }
}
