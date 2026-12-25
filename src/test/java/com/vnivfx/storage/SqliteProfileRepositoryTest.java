package com.vnivfx.storage;

import com.vnivfx.engine.EffectCategory;
import com.vnivfx.engine.PresetId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteProfileRepositoryTest {

    @Test
    void sqliteWalPersistsAllSlotsAndToggleAcrossRepositoryRestarts(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("vnivfx.db");
        UUID playerA = UUID.randomUUID();
        UUID playerB = UUID.randomUUID();

        SqliteProfileRepository repo1 = new SqliteProfileRepository(dbFile, Logger.getLogger("test"));
        repo1.open();
        try {
            assertTrue(repo1.isHealthy());
            assertTrue(repo1.isWalActive(), "Expected SQLite WAL mode, got: " + repo1.journalMode());
            assertTrue(Files.exists(dbFile));

            // New player loads default profile cleanly
            PlayerVfxProfile initial = repo1.loadAsync(playerA).get(5, TimeUnit.SECONDS);
            assertTrue(initial.vfxEnabled());
            assertNull(initial.killPreset());
            assertNull(initial.auraPreset());
            assertNull(initial.trailPreset());
            assertNull(initial.joinPreset());

            // Equip all 4 slots + toggle visibility off
            repo1.setEquippedAsync(playerA, EffectCategory.KILL, PresetId.VOID_RIFT).get(5, TimeUnit.SECONDS);
            repo1.setEquippedAsync(playerA, EffectCategory.AURA, PresetId.SERAPH_WINGS).get(5, TimeUnit.SECONDS);
            repo1.setEquippedAsync(playerA, EffectCategory.TRAIL, PresetId.FROST_STEP).get(5, TimeUnit.SECONDS);
            repo1.setEquippedAsync(playerA, EffectCategory.JOIN, PresetId.SOLAR_SMITE).get(5, TimeUnit.SECONDS);
            repo1.setVfxEnabledAsync(playerA, false).get(5, TimeUnit.SECONDS);

            // Second player equips a kill preset, then clears it
            repo1.setEquippedAsync(playerB, EffectCategory.KILL, PresetId.BLOOD_ECLIPSE).get(5, TimeUnit.SECONDS);
            repo1.setEquippedAsync(playerB, EffectCategory.KILL, null).get(5, TimeUnit.SECONDS);

            // Category guard rejects wrong category (e.g. kill preset in aura slot becomes null)
            PlayerVfxProfile invalidGuard = PlayerVfxProfile.defaultProfile(playerB)
                    .withEquipped(EffectCategory.AURA, PresetId.VOID_RIFT);
            assertNull(invalidGuard.auraPreset());

            // Flush & evict playerA as on quit
            repo1.flushAndEvictAsync(playerA).get(5, TimeUnit.SECONDS);
        } finally {
            repo1.flushAndClose();
        }

        // Reopen fresh repository from disk to verify durable WAL persistence
        SqliteProfileRepository repo2 = new SqliteProfileRepository(dbFile, Logger.getLogger("test"));
        repo2.open();
        try {
            assertTrue(repo2.isWalActive());
            PlayerVfxProfile reloadedA = repo2.loadAsync(playerA).get(5, TimeUnit.SECONDS);
            assertEquals(PresetId.VOID_RIFT, reloadedA.killPreset());
            assertEquals(PresetId.SERAPH_WINGS, reloadedA.auraPreset());
            assertEquals(PresetId.FROST_STEP, reloadedA.trailPreset());
            assertEquals(PresetId.SOLAR_SMITE, reloadedA.joinPreset());
            assertFalse(reloadedA.vfxEnabled());
            assertFalse(repo2.isVfxEnabledCached(playerA));

            PlayerVfxProfile reloadedB = repo2.loadAsync(playerB).get(5, TimeUnit.SECONDS);
            assertNull(reloadedB.killPreset());
            assertTrue(reloadedB.vfxEnabled());
        } finally {
            repo2.flushAndClose();
        }
    }
}
