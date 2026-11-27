// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.PlayerStationData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/** Exercises real persisted platform geometry and pending-order cleanup without loading any chunks. */
public final class ReceivingPlatformRegression {
    private static final BlockPos SOURCE = new BlockPos(0, 64, 0);
    private static final BlockPos TARGET = new BlockPos(1000, 64, 0);
    private static final BlockPos WILD = new BlockPos(1500, 64, 0);

    public static void main(String[] args) throws Exception {
        checkReceivingGeometry();
        checkPendingOrders();
        checkIntegration(args.length == 0 ? Path.of(".") : Path.of(args[0]));
        System.out.println("Receiving platform regression passed: geometry, submission flags, pending cleanup and route/acceptance guards.");
    }

    private static void checkReceivingGeometry() {
        require(!data(station(TARGET)).hasReceivingPlatformForCargo(TARGET, 1, 1),
                "a station without platforms must not receive orders");
        require(!data(station(TARGET, platform(2, 3, 0, true, true)))
                        .hasReceivingPlatformForCargo(TARGET, 2, 3),
                "scanned but unclaimed platforms must not count");
        PlayerStationData receiveOnly = data(station(TARGET, platform(2, 3, 1, false, true)));
        require(receiveOnly.hasReceivingPlatformForCargo(TARGET, 2, 3)
                        && !receiveOnly.hasPlatformForCargo(TARGET, -1, 2, 3),
                "receiving must be independent of the generation switch");
        require(!receiveOnly.hasReceivingPlatformForCargo(TARGET, 3, 5)
                        && !receiveOnly.hasReceivingPlatformForCargo(TARGET, 0, 1),
                "undersized and invalid cargo footprints must be rejected");
        require(!data(station(TARGET, platform(2, 3, 1, true, false)))
                        .hasReceivingPlatformForCargo(TARGET, 2, 3),
                "generation-only platforms cannot receive cargo");
        CompoundTag disabled = station(TARGET, platform(2, 3, 1, true, true));
        disabled.putBoolean("Submit", false);
        require(!data(disabled).hasReceivingPlatformForCargo(TARGET, 2, 3),
                "station-level submission must also be enabled");
        CompoundTag irregular = platform(2, 3, 1, false, true);
        irregular.getList("Positions", 10).remove(2);
        require(!data(station(TARGET, irregular)).hasReceivingPlatformForCargo(TARGET, 2, 3),
                "a bounding box with a missing floor block cannot fit the full footprint");
        require(!data(station(TARGET, platform(1, 3, 1, false, true), platform(1, 3, 2, false, true)))
                        .hasReceivingPlatformForCargo(TARGET, 2, 3),
                "separate platforms must not be combined to fit one cargo");
    }

    private static void checkPendingOrders() throws Exception {
        CompoundTag source = station(SOURCE);
        ListTag orders = new ListTag();
        orders.add(order("small", TARGET, 2, 3, false));
        orders.add(order("large-friend", TARGET, 3, 5, true));
        orders.add(order("wild", WILD, 3, 5, false));
        source.put("Orders", orders);
        PlayerStationData stations = data(source, station(TARGET, platform(2, 3, 1, false, true)));
        List<PlayerStationData.StationOrderView> originalSnapshot = stations.ordersAt(SOURCE, 0);
        require(prune(stations), "startup must prune legacy orders whose player destination is undersized");
        require(ids(stations).equals(List.of("small", "wild")),
                "a suitable player destination and unloaded theoretical wild destination must be retained");
        require(originalSnapshot.size() == 3 && originalSnapshot.get(1).id().equals("large-friend"),
                "old client snapshots must remain distinguishable from the shifted server list");
        require(!prune(stations), "processed change records must be released and idle cleanup must do no work");
        require(stations.toggleGroupSubmission(TARGET, 1), "the receiving switch must be editable");
        require(prune(stations) && ids(stations).equals(List.of("wild")),
                "disabling receiving must remove affected pending orders without touching wild orders");

        source.put("Orders", new ListTag());
        source.getList("Orders", 10).add(order("friend", TARGET, 2, 3, true));
        stations = data(source, station(TARGET, platform(2, 3, 1, false, true)));
        require(!prune(stations), "valid receiving-only destinations must survive a reload");
        stations.unclaimPlatformGroup(TARGET, 1);
        require(prune(stations) && ids(stations).isEmpty(),
                "unclaiming the last platform must invalidate friend orders too");

        stations = data(source, station(TARGET, platform(2, 3, 1, false, true)));
        prune(stations);
        stations.toggleChannel(TARGET);
        require(prune(stations) && ids(stations).isEmpty(),
                "closing the freight channel must invalidate pending deliveries");

        stations = data(source, station(TARGET, platform(2, 3, 1, false, true)));
        prune(stations);
        stations.toggleChannel(TARGET);
        stations.toggleChannel(TARGET);
        require(!prune(stations) && ids(stations).equals(List.of("friend")),
                "batched changes must evaluate the final state and retain recovered destinations");

        stations = data(source, station(TARGET));
        require(prune(stations) && ids(stations).isEmpty(),
                "old saved pending orders to unclaimed stations must be removed even without a loaded world");
    }

    private static void checkIntegration(Path root) throws Exception {
        Path pkg = root.resolve("src/main/java/cn/blockforge/generated/createareofreight");
        String data = Files.readString(pkg.resolve("PlayerStationData.java"));
        String block = Files.readString(pkg.resolve("block/PlayerDispatchStationBlock.java"));
        String menu = Files.readString(pkg.resolve("block/PlayerDispatchStationMenu.java"));
        require(!data.contains("chooseOrderDestination(ServerLevel level, StationRecord source)"),
                "ordinary templates must not have a dimensionless destination-selection bypass");
        require(data.contains("chooseOrderDestination(level, source, cargoWidth, cargoLength)")
                        && data.contains("hasReceivingPlatformForCargo(target.position, cargoWidth, cargoLength)"),
                "normal, friend, special and modifier routes must use the receiving-platform capacity check");
        int gate = block.indexOf("data.isOrderDestinationAvailable(level, selected.order())");
        require(gate >= 0 && gate < block.indexOf("data.generationPlacementModifier"),
                "destination must be revalidated before generating any physical cargo");
        require(menu.contains("!current.id().equals(snapshot.id())")
                        && menu.contains("current.order().createdAt() != snapshot.order().createdAt()"),
                "stale menu indices must not accept a different order after background cleanup");
        String cleanup = data.substring(data.indexOf("private boolean pruneUnreceivableOrders()"),
                data.indexOf("/** 从已登记平台的几何容量"));
        require(!cleanup.contains("getBlockState") && !cleanup.contains("activeOrders")
                        && cleanup.contains("receivingPlatformChanges.clear()"),
                "cleanup must neither load chunks nor modify accepted orders, and must release change records");
        require(data.contains("platformChunksLoaded(level, platform)")
                        && data.contains("changed |= pruneUnreceivableOrders()"),
                "integrity checks must keep their unloaded-chunk guard and trigger pending cleanup");
    }

    private static List<String> ids(PlayerStationData data) {
        return data.ordersAt(SOURCE, 0).stream().map(PlayerStationData.StationOrderView::id).toList();
    }

    private static boolean prune(PlayerStationData data) throws Exception {
        Method method = PlayerStationData.class.getDeclaredMethod("pruneUnreceivableOrders");
        method.setAccessible(true);
        return (boolean) method.invoke(data);
    }

    private static PlayerStationData data(CompoundTag... stations) {
        CompoundTag saved = new CompoundTag();
        ListTag list = new ListTag();
        for (CompoundTag station : stations) list.add(station);
        saved.put("Stations", list);
        return PlayerStationData.load(saved, null);
    }

    private static CompoundTag station(BlockPos pos, CompoundTag... platforms) {
        CompoundTag station = position(pos);
        station.putUUID("Owner", new UUID(0, pos.getX()));
        station.putBoolean("Generate", true);
        station.putBoolean("Submit", true);
        station.putBoolean("ChannelOpen", true);
        ListTag list = new ListTag();
        ListTag groups = new ListTag();
        for (CompoundTag platform : platforms) {
            list.add(platform);
            int id = platform.getInt("GroupId");
            if (id <= 0) continue;
            CompoundTag group = new CompoundTag();
            group.putInt("Id", id);
            group.putBoolean("Generate", platform.getBoolean("Generate"));
            group.putBoolean("Submit", platform.getBoolean("Submit"));
            groups.add(group);
        }
        station.put("Platforms", list);
        station.put("Groups", groups);
        return station;
    }

    private static CompoundTag platform(int width, int length, int group, boolean generate, boolean submit) {
        CompoundTag platform = new CompoundTag();
        platform.putInt("GroupId", group);
        platform.putInt("ClaimSequence", group);
        platform.putBoolean("Generate", generate);
        platform.putBoolean("Submit", submit);
        ListTag positions = new ListTag();
        for (int x = 0; x < width; x++) for (int z = 0; z < length; z++) {
            positions.add(position(TARGET.below().offset(group * 5 + x, 0, z)));
        }
        platform.put("Positions", positions);
        return platform;
    }

    private static CompoundTag order(String id, BlockPos destination, int width, int length, boolean friend) {
        CompoundTag order = new CompoundTag();
        order.putString("Id", id);
        order.putString("CargoType", "农产");
        order.putInt("Width", width);
        order.putInt("Height", 3);
        order.putInt("Length", length);
        order.putInt("DistanceBlocks", 1000);
        order.putBoolean("FriendOrder", friend);
        order.putInt("DestinationX", destination.getX());
        order.putInt("DestinationY", destination.getY());
        order.putInt("DestinationZ", destination.getZ());
        return order;
    }

    private static CompoundTag position(BlockPos pos) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("X", pos.getX());
        tag.putInt("Y", pos.getY());
        tag.putInt("Z", pos.getZ());
        return tag;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
