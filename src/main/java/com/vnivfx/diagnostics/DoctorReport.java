package com.vnivfx.diagnostics;

import com.vnivfx.engine.AdaptiveLodController;
import com.vnivfx.engine.VfxEngine;
import com.vnivfx.hook.ClientCompatHook;
import com.vnivfx.packet.PacketEventsLifecycleGuard;
import com.vnivfx.storage.SqliteProfileRepository;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Locale;

/**
 * Concise single-block startup report and /vnivfx doctor diagnostics formatter.
 * Zero emojis, crisp structured diagnostics covering Paper version, PacketEvents status,
 * active packet displays, MSPT LOD tier, SQLite WAL status, and soft-depend hooks.
 */
public final class DoctorReport {

    private final String pluginVersion;
    private final PacketEventsLifecycleGuard lifecycleGuard;
    private final VfxEngine engine;
    private final SqliteProfileRepository repository;
    private final ClientCompatHook compatHook;
    private volatile boolean papiHooked;

    public DoctorReport(
            String pluginVersion,
            PacketEventsLifecycleGuard lifecycleGuard,
            VfxEngine engine,
            SqliteProfileRepository repository,
            ClientCompatHook compatHook
    ) {
        this.pluginVersion = pluginVersion;
        this.lifecycleGuard = lifecycleGuard;
        this.engine = engine;
        this.repository = repository;
        this.compatHook = compatHook;
    }

    public void setPapiHooked(boolean papiHooked) {
        this.papiHooked = papiHooked;
    }

    public String formatConsoleStartupBlock() {
        String serverVer = safeServerVersion();
        String peStatus = lifecycleGuard.isAttached()
                ? "READY (" + lifecycleGuard.versionString() + ")"
                : "UNAVAILABLE";
        String sqliteStatus = repository.isHealthy()
                ? "OK (journal=" + repository.journalMode().toUpperCase(Locale.ROOT) + ")"
                : "ERROR (" + repository.lastError() + ")";
        String hooks = "PAPI=" + flag(papiHooked)
                + " | Floodgate=" + flag(compatHook.isFloodgateHooked())
                + " | ViaVersion=" + flag(compatHook.isViaVersionHooked());

        return "\n"
                + "+--------------------------------------------------------------------+\n"
                + "| VNIVFX v" + pluginVersion + " - Pure-Packet 3D Display & Particle VFX Engine\n"
                + "| Platform     : " + serverVer + "\n"
                + "| PacketEvents : " + peStatus + " (external lifecycle guarded)\n"
                + "| Presets      : " + engine.presetRegistry().count() + " loaded (6 Kill / 6 Aura / 4 Trail / Join)\n"
                + "| Storage      : SQLite " + sqliteStatus + "\n"
                + "| Engine Cap   : " + engine.displayManager().globalDisplayCap() + " displays | ViewDist="
                + (int) engine.displayManager().viewerFilter().maxViewDistance() + "b | LOD="
                + (int) engine.lodController().stepDownMspt() + "/" + (int) engine.lodController().pauseAuraMspt() + "ms\n"
                + "| Soft-Depends : " + hooks + "\n"
                + "+--------------------------------------------------------------------+";
    }

    public List<String> formatChatReport() {
        AdaptiveLodController lod = engine.lodController();
        AdaptiveLodController.LodTier tier = lod.sample();
        String peColor = lifecycleGuard.isAttached() ? "&#5EF2A5" : "&#FF6B6B";
        String peText = lifecycleGuard.isAttached()
                ? "READY (" + lifecycleGuard.versionString() + ")"
                : "UNAVAILABLE";
        String dbColor = (repository.isHealthy() && repository.isWalActive()) ? "&#5EF2A5" : "&#FF9F43";
        String dbText = repository.isHealthy()
                ? "ONLINE (WAL=" + repository.journalMode().toUpperCase(Locale.ROOT) + ", cached=" + repository.cachedProfileCount() + ")"
                : "DEGRADED (" + repository.lastError() + ")";

        return List.of(
                "&#7C5CFF================ [ VNIVFX DOCTOR v" + pluginVersion + " ] ================",
                "&#9AA5B1Platform      : &#FFFFFF" + safeServerVersion(),
                "&#9AA5B1PacketEvents  : " + peColor + peText,
                "&#9AA5B1Displays      : &#FFFFFF" + engine.displayManager().activeDisplayCount()
                        + " / " + engine.displayManager().globalDisplayCap()
                        + " &#8A94A6(Sessions: " + engine.totalActiveSessionCount()
                        + " | Auras: " + engine.activeAuraCount()
                        + " | Trails: " + engine.activeTrailCount() + ")",
                "&#9AA5B1MSPT / LOD    : &#FFFFFF" + String.format(Locale.ROOT, "%.2f", lod.lastMeasuredMspt())
                        + "ms &#8A94A6-> &#7C5CFF" + tier.name() + " (" + tier.percentage() + "%)"
                        + (tier.pauseAmbientAuras() ? " &#FF9F43[AURAS PAUSED]" : ""),
                "&#9AA5B1SQLite WAL    : " + dbColor + dbText,
                "&#9AA5B1Soft-Depends  : &#B8C2CCPAPI=" + colorFlag(papiHooked)
                        + " &#8A94A6| &#B8C2CCFloodgate=" + colorFlag(compatHook.isFloodgateHooked())
                        + " &#8A94A6| &#B8C2CCViaVersion=" + colorFlag(compatHook.isViaVersionHooked()),
                "&#7C5CFF========================================================="
        );
    }

    private static String safeServerVersion() {
        try {
            return Bukkit.getName() + " " + Bukkit.getMinecraftVersion() + " (" + Bukkit.getVersion() + ")";
        } catch (Throwable ignored) {
            return "Paper 1.21.x (test runtime)";
        }
    }

    private static String flag(boolean on) {
        return on ? "ON" : "OFF";
    }

    private static String colorFlag(boolean on) {
        return on ? "&#5EF2A5ON" : "&#8A94A6OFF";
    }
}
