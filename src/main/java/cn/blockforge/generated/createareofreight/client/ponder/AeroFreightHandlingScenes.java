// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ponder;

import cn.blockforge.generated.createareofreight.block.FreightCageBlockEntity;
import cn.blockforge.generated.createareofreight.block.FreightCageCatcherBlock;
import cn.blockforge.generated.createareofreight.block.NavigationChamberBlock;
import cn.blockforge.generated.createareofreight.block.NavigationChamberBlockEntity;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import dev.simulated_team.simulated.index.SimDataComponents;
import dev.simulated_team.simulated.index.SimNavigationTargets;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;
import java.util.Optional;

final class AeroFreightHandlingScenes {
    private static final int CAPTION_TICKS = 100;
    private static final BlockPos CAGE = new BlockPos(2, 1, 3);
    private static final BlockPos DOOR = CAGE.east();
    private static final String PIG_ID = "minecraft:pig";

    private AeroFreightHandlingScenes() {}

    static void freightCage(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "freight_cage", "Transporting Animals in a Freight Cage");
        var lower = util.select().fromTo(CAGE, CAGE.offset(1, 0, 1));
        var upper = util.select().fromTo(CAGE.above(), CAGE.offset(1, 1, 1));
        var door = util.vector().blockSurface(DOOR, Direction.NORTH);
        scene.world().showSection(lower, Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(upper, Direction.DOWN);
        scene.overlay().showOutline(PonderPalette.BLUE, "cage", lower.add(upper), CAPTION_TICKS);
        caption(scene, util.vector().topOf(CAGE.above()),
                "Build a square Freight Cage base. When extending it upward, enough blocks in your inventory lets you add a full layer. Sneak to place one block.");
        caption(scene, util.vector().topOf(CAGE.above()),
                "The 1×1, 2×2, 3×3 and 5×5 bases can be up to 2, 3, 5 and 8 blocks high respectively.");

        var front = util.vector().centerOf(DOOR.north()).subtract(0, 0.5, 0);
        var pig = showPig(scene, front, 10);
        scene.idle(8);
        click(scene, door, new ItemStack(Items.LEAD));
        caption(scene, door, "Lead a nearby animal with a Lead, then right-click the cage. Its hitbox must fit inside the cage.");

        scene.world().modifyEntity(pig, Entity::discard);
        showCaptive(scene, util, true);
        caption(scene, util.vector().centerOf(DOOR), "One animal travels inside the cage, including when the cage is assembled into a Sable structure.");

        click(scene, door, ItemStack.EMPTY);
        caption(scene, door, "With an empty hand, right-click the side with the lock to release the animal. Leave room in front of the door.");
        showCaptive(scene, util, false);
        showPig(scene, front, 10);
        scene.idle(24);
        scene.markAsFinished();
    }

    static void freightCageCatcher(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "freight_cage_catcher", "Capturing Animals with Redstone");
        BlockPos roof = CAGE.above(2);
        BlockPos lever = roof.east().north();
        var roofArea = util.select().fromTo(roof, roof.offset(1, 0, 1));
        scene.world().showSection(util.select().fromTo(CAGE, CAGE.offset(1, 1, 1)), Direction.DOWN);
        scene.idle(8);
        scene.world().showSection(roofArea, Direction.DOWN);
        scene.overlay().showOutline(PonderPalette.BLUE, "roof", roofArea, CAPTION_TICKS);
        caption(scene, util.vector().topOf(roof),
                "Cover the entire cage roof with Freight Cage Catchers. If your inventory has enough, one placement covers the roof.");

        click(scene, util.vector().topOf(roof), new ItemStack(Items.SNOW_BLOCK));
        scene.world().modifyBlock(roof, state -> state.setValue(FreightCageCatcherBlock.COVER,
                FreightCageCatcherBlock.Cover.SNOW), false);
        caption(scene, util.vector().topOf(roof),
                "Right-click a cover with a Hay Bale, Moss Block, Sand, or Snow Block to switch its camouflage.");
        scene.world().modifyBlock(roof, state -> state.setValue(FreightCageCatcherBlock.COVER,
                FreightCageCatcherBlock.Cover.HAY), false);
        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        Vec3 above = util.vector().topOf(roof).add(0.5, 0.04, 0.5);
        var animal = showPig(scene, above, 2);
        caption(scene, above,
                "The animal must be above the roof and fit the empty cage. By default, it must have at most 2 health points or 20% of its maximum health, whichever is higher.");

        click(scene, util.vector().centerOf(lever), ItemStack.EMPTY);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.world().modifyBlocks(roofArea, state -> state.setValue(FreightCageCatcherBlock.OPEN, true), false);
        scene.effects().indicateRedstone(lever);
        scene.world().modifyEntity(animal, Entity::discard);
        showCaptive(scene, util, true);
        scene.effects().emitParticles(above, scene.effects().simpleParticleEmitter(
                ParticleTypes.CAMPFIRE_COSY_SMOKE, new Vec3(0, 0.04, 0)), 1, 7);
        caption(scene, util.vector().topOf(roof), "A new redstone signal opens the covers and attempts a capture. Smoke marks a success.");

        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.world().modifyBlocks(roofArea, state -> state.setValue(FreightCageCatcherBlock.OPEN, false), false);
        caption(scene, util.vector().blockSurface(DOOR, Direction.NORTH),
                "Release the animal at the locked side of the cage. Turn the redstone off and on again for another attempt.");
        scene.markAsFinished();
    }

    static void navigationChamber(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "navigation_chamber", "Changing Waypoints with a Navigation Chamber");
        var chamber = new BlockPos(3, 2, 4);
        var target = new BlockPos(8, 2, 4);
        var arm = new BlockPos(1, 2, 4);
        var depot = arm.south(2);
        var northCase = util.vector().blockSurface(chamber, Direction.NORTH)
                .add(0, NavigationChamberBlock.STOP_DISTANCE_PANEL_CENTER_Y - 0.5, 0);
        var output = util.vector().blockSurface(chamber, Direction.NORTH).add(0, -1.5 / 16, 0.09);
        var create = new CreateSceneBuilder(scene);

        scene.world().showSection(util.select().fromTo(chamber.below(), chamber), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(target.below(), target), Direction.DOWN);
        scene.idle(10);
        click(scene, util.vector().topOf(chamber), new ItemStack(Items.COMPASS));
        showNavigation(scene, chamber, target, true, false);
        caption(scene, util.vector().topOf(chamber),
                "Put a Lodestone Compass or another compatible target item on the table. A hopper can also feed the input from above or the side.");
        scene.world().showSection(util.select().position(chamber.north()), Direction.DOWN);
        scene.overlay().showBigLine(PonderPalette.RED, util.vector().topOf(chamber), util.vector().topOf(target), CAPTION_TICKS);
        caption(scene, northCase, "Like the Aeronautics Navigation Table, the pointer tracks the target and the side lamps show the directional redstone signals.");
        scene.world().hideSection(util.select().position(chamber.north()), Direction.UP);

        click(scene, northCase, ItemStack.EMPTY);
        caption(scene, northCase,
                "Aim at the number on the upper side panel and hold right-click. Drag to set the horizontal stop distance from 0 to 64 blocks, then release to save.");

        showNavigation(scene, chamber, target, false, true);
        scene.effects().indicateSuccess(chamber);
        scene.overlay().showControls(output, Pointing.UP, 36).withItem(waypoint(target));
        caption(scene, output, "At or within that horizontal distance, the signals turn off and the item moves to the output. Height does not count.");
        caption(scene, output, "If the output is full, the finished item waits in the input slot. A chute or hopper underneath can take the output.");

        scene.world().showSection(util.select().fromTo(arm.below(), arm).add(util.select().fromTo(depot.below(), depot)), Direction.DOWN);
        create.world().setKineticSpeed(util.select().fromTo(arm.below(), arm), 32);
        configureArm(scene, arm, chamber, depot);
        click(scene, output, AllBlocks.MECHANICAL_ARM.asStack());
        click(scene, util.vector().topOf(depot), AllBlocks.MECHANICAL_ARM.asStack());
        caption(scene, output, "Select the chamber as a Mechanical Arm pickup point. The arm takes only the item in the output slot.");
        create.world().instructArm(arm, ArmBlockEntity.Phase.MOVE_TO_INPUT, ItemStack.EMPTY, 0);
        scene.idle(24);
        showNavigation(scene, chamber, target, false, false);
        create.world().instructArm(arm, ArmBlockEntity.Phase.MOVE_TO_OUTPUT,
                waypoint(target), 0);
        scene.idle(24);
        create.world().instructArm(arm, ArmBlockEntity.Phase.SEARCH_INPUTS, ItemStack.EMPTY, -1);
        create.world().createItemOnBeltLike(depot, Direction.UP, waypoint(target));
        scene.idle(24);
        scene.markAsFinished();
    }

    private static void configureArm(SceneBuilder scene, BlockPos arm, BlockPos chamber, BlockPos depot) {
        scene.world().modifyBlockEntity(arm, ArmBlockEntity.class, entity -> {
            var level = Objects.requireNonNull(entity.getLevel());
            ListTag points = new ListTag();
            var source = ArmInteractionPoint.create(level, chamber, level.getBlockState(chamber));
            var destination = ArmInteractionPoint.create(level, depot, level.getBlockState(depot));
            if (source == null || destination == null) return;
            if (destination.getMode() != ArmInteractionPoint.Mode.DEPOSIT) destination.cycleMode();
            points.add(source.serialize(arm));
            points.add(destination.serialize(arm));
            var tag = entity.saveWithoutMetadata(level.registryAccess());
            tag.put("InteractionPoints", points);
            entity.readClient(tag, level.registryAccess());
        });
    }

    private static void showNavigation(SceneBuilder scene, BlockPos pos, BlockPos target, boolean input, boolean output) {
        scene.world().modifyBlockEntity(pos, NavigationChamberBlockEntity.class, chamber -> {
            var level = Objects.requireNonNull(chamber.getLevel());
            var registries = level.registryAccess();
            var compass = waypoint(target);
            var tag = new CompoundTag();
            tag.put("Input", (input ? compass : ItemStack.EMPTY).saveOptional(registries));
            tag.put("Output", (output ? compass : ItemStack.EMPTY).saveOptional(registries));
            tag.putInt("StopDistance", 4);
            tag.putInt("Signals", input ? 15 << (Direction.EAST.get2DDataValue() * 4) : 0);
            tag.putFloat("PointerAngle", NavigationChamberBlockEntity.IDLE_POINTER_ANGLE);
            chamber.readClient(tag, registries);
        });
    }

    private static ItemStack waypoint(BlockPos target) {
        var compass = new ItemStack(Items.COMPASS);
        compass.set(SimDataComponents.TARGET, SimNavigationTargets.COMPASS.get());
        compass.set(DataComponents.LODESTONE_TRACKER,
                new LodestoneTracker(Optional.of(GlobalPos.of(Level.OVERWORLD, target)), false));
        return compass;
    }

    private static void showCaptive(SceneBuilder scene, SceneBuildingUtil util, boolean occupied) {
        scene.world().modifyBlockEntityNBT(util.select().position(CAGE), FreightCageBlockEntity.class, tag -> {
            tag.putInt("Width", 2);
            tag.putInt("Height", 2);
            if (occupied) {
                CompoundTag appearance = new CompoundTag();
                appearance.putString("id", PIG_ID);
                tag.put("Appearance", appearance);
            } else {
                tag.remove("Appearance");
            }
        });
    }

    private static ElementLink<EntityElement> showPig(SceneBuilder scene, Vec3 position, float health) {
        return scene.world().createEntity(level -> {
            var pig = Objects.requireNonNull(EntityType.PIG.create(level));
            pig.setNoAi(true);
            pig.setNoGravity(true);
            pig.setHealth(health);
            pig.moveTo(position.x, position.y, position.z, 180, 0);
            return pig;
        });
    }

    private static void begin(SceneBuilder scene, String id, String title) {
        scene.title(id, title);
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(.95f);
        scene.showBasePlate();
        scene.idle(10);
    }

    private static void caption(SceneBuilder scene, Vec3 at, String text) {
        scene.overlay().showText(CAPTION_TICKS).text(text).attachKeyFrame().placeNearTarget().pointAt(at);
        scene.idle(CAPTION_TICKS + 12);
    }

    private static void click(SceneBuilder scene, Vec3 at, ItemStack item) {
        var control = scene.overlay().showControls(at, Pointing.DOWN, 28).rightClick();
        if (!item.isEmpty()) control.withItem(item);
        scene.idle(28);
    }
}
