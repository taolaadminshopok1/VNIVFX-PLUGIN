<div align="center">

# VNIVFX

**Commercial-grade, zero-GC, 100% Packet-Based 3D Display & Particle VFX Engine for Paper / Purpur 1.21.x.**

[![Java 21](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://adoptium.net/)
[![Paper / Purpur](https://img.shields.io/badge/Paper%2FPurpur-1.21.11%20(1.21.x)-2EA44F?style=for-the-badge)](https://papermc.io/)
[![PacketEvents 2.x](https://img.shields.io/badge/PacketEvents-2.15.1-7C5CFF?style=for-the-badge)](https://github.com/retrooper/packetevents)
[![SQLite WAL](https://img.shields.io/badge/Storage-Async%20SQLite%20WAL-2F81F7?style=for-the-badge)](https://sqlite.org/wal.html)
[![Latest Release](https://img.shields.io/github/v/release/taolaadminshopok1/VNIVFX-PLUGIN?style=for-the-badge&color=5EF2A5&label=Release)](https://github.com/taolaadminshopok1/VNIVFX-PLUGIN/releases/latest)
[![CI Status](https://img.shields.io/github/actions/workflow/status/taolaadminshopok1/VNIVFX-PLUGIN/release.yml?branch=main&style=for-the-badge&label=CI)](https://github.com/taolaadminshopok1/VNIVFX-PLUGIN/actions/workflows/release.yml)

<br />

[English](#english) · [Tiếng Việt](#tiếng-việt) · [Download](https://github.com/taolaadminshopok1/VNIVFX-PLUGIN/releases/latest) · [Issues](https://github.com/taolaadminshopok1/VNIVFX-PLUGIN/issues)

</div>

---

<a id="english"></a>

## Overview

**VNIVFX** is a flagship, zero-GC, **100% packet-based 3D Display Entity and Particle VFX engine** built for **Paper / Purpur 1.21.11** (compatible across `1.21.x`, Java 21). Every visual element is rendered strictly through **PacketEvents 2.x** (`SPAWN_ENTITY`, `ENTITY_METADATA`, `ENTITY_TELEPORT`, `DESTROY_ENTITIES`, and `PARTICLE` packets) using collision-free synthetic Entity IDs (`1,700,000,000` - `1,799,999,999`) — producing **zero real server entities**, **zero chunk persistence**, and **zero crash ghost artifacts**.

### Architecture & Render Pipeline

```text
  20 TPS Main-Thread Render Loop (VfxEngine.tick)
  +-------------------------------------------------------------------+
  | 1. Sample MSPT -> AdaptiveLodController (FULL / REDUCED / LOW /   |
  |    CRITICAL: step down > 42ms, pause ambient auras > 48ms)        |
  | 2. Snapshot online viewers on main thread (ViewerSnapshot)        |
  | 3. Evaluate PresetChoreographer into pre-allocated FrameOutput    |
  |    (360-step TrigLut + Rodrigues/Quaternion + Analytical Easing)  |
  | 4. Diff per-viewer visibility (36b radius, world, opt-out toggle, |
  |    strict private preview whitelist) via PacketDisplayManager     |
  | 5. Dispatch PacketEvents 2.x packets (per-ClientVersion block IDs)|
  |    + 3-layer spatial audio (sub-bass / harmonic mid / decay tail) |
  +-------------------------------------------------------------------+

  External PacketEvents Lifecycle Discipline
  - Guarded via PacketEventsLifecycleGuard (never calls setAPI/load/init/terminate)
  - Registers disconnect listener in onEnable(); unregisters and sends batched
    DESTROY_ENTITIES for all active displays in onDisable()
  - Zero Bukkit World/Block/Entity calls on Netty or async threads
```

## Core Capabilities

| Subsystem | Implementation Details |
| :--- | :--- |
| **Pure-Packet 3D Primitives** | `BLOCK_DISPLAY`, `ITEM_DISPLAY`, and `TEXT_DISPLAY` spawned and transformed strictly over PacketEvents 2.x with per-`ClientVersion` cached `WrappedBlockState` global IDs and centered geometric pivots. |
| **Smooth 60-144 FPS Interpolation** | Precomputed 360-step `TrigLut`, Rodrigues axis-angle & Quaternion rotation math (`Quaternionf`), analytical easing (`EASE_OUT_EXPO`, `EASE_OUT_BACK`, `EASE_IN_OUT_CUBIC`, `ELASTIC`), and 2-3 tick client interpolation durations. |
| **Viewer Culling & Privacy** | Configurable per-viewer distance culling (`36` blocks default), `/vnivfx toggle` personal opt-out, strict single-viewer isolation for in-world private 3D previews, and global active display cap (`512` default). |
| **Adaptive MSPT LOD** | Continuously tracks server MSPT: steps down active display slots and particle density above `42ms` (`REDUCED` -> `LOW`) and automatically pauses non-essential ambient auras above `48ms` (`CRITICAL`). |
| **3-Layer Spatial Audio & Terrain Snap** | Cross-version `Registry.SOUND_EVENT` sound resolution with sub-bass impact, harmonic mid, and queued decay tail, paired with main-thread chunk-safe `TerrainSurfaceSampler` height snapping. |
| **Async SQLite WAL Storage** | Single-thread async JDBC I/O (`vnivfx.db`, `PRAGMA journal_mode=WAL`) loading profiles on join into an in-memory `ConcurrentHashMap` cache with zero main-thread blocking and `org.xerial:sqlite-jdbc:3.51.3.0` declared under `plugin.yml` `libraries:`. |
| **Minimalist 54-Slot GUI** | Paper 1.21 `InventoryView`-safe categorized menu (`/vnivfx` / `/vfx`) with `Kill`, `Aura`, `Trail`, and `Join` tabs, left-click equip/unequip, right-click **Private 3D Preview** (3 blocks ahead, visible only to caller), and permission status lore. |
| **Soft-Depends & Diagnostics** | PlaceholderAPI expansion (`%vnivfx_kill%`, `%vnivfx_aura%`, `%vnivfx_trail%`, `%vnivfx_enabled%`), reflection-safe `floodgate` and `ViaVersion` hooks, bilingual `en`/`vi` `&#RRGGBB` messaging, single-block startup report, `/vnivfx doctor`, and `proguard-rules.pro`. |

## 16 Choreographed Presets

### Kill Effects (6 — 3-Act Choreography: Charge -> Impact Shockwave -> Afterglow)

| Preset | Permission | Choreography Highlights |
| :--- | :--- | :--- |
| **`VOID_RIFT`** | `vnivfx.preset.void_rift` (`default: true`) | Collapsing obsidian/amethyst singularity, dimensional glass tear blade, terrain-snapped void shockwave slabs, reverse-portal burst. |
| **`SOLAR_SMITE`** | `vnivfx.preset.solar_smite` | Overhead golden solar dial locking on target, descending solar spear and radiant sky beam, terrain-snapped flame pillars. |
| **`FROST_SHATTER`** | `vnivfx.preset.frost_shatter` | Hexagonal cryo prism cage freezing inward, explosive radial ice-shard shatter, terrain-snapped frost star spires. |
| **`BLOOD_ECLIPSE`** | `vnivfx.preset.blood_eclipse` | Twin crimson corona ring converging onto an obsidian eclipse orb, blood-moon shockwave torus, erupting obsidian lances. |
| **`CHRONO_FREEZE`** | `vnivfx.preset.chrono_freeze` | Winding copper/gold clockwork hands and hourglass crystal, elastic time-stop snap, reverse-spin rewind dissolve. |
| **`SOUL_ASCENSION`** | `vnivfx.preset.soul_ascension` | Spiraling soul-lantern helices, rising cyan spirit monolith, blooming translucent soul-wing crest ascending skyward. |

### Auras & 3D Wings (6 — Continuous Loop Reacting to Yaw, Speed, Sprint & Jump)

| Preset | Permission | Visual Highlights |
| :--- | :--- | :--- |
| **`SERAPH_WINGS`** | `vnivfx.preset.seraph_wings` | Articulated dual 3D flapping quartz/gold wings with feather `ITEM_DISPLAY` tips; wingbeat frequency and sweep angle scale with sprint and jump. |
| **`ORBITAL_RUNES`** | `vnivfx.preset.orbital_runes` | Dual counter-rotating Rodrigues-tilted amethyst/sea-lantern crystal rings with orbiting `TEXT_DISPLAY` arcane glyphs. |
| **`SOLAR_CORONA`** | `vnivfx.preset.solar_corona` | Rotating golden/orange sun-crest blades and pulsing blaze-powder core mounted behind shoulders. |
| **`FROST_CROWN`** | `vnivfx.preset.frost_crown` | Levitating crystalline diadem of blue-ice and packed-ice spires flaring outward on sprint and jump. |
| **`VOID_HALO`** | `vnivfx.preset.void_halo` | Precessing crying-obsidian halo ring paired with counter-orbiting purple glass void satellite cubes. |
| **`PHANTOM_CLOAK`** | `vnivfx.preset.phantom_cloak` | 9-plume dark-prismarine and cyan wraith mantle billowing dynamically behind the player's yaw vector. |

### Movement Trails (4 — Velocity-Aligned & Terrain-Snapped)

| Preset | Permission | Visual Highlights |
| :--- | :--- | :--- |
| **`PRISM_RIBBON`** | `vnivfx.preset.prism_ribbon` (`default: true`) | Velocity-aligned twisting 8-segment prismatic stained-glass ribbon using quaternion direction alignment. |
| **`EMBER_WAKE`** | `vnivfx.preset.ember_wake` | Twin magma and golden-amber ember chevrons fanning behind moving or sprinting players. |
| **`FROST_STEP`** | `vnivfx.preset.frost_step` | Terrain-snapped alternating ice crystal footprint plates emerging on sampled ground surface and melting via `EASE_OUT_EXPO`. |
| **`RIFT_SPARKS`** | `vnivfx.preset.rift_sparks` | Velocity-aligned dimensional rift shards and amethyst `ITEM_DISPLAY` flashes collapsing in the player's wake. |

### Join & Custom Cinematics

Any of the 16 presets can be equipped into the **`JOIN`** slot (with configurable cooldown in `config.yml`) or triggered on demand at any player or world coordinates via `/vnivfx play` or `VnivfxAPI`.

## Commands & Permissions

Verified directly from `src/main/resources/plugin.yml`.

| Command | Description | Permission |
| :--- | :--- | :--- |
| `/vnivfx` / `/vfx` / `/vnivfx gui [cat]` | Open the minimalist 54-slot categorized VFX GUI | `vnivfx.use` (`default: true`) |
| `/vnivfx preview <preset>` | Spawn a private 3D preview 3 blocks ahead (visible only to you) | `vnivfx.preview` (`default: true`) |
| `/vnivfx equip <cat> <preset>` | Equip a preset into `kill`, `aura`, `trail`, or `join` | `vnivfx.use` + `vnivfx.preset.<id>` |
| `/vnivfx clear [cat]` | Clear a specific category slot or all equipped slots | `vnivfx.use` |
| `/vnivfx toggle` | Toggle personal visibility of world packet VFX | `vnivfx.use` |
| `/vnivfx play <preset> [player \| x y z [world]]` | Play any preset cinematic at a player or location | `vnivfx.admin` (`default: op`) |
| `/vnivfx doctor` | Print Paper version, PacketEvents status, displays, MSPT LOD, SQLite WAL, and hooks | `vnivfx.admin` |
| `/vnivfx stats` | Display live active packet displays, sessions, LOD tier, and MSPT | `vnivfx.admin` |
| `/vnivfx reload` | Reload `config.yml`, `messages_*.yml`, and runtime LOD/cap settings | `vnivfx.admin` |

Additional permissions: `vnivfx.preset.*` (`default: op`) grants all 16 presets; `vnivfx.admin` (`default: op`) grants full admin controls and all presets.

## Placeholders (PlaceholderAPI)

| Placeholder | Output |
| :--- | :--- |
| `%vnivfx_kill%` | Equipped Kill Effect display name or `None` |
| `%vnivfx_aura%` | Equipped Aura display name or `None` |
| `%vnivfx_trail%` | Equipped Movement Trail display name or `None` |
| `%vnivfx_join%` | Equipped Join Cinematic display name or `None` |
| `%vnivfx_enabled%` | Personal VFX visibility (`ON` / `OFF`) |
| `%vnivfx_lod%` | Current Adaptive MSPT LOD tier (`FULL`, `REDUCED`, `LOW`, `CRITICAL`) |
| `%vnivfx_displays%` | Current global count of active virtual packet displays |

## Developer Java API

Integrate VNIVFX cleanly into Crates, Bosses, Minigames, or `VNIAC` dramatic ban cinematics:

```java
import com.vnivfx.api.VnivfxAPI;
import com.vnivfx.api.VnivfxPlayEvent;
import com.vnivfx.engine.PresetId;
import org.bukkit.Location;
import org.bukkit.entity.Player;

if (VnivfxAPI.isAvailable()) {
    // Public cinematic at a location or player
    VnivfxAPI.play(PresetId.VOID_RIFT, targetLocation);
    VnivfxAPI.play(PresetId.SOLAR_SMITE, player);

    // Private cinematic visible only to one player
    VnivfxAPI.playPrivate(PresetId.CHRONO_FREEZE, crateLocation, player);
}
```

Listen to cancellable `VnivfxPlayEvent` to inspect or cancel playback by `PresetId`, `EffectCategory`, `Location`, `sourcePlayer`, `privateViewer`, or `TriggerSource`.

## Requirements & Installation

- **Server:** Paper or Purpur **1.21.11** (compatible across `1.21.x`)
- **Runtime:** Java **21**
- **Required Dependency:** [PacketEvents](https://github.com/retrooper/packetevents) (`2.x`, tested against `2.15.1`)
- **Optional Soft-Depends:** `PlaceholderAPI`, `floodgate`, `ViaVersion`
- **SQLite Driver:** Declared via `plugin.yml` `libraries:` (`org.xerial:sqlite-jdbc:3.51.3.0`) — automatically resolved by Paper at startup.

1. Download `VNIVFX-1.0.0.jar` from [Releases](https://github.com/taolaadminshopok1/VNIVFX-PLUGIN/releases/latest).
2. Place both `packetevents-spigot-*.jar` and `VNIVFX-1.0.0.jar` into your server's `plugins/` folder.
3. Start the server and verify startup health with `/vnivfx doctor`.

### Build from Source

```bash
mvn -B clean test package
```

Packaged output: `target/VNIVFX-1.0.0.jar`.

---

<a id="tiếng-việt"></a>

## Tổng Quan (Tiếng Việt)

**VNIVFX** là engine hiệu ứng **3D Display Entity & Particle 100% thuần Packet**, tối ưu zero-GC cho **Paper / Purpur 1.21.11** (tương thích toàn bộ `1.21.x`, Java 21). Mọi khối 3D, vật phẩm và chữ nổi đều được gửi trực tiếp qua **PacketEvents 2.x** (`SPAWN_ENTITY`, `ENTITY_METADATA`, `ENTITY_TELEPORT`, `DESTROY_ENTITIES`, `PARTICLE`) bằng Synthetic Entity ID không trùng lặp (`1,700,000,000` - `1,799,999,999`) — **không tạo thực thể thật trên server**, **không lưu rác vào chunk**, và **không để lại thực thể ma khi crash**.

### Tính Năng Nổi Bật

- **100% Packet 3D Display (`BLOCK_DISPLAY`, `ITEM_DISPLAY`, `TEXT_DISPLAY`):** Tự động ánh xạ `WrappedBlockState` theo `ClientVersion` của từng người chơi (an toàn với ViaVersion), xoay quanh tâm hình học chuẩn xác, nội suy client 2-3 tick cho chuyển động mượt 60-144 FPS trên server 20 TPS.
- **Toán Học Zero-GC & Âm Thanh 3 Lớp:** Bảng lượng giác `TrigLut` 360 bước, xoay Rodrigues / Quaternion (`Quaternionf`), hàm easing giải tích (`EASE_OUT_EXPO`, `EASE_OUT_BACK`, `EASE_IN_OUT_CUBIC`, `ELASTIC`), âm thanh không gian 3 lớp qua `Registry.SOUND_EVENT` (Sub-bass + Harmonic Mid + Decay Tail) và bám mặt địa hình `TerrainSurfaceSampler` an toàn trên main thread.
- **Tối Ưu Hiệu Năng & Bảo Vệ TPS:** Giới hạn khoảng cách hiển thị theo từng người chơi (`36` block), tắt cá nhân qua `/vnivfx toggle`, cô lập tuyệt đối cho **Xem Trước 3D Riêng Tư**, giới hạn tổng số display toàn server và **Adaptive MSPT LOD** (tự động giảm mật độ display/particle khi MSPT > `42ms`, tạm dừng aura nền khi MSPT > `48ms`).
- **16 Preset Dàn Dựng Hoàn Chỉnh (4 Danh Mục):**
  - **6 Hiệu Ứng Hạ Gục (3 hồi: Tụ Lực -> Xung Kích -> Dư Chấn):** `VOID_RIFT`, `SOLAR_SMITE`, `FROST_SHATTER`, `BLOOD_ECLIPSE`, `CHRONO_FREEZE`, `SOUL_ASCENSION`.
  - **6 Hào Quang & Cánh 3D (phản ứng theo góc nhìn, chạy nước rút, nhảy):** `SERAPH_WINGS`, `ORBITAL_RUNES`, `SOLAR_CORONA`, `FROST_CROWN`, `VOID_HALO`, `PHANTOM_CLOAK`.
  - **4 Vệt Di Chuyển (bám hướng vận tốc & mặt đất):** `PRISM_RIBBON`, `EMBER_WAKE`, `FROST_STEP`, `RIFT_SPARKS`.
  - **Hiệu Ứng Vào Server & API Tùy Chỉnh:** Trang bị bất kỳ preset nào cho sự kiện vào server (có hồi chiêu) hoặc phát bằng `/vnivfx play` và `VnivfxAPI` (hỗ trợ tích hợp Crates, Boss, `VNIAC`).
- **Lưu Trữ SQLite WAL Bất Đồng Bộ & GUI 54 Ô Tối Giản:** Lưu hồ sơ người chơi vào `vnivfx.db` ở chế độ WAL trên luồng riêng (không block main thread), giao diện 54 ô tương thích chuẩn `InventoryView` Paper 1.21 (chuột trái trang bị/gỡ, chuột phải xem trước 3D cách 3 block chỉ mình thấy), hỗ trợ song ngữ `en`/`vi` chuẩn màu `&#RRGGBB`, PlaceholderAPI, Floodgate, ViaVersion, `/vnivfx doctor` và `proguard-rules.pro`.

### Cài Đặt Nhanh

1. Yêu cầu **Paper / Purpur 1.21.x**, **Java 21** và plugin **PacketEvents 2.x** (đã cài sẵn trong `plugins/`).
2. Tải `VNIVFX-1.0.0.jar` từ mục [Releases](https://github.com/taolaadminshopok1/VNIVFX-PLUGIN/releases/latest) và thả vào thư mục `plugins/`.
3. Khởi động server (Paper sẽ tự tải `org.xerial:sqlite-jdbc:3.51.3.0` qua mục `libraries:` trong `plugin.yml`).
4. Đổi ngôn ngữ sang tiếng Việt bằng cách đặt `language: vi` trong `plugins/VNIVFX/config.yml` rồi chạy `/vnivfx reload`.
5. Kiểm tra trạng thái toàn hệ thống bằng lệnh `/vnivfx doctor`.
