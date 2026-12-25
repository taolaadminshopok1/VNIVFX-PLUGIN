package com.vnivfx.api;

import com.vnivfx.engine.EffectCategory;
import com.vnivfx.engine.PresetId;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Objects;

/**
 * Cancellable Bukkit event fired immediately before a VNIVFX preset plays.
 * Allows external plugins (Crates, Bosses, Arenas, VNIAC) to observe or cancel playback.
 */
public final class VnivfxPlayEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final PresetId presetId;
    private final EffectCategory category;
    private final Location location;
    private final Player sourcePlayer;
    private final Player privateViewer;
    private final TriggerSource triggerSource;
    private boolean cancelled;

    public VnivfxPlayEvent(
            PresetId presetId,
            EffectCategory category,
            Location location,
            Player sourcePlayer,
            Player privateViewer,
            TriggerSource triggerSource
    ) {
        this.presetId = Objects.requireNonNull(presetId, "presetId");
        this.category = category != null ? category : presetId.primaryCategory();
        this.location = location != null ? location.clone() : null;
        this.sourcePlayer = sourcePlayer;
        this.privateViewer = privateViewer;
        this.triggerSource = triggerSource != null ? triggerSource : TriggerSource.API;
    }

    public PresetId getPresetId() {
        return presetId;
    }

    public EffectCategory getCategory() {
        return category;
    }

    public Location getLocation() {
        return location != null ? location.clone() : null;
    }

    public Player getSourcePlayer() {
        return sourcePlayer;
    }

    public Player getPrivateViewer() {
        return privateViewer;
    }

    public boolean isPrivatePreview() {
        return privateViewer != null;
    }

    public TriggerSource getTriggerSource() {
        return triggerSource;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
