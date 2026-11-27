// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.phys.Vec2;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;

import java.util.List;

abstract class HeldValueSettingsScreen<T extends AbstractContainerMenu> extends ValueSettingsScreen implements MenuAccess<T> {
    protected final T menu;
    private final int firstValue;
    private final int initialValue;
    private final int lastTick;
    private boolean initialized;
    private boolean dragging;
    private float markerX = Float.NaN;

    protected HeldValueSettingsScreen(T menu, Component title, Component unit, int firstValue,
                                      int lastValue, int initialValue) {
        super(BlockPos.ZERO, createBoard(title, unit, firstValue, lastValue),
                new ValueSettings(0, initialValue - firstValue), ignored -> {}, 0);
        this.menu = menu;
        this.firstValue = firstValue;
        this.initialValue = initialValue;
        this.lastTick = lastValue - firstValue;
    }

    private static ValueSettingsBoard createBoard(Component title, Component unit, int firstValue, int lastValue) {
        return new ValueSettingsBoard(title, lastValue - firstValue, 8, List.of(unit),
                new ValueSettingsFormatter(setting -> Component.literal(Integer.toString(setting.value() + firstValue))));
    }

    @Override public T getMenu() { return menu; }

    protected abstract void commit(int value);

    @Override
    protected void init() {
        if (!initialized) {
            initialized = true;
            // A short click can reach the server before the corresponding menu opens on the client.
            var key = minecraft.options.keyUse.getKey();
            long window = minecraft.getWindow().getWindow();
            dragging = minecraft.isWindowActive() && switch (key.getType()) {
                case MOUSE -> GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
                case KEYSYM -> key.getValue() >= 0 && InputConstants.isKeyDown(window, key.getValue());
                case SCANCODE -> true; // GLFW reports release events but cannot poll scan codes.
            };
        }
        if (dragging) super.init();
    }

    @Override
    public void tick() {
        if (!dragging || !minecraft.isWindowActive()) onClose();
        else super.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (dragging) super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // The native chip follows the pointer while the readout still uses Create's nearest tick.
        if (!hasShiftDown()) {
            markerX = Math.clamp(mouseX, super.getCoordinateOfValue(0, 0).x,
                    super.getCoordinateOfValue(0, lastTick).x);
        }
        try {
            super.renderWindow(graphics, mouseX, mouseY, partialTick);
        } finally {
            markerX = Float.NaN;
        }
    }

    @Override
    public ValueSettings getClosestCoordinate(int mouseX, int mouseY) {
        float visualX = markerX;
        markerX = Float.NaN;
        try {
            return super.getClosestCoordinate(mouseX, mouseY);
        } finally {
            markerX = visualX;
        }
    }

    @Override
    public Vec2 getCoordinateOfValue(int row, int value) {
        Vec2 tick = super.getCoordinateOfValue(row, value);
        return Float.isNaN(markerX) ? tick : new Vec2(markerX, tick.y);
    }

    @Override
    protected void saveAndClose(double mouseX, double mouseY) {
        if (dragging && minecraft.isWindowActive() && minecraft.player != null
                && minecraft.player.containerMenu == menu) {
            var window = minecraft.getWindow();
            try (var stack = MemoryStack.stackPush()) {
                var x = stack.mallocDouble(1);
                var y = stack.mallocDouble(1);
                GLFW.glfwGetCursorPos(window.getWindow(), x, y);
                int guiX = (int) (x.get(0) * width / window.getScreenWidth());
                int guiY = (int) (y.get(0) * height / window.getScreenHeight());
                int value = getClosestCoordinate(guiX, guiY).value() + firstValue;
                if (value != initialValue) commit(value);
            }
        }
        onClose();
    }

    @Override
    public void onClose() {
        dragging = false;
        if (minecraft.player != null && minecraft.player.containerMenu == menu) minecraft.player.closeContainer();
        else super.onClose();
    }
}
