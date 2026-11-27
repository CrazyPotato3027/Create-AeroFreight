// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightAdvancements;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerPlatformSyncPayload;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.PlayerStationAnnouncementConfig;
import cn.blockforge.generated.createareofreight.RouteStationData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** 后方专用货运平台菜单，只显示地图认领、编组设置和解除登记。 */
public final class PlayerPlatformMenu extends AbstractContainerMenu {
    public static final int MAP_RADIUS = PlayerStationData.PLATFORM_SCAN_RADIUS;
    public static final int MAP_SIZE = MAP_RADIUS * 2 + 1;
    public static final int EDIT_LINES_BUTTON = 3300;
    public static final int TOGGLE_ROUTE_VISIBILITY_BUTTON = 3301;
    public static final int GROUP_GENERATION_BUTTON_BASE = 3000;
    public static final int GROUP_SUBMISSION_BUTTON_BASE = 3100;
    public static final int GROUP_DELETE_BUTTON_BASE = 3200;
    private static final int MAX_GROUPS = 32;
    private final ContainerLevelAccess access;
    private final BlockPos stationPos;
    private final Level level;
    private List<PlayerStationData.PlatformView> platforms;
    private List<PlayerStationData.GroupView> groups;
    private int radius;
    private int registeredPlatformCount;
    private int snapshotVersion;
    private String announcement;
    private boolean showLikes;
    private boolean showDeliveries;
    private int announcementMaxLength;
    private final boolean ownerView;
    private boolean publicRouteCore;

    public PlayerPlatformMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, buffer.readBlockPos(), readPlatforms(buffer), readGroups(buffer),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readUtf(1_200), buffer.readVarInt(),
                buffer.readBoolean(), inventory.player.level());
        showLikes = buffer.readBoolean();
        showDeliveries = buffer.readBoolean();
    }

    private PlayerPlatformMenu(int containerId, Inventory inventory, BlockPos stationPos,
                               List<PlayerStationData.PlatformView> platforms,
                               List<PlayerStationData.GroupView> groups, int radius, int registeredPlatformCount,
                               String announcement, int announcementMaxLength, boolean ownerView, Level level) {
        super(GeneratedMod.PLAYER_PLATFORM_MENU.get(), containerId);
        this.stationPos = stationPos.immutable();
        this.level = level;
        this.access = ContainerLevelAccess.create(level, stationPos);
        this.platforms = List.copyOf(platforms);
        this.groups = List.copyOf(groups);
        this.radius = radius;
        this.registeredPlatformCount = Math.max(0, Math.min(PlayerStationData.MAX_REGISTERED_PLATFORMS, registeredPlatformCount));
        this.announcement = announcement == null ? "" : announcement;
        this.announcementMaxLength = Math.max(0, Math.min(PlayerStationAnnouncementConfig.ABSOLUTE_MAX_LENGTH,
                announcementMaxLength));
        this.ownerView = ownerView;
        addDataSlot(new DataSlot() {
            @Override public int get() {
                if (level instanceof net.minecraft.server.level.ServerLevel serverLevel)
                    return PlayerStationData.get(serverLevel).isPublicRouteStation(PlayerPlatformMenu.this.stationPos) ? 1 : 0;
                return publicRouteCore ? 1 : 0;
            }

            @Override public void set(int value) { publicRouteCore = value != 0; }
        });
    }

    public static PlayerPlatformMenu server(int containerId, Inventory inventory, Level level, BlockPos pos) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
            throw new IllegalStateException("Server level required");
        }
        PlayerStationData data = PlayerStationData.get(serverLevel);
        if (!canManage(data, pos, inventory.player)) {
            throw new IllegalStateException("Owner or administrator required");
        }
        return create(containerId, inventory, serverLevel, pos);
    }

    private static PlayerPlatformMenu create(int id, Inventory inventory,
                                              net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        PlayerStationData data = PlayerStationData.get(level);
        PlayerPlatformMenu menu = new PlayerPlatformMenu(id, inventory, pos, data.platformsAt(level, pos), data.groupsAt(pos),
                data.radius(pos), data.registeredPlatformCount(pos), data.announcementAt(pos),
                PlayerStationAnnouncementConfig.maxLength(), data.isOwner(pos, inventory.player.getUUID()), level);
        menu.showLikes = data.showAnnouncementLikes(pos);
        menu.showDeliveries = data.showAnnouncementDeliveries(pos);
        return menu;
    }

    public static void writeExtraData(RegistryFriendlyByteBuf buffer, Level level, BlockPos pos, Player player) {
        var data = PlayerStationData.get((net.minecraft.server.level.ServerLevel) level);
        buffer.writeBlockPos(pos);
        writeSnapshot(buffer, data, pos, (net.minecraft.server.level.ServerLevel) level);
        buffer.writeBoolean(data.isOwner(pos, player.getUUID()));
        buffer.writeBoolean(data.showAnnouncementLikes(pos));
        buffer.writeBoolean(data.showAnnouncementDeliveries(pos));
    }

    private static void writeSnapshot(RegistryFriendlyByteBuf buffer, PlayerStationData data, BlockPos pos,
                                      net.minecraft.server.level.ServerLevel level) {
        List<PlayerStationData.PlatformView> platforms = data.platformsAt(level, pos);
        buffer.writeVarInt(platforms.size());
        for (var platform : platforms) {
            buffer.writeVarInt(platform.number());
            buffer.writeVarInt(platform.claimStatus());
            buffer.writeBoolean(platform.generate());
            buffer.writeBoolean(platform.submit());
            buffer.writeVarInt(platform.groupId());
            buffer.writeVarInt(platform.positions().size());
            for (BlockPos platformPos : platform.positions()) buffer.writeBlockPos(platformPos);
        }
        List<PlayerStationData.GroupView> groups = data.groupsAt(pos);
        buffer.writeVarInt(groups.size());
        for (var group : groups) {
            buffer.writeVarInt(group.id());
            buffer.writeUtf(group.name(), 24);
            buffer.writeVarInt(group.minX());
            buffer.writeVarInt(group.minZ());
            buffer.writeVarInt(group.maxX());
            buffer.writeVarInt(group.maxZ());
            buffer.writeBoolean(group.generate());
            buffer.writeBoolean(group.submit());
            buffer.writeVarInt(group.size());
            buffer.writeBoolean(group.defaultName());
        }
        buffer.writeVarInt(data.radius(pos));
        buffer.writeVarInt(data.registeredPlatformCount(pos));
        buffer.writeUtf(data.announcementAt(pos), 1_200);
        buffer.writeVarInt(PlayerStationAnnouncementConfig.maxLength());
    }

    private static List<PlayerStationData.PlatformView> readPlatforms(RegistryFriendlyByteBuf buffer) {
        int count = Math.min(buffer.readVarInt(), PlayerStationData.MAX_PLATFORMS);
        List<PlayerStationData.PlatformView> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int number = buffer.readVarInt();
            int claimStatus = buffer.readVarInt();
            boolean generate = buffer.readBoolean();
            boolean submit = buffer.readBoolean();
            int groupId = buffer.readVarInt();
            int positionCount = Math.min(buffer.readVarInt(), 10000);
            List<BlockPos> positions = new ArrayList<>();
            for (int j = 0; j < positionCount; j++) positions.add(buffer.readBlockPos());
            if (!positions.isEmpty()) {
                result.add(new PlayerStationData.PlatformView(positions.get(0), number, generate, submit, groupId, claimStatus, positions));
            }
        }
        return result;
    }

    private static List<PlayerStationData.GroupView> readGroups(RegistryFriendlyByteBuf buffer) {
        int count = Math.min(buffer.readVarInt(), MAX_GROUPS);
        List<PlayerStationData.GroupView> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            result.add(new PlayerStationData.GroupView(buffer.readVarInt(), buffer.readUtf(24),
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                    buffer.readBoolean(), buffer.readBoolean(), buffer.readVarInt(), buffer.readBoolean()));
        }
        return result;
    }

    public BlockPos stationPos() { return stationPos; }
    public List<PlayerStationData.PlatformView> platforms() { return platforms; }
    public List<PlayerStationData.GroupView> groups() { return groups; }
    public int radius() { return radius; }
    public int registeredPlatformCount() { return registeredPlatformCount; }
    public int snapshotVersion() { return snapshotVersion; }
    public String announcement() { return announcement; }
    public boolean showAnnouncementLikes() { return showLikes; }
    public boolean showAnnouncementDeliveries() { return showDeliveries; }
    public int announcementMaxLength() { return announcementMaxLength; }
    public boolean ownerView() { return ownerView; }
    public boolean publicRouteCore() { return publicRouteCore; }

    public boolean canManage(Player player) {
        return player != null && (!(player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel)
                || canManage(PlayerStationData.get(serverLevel), stationPos, player));
    }

    private static boolean canManage(PlayerStationData data, BlockPos stationPos, Player player) {
        return data.isOwner(stationPos, player.getUUID())
                || player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && serverPlayer.hasPermissions(2);
    }

    public void updateSnapshot(CompoundTag snapshot) {
        List<PlayerStationData.PlatformView> updatedPlatforms = new ArrayList<>();
        net.minecraft.nbt.ListTag platformTags = snapshot.getList("Platforms", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < platformTags.size() && i < PlayerStationData.MAX_PLATFORMS; i++) {
            CompoundTag tag = platformTags.getCompound(i);
            List<BlockPos> positions = new ArrayList<>();
            net.minecraft.nbt.ListTag positionTags = tag.getList("Positions", net.minecraft.nbt.Tag.TAG_COMPOUND);
            for (int j = 0; j < positionTags.size() && j < 10000; j++) {
                CompoundTag positionTag = positionTags.getCompound(j);
                positions.add(new BlockPos(positionTag.getInt("X"), positionTag.getInt("Y"), positionTag.getInt("Z")));
            }
            if (!positions.isEmpty()) {
                updatedPlatforms.add(new PlayerStationData.PlatformView(positions.get(0), tag.getInt("Number"),
                        tag.getBoolean("Generate"), tag.getBoolean("Submit"), tag.getInt("GroupId"),
                        tag.getInt("ClaimStatus"), positions));
            }
        }
        List<PlayerStationData.GroupView> updatedGroups = new ArrayList<>();
        net.minecraft.nbt.ListTag groupTags = snapshot.getList("Groups", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < groupTags.size() && i < MAX_GROUPS; i++) {
            CompoundTag tag = groupTags.getCompound(i);
            int size = (int) updatedPlatforms.stream().filter(platform -> platform.groupId() == tag.getInt("Id")).count();
            updatedGroups.add(new PlayerStationData.GroupView(tag.getInt("Id"), tag.getString("Name"),
                    tag.getInt("MinX"), tag.getInt("MinZ"), tag.getInt("MaxX"), tag.getInt("MaxZ"),
                    tag.getBoolean("Generate"), tag.getBoolean("Submit"), size,
                    tag.contains("DefaultName", net.minecraft.nbt.Tag.TAG_BYTE) ? tag.getBoolean("DefaultName")
                            : tag.getString("Name").matches("平台[1-9][0-9]*|编组 [1-9][0-9]*")));
        }
        this.platforms = List.copyOf(updatedPlatforms);
        this.groups = List.copyOf(updatedGroups);
        this.radius = PlayerStationData.PLATFORM_SCAN_RADIUS;
        this.registeredPlatformCount = Math.max(0, Math.min(PlayerStationData.MAX_REGISTERED_PLATFORMS,
                snapshot.getInt("RegisteredCount")));
        this.announcement = snapshot.getString("Announcement");
        this.showLikes = snapshot.getBoolean("ShowLikes");
        this.showDeliveries = snapshot.getBoolean("ShowDeliveries");
        this.announcementMaxLength = Math.max(0, Math.min(PlayerStationAnnouncementConfig.ABSOLUTE_MAX_LENGTH,
                snapshot.getInt("AnnouncementMaxLength")));
        this.snapshotVersion++;
    }

    private void sync(net.minecraft.server.level.ServerPlayer player) {
        if (player.containerMenu == this) {
            PacketDistributor.sendToPlayer(player,
                    new PlayerPlatformSyncPayload(stationPos, PlayerStationData.get((net.minecraft.server.level.ServerLevel) level)
                            .platformSnapshot((net.minecraft.server.level.ServerLevel) level, stationPos)));
        }
    }

    public static void syncOpenMenu(net.minecraft.server.level.ServerPlayer player, BlockPos stationPos) {
        if (player.containerMenu instanceof PlayerPlatformMenu menu && menu.stationPos.equals(stationPos)) {
            menu.sync(player);
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)
                || !(player.level() instanceof net.minecraft.server.level.ServerLevel level)) return false;
        PlayerStationData data = PlayerStationData.get(level);
        if (!canManage(data, stationPos, player)) return false;
        if (id == TOGGLE_ROUTE_VISIBILITY_BUTTON) {
            if (!level.hasChunkAt(stationPos) || !stillValid(player)
                    || !RouteDispatchStationBlock.isPlayerDedicatedLineStation(level.getBlockState(stationPos))
                    || data.routeStationId(stationPos) == null) return false;
            data.toggleChannel(stationPos);
            RouteStationData.get(level).stationVisibilityChanged();
            broadcastChanges();
            return true;
        }
        if (id == EDIT_LINES_BUTTON) {
            if (!stillValid(player) || !RouteDispatchStationBlock.isPlayerDedicatedLineStation(level.getBlockState(stationPos))) return false;
            RouteDispatchStationMenu.open(serverPlayer, stationPos, false, true);
            return true;
        }
        if (id == 901) {
            int scanned = data.scanPlatforms(level, stationPos);
            if (scanned < 0) {
                player.displayClientMessage(Component.translatable(
                        "message.create_aerofreight.platform_scan_chunks_unloaded").withStyle(ChatFormatting.RED), false);
                return true;
            }
            sync(serverPlayer);
            return true;
        }
        if (id == 904) {
            serverPlayer.closeContainer();
            return true;
        }
        if (id == 950) {
            if (data.routeStationId(stationPos) == null && data.isOwner(stationPos, player.getUUID())) {
                PlayerDispatchStationBlock.openMenu(serverPlayer, stationPos, PlayerDispatchStationMenu.MODE_FRIENDS);
            }
            return true;
        }
        if (id >= 905 && id < 905 + PlayerStationData.MAX_PLATFORMS) {
            data.unregisterPlatform(stationPos, id - 904);
            sync(serverPlayer);
            return true;
        }
        // 20000 + 平台列表索引：地图双击一个未编组平台时创建独立编组。
        if (id >= 20000 && id < 20000 + PlayerStationData.MAX_PLATFORMS) {
            int platformIndex = id - 20000;
            if (data.claimPlatformAtIndex(level, stationPos, platformIndex)) {
                FreightAdvancements.trigger(serverPlayer, FreightAdvancements.Action.CLAIM_PLATFORM);
            } else {
                if (data.registeredPlatformCount(stationPos) >= PlayerStationData.MAX_REGISTERED_PLATFORMS) {
                    serverPlayer.displayClientMessage(Component.translatable("message.create_aerofreight.platform_limit",
                            PlayerStationData.MAX_REGISTERED_PLATFORMS), false);
                } else if (platformIndex >= 0 && platformIndex < data.platformsAt(level, stationPos).size()
                        && data.platformsAt(level, stationPos).get(platformIndex).claimStatus() == 2) {
                    serverPlayer.displayClientMessage(Component.translatable("message.create_aerofreight.platform_registered_elsewhere"), false);
                }
            }
            sync(serverPlayer);
            return true;
        }
        if (id >= GROUP_GENERATION_BUTTON_BASE && id < GROUP_GENERATION_BUTTON_BASE + MAX_GROUPS) {
            data.toggleGroupGeneration(stationPos, id - GROUP_GENERATION_BUTTON_BASE);
            sync(serverPlayer);
            return true;
        }
        if (id >= GROUP_SUBMISSION_BUTTON_BASE && id < GROUP_SUBMISSION_BUTTON_BASE + MAX_GROUPS) {
            data.toggleGroupSubmission(stationPos, id - GROUP_SUBMISSION_BUTTON_BASE);
            sync(serverPlayer);
            return true;
        }
        if (id >= GROUP_DELETE_BUTTON_BASE && id < GROUP_DELETE_BUTTON_BASE + MAX_GROUPS) {
            data.unclaimPlatformGroup(stationPos, id - GROUP_DELETE_BUTTON_BASE);
            sync(serverPlayer);
            return true;
        }
        return false;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player player) {
        return RouteDispatchStationBlock.isPlayerStation(player.level().getBlockState(stationPos))
                && player.distanceToSqr(stationPos.getX() + .5, stationPos.getY() + .5, stationPos.getZ() + .5) <= 64.0
                && (!(player.level() instanceof net.minecraft.server.level.ServerLevel level)
                || canManage(PlayerStationData.get(level), stationPos, player));
    }
}
