package com.vnivfx.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.protocol.color.Color;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemType;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.particle.Particle;
import com.github.retrooper.packetevents.protocol.particle.data.ParticleDustData;
import com.github.retrooper.packetevents.protocol.particle.type.ParticleType;
import com.github.retrooper.packetevents.protocol.particle.type.ParticleTypes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Quaternion4f;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerParticle;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.vnivfx.engine.ParticleCue;
import com.vnivfx.math.DisplayTransform;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * PacketEvents 2.x pure-packet Display Entity and Particle wire bridge.
 * Uses exact 1.21.x Display metadata indices, per-ClientVersion block state caching,
 * and strictly guards PacketEvents availability without touching its lifecycle.
 *
 * All Bukkit Player lookups occur strictly on the server main thread.
 */
public final class PacketEventsDisplayBridge implements PacketDisplayBridge {

    // Entity / Display / Subtype 1.20.2 - 1.21.11 metadata indices
    private static final int IDX_ENTITY_FLAGS = 0;
    private static final int IDX_INTERPOLATION_DELAY = 8;
    private static final int IDX_TRANSFORMATION_DURATION = 9;
    private static final int IDX_POS_ROT_DURATION = 10;
    private static final int IDX_TRANSLATION = 11;
    private static final int IDX_SCALE = 12;
    private static final int IDX_LEFT_ROTATION = 13;
    private static final int IDX_RIGHT_ROTATION = 14;
    private static final int IDX_BILLBOARD = 15;
    private static final int IDX_BRIGHTNESS = 16;
    private static final int IDX_VIEW_RANGE = 17;
    private static final int IDX_SHADOW_RADIUS = 18;
    private static final int IDX_GLOW_COLOR_OVERRIDE = 22;
    private static final int IDX_BLOCK_STATE = 23;
    private static final int IDX_ITEM_STACK = 23;
    private static final int IDX_ITEM_DISPLAY_TYPE = 24;
    private static final int IDX_TEXT_COMPONENT = 23;
    private static final int IDX_TEXT_LINE_WIDTH = 24;
    private static final int IDX_TEXT_BACKGROUND = 25;
    private static final int IDX_TEXT_OPACITY = 26;
    private static final int IDX_TEXT_STYLE_FLAGS = 27;

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final PacketEventsLifecycleGuard lifecycleGuard;
    private final Function<UUID, Player> playerLookup;

    // Caches avoid repeated string parsing & allocations on 20 TPS hot paths
    private final Map<String, Integer> blockStateIdCache = new ConcurrentHashMap<>();
    private final Map<String, ItemStack> itemStackCache = new ConcurrentHashMap<>();
    private final Map<String, Component> textCache = new ConcurrentHashMap<>();

    public PacketEventsDisplayBridge(PacketEventsLifecycleGuard lifecycleGuard) {
        this(lifecycleGuard, Bukkit::getPlayer);
    }

    public PacketEventsDisplayBridge(
            PacketEventsLifecycleGuard lifecycleGuard,
            Function<UUID, Player> playerLookup
    ) {
        this.lifecycleGuard = lifecycleGuard;
        this.playerLookup = playerLookup;
    }

    @Override
    public boolean isReady() {
        return lifecycleGuard.isReady();
    }

    @Override
    public void spawnDisplay(UUID viewerId, PacketDisplayHandle handle) {
        if (!isReady() || viewerId == null || handle == null) {
            return;
        }
        Player viewer = playerLookup.apply(viewerId);
        if (viewer == null || !viewer.isOnline()) {
            return;
        }
        PacketEventsAPI<?> api = PacketEvents.getAPI();
        if (api == null || !api.isInitialized()) {
            return;
        }
        EntityType entityType = toEntityType(handle.spec().kind());
        WrapperPlayServerSpawnEntity spawnPacket = new WrapperPlayServerSpawnEntity(
                handle.entityId(),
                Optional.of(handle.entityUuid()),
                entityType,
                new Vector3d(handle.x(), handle.y(), handle.z()),
                handle.pitch(),
                handle.yaw(),
                handle.yaw(),
                0,
                Optional.empty()
        );
        api.getPlayerManager().sendPacket(viewer, spawnPacket);
        updateMetadataInternal(api, viewer, handle, true);
    }

    @Override
    public void updateMetadata(UUID viewerId, PacketDisplayHandle handle, boolean includeStaticSpec) {
        if (!isReady() || viewerId == null || handle == null) {
            return;
        }
        Player viewer = playerLookup.apply(viewerId);
        if (viewer == null || !viewer.isOnline()) {
            return;
        }
        PacketEventsAPI<?> api = PacketEvents.getAPI();
        if (api == null || !api.isInitialized()) {
            return;
        }
        updateMetadataInternal(api, viewer, handle, includeStaticSpec);
    }

    private void updateMetadataInternal(
            PacketEventsAPI<?> api,
            Player viewer,
            PacketDisplayHandle handle,
            boolean includeStaticSpec
    ) {
        DisplayTransform t = handle.transform();
        t.sanitize();

        List<EntityData<?>> data = new ArrayList<>(includeStaticSpec ? 18 : 10);

        byte flags = t.glowing ? (byte) 0x40 : (byte) 0x00;
        data.add(new EntityData<>(IDX_ENTITY_FLAGS, EntityDataTypes.BYTE, flags));
        data.add(new EntityData<>(IDX_INTERPOLATION_DELAY, EntityDataTypes.INT, t.interpolationDelay));
        data.add(new EntityData<>(IDX_TRANSFORMATION_DURATION, EntityDataTypes.INT, t.transformationDuration));
        data.add(new EntityData<>(IDX_POS_ROT_DURATION, EntityDataTypes.INT, t.posRotDuration));
        data.add(new EntityData<>(IDX_TRANSLATION, EntityDataTypes.VECTOR3F,
                new Vector3f(t.translation.x, t.translation.y, t.translation.z)));
        data.add(new EntityData<>(IDX_SCALE, EntityDataTypes.VECTOR3F,
                new Vector3f(t.scale.x, t.scale.y, t.scale.z)));
        data.add(new EntityData<>(IDX_LEFT_ROTATION, EntityDataTypes.QUATERNION,
                new Quaternion4f(t.leftRotation.x, t.leftRotation.y, t.leftRotation.z, t.leftRotation.w)));
        data.add(new EntityData<>(IDX_RIGHT_ROTATION, EntityDataTypes.QUATERNION,
                new Quaternion4f(t.rightRotation.x, t.rightRotation.y, t.rightRotation.z, t.rightRotation.w)));

        if (includeStaticSpec) {
            DisplaySpec spec = handle.spec();
            data.add(new EntityData<>(IDX_BILLBOARD, EntityDataTypes.BYTE, t.billboard));
            data.add(new EntityData<>(IDX_BRIGHTNESS, EntityDataTypes.INT, t.brightnessOverride));
            data.add(new EntityData<>(IDX_VIEW_RANGE, EntityDataTypes.FLOAT, t.viewRange));
            data.add(new EntityData<>(IDX_SHADOW_RADIUS, EntityDataTypes.FLOAT, t.shadowRadius));
            if (t.glowColorOverride >= 0) {
                data.add(new EntityData<>(IDX_GLOW_COLOR_OVERRIDE, EntityDataTypes.INT, t.glowColorOverride));
            }
            ClientVersion clientVersion = resolveClientVersion(api, viewer);
            switch (spec.kind()) {
                case BLOCK_DISPLAY -> {
                    int blockGlobalId = resolveBlockStateGlobalId(clientVersion, spec.materialKey());
                    data.add(new EntityData<>(IDX_BLOCK_STATE, EntityDataTypes.BLOCK_STATE, blockGlobalId));
                }
                case ITEM_DISPLAY -> {
                    ItemStack stack = resolveItemStack(spec.materialKey());
                    data.add(new EntityData<>(IDX_ITEM_STACK, EntityDataTypes.ITEMSTACK, stack));
                    data.add(new EntityData<>(IDX_ITEM_DISPLAY_TYPE, EntityDataTypes.BYTE, spec.itemDisplayContext()));
                }
                case TEXT_DISPLAY -> {
                    Component comp = resolveText(spec.textContent());
                    data.add(new EntityData<>(IDX_TEXT_COMPONENT, EntityDataTypes.ADV_COMPONENT, comp));
                    data.add(new EntityData<>(IDX_TEXT_LINE_WIDTH, EntityDataTypes.INT, 240));
                    data.add(new EntityData<>(IDX_TEXT_BACKGROUND, EntityDataTypes.INT, spec.textBackgroundArgb()));
                    data.add(new EntityData<>(IDX_TEXT_OPACITY, EntityDataTypes.BYTE, spec.textOpacity()));
                    data.add(new EntityData<>(IDX_TEXT_STYLE_FLAGS, EntityDataTypes.BYTE, spec.textStyleFlags()));
                }
            }
        }

        WrapperPlayServerEntityMetadata metaPacket = new WrapperPlayServerEntityMetadata(handle.entityId(), data);
        api.getPlayerManager().sendPacket(viewer, metaPacket);
    }

    @Override
    public void teleportDisplay(UUID viewerId, PacketDisplayHandle handle) {
        if (!isReady() || viewerId == null || handle == null) {
            return;
        }
        Player viewer = playerLookup.apply(viewerId);
        if (viewer == null || !viewer.isOnline()) {
            return;
        }
        PacketEventsAPI<?> api = PacketEvents.getAPI();
        if (api == null || !api.isInitialized()) {
            return;
        }
        WrapperPlayServerEntityTeleport tp = new WrapperPlayServerEntityTeleport(
                handle.entityId(),
                new Vector3d(handle.x(), handle.y(), handle.z()),
                handle.yaw(),
                handle.pitch(),
                false
        );
        api.getPlayerManager().sendPacket(viewer, tp);
    }

    @Override
    public void destroyEntities(UUID viewerId, int... entityIds) {
        if (!isReady() || viewerId == null || entityIds == null || entityIds.length == 0) {
            return;
        }
        Player viewer = playerLookup.apply(viewerId);
        if (viewer == null || !viewer.isOnline()) {
            return;
        }
        PacketEventsAPI<?> api = PacketEvents.getAPI();
        if (api == null || !api.isInitialized()) {
            return;
        }
        WrapperPlayServerDestroyEntities destroy = new WrapperPlayServerDestroyEntities(entityIds);
        api.getPlayerManager().sendPacket(viewer, destroy);
    }

    @Override
    public void sendParticle(
            UUID viewerId,
            double anchorX,
            double anchorY,
            double anchorZ,
            ParticleCue cue,
            int scaledCount
    ) {
        if (!isReady() || viewerId == null || cue == null || scaledCount <= 0 || !cue.isFinite()) {
            return;
        }
        Player viewer = playerLookup.apply(viewerId);
        if (viewer == null || !viewer.isOnline()) {
            return;
        }
        PacketEventsAPI<?> api = PacketEvents.getAPI();
        if (api == null || !api.isInitialized()) {
            return;
        }
        Particle<?> particle = toPacketParticle(cue);
        WrapperPlayServerParticle packet = new WrapperPlayServerParticle(
                particle,
                true,
                new Vector3d(anchorX + cue.offsetX, anchorY + cue.offsetY, anchorZ + cue.offsetZ),
                new Vector3f(cue.spreadX, cue.spreadY, cue.spreadZ),
                cue.speed,
                scaledCount
        );
        api.getPlayerManager().sendPacket(viewer, packet);
    }

    private static EntityType toEntityType(DisplayKind kind) {
        return switch (kind) {
            case BLOCK_DISPLAY -> EntityTypes.BLOCK_DISPLAY;
            case ITEM_DISPLAY -> EntityTypes.ITEM_DISPLAY;
            case TEXT_DISPLAY -> EntityTypes.TEXT_DISPLAY;
        };
    }

    private ClientVersion resolveClientVersion(PacketEventsAPI<?> api, Player viewer) {
        try {
            ClientVersion cv = api.getPlayerManager().getClientVersion(viewer);
            return cv != null ? cv : ClientVersion.getLatest();
        } catch (Throwable ignored) {
            return ClientVersion.getLatest();
        }
    }

    private int resolveBlockStateGlobalId(ClientVersion version, String blockKey) {
        String normalized = (blockKey == null || blockKey.isEmpty()) ? "minecraft:glass" : blockKey;
        String cacheKey = version.name() + "|" + normalized;
        return blockStateIdCache.computeIfAbsent(cacheKey, k -> {
            try {
                WrappedBlockState state = WrappedBlockState.getByString(version, normalized);
                return state.getGlobalId();
            } catch (Throwable ignored) {
                try {
                    return WrappedBlockState.getByString(version, "minecraft:glass").getGlobalId();
                } catch (Throwable fallbackIgnored) {
                    return 0;
                }
            }
        });
    }

    private ItemStack resolveItemStack(String itemKey) {
        String normalized = (itemKey == null || itemKey.isEmpty()) ? "minecraft:amethyst_shard" : itemKey;
        return itemStackCache.computeIfAbsent(normalized, k -> {
            ItemType type = ItemTypes.getByName(normalized);
            if (type == null) {
                type = ItemTypes.AMETHYST_SHARD;
            }
            return ItemStack.builder().type(type).amount(1).build();
        });
    }

    private Component resolveText(String content) {
        String safe = content == null ? "" : content;
        return textCache.computeIfAbsent(safe, LEGACY::deserialize);
    }

    private static Particle<?> toPacketParticle(ParticleCue cue) {
        if (cue.kind == ParticleCue.Kind.DUST) {
            float scale = Math.max(0.2f, Math.min(4.0f, cue.dustScale));
            return new Particle<>(ParticleTypes.DUST, new ParticleDustData(scale, new Color(cue.rgbHex)));
        }
        ParticleType<?> type = switch (cue.kind) {
            case END_ROD -> ParticleTypes.END_ROD;
            case SOUL_FIRE_FLAME -> ParticleTypes.SOUL_FIRE_FLAME;
            case SCULK_SOUL -> ParticleTypes.SCULK_SOUL;
            case FLAME -> ParticleTypes.FLAME;
            case SMALL_FLAME -> ParticleTypes.SMALL_FLAME;
            case SNOWFLAKE -> ParticleTypes.SNOWFLAKE;
            case REVERSE_PORTAL -> ParticleTypes.REVERSE_PORTAL;
            case PORTAL -> ParticleTypes.PORTAL;
            case ELECTRIC_SPARK -> ParticleTypes.ELECTRIC_SPARK;
            case WITCH -> ParticleTypes.WITCH;
            case CRIMSON_SPORE -> ParticleTypes.CRIMSON_SPORE;
            case WARPED_SPORE -> ParticleTypes.WARPED_SPORE;
            case WHITE_ASH -> ParticleTypes.WHITE_ASH;
            case GLOW -> ParticleTypes.GLOW;
            case FIREWORK -> ParticleTypes.FIREWORK;
            case ENCHANT -> ParticleTypes.ENCHANT;
            case CRIT -> ParticleTypes.CRIT;
            case CLOUD -> ParticleTypes.CLOUD;
            case SONIC_BOOM -> ParticleTypes.SONIC_BOOM;
            case DUST -> ParticleTypes.END_ROD;
        };
        return new Particle<>(type);
    }
}
