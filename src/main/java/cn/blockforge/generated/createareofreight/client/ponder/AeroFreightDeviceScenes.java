// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ponder;

import cn.blockforge.generated.createareofreight.block.PrivateRedstoneBlock;
import cn.blockforge.generated.createareofreight.block.PrivateRedstoneEntity;
import com.simibubi.create.AllItems;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlockEntity;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;

/** Ponder lessons for the freight radio and physics tractor. */
final class AeroFreightDeviceScenes {
    private static final int CAPTION = 85;
    private static final int OVERLAY_TAIL = 12;
    private static final int CLICK = 24;
    private static final BlockPos TRACTOR = new BlockPos(3, 2, 4);
    private static final BlockPos TRACTOR_TARGET = new BlockPos(7, 2, 4);

    private AeroFreightDeviceScenes() {}

    static void freightTransmitter(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "freight_transmitter", "Broadcasting Freight Messages");
        var transmitter = new BlockPos(3, 2, 3);
        var lever = new BlockPos(4, 2, 3);
        var receiver = new BlockPos(6, 2, 5);
        var front = util.vector().blockSurface(transmitter, Direction.NORTH);

        scene.world().showSection(util.select().fromTo(2, 1, 3, 4, 1, 3)
                .add(util.select().position(transmitter)), Direction.DOWN);
        scene.idle(12);
        caption(scene, front, "Install the transmitter on fixed ground. Only the player who places it can edit its message.");
        rightClick(scene, front);
        caption(scene, front, "Write and save a message of up to 100 characters. Line breaks are preserved.");

        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(receiver.below(), receiver), Direction.DOWN);
        scene.idle(12);
        scene.world().toggleRedstonePower(util.select().position(lever));
        lamp(scene, transmitter, 1);
        scene.effects().indicateRedstone(lever);
        scene.overlay().showBigLine(PonderPalette.GREEN, util.vector().topOf(transmitter),
                util.vector().topOf(receiver), CAPTION);
        caption(scene, front, "Redstone starts the broadcast. A green lamp means nearby freight receivers can read the message.");

        lamp(scene, transmitter, 2);
        caption(scene, front, "A red lamp means the powered station cannot broadcast. Use a non-empty message that passes the station notice filter.");

        scene.world().toggleRedstonePower(util.select().position(lever));
        lamp(scene, transmitter, 0);
        caption(scene, front, "Remove the redstone signal to stop broadcasting. The lamp goes out.");
        scene.markAsFinished();
    }

    static void freightReceiver(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "freight_receiver", "Receiving Freight Messages");
        var receiver = new BlockPos(4, 2, 4);
        var near = new BlockPos(1, 2, 2);
        var far = new BlockPos(7, 2, 1);
        var lever = new BlockPos(3, 2, 4);
        var observer = new BlockPos(4, 2, 5);
        var lamp = new BlockPos(4, 2, 6);
        var link = new BlockPos(5, 2, 4);
        var board = new BlockPos(5, 2, 2);
        var top = util.vector().topOf(receiver);

        scene.world().showSection(util.select().fromTo(receiver.below(), receiver), Direction.DOWN);
        scene.idle(10);
        caption(scene, top, "Install the receiver at a station or aboard a Sable vehicle.");
        rightClick(scene, top);
        caption(scene, top, "Hold right-click and drag to set the horizontal range from 1 to 64 chunks. Release to save.");

        scene.world().showSection(util.select().fromTo(near.below(), near)
                .add(util.select().fromTo(far.below(), far)), Direction.DOWN);
        scene.idle(12);
        scene.overlay().showBigLine(PonderPalette.GREEN, util.vector().topOf(near), top, CAPTION);
        caption(scene, top, "The receiver selects the nearest active transmitter in range that is loaded for its owner. Range does not load chunks.");

        scene.world().showSection(util.select().fromTo(lever.below(), lever), Direction.DOWN);
        scene.idle(8);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.effects().indicateRedstone(lever);
        caption(scene, util.vector().topOf(lever), "The receiver checks every 5 seconds. A new redstone signal makes it check immediately.");

        scene.world().showSection(util.select().fromTo(observer.below(), lamp), Direction.DOWN);
        scene.idle(10);
        scene.world().toggleRedstonePower(util.select().position(observer));
        scene.world().modifyBlock(lamp, state -> state.setValue(BlockStateProperties.LIT, true), false);
        scene.effects().indicateRedstone(observer);
        scene.overlay().showText(CAPTION).attachKeyFrame()
                .text("Aim an Observer at the receiver. A change in the received text produces one redstone pulse.")
                .pointAt(util.vector().topOf(observer));
        scene.idle(10);
        scene.world().toggleRedstonePower(util.select().position(observer));
        scene.world().modifyBlock(lamp, state -> state.setValue(BlockStateProperties.LIT, false), false);
        scene.idle(CAPTION - 10 + OVERLAY_TAIL);

        AeroFreightPonderDisplay.showPoweredBoard(scene, util, board.west(), Direction.WEST);
        caption(scene, util.vector().topOf(board.west(2)),
                "Drive the Flap Display through a cogwheel beside its panels.");
        var boardFront = util.vector().blockSurface(board, Direction.NORTH);
        scene.overlay().showControls(boardFront, Pointing.DOWN, CLICK)
                .withItem(AllBlocks.DISPLAY_LINK.asStack()).rightClick();
        scene.idle(CLICK + OVERLAY_TAIL);
        caption(scene, boardFront, "Right-click the display while holding a Create Display Link. Then place the link on the side of the receiver.");
        scene.world().showSection(util.select().position(link), Direction.DOWN);
        scene.idle(12);
        AeroFreightPonderDisplay.writeMessage(scene, board.west(), "DOCK 3", "READY");
        scene.overlay().showBigLine(PonderPalette.BLUE, util.vector().topOf(link), util.vector().topOf(board), CAPTION);
        caption(scene, util.vector().topOf(link),
                "Select Received Freight Message as the Display Link source. Line breaks are preserved on supported displays.");
        scene.markAsFinished();
    }

    static void privateRedstone(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("private_redstone", "Private Redstone Devices");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(.95f);
        scene.showBasePlate();

        var sender = new BlockPos(1, 2, 4);
        var lever = sender.south();
        var sameOwner = new BlockPos(4, 2, 2);
        var otherOwner = new BlockPos(4, 2, 4);
        var publicReceiver = new BlockPos(4, 2, 6);
        var senderTop = Vec3.atLowerCornerOf(sender).add(.5, .68, .5);
        var receiverTop = Vec3.atLowerCornerOf(sameOwner).add(.5, .68, .5);
        var red = new ItemStack(Items.REDSTONE);
        var blue = new ItemStack(Items.LAPIS_LAZULI);

        scene.world().showSection(util.select().fromTo(sender.below(), sender), Direction.DOWN);
        scene.idle(12);
        scene.overlay().showControls(senderTop, Pointing.DOWN, CLICK).withItem(AllItems.GOGGLES.asStack());
        scene.idle(CLICK + OVERLAY_TAIL);
        caption(scene, senderTop, "Private blocks bind to the player who places them. Engineer's Goggles show the owner.");

        scene.world().showSection(util.select().fromTo(sameOwner.below(), sameOwner), Direction.DOWN);
        scene.idle(12);
        scene.overlay().showControls(receiverTop, Pointing.DOWN, CLICK).whileSneaking().rightClick();
        scene.idle(CLICK + OVERLAY_TAIL);
        scene.world().modifyBlock(sameOwner, state -> state.setValue(PrivateRedstoneBlock.RECEIVER, true), false);
        caption(scene, receiverTop, "Sneak and right-click a Private Redstone Link to switch between sending and receiving.");

        showPrivateFrequency(scene, sender, 0, red);
        showPrivateFrequency(scene, sender, 1, blue);
        scene.world().modifyBlockEntity(sameOwner, PrivateRedstoneEntity.class, link -> {
            link.setFrequency(0, red);
            link.setFrequency(1, blue);
        });
        caption(scene, senderTop, "Right-click the two frequency slots with items. Both ends must use the same items in the same order.");

        scene.world().showSection(util.select().fromTo(lever.below(), lever), Direction.DOWN);
        scene.idle(12);
        scene.overlay().showControls(util.vector().centerOf(lever), Pointing.DOWN, CLICK).rightClick();
        scene.idle(CLICK + OVERLAY_TAIL);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.effects().indicateRedstone(lever);
        scene.world().modifyBlocks(util.select().position(sender).add(util.select().position(sameOwner)),
                state -> state.setValue(PrivateRedstoneBlock.POWERED, true), false);
        scene.overlay().showBigLine(PonderPalette.GREEN, senderTop, receiverTop, CAPTION);
        caption(scene, receiverTop, "Apply redstone to the sender. The private receiver responds when the owner and frequency both match.");

        scene.world().showSection(util.select().fromTo(otherOwner.below(), otherOwner), Direction.DOWN);
        scene.world().modifyBlockEntity(otherOwner, PrivateRedstoneEntity.class, link -> {
            link.setFrequency(0, red);
            link.setFrequency(1, blue);
        });
        scene.idle(12);
        scene.overlay().showOutline(PonderPalette.RED, "other_owner", util.select().position(otherOwner), CAPTION);
        caption(scene, util.vector().topOf(otherOwner), "A private receiver belonging to another player stays off, even on the same frequency.");

        scene.world().showSection(util.select().fromTo(publicReceiver.below(), publicReceiver), Direction.DOWN);
        scene.world().modifyBlockEntity(publicReceiver, RedstoneLinkBlockEntity.class, link -> {
            var behaviour = link.getBehaviour(LinkBehaviour.TYPE);
            if (behaviour != null) {
                behaviour.setFrequency(true, red);
                behaviour.setFrequency(false, blue);
            }
        });
        scene.idle(12);
        scene.world().modifyBlock(publicReceiver, state -> state.setValue(BlockStateProperties.POWERED, true), false);
        scene.overlay().showBigLine(PonderPalette.BLUE, senderTop, util.vector().topOf(publicReceiver), CAPTION);
        caption(scene, util.vector().topOf(publicReceiver), "Private senders also broadcast to ordinary Create receivers on the same frequency.");
        scene.markAsFinished();
    }

    private static void showPrivateFrequency(SceneBuilder scene, BlockPos pos, int slot, ItemStack item) {
        Vec3 target = Vec3.atLowerCornerOf(pos).add(.5, .26, (slot == 0 ? 10.5 : 5.5) / 16);
        scene.overlay().showControls(target, Pointing.DOWN, CLICK).withItem(item).rightClick();
        scene.idle(CLICK);
        scene.world().modifyBlockEntity(pos, PrivateRedstoneEntity.class, link -> link.setFrequency(slot, item));
        scene.idle(OVERLAY_TAIL);
    }

    static void physicsTractor(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "physics_tractor", "Operating a Physics Tractor");
        var lever = TRACTOR.above();
        var sideMotor = new BlockPos(3, 2, 2);
        var sideDrive = util.select().fromTo(TRACTOR.north(), sideMotor);
        var drive = new CreateSceneBuilder(scene).world();
        Vec3 lens = util.vector().blockSurface(TRACTOR, Direction.EAST);
        Vec3 hitFace = util.vector().blockSurface(TRACTOR_TARGET, Direction.WEST);

        var cargo = scene.world().showIndependentSection(util.select().position(TRACTOR_TARGET), Direction.DOWN);
        showRearDrive(scene, util, drive);
        var beam = new TractorBeamElement(scene, TRACTOR, Direction.EAST, TRACTOR_TARGET, cargo);
        caption(scene, util.vector().blockSurface(TRACTOR, Direction.WEST),
                "Connect Create rotational power to the rear shaft. The tractor needs at least 64 RPM and sufficient stress capacity.");

        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(12);
        caption(scene, lens, "The amber beam shows where the tractor is aimed. Aim it at a separate Sable structure.");

        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.effects().indicateRedstone(lever);
        beam.setMode(scene, TractorBeamElement.Mode.SEARCHING);
        scene.idle(14);
        beam.setMode(scene, TractorBeamElement.Mode.HOLDING);
        caption(scene, hitFace,
                "Apply redstone to grab the target. A rigid connection holds its position and orientation relative to the tractor.");

        scene.world().showSection(sideDrive.add(util.select().position(sideMotor.below())), Direction.DOWN);
        scene.idle(12);
        scene.overlay().showText(CAPTION).attachKeyFrame()
                .text("Drive either side shaft at 16 RPM or faster to change the distance. Reverse it to switch between pulling in and pushing out.")
                .pointAt(util.vector().blockSurface(TRACTOR, Direction.NORTH));
        scene.idle(45);
        drive.setKineticSpeed(sideDrive, 64);
        scene.world().moveSection(cargo, new Vec3(-1, 0, 0), 20);
        scene.idle(22);
        drive.setKineticSpeed(sideDrive, 0);
        scene.idle(CAPTION - 45 - 22 + OVERLAY_TAIL);

        scene.world().toggleRedstonePower(util.select().position(lever));
        beam.setMode(scene, TractorBeamElement.Mode.AIMING);
        caption(scene, util.vector().topOf(lever), "Remove redstone to release the structure. It can move freely again.");

        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.effects().indicateRedstone(lever);
        beam.setMode(scene, TractorBeamElement.Mode.SEARCHING);
        scene.idle(14);
        beam.setMode(scene, TractorBeamElement.Mode.HOLDING);
        scene.idle(16);
        beam.setMode(scene, TractorBeamElement.Mode.AIMING);
        scene.overlay().showOutline(PonderPalette.RED, "tractor_overload", util.select().position(TRACTOR), CAPTION);
        caption(scene, lens, "If the load exceeds the rated force, overload protection releases the target and locks the tractor in standby.");

        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.overlay().showText(CAPTION).attachKeyFrame()
                .text("Turn redstone off, then back on to reset the protection. Holding the signal on keeps the tractor in standby.")
                .pointAt(util.vector().topOf(lever));
        scene.idle(34);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.effects().indicateRedstone(lever);
        beam.setMode(scene, TractorBeamElement.Mode.SEARCHING);
        scene.idle(14);
        beam.setMode(scene, TractorBeamElement.Mode.HOLDING);
        scene.idle(CAPTION - 48 + OVERLAY_TAIL);
        scene.markAsFinished();
    }

    static void tractionAnchor(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "traction_anchor", "Protecting Cargo with a Traction Anchor");
        var anchor = TRACTOR_TARGET.north();
        var anchorSwitch = anchor.north();
        var tractorSwitch = TRACTOR.above();
        var cargo = util.select().fromTo(anchor, TRACTOR_TARGET);
        var target = util.vector().blockSurface(TRACTOR_TARGET, Direction.WEST);
        var drive = new CreateSceneBuilder(scene).world();

        scene.world().showSection(cargo.add(util.select().position(anchorSwitch)), Direction.DOWN);
        scene.world().showSection(util.select().position(tractorSwitch), Direction.DOWN);
        showRearDrive(scene, util, drive);
        var beam = new TractorBeamElement(scene, TRACTOR, Direction.EAST, TRACTOR_TARGET, null);
        caption(scene, util.vector().blockSurface(anchor, Direction.NORTH),
                "Install a Traction Anchor on the Sable structure you want to protect.");

        anchorPower(scene, util, anchor, anchorSwitch, true);
        scene.world().toggleRedstonePower(util.select().position(tractorSwitch));
        scene.effects().indicateRedstone(tractorSwitch);
        beam.setMode(scene, TractorBeamElement.Mode.SEARCHING);
        scene.overlay().showOutline(PonderPalette.RED, "protected_cargo", cargo, CAPTION);
        caption(scene, util.vector().topOf(anchorSwitch),
                "Power the anchor with redstone. Its red lights show that the tractor cannot grab any block on this structure.");

        anchorPower(scene, util, anchor, anchorSwitch, false);
        beam.setMode(scene, TractorBeamElement.Mode.HOLDING);
        scene.effects().indicateSuccess(TRACTOR_TARGET);
        caption(scene, target, "Turn the anchor off to let the tractor grab the structure again.");

        anchorPower(scene, util, anchor, anchorSwitch, true);
        beam.setMode(scene, TractorBeamElement.Mode.SEARCHING);
        caption(scene, util.vector().topOf(anchorSwitch), "Powering the anchor also releases a structure that is already being held.");
        scene.markAsFinished();
    }

    private static void showRearDrive(SceneBuilder scene, SceneBuildingUtil util,
                                      CreateSceneBuilder.WorldInstructions drive) {
        var motor = TRACTOR.west(2);
        var shafts = util.select().fromTo(motor, TRACTOR);
        scene.world().showSection(shafts.add(util.select().position(TRACTOR.below()))
                .add(util.select().position(motor.below())), Direction.DOWN);
        scene.idle(12);
        drive.setKineticSpeed(shafts, 128);
    }

    private static void anchorPower(SceneBuilder scene, SceneBuildingUtil util, BlockPos anchor, BlockPos lever, boolean powered) {
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.world().modifyBlock(anchor, state -> state.setValue(BlockStateProperties.POWERED, powered), false);
        if (powered) scene.effects().indicateRedstone(lever);
    }

    private static void begin(SceneBuilder scene, String id, String title) {
        scene.title(id, title);
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(.85F);
        scene.showBasePlate();
        scene.idle(10);
    }

    private static void caption(SceneBuilder scene, Vec3 at, String text) {
        scene.overlay().showText(CAPTION).attachKeyFrame().text(text).pointAt(at);
        scene.idle(CAPTION + OVERLAY_TAIL);
    }

    private static void rightClick(SceneBuilder scene, Vec3 at) {
        scene.overlay().showControls(at, Pointing.DOWN, CLICK).rightClick();
        scene.idle(CLICK + OVERLAY_TAIL);
    }

    private static void lamp(SceneBuilder scene, BlockPos at, int value) {
        scene.world().modifyBlock(at, state -> {
            var property = state.getBlock().getStateDefinition().getProperty("lamp");
            return property instanceof IntegerProperty lamp ? state.setValue(lamp, value) : state;
        }, false);
    }

}
