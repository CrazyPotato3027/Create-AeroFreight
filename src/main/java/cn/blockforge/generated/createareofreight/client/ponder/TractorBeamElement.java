// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ponder;

import cn.blockforge.generated.createareofreight.client.PhysicsTractorRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.AnimatedSceneElementBase;
import net.createmod.ponder.foundation.element.WorldSectionElementImpl;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Plays the in-game beam visuals without a running Sable simulation. */
final class TractorBeamElement extends AnimatedSceneElementBase {
    enum Mode { AIMING, SEARCHING, HOLDING }

    private final PonderScene scene;
    private final Direction facing;
    private final Vec3 forward;
    private final Vec3 origin;
    private final Vec3 targetCenter;
    private final @Nullable ElementLink<WorldSectionElement> cargo;
    private final PoseStack targetPose = new PoseStack();
    private Mode mode = Mode.AIMING;

    TractorBeamElement(SceneBuilder builder, BlockPos tractor, Direction facing, BlockPos target,
                       @Nullable ElementLink<WorldSectionElement> cargo) {
        this.scene = builder.getScene();
        this.facing = facing;
        this.forward = Vec3.atLowerCornerOf(facing.getNormal());
        this.origin = Vec3.atCenterOf(tractor).add(forward.scale(.505));
        this.targetCenter = Vec3.atCenterOf(target);
        this.cargo = cargo;
        builder.addInstruction(ponder -> {
            mode = Mode.AIMING;
            forceApplyFade(1);
            setVisible(true);
            ponder.addElement(this);
        });
    }

    void setMode(SceneBuilder builder, Mode mode) {
        builder.addInstruction(ponder -> this.mode = mode);
    }

    @Override
    protected void renderLast(PonderLevel world, MultiBufferSource buffers, GuiGraphics graphics,
                              float partialTick, float fade) {
        boolean holding = mode == Mode.HOLDING;
        Vec3 endpoint = holding ? targetCenter : targetCenter.subtract(forward.scale(.5));
        if (cargo != null && scene.resolve(cargo) instanceof WorldSectionElementImpl section) {
            targetPose.pushPose();
            section.transformMS(targetPose, partialTick);
            var point = targetPose.last().pose().transformPosition(endpoint.toVector3f());
            targetPose.popPose();
            endpoint = new Vec3(point.x, point.y, point.z);
        }
        double distance = endpoint.subtract(origin).dot(forward);
        PhysicsTractorRenderer.renderBeam(graphics.pose(), buffers, origin, endpoint, facing,
                distance, mode != Mode.AIMING, holding);
    }
}
