package com.vnivfx.gui;

import com.vnivfx.engine.EffectCategory;
import com.vnivfx.engine.PresetId;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Custom InventoryHolder backing the 54-slot VNIVFX categorized menu.
 * Avoids title string matching and guarantees Paper 1.21 InventoryView interface safety.
 */
public final class VfxGuiHolder implements InventoryHolder {

    private final UUID viewerId;
    private final EffectCategory activeCategory;
    private final Map<Integer, PresetId> presetSlots = new HashMap<>();
    private Inventory inventory;

    public VfxGuiHolder(UUID viewerId, EffectCategory activeCategory) {
        this.viewerId = viewerId;
        this.activeCategory = activeCategory != null ? activeCategory : EffectCategory.KILL;
    }

    public UUID viewerId() {
        return viewerId;
    }

    public EffectCategory activeCategory() {
        return activeCategory;
    }

    public void bindSlot(int slot, PresetId presetId) {
        presetSlots.put(slot, presetId);
    }

    public PresetId presetAt(int slot) {
        return presetSlots.get(slot);
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
