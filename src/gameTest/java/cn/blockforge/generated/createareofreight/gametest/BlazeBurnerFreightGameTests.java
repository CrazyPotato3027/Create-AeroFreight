// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.compat.create.BlazeBurnerFreightAccess;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("create_aerofreight")
@PrefixGameTestTemplate(false)
public final class BlazeBurnerFreightGameTests {
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void replacementBurnerDoesNotInheritBinding(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        var state = AllBlocks.BLAZE_BURNER.getDefaultState()
                .setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SMOULDERING);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var old = (BlazeBurnerBlockEntity) level.getBlockEntity(pos);
        ((BlazeBurnerFreightAccess) old).createAeroFreight$setManifestKeeper(true);
        level.removeBlock(pos, false);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var replacement = (BlazeBurnerBlockEntity) level.getBlockEntity(pos);
        helper.assertTrue(replacement != old, "replacement reused old block entity");
        var access = (BlazeBurnerFreightAccess) replacement;
        helper.assertTrue(!access.createAeroFreight$isManifestKeeper(), "replacement inherited binding");
        var tag = replacement.getUpdateTag(level.registryAccess());
        helper.assertTrue(tag.contains(BlazeBurnerFreightAccess.FREIGHT_MANAGER_TAG, Tag.TAG_BYTE)
                        && !tag.getBoolean(BlazeBurnerFreightAccess.FREIGHT_MANAGER_TAG),
                "replacement must explicitly synchronize false");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void partialUpdatesPreserveBindingAndExplicitFalseClearsIt(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlock(pos, AllBlocks.BLAZE_BURNER.getDefaultState()
                .setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SMOULDERING), Block.UPDATE_ALL);
        var burner = (BlazeBurnerBlockEntity) level.getBlockEntity(pos);
        var access = (BlazeBurnerFreightAccess) burner;
        access.createAeroFreight$setManifestKeeper(true);
        burner.readClient(new CompoundTag(), level.registryAccess());
        helper.assertTrue(access.createAeroFreight$isManifestKeeper(), "partial packet cleared binding");
        CompoundTag clear = new CompoundTag();
        clear.putBoolean(BlazeBurnerFreightAccess.FREIGHT_MANAGER_TAG, false);
        burner.readClient(clear, level.registryAccess());
        helper.assertTrue(!access.createAeroFreight$isManifestKeeper(), "explicit false ignored");
        CompoundTag legacy = new CompoundTag();
        legacy.putBoolean(BlazeBurnerFreightAccess.LEGACY_MANIFEST_KEEPER_TAG, true);
        burner.readClient(legacy, level.registryAccess());
        helper.assertTrue(access.createAeroFreight$isManifestKeeper(), "legacy binding unreadable");
        burner.loadWithComponents(new CompoundTag(), level.registryAccess());
        helper.assertTrue(!access.createAeroFreight$isManifestKeeper(), "full unbound NBT retained old binding");
        access.createAeroFreight$setManifestKeeper(false);
        var packet = burner.writeClient(new CompoundTag(), level.registryAccess());
        helper.assertTrue(packet.contains(BlazeBurnerFreightAccess.FREIGHT_MANAGER_TAG, Tag.TAG_BYTE)
                        && !packet.getBoolean(BlazeBurnerFreightAccess.FREIGHT_MANAGER_TAG),
                "explicit false missing from SmartBlockEntity packet");
        helper.succeed();
    }
}
