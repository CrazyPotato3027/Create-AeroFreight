// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.CargoIndexSavedData;
import cn.blockforge.generated.createareofreight.CargoIndexService;
import cn.blockforge.generated.createareofreight.application.cargo.PhysicalCargoService;
import cn.blockforge.generated.createareofreight.block.CargoAssembly;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import dev.ryanhcode.sable.SableConfig;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.UUID;

@GameTestHolder("create_aerofreight")
@PrefixGameTestTemplate(false)
public final class CargoIntegrityGameTests {
    private CargoIntegrityGameTests() {}

    @GameTest(template = "empty", batch = "cargo_integrity", timeoutTicks = 20)
    public static void cargoIntegrityControlsDeliveryAndRewards(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var origin = helper.absolutePos(new BlockPos(0, 5, 0));
        var placeholder = Blocks.STONE.defaultBlockState();
        var cargo = CargoAssembly.placePrepared(level, origin, player, 2, 2, 3,
                placeholder, placeholder, placeholder, "cargo-integrity-test", "medium.nbt");
        helper.assertTrue(cargo != null, "Bundled medium cargo did not assemble");

        var service = PhysicalCargoService.INSTANCE;
        try {
            var userData = cargo.getUserDataTag();
            helper.assertFalse(service.requiresIntactCargo(cargo), "Bundled template was treated as custom");
            helper.assertValueEqual(service.cargoIntegrity(cargo), 1.0D, "Undamaged layout must match in Sable");

            CompoundTag savedOrder = new CompoundTag();
            savedOrder.putString("OrderId", "cargo-integrity-test");
            savedOrder.putString("CargoType", "农产");
            savedOrder.putString("CargoSubLevelUuid", cargo.getUniqueId().toString());
            savedOrder.putInt("Weight", 2);
            savedOrder.putInt("Width", 2);
            savedOrder.putInt("Height", 2);
            savedOrder.putInt("Length", 3);
            savedOrder.putInt("Payout", 720);
            var order = ActiveFreightOrder.fromLegacy(savedOrder);
            var full = DispatchStationBlock.tryPrepareDelivery(level, order, player);
            helper.assertTrue(full != null && full.experience() == 120, "Intact cargo should pay full experience");

            CompoundTag originalBlocks = userData.getCompound(PhysicalCargoService.ORIGINAL_CARGO_BLOCKS);
            long[] positions = originalBlocks.getAllKeys().stream()
                    .flatMapToLong(key -> Arrays.stream(originalBlocks.getLongArray(key))).toArray();
            var embedded = cargo.getPlot().getEmbeddedLevelAccessor();
            BlockPos damaged = BlockPos.of(positions[0]);
            embedded.setBlock(damaged, Blocks.DIRT.defaultBlockState(), Block.UPDATE_NONE);
            var reduced = DispatchStationBlock.tryPrepareDelivery(level, order, player);
            int expectedExperience = (int) Math.round(120.0D * (1.0D - 2.0D / positions.length));
            helper.assertTrue(reduced != null && reduced.experience() == expectedExperience,
                    "A substituted block must cost twice its share of total integrity");

            userData.putBoolean(PhysicalCargoService.REQUIRE_INTACT_CARGO, true);
            helper.assertTrue(DispatchStationBlock.tryPrepareDelivery(level, order, player) == null,
                    "One wrong block must reject a custom cargo");
            userData.putBoolean(PhysicalCargoService.REQUIRE_INTACT_CARGO, false);

            for (int index = 0; index < positions.length / 2; index++) {
                embedded.setBlock(BlockPos.of(positions[index]), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
            }
            var zero = DispatchStationBlock.tryPrepareDelivery(level, order, player);
            helper.assertTrue(zero != null && zero.experience() == 0 && zero.stacks().isEmpty(),
                    "Half intact should prepare a delivery with zero rewards");
            embedded.setBlock(BlockPos.of(positions[positions.length / 2]), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
            helper.assertTrue(DispatchStationBlock.tryPrepareDelivery(level, order, player) == null,
                    "Cargo below half intact must be rejected");
            helper.assertFalse(cargo.isRemoved(), "A rejected delivery must preserve the cargo");
        } finally {
            service.remove(level, cargo);
        }
        helper.succeed();
    }
    @GameTest(template = "empty", batch = "cargo_void_observer", timeoutTicks = 30)
    public static void voidLossFollowsNativeSableRemoval(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var origin = helper.absolutePos(new BlockPos(0, 5, 0));
        var placeholder = Blocks.STONE.defaultBlockState();
        var cargo = CargoAssembly.placePrepared(level, origin, player, 2, 2, 3,
                placeholder, placeholder, placeholder, "cargo-void-test", "medium.nbt");
        helper.assertTrue(cargo != null, "Could not assemble cargo for void observer test");
        UUID uuid = cargo.getUniqueId();
        UUID offlineOwner = UUID.randomUUID();
        CargoAssembly.tagOrderIdentity(cargo, "cargo-void-test", offlineOwner, "industrial", level.getGameTime());
        var container = SubLevelContainer.getContainer(level);
        var index = CargoIndexSavedData.get(level);
        helper.assertTrue(index.contains(uuid), "Cargo must be indexed before falling");
        CargoIndexService.retainOwnerCargosDuringRespawn(level.getServer(), offlineOwner);
        helper.assertTrue(index.protectedCargoUuids().contains(uuid), "Death must register a protection ticket");
        helper.assertTrue(container.getAllTickets().containsKey(uuid), "Native protection ticket is missing");
        double lowerLimit = SableConfig.SUB_LEVEL_REMOVE_MIN.getAsDouble();

        // Drive Sable's own height check with the normal configured limit.
        cargo.logicalPose().position().add(0, lowerLimit - cargo.boundingBox().minY() - 16, 0);
        cargo.tick();
        helper.assertTrue(cargo.isRemoved(), "Sable did not mark the below-limit body for removal");
        helper.assertFalse(index.isVoidLostOrderReference(uuid), "Void notice preceded actual removal");
        helper.succeedWhen(() -> {
            helper.assertTrue(container.getSubLevel(uuid) == null, "Sable has not removed the body yet");
            helper.assertFalse(index.contains(uuid), "Observer did not clear the cargo index");
            helper.assertFalse(index.protectedCargoUuids().contains(uuid), "Void deletion left a protected index");
            helper.assertFalse(container.getAllTickets().containsKey(uuid), "Void deletion left a native ticket");
            helper.assertTrue(index.isVoidLostOrderReference(uuid), "Offline player notification was lost");
            index.clearVoidLostOrderReference(uuid);
        });
    }

    @GameTest(template = "empty", batch = "cargo_normal_removal_observer", timeoutTicks = 20)
    public static void ordinaryRemovalBelowLimitDoesNotTriggerVoidNotice(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var origin = helper.absolutePos(new BlockPos(0, 5, 0));
        var placeholder = Blocks.STONE.defaultBlockState();
        var cargo = CargoAssembly.placePrepared(level, origin, player, 2, 2, 3,
                placeholder, placeholder, placeholder, "cargo-removal-test", "medium.nbt");
        helper.assertTrue(cargo != null, "Could not assemble cargo for normal removal test");
        UUID uuid = cargo.getUniqueId();
        UUID owner = UUID.randomUUID();
        CargoAssembly.tagOrderIdentity(cargo, "cargo-removal-test", owner, "industrial", level.getGameTime());
        CargoIndexService.retainOwnerCargosDuringRespawn(level.getServer(), owner);
        helper.assertTrue(SubLevelContainer.getContainer(level).getAllTickets().containsKey(uuid),
                "Native protection ticket was not installed");
        cargo.logicalPose().position().add(0, SableConfig.SUB_LEVEL_REMOVE_MIN.getAsDouble()
                - cargo.boundingBox().minY() - 16, 0);
        cargo.updateBoundingBox();
        helper.assertFalse(cargo.isRemoved(), "The normal removal must not be pre-marked by a Sable tick");
        // Exercise a direct normal removal while the final position happens to be below the limit.
        SubLevelContainer.getContainer(level).removeSubLevel(cargo, SubLevelRemovalReason.REMOVED);
        helper.runAfterDelay(1, () -> {
            var index = CargoIndexSavedData.get(level);
            helper.assertFalse(index.isVoidLostOrderReference(uuid), "A direct removal was mistaken for void loss");
            helper.assertFalse(index.protectedCargoUuids().contains(uuid), "Normal deletion left a protected index");
            helper.assertFalse(SubLevelContainer.getContainer(level).getAllTickets().containsKey(uuid),
                    "Normal deletion left a native protection ticket");
            CargoIndexService.completeConfirmedDeletion(level.getServer(), uuid.toString());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "cargo_respawn_ticket", timeoutTicks = 80)
    public static void respawnProtectionIsIndexedAndExpires(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var placeholder = Blocks.STONE.defaultBlockState();
        var cargo = CargoAssembly.placePrepared(level, helper.absolutePos(new BlockPos(0, 5, 0)),
                player, 2, 2, 3, placeholder, placeholder, placeholder, "ticket-expiry-test", "medium.nbt");
        helper.assertTrue(cargo != null, "Could not assemble protected cargo");
        var uuid = cargo.getUniqueId();
        var owner = UUID.randomUUID();
        var other = UUID.randomUUID();
        var unrelated = UUID.randomUUID();
        var unloaded = UUID.randomUUID();
        var index = CargoIndexSavedData.get(level);
        var container = SubLevelContainer.getContainer(level);
        CargoAssembly.tagOrderIdentity(cargo, "ticket-expiry-test", owner, "industrial", level.getGameTime());
        index.register(unrelated, "other-order", "industrial", other, level.getGameTime());
        index.register(unloaded, "unloaded-order", "industrial", owner, level.getGameTime());
        try {
            CargoIndexService.retainOwnerCargosDuringRespawn(level.getServer(), owner);
            helper.assertTrue(index.protectedCargoUuids().contains(uuid), "Protected cargo is missing from index");
            helper.assertFalse(index.protectedCargoUuids().contains(unrelated), "Other owner's cargo was protected");
            helper.assertFalse(index.protectedCargoUuids().contains(unloaded), "Unloaded cargo was protected");
            // Round-trip the actual NBT: these runtime indexes must reconstruct old saved keys.
            var restored = CargoIndexSavedData.load(index.save(new CompoundTag(), level.registryAccess()),
                    level.registryAccess());
            helper.assertTrue(restored.ownedCargoUuids(owner).containsAll(java.util.List.of(uuid, unloaded)),
                    "Owner index was not restored from saved records");
            helper.assertTrue(restored.protectedCargoUuids().contains(uuid), "Protection index was not restored");
            CargoIndexService.scheduleOwnerCargoRelease(level.getServer(), owner, 1);
        } finally {
            index.remove(unrelated);
            index.remove(unloaded);
        }
        helper.succeedWhen(() -> {
            helper.assertFalse(index.protectedCargoUuids().contains(uuid), "Expired protection remains indexed");
            helper.assertFalse(container.getAllTickets().containsKey(uuid), "Expired native ticket remains");
            if (!cargo.isRemoved()) PhysicalCargoService.INSTANCE.remove(level, cargo);
            CargoIndexService.completeConfirmedDeletion(level.getServer(), uuid.toString());
        });
    }

}
