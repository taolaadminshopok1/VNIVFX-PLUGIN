package com.vnivfx.listener;

import com.vnivfx.VniVfxPlugin;
import com.vnivfx.api.TriggerSource;
import com.vnivfx.engine.EffectCategory;
import com.vnivfx.engine.PresetId;
import com.vnivfx.storage.PlayerVfxProfile;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Main Bukkit gameplay listener handling async profile warm-up on join, join cinematics,
 * kill effects on PvP (and optional mob kills), world changes, and disconnect cleanup.
 */
public final class PlayerVfxListener implements Listener {

    private final VniVfxPlugin plugin;
    private final Map<UUID, Long> joinCooldowns = new ConcurrentHashMap<>();

    public PlayerVfxListener(VniVfxPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();

        plugin.repository().loadAsync(playerId).thenAccept(profile -> {
            if (!plugin.isEnabled()) {
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                applyEquippedContinuous(player, profile);
                maybePlayJoinCinematic(player, profile);
            });
        });
    }

    private void applyEquippedContinuous(Player player, PlayerVfxProfile profile) {
        PresetId aura = plugin.vfxConfig().isCategoryEnabled(EffectCategory.AURA)
                && profile.auraPreset() != null
                && plugin.hasPresetPermission(player, profile.auraPreset())
                ? profile.auraPreset() : null;
        PresetId trail = plugin.vfxConfig().isCategoryEnabled(EffectCategory.TRAIL)
                && profile.trailPreset() != null
                && plugin.hasPresetPermission(player, profile.trailPreset())
                ? profile.trailPreset() : null;
        plugin.engine().syncPlayerContinuousEffects(player, aura, trail);
    }

    private void maybePlayJoinCinematic(Player player, PlayerVfxProfile profile) {
        if (!plugin.vfxConfig().isCategoryEnabled(EffectCategory.JOIN)) {
            return;
        }
        PresetId joinPreset = profile.joinPreset();
        if (joinPreset == null || !plugin.hasPresetPermission(player, joinPreset)) {
            return;
        }
        long now = System.currentTimeMillis();
        long cooldownMs = plugin.vfxConfig().joinCooldownSeconds() * 1000L;
        Long last = joinCooldowns.get(player.getUniqueId());
        if (last != null && (now - last) < cooldownMs) {
            return;
        }
        joinCooldowns.put(player.getUniqueId(), now);
        plugin.playCinematic(
                joinPreset,
                EffectCategory.JOIN,
                player.getLocation(),
                player,
                null,
                TriggerSource.JOIN
        );
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        plugin.engine().handlePlayerQuit(id);
        plugin.repository().flushAndEvictAsync(id);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        plugin.engine().handlePlayerWorldChange(player);
        PlayerVfxProfile profile = plugin.repository().getCached(player.getUniqueId());
        if (profile != null) {
            applyEquippedContinuous(player, profile);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!plugin.vfxConfig().isCategoryEnabled(EffectCategory.KILL)) {
            return;
        }
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }
        triggerKillEffect(killer, victim);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        if (!plugin.vfxConfig().isCategoryEnabled(EffectCategory.KILL)
                || !plugin.vfxConfig().killTriggerOnMobs()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (victim instanceof Player) {
            return; // handled by onPlayerDeath
        }
        Player killer = victim.getKiller();
        if (killer == null) {
            return;
        }
        triggerKillEffect(killer, victim);
    }

    private void triggerKillEffect(Player killer, LivingEntity victim) {
        PlayerVfxProfile profile = plugin.repository().getCached(killer.getUniqueId());
        if (profile == null) {
            return;
        }
        PresetId killPreset = profile.killPreset();
        if (killPreset == null || !plugin.hasPresetPermission(killer, killPreset)) {
            return;
        }
        plugin.playCinematic(
                killPreset,
                EffectCategory.KILL,
                victim.getLocation(),
                killer,
                null,
                TriggerSource.KILL
        );
    }
}
