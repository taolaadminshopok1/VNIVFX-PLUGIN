package com.vnivfx.api;

import com.vnivfx.config.MessageService;
import com.vnivfx.engine.AdaptiveLodController;
import com.vnivfx.engine.EffectCategory;
import com.vnivfx.engine.PresetId;
import com.vnivfx.engine.VfxSession;
import com.vnivfx.preset.PresetRegistry;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessageAndApiTest {

    @Test
    void hexColorsTranslateProperlyAndBilingualMessageResourcesMatchKeys() {
        String translated = MessageService.translateColorCodes("&#7C5CFF[VNIVFX] &7Ready");
        assertTrue(translated.contains("\u00A7x\u00A77\u00A7C\u00A75\u00A7C\u00A7F\u00A7F"));
        assertTrue(translated.contains("\u00A77Ready"));

        YamlConfiguration en = YamlConfiguration.loadConfiguration(Path.of("src/main/resources/messages_en.yml").toFile());
        YamlConfiguration vi = YamlConfiguration.loadConfiguration(Path.of("src/main/resources/messages_vi.yml").toFile());

        Set<String> enKeys = en.getKeys(true);
        Set<String> viKeys = vi.getKeys(true);
        assertFalse(enKeys.isEmpty());
        assertEquals(enKeys, viKeys, "messages_en.yml and messages_vi.yml must have identical keys");
    }

    @Test
    void projectContainsZeroEmojisAcrossSourceAndResources() throws IOException {
        Path srcMain = Path.of("src/main");
        try (Stream<Path> walk = Files.walk(srcMain)) {
            for (Path p : walk.filter(Files::isRegularFile).toList()) {
                String content = Files.readString(p);
                for (int i = 0; i < content.length(); ) {
                    int cp = content.codePointAt(i);
                    assertFalse(isEmojiCodePoint(cp), "Found emoji U+" + Integer.toHexString(cp) + " in " + p);
                    i += Character.charCount(cp);
                }
            }
        }
    }

    @Test
    void publicApiDelegatesAndPlayEventSupportsCancellation() {
        VnivfxPlayEvent event = new VnivfxPlayEvent(
                PresetId.VOID_RIFT,
                EffectCategory.KILL,
                null,
                null,
                null,
                TriggerSource.API
        );
        assertEquals(PresetId.VOID_RIFT, event.getPresetId());
        assertEquals(EffectCategory.KILL, event.getCategory());
        assertFalse(event.isCancelled());
        event.setCancelled(true);
        assertTrue(event.isCancelled());
        assertNotNull(VnivfxPlayEvent.getHandlerList());

        AtomicReference<PresetId> lastPlayed = new AtomicReference<>();
        PresetRegistry registry = new PresetRegistry();
        UUID pid = UUID.randomUUID();
        VnivfxAPI.bind(new VnivfxAPI.Provider() {
            private PresetId kill = PresetId.SOLAR_SMITE;
            private boolean enabled = true;

            @Override
            public VfxSession playCinematic(
                    PresetId presetId,
                    EffectCategory category,
                    Location location,
                    Player sourcePlayer,
                    Player privateViewer,
                    TriggerSource triggerSource
            ) {
                lastPlayed.set(presetId);
                return null;
            }

            @Override
            public PresetId getEquipped(UUID playerId, EffectCategory category) {
                return category == EffectCategory.KILL ? kill : null;
            }

            @Override
            public boolean setEquipped(UUID playerId, EffectCategory category, PresetId presetId) {
                if (category == EffectCategory.KILL) {
                    kill = presetId;
                    return true;
                }
                return false;
            }

            @Override
            public boolean isEnabled(UUID playerId) {
                return enabled;
            }

            @Override
            public void setEnabled(UUID playerId, boolean enabled) {
                this.enabled = enabled;
            }

            @Override
            public int getActiveDisplayCount() {
                return 12;
            }

            @Override
            public AdaptiveLodController.LodTier getLodTier() {
                return AdaptiveLodController.LodTier.FULL;
            }

            @Override
            public PresetRegistry getPresetRegistry() {
                return registry;
            }
        });
        try {
            assertTrue(VnivfxAPI.isAvailable());
            assertEquals(PresetId.SOLAR_SMITE, VnivfxAPI.getEquipped(pid, EffectCategory.KILL));
            assertTrue(VnivfxAPI.setEquipped(pid, EffectCategory.KILL, PresetId.CHRONO_FREEZE));
            assertEquals(PresetId.CHRONO_FREEZE, VnivfxAPI.getEquipped(pid, EffectCategory.KILL));
            assertEquals(12, VnivfxAPI.getActiveDisplayCount());
            assertEquals(AdaptiveLodController.LodTier.FULL, VnivfxAPI.getLodTier());
            assertEquals(16, VnivfxAPI.getPresetRegistry().count());
            VnivfxAPI.play("void_rift", new Location(null, 0, 64, 0));
            assertEquals(PresetId.VOID_RIFT, lastPlayed.get());
        } finally {
            VnivfxAPI.unbind();
        }
        assertFalse(VnivfxAPI.isAvailable());
    }

    private static boolean isEmojiCodePoint(int cp) {
        return (cp >= 0x1F300 && cp <= 0x1FAFF)
                || (cp >= 0x2600 && cp <= 0x27BF)
                || cp == 0xFE0F
                || cp == 0x200D;
    }
}
