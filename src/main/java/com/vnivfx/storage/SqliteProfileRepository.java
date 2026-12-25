package com.vnivfx.storage;

import com.vnivfx.engine.EffectCategory;
import com.vnivfx.engine.PresetId;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.UnaryOperator;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Asynchronous SQLite WAL profile repository (vnivfx.db).
 * All JDBC reads and writes execute on a single dedicated background I/O thread;
 * the main server thread reads exclusively from the in-memory ConcurrentHashMap cache.
 */
public final class SqliteProfileRepository {

    private static final String SCHEMA_SQL = """
            CREATE TABLE IF NOT EXISTS vnivfx_profiles (
                uuid TEXT PRIMARY KEY NOT NULL,
                kill_preset TEXT,
                aura_preset TEXT,
                trail_preset TEXT,
                join_preset TEXT,
                vfx_enabled INTEGER NOT NULL DEFAULT 1,
                updated_at INTEGER NOT NULL
            )
            """;

    private static final String SELECT_SQL =
            "SELECT kill_preset, aura_preset, trail_preset, join_preset, vfx_enabled FROM vnivfx_profiles WHERE uuid = ?";

    private static final String UPSERT_SQL = """
            INSERT INTO vnivfx_profiles (uuid, kill_preset, aura_preset, trail_preset, join_preset, vfx_enabled, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(uuid) DO UPDATE SET
                kill_preset = excluded.kill_preset,
                aura_preset = excluded.aura_preset,
                trail_preset = excluded.trail_preset,
                join_preset = excluded.join_preset,
                vfx_enabled = excluded.vfx_enabled,
                updated_at = excluded.updated_at
            """;

    private final Path databasePath;
    private final Logger logger;
    private final ConcurrentHashMap<UUID, PlayerVfxProfile> cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Boolean> dirtyInMemory = new ConcurrentHashMap<>();
    private final ExecutorService ioExecutor;
    private final AtomicBoolean open = new AtomicBoolean(false);

    private Connection connection;
    private volatile String journalMode = "UNINITIALIZED";
    private volatile String lastError = null;

    public SqliteProfileRepository(Path databasePath, Logger logger) {
        this.databasePath = Objects.requireNonNull(databasePath, "databasePath");
        this.logger = logger != null ? logger : Logger.getLogger(SqliteProfileRepository.class.getName());
        this.ioExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "vnivfx-sqlite-io");
            t.setDaemon(true);
            return t;
        });
    }

    /**
     * Opens the SQLite database, enforces WAL journal mode, and ensures schema creation.
     */
    public void open() throws SQLException {
        if (!open.compareAndSet(false, true)) {
            return;
        }
        try {
            Path parent = databasePath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Class.forName("org.sqlite.JDBC");
            this.connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath.toAbsolutePath());
            try (Statement st = connection.createStatement()) {
                try (ResultSet rs = st.executeQuery("PRAGMA journal_mode=WAL;")) {
                    if (rs.next()) {
                        this.journalMode = rs.getString(1);
                    }
                }
                st.execute("PRAGMA synchronous=NORMAL;");
                st.execute("PRAGMA busy_timeout=5000;");
                st.execute("PRAGMA temp_store=MEMORY;");
                st.execute(SCHEMA_SQL);
            }
            this.lastError = null;
        } catch (Throwable t) {
            open.set(false);
            this.lastError = t.getMessage();
            if (t instanceof SQLException sqlEx) {
                throw sqlEx;
            }
            throw new SQLException("Failed to open SQLite WAL repository at " + databasePath, t);
        }
    }

    /**
     * Non-blocking main-thread cache read (never performs SQL I/O).
     */
    public PlayerVfxProfile getCached(UUID playerId) {
        if (playerId == null) {
            return null;
        }
        return cache.computeIfAbsent(playerId, PlayerVfxProfile::defaultProfile);
    }

    public boolean isVfxEnabledCached(UUID playerId) {
        if (playerId == null) {
            return true;
        }
        PlayerVfxProfile p = cache.get(playerId);
        return p == null || p.vfxEnabled();
    }

    /**
     * Asynchronously loads a player's profile from SQLite into memory cache on join.
     * Preserves any concurrent local mutation made before the async load finishes.
     */
    public CompletableFuture<PlayerVfxProfile> loadAsync(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        if (!open.get()) {
            return CompletableFuture.completedFuture(getCached(playerId));
        }
        return CompletableFuture.supplyAsync(() -> {
            PlayerVfxProfile loaded = loadFromDisk(playerId);
            if (!Boolean.TRUE.equals(dirtyInMemory.get(playerId))) {
                cache.put(playerId, loaded);
                return loaded;
            }
            return cache.computeIfAbsent(playerId, k -> loaded);
        }, ioExecutor);
    }

    /**
     * Atomically updates a cached player profile on the calling thread and flushes the update asynchronously.
     */
    public CompletableFuture<PlayerVfxProfile> updateAndSaveAsync(
            UUID playerId,
            UnaryOperator<PlayerVfxProfile> mutator
    ) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(mutator, "mutator");
        dirtyInMemory.put(playerId, Boolean.TRUE);
        PlayerVfxProfile updated = cache.compute(playerId, (id, existing) -> {
            PlayerVfxProfile base = existing != null ? existing : PlayerVfxProfile.defaultProfile(id);
            PlayerVfxProfile next = mutator.apply(base);
            return next != null ? next : base;
        });
        return saveAsync(updated);
    }

    public CompletableFuture<PlayerVfxProfile> setEquippedAsync(
            UUID playerId,
            EffectCategory category,
            PresetId preset
    ) {
        return updateAndSaveAsync(playerId, p -> p.withEquipped(category, preset));
    }

    public CompletableFuture<PlayerVfxProfile> setVfxEnabledAsync(UUID playerId, boolean enabled) {
        return updateAndSaveAsync(playerId, p -> p.withVfxEnabled(enabled));
    }

    public CompletableFuture<PlayerVfxProfile> saveAsync(PlayerVfxProfile profile) {
        Objects.requireNonNull(profile, "profile");
        cache.put(profile.playerId(), profile);
        if (!open.get()) {
            return CompletableFuture.completedFuture(profile);
        }
        return CompletableFuture.supplyAsync(() -> {
            saveToDisk(profile);
            return profile;
        }, ioExecutor);
    }

    /**
     * Flushes a quitting player's profile asynchronously and evicts it from active memory cache.
     */
    public CompletableFuture<Void> flushAndEvictAsync(UUID playerId) {
        if (playerId == null) {
            return CompletableFuture.completedFuture(null);
        }
        PlayerVfxProfile snapshot = cache.remove(playerId);
        dirtyInMemory.remove(playerId);
        if (snapshot == null || !open.get()) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.runAsync(() -> saveToDisk(snapshot), ioExecutor);
    }

    /**
     * Drains all pending async writes, flushes remaining cached profiles, checkpoints WAL, and closes SQLite cleanly.
     */
    public void flushAndClose() {
        if (!open.compareAndSet(true, false)) {
            ioExecutor.shutdownNow();
            return;
        }
        for (PlayerVfxProfile profile : cache.values()) {
            ioExecutor.execute(() -> saveToDisk(profile));
        }
        ioExecutor.execute(() -> {
            if (connection != null) {
                try (Statement st = connection.createStatement()) {
                    st.execute("PRAGMA wal_checkpoint(TRUNCATE);");
                } catch (SQLException ignored) {
                }
                try {
                    connection.close();
                } catch (SQLException ex) {
                    logger.log(Level.WARNING, "Error closing SQLite connection", ex);
                }
                connection = null;
            }
        });
        ioExecutor.shutdown();
        try {
            if (!ioExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                ioExecutor.shutdownNow();
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            ioExecutor.shutdownNow();
        }
        cache.clear();
        dirtyInMemory.clear();
    }

    private PlayerVfxProfile loadFromDisk(UUID playerId) {
        if (connection == null) {
            return PlayerVfxProfile.defaultProfile(playerId);
        }
        try (PreparedStatement ps = connection.prepareStatement(SELECT_SQL)) {
            ps.setString(1, playerId.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return PlayerVfxProfile.defaultProfile(playerId);
                }
                PresetId kill = PresetId.fromString(rs.getString(1));
                PresetId aura = PresetId.fromString(rs.getString(2));
                PresetId trail = PresetId.fromString(rs.getString(3));
                PresetId join = PresetId.fromString(rs.getString(4));
                boolean enabled = rs.getInt(5) != 0;
                return new PlayerVfxProfile(playerId, kill, aura, trail, join, enabled);
            }
        } catch (SQLException ex) {
            lastError = ex.getMessage();
            logger.log(Level.WARNING, "Failed to load VNIVFX profile for " + playerId, ex);
            return PlayerVfxProfile.defaultProfile(playerId);
        }
    }

    private void saveToDisk(PlayerVfxProfile profile) {
        if (connection == null) {
            return;
        }
        try (PreparedStatement ps = connection.prepareStatement(UPSERT_SQL)) {
            ps.setString(1, profile.playerId().toString());
            ps.setString(2, profile.killPreset() != null ? profile.killPreset().name() : null);
            ps.setString(3, profile.auraPreset() != null ? profile.auraPreset().name() : null);
            ps.setString(4, profile.trailPreset() != null ? profile.trailPreset().name() : null);
            ps.setString(5, profile.joinPreset() != null ? profile.joinPreset().name() : null);
            ps.setInt(6, profile.vfxEnabled() ? 1 : 0);
            ps.setLong(7, System.currentTimeMillis());
            ps.executeUpdate();
            lastError = null;
        } catch (SQLException ex) {
            lastError = ex.getMessage();
            logger.log(Level.WARNING, "Failed to persist VNIVFX profile for " + profile.playerId(), ex);
        }
    }

    public boolean isHealthy() {
        return open.get() && lastError == null;
    }

    public boolean isWalActive() {
        return "wal".equalsIgnoreCase(journalMode);
    }

    public String journalMode() {
        return journalMode;
    }

    public int cachedProfileCount() {
        return cache.size();
    }

    public Path databasePath() {
        return databasePath;
    }

    public String lastError() {
        return lastError;
    }
}
