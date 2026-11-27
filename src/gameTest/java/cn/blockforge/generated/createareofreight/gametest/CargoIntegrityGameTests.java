// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.application.cargo.PhysicalCargoService;
import cn.blockforge.generated.createareofreight.block.CargoAssembly;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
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
}
