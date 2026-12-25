package com.vnivfx.hook;

import org.bukkit.Bukkit;
import org.bukkit.plugin.PluginManager;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Reflection-safe soft-dependency bridge for Floodgate (Bedrock client detection)
 * and ViaVersion (client protocol inspection). Never throws NoClassDefFoundError when absent.
 */
public final class ClientCompatHook {

    private boolean floodgatePresent;
    private Object floodgateApi;
    private Method isFloodgatePlayerMethod;

    private boolean viaVersionPresent;
    private Object viaApi;
    private Method getPlayerVersionMethod;

    public void detect() {
        PluginManager pm = Bukkit.getPluginManager();
        detectFloodgate(pm);
        detectViaVersion(pm);
    }

    private void detectFloodgate(PluginManager pm) {
        this.floodgatePresent = false;
        this.floodgateApi = null;
        this.isFloodgatePlayerMethod = null;
        if (pm == null || !pm.isPluginEnabled("floodgate")) {
            return;
        }
        try {
            Class<?> apiClass = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            Method getInstance = apiClass.getMethod("getInstance");
            Object instance = getInstance.invoke(null);
            if (instance != null) {
                this.floodgateApi = instance;
                this.isFloodgatePlayerMethod = apiClass.getMethod("isFloodgatePlayer", UUID.class);
                this.floodgatePresent = true;
            }
        } catch (Throwable ignored) {
            this.floodgatePresent = false;
        }
    }

    private void detectViaVersion(PluginManager pm) {
        this.viaVersionPresent = false;
        this.viaApi = null;
        this.getPlayerVersionMethod = null;
        if (pm == null || !pm.isPluginEnabled("ViaVersion")) {
            return;
        }
        try {
            Class<?> viaClass = Class.forName("com.viaversion.viaversion.api.Via");
            Method getApi = viaClass.getMethod("getAPI");
            Object instance = getApi.invoke(null);
            if (instance != null) {
                this.viaApi = instance;
                this.getPlayerVersionMethod = instance.getClass().getMethod("getPlayerVersion", UUID.class);
                this.viaVersionPresent = true;
            }
        } catch (Throwable ignored) {
            this.viaVersionPresent = false;
        }
    }

    public boolean isFloodgateHooked() {
        return floodgatePresent;
    }

    public boolean isViaVersionHooked() {
        return viaVersionPresent;
    }

    public boolean isBedrockPlayer(UUID playerId) {
        if (!floodgatePresent || floodgateApi == null || isFloodgatePlayerMethod == null || playerId == null) {
            return false;
        }
        try {
            Object res = isFloodgatePlayerMethod.invoke(floodgateApi, playerId);
            return Boolean.TRUE.equals(res);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public int getProtocolVersion(UUID playerId) {
        if (!viaVersionPresent || viaApi == null || getPlayerVersionMethod == null || playerId == null) {
            return -1;
        }
        try {
            Object res = getPlayerVersionMethod.invoke(viaApi, playerId);
            return (res instanceof Number num) ? num.intValue() : -1;
        } catch (Throwable ignored) {
            return -1;
        }
    }
}
