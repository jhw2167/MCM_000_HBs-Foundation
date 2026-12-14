package com.holybuckets.foundation.core;

import com.holybuckets.foundation.enchantment.ModEnchantments;
import com.holybuckets.foundation.event.EventRegistrar;
import com.holybuckets.foundation.event.custom.ServerTickEvent;
import com.holybuckets.foundation.event.custom.TickType;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class HealingCloud {

    public static final float RADIUS = 2.0f;
    private static final int MIN_DURATION_SECONDS = 5;
    private static final float HEAL_PER_SECOND = 1.0f;
    private static final int TICKS_PER_HEAL = 50;
    private static final int DUST_INTERVAL_TICKS = 3;
    private static final int SMOKE_INTERVAL_TICKS = 8;
    private static final double FACE_OFFSET = 0.5;
    private static final DustParticleOptions PINK_MIST = new DustParticleOptions(new Vector3f(1.0f, 0.55f, 0.78f), 1.6f);

    private static final List<HealingCloud> MISTS = new ArrayList<>();

    private final ServerLevel level;
    private final Vec3 center;
    private final int potency;
    private final Map<UUID, Float> healed = new HashMap<>();
    private int ticksRemaining;
    private int age = 0;

    private HealingCloud(ServerLevel level, Vec3 center, int potency) {
        this.level = level;
        this.center = center;
        this.potency = potency;
        this.ticksRemaining = Math.max(MIN_DURATION_SECONDS, potency) * TICKS_PER_HEAL;
    }

    public static void init(EventRegistrar registrar) {
        registrar.registerOnServerTick(TickType.ON_SINGLE_TICK, HealingCloud::onServerTick);
        registrar.registerOnServerStopped(event -> MISTS.clear());
    }

    public static void spawn(Level level, Vec3 at, ItemStack powder) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        MISTS.add(new HealingCloud(serverLevel, at, getPotency(powder)));
        playBurst(serverLevel, at);
    }

    public static int getPotency(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;
        return EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.POTENCY.get(), stack);
    }

    public static Vec3 offsetFromFace(Vec3 at, Direction face) {
        return at.add(face.getStepX() * FACE_OFFSET, face.getStepY() * FACE_OFFSET, face.getStepZ() * FACE_OFFSET);
    }

    private static void onServerTick(ServerTickEvent event) {
        Iterator<HealingCloud> it = MISTS.iterator();
        while (it.hasNext()) {
            if (!it.next().tick()) it.remove();
        }
    }

    private boolean tick() {
        if (ticksRemaining-- <= 0) return false;
        if (age % DUST_INTERVAL_TICKS == 0) sendMist();
        if (age % SMOKE_INTERVAL_TICKS == 0) sendSmoke();
        if (age % TICKS_PER_HEAL == 0) healPlayers();
        age++;
        return true;
    }

    private void healPlayers() {
        if (potency <= 0) return;
        AABB area = new AABB(center, center).inflate(RADIUS);
        for (Player player : level.getEntitiesOfClass(Player.class, area, this::isInside)) {
            float done = healed.getOrDefault(player.getUUID(), 0f);
            if (done >= potency || !player.isHurt()) continue;
            float amount = Math.min(HEAL_PER_SECOND, potency - done);
            player.heal(amount);
            healed.put(player.getUUID(), done + amount);
        }
    }

    private boolean isInside(Player player) {
        if (!player.isAlive() || player.isSpectator()) return false;
        double dx = player.getX() - center.x;
        double dz = player.getZ() - center.z;
        return dx * dx + dz * dz <= RADIUS * RADIUS;
    }

    private void sendMist() {
        level.sendParticles(PINK_MIST, center.x, center.y + 0.2, center.z, 5, RADIUS * 0.55, 0.35, RADIUS * 0.55, 0.0);
    }

    private void sendSmoke() {
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, center.x, center.y, center.z, 1, RADIUS * 0.4, 0.1, RADIUS * 0.4, 0.004);
    }

    private static void playBurst(ServerLevel level, Vec3 at) {
        float pitch = 1.1f + (level.random.nextFloat() - level.random.nextFloat()) * 0.15f;
        level.playSound(null, at.x, at.y, at.z, SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.PLAYERS, 0.8f, pitch);
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 3, 0.3, 0.2, 0.3, 0.0);
        level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 10, 0.4, 0.2, 0.4, 0.02);
    }

}
