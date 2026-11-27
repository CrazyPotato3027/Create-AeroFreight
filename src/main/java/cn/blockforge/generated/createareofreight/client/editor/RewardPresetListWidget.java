// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.editor;

import cn.blockforge.generated.createareofreight.client.ui.WidgetClipBounds;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Uses the same row spacing, colours and scrollbar geometry as the reward pool list. */
public final class RewardPresetListWidget extends AbstractWidget {
    public record Entry(String id, String name, ItemStack icon, boolean readonly) {}
    private final Font font;
    private final Consumer<String> select;
    private final IntConsumer scrollChanged;
    private List<Entry> entries;
    private final String selected;
    private int scroll;
    private final cn.blockforge.generated.createareofreight.client.ui.ScrollbarDrag scrollbarDrag =
            new cn.blockforge.generated.createareofreight.client.ui.ScrollbarDrag();

    public RewardPresetListWidget(Font font, int x, int y, int width, int height, List<Entry> entries,
                                  String selected, int scroll, Consumer<String> select, IntConsumer scrollChanged) {
        super(x, y, width, height, Component.translatable("screen.create_aerofreight.admin_editor.preset_count"));
        this.font = font;
        this.entries = List.copyOf(entries);
        this.selected = selected;
        this.select = select;
        this.scrollChanged = scrollChanged;
        setScroll(scroll);
    }

    public void filter(List<Entry> entries) {
        this.entries = List.copyOf(entries);
        setScroll(0);
    }

    private int visibleRows() { return Math.max(1, height / AdminEditorLayout.LIST_ROW_HEIGHT); }
    private int maximumScroll() { return Math.max(0, entries.size() - visibleRows()); }
    private int scrollbarX() { return getX() + width - AdminEditorLayout.SCROLLBAR_WIDTH; }
    private void setScroll(int value) {
        scroll = Math.max(0, Math.min(maximumScroll(), value));
        scrollChanged.accept(scroll);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        WidgetClipBounds clip = WidgetClipBounds.transformed(graphics.pose().last().pose(),
                getX(), getY(), getX() + width, getY() + height);
        graphics.enableScissor(clip.left(), clip.top(), clip.right(), clip.bottom());
        try {
            if (entries.isEmpty()) graphics.drawCenteredString(font,
                    Component.translatable("screen.create_aerofreight.admin_editor.empty"),
                    getX() + width / 2, getY() + 88, 0xFFFFC76B);
            int rows = Math.min(visibleRows(), entries.size() - scroll);
            for (int row = 0; row < rows; row++) {
                Entry entry = entries.get(scroll + row);
                int y = getY() + row * AdminEditorLayout.LIST_ROW_HEIGHT;
                boolean chosen = entry.id().equals(selected);
                int right = scrollbarX() - 2;
                graphics.fill(getX(), y, right, y + AdminEditorLayout.LIST_ROW_HEIGHT - 1,
                        chosen ? 0xFF17656D : row % 2 == 0 ? 0xFF303A40 : 0xFF2A3338);
                if (!entry.icon().isEmpty()) graphics.renderItem(entry.icon(), getX() + 5, y + 4);
                String label = entry.name() + (entry.readonly() ? " [API]" : "");
                graphics.drawString(font, font.plainSubstrByWidth(label, right - getX() - 29),
                        getX() + 26, y + 8, chosen ? 0xFFFFFFFF : 0xFFD0DADD, false);
            }
            if (maximumScroll() > 0) {
                int thumb = Math.max(18, height * visibleRows() / entries.size());
                int offset = (height - thumb) * scroll / maximumScroll();
                graphics.fill(scrollbarX(), getY(), getX() + width, getY() + height, 0xFF151A1D);
                graphics.fill(scrollbarX() + 1, getY() + offset, getX() + width - 1, getY() + offset + thumb, 0xFFC18A43);
            }
        } finally {
            // Finish icon/text batches while their clipping region is still active.
            graphics.flush();
            graphics.disableScissor();
        }
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        if (scrollbarDrag.begin(mouseX, mouseY, scrollbarX(), getY(), AdminEditorLayout.SCROLLBAR_WIDTH,
                height, thumbHeight(), scroll, maximumScroll())) {
            dragScrollbar(mouseY);
            return;
        }
        int row = (int) ((mouseY - getY()) / AdminEditorLayout.LIST_ROW_HEIGHT);
        int index = scroll + row;
        if (mouseX < scrollbarX() - 2 && row < visibleRows() && index >= 0 && index < entries.size())
            select.accept(entries.get(index).id());
    }

    @Override
    protected void onDrag(double mouseX, double mouseY, double dragX, double dragY) {
        if (scrollbarDrag.dragging()) dragScrollbar(mouseY);
    }

    @Override public void onRelease(double mouseX, double mouseY) { scrollbarDrag.release(); }

    private void dragScrollbar(double mouseY) {
        setScroll(scrollbarDrag.position(mouseY, getY(), height, thumbHeight(), maximumScroll()));
    }
    private int thumbHeight() {
        return cn.blockforge.generated.createareofreight.client.ui.ScrollbarDrag.thumb(height, visibleRows(), entries.size(), 18);
    }

    public ItemStack hoveredIcon(double x, double y) {
        if (!visible || !isMouseOver(x, y) || x < getX() + 5 || x >= getX() + 21) return ItemStack.EMPTY;
        int row = (int) ((y - getY()) / AdminEditorLayout.LIST_ROW_HEIGHT);
        int index = scroll + row;
        double offset = y - getY() - row * AdminEditorLayout.LIST_ROW_HEIGHT;
        return row < visibleRows() && index < entries.size() && offset >= 4 && offset < 20
                ? entries.get(index).icon() : ItemStack.EMPTY;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!active || !visible || !isMouseOver(mouseX, mouseY)) return false;
        setScroll(scroll - (int) Math.signum(scrollY));
        return true;
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
