// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.FreightGameplayConfig;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.RouteStationData;
import cn.blockforge.generated.createareofreight.application.cargo.PhysicalCargoService;
import cn.blockforge.generated.createareofreight.application.order.OrderRefillClock;
import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@GameTestHolder("create_aerofreight")
@PrefixGameTestTemplate(false)
public final class RouteStationGameTests {
    private RouteStationGameTests() {}

    @GameTest(template = "empty", batch = "route_station_placement", timeoutTicks = 20)
    public static void routeCoreFacesThePlacersPosition(GameTestHelper helper) {
        var level = helper.getLevel();
        var placer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "RoutePlacementTest"));
        var core = GeneratedMod.ROUTE_DISPATCH_STATION.get();
        BlockPos support = helper.absolutePos(new BlockPos(1, 4, 1));
        BlockPos pos = support.above();
        level.setBlock(support, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        var hit = new BlockHitResult(Vec3.atCenterOf(support).add(0, 0.5D, 0), Direction.UP, support, false);
        var stack = GeneratedMod.ROUTE_DISPATCH_STATION_ITEM.toStack();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            placer.setPos(pos.getX() + 0.5D + 2 * side.getStepX(), pos.getY(), pos.getZ() + 0.5D + 2 * side.getStepZ());
            placer.setYRot(side.getClockWise().toYRot());
            var context = new BlockPlaceContext(placer, InteractionHand.MAIN_HAND, stack, hit);
            helper.assertValueEqual(context.getClickedPos(), pos, "The placement context must target the core position");
            helper.assertValueEqual(core.getStateForPlacement(context).getValue(BlockStateProperties.HORIZONTAL_FACING), side,
                    "The station front should face the player's side even when their viewing direction differs");
        }
        placer.setPos(pos.getX() + 0.5D, pos.getY() + 2, pos.getZ() + 0.5D);
        placer.setYRot(Direction.SOUTH.toYRot());
        var context = new BlockPlaceContext(placer, InteractionHand.MAIN_HAND, stack, hit);
        helper.assertValueEqual(core.getStateForPlacement(context).getValue(BlockStateProperties.HORIZONTAL_FACING), Direction.NORTH,
                "Placement from directly above uses the opposite viewing direction");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "route_station_refill", timeoutTicks = 20)
    public static void refillCountsMissedPeriodsAndCapsOldBacklog(GameTestHelper helper) {
        var clock = new OrderRefillClock();
        clock.accrue(1000, 100, 10, 8);
        helper.assertTrue(clock.canAttempt(1000), "Legacy schedule should allow one normal update");
        clock.attempted(1000, true, 30);
        helper.assertFalse(clock.canAttempt(1000), "Legacy schedule incorrectly accrued historical backlog");
        var save = new CompoundTag();
        clock.save(save);
        clock = new OrderRefillClock();
        clock.load(save);
        clock.accrue(71000, 100, 0, 3);
        for (int i = 0; i < 3; i++) {
            helper.assertTrue(clock.canAttempt(71000), "A vacancy did not accrue its refill credit");
            clock.attempted(71000, true, 30);
        }
        helper.assertFalse(clock.canAttempt(71000), "Long unload exceeded the vacancies");
        clock.accrue(71100, 100, 0, 3);
        clock.attempted(71100, false, 30);
        helper.assertFalse(clock.canAttempt(71129), "Failed generation bypassed the retry delay");
        helper.assertTrue(clock.canAttempt(71130), "Retry lost the credit for an unfilled offer");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "route_station_orders", timeoutTicks = 100)
    public static void routePoolsUseSubsequentStopsAndFreezeAcceptedPath(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos start = helper.absolutePos(new BlockPos(1, 6, 1));
        BlockPos middle = start.east(12).north(4);
        BlockPos end = start.east(20).south(5);
        var routeOwner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "RouteOwnerTest"));
        var carrier = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "RouteCarrierTest"));
        var stations = PlayerStationData.get(level);
        var routes = RouteStationData.get(level);
        int oldMin = FreightGameplayConfig.ROUTE_MIN_LEG_DISTANCE.get();
        var oldTemplates = FreightGameplayConfig.ROUTE_ORDERS.get();
        Runnable cleanup = () -> {
            FreightGameplayConfig.ROUTE_MIN_LEG_DISTANCE.set(oldMin);
            FreightGameplayConfig.ROUTE_ORDERS.set(oldTemplates);
            for (BlockPos pos : List.of(start, middle, end)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(pos.south(2).below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        };
        try {
            FreightGameplayConfig.ROUTE_MIN_LEG_DISTANCE.set(1);
            FreightGameplayConfig.ROUTE_ORDERS.set(List.of(
                    "oversized_route|cargo=农产|size=5x5x11|type=normal|chance=1",
                    "test_route|cargo=农产|size=random|type=express|chance=0.000001|routeTimeSeconds=60"));
            helper.assertValueEqual(RouteStationData.templates().size(), 2, "Both eligible configuration rows must reach the template draw");
            installStation(helper, start, null);
            installStation(helper, middle, routeOwner.getUUID());
            installStation(helper, end, null);
            helper.assertTrue(stations.isOwner(middle, routeOwner.getUUID()), "Player dedicated core did not bind its placer");
            helper.assertFalse(stations.isOwner(middle, carrier.getUUID()), "A visitor became owner of a player dedicated core");
            helper.assertFalse(stations.routeStationNeedsPlatformScan(middle), "Player dedicated core queued wild auto-binding");
            helper.assertFalse(stations.isOwner(start, routeOwner.getUUID()), "Public core inherited a player's ownership");
            helper.assertTrue(stations.routeStationsIn(start.getX() - 1, start.getZ() - 1, start.getX() + 1,
                    start.getZ() + 1, 10).contains(start), "Unattached station did not appear as a map candidate");
            UUID stationId = stations.routeStationId(start);
            stations.registerRouteStation(level, start);
            var reloaded = PlayerStationData.load(stations.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            helper.assertValueEqual(reloaded.routeStationId(start), stationId, "Station ID changed on re-registration or reload");
            helper.assertTrue(reloaded.isOwner(middle, routeOwner.getUUID()), "Player dedicated core lost its owner on load");
            helper.assertValueEqual(reloaded.routeStationId(middle), stations.routeStationId(middle), "Player core ID changed on load");
            helper.assertFalse(stations.forceGenerateOrder(level, start), "A dedicated core accepted ordinary generation");
            String issue = routes.saveRoute(routeOwner, start, null, 0, "Line", List.of(start, middle, end), Set.of(), true);
            helper.assertTrue(issue == null, "Could not publish a route: " + issue);
            var def = routes.visibleAt(carrier, middle).getFirst();
            helper.assertFalse(def.canEdit(carrier), "Public routing accidentally gave edit permissions");
            int minX = start.getX() - 1, minZ = middle.getZ() - 1;
            int maxX = end.getX() + 1, maxZ = end.getZ() + 1;
            helper.assertTrue(stations.publicPlayerRouteStationsIn(minX, minZ, maxX, maxZ, 10).equals(List.of(middle)),
                    "Public player core is not visible as a standalone map pin");
            helper.assertTrue(routes.saveRoute(carrier, start, null, 0, "Shared", List.of(start, middle, end), Set.of(), true) == null,
                    "A visitor could not use a public core in a dedicated line");
            var shared = routes.visibleAt(carrier, middle).stream().filter(line -> line.owner().equals(carrier.getUUID()))
                    .findFirst().orElseThrow();
            helper.assertFalse(stations.toggleChannel(middle), "Could not make the core private");
            helper.assertTrue(routes.isWorking(level, def) && !routes.isWorking(level, shared),
                    "The owner's line should work and the shared line should pause");
            helper.assertTrue(routes.mapRoutes(level, carrier.getUUID(), true, minX, minZ, maxX, maxZ).isEmpty(),
                    "A private core leaked through a visiting player's route map");
            helper.assertTrue(stations.publicPlayerRouteStationsIn(minX, minZ, maxX, maxZ, 10).isEmpty()
                    && !stations.routeStationsIn(minX, minZ, maxX, maxZ, 10, carrier.getUUID()).contains(middle)
                    && stations.routeStationsIn(minX, minZ, maxX, maxZ, 10, routeOwner.getUUID()).contains(middle),
                    "Private station visibility did not honor station ownership");
            helper.assertValueEqual(routes.saveRoute(carrier, start, null, 0, "Invalid", List.of(start, middle, end), Set.of(), true),
                    "invalid_stops", "Server accepted a private stop on another player's new line");
            var privateReload = PlayerStationData.load(stations.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            helper.assertFalse(privateReload.isPublicRouteStation(middle), "Private setting was lost on reload");
            helper.assertTrue(stations.toggleChannel(middle) && routes.isWorking(level, shared)
                    && routes.mapRoutes(level, carrier.getUUID(), true, minX, minZ, maxX, maxZ).contains(shared),
                    "Making the station public did not restore shared service");
            helper.assertTrue(routes.delete(carrier, shared.id(), shared.revision()), "Could not remove the test line");
            helper.assertFalse(routes.delete(carrier, def.id(), def.revision()), "Visitor was able to delete route");
            helper.assertValueEqual(routes.saveRoute(routeOwner, start, def.id(), def.revision() - 1, "Changed",
                    List.of(start, middle, end), Set.of(), true), "changed", "A stale edit was accepted");
            helper.assertValueEqual(routes.saveRoute(routeOwner, start, def.id(), def.revision(), "Line",
                    List.of(start, middle, end), Set.of(UUID.randomUUID()), true), "editor_offline", "An offline editor was added");
            int cap = RouteStationData.limit();
            // Let the ordinary server ticks consume one refill credit per due pool.
            helper.runAfterDelay(cap + 5L, () -> {
                try {
                    var outbound = routes.offers(level, def.id(), middle, 1);
                    var inbound = routes.offers(level, def.id(), middle, -1);
                    helper.assertTrue(outbound.size() == cap && outbound.stream().allMatch(order -> order.destination().equals(end)),
                            "Initial outbound batch did not fill with subsequent stops");
                    helper.assertTrue(inbound.size() == cap && inbound.stream().allMatch(order -> order.destination().equals(start)),
                            "Initial return batch did not fill with previous stops");
                    var orderNumbers = java.util.stream.Stream.concat(outbound.stream(), inbound.stream())
                            .map(cn.blockforge.generated.createareofreight.StationWorldData.FreightOrder::id).toList();
                    helper.assertTrue(orderNumbers.stream().allMatch(id -> id.matches("RFR-[0-9]{4}"))
                            && new java.util.HashSet<>(orderNumbers).size() == orderNumbers.size(),
                            "Both directions must have distinct four-digit order numbers");
                    helper.assertTrue(routes.offers(level, def.id(), start, -1).isEmpty(), "Start produced a return offer");
                    helper.assertTrue(routes.offers(level, def.id(), end, 1).isEmpty(), "End produced an outbound offer");
                    var wildState = level.getBlockState(start);
                    var playerState = level.getBlockState(middle);
                    helper.assertFalse(new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(wildState),
                            "The wild core was incorrectly marked as mineable for drops");
                    helper.assertFalse(new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(playerState),
                            "Stone pickaxe incorrectly qualified for player core drops");
                    helper.assertTrue(new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(playerState),
                            "Iron pickaxe did not qualify for player core drops");
                    routeOwner.setGameMode(GameType.CREATIVE);
                    var tool = new ItemStack(GeneratedMod.ORDER_REFRESH_DEBUG_TOOL.get());
                    routeOwner.setItemInHand(InteractionHand.MAIN_HAND, tool);
                    helper.assertTrue(tool.getItem().useOn(new UseOnContext(routeOwner, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(middle), Direction.UP, middle, false))).consumesAction(),
                            "Debug tool did not recognize the player dedicated core");
                    var refreshedOutbound = routes.offers(level, def.id(), middle, 1);
                    var refreshedInbound = routes.offers(level, def.id(), middle, -1);
                    helper.assertValueEqual(refreshedOutbound.size(), cap, "Outbound refresh exceeded the configured limit");
                    helper.assertValueEqual(refreshedInbound.size(), cap, "Return refresh exceeded the configured limit");
                    helper.assertFalse(outbound.contains(refreshedOutbound.getLast()), "Debug refresh missed outbound pool");
                    helper.assertFalse(inbound.contains(refreshedInbound.getLast()), "Debug refresh missed return pool");
                    int previousWildOffers = routes.offers(level, def.id(), start, 1).size();
                    var previousWildLast = routes.offers(level, def.id(), start, 1).getLast();
                    tool.getItem().useOn(new UseOnContext(routeOwner, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(start), Direction.UP, start, false)));
                    helper.assertTrue(routes.offers(level, def.id(), start, 1).size() == previousWildOffers
                            && !routes.offers(level, def.id(), start, 1).getLast().id().equals(previousWildLast.id()),
                            "Debug refresh did not replace an offer at the wild endpoint");
                    helper.assertTrue(routes.offers(level, def.id(), start, -1).isEmpty(), "Debug refresh invented a return pool");
                    var order = refreshedOutbound.getLast();
                    helper.assertTrue(order.orderTemplateSource() == OrderTemplateSource.STATION_ROUTE && order.timeLimitTicks() == 1200,
                            "Template source or deadline was lost");
                    var restored = cn.blockforge.generated.createareofreight.StationWorldData.FreightOrder.loadFromData(order.saveForData());
                    helper.assertTrue(order.routePath().equals(restored.routePath()) && restored.timeLimitTicks() == 1200,
                            "Pending path or deadline did not persist");
                    int platformNumber = stations.platformsAt(middle).stream().filter(platform -> platform.groupId() > 0)
                            .findFirst().orElseThrow().number();
                    helper.assertFalse(routes.accept(carrier, middle, def.id(), 1, order.id(), Integer.MAX_VALUE),
                            "An unknown platform number was accepted");
                    helper.assertTrue(routes.accept(carrier, middle, def.id(), 1, order.id(), platformNumber),
                            "Public carrier could not claim a dedicated order on a valid player platform");
                    var active = DispatchStationBlock.activeOrders(level, carrier).getFirst();
                    try {
                        helper.assertFalse(cn.blockforge.generated.createareofreight.block.PlayerDispatchStationBlock.acceptOrder(
                                carrier, middle, order, () -> { throw new AssertionError("A duplicate offer was consumed"); }),
                                "Carrier accepted a second order with the same number");
                        routes.tick(level);
                        helper.assertValueEqual(routes.offers(level, def.id(), middle, 1).size(), cap - 1,
                                "A later vacancy was refilled before the ordinary timer");
                        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
                        try {
                            active.write(buffer);
                            var decoded = ActiveFreightOrder.read(buffer);
                            helper.assertValueEqual(decoded.destinationName(), "专线配送站", "Wrong dedicated station name in manifest");
                        } finally {
                            buffer.release();
                        }
                        helper.assertFalse(routes.accept(routeOwner, middle, def.id(), 1, order.id()), "The same offer was claimed twice");
                        helper.assertTrue(routes.delete(routeOwner, def.id(), def.revision()), "Owner could not delete route");
                        helper.assertTrue(DispatchStationBlock.isDestination(level, active, end) && active.routePath().equals(order.routePath()),
                                "Deleting a route invalidated an already accepted destination");
                    } finally {
                        var cargo = PhysicalCargoService.INSTANCE.findLoaded(level, active.cargoSublevelUuid());
                        if (cargo != null) PhysicalCargoService.INSTANCE.remove(level, cargo);
                        DispatchStationBlock.saveActiveOrders(level, carrier, List.of());
                    }
                    helper.succeed();
                } finally {
                    cleanup.run();
                }
            });
        } catch (RuntimeException | Error failure) {
            cleanup.run();
            throw failure;
        }
    }

    private static void installStation(GameTestHelper helper, BlockPos core, UUID owner) {
        var level = helper.getLevel();
        for (int x = (core.getX() - 33) >> 4; x <= (core.getX() + 33) >> 4; x++) {
            for (int z = (core.getZ() - 33) >> 4; z <= (core.getZ() + 33) >> 4; z++) level.getChunk(x, z);
        }
        var stations = PlayerStationData.get(level);
        var block = owner == null ? GeneratedMod.ROUTE_DISPATCH_STATION.get() : GeneratedMod.PLAYER_DEDICATED_LINE_STATION.get();
        level.setBlock(core, block.defaultBlockState(), Block.UPDATE_ALL);
        if (owner == null) stations.registerRouteStation(level, core);
        else block.setPlacedBy(level, core, block.defaultBlockState(),
                FakePlayerFactory.get(level, new GameProfile(owner, "RouteOwnerTest")), new ItemStack(block));
        BlockPos platform = core.south(2).below();
        level.setBlock(platform, GeneratedMod.FREIGHT_PLATFORM.get().defaultBlockState(), Block.UPDATE_ALL);
        var bounds = net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(core.below(), platform.above());
        if (owner == null) {
            helper.assertTrue(stations.scanRoutePlatforms(level, core, List.of(bounds)) > 0, "No wild platform detected");
        } else {
            helper.assertTrue(stations.scanPlatforms(level, core) > 0, "No player platform detected");
            helper.assertTrue(stations.platformsAt(core).stream().noneMatch(row -> row.groupId() > 0),
                    "Player platform was bound without owner action");
            int index = 0;
            var available = stations.platformsAt(core);
            while (index < available.size() && !available.get(index).positions().contains(platform)) index++;
            helper.assertTrue(stations.claimPlatformAtIndex(level, core, index), "Could not bind player platform");
        }
        helper.assertTrue(stations.platformsAt(core).stream().anyMatch(row -> row.groupId() > 0 && row.positions().contains(platform)),
                "Dedicated platform was not bound automatically");
    }
}
