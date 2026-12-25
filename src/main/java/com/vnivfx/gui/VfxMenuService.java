package com.vnivfx.gui;

import com.vnivfx.VniVfxPlugin;
import com.vnivfx.config.MessageService;
import com.vnivfx.engine.EffectCategory;
import com.vnivfx.engine.PresetId;
import com.vnivfx.storage.PlayerVfxProfile;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Minimalist 54-slot categorized Chest GUI:
 * - Row 0: Category tabs (Kill, Aura, Trail, Join)
 * - Rows 1-3: Centered preset showcase cards (Left-click equip/unequip, Right-click Private 3D Preview)
 * - Row 5: Personal Visibility Toggle, Clear Current Slot, Close
 *
 * Strictly uses the Paper 1.21 InventoryView interface with zero 1.20.4 concrete class assumptions.
 */
public final class VfxMenuService implements Listener {

    private static final int SIZE = 54;

    private static final int TAB_KILL = 1;
    private static final int TAB_AURA = 3;
    private static final int TAB_TRAIL = 5;
    private static final int TAB_JOIN = 7;

    private static final int BTN_TOGGLE = 47;
    private static final int BTN_CLEAR = 49;
    private static final int BTN_CLOSE = 51;

    private static final int[] SIX_SLOTS = {19, 20, 21, 23, 24, 25};
    private static final int[] FOUR_SLOTS = {20, 21, 23, 24};
    private static final int[] SIXTEEN_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            30, 32
    };

    private final VniVfxPlugin plugin;

    public VfxMenuService(VniVfxPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, EffectCategory category) {
        if (player == null || !player.isOnline()) {
            return;
        }
        EffectCategory activeCat = category != null ? category : EffectCategory.KILL;
        MessageService msg = plugin.messages();
        VfxGuiHolder holder = new VfxGuiHolder(player.getUniqueId(), activeCat);

        String catLabel = categoryTitle(msg, activeCat);
        Component title = msg.component("gui.title", Map.of("category", catLabel));
        Inventory inv = Bukkit.createInventory(holder, SIZE, title);
        holder.setInventory(inv);

        populate(player, holder, inv);
        player.openInventory(inv);
    }

    private void populate(Player player, VfxGuiHolder holder, Inventory inv) {
        MessageService msg = plugin.messages();
        PlayerVfxProfile profile = plugin.repository().getCached(player.getUniqueId());
        EffectCategory activeCat = holder.activeCategory();

        // Clean dark minimalist border on top & bottom bars
        ItemStack frame = buildStaticItem(Material.GRAY_STAINED_GLASS_PANE, " ", List.of(), false);
        for (int i = 0; i < 9; i++) {
            inv.setItem(i, frame);
        }
        for (int i = 45; i < 54; i++) {
            inv.setItem(i, frame);
        }

        // Category tabs
        inv.setItem(TAB_KILL, buildTabItem(msg, EffectCategory.KILL, Material.NETHERITE_SWORD, activeCat, profile));
        inv.setItem(TAB_AURA, buildTabItem(msg, EffectCategory.AURA, Material.AMETHYST_CLUSTER, activeCat, profile));
        inv.setItem(TAB_TRAIL, buildTabItem(msg, EffectCategory.TRAIL, Material.FEATHER, activeCat, profile));
        inv.setItem(TAB_JOIN, buildTabItem(msg, EffectCategory.JOIN, Material.BEACON, activeCat, profile));

        // Preset showcase slots
        List<PresetId> presets = plugin.engine().presetRegistry().presetsForCategory(activeCat);
        int[] layout = switch (presets.size()) {
            case 6 -> SIX_SLOTS;
            case 4 -> FOUR_SLOTS;
            default -> SIXTEEN_SLOTS;
        };
        PresetId equipped = profile.equipped(activeCat);

        for (int i = 0; i < presets.size() && i < layout.length; i++) {
            PresetId preset = presets.get(i);
            int slot = layout[i];
            holder.bindSlot(slot, preset);
            boolean isEquipped = preset == equipped;
            boolean unlocked = plugin.hasPresetPermission(player, preset);
            inv.setItem(slot, buildPresetItem(msg, preset, activeCat, isEquipped, unlocked));
        }

        // Bottom controls
        boolean enabled = profile.vfxEnabled();
        ItemStack toggleItem = buildStaticItem(
                enabled ? Material.LIME_DYE : Material.GRAY_DYE,
                msg.raw(enabled ? "gui.toggle-on" : "gui.toggle-off"),
                List.of(msg.raw("gui.toggle-lore")),
                enabled
        );
        inv.setItem(BTN_TOGGLE, toggleItem);

        String currentEquippedName = equipped != null ? equipped.displayName() : msg.raw("gui.none");
        ItemStack clearItem = buildStaticItem(
                Material.BARRIER,
                msg.raw("gui.clear-name"),
                List.of(msg.formatRaw("gui.clear-lore", Map.of(
                        "category", categoryTitle(msg, activeCat),
                        "equipped", currentEquippedName
                ))),
                false
        );
        inv.setItem(BTN_CLEAR, clearItem);

        ItemStack closeItem = buildStaticItem(
                Material.RED_STAINED_GLASS_PANE,
                msg.raw("gui.close-name"),
                List.of(),
                false
        );
        inv.setItem(BTN_CLOSE, closeItem);
    }

    private ItemStack buildTabItem(
            MessageService msg,
            EffectCategory category,
            Material icon,
            EffectCategory activeCategory,
            PlayerVfxProfile profile
    ) {
        boolean selected = category == activeCategory;
        PresetId equipped = profile.equipped(category);
        String eqText = equipped != null ? equipped.displayName() : msg.raw("gui.none");
        String prefix = selected ? "&#5EF2A5&l" : "&#B8C2CC";
        List<String> lore = List.of(
                msg.formatRaw("gui.tab-equipped", Map.of("equipped", eqText)),
                msg.raw(selected ? "gui.tab-active" : "gui.tab-click")
        );
        return buildStaticItem(icon, prefix + categoryTitle(msg, category), lore, selected);
    }

    private ItemStack buildPresetItem(
            MessageService msg,
            PresetId preset,
            EffectCategory tabCategory,
            boolean equipped,
            boolean unlocked
    ) {
        String statusTag = equipped
                ? msg.raw("gui.tag-equipped")
                : (unlocked ? msg.raw("gui.tag-unlocked") : msg.raw("gui.tag-locked"));
        String name = preset.accentHex() + "&l" + preset.displayName() + " " + statusTag;

        List<String> lore = new ArrayList<>(6);
        lore.add(msg.formatRaw("gui.lore-category", Map.of(
                "category", categoryTitle(msg, preset.primaryCategory())
        )));
        lore.add("");
        if (unlocked) {
            lore.add(msg.raw(equipped ? "gui.lore-unequip" : "gui.lore-equip"));
        } else {
            lore.add(msg.formatRaw("gui.lore-perm", Map.of("perm", preset.permission())));
        }
        lore.add(msg.raw("gui.lore-preview"));
        if (tabCategory == EffectCategory.JOIN) {
            lore.add(msg.raw("gui.lore-join-note"));
        }
        return buildStaticItem(preset.guiIcon(), name, lore, equipped);
    }

    private static ItemStack buildStaticItem(Material material, String displayName, List<String> loreLines, boolean glint) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(MessageService.parseNoItalic(displayName));
            if (loreLines != null && !loreLines.isEmpty()) {
                List<Component> comps = new ArrayList<>(loreLines.size());
                for (String line : loreLines) {
                    comps.add(MessageService.parseNoItalic(line));
                }
                meta.lore(comps);
            }
            meta.addItemFlags(ItemFlag.values());
            if (glint) {
                meta.setEnchantmentGlintOverride(Boolean.TRUE);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static String categoryTitle(MessageService msg, EffectCategory category) {
        return msg.raw("categories." + category.key());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        InventoryView view = event.getView();
        Inventory top = view.getTopInventory();
        InventoryHolder rawHolder = top.getHolder();
        if (!(rawHolder instanceof VfxGuiHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        // Only act on clicks inside the top menu inventory
        if (event.getClickedInventory() == null || event.getClickedInventory() != top) {
            return;
        }
        int slot = event.getRawSlot();
        switch (slot) {
            case TAB_KILL -> {
                open(player, EffectCategory.KILL);
                return;
            }
            case TAB_AURA -> {
                open(player, EffectCategory.AURA);
                return;
            }
            case TAB_TRAIL -> {
                open(player, EffectCategory.TRAIL);
                return;
            }
            case TAB_JOIN -> {
                open(player, EffectCategory.JOIN);
                return;
            }
            case BTN_TOGGLE -> {
                plugin.toggleVisibility(player);
                open(player, holder.activeCategory());
                return;
            }
            case BTN_CLEAR -> {
                plugin.clearCategory(player, holder.activeCategory());
                open(player, holder.activeCategory());
                return;
            }
            case BTN_CLOSE -> {
                player.closeInventory();
                return;
            }
            default -> {
            }
        }

        PresetId preset = holder.presetAt(slot);
        if (preset == null) {
            return;
        }
        ClickType click = event.getClick();
        if (click.isRightClick()) {
            player.closeInventory();
            plugin.triggerPrivatePreview(player, preset);
            return;
        }
        if (click.isLeftClick()) {
            PlayerVfxProfile current = plugin.repository().getCached(player.getUniqueId());
            if (current.equipped(holder.activeCategory()) == preset) {
                plugin.clearCategory(player, holder.activeCategory());
            } else {
                plugin.equipPreset(player, holder.activeCategory(), preset);
            }
            open(player, holder.activeCategory());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        InventoryView view = event.getView();
        if (view.getTopInventory().getHolder() instanceof VfxGuiHolder) {
            event.setCancelled(true);
        }
    }
}
