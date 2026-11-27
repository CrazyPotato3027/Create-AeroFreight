// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import org.lwjgl.glfw.GLFW;

public final class ContainerTextInput {
    private ContainerTextInput() {}

    public static boolean isEditing(GuiEventListener focused) {
        return focused instanceof EditBox field && field.canConsumeInput()
                || focused instanceof MultiLineEditBox multiline && multiline.isActive() && multiline.isFocused();
    }

    public static boolean handleShortcut(Options options, GuiEventListener focused, int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || !isEditing(focused)) return false;

        InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
        boolean containerShortcut = options.keyInventory.isActiveAndMatches(key)
                || options.keyDrop.isActiveAndMatches(key)
                || options.keySwapOffhand.isActiveAndMatches(key)
                || options.keyPickItem.isActiveAndMatches(key);
        if (!containerShortcut) {
            for (var hotbarKey : options.keyHotbarSlots) {
                if (hotbarKey.isActiveAndMatches(key)) {
                    containerShortcut = true;
                    break;
                }
            }
        }
        if (!containerShortcut) return false;

        // Preserve editing keys on rebinding. Printable characters arrive separately through charTyped.
        focused.keyPressed(keyCode, scanCode, modifiers);
        return true;
    }
}
