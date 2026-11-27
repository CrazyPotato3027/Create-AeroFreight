// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ponder;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.compat.create.BlazeBurnerFreightAccess;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;

/** Ponder demonstrations of station operation, cargo handling, and production. */
public final class AeroFreightPonderScenes {
    private static final int CAPTION = 90;
    private static final int CLICK = 28;
    // Give both overlays time to finish fading before showing the next one.
    private static final int OVERLAY_TAIL = 12;

    private AeroFreightPonderScenes() {}

    public static void stationBasics(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "station_basics", "Building a Freight Station", .94F);
        var core = new BlockPos(4, 2, 7);
        var platform = util.select().fromTo(3, 1, 2, 5, 1, 6);
        var front = util.vector().blockSurface(core, Direction.NORTH);
        var pad = util.vector().topOf(4, 1, 4);

        revealStation(scene, util, core);
        scene.world().showSection(platform, Direction.DOWN);
        scene.idle(15);
        outline(scene, platform, PonderPalette.BLUE);
        caption(scene, pad, "Find a wilderness station. Its freight platform is a single connected surface, one block below the core.");

        click(scene, front, ItemStack.EMPTY, false);
        caption(scene, front, "Right-click the core to view outgoing orders. A new station starts preparing its first orders on this visit.");

        outline(scene, platform, PonderPalette.GREEN);
        caption(scene, pad, "Before accepting, check the cargo dimensions, destination and reward. Keep the generation area clear.");

        click(scene, front, stack(GeneratedMod.NORMAL_ORDER_TICKET.get()), true);
        caption(scene, front, "Sneak-right-click the core with a Normal Order Ticket to refresh a normal order.");
        scene.markAsFinished();
    }

    public static void cargoTransport(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "cargo_transport", "Transporting Freight Cargo", .86F);
        var loading = util.select().fromTo(1, 1, 2, 3, 1, 6);
        var receiving = util.select().fromTo(5, 1, 2, 7, 1, 6);
        var destination = new BlockPos(6, 2, 1);
        var table = new BlockPos(1, 2, 7);
        scene.world().showSection(loading, Direction.DOWN);
        scene.idle(10);
        var cargo = scene.world().showIndependentSection(util.select().fromTo(1, 2, 2, 3, 4, 6), Direction.UP);
        scene.idle(15);
        caption(scene, util.vector().topOf(2, 4, 4), "Accept an order to generate its cargo on a suitable platform. The container shown here is 3 × 3 × 5.");

        scene.world().showSection(receiving, Direction.DOWN);
        revealStation(scene, util, destination);
        scene.idle(15);
        label(scene, util.vector().topOf(6, 1, 4), "Lift the intact Sable structure and carry it to the destination in your airship.");
        scene.world().moveSection(cargo, new Vec3(0, .75, 0), 18);
        scene.idle(18);
        scene.world().moveSection(cargo, new Vec3(4, 0, 0), 43);
        scene.idle(43);
        scene.world().moveSection(cargo, new Vec3(0, -.75, 0), 18);
        scene.idle(CAPTION - 18 - 43 + OVERLAY_TAIL);

        outline(scene, receiving, PonderPalette.GREEN);
        caption(scene, util.vector().topOf(destination), "Set the cargo down over a receiving platform, then use Deliver to submit the order and collect the reward.");
        scene.effects().indicateSuccess(destination);
        scene.world().hideIndependentSection(cargo, Direction.UP);
        scene.world().showSection(util.select().fromTo(table.below(), table), Direction.DOWN);
        scene.idle(15);
        click(scene, util.vector().topOf(table), stack(GeneratedMod.FREIGHT_COMPASS.get()), false);
        caption(scene, util.vector().topOf(table), "Bind a Freight Compass in the order's Freight Manifest slot. Insert it into a Navigation Table from Create Aeronautics to guide your airship.");
        scene.markAsFinished();
    }

    public static void dockingInterface(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "docking_interface", "Docking Freight Cargo", .99F);
        var connector = new BlockPos(4, 2, 2);
        var lever = connector.north();
        var port = new BlockPos(4, 2, 6);
        var connectorFace = util.vector().blockSurface(connector, Direction.SOUTH);
        // The Aeronautics connector extends one block beyond its housing face.
        var connectorTip = connectorFace.add(0, 0, 1);
        var portFace = util.vector().blockSurface(port, Direction.NORTH);
        var pull = connectorTip.subtract(portFace);
        scene.world().showSection(util.select().fromTo(lever.below(), connector), Direction.DOWN);
        var cargo = scene.world().showIndependentSection(util.select().fromTo(3, 1, 6, 5, 2, 7), Direction.DOWN);
        scene.idle(20);
        caption(scene, portFace, "Mount the Freight Interface on the movable cargo. Its port must face the Docking Connector from Create Aeronautics.");

        click(scene, util.vector().topOf(lever), ItemStack.EMPTY, false);
        scene.world().toggleRedstonePower(util.select().position(lever));
        dockingPower(scene, connector, true);
        scene.effects().indicateRedstone(lever);
        scene.overlay().showBigLine(PonderPalette.BLUE, connectorTip, portFace, 28);
        label(scene, connectorTip, "Apply redstone to the connector. When the ports are close and aligned, it draws the cargo in.");
        scene.idle(30);
        scene.world().moveSection(cargo, pull, 42);
        scene.idle(CAPTION - 30 + OVERLAY_TAIL);

        scene.effects().indicateSuccess(connector);
        caption(scene, portFace.add(pull), "When the ports meet, the connector holds the cargo in place.");

        scene.world().toggleRedstonePower(util.select().position(lever));
        dockingPower(scene, connector, false);
        label(scene, connectorFace, "Cut the redstone signal to release the cargo so it can be moved away.");
        scene.idle(20);
        scene.world().moveSection(cargo, pull.reverse(), 36);
        scene.idle(CAPTION - 20 + OVERLAY_TAIL);
        scene.markAsFinished();
    }

    public static void modifierOrders(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "modifier_orders", "Configuring Modifier Orders", .9F);
        var ticket = stack(GeneratedMod.MODIFIER_ORDER_TICKET.get());
        var desk = util.vector().of(3.5, 1.45, 3.5);
        var core = new BlockPos(2, 2, 6);
        var platform = util.select().fromTo(4, 1, 2, 6, 1, 6);

        click(scene, desk, ticket, false);
        caption(scene, desk, "Hold a blank Modifier Order Ticket and right-click in the air to open its editor.");
        caption(scene, desk, "Choose compatible size, shell, weight and reward terms, then confirm them on the ticket.");

        revealStation(scene, util, core);
        scene.world().showSection(platform, Direction.DOWN);
        scene.idle(15);
        var front = util.vector().blockSurface(core, Direction.NORTH);
        click(scene, front, ticket, false);
        caption(scene, front, "Right-click a Player Dispatch Station with the confirmed ticket. Accept the new order to generate its cargo.");

        scene.world().showSection(util.select().fromTo(4, 2, 2, 6, 4, 6), Direction.UP);
        scene.idle(15);
        scene.effects().indicateSuccess(core);
        caption(scene, util.vector().topOf(5, 4, 4), "Cargo properties and rewards follow the selected terms. For fragile cargo, the remaining shell integrity affects the reward.");
        scene.markAsFinished();
    }

    public static void dedicatedLineStation(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "dedicated_line_station", "Running a Dedicated Freight Line", .90F);
        var start = new BlockPos(1, 2, 4);
        var stop = new BlockPos(4, 2, 2);
        var end = new BlockPos(7, 2, 4);
        var loading = util.select().fromTo(0, 1, 5, 2, 1, 7);
        var receiving = util.select().fromTo(6, 1, 5, 8, 1, 7);
        var playerPlatform = util.select().fromTo(3, 1, 3, 5, 1, 4);
        var startTop = util.vector().topOf(start);
        var stopTop = util.vector().topOf(stop);
        var endTop = util.vector().topOf(end);
        var startFront = util.vector().blockSurface(start, Direction.NORTH);
        var endFront = util.vector().blockSurface(end, Direction.NORTH);
        var startBack = util.vector().blockSurface(start, Direction.SOUTH);
        var stopBack = util.vector().blockSurface(stop, Direction.SOUTH);

        revealStation(scene, util, start);
        revealStation(scene, util, stop);
        revealStation(scene, util, end);
        scene.idle(16);
        caption(scene, stopTop, "Wild and Player Dedicated Line Cores issue dedicated line orders once they belong to an enabled line with a suitable freight platform.");

        scene.rotateCameraY(180);
        scene.idle(48);
        click(scene, startBack, ItemStack.EMPTY, false);
        caption(scene, startBack, "Right-click the back of a Wild Dedicated Line Core to open the dedicated line editor.");
        click(scene, stopBack, ItemStack.EMPTY, false);
        caption(scene, stopBack, "At a Player Dedicated Line Core, choose Edit Lines in rear platform management. Make the core public so others can add it to their lines.");

        outline(scene, util.select().position(start), PonderPalette.GREEN);
        outline(scene, util.select().position(stop), PonderPalette.BLUE);
        outline(scene, util.select().position(end), PonderPalette.RED);
        scene.overlay().showLine(PonderPalette.WHITE, startTop, stopTop, CAPTION);
        scene.overlay().showLine(PonderPalette.WHITE, stopTop, endTop, CAPTION);
        caption(scene, stopTop, "Create a line and name it. On the map, select a start and an end, add any intermediate stops, then save.");
        caption(scene, stopTop, "The creator, authorized editors and administrators can edit the line. Anyone can use its orders at stations they can access.");

        scene.world().showSection(loading, Direction.DOWN);
        scene.world().showSection(receiving, Direction.DOWN);
        scene.world().showSection(playerPlatform, Direction.DOWN);
        scene.idle(16);
        outline(scene, loading, PonderPalette.BLUE);
        outline(scene, receiving, PonderPalette.GREEN);
        outline(scene, playerPlatform, PonderPalette.BLUE);
        caption(scene, util.vector().topOf(4, 1, 3), "Keep platforms clear. Scan and register platforms from the player core’s rear menu, then enable cargo generation or delivery.");

        scene.rotateCameraY(-180);
        scene.idle(48);
        click(scene, startFront, ItemStack.EMPTY, false);
        Vec3 trackOffset = new Vec3(0, .40, .22);
        showLineDirection(scene, startTop.add(trackOffset), stopTop.add(trackOffset), PonderPalette.GREEN);
        showLineDirection(scene, stopTop.add(trackOffset), endTop.add(trackOffset), PonderPalette.GREEN);
        Vec3 returnOffset = new Vec3(0, .40, -.22);
        showLineDirection(scene, endTop.add(returnOffset), stopTop.add(returnOffset), PonderPalette.RED);
        showLineDirection(scene, stopTop.add(returnOffset), startTop.add(returnOffset), PonderPalette.RED);
        caption(scene, startFront, "Right-click the front to select a line and accept orders. Green is outbound, red is inbound. An order can go to any eligible stop farther along that direction.");

        var cargo = scene.world().showIndependentSection(util.select().position(1, 2, 6), Direction.UP);
        scene.idle(14);
        outline(scene, receiving, PonderPalette.GREEN);
        label(scene, util.vector().topOf(7, 1, 6), "Accept an order to generate its cargo. Carry it to the station named on the order card and set it down over a receiving platform.");
        scene.world().moveSection(cargo, new Vec3(0, .85, 0), 16);
        scene.idle(16);
        scene.world().moveSection(cargo, new Vec3(6, 0, 0), 43);
        scene.idle(43);
        scene.world().moveSection(cargo, new Vec3(0, -.85, 0), 16);
        scene.idle(CAPTION - 16 - 43 + OVERLAY_TAIL);

        click(scene, endFront, ItemStack.EMPTY, false);
        label(scene, endFront, "Open the destination core and choose Deliver to submit the cargo and collect your reward.");
        scene.idle(28);
        scene.effects().indicateSuccess(end);
        scene.world().hideIndependentSection(cargo, Direction.UP);
        scene.idle(CAPTION - 28 + OVERLAY_TAIL);
        scene.markAsFinished();
    }

    private static void showLineDirection(SceneBuilder scene, Vec3 from, Vec3 to, PonderPalette color) {
        scene.overlay().showLine(color, from, to, CAPTION);
        Vec3 head = from.lerp(to, .62);
        Vec3 along = to.subtract(from).normalize();
        Vec3 tail = head.subtract(along.scale(.34));
        Vec3 side = new Vec3(-along.z, 0, along.x).scale(.18);
        scene.overlay().showLine(color, tail.add(side), head, CAPTION);
        scene.overlay().showLine(color, tail.subtract(side), head, CAPTION);
    }

    public static void playerStation(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "player_station", "Managing a Player Freight Station", .9F);
        var core = new BlockPos(4, 2, 6);
        var friend = new BlockPos(7, 2, 7);
        var first = util.select().fromTo(1, 1, 2, 3, 1, 6);
        var second = util.select().fromTo(5, 1, 2, 7, 1, 6);
        var front = util.vector().blockSurface(core, Direction.NORTH);
        var back = util.vector().blockSurface(core, Direction.SOUTH);
        var card = stack(GeneratedMod.FRIENDSHIP_CARD.get());

        revealStation(scene, util, core);
        scene.idle(15);
        caption(scene, front, "Place the core on fixed ground. The player who places it becomes the owner.");
        click(scene, front, ItemStack.EMPTY, false);
        caption(scene, front, "Right-click the front to browse orders, accept them and submit delivered cargo.");
        click(scene, front, stack(GeneratedMod.SPECIAL_ORDER_TICKET.get()), true);
        caption(scene, front, "Sneak-right-click the core with a Normal or Special Order Ticket to refresh the corresponding orders.");

        scene.rotateCameraY(180);
        scene.idle(48);
        click(scene, back, ItemStack.EMPTY, false);
        scene.world().showSection(first.add(second), Direction.DOWN);
        scene.idle(15);
        caption(scene, back, "The owner or an administrator can open platform management from the back. Scan, then double-click a platform on the map to claim it.");
        outline(scene, first, PonderPalette.BLUE);
        outline(scene, second, PonderPalette.GREEN);
        caption(scene, util.vector().topOf(core), "Set each platform to generate cargo, receive deliveries, or both.");

        scene.overlay().showControls(back, Pointing.DOWN, CLICK).withItem(card);
        scene.idle(CLICK + OVERLAY_TAIL);
        caption(scene, back, "Create a Friendship Card in platform management and give it to the other station's owner.");

        scene.rotateCameraY(-180);
        revealStation(scene, util, friend);
        scene.idle(48);
        var friendFront = util.vector().blockSurface(friend, Direction.NORTH);
        click(scene, friendFront, card, true);
        scene.overlay().showBigLine(PonderPalette.GREEN, util.vector().topOf(friend), util.vector().topOf(core), CAPTION);
        caption(scene, friendFront, "The recipient sneak-right-clicks their own station with the card to add your station. The card is reusable.");
        stationDisplay(scene, util, core);
        scene.markAsFinished();
    }

    private static void stationDisplay(SceneBuilder scene, SceneBuildingUtil util, BlockPos core) {
        var westPanel = new BlockPos(1, 2, 1);
        var link = core.west();
        var boardFront = util.vector().blockSurface(westPanel.east(), Direction.NORTH);
        AeroFreightPonderDisplay.showPoweredBoard(scene, util, westPanel, Direction.EAST);
        click(scene, boardFront, AllBlocks.DISPLAY_LINK.asStack(), false);
        caption(scene, boardFront, "Bind a Create Display Link to the powered Flap Display, then attach the link to the station core.");

        scene.world().showSection(util.select().position(link), Direction.DOWN);
        scene.idle(12);
        AeroFreightPonderDisplay.writeMessage(scene, westPanel, "24", "");
        scene.overlay().showBigLine(PonderPalette.BLUE, util.vector().topOf(link),
                util.vector().topOf(westPanel.east()), CAPTION);
        caption(scene, util.vector().topOf(link),
                "Set the core as the source. This board shows total deliveries. You can also choose total likes or the station notice.");
    }

    public static void manifestBurner(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "manifest_burner", "Creating a Freight Manager", 1.13F);
        var burner = new BlockPos(4, 2, 4);
        var manifest = stack(GeneratedMod.FREIGHT_MANIFEST.get());
        var hand = util.vector().of(4.5, 1.5, 3);
        var front = util.vector().blockSurface(burner, Direction.NORTH);

        click(scene, hand, manifest, false);
        caption(scene, hand, "Right-click while holding a Freight Manifest to view your accepted orders.");

        scene.world().showSection(util.select().fromTo(burner.below(), burner), Direction.DOWN);
        scene.idle(15);
        click(scene, front, manifest, true);
        caption(scene, front, "Sneak-right-click a Create Blaze Burner with the manifest to bind it.");

        scene.world().modifyBlockEntity(burner, BlazeBurnerBlockEntity.class, blockEntity ->
                ((BlazeBurnerFreightAccess) blockEntity).createAeroFreight$setManifestKeeper(true));
        scene.effects().indicateSuccess(burner);
        caption(scene, util.vector().topOf(burner), "The manifest is consumed. The headset identifies the bound Freight Manager.");

        click(scene, front, ItemStack.EMPTY, false);
        caption(scene, front, "Right-click the manager to open your own Freight Manifest.");

        label(scene, front, "The manager no longer accepts fuel. Breaking it drops the Blaze Burner and a Freight Manifest.");
        scene.idle(30);
        scene.world().destroyBlock(burner);
        var drop = util.vector().centerOf(burner);
        scene.world().createItemEntity(drop, new Vec3(-.08, .15, 0), AllBlocks.BLAZE_BURNER.asStack());
        scene.world().createItemEntity(drop, new Vec3(.08, .15, 0), manifest);
        scene.idle(CAPTION - 30 + OVERLAY_TAIL);
        scene.markAsFinished();
    }

    public static void packingMachine(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "packing_machine", "Packing Freight Materials", .97F);
        var drive = showMachine(scene, util);
        caption(scene, util.vector().topOf(INPUT_FUNNEL), "The Packing Machine turns items into Packed Cargo.");
        feedMachine(scene, util, drive, new ItemStack(Items.POTATO, 64), "Supply items listed in the configuration…");
        exportProduct(scene, util, drive, stack(GeneratedMod.PACKED_CARGO.get()), "…and the machine produces Packed Cargo.");
        machineComparator(scene, util, "Place a comparator at the same height with its two input torches toward the machine.", "The comparator signal increases with processing progress. Empty progress gives zero.", "Each finished product briefly sends signal strength 15. The lamp stays lit longer here so the pulse is visible.");
    }

    public static void orderMachine(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "order_machine", "Producing Order Tickets", .97F);
        var drive = showMachine(scene, util);
        var front = util.vector().blockSurface(MACHINE, Direction.NORTH);
        click(scene, front, ItemStack.EMPTY, false);
        caption(scene, front, "Right-click the machine to choose Normal or Special Order Tickets. Switching modes keeps the progress already accumulated.");
        feedMachine(scene, util, drive, new ItemStack(GeneratedMod.PACKED_CARGO.get(), 8),
                "Supply some Packed Cargo…");
        exportProduct(scene, util, drive, stack(GeneratedMod.NORMAL_ORDER_TICKET.get()), "…and the machine produces Order Tickets.");
        machineComparator(scene, util, "Place a comparator at the same height with its two input torches toward the machine.", "The comparator signal increases with processing progress. Empty progress gives zero.", "Each finished product briefly sends signal strength 15. The lamp stays lit longer here so the pulse is visible.");
    }

    private static final BlockPos MACHINE = new BlockPos(4, 2, 4);
    private static final BlockPos INPUT_START = new BlockPos(3, 1, 1);
    private static final BlockPos INPUT_END = new BlockPos(3, 1, 4);
    private static final BlockPos OUTPUT_START = new BlockPos(5, 1, 4);
    private static final BlockPos OUTPUT_END = new BlockPos(5, 1, 1);
    private static final BlockPos INPUT_FUNNEL = INPUT_END.above();
    private static final BlockPos OUTPUT_FUNNEL = OUTPUT_START.above();

    private static CreateSceneBuilder.WorldInstructions showMachine(SceneBuilder scene, SceneBuildingUtil util) {
        var drive = new CreateSceneBuilder(scene).world();
        var in = util.select().fromTo(INPUT_START, INPUT_END);
        var out = util.select().fromTo(OUTPUT_START, OUTPUT_END);
        var inputMotor = util.select().position(INPUT_START.west());
        var outputMotor = util.select().position(OUTPUT_END.east());
        scene.world().showSection(util.select().fromTo(MACHINE.below(), MACHINE), Direction.DOWN);
        scene.idle(8);
        scene.world().showSection(in.add(inputMotor).add(util.select().position(INPUT_FUNNEL)), Direction.DOWN);
        scene.idle(8);
        scene.world().showSection(out.add(outputMotor).add(util.select().position(OUTPUT_FUNNEL)), Direction.DOWN);
        initializeBelt(scene, INPUT_START, Direction.SOUTH, 4);
        initializeBelt(scene, OUTPUT_START, Direction.NORTH, 4);
        drive.setKineticSpeed(in.add(inputMotor), 48);
        drive.setKineticSpeed(out.add(outputMotor), -48);
        scene.idle(15);
        return drive;
    }

    private static void initializeBelt(SceneBuilder scene, BlockPos start,
                                       Direction direction, int length) {
        for (int i = 0; i < length; i++) {
            int index = i;
            var at = start.relative(direction, index);
            scene.world().modifyBlockEntity(at, BeltBlockEntity.class, belt -> {
                belt.setController(start);
                belt.beltLength = length;
                belt.index = index;
            });
        }
    }

    private static void feedMachine(SceneBuilder scene, SceneBuildingUtil util,
                                    CreateSceneBuilder.WorldInstructions drive, ItemStack input, String text) {
        label(scene, util.vector().topOf(INPUT_FUNNEL), text);
        scene.idle(14);
        drive.createItemOnBelt(INPUT_START, Direction.UP, input);
        scene.idle(29);
        drive.flapFunnel(INPUT_FUNNEL, false);
        drive.removeItemsFromBelt(INPUT_END);
        scene.idle(CAPTION - 14 - 29 + OVERLAY_TAIL);
    }

    private static void exportProduct(SceneBuilder scene, SceneBuildingUtil util,
                                      CreateSceneBuilder.WorldInstructions drive, ItemStack output, String text) {
        label(scene, util.vector().topOf(OUTPUT_FUNNEL), text);
        scene.idle(20);
        scene.effects().indicateSuccess(MACHINE);
        drive.flapFunnel(OUTPUT_FUNNEL, true);
        drive.createItemOnBelt(OUTPUT_START, Direction.UP, output);
        scene.idle(CAPTION - 20 + OVERLAY_TAIL);
    }

    private static void machineComparator(SceneBuilder scene, SceneBuildingUtil util,
                                          String placement, String progress, String completion) {
        var comparator = MACHINE.north();
        var wire = comparator.north();
        var lamp = wire.north(2);
        scene.world().showSection(util.select().fromTo(comparator.below(), lamp), Direction.DOWN);
        scene.idle(15);
        caption(scene, util.vector().topOf(comparator), placement);

        comparatorSignal(scene, comparator, wire, lamp, 7);
        scene.effects().indicateRedstone(wire);
        caption(scene, util.vector().topOf(wire), progress);

        comparatorSignal(scene, comparator, wire, lamp, 0);
        scene.idle(12);
        comparatorSignal(scene, comparator, wire, lamp, 15);
        scene.effects().indicateRedstone(lamp);
        label(scene, util.vector().topOf(lamp), completion);
        scene.idle(26);
        comparatorSignal(scene, comparator, wire, lamp, 0);
        scene.idle(CAPTION - 26 + OVERLAY_TAIL);
        scene.markAsFinished();
    }

    private static void comparatorSignal(SceneBuilder scene, BlockPos comparator, BlockPos wire, BlockPos lamp, int power) {
        scene.world().modifyBlock(comparator, state -> state.setValue(BlockStateProperties.POWERED, power > 0), false);
        scene.world().modifyBlockEntity(comparator, ComparatorBlockEntity.class, be -> be.setOutputSignal(power));
        scene.world().modifyBlock(wire, state -> state.setValue(BlockStateProperties.POWER, power), false);
        scene.world().modifyBlock(wire.north(),
                state -> state.setValue(BlockStateProperties.POWER, Math.max(0, power - 1)), false);
        scene.world().modifyBlock(lamp, state -> state.setValue(BlockStateProperties.LIT, power > 0), false);
    }

    private static void dockingPower(SceneBuilder scene, BlockPos connector, boolean powered) {
        scene.world().modifyBlock(connector, state -> {
            var extended = state.getBlock().getStateDefinition().getProperty("extended");
            state = state.setValue(BlockStateProperties.POWERED, powered);
            return extended instanceof BooleanProperty property ? state.setValue(property, powered) : state;
        }, false);
    }

    private static void revealStation(SceneBuilder scene, SceneBuildingUtil util, BlockPos core) {
        scene.world().showSection(util.select().fromTo(core.below(), core), Direction.DOWN);
    }

    private static void begin(SceneBuilder scene, String id, String title, float scale) {
        scene.title(id, title);
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(scale);
        scene.showBasePlate();
        scene.idle(10);
    }

    private static void caption(SceneBuilder scene, Vec3 target, String text) {
        label(scene, target, text);
        scene.idle(CAPTION + OVERLAY_TAIL);
    }

    private static void label(SceneBuilder scene, Vec3 target, String text) {
        scene.overlay().showText(CAPTION).attachKeyFrame().text(text).pointAt(target);
    }

    private static void click(SceneBuilder scene, Vec3 target, ItemStack item, boolean sneak) {
        var control = scene.overlay().showControls(target, Pointing.DOWN, CLICK).rightClick();
        if (!item.isEmpty()) control.withItem(item);
        if (sneak) control.whileSneaking();
        scene.idle(CLICK + OVERLAY_TAIL);
    }

    private static void outline(SceneBuilder scene, Selection selection, PonderPalette color) {
        scene.overlay().showOutline(color, new Object(), selection, CAPTION);
    }

    private static ItemStack stack(ItemLike item) {
        return new ItemStack(item);
    }
}
