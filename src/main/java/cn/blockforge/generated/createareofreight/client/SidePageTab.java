// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class SidePageTab extends Button {
    static final int PROTRUSION = 20;
    private static final int WIDTH = PROTRUSION + 2;
    private static final int HEIGHT = 60;
    private final ResourceLocation closed;
    private final ResourceLocation closedHighlighted;
    private final ResourceLocation opened;
    private final ResourceLocation openedHighlighted;
    private final String textPrefix;
    private boolean open;

    SidePageTab(String spriteFolder, String textPrefix, OnPress onPress) {
        super(0, 0, WIDTH, HEIGHT, CommonComponents.EMPTY, onPress, DEFAULT_NARRATION);
        this.textPrefix = textPrefix;
        closed = sprite(spriteFolder, "tab_closed");
        closedHighlighted = sprite(spriteFolder, "tab_closed_highlighted");
        opened = sprite(spriteFolder, "tab_open");
        openedHighlighted = sprite(spriteFolder, "tab_open_highlighted");
    }

    void place(int x, int y, boolean open, boolean canOpen) {
        this.open = open;
        active = canOpen;
        setPosition(x, y);
        Component label = Component.translatable(textPrefix + (open ? "hide" : "show"));
        setMessage(label);
        setTooltip(Tooltip.create(canOpen ? label : Component.translatable(textPrefix + "no_space")));
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean highlighted = isHoveredOrFocused();
        ResourceLocation texture = open ? (highlighted ? openedHighlighted : opened)
                : (highlighted ? closedHighlighted : closed);
        graphics.blitSprite(texture, getX(), getY(), getWidth(), getHeight());
    }

    private static ResourceLocation sprite(String folder, String name) {
        return ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, folder + "/" + name);
    }
}
