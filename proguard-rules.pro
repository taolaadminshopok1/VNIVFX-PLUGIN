# ============================================================================
# VNIVFX Commercial ProGuard Rules (Paper/Purpur 1.21.x + PacketEvents 2.x)
# ============================================================================
-target 21
-dontshrink
-dontoptimize
-useuniqueclassmembernames
-keepparameternames
-renamesourcefileattribute SourceFile
-keepattributes Exceptions,InnerClasses,Signature,Deprecated,SourceFile,LineNumberTable,*Annotation*,EnclosingMethod

# Keep plugin main class referenced by plugin.yml
-keep public class com.vnivfx.VniVfxPlugin {
    public <init>();
    public void onEnable();
    public void onDisable();
}

# Keep Public Java API intact for external Crate, Boss, and VNIAC integrations
-keep public class com.vnivfx.api.** {
    public protected *;
}
-keep public enum com.vnivfx.engine.PresetId {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public *;
}
-keep public enum com.vnivfx.engine.EffectCategory {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public *;
}
-keep public class com.vnivfx.engine.AdaptiveLodController$LodTier {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public *;
}
-keep public class com.vnivfx.engine.VfxSession {
    public *;
}
-keep public class com.vnivfx.preset.PresetRegistry {
    public *;
}

# Keep Bukkit Event handlers, Listeners, Commands, TabCompleters, and InventoryHolders
-keepclassmembers class * implements org.bukkit.event.Listener {
    @org.bukkit.event.EventHandler <methods>;
}
-keep class * extends org.bukkit.event.Event {
    public static org.bukkit.event.HandlerList getHandlerList();
    public org.bukkit.event.HandlerList getHandlers();
}
-keep class * implements org.bukkit.command.CommandExecutor {
    public boolean onCommand(...);
}
-keep class * implements org.bukkit.command.TabCompleter {
    public java.util.List onTabComplete(...);
}
-keep class * implements org.bukkit.inventory.InventoryHolder {
    public org.bukkit.inventory.Inventory getInventory();
}

# Keep PlaceholderAPI expansion contract
-keep class com.vnivfx.hook.PlaceholderApiHook {
    public *;
}

# Keep PacketEvents listener callbacks
-keepclassmembers class * extends com.github.retrooper.packetevents.event.PacketListenerAbstract {
    public void on*(...);
}

# Preserve enum machinery globally
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Suppress warnings for provided server & soft-depend APIs
-dontwarn org.bukkit.**
-dontwarn io.papermc.**
-dontwarn net.kyori.**
-dontwarn com.github.retrooper.packetevents.**
-dontwarn me.clip.placeholderapi.**
-dontwarn org.geysermc.floodgate.**
-dontwarn com.viaversion.viaversion.**
-dontwarn org.sqlite.**
-dontwarn com.google.gson.**
-dontwarn org.jetbrains.annotations.**
