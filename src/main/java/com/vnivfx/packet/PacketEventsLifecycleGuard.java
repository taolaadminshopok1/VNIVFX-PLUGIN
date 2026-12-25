package com.vnivfx.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketListener;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * External PacketEvents lifecycle guard.
 * Strictly respects the external PacketEvents plugin lifecycle:
 * NEVER invokes PacketEvents.setAPI(), load(), init(), or terminate().
 */
public final class PacketEventsLifecycleGuard {

    /**
     * Abstraction over static PacketEvents access so lifecycle guards can be thoroughly unit tested.
     */
    public interface ApiProbe {
        boolean isAvailable();

        String versionString();

        Object registerListener(Object listener);

        void unregisterListener(Object registeredHandle);
    }

    private final ApiProbe probe;
    private final AtomicBoolean active = new AtomicBoolean(false);
    private volatile Object registeredListenerHandle;

    public PacketEventsLifecycleGuard() {
        this(new DefaultPacketEventsProbe());
    }

    public PacketEventsLifecycleGuard(ApiProbe probe) {
        this.probe = Objects.requireNonNull(probe, "probe");
    }

    /**
     * Checks whether external PacketEvents is present and initialized.
     */
    public boolean isReady() {
        return probe.isAvailable();
    }

    /**
     * Activates VNIVFX's PacketEvents listener binding if and only if external PacketEvents is initialized.
     *
     * @param listener optional PacketEvents listener to register (may be null)
     * @return true when PacketEvents is ready and binding succeeded
     */
    public boolean attach(Object listener) {
        if (!probe.isAvailable()) {
            active.set(false);
            return false;
        }
        if (listener != null && registeredListenerHandle == null) {
            registeredListenerHandle = probe.registerListener(listener);
        }
        active.set(true);
        return true;
    }

    /**
     * Unregisters VNIVFX's listener without touching PacketEvents' own lifecycle, then executes cleanup.
     */
    public void detach(Runnable displayCleanupAction) {
        try {
            if (displayCleanupAction != null) {
                displayCleanupAction.run();
            }
        } finally {
            Object handle = registeredListenerHandle;
            registeredListenerHandle = null;
            if (handle != null && probe.isAvailable()) {
                probe.unregisterListener(handle);
            }
            active.set(false);
        }
    }

    public boolean isAttached() {
        return active.get() && probe.isAvailable();
    }

    public String versionString() {
        return probe.isAvailable() ? probe.versionString() : "UNAVAILABLE";
    }

    private static final class DefaultPacketEventsProbe implements ApiProbe {

        @Override
        public boolean isAvailable() {
            try {
                PacketEventsAPI<?> api = PacketEvents.getAPI();
                return api != null && api.isInitialized();
            } catch (Throwable ignored) {
                return false;
            }
        }

        @Override
        public String versionString() {
            try {
                PacketEventsAPI<?> api = PacketEvents.getAPI();
                if (api == null || !api.isInitialized()) {
                    return "UNAVAILABLE";
                }
                return String.valueOf(api.getVersion());
            } catch (Throwable ignored) {
                return "UNAVAILABLE";
            }
        }

        @Override
        public Object registerListener(Object listener) {
            PacketEventsAPI<?> api = PacketEvents.getAPI();
            if (api == null || !api.isInitialized()) {
                return null;
            }
            if (listener instanceof PacketListenerCommon common) {
                return api.getEventManager().registerListener(common);
            }
            if (listener instanceof PacketListener packetListener) {
                return api.getEventManager().registerListener(packetListener, PacketListenerPriority.NORMAL);
            }
            return null;
        }

        @Override
        public void unregisterListener(Object registeredHandle) {
            PacketEventsAPI<?> api = PacketEvents.getAPI();
            if (api == null || !api.isInitialized()) {
                return;
            }
            if (registeredHandle instanceof PacketListenerCommon common) {
                api.getEventManager().unregisterListener(common);
            }
        }
    }
}
