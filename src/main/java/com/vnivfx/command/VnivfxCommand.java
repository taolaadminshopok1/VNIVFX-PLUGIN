package com.vnivfx.command;

import com.vnivfx.VniVfxPlugin;
import com.vnivfx.api.TriggerSource;
import com.vnivfx.config.MessageService;
import com.vnivfx.engine.EffectCategory;
import com.vnivfx.engine.PresetId;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Handles /vnivfx (alias /vfx) and full context-aware tab-completion:
 * /vnivfx [gui | preview <preset> | equip <cat> <preset> | clear [cat] | toggle | play <preset> [player|x y z [world]] | doctor | stats | reload]
 */
public final class VnivfxCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of(
            "gui", "preview", "equip", "clear", "toggle", "play", "doctor", "stats", "reload"
    );

    private final VniVfxPlugin plugin;

    public VnivfxCommand(VniVfxPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {
        MessageService msg = plugin.messages();
        if (args.length == 0 || "gui".equalsIgnoreCase(args[0])) {
            if (!(sender instanceof Player player)) {
                msg.send(sender, "errors.player-only");
                return true;
            }
            if (!sender.hasPermission("vnivfx.use")) {
                msg.send(sender, "errors.no-permission");
                return true;
            }
            EffectCategory tab = (args.length >= 2) ? EffectCategory.fromString(args[1]) : EffectCategory.KILL;
            plugin.menuService().open(player, tab != null ? tab : EffectCategory.KILL);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "preview" -> handlePreview(sender, args, msg);
            case "equip" -> handleEquip(sender, args, msg);
            case "clear" -> handleClear(sender, args, msg);
            case "toggle" -> handleToggle(sender, msg);
            case "play" -> handlePlay(sender, args, msg);
            case "doctor" -> handleDoctor(sender, msg);
            case "stats" -> handleStats(sender, msg);
            case "reload" -> handleReload(sender, msg);
            default -> {
                msg.send(sender, "errors.usage");
                yield true;
            }
        };
    }

    private boolean handlePreview(CommandSender sender, String[] args, MessageService msg) {
        if (!(sender instanceof Player player)) {
            msg.send(sender, "errors.player-only");
            return true;
        }
        if (!player.hasPermission("vnivfx.preview")) {
            msg.send(sender, "errors.no-permission");
            return true;
        }
        if (args.length < 2) {
            msg.send(sender, "errors.usage-preview");
            return true;
        }
        PresetId preset = PresetId.fromString(args[1]);
        if (preset == null) {
            msg.send(sender, "errors.invalid-preset", Map.of("preset", args[1]));
            return true;
        }
        plugin.triggerPrivatePreview(player, preset);
        return true;
    }

    private boolean handleEquip(CommandSender sender, String[] args, MessageService msg) {
        if (!(sender instanceof Player player)) {
            msg.send(sender, "errors.player-only");
            return true;
        }
        if (!player.hasPermission("vnivfx.use")) {
            msg.send(sender, "errors.no-permission");
            return true;
        }
        if (args.length < 3) {
            msg.send(sender, "errors.usage-equip");
            return true;
        }
        EffectCategory cat = EffectCategory.fromString(args[1]);
        if (cat == null) {
            msg.send(sender, "errors.invalid-category", Map.of("category", args[1]));
            return true;
        }
        PresetId preset = PresetId.fromString(args[2]);
        if (preset == null) {
            msg.send(sender, "errors.invalid-preset", Map.of("preset", args[2]));
            return true;
        }
        plugin.equipPreset(player, cat, preset);
        return true;
    }

    private boolean handleClear(CommandSender sender, String[] args, MessageService msg) {
        if (!(sender instanceof Player player)) {
            msg.send(sender, "errors.player-only");
            return true;
        }
        if (!player.hasPermission("vnivfx.use")) {
            msg.send(sender, "errors.no-permission");
            return true;
        }
        if (args.length == 1) {
            plugin.clearCategory(player, null);
            return true;
        }
        EffectCategory cat = EffectCategory.fromString(args[1]);
        if (cat == null) {
            msg.send(sender, "errors.invalid-category", Map.of("category", args[1]));
            return true;
        }
        plugin.clearCategory(player, cat);
        return true;
    }

    private boolean handleToggle(CommandSender sender, MessageService msg) {
        if (!(sender instanceof Player player)) {
            msg.send(sender, "errors.player-only");
            return true;
        }
        if (!player.hasPermission("vnivfx.use")) {
            msg.send(sender, "errors.no-permission");
            return true;
        }
        plugin.toggleVisibility(player);
        return true;
    }

    private boolean handlePlay(CommandSender sender, String[] args, MessageService msg) {
        if (!sender.hasPermission("vnivfx.admin")) {
            msg.send(sender, "errors.no-permission");
            return true;
        }
        if (args.length < 2) {
            msg.send(sender, "errors.usage-play");
            return true;
        }
        PresetId preset = PresetId.fromString(args[1]);
        if (preset == null) {
            msg.send(sender, "errors.invalid-preset", Map.of("preset", args[1]));
            return true;
        }

        Location targetLoc;
        Player sourcePlayer = null;
        if (args.length == 2) {
            if (!(sender instanceof Player player)) {
                msg.send(sender, "errors.usage-play");
                return true;
            }
            targetLoc = player.getLocation();
            sourcePlayer = player;
        } else if (args.length == 3) {
            Player target = Bukkit.getPlayerExact(args[2]);
            if (target == null || !target.isOnline()) {
                msg.send(sender, "errors.player-not-found", Map.of("player", args[2]));
                return true;
            }
            targetLoc = target.getLocation();
            sourcePlayer = target;
        } else if (args.length >= 5) {
            Double x = parseDouble(args[2]);
            Double y = parseDouble(args[3]);
            Double z = parseDouble(args[4]);
            if (x == null || y == null || z == null) {
                msg.send(sender, "errors.invalid-coords");
                return true;
            }
            World world;
            if (args.length >= 6) {
                world = Bukkit.getWorld(args[5]);
                if (world == null) {
                    msg.send(sender, "errors.world-not-found", Map.of("world", args[5]));
                    return true;
                }
            } else if (sender instanceof Player player) {
                world = player.getWorld();
            } else {
                msg.send(sender, "errors.world-required");
                return true;
            }
            targetLoc = new Location(world, x, y, z);
        } else {
            msg.send(sender, "errors.usage-play");
            return true;
        }

        var session = plugin.playCinematic(
                preset,
                preset.primaryCategory(),
                targetLoc,
                sourcePlayer,
                null,
                TriggerSource.COMMAND
        );
        if (session == null) {
            msg.send(sender, "errors.play-cap");
            return true;
        }
        msg.send(sender, "vfx.played", Map.of(
                "preset", preset.displayName(),
                "world", targetLoc.getWorld().getName(),
                "x", String.format(Locale.ROOT, "%.1f", targetLoc.getX()),
                "y", String.format(Locale.ROOT, "%.1f", targetLoc.getY()),
                "z", String.format(Locale.ROOT, "%.1f", targetLoc.getZ())
        ));
        return true;
    }

    private boolean handleDoctor(CommandSender sender, MessageService msg) {
        if (!sender.hasPermission("vnivfx.admin")) {
            msg.send(sender, "errors.no-permission");
            return true;
        }
        for (String line : plugin.doctorReport().formatChatReport()) {
            msg.sendRaw(sender, line);
        }
        return true;
    }

    private boolean handleStats(CommandSender sender, MessageService msg) {
        if (!sender.hasPermission("vnivfx.admin")) {
            msg.send(sender, "errors.no-permission");
            return true;
        }
        var engine = plugin.engine();
        var lod = engine.lodController();
        msg.send(sender, "vfx.stats", Map.of(
                "displays", String.valueOf(engine.displayManager().activeDisplayCount()),
                "cap", String.valueOf(engine.displayManager().globalDisplayCap()),
                "sessions", String.valueOf(engine.totalActiveSessionCount()),
                "auras", String.valueOf(engine.activeAuraCount()),
                "trails", String.valueOf(engine.activeTrailCount()),
                "oneshots", String.valueOf(engine.activeOneShotCount()),
                "lod", lod.currentTier().name() + " (" + lod.currentTier().percentage() + "%)",
                "mspt", String.format(Locale.ROOT, "%.1f", lod.lastMeasuredMspt())
        ));
        return true;
    }

    private boolean handleReload(CommandSender sender, MessageService msg) {
        if (!sender.hasPermission("vnivfx.admin")) {
            msg.send(sender, "errors.no-permission");
            return true;
        }
        plugin.reloadPluginConfig();
        msg.send(sender, "vfx.reloaded");
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String alias,
            @NotNull String[] args
    ) {
        if (args.length == 1) {
            List<String> allowed = new ArrayList<>();
            for (String sub : SUBCOMMANDS) {
                boolean isAdmin = sub.equals("play") || sub.equals("doctor") || sub.equals("stats") || sub.equals("reload");
                if (!isAdmin || sender.hasPermission("vnivfx.admin")) {
                    allowed.add(sub);
                }
            }
            return filterPrefix(allowed, args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            return switch (sub) {
                case "gui", "equip", "clear" -> filterPrefix(categoryKeys(), args[1]);
                case "preview", "play" -> filterPrefix(presetKeys(null), args[1]);
                default -> List.of();
            };
        }
        if (args.length == 3) {
            if ("equip".equals(sub)) {
                EffectCategory cat = EffectCategory.fromString(args[1]);
                return filterPrefix(presetKeys(cat), args[2]);
            }
            if ("play".equals(sub) && sender.hasPermission("vnivfx.admin")) {
                List<String> targets = new ArrayList<>();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    targets.add(p.getName());
                }
                if (sender instanceof Player player) {
                    targets.add(String.format(Locale.ROOT, "%.1f", player.getLocation().getX()));
                }
                return filterPrefix(targets, args[2]);
            }
        }
        if ("play".equals(sub) && sender.hasPermission("vnivfx.admin")) {
            if (args.length == 4 && sender instanceof Player p) {
                return List.of(String.format(Locale.ROOT, "%.1f", p.getLocation().getY()));
            }
            if (args.length == 5 && sender instanceof Player p) {
                return List.of(String.format(Locale.ROOT, "%.1f", p.getLocation().getZ()));
            }
            if (args.length == 6) {
                List<String> worlds = new ArrayList<>();
                for (World w : Bukkit.getWorlds()) {
                    worlds.add(w.getName());
                }
                return filterPrefix(worlds, args[5]);
            }
        }
        return List.of();
    }

    private static List<String> categoryKeys() {
        List<String> out = new ArrayList<>(4);
        for (EffectCategory c : EffectCategory.values()) {
            out.add(c.key());
        }
        return out;
    }

    private List<String> presetKeys(EffectCategory filter) {
        List<String> out = new ArrayList<>();
        for (PresetId id : PresetId.values()) {
            if (filter == null || id.fitsCategory(filter)) {
                out.add(id.name().toLowerCase(Locale.ROOT));
            }
        }
        return out;
    }

    private static List<String> filterPrefix(List<String> options, String prefix) {
        String p = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String opt : options) {
            if (opt.toLowerCase(Locale.ROOT).startsWith(p)) {
                matches.add(opt);
            }
        }
        return matches;
    }

    private static Double parseDouble(String raw) {
        try {
            double val = Double.parseDouble(raw);
            return Double.isFinite(val) ? val : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
