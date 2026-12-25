package com.vnivfx.engine;

import com.vnivfx.math.DisplayTransform;
import com.vnivfx.packet.PacketDisplayHandle;
import com.vnivfx.packet.PacketDisplayManager;
import com.vnivfx.packet.ViewerSnapshot;
import com.vnivfx.preset.PresetRegistry;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * 20 TPS Pure-Packet 3D Display & Particle VFX Engine coordinator.
 * Runs strictly on the server main thread, tracks player movement/yaw/velocity deltas without
 * PlayerMoveEvent churn, enforces Adaptive MSPT LOD, and cleanly manages one-shot cinematics,
 * private previews, and continuous auras/trails.
 */
public final class VfxEngine {

    private static final class MotionTracker {
        String worldName;
        double lastX;
        double lastY;
        double lastZ;
        float vx;
        float vy;
        float vz;
        float horizontalSpeed;
        double cachedGroundY;
        int groundSampleTick;
    }

    private final PresetRegistry presetRegistry;
    private final PacketDisplayManager displayManager;
    private final AdaptiveLodController lodController;
    private final SpatialAudioEngine audioEngine;
    private final TerrainSurfaceSampler terrainSampler;
    private final Predicate<UUID> viewerEnabledPredicate;
    private final Predicate<UUID> bedrockClientPredicate;

    private final List<VfxSession> oneShotSessions = new ArrayList<>();
    private final Map<UUID, VfxSession> activePreviews = new ConcurrentHashMap<>();
    private final Map<UUID, VfxSession> activeAuras = new ConcurrentHashMap<>();
    private final Map<UUID, VfxSession> activeTrails = new ConcurrentHashMap<>();
    private final Map<UUID, MotionTracker> motionTrackers = new ConcurrentHashMap<>();

    // Reusable main-thread tick scratch containers
    private final List<ViewerSnapshot> viewerSnapshots = new ArrayList<>(64);
    private final List<UUID> audioViewers = new ArrayList<>(32);

    private volatile int maxOneShotSessions = 96;
    private volatile boolean running;
    private int tickCounter;

    public VfxEngine(
            PresetRegistry presetRegistry,
            PacketDisplayManager displayManager,
            AdaptiveLodController lodController,
            SpatialAudioEngine audioEngine,
            TerrainSurfaceSampler terrainSampler,
            Predicate<UUID> viewerEnabledPredicate,
            Predicate<UUID> bedrockClientPredicate
    ) {
        this.presetRegistry = Objects.requireNonNull(presetRegistry, "presetRegistry");
        this.displayManager = Objects.requireNonNull(displayManager, "displayManager");
        this.lodController = Objects.requireNonNull(lodController, "lodController");
        this.audioEngine = Objects.requireNonNull(audioEngine, "audioEngine");
        this.terrainSampler = Objects.requireNonNull(terrainSampler, "terrainSampler");
        this.viewerEnabledPredicate = Objects.requireNonNull(viewerEnabledPredicate, "viewerEnabledPredicate");
        this.bedrockClientPredicate = Objects.requireNonNull(bedrockClientPredicate, "bedrockClientPredicate");
    }

    public void setMaxOneShotSessions(int max) {
        this.maxOneShotSessions = Math.max(8, max);
    }

    public void start() {
        this.running = true;
    }

    public boolean isRunning() {
        return running;
    }

    public PresetRegistry presetRegistry() {
        return presetRegistry;
    }

    public PacketDisplayManager displayManager() {
        return displayManager;
    }

    public AdaptiveLodController lodController() {
        return lodController;
    }

    public SpatialAudioEngine audioEngine() {
        return audioEngine;
    }

    public int activeOneShotCount() {
        return oneShotSessions.size();
    }

    public int activeAuraCount() {
        return activeAuras.size();
    }

    public int activeTrailCount() {
        return activeTrails.size();
    }

    public int totalActiveSessionCount() {
        return oneShotSessions.size() + activeAuras.size() + activeTrails.size();
    }

    /**
     * Plays a one-shot public (or private if privateViewer != null) preset at a world Location.
     * Must be called on the main thread.
     */
    public VfxSession playAt(
            PresetId presetId,
            EffectCategory category,
            Location location,
            UUID ownerPlayerId,
            UUID privateViewer,
            boolean preview
    ) {
        if (!running || presetId == null || location == null || location.getWorld() == null) {
            return null;
        }
        if (!preview && oneShotSessions.size() >= maxOneShotSessions) {
            return null;
        }
        World world = location.getWorld();
        double groundY = terrainSampler.sampleSurfaceY(world, location.getX(), location.getY(), location.getZ());
        PresetChoreographer choreographer = presetRegistry.newInstance(presetId);

        if (preview && privateViewer != null) {
            VfxSession prior = activePreviews.remove(privateViewer);
            if (prior != null) {
                prior.close(displayManager);
                oneShotSessions.remove(prior);
            }
        }

        VfxSession session = new VfxSession(
                choreographer,
                category != null ? category : presetId.primaryCategory(),
                ownerPlayerId,
                privateViewer,
                false,
                preview,
                choreographer.durationTicks(),
                world.getName(),
                location.getX(),
                location.getY(),
                location.getZ(),
                groundY,
                location.getYaw(),
                location.getPitch()
        );
        oneShotSessions.add(session);
        if (preview && privateViewer != null) {
            activePreviews.put(privateViewer, session);
        }
        return session;
    }

    /**
     * Spawns a strict private 3D preview positioned previewDistance blocks in front of the player,
     * visible ONLY to that player.
     */
    public VfxSession playPrivatePreview(Player viewer, PresetId presetId, double previewDistance) {
        if (!running || viewer == null || !viewer.isOnline() || presetId == null) {
            return null;
        }
        Location eye = viewer.getEyeLocation();
        double dist = Math.max(1.5, Math.min(8.0, previewDistance));
        double yawRad = Math.toRadians(eye.getYaw());
        double fx = -Math.sin(yawRad);
        double fz = Math.cos(yawRad);
        Location target = viewer.getLocation().clone().add(fx * dist, 0.0, fz * dist);
        // Face preview toward the player for crisp viewing of wings/coronas/trails
        target.setYaw(eye.getYaw() + 180.0f);
        target.setPitch(0.0f);
        return playAt(presetId, presetId.primaryCategory(), target, viewer.getUniqueId(), viewer.getUniqueId(), true);
    }

    /**
     * Synchronizes a player's equipped continuous Aura and Trail sessions cleanly.
     */
    public void syncPlayerContinuousEffects(Player player, PresetId equippedAura, PresetId equippedTrail) {
        if (!running || player == null || !player.isOnline()) {
            return;
        }
        UUID id = player.getUniqueId();
        syncContinuousSlot(player, id, EffectCategory.AURA, equippedAura, activeAuras);
        syncContinuousSlot(player, id, EffectCategory.TRAIL, equippedTrail, activeTrails);
    }

    private void syncContinuousSlot(
            Player player,
            UUID playerId,
            EffectCategory slot,
            PresetId desiredPreset,
            Map<UUID, VfxSession> registry
    ) {
        VfxSession current = registry.get(playerId);
        if (desiredPreset == null || !desiredPreset.fitsCategory(slot)) {
            if (current != null) {
                registry.remove(playerId);
                current.close(displayManager);
            }
            return;
        }
        if (current != null && current.presetId() == desiredPreset && !current.isClosed()) {
            return;
        }
        if (current != null) {
            registry.remove(playerId);
            current.close(displayManager);
        }
        Location loc = player.getLocation();
        World world = loc.getWorld();
        if (world == null) {
            return;
        }
        double groundY = terrainSampler.sampleSurfaceY(world, loc.getX(), loc.getY(), loc.getZ());
        PresetChoreographer choreographer = presetRegistry.newInstance(desiredPreset);
        VfxSession created = new VfxSession(
                choreographer,
                slot,
                playerId,
                null,
                true,
                false,
                choreographer.durationTicks(),
                world.getName(),
                loc.getX(),
                loc.getY(),
                loc.getZ(),
                groundY,
                loc.getYaw(),
                loc.getPitch()
        );
        registry.put(playerId, created);
    }

    /**
     * Cleans up all sessions and viewer tracking for a disconnecting player.
     */
    public void handlePlayerQuit(UUID playerId) {
        if (playerId == null) {
            return;
        }
        VfxSession preview = activePreviews.remove(playerId);
        if (preview != null) {
            preview.close(displayManager);
            oneShotSessions.remove(preview);
        }
        VfxSession aura = activeAuras.remove(playerId);
        if (aura != null) {
            aura.close(displayManager);
        }
        VfxSession trail = activeTrails.remove(playerId);
        if (trail != null) {
            trail.close(displayManager);
        }
        motionTrackers.remove(playerId);
        displayManager.purgeViewer(playerId, false);
    }

    /**
     * Resets stale cross-world displays when a player changes world.
     */
    public void handlePlayerWorldChange(Player player) {
        if (player == null) {
            return;
        }
        UUID id = player.getUniqueId();
        displayManager.purgeViewer(id, true);
        motionTrackers.remove(id);
        VfxSession preview = activePreviews.remove(id);
        if (preview != null) {
            preview.close(displayManager);
            oneShotSessions.remove(preview);
        }
    }

    /**
     * Immediately purges displays visible to a player who toggled personal visibility OFF.
     */
    public void handleViewerToggleChanged(UUID playerId, boolean enabled) {
        if (!enabled) {
            displayManager.purgeViewer(playerId, true);
        }
    }

    /**
     * Main 20 TPS tick loop — strictly runs on the server main thread.
     */
    public void tick() {
        if (!running) {
            return;
        }
        tickCounter++;

        // 1. Sample MSPT LOD every 10 ticks (0.5s) to stay responsive with zero overhead
        if (tickCounter == 1 || tickCounter % 10 == 0) {
            lodController.sample();
        }
        AdaptiveLodController.LodTier lodTier = lodController.currentTier();

        // 2. Capture main-thread viewer snapshots once per tick
        snapshotOnlineViewers();

        // 3. Advance delayed audio decay tails
        audioEngine.tick();

        // 4. Tick one-shot sessions (Kill / Join / API / Command / Private Preview)
        Iterator<VfxSession> oneShotIt = oneShotSessions.iterator();
        while (oneShotIt.hasNext()) {
            VfxSession session = oneShotIt.next();
            if (session.isFinished()) {
                session.close(displayManager);
                if (session.isPreview() && session.privateViewer() != null) {
                    activePreviews.remove(session.privateViewer(), session);
                }
                oneShotIt.remove();
                continue;
            }
            tickSession(session, 0.0f, 0.0f, 0.0f, 0.0f, false, false, lodTier);
            if (session.isFinished()) {
                session.close(displayManager);
                if (session.isPreview() && session.privateViewer() != null) {
                    activePreviews.remove(session.privateViewer(), session);
                }
                oneShotIt.remove();
            }
        }

        // 5. Tick continuous player Auras & Trails
        tickContinuousMap(activeAuras, lodTier);
        tickContinuousMap(activeTrails, lodTier);
    }

    private void tickContinuousMap(Map<UUID, VfxSession> sessions, AdaptiveLodController.LodTier lodTier) {
        if (sessions.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, VfxSession>> it = sessions.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, VfxSession> entry = it.next();
            UUID playerId = entry.getKey();
            VfxSession session = entry.getValue();
            Player player = Bukkit.getPlayer(playerId);
            if (player == null || !player.isOnline()) {
                session.close(displayManager);
                it.remove();
                continue;
            }
            // Pause non-essential ambient auras above 48ms MSPT, or when player is dead/spectator
            boolean hidePlayer = player.isDead() || player.getGameMode() == GameMode.SPECTATOR || player.isInvisible();
            boolean pauseForLod = (session.isAmbientAura() && lodTier.pauseAmbientAuras()) || hidePlayer;
            if (pauseForLod) {
                session.setPausedByLod(true, displayManager);
                continue;
            }
            session.setPausedByLod(false, displayManager);

            Location loc = player.getLocation();
            World world = loc.getWorld();
            if (world == null) {
                continue;
            }
            MotionTracker tracker = updateMotionTracker(player, loc, world);
            boolean airborne = !player.isFlying() && Math.abs(tracker.vy) > 0.06f && (loc.getY() - tracker.cachedGroundY) > 0.35;
            session.updateAnchor(
                    world.getName(),
                    loc.getX(),
                    loc.getY(),
                    loc.getZ(),
                    tracker.cachedGroundY,
                    loc.getYaw(),
                    loc.getPitch()
            );
            tickSession(
                    session,
                    tracker.vx,
                    tracker.vy,
                    tracker.vz,
                    tracker.horizontalSpeed,
                    player.isSprinting(),
                    airborne,
                    lodTier
            );
        }
    }

    private void tickSession(
            VfxSession session,
            float vx,
            float vy,
            float vz,
            float horizontalSpeed,
            boolean sprinting,
            boolean airborne,
            AdaptiveLodController.LodTier lodTier
    ) {
        int maxSlots = session.choreographer().maxDisplaySlots();
        int allowedSlots = session.isPreview()
                ? maxSlots
                : lodController.allowedSlots(maxSlots);
        float particleDensity = session.isPreview()
                ? 1.0f
                : lodTier.particleDensity();

        session.prepareFrame(vx, vy, vz, horizontalSpeed, sprinting, airborne, allowedSlots, particleDensity);
        FrameOutput out = session.frameOutput();
        out.beginFrame(allowedSlots);
        session.choreographer().evaluateFrame(session.frameContext(), out);

        session.ensureHandles(displayManager, allowedSlots);
        for (int i = 0; i < allowedSlots; i++) {
            PacketDisplayHandle handle = session.handleAt(i);
            if (handle == null) {
                continue;
            }
            DisplayTransform transform = out.transform(i);
            displayManager.syncDisplay(
                    handle,
                    session.worldName(),
                    session.anchorX(),
                    session.anchorY(),
                    session.anchorZ(),
                    transform,
                    viewerSnapshots
            );
        }

        // Dispatch particles strictly to filtered viewers
        int pCount = out.particleCount();
        for (int i = 0; i < pCount; i++) {
            displayManager.emitParticle(
                    session.worldName(),
                    session.anchorX(),
                    session.anchorY(),
                    session.anchorZ(),
                    session.privateViewer(),
                    out.particle(i),
                    particleDensity,
                    viewerSnapshots
            );
        }

        // Dispatch 3-layer spatial audio strictly to filtered viewers
        int aCount = out.audioCueCount();
        if (aCount > 0) {
            displayManager.viewerFilter().filterInto(
                    viewerSnapshots,
                    session.worldName(),
                    session.anchorX(),
                    session.anchorY(),
                    session.anchorZ(),
                    session.privateViewer(),
                    audioViewers
            );
            for (int i = 0; i < aCount; i++) {
                audioEngine.playChord(
                        session.worldName(),
                        session.anchorX(),
                        session.anchorY(),
                        session.anchorZ(),
                        out.audioCue(i),
                        audioViewers
                );
            }
        }

        session.advanceTick();
    }

    private MotionTracker updateMotionTracker(Player player, Location loc, World world) {
        UUID id = player.getUniqueId();
        MotionTracker tracker = motionTrackers.computeIfAbsent(id, k -> {
            MotionTracker t = new MotionTracker();
            t.worldName = world.getName();
            t.lastX = loc.getX();
            t.lastY = loc.getY();
            t.lastZ = loc.getZ();
            t.cachedGroundY = terrainSampler.sampleSurfaceY(world, loc.getX(), loc.getY(), loc.getZ());
            t.groundSampleTick = tickCounter;
            return t;
        });

        if (!world.getName().equals(tracker.worldName)) {
            tracker.worldName = world.getName();
            tracker.vx = 0.0f;
            tracker.vy = 0.0f;
            tracker.vz = 0.0f;
            tracker.horizontalSpeed = 0.0f;
            tracker.cachedGroundY = terrainSampler.sampleSurfaceY(world, loc.getX(), loc.getY(), loc.getZ());
            tracker.groundSampleTick = tickCounter;
        } else {
            double dx = loc.getX() - tracker.lastX;
            double dy = loc.getY() - tracker.lastY;
            double dz = loc.getZ() - tracker.lastZ;
            // Smooth exponential velocity filter to absorb small packet jitter
            tracker.vx = tracker.vx * 0.45f + (float) dx * 0.55f;
            tracker.vy = tracker.vy * 0.45f + (float) dy * 0.55f;
            tracker.vz = tracker.vz * 0.45f + (float) dz * 0.55f;
            tracker.horizontalSpeed = (float) Math.sqrt(tracker.vx * tracker.vx + tracker.vz * tracker.vz);

            // Re-sample ground height every 2 ticks or when moved significantly
            if ((tickCounter - tracker.groundSampleTick) >= 2 || (dx * dx + dz * dz) > 0.04) {
                tracker.cachedGroundY = terrainSampler.sampleSurfaceY(world, loc.getX(), loc.getY(), loc.getZ());
                tracker.groundSampleTick = tickCounter;
            }
        }
        tracker.lastX = loc.getX();
        tracker.lastY = loc.getY();
        tracker.lastZ = loc.getZ();
        return tracker;
    }

    private void snapshotOnlineViewers() {
        viewerSnapshots.clear();
        Collection<? extends Player> online = Bukkit.getOnlinePlayers();
        for (Player p : online) {
            if (p == null || !p.isOnline() || p.getWorld() == null) {
                continue;
            }
            Location loc = p.getLocation();
            UUID id = p.getUniqueId();
            viewerSnapshots.add(new ViewerSnapshot(
                    id,
                    loc.getWorld().getName(),
                    loc.getX(),
                    loc.getY(),
                    loc.getZ(),
                    viewerEnabledPredicate.test(id),
                    bedrockClientPredicate.test(id)
            ));
        }
    }

    /**
     * Stops all active sessions, sends DESTROY_ENTITIES for every virtual packet display,
     * and clears queued audio/motion state.
     */
    public int shutdown() {
        running = false;
        for (VfxSession s : oneShotSessions) {
            s.close(displayManager);
        }
        oneShotSessions.clear();
        activePreviews.clear();

        for (VfxSession s : activeAuras.values()) {
            s.close(displayManager);
        }
        activeAuras.clear();

        for (VfxSession s : activeTrails.values()) {
            s.close(displayManager);
        }
        activeTrails.clear();

        motionTrackers.clear();
        audioEngine.clearPending();
        return displayManager.destroyAll();
    }
}
