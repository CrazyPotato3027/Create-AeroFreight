// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.client;

import cn.blockforge.generated.createareofreight.client.PrivateModulatingScreen;
import cn.blockforge.generated.createareofreight.client.PrivateRedstoneRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.simulated_team.simulated.content.blocks.redstone.modulating_receiver.ModulatingLinkedReceiverScreen;
import dev.simulated_team.simulated.index.SimGUITextures;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.createmod.catnip.gui.element.GuiGameElement.GuiRenderBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ModulatingLinkedReceiverScreen.class)
abstract class PrivateModulatingScreenMixin {
    @Redirect(method = "renderWindow", at = @At(value = "INVOKE", target =
            "Ldev/simulated_team/simulated/index/SimGUITextures;render(Lnet/minecraft/client/gui/GuiGraphics;II)V",
            ordinal = 0), remap = false)
    private void aerofreight$renderPanel(SimGUITextures texture, GuiGraphics graphics, int x, int y) {
        if ((Object) this instanceof PrivateModulatingScreen screen) screen.renderBackgroundPanel(graphics, x, y);
        else texture.render(graphics, x, y);
    }

    @Redirect(method = "init", at = @At(value = "FIELD", target =
            "Ldev/simulated_team/simulated/index/SimGUITextures;width:I", ordinal = 1), remap = false)
    private int aerofreight$moveConfirmButton(SimGUITextures texture) {
        return aerofreight$expandedRightEdge(texture);
    }

    @Redirect(method = "renderWindow", at = @At(value = "FIELD", target =
            "Ldev/simulated_team/simulated/index/SimGUITextures;width:I", ordinal = 1), remap = false)
    private int aerofreight$movePreviewPlates(SimGUITextures texture) {
        return aerofreight$expandedRightEdge(texture);
    }

    @Redirect(method = "renderWindow", at = @At(value = "FIELD", target =
            "Ldev/simulated_team/simulated/index/SimGUITextures;width:I", ordinal = 2), remap = false)
    private int aerofreight$movePreviewModel(SimGUITextures texture) {
        return aerofreight$expandedRightEdge(texture);
    }

    @org.spongepowered.asm.mixin.Unique
    private int aerofreight$expandedRightEdge(SimGUITextures texture) {
        return texture.width + ((Object) this instanceof PrivateModulatingScreen screen ? screen.panelPadding() : 0);
    }

    @Redirect(method = "renderWindow", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"),
            remap = false)
    private int aerofreight$fitTitle(GuiGraphics graphics, Font font, Component title, int x, int y, int color, boolean shadow) {
        return (Object) this instanceof PrivateModulatingScreen screen ? screen.renderTitle(graphics, x, y, color, shadow)
                : graphics.drawString(font, title, x, y, color, shadow);
    }

    @Redirect(method = "renderWindow", at = @At(value = "FIELD", target =
            "Ldev/simulated_team/simulated/content/blocks/redstone/modulating_receiver/ModulatingLinkedReceiverScreen;title:Lnet/minecraft/network/chat/Component;"), remap = false)
    private Component aerofreight$useScreenTitle(ModulatingLinkedReceiverScreen screen) {
        return screen.getTitle();
    }

    @Redirect(method = "renderWindow", at = @At(value = "INVOKE", target =
            "Lnet/createmod/catnip/gui/element/GuiGameElement;of(Ldev/engine_room/flywheel/lib/model/baked/PartialModel;)Lnet/createmod/catnip/gui/element/GuiGameElement$GuiRenderBuilder;"), remap = false)
    private GuiRenderBuilder aerofreight$usePrivatePlates(PartialModel plate) {
        return GuiGameElement.of((Object) this instanceof PrivateModulatingScreen ? PrivateRedstoneRenderer.MODULATING_PLATE : plate);
    }
}
