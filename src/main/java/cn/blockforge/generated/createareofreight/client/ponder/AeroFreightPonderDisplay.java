// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ponder;

import com.simibubi.create.content.trains.display.FlapDisplayBlockEntity;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

/** The three-panel Create displays shared by the freight Ponder scenes. */
final class AeroFreightPonderDisplay {
    private static final int DRIVE_SPEED = 64;

    private AeroFreightPonderDisplay() {}

    static void showPoweredBoard(SceneBuilder scene, SceneBuildingUtil util, BlockPos westPanel, Direction gearSide) {
        var eastPanel = westPanel.east(2);
        var gear = gearSide == Direction.WEST ? westPanel.west() : eastPanel.east();
        var motor = gear.north();
        scene.world().showSection(util.select().fromTo(westPanel.below(), eastPanel), Direction.DOWN);
        scene.idle(12);
        scene.world().showSection(util.select().fromTo(motor.below(), gear), Direction.DOWN);
        scene.idle(12);

        var drive = new CreateSceneBuilder(scene).world();
        drive.setKineticSpeed(util.select().fromTo(motor, gear), DRIVE_SPEED);
        // The motor and cog are coaxial; each neighbouring panel meshes with the next.
        drive.setKineticSpeed(util.select().position(westPanel).add(util.select().position(eastPanel)), -DRIVE_SPEED);
        drive.setKineticSpeed(util.select().position(westPanel.east()), DRIVE_SPEED);
    }

    static void writeMessage(SceneBuilder scene, BlockPos westPanel, String firstLine, String secondLine) {
        scene.world().modifyBlockEntity(westPanel.east(2), FlapDisplayBlockEntity.class, display -> {
            display.isController = true;
            display.xSize = 3;
            display.ySize = 1;
            display.initDefaultSections();
            setLine(display, 0, firstLine);
            setLine(display, 1, secondLine);
        });
    }

    private static void setLine(FlapDisplayBlockEntity display, int row, String text) {
        var section = display.getLines().get(row).getSections().getFirst();
        var registries = display.getLevel().registryAccess();
        section.setText(Component.literal(text));
        // The virtual display has no network update to initialise its flap cycle.
        var data = section.write(registries);
        data.remove("Transition");
        section.update(data, registries);
    }
}
