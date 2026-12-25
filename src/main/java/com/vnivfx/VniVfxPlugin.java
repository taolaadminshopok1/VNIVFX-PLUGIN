package com.vnivfx;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.UserDisconnectEvent;
import com.vnivfx.api.TriggerSource;
import com.vnivfx.api.VnivfxAPI;
import com.vnivfx.api.VnivfxPlayEvent;
import com.vnivfx.command.VnivfxCommand;
import com.vnivfx.config.MessageService;
import com.vnivfx.config.VfxConfig;
import com.vnivfx.diagnostics.DoctorReport;
import com.vnivfx.engine.AdaptiveLodController;
import com.vnivfx.engine.EffectCategory;
import com.vnivfx.engine.PresetId;
import com.vnivfx.engine.SpatialAudioEngine;
import com.vnivfx.engine.TerrainSurfaceSampler;
import com.vnivfx.engine.VfxEngine;
import com.vnivfx.engine.VfxSession;
import com.vnivfx.gui.VfxMenuService;
import com.vnivfx.hook.ClientCompatHook;
import com.vnivfx.hook.PlaceholderApiHook;
import com.vnivfx.listener.PlayerVfxListener;
import com.vnivfx.packet.PacketDisplayManager;
import com.vnivfx.packet.PacketEventsDisplayBridge;
import com.vnivfx.packet.PacketEventsLifecycleGuard;
import com.vnivfx.packet.SyntheticEntityIdPool;
import com.vnivfx.packet.ViewerFilter;
import com.vnivfx.preset.PresetRegistry;
import com.vnivfx.storage.PlayerVfxProfile;
import com.vnivfx.storage.SqliteProfileRepository;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * VNIVFX — Commercial-grade zero-GC 100% Packet-Based 3D Display & Particle VFX Engine for Paper/Purpur 1.21.x.
 * Strictly guards external PacketEvents lifecycle and never blocks the server main thread on I/O.
 */
public final class VniVfxPlugin extends JavaPlugin implements VnivfxAPI.Provider {

    private final VfxConfig vfxConfig = new VfxConfig();
    private final MessageService messageService = new MessageService();
    private final ClientCompatHook clientCompatHook = new ClientCompatHook();
    private final Map<UUID, Long> previewCooldowns = new ConcurrentHashMap<>();

    private PacketEventsLifecycleGuard lifecycleGuard;
    private SqliteProfileRepository repository;
    private VfxEngine engine;
    private VfxMenuService menuService;
    private DoctorReport doctorReport;
    private PlaceholderApiHook papiHook;
    private BukkitTask engineTickTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        vfxConfig.reloadFrom(getConfig());
        messageService.reload(this, vfxConfig.language());

        // 1. Guard external PacketEvents lifecycle — NEVER setAPI/load/init/terminate
        this.lifecycleGuard = new PacketEventsLifecycleGuard();
        if (!lifecycleGuard.isReady()) {
            getLogger().severe("PacketEvents is not installed or not initialized! Disabling VNIVFX.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        // 2. Open async SQLite WAL storage
        Path dbPath = getDataFolder().toPath().resolve("vnivfx.db");
        this.repository = new SqliteProfileRepository(dbPath, getLogger());
        try {
            repository.open();
        } catch (SQLException ex) {
            getLogger().log(Level.SEVERE, "Failed to open SQLite WAL database at " + dbPath + "; continuing with memory cache.", ex);
        }

        // 3. Soft-depend detection (Floodgate / ViaVersion)
        clientCompatHook.detect();

        // 4. Construct Pure-Packet 3D Display Engine
        PresetRegistry presetRegistry = new PresetRegistry();
        SyntheticEntityIdPool idPool = new SyntheticEntityIdPool();
        PacketEventsDisplayBridge packetBridge = new PacketEventsDisplayBridge(lifecycleGuard);
        ViewerFilter viewerFilter = new ViewerFilter(vfxConfig.viewDistance());
        PacketDisplayManager displayManager = new PacketDisplayManager(
                idPool,
                packetBridge,
                viewerFilter,
                vfxConfig.globalDisplayCap()
        );
        AdaptiveLodController lodController = new AdaptiveLodController(
                this::readServerMspt,
                vfxConfig.lodStepDownMspt(),
                vfxConfig.lodPauseAuraMspt()
        );
        SpatialAudioEngine audioEngine = new SpatialAudioEngine();
        audioEngine.setEnabled(vfxConfig.soundEnabled());
        audioEngine.setMasterVolume(vfxConfig.soundMasterVolume());
        TerrainSurfaceSampler terrainSampler = new TerrainSurfaceSampler();

        this.engine = new VfxEngine(
                presetRegistry,
                displayManager,
                lodController,
                audioEngine,
                terrainSampler,
                repository::isVfxEnabledCached,
                clientCompatHook::isBedrockPlayer
        );
        engine.setMaxOneShotSessions(vfxConfig.maxOneShotSessions());

        // 5. Register lightweight PacketEvents disconnect listener (zero Bukkit calls on Netty thread!)
        PacketListenerAbstract disconnectListener = new PacketListenerAbstract(PacketListenerPriority.MONITOR) {
            @Override
            public void onUserDisconnect(UserDisconnectEvent event) {
                UUID userUuid = event.getUser() != null ? event.getUser().getUUID() : null;
                if (userUuid != null) {
                    // Purge viewer set only without sending packets or touching Bukkit World/Entity
                    displayManager.purgeViewer(userUuid, false);
                }
            }
        };
        if (!lifecycleGuard.attach(disconnectListener)) {
            getLogger().severe("PacketEvents became unavailable while attaching listener. Disabling VNIVFX.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        // 6. Start 20 TPS main-thread tick loop
        engine.start();
        this.engineTickTask = Bukkit.getScheduler().runTaskTimer(this, engine::tick, 1L, 1L);

        // 7. Register GUI, gameplay listeners, and commands
        this.menuService = new VfxMenuService(this);
        Bukkit.getPluginManager().registerEvents(menuService, this);
        Bukkit.getPluginManager().registerEvents(new PlayerVfxListener(this), this);

        VnivfxCommand commandHandler = new VnivfxCommand(this);
        PluginCommand cmd = getCommand("vnivfx");
        if (cmd != null) {
            cmd.setExecutor(commandHandler);
            cmd.setTabCompleter(commandHandler);
        }

        // 8. Register PlaceholderAPI expansion if installed
        this.doctorReport = new DoctorReport(
                getPluginMeta().getVersion(),
                lifecycleGuard,
                engine,
                repository,
                clientCompatHook
        );
        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            try {
                this.papiHook = new PlaceholderApiHook(getPluginMeta().getVersion(), repository, engine);
                this.papiHook.register();
                doctorReport.setPapiHooked(true);
            } catch (Throwable ex) {
                getLogger().log(Level.WARNING, "Failed to register PlaceholderAPI expansion", ex);
            }
        }

        // 9. Warm profiles for any online players (e.g. hot-reload) and bind public API
        for (Player online : Bukkit.getOnlinePlayers()) {
            UUID id = online.getUniqueId();
            repository.loadAsync(id).thenAccept(profile -> Bukkit.getScheduler().runTask(this, () -> {
                if (online.isOnline()) {
                    syncPlayerContinuous(online, profile);
                }
            }));
        }
        VnivfxAPI.bind(this);

        // 10. Single-block startup diagnostic report
        getLogger().info(doctorReport.formatConsoleStartupBlock());
    }

    @Override
    public void onDisable() {
        VnivfxAPI.unbind();
        if (engineTickTask != null) {
            engineTickTask.cancel();
            engineTickTask = null;
        }
        if (papiHook != null) {
            try {
                papiHook.unregister();
            } catch (Throwable ignored) {
            }
            papiHook = null;
        }
        if (lifecycleGuard != null) {
            lifecycleGuard.detach(() -> {
                if (engine != null) {
                    engine.shutdown();
                }
            });
        } else if (engine != null) {
            engine.shutdown();
        }
        if (repository != null) {
            repository.flushAndClose();
        }
        previewCooldowns.clear();
    }

    public VfxConfig vfxConfig() {
        return vfxConfig;
    }

    public MessageService messages() {
        return messageService;
    }

    public SqliteProfileRepository repository() {
        return repository;
    }

    public VfxEngine engine() {
        return engine;
    }

    public VfxMenuService menuService() {
        return menuService;
    }

    public DoctorReport doctorReport() {
        return doctorReport;
    }

    public void reloadPluginConfig() {
        reloadConfig();
        vfxConfig.reloadFrom(getConfig());
        messageService.reload(this, vfxConfig.language());
        if (engine != null) {
            engine.displayManager().setGlobalDisplayCap(vfxConfig.globalDisplayCap());
            engine.displayManager().viewerFilter().setMaxViewDistance(vfxConfig.viewDistance());
            engine.setMaxOneShotSessions(vfxConfig.maxOneShotSessions());
            engine.lodController().configure(vfxConfig.lodStepDownMspt(), vfxConfig.lodPauseAuraMspt());
            engine.audioEngine().setEnabled(vfxConfig.soundEnabled());
            engine.audioEngine().setMasterVolume(vfxConfig.soundMasterVolume());
            for (Player p : Bukkit.getOnlinePlayers()) {
                syncPlayerContinuous(p, repository.getCached(p.getUniqueId()));
            }
        }
    }

    public boolean hasPresetPermission(Player player, PresetId preset) {
        if (player == null || preset == null) {
            return false;
        }
        return player.hasPermission("vnivfx.admin")
                || player.hasPermission("vnivfx.preset.*")
                || player.hasPermission(preset.permission());
    }

    public void equipPreset(Player player, EffectCategory category, PresetId preset) {
        if (!preset.fitsCategory(category)) {
            messageService.send(player, "errors.wrong-category", Map.of(
                    "preset", preset.displayName(),
                    "category", messageService.raw("categories." + category.key())
            ));
            return;
        }
        if (!hasPresetPermission(player, preset)) {
            messageService.send(player, "errors.preset-locked", Map.of(
                    "preset", preset.displayName(),
                    "perm", preset.permission()
            ));
            return;
        }
        repository.setEquippedAsync(player.getUniqueId(), category, preset);
        PlayerVfxProfile updated = repository.getCached(player.getUniqueId());
        syncPlayerContinuous(player, updated);
        messageService.send(player, "vfx.equipped", Map.of(
                "category", messageService.raw("categories." + category.key()),
                "preset", preset.displayName()
        ));
    }

    public void clearCategory(Player player, EffectCategory category) {
        if (category == null) {
            repository.updateAndSaveAsync(player.getUniqueId(), PlayerVfxProfile::withClearedAll);
            syncPlayerContinuous(player, repository.getCached(player.getUniqueId()));
            messageService.send(player, "vfx.cleared-all");
            return;
        }
        repository.setEquippedAsync(player.getUniqueId(), category, null);
        syncPlayerContinuous(player, repository.getCached(player.getUniqueId()));
        messageService.send(player, "vfx.cleared-category", Map.of(
                "category", messageService.raw("categories." + category.key())
        ));
    }

    public void toggleVisibility(Player player) {
        PlayerVfxProfile current = repository.getCached(player.getUniqueId());
        boolean next = !current.vfxEnabled();
        repository.setVfxEnabledAsync(player.getUniqueId(), next);
        engine.handleViewerToggleChanged(player.getUniqueId(), next);
        messageService.send(player, next ? "vfx.toggle-on" : "vfx.toggle-off");
    }

    public void triggerPrivatePreview(Player player, PresetId preset) {
        if (!player.hasPermission("vnivfx.preview") && !player.hasPermission("vnivfx.admin")) {
            messageService.send(player, "errors.no-permission");
            return;
        }
        long now = System.currentTimeMillis();
        long cdMs = vfxConfig.previewCooldownSeconds() * 1000L;
        if (cdMs > 0 && !player.hasPermission("vnivfx.admin")) {
            Long last = previewCooldowns.get(player.getUniqueId());
            if (last != null && (now - last) < cdMs) {
                long remaining = Math.max(1L, (cdMs - (now - last) + 999L) / 1000L);
                messageService.send(player, "errors.preview-cooldown", Map.of("seconds", String.valueOf(remaining)));
                return;
            }
        }
        Location target = computePreviewLocation(player, vfxConfig.previewDistance());
        VnivfxPlayEvent event = new VnivfxPlayEvent(
                preset,
                preset.primaryCategory(),
                target,
                player,
                player,
                TriggerSource.PREVIEW
        );
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }
        VfxSession session = engine.playPrivatePreview(player, preset, vfxConfig.previewDistance());
        if (session == null) {
            messageService.send(player, "errors.play-cap");
            return;
        }
        previewCooldowns.put(player.getUniqueId(), now);
        messageService.send(player, "vfx.preview-start", Map.of("preset", preset.displayName()));
    }

    private void syncPlayerContinuous(Player player, PlayerVfxProfile profile) {
        if (engine == null || player == null || !player.isOnline() || profile == null) {
            return;
        }
        PresetId aura = (vfxConfig.isCategoryEnabled(EffectCategory.AURA)
                && profile.auraPreset() != null
                && hasPresetPermission(player, profile.auraPreset()))
                ? profile.auraPreset() : null;
        PresetId trail = (vfxConfig.isCategoryEnabled(EffectCategory.TRAIL)
                && profile.trailPreset() != null
                && hasPresetPermission(player, profile.trailPreset()))
                ? profile.trailPreset() : null;
        engine.syncPlayerContinuousEffects(player, aura, trail);
    }

    private static Location computePreviewLocation(Player player, double distance) {
        Location eye = player.getEyeLocation();
        double yawRad = Math.toRadians(eye.getYaw());
        double fx = -Math.sin(yawRad);
        double fz = Math.cos(yawRad);
        Location target = player.getLocation().clone().add(fx * distance, 0.0, fz * distance);
        target.setYaw(eye.getYaw() + 180.0f);
        target.setPitch(0.0f);
        return target;
    }

    private double readServerMspt() {
        try {
            return Bukkit.getAverageTickTime();
        } catch (Throwable ignored) {
            return 20.0;
        }
    }

    // ---- VnivfxAPI.Provider Implementation ----

    @Override
    public VfxSession playCinematic(
            PresetId presetId,
            EffectCategory category,
            Location location,
            Player sourcePlayer,
            Player privateViewer,
            TriggerSource triggerSource
    ) {
        if (engine == null || presetId == null || location == null || location.getWorld() == null) {
            return null;
        }
        EffectCategory resolvedCategory = category != null ? category : presetId.primaryCategory();
        VnivfxPlayEvent event = new VnivfxPlayEvent(
                presetId,
                resolvedCategory,
                location,
                sourcePlayer,
                privateViewer,
                triggerSource
        );
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return null;
        }
        return engine.playAt(
                presetId,
                resolvedCategory,
                location,
                sourcePlayer != null ? sourcePlayer.getUniqueId() : null,
                privateViewer != null ? privateViewer.getUniqueId() : null,
                triggerSource == TriggerSource.PREVIEW
        );
    }

    @Override
    public PresetId getEquipped(UUID playerId, EffectCategory category) {
        PlayerVfxProfile p = repository.getCached(playerId);
        return p != null ? p.equipped(category) : null;
    }

    @Override
    public boolean setEquipped(UUID playerId, EffectCategory category, PresetId presetId) {
        if (presetId != null && !presetId.fitsCategory(category)) {
            return false;
        }
        repository.setEquippedAsync(playerId, category, presetId);
        Player online = Bukkit.getPlayer(playerId);
        if (online != null && online.isOnline()) {
            syncPlayerContinuous(online, repository.getCached(playerId));
        }
        return true;
    }

    @Override
    public boolean isEnabled(UUID playerId) {
        return repository.isVfxEnabledCached(playerId);
    }

    @Override
    public void setEnabled(UUID playerId, boolean enabled) {
        repository.setVfxEnabledAsync(playerId, enabled);
        if (engine != null) {
            engine.handleViewerToggleChanged(playerId, enabled);
        }
    }

    @Override
    public int getActiveDisplayCount() {
        return engine != null ? engine.displayManager().activeDisplayCount() : 0;
    }

    @Override
    public AdaptiveLodController.LodTier getLodTier() {
        return engine != null ? engine.lodController().currentTier() : AdaptiveLodController.LodTier.FULL;
    }

    @Override
    public PresetRegistry getPresetRegistry() {
        return engine != null ? engine.presetRegistry() : null;
    }
}
