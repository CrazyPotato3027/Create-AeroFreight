// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.client;

import cn.blockforge.generated.createareofreight.client.PrivateTypewriterScreen;
import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.screen.LinkedTypewriterScreen;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LinkedTypewriterScreen.class)
abstract class PrivateTypewriterScreenMixin {
    @Inject(method = "renderTypeWriter", at = @At("HEAD"), cancellable = true, remap = false)
    private void aerofreight$renderPrivateDevice(GuiGraphics graphics, int x, int y, CallbackInfo callback) {
        if ((Object) this instanceof PrivateTypewriterScreen screen) {
            screen.renderPrivateDevice(graphics, x, y);
            callback.cancel();
        }
    }
}
