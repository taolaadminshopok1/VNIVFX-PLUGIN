package com.vnivfx.packet;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PacketEventsLifecycleGuardTest {

    @Test
    void guardRefusesAttachWhenPacketEventsUninitializedAndDetachesCleanly() {
        AtomicBoolean available = new AtomicBoolean(false);
        AtomicInteger registeredCount = new AtomicInteger(0);
        AtomicInteger unregisteredCount = new AtomicInteger(0);
        AtomicBoolean cleanupRan = new AtomicBoolean(false);

        PacketEventsLifecycleGuard.ApiProbe probe = new PacketEventsLifecycleGuard.ApiProbe() {
            @Override
            public boolean isAvailable() {
                return available.get();
            }

            @Override
            public String versionString() {
                return "2.15.1";
            }

            @Override
            public Object registerListener(Object listener) {
                registeredCount.incrementAndGet();
                return new Object();
            }

            @Override
            public void unregisterListener(Object registeredHandle) {
                unregisteredCount.incrementAndGet();
            }
        };

        PacketEventsLifecycleGuard guard = new PacketEventsLifecycleGuard(probe);
        assertFalse(guard.isReady());
        assertFalse(guard.attach(new Object()));
        assertEquals("UNAVAILABLE", guard.versionString());
        assertEquals(0, registeredCount.get());

        // Once external PacketEvents is initialized, attach succeeds
        available.set(true);
        assertTrue(guard.isReady());
        assertTrue(guard.attach(new Object()));
        assertTrue(guard.isAttached());
        assertEquals("2.15.1", guard.versionString());
        assertEquals(1, registeredCount.get());

        // Detach runs display cleanup and unregisters our listener without terminating PacketEvents
        guard.detach(() -> cleanupRan.set(true));
        assertTrue(cleanupRan.get());
        assertEquals(1, unregisteredCount.get());
        assertFalse(guard.isAttached());
    }

    @Test
    void sourceCodeNeverCallsForbiddenPacketEventsLifecycleMethods() throws IOException {
        Path srcMain = Path.of("src/main/java");
        if (!Files.exists(srcMain)) {
            return;
        }
        try (Stream<Path> files = Files.walk(srcMain)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String raw = Files.readString(file);
                // Strip block comments and line comments so Javadoc notes do not trigger false positives
                String code = raw.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//.*", "");
                assertFalse(code.contains("PacketEvents.setAPI("), "Forbidden PacketEvents.setAPI in " + file);
                assertFalse(code.contains("SpigotPacketEventsBuilder"), "Forbidden SpigotPacketEventsBuilder in " + file);
                assertFalse(code.contains("getAPI().load("), "Forbidden PacketEvents load() in " + file);
                assertFalse(code.contains("getAPI().init("), "Forbidden PacketEvents init() in " + file);
                assertFalse(code.contains("getAPI().terminate("), "Forbidden PacketEvents terminate() in " + file);
                assertFalse(code.contains("api.load("), "Forbidden PacketEvents load() in " + file);
                assertFalse(code.contains("api.init("), "Forbidden PacketEvents init() in " + file);
                assertFalse(code.contains("api.terminate("), "Forbidden PacketEvents terminate() in " + file);
            }
        }
    }
}
