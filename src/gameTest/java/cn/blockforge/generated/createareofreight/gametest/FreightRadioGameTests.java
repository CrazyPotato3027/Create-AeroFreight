// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationAnnouncementConfig;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.block.FreightRadioBlockEntity;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightRadioRuntime;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.StationDisplayRefresh;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder("create_aerofreight_radio")
@PrefixGameTestTemplate(false)
public final class FreightRadioGameTests {
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void transmitterRedstoneLampsAndOwner(GameTestHelper helper) {
        BlockPos position = new BlockPos(1, 1, 1);
        BlockPos power = position.above();
        helper.setBlock(position, GeneratedMod.FREIGHT_TRANSMITTER.get());
        var transmitter = (FreightRadioBlockEntity) helper.getBlockEntity(position);
        var owner = helper.makeMockPlayer(GameType.SURVIVAL);
        transmitter.bind(owner);
        helper.assertTrue(transmitter.canConfigure(owner), "Owner was denied access");
        helper.assertFalse(transmitter.canConfigure(helper.makeMockPlayer(GameType.SURVIVAL)), "Another player could edit");
        assertLamp(helper, position, "0");
        helper.setBlock(power, Blocks.REDSTONE_BLOCK);
        assertLamp(helper, position, "2");
        String message = "  货物已到港\n\nＡ区卸货";
        var validation = PlayerStationAnnouncementConfig.validateRadio(message.replace("\n", "\r\n"));
        helper.assertTrue(validation.success() && message.equals(validation.normalizedText()), "Formatting changed during validation");
        transmitter.updateMessage(validation.normalizedText());
        assertLamp(helper, position, "1");
        helper.assertTrue(message.equals(transmitter.broadcastMessage()), "Broadcast lost formatting");
        helper.setBlock(power, Blocks.AIR);
        assertLamp(helper, position, "0");
        helper.assertTrue(transmitter.broadcastMessage().isEmpty(), "Unpowered message escaped");
        helper.assertFalse(PlayerStationAnnouncementConfig.validateRadio("货".repeat(101)).success(), "100-character limit not applied");
        helper.assertTrue(PlayerStationAnnouncementConfig.validateRadio("𠮷".repeat(100)).success(), "Surrogate pairs counted twice");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void fixedReceiverCacheFollowsBroadcastAndLoadLifecycle(GameTestHelper helper) {
        BlockPos receiverPos = new BlockPos(1, 1, 1);
        BlockPos transmitterPos = receiverPos.east(2);
        BlockPos power = transmitterPos.above();
        BlockPos source = helper.absolutePos(transmitterPos);
        var level = helper.getLevel();
        helper.setBlock(receiverPos, GeneratedMod.FREIGHT_RECEIVER.get());
        helper.setBlock(transmitterPos, GeneratedMod.FREIGHT_TRANSMITTER.get());
        var receiver = (FreightRadioBlockEntity) helper.getBlockEntity(receiverPos);
        var transmitter = (FreightRadioBlockEntity) helper.getBlockEntity(transmitterPos);
        receiver.updateRange(1);
        helper.assertFalse(receiver.fixedCandidatePositions(level).contains(source), "Cached an inactive source");

        transmitter.updateMessage("Arrival");
        helper.setBlock(power, Blocks.REDSTONE_BLOCK);
        var active = receiver.fixedCandidatePositions(level);
        helper.assertTrue(active.contains(source), "Activation did not invalidate the cached result");
        transmitter.updateMessage("Departure");
        helper.assertTrue(receiver.fixedCandidatePositions(level) == active, "Text alone rebuilt the candidate list");
        helper.assertTrue("Departure".equals(transmitter.broadcastMessage()), "Cached candidates changed the live text");

        helper.setBlock(power, Blocks.AIR);
        helper.assertFalse(receiver.fixedCandidatePositions(level).contains(source), "Stopped source remained cached");
        helper.setBlock(power, Blocks.REDSTONE_BLOCK);
        var resumed = receiver.fixedCandidatePositions(level);
        helper.assertTrue(resumed.contains(source) && resumed != active, "Recreated broadcast bucket kept a stale cache");

        receiver.setPending(new FreightRadioRuntime.Probe(1, level.getGameTime() + 20, resumed, true));
        receiver.onChunkUnloaded();
        helper.assertTrue(receiver.pending() == null, "Unloading retained a pending selection");
        receiver.onLoad();
        var reloaded = receiver.fixedCandidatePositions(level);
        helper.assertTrue(reloaded != resumed && reloaded.equals(resumed), "Reload reused the unloaded receiver's cache");
        transmitter.onChunkUnloaded();
        helper.assertFalse(receiver.fixedCandidatePositions(level).contains(source), "Unloaded source remained cached");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 30)
    public static void observerPulsesOnlyForChangedText(GameTestHelper helper) {
        BlockPos position = new BlockPos(1, 1, 1);
        BlockPos observer = position.above();
        helper.setBlock(position, GeneratedMod.FREIGHT_RECEIVER.get());
        helper.setBlock(observer, Blocks.OBSERVER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN));
        var receiver = (FreightRadioBlockEntity) helper.getBlockEntity(position);
        helper.assertTrue(helper.getBlockState(position).getCollisionShape(helper.getLevel(), helper.absolutePos(position))
                .max(Direction.Axis.Y) == 0.5, "Receiver collision must cover exactly half a block");
        long phase = Math.floorMod(helper.absolutePos(position).hashCode() - helper.getLevel().getGameTime(), 100);
        // Avoid initial and periodic reception clearing the injected test text.
        long start = phase <= 16 ? Math.max(5L, phase + 3L) : 5L;
        helper.runAfterDelay(start, () -> receiver.acceptMessage("arrival"));
        helper.runAfterDelay(start + 2L, () -> helper.assertBlockProperty(observer, BlockStateProperties.POWERED, true));
        helper.runAfterDelay(start + 6L, () -> receiver.acceptMessage("arrival"));
        helper.runAfterDelay(start + 9L, () -> {
            helper.assertBlockProperty(observer, BlockStateProperties.POWERED, false);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 30)
    public static void interruptedProbeRetainsTextUntilThreeTimeouts(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, GeneratedMod.FREIGHT_RECEIVER.get());
        var receiver = (FreightRadioBlockEntity) helper.getBlockEntity(pos);
        long now = helper.getLevel().getGameTime();
        long phase = Math.floorMod(helper.absolutePos(pos).hashCode() - now, 100);
        int start = phase <= 8 ? (int) phase + 2 : 2;
        helper.runAfterDelay(start, () -> {
            receiver.completeReception("arrival");
            expireNextTick(helper, receiver, 1);
        });
        helper.runAfterDelay(start + 2, () -> {
            helper.assertTrue("arrival".equals(receiver.received()), "One timeout cleared the message");
            expireNextTick(helper, receiver, 2);
        });
        helper.runAfterDelay(start + 4, () -> {
            helper.assertTrue("arrival".equals(receiver.received()), "Two timeouts cleared the message");
            expireNextTick(helper, receiver, 3);
        });
        helper.runAfterDelay(start + 6, () -> {
            helper.assertTrue(receiver.received().isEmpty(), "Three timeouts must clear the message");
            receiver.completeReception("departure");
            expireNextTick(helper, receiver, 4);
        });
        helper.runAfterDelay(start + 8, () -> {
            helper.assertTrue("departure".equals(receiver.received()), "A successful reply did not reset timeouts");
            helper.succeed();
        });
    }

    private static void expireNextTick(GameTestHelper helper, FreightRadioBlockEntity receiver, int request) {
        receiver.setPending(new FreightRadioRuntime.Probe(request, helper.getLevel().getGameTime() + 1, List.of(), true));
    }

    private static void assertLamp(GameTestHelper helper, BlockPos pos, String value) {
        helper.assertBlockState(pos, state -> value.equals(state.getValues().entrySet().stream()
                .filter(entry -> entry.getKey().getName().equals("lamp"))
                .findFirst().orElseThrow().getValue().toString()), () -> "Expected transmitter lamp " + value);
    }

    @GameTest(template = "empty", timeoutTicks = 30)
    public static void assembledReceiverRetainsSettingsAndProjectsPosition(GameTestHelper helper) {
        BlockPos position = new BlockPos(1, 1, 1);
        helper.setBlock(position, GeneratedMod.FREIGHT_RECEIVER.get());
        var receiver = (FreightRadioBlockEntity) helper.getBlockEntity(position);
        var owner = helper.makeMockPlayer(GameType.SURVIVAL);
        receiver.bind(owner);
        receiver.updateRange(37);
        BlockPos origin = helper.absolutePos(position);
        var level = helper.getLevel();
        var body = SubLevelAssemblyHelper.assembleBlocks(level, origin, List.of(origin), new BoundingBox3i(origin, origin));
        helper.assertTrue(body != null && !body.isRemoved(), "Receiver could not be assembled into a Sable structure");
        try {
            FreightRadioBlockEntity found = null;
            for (var actor : body.getPlot().getBlockEntityActors()) {
                if (actor instanceof FreightRadioBlockEntity radio) found = radio;
            }
            var moved = java.util.Objects.requireNonNull(found, "Sable did not register the receiver as a ticking actor");
            helper.assertTrue(moved.range() == 37 && owner.getUUID().equals(moved.owner()), "Sable assembly lost radio settings");
            helper.assertTrue(FreightRadioRuntime.loadedEntity(level, moved.getBlockPos()) == moved, "Plot lookup failed");
            helper.assertTrue(moved.worldCenter().distanceTo(Vec3.atCenterOf(origin)) < 0.1, "Receiver used plot rather than world coordinates");
            Vec3 initial = moved.worldCenter();
            body.logicalPose().position().add(9, 0, 12);
            helper.assertTrue(moved.worldCenter().distanceTo(initial.add(9, 0, 12)) < 0.1, "Receiver failed to follow the moved structure");
        } finally {
            SubLevelContainer.getContainer(level).removeSubLevel(body, SubLevelRemovalReason.REMOVED);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 30)
    public static void createDisplayOutputsAndClearsMessage(GameTestHelper helper) {
        BlockPos receiverPos = new BlockPos(1, 1, 1);
        BlockPos linkPos = receiverPos.above();
        BlockPos signPos = receiverPos.east(2);
        helper.setBlock(receiverPos, GeneratedMod.FREIGHT_RECEIVER.get());
        helper.setBlock(linkPos, AllBlocks.DISPLAY_LINK.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP));
        helper.setBlock(signPos, Blocks.OAK_SIGN.defaultBlockState());
        var receiver = (FreightRadioBlockEntity) helper.getBlockEntity(receiverPos);
        var link = (DisplayLinkBlockEntity) helper.getBlockEntity(linkPos);
        var sign = (SignBlockEntity) helper.getBlockEntity(signPos);
        var sources = DisplaySource.getAll(helper.getLevel(), helper.absolutePos(receiverPos));
        helper.assertTrue(!sources.isEmpty(), "Receiver was not registered as a Create display source");
        link.activeSource = sources.getFirst();
        link.target(helper.absolutePos(signPos));
        sign.setText(sign.getFrontText().setMessage(3, Component.literal("Other text")), true);
        receiver.acceptMessage("Arrival\n\n  Dock 2");
        helper.assertTrue("Arrival".equals(sign.getFrontText().getMessage(0, false).getString()), "Display missed the received message");
        helper.assertTrue(sign.getFrontText().getMessage(1, false).getString().isEmpty(), "Blank line did not survive");
        helper.assertTrue("  Dock 2".equals(sign.getFrontText().getMessage(2, false).getString()), "Display lost the third line or indentation");
        receiver.acceptMessage("");
        helper.assertTrue(sign.getFrontText().getMessage(0, false).getString().isEmpty(), "Display retained an expired message");
        helper.assertTrue(sign.getFrontText().getMessage(2, false).getString().isEmpty(), "Display retained the old third line");
        helper.assertTrue("Other text".equals(sign.getFrontText().getMessage(3, false).getString()), "Display erased an unrelated sign line");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 30)
    public static void createDisplayRefreshesStationNotice(GameTestHelper helper) {
        BlockPos station = new BlockPos(1, 1, 1);
        BlockPos linkPos = station.above();
        BlockPos signPos = station.east(2);
        helper.setBlock(station, GeneratedMod.PLAYER_DISPATCH_STATION.get());
        helper.setBlock(linkPos, AllBlocks.DISPLAY_LINK.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP));
        helper.setBlock(signPos, Blocks.OAK_SIGN.defaultBlockState());
        var level = helper.getLevel();
        var data = PlayerStationData.get(level);
        BlockPos absoluteStation = helper.absolutePos(station);
        data.registerStation(level, absoluteStation, UUID.randomUUID());
        var link = (DisplayLinkBlockEntity) helper.getBlockEntity(linkPos);
        var sign = (SignBlockEntity) helper.getBlockEntity(signPos);
        try {
            var source = DisplaySource.get(ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "station_announcement"));
            helper.assertTrue(source != null && DisplaySource.getAll(level, absoluteStation).contains(source), "Station notice source missing");
            link.activeSource = source;
            link.target(helper.absolutePos(signPos));
            link.targetLine = 1;
            link.updateGatheredData();
            helper.assertTrue(data.setAnnouncement(absoluteStation, "Notice\nDock open"), "Station notice was not saved");
            StationDisplayRefresh.tick(level);
            helper.assertTrue("Notice".equals(sign.getFrontText().getMessage(1, false).getString()), "Notice was not refreshed at the selected row");
            helper.assertTrue("Dock open".equals(sign.getFrontText().getMessage(2, false).getString()), "Notice newline was lost");
            data.setAnnouncement(absoluteStation, "Closed");
            StationDisplayRefresh.tick(level);
            helper.assertTrue("Closed".equals(sign.getFrontText().getMessage(1, false).getString())
                    && sign.getFrontText().getMessage(2, false).getString().isEmpty(), "Shorter notice left stale text");
        } finally {
            data.removeStation(level, absoluteStation);
        }
        helper.succeed();
    }
}
