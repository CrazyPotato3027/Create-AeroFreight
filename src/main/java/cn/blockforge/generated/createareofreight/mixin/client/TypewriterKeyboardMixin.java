// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.client;

import cn.blockforge.generated.createareofreight.client.PrivateRedstoneControls;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class TypewriterKeyboardMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void aerofreight$captureTypewriterKey(long window, int key, int scanCode, int action, int modifiers, CallbackInfo callback) {
        if (window == minecraft.getWindow().getWindow()
                && PrivateRedstoneControls.captureTypewriterKey(minecraft, key, scanCode, action)) {
            callback.cancel();
        }
    }
}
