// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.item.ModifierOrderTicketMenu;
import cn.blockforge.generated.createareofreight.api.modifier.ModifierCategory;
import cn.blockforge.generated.createareofreight.api.modifier.ModifierDefinition;
import cn.blockforge.generated.createareofreight.modifier.ModifierOrderSnapshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntConsumer;

/** 三栏词条编辑界面：待选词条、已选词条与服务端快照计算出的订单属性。 */
public final class ModifierOrderTicketScreen extends CursorPreservingContainerScreen<ModifierOrderTicketMenu> {
    private static final int ROW_HEIGHT = 22;
    private static final int ROWS_PER_PAGE = 9;
    private int availablePage;
    private int selectedPage;

    private record Row(ModifierOrderTicketMenu.Entry entry, Component heading) {}

    public ModifierOrderTicketScreen(ModifierOrderTicketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 500;
        imageHeight = 286;
    }

    @Override
    protected void init() {
        imageWidth = Math.max(390, Math.min(500, width - 12));
        imageHeight = Math.max(250, Math.min(286, height - 12));
        super.init();
        if (previousScreenOnMenuRefresh() instanceof ModifierOrderTicketScreen previous) {
            availablePage = previous.availablePage;
            selectedPage = previous.selectedPage;
        }
        buildButtons();
    }

    private void buildButtons() {
        clearWidgets();
        int columnWidth = (imageWidth - 32) / 3;
        List<ModifierOrderTicketMenu.Entry> selected = selectedEntries();
        availablePage = buildColumn(rows(availableEntries()), availablePage, leftPos + 8, columnWidth - 8,
                selected, page -> availablePage = page);
        selectedPage = buildColumn(rows(selected), selectedPage, leftPos + 16 + columnWidth, columnWidth - 8,
                List.of(), page -> selectedPage = page);
        addRenderableWidget(Button.builder(Component.translatable(
                        "screen.create_aerofreight.modifier_ticket.confirm"),
                button -> sendButton(ModifierOrderTicketMenu.CONFIRM_BUTTON))
                .bounds(leftPos + imageWidth - columnWidth + 10, topPos + imageHeight - 32,
                        columnWidth - 20, 22).build());
    }

    private int buildColumn(List<Row> rows, int requestedPage, int x, int columnWidth,
                            List<ModifierOrderTicketMenu.Entry> selected, IntConsumer changePage) {
        int perPage = Math.max(1, Math.min(ROWS_PER_PAGE, (imageHeight - 61) / ROW_HEIGHT));
        int pages = Math.max(1, (rows.size() + perPage - 1) / perPage);
        int page = Math.clamp(requestedPage, 0, pages - 1);
        int start = page * perPage;
        for (int index = start; index < Math.min(rows.size(), start + perPage); index++) {
            Row row = rows.get(index);
            int y = topPos + 34 + (index - start) * ROW_HEIGHT;
            if (row.heading() != null) {
                String heading = FreightGuiTheme.ellipsize(font, row.heading().getString(), columnWidth - 8);
                addRenderableOnly((graphics, mouseX, mouseY, partialTick) ->
                        graphics.drawString(font, heading, x + 4, y + 6, 0xFFCDB7E9, false));
                continue;
            }
            var entry = row.entry();
            var group = entry.exclusiveGroup();
            var replaced = group == null ? null : selected.stream()
                    .filter(choice -> group.equals(choice.exclusiveGroup())).findFirst().orElse(null);
            var tooltip = ModifierDefinition.display(entry.effectKey());
            if (group != null) tooltip.append("\n").append(groupName(group));
            if (replaced != null) tooltip.append("\n").append(Component.translatable(
                    "screen.create_aerofreight.modifier_ticket.replaces", ModifierDefinition.display(replaced.nameKey())));
            int registryIndex = menu.entries().indexOf(entry);
            Component text = replaced == null ? label(entry) : Component.literal("↔ ").append(label(entry));
            Button button = Button.builder(text, ignored -> click(registryIndex))
                    .tooltip(Tooltip.create(tooltip)).bounds(x, y, columnWidth, 20).build();
            button.active = entry.toggleable();
            addRenderableWidget(button);
        }
        if (pages > 1) {
            int y = topPos + imageHeight - 27;
            if (page > 0) addPageButton("‹", x, y, page - 1, changePage);
            if (page + 1 < pages) addPageButton("›", x + columnWidth - 24, y, page + 1, changePage);
            String pageLabel = (page + 1) + "/" + pages;
            addRenderableOnly((graphics, mouseX, mouseY, partialTick) ->
                    graphics.drawCenteredString(font, pageLabel, x + columnWidth / 2, y + 6, 0xFFE9DFF5));
        }
        return page;
    }

    private void addPageButton(String label, int x, int y, int page, IntConsumer changePage) {
        addRenderableWidget(Button.builder(Component.literal(label), ignored -> {
            changePage.accept(page);
            buildButtons();
        }).bounds(x, y, 24, 20).build());
    }

    private static List<Row> rows(List<ModifierOrderTicketMenu.Entry> entries) {
        List<Row> rows = new ArrayList<>();
        entries.stream().filter(entry -> entry.category() != ModifierCategory.CUSTOM)
                .forEach(entry -> rows.add(new Row(entry, null)));
        var custom = entries.stream().filter(entry -> entry.category() == ModifierCategory.CUSTOM)
                .sorted(Comparator.comparing(ModifierOrderTicketMenu.Entry::exclusiveGroup,
                        Comparator.nullsFirst(Comparator.naturalOrder()))).toList();
        if (custom.isEmpty()) return rows;
        rows.add(new Row(null, Component.translatable("screen.create_aerofreight.modifier_ticket.custom")));
        ResourceLocation previous = null;
        for (var entry : custom) {
            ResourceLocation group = entry.exclusiveGroup();
            if (group != null && !group.equals(previous)) rows.add(new Row(null, groupName(group)));
            rows.add(new Row(entry, null));
            previous = group;
        }
        return rows;
    }

    private static Component groupName(ResourceLocation group) {
        return Component.translatableWithFallback(group.toLanguageKey("modifier_group"), group.toString());
    }

    private Component label(ModifierOrderTicketMenu.Entry entry) {
        String score = entry.score() > 0 ? "+" + entry.score() : Integer.toString(entry.score());
        return ModifierDefinition.display(entry.nameKey()).append(Component.literal("  " + score));
    }

    private void click(int registryIndex) {
        if (registryIndex >= 0) {
            preserveMouseOnMenuRefresh();
            sendButton(ModifierOrderTicketMenu.TOGGLE_BUTTON_BASE + registryIndex);
        }
    }

    private void sendButton(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private List<ModifierOrderTicketMenu.Entry> availableEntries() {
        List<String> selected = menu.selectedIds();
        return menu.entries().stream().filter(entry -> !selected.contains(entry.id())).toList();
    }

    private List<ModifierOrderTicketMenu.Entry> selectedEntries() {
        List<ModifierOrderTicketMenu.Entry> selected = new ArrayList<>();
        for (String id : menu.selectedIds()) {
            menu.entries().stream().filter(entry -> entry.id().equals(id)).findFirst().ifPresent(selected::add);
        }
        return selected;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF0181424);
        graphics.fill(leftPos + 4, topPos + 4, leftPos + imageWidth - 4, topPos + 28, 0xFF3B224D);
        int columnWidth = (imageWidth - 32) / 3;
        graphics.fill(leftPos + 6, topPos + 31, leftPos + 8 + columnWidth, topPos + imageHeight - 5, 0xB0271D32);
        graphics.fill(leftPos + 14 + columnWidth, topPos + 31, leftPos + 16 + columnWidth * 2,
                topPos + imageHeight - 5, 0xB02F1932);
        graphics.fill(leftPos + 22 + columnWidth * 2, topPos + 31, leftPos + imageWidth - 6,
                topPos + imageHeight - 5, 0xB025202C);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 10, 10, 0xFFFFFFFF, false);
        int columnWidth = (imageWidth - 32) / 3;
        graphics.drawCenteredString(font, Component.translatable(
                "screen.create_aerofreight.modifier_ticket.available"), 8 + columnWidth / 2, 21, 0xFFCDB7E9);
        graphics.drawCenteredString(font, Component.translatable(
                "screen.create_aerofreight.modifier_ticket.selected"), 16 + columnWidth + columnWidth / 2,
                21, 0xFFE9B7DC);
        graphics.drawCenteredString(font, Component.translatable(
                "screen.create_aerofreight.modifier_ticket.properties"), 24 + columnWidth * 2 + columnWidth / 2,
                21, 0xFFB7D8E9);

        ModifierOrderSnapshot.Attributes attributes = menu.attributes();
        int x = 28 + columnWidth * 2;
        int y = 40;
        drawProperty(graphics, x, y, "screen.create_aerofreight.modifier_ticket.size",
                attributes.width() + "×" + attributes.height() + "×" + attributes.length());
        drawProperty(graphics, x, y += 18, "screen.create_aerofreight.modifier_ticket.friction",
                value("friction", attributes.friction()));
        drawProperty(graphics, x, y += 18, "screen.create_aerofreight.modifier_ticket.mass",
                value("mass", attributes.mass()));
        drawProperty(graphics, x, y += 18, "screen.create_aerofreight.modifier_ticket.elasticity",
                value("elasticity", attributes.elasticity()));
        drawProperty(graphics, x, y += 18, "screen.create_aerofreight.modifier_ticket.strength",
                value("strength", attributes.strength()));
        drawProperty(graphics, x, y += 18, "screen.create_aerofreight.modifier_ticket.order_type",
                value("order", attributes.orderType()));
        drawProperty(graphics, x, y += 18, "screen.create_aerofreight.modifier_ticket.deadline",
                attributes.express()
                        ? String.format(java.util.Locale.ROOT, "×%.1f", attributes.deadlineMultiplier())
                        : Component.translatable("screen.create_aerofreight.modifier_ticket.deadline.none").getString());
        drawProperty(graphics, x, y += 18, "screen.create_aerofreight.modifier_ticket.reward_pool",
                value("reward", attributes.rewardPool()));
        drawProperty(graphics, x, y += 18, "screen.create_aerofreight.modifier_ticket.score",
                (attributes.score() > 0 ? "+" : "") + attributes.score());
        drawProperty(graphics, x, y += 18, "screen.create_aerofreight.modifier_ticket.multiplier",
                attributes.rewardScalePercent() + "%");
    }

    private void drawProperty(GuiGraphics graphics, int x, int y, String key, String value) {
        int maxWidth = imageWidth - x - 10;
        String line = Component.translatable(key, value).getString();
        graphics.drawString(font, font.plainSubstrByWidth(line, maxWidth), x, y, 0xFFDCE6EA, false);
    }

    private String value(String category, String value) {
        if ("reward".equals(category)) return cn.blockforge.generated.createareofreight.BuiltinFreightNames.poolComponent(value).getString();
        return Component.translatable("screen.create_aerofreight.modifier_ticket.value." + category + "." + value).getString();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}

