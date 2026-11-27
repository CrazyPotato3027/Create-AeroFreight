// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.AnimalOrderConfig;
import cn.blockforge.generated.createareofreight.FreightOrderFactory;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.api.event.AnimalOrderRequirement;
import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.block.FreightCageBlockEntity;
import cn.blockforge.generated.createareofreight.block.PlayerDispatchStationBlock;
import com.mojang.authlib.GameProfile;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder("create_aerofreight_cage")
@PrefixGameTestTemplate(false)
public final class AnimalOrderGameTests {
    @GameTest(template = "empty", timeoutTicks = 35)
    public static void zombieCageSizeUsesAdultStandingBounds(GameTestHelper helper) {
        var level = helper.getLevel();
        var zombie = AnimalOrderConfig.parseSpecies("minecraft:zombie");
        var inspection = AnimalOrderConfig.inspect(level, zombie);
        helper.assertTrue(new AnimalOrderConfig.CageSize(1, 2).equals(inspection.cage()),
                "zombie must need a one-block base and two blocks of height in the editor");

        var oldSpecies = AnimalOrderConfig.ANIMALS.get();
        var oldTemplates = AnimalOrderConfig.ORDERS.get();
        try {
            AnimalOrderConfig.ANIMALS.set(List.of("minecraft:zombie"));
            for (boolean adultOnly : new boolean[]{false, true}) {
                AnimalOrderConfig.ORDERS.set(List.of("zombie_test|chance=1|species=minecraft:zombie|adultOnly=" + adultOnly));
                var generated = AnimalOrderConfig.choose(level, List.of(), order -> true);
                helper.assertTrue(generated != null && generated.animal().cageWidth() == 1 && generated.animal().cageHeight() == 2
                                && generated.animal().adultOnly() == adultOnly,
                        "generated zombie order used the wrong cage size or lost its age restriction");
            }
        } finally {
            AnimalOrderConfig.ANIMALS.set(oldSpecies);
            AnimalOrderConfig.ORDERS.set(oldTemplates);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 35)
    public static void speciesLimitAndOldOrderPayload(GameTestHelper helper) {
        var level = helper.getLevel();
        var replacement = AnimalOrderConfig.parseSpecies("minecraft:sheep|weight=2|danger=1.5|maxQuantity=3");
        helper.assertTrue(replacement.maxQuantity() == 3 && replacement.danger() == 1.5,
                "could not read the animal editor fields");
        var oldSpecies = AnimalOrderConfig.ANIMALS.get();
        var oldTemplates = AnimalOrderConfig.ORDERS.get();
        try {
            AnimalOrderConfig.ANIMALS.set(List.of("minecraft:sheep|maxQuantity=2|danger=1.5"));
            AnimalOrderConfig.ORDERS.set(List.of("stock|chance=1|species=minecraft:sheep|quantity=3"));
            helper.assertTrue(AnimalOrderConfig.choose(level, List.of(), order -> true) == null,
                    "fixed quantity above the species cap was issued");
            AnimalOrderConfig.ORDERS.set(List.of("stock|chance=1|species=minecraft:sheep|quantity=0"));
            var sample = AnimalOrderConfig.choose(level, List.of(), order -> true);
            helper.assertTrue(sample != null && sample.animal().quantity() <= 2 && sample.animal().dangerMultiplier() == 1.5,
                    "automatic quantity exceeded the cap or lost its multiplier");
            var pos = helper.absolutePos(new BlockPos(3, 4, 3));
            var order = FreightOrderFactory.createAnimal(level, pos, pos.east(20), sample.template(), sample.animal());
            helper.assertTrue(order.id().matches("AFR-[0-9]{4}"), "Animal order number must have four decimal digits");
            var loaded = StationWorldData.FreightOrder.loadFromData(order.saveForData());
            helper.assertTrue(loaded.animalOrder() && sample.animal().equals(loaded.animalRequirement()), "animal snapshot failed to reload");
            var tag = order.saveForData();
            tag.putString("Id", "AFR-3f8bc92e");
            helper.assertValueEqual(StationWorldData.FreightOrder.loadFromData(tag).id(), "AFR-3f8bc92e",
                    "An existing animal order was unexpectedly renumbered");
            tag.remove("OrderTemplateSource");
            tag.remove("AnimalRequirement");
            var legacy = StationWorldData.FreightOrder.loadFromData(tag);
            helper.assertTrue(!legacy.animalOrder() && legacy.animalRequirement() == null
                    && legacy.orderTemplateSource() == OrderTemplateSource.UNKNOWN, "legacy order was treated as an animal order");
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
            try {
                order.write(buffer);
                helper.assertTrue(order.animalRequirement().equals(StationWorldData.FreightOrder.read(buffer).animalRequirement()),
                        "client order preview lost the requirement");
            } finally { buffer.release(); }
        } finally {
            AnimalOrderConfig.ANIMALS.set(oldSpecies);
            AnimalOrderConfig.ORDERS.set(oldTemplates);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "animal_order_delivery")
    public static void acceptsAndRandomlySubmitsExactMatchingCages(GameTestHelper helper) {
        var level = helper.getLevel();
        var source = helper.absolutePos(new BlockPos(1, 4, 1));
        var target = helper.absolutePos(new BlockPos(7, 4, 1));
        var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "AnimalOrderTest"));
        var data = PlayerStationData.get(level);
        level.setBlock(source, GeneratedMod.PLAYER_DISPATCH_STATION.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(target, GeneratedMod.PLAYER_DISPATCH_STATION.get().defaultBlockState(), Block.UPDATE_ALL);
        data.registerStation(level, source, owner.getUUID());
        data.registerStation(level, target, owner.getUUID());
        for (int z = 1; z <= 4; z++) {
            level.setBlock(target.south(z).below(), GeneratedMod.FREIGHT_PLATFORM.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        claimPlatform(helper, data, target, target.south().below());
        var oldSpecies = AnimalOrderConfig.ANIMALS.get();
        var oldTemplates = AnimalOrderConfig.ORDERS.get();
        try {
            AnimalOrderConfig.ANIMALS.set(List.of("minecraft:sheep|maxQuantity=2"));
            AnimalOrderConfig.ORDERS.set(List.of("test|chance=1|species=minecraft:sheep|quantity=2|type=normal"
                    + "|generalRewards=false|specialRewards=false|experienceReward=false"
                    + "|minDistance=1|maxDistance=20|destination=" + target.getX() + "," + target.getY() + "," + target.getZ()));
            helper.assertTrue(data.forceGenerateOrder(level, source), "station without a generation platform did not issue an animal order");
            helper.assertTrue(PlayerDispatchStationBlock.acceptOrder(owner, source, 0), "station could not accept the live-animal order");
        } finally {
            AnimalOrderConfig.ANIMALS.set(oldSpecies);
            AnimalOrderConfig.ORDERS.set(oldTemplates);
        }
        var orders = DispatchStationBlock.activeOrders(level, owner);
        helper.assertTrue(orders.size() == 1 && orders.getFirst().animalOrder() && orders.getFirst().cargoSublevelUuid().isEmpty(),
                "acceptance did not persist its requirement or generated a physical cargo reference");
        var order = orders.getFirst();
        var first = cage(level, target.south(), EntityType.SHEEP);
        var pig = cage(level, target.south(4), EntityType.PIG);
        helper.assertTrue(!DispatchStationBlock.deliverActiveOrder(owner, order.id(), target) && first.occupied() && pig.occupied(),
                "short delivery consumed animals");
        var second = cage(level, target.south(2), EntityType.SHEEP);
        var third = cage(level, target.south(3), EntityType.SHEEP);
        helper.assertTrue(DispatchStationBlock.deliverActiveOrder(owner, order.id(), target), "could not deliver matching sheep");
        helper.assertTrue(List.of(first, second, third).stream().filter(FreightCageBlockEntity::occupied).count() == 1 && pig.occupied(),
                "delivery removed the wrong species or wrong number of animals");
        helper.assertTrue(level.getBlockState(first.getBlockPos()).is(GeneratedMod.FREIGHT_CAGE.get())
                && DispatchStationBlock.activeOrders(level, owner).isEmpty()
                && !DispatchStationBlock.deliverActiveOrder(owner, order.id(), target), "delivery was repeated or destroyed a cage");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "animal_order_sable")
    public static void findsPhysicalizedCagesOnAReceivingPlatform(GameTestHelper helper) {
        var level = helper.getLevel();
        var floor = helper.absolutePos(new BlockPos(4, 3, 4));
        var station = floor.north(3).above();
        var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "AnimalSableTest"));
        level.setBlock(station, GeneratedMod.PLAYER_DISPATCH_STATION.get().defaultBlockState(), Block.UPDATE_ALL);
        var data = PlayerStationData.get(level);
        data.registerStation(level, station, owner.getUUID());
        BlockPos pos = floor.above();
        // Test origins can be millions of blocks from spawn. Leave room for the physics engine's position precision.
        for (BlockPos tile : BlockPos.betweenClosed(floor.north().west(), floor.south().east())) {
            level.setBlock(tile, GeneratedMod.FREIGHT_PLATFORM.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        claimPlatform(helper, data, station, floor);
        cage(level, pos, EntityType.SHEEP);
        var body = SubLevelAssemblyHelper.assembleBlocks(level, pos, List.of(pos), new BoundingBox3i(pos, pos));
        var plot = body.getPlot().getBoundingBox();
        var anchor = new BlockPos(plot.minX(), plot.minY(), plot.minZ());
        var worldCenter = body.logicalPose().transformPosition(net.minecraft.world.phys.Vec3.atCenterOf(anchor));
        var delta = net.minecraft.world.phys.Vec3.atCenterOf(pos).subtract(worldCenter);
        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(body).teleport(
                new org.joml.Vector3d(body.logicalPose().position()).add(delta.x, delta.y, delta.z),
                body.logicalPose().orientation());
        helper.runAfterDelay(3, () -> {
            try {
                var requirement = new AnimalOrderRequirement(ResourceLocation.parse("minecraft:sheep"), 1, false, 1, 2, 1);
                var template = AnimalOrderConfig.parseTemplate("test|chance=1|type=normal"
                        + "|generalRewards=false|specialRewards=false|experienceReward=false").order();
                var order = FreightOrderFactory.createAnimal(level, station.north(12), station, template, requirement);
                var accepted = ActiveFreightOrder.accept(order, station.north(12), station.north(12), "", level.getGameTime(), level);
                DispatchStationBlock.saveActiveOrders(level, owner, List.of(accepted));
                var moved = (FreightCageBlockEntity) level.getBlockEntity(anchor);
                var origin = body.logicalPose().transformPosition(net.minecraft.world.phys.Vec3.atLowerCornerOf(anchor));
                var end = body.logicalPose().transformPosition(net.minecraft.world.phys.Vec3.atLowerCornerOf(anchor).add(1, 0, 1));
                var area = new dev.ryanhcode.sable.companion.math.BoundingBox3d(new net.minecraft.world.phys.AABB(floor).expandTowards(0, 5, 0));
                boolean indexed = false;
                for (var candidate : SubLevelContainer.getContainer(level).queryIntersecting(area)) if (candidate == body) indexed = true;
                String fixture = " floor=" + floor + " bottom=" + origin + " far=" + end + " indexed=" + indexed
                        + " cagePresent=" + (moved != null && moved.occupied());
                helper.assertTrue(DispatchStationBlock.deliverActiveOrder(owner, order.id(), station) && !body.isRemoved()
                                && moved != null && !moved.occupied(),
                        "the moveable cage was not submitted at its world-space platform:" + fixture);
            } finally {
                if (!body.isRemoved()) SubLevelContainer.getContainer(level).removeSubLevel(body, SubLevelRemovalReason.REMOVED);
            }
            helper.runAfterDelay(8, helper::succeed);
        });
    }

    private static FreightCageBlockEntity cage(ServerLevel level, BlockPos pos, EntityType<?> type) {
        level.setBlock(pos, GeneratedMod.FREIGHT_CAGE.get().defaultBlockState(), Block.UPDATE_ALL);
        var cage = (FreightCageBlockEntity) level.getBlockEntity(pos);
        var tag = new CompoundTag();
        type.create(level).save(tag);
        var data = cage.saveWithoutMetadata(level.registryAccess());
        data.put("Captive", tag);
        cage.loadWithComponents(data, level.registryAccess());
        return cage;
    }

    private static void claimPlatform(GameTestHelper helper, PlayerStationData data, BlockPos station, BlockPos floor) {
        var level = helper.getLevel();
        for (int x = (station.getX() - 33) >> 4; x <= (station.getX() + 33) >> 4; x++) {
            for (int z = (station.getZ() - 33) >> 4; z <= (station.getZ() + 33) >> 4; z++) level.getChunk(x, z);
        }
        helper.assertTrue(data.scanPlatforms(level, station) > 0, "could not scan the receiving platform");
        var platforms = data.platformsAt(station);
        for (int index = 0; index < platforms.size(); index++) {
            if (!platforms.get(index).positions().contains(floor)) continue;
            helper.assertTrue(data.claimPlatformAtIndex(level, station, index), "could not claim the receiving platform");
            return;
        }
        helper.fail("could not find the intended receiving platform");
    }
}
