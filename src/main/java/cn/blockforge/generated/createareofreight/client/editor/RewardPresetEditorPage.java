// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.editor;

import cn.blockforge.generated.createareofreight.RewardImportRequestPayload;
import cn.blockforge.generated.createareofreight.client.ScaledMultiLineEditBox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import cn.blockforge.generated.createareofreight.client.ui.AdaptiveButtons;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Preset management stays inside the editor's scaled coordinate system. */
public final class RewardPresetEditorPage {
    private static final AdminEditorLayout LAYOUT = new AdminEditorLayout(false);
    private final int containerId;
    private final Runnable rebuild;
    private final Map<String, Draft> documents = new LinkedHashMap<>();
    private String selected = "", search = "", message = "";
    private int listScroll;
    private RewardPresetListWidget list;
    private final Map<String, ItemStack> icons = new LinkedHashMap<>();
    private boolean loaded, pending, confirmingDelete;
    private MultiLineEditBox body;
    private record Draft(CompoundTag source, String[] values) {
        String id() { return source.getString("id"); }
        boolean readonly() { return source.getBoolean("readonly"); }
    }

    public RewardPresetEditorPage(int containerId, Runnable rebuild) {
        this.containerId = containerId;
        this.rebuild = rebuild;
    }

    public void open() { if (!loaded && !pending) request("load"); }
    public boolean pending() { return pending; }
    public boolean loaded() { return loaded; }

    private List<AdminEditorOptions.RewardPresetOption> catalog() {
        return documents.values().stream().map(doc -> new AdminEditorOptions.RewardPresetOption(doc.id(),
                doc.source().contains("item") ? doc.source().getString("item") : doc.source().getCompound("stack").getString("id"),
                doc.source().getString("name"))).toList();
    }

    public List<String> presetsForItem(String itemId) { return AdminEditorOptions.rewardPresetsForItem(itemId, catalog()); }
    public String displayName(String id) { return AdminEditorOptions.rewardPresetName(id, catalog()); }

    public void receive(CompoundTag result) {
        pending = false;
        if (result.contains("error")) { message = result.getString("error"); rebuild.run(); return; }
        Map<String, Draft> next = new LinkedHashMap<>();
        for (Tag tag : result.getList("presets", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag) tag;
            String id = row.getString("id");
            Draft previous = documents.get(id);
            Draft draft = previous != null && previous.source().getString("expected").equals(row.getString("expected"))
                    ? previous : new Draft(row, new String[]{row.getString("name"), row.getCompound("stack").toString()});
            next.put(id, draft);
        }
        documents.clear(); documents.putAll(next);
        String requested = result.getString("selected");
        if (documents.containsKey(requested)) selected = requested;
        if (!documents.containsKey(selected)) selected = documents.keySet().stream().findFirst().orElse("");
        if (documents.containsKey(requested) && !filtered().contains(selected)) search = "";
        int index = filtered().indexOf(selected);
        if (index >= 0 && (index < listScroll || index >= listScroll + LAYOUT.visibleListRows()))
            listScroll = Math.max(0, index - LAYOUT.visibleListRows() + 1);
        icons.clear();
        var level = Minecraft.getInstance().level;
        if (level != null) documents.forEach((id, doc) -> ItemStack.parse(level.registryAccess(), doc.source().getCompound("stack"))
                .ifPresent(stack -> icons.put(id, stack)));
        loaded = true;
        confirmingDelete = false;
        message = result.getString("message");
        rebuild.run();
    }

    public List<String> ids() { return List.copyOf(documents.keySet()); }
    public Map<String, ItemStack> previews() { return Map.copyOf(icons); }

    private void request(String action) {
        if (pending) return;
        CompoundTag data = new CompoundTag();
        data.putString("action", action);
        data.putString("id", selected);
        Draft doc = documents.get(selected);
        if (doc != null && ("save".equals(action) || "delete".equals(action))) {
            data.putString("expected", doc.source().getString("expected"));
            data.putString("name", doc.values()[0]);
            data.putString("stack", doc.values()[1]);
        }
        pending = true;
        message = "";
        PacketDistributor.sendToServer(new RewardImportRequestPayload(containerId, data));
        rebuild.run();
    }

    public void init(Font font, int left, int top, Consumer<AbstractWidget> add, Runnable done) {
        body = null;
        list = new RewardPresetListWidget(font, left + AdminEditorLayout.LIST_X + 1, top + LAYOUT.listY(),
                LAYOUT.listPanelWidth() - 2, LAYOUT.listHeight(), filteredEntries(), selected, listScroll,
                id -> { selected = id; confirmingDelete = false; rebuild.run(); }, value -> listScroll = value);
        list.active = !pending;
        add.accept(list);
        EditBox filter = new EditBox(font, left + AdminEditorLayout.LIST_X, top + LAYOUT.searchY(),
                LAYOUT.listPanelWidth(), 20, tr("search"));
        filter.setHint(tr("preset_search")); filter.setMaxLength(128); filter.setValue(search);
        filter.setResponder(value -> { search = value; list.filter(filteredEntries()); });
        add.accept(filter);
        button(add, left, top, 12, 326, LAYOUT.listPanelWidth(), "import_hand", () -> request("import"), !pending && loaded);
        Draft doc = documents.get(selected);
        if (doc != null) {
            EditBox name = new EditBox(font, left + 386, top + 98, 266, 20, tr("import_name"));
            name.setMaxLength(64); name.setValue(doc.values()[0]);
            name.setResponder(value -> doc.values()[0] = value);
            name.setEditable(!doc.readonly() && !pending); add.accept(name);
            ScaledMultiLineEditBox editor = new ScaledMultiLineEditBox(font, left + 265, top + 200, 393, 98,
                    Component.literal("{id:\"minecraft:diamond\",count:1,components:{...}}"), tr("preset_stack"));
            editor.setCharacterCountVisible(false);
            body = editor;
            body.setCharacterLimit(65_536);
            body.setValue(doc.values()[1]);
            body.setValueListener(value -> doc.values()[1] = value);
            body.active = !doc.readonly() && !pending;
            add.accept(body);
        }
        boolean editable = !pending && doc != null && !doc.readonly();
        if (confirmingDelete) {
            button(add, left, top, 260, 326, 130, "preset_confirm_delete", () -> request("delete"), editable);
            button(add, left, top, 396, 326, 130, "preset_cancel", () -> { confirmingDelete = false; rebuild.run(); }, !pending);
        } else {
            button(add, left, top, 260, 326, 130, "preset_save", () -> request("save"), editable);
            button(add, left, top, 396, 326, 130, "delete", () -> { confirmingDelete = true; rebuild.run(); }, editable);
        }
        button(add, left, top, 532, 326, 136, "preset_refresh", () -> { loaded = false; documents.clear(); request("load"); }, !pending);
        Button close = AdaptiveButtons.builder(Component.translatable("gui.done"), b -> done.run())
                .bounds(left + 590, top + 358, 78, 20).build();
        close.active = !pending; add.accept(close);
    }

    public void labels(GuiGraphics graphics, Font font) {
        graphics.drawString(font, tr("form"), 260, 58, 0xFFD8E1E2, false);
        graphics.drawString(font, tr("preset_count"), 12, 58, 0xFFD8E1E2, false);
        Draft doc = documents.get(selected);
        if (doc != null) {
            AdaptiveButtons.renderFieldLabel(graphics, font, tr("import_name"), 265, 98, 112, 20, 0xFFCDD9DB);
            AdaptiveButtons.renderFieldLabel(graphics, font, tr("preset_id"), 265, 129, 112, 20, 0xFFCDD9DB);
            graphics.drawString(font, font.plainSubstrByWidth(doc.id(), 266), 386, 135, 0xFF91A8AD, false);
            graphics.drawString(font, font.plainSubstrByWidth(tr("field.item_preview").getString(), 112),
                    265, 166, 0xFFCDD9DB, false);
            ItemStack stack = icons.getOrDefault(selected, ItemStack.EMPTY);
            if (!stack.isEmpty()) {
                graphics.renderItem(stack, 386, 160);
                graphics.drawString(font, font.plainSubstrByWidth(stack.getHoverName().getString(), 244), 408, 166, 0xFFF1E7C9, false);
            }
            graphics.drawString(font, tr("preset_stack"), 265, 186, 0xFFCDD9DB, false);
            graphics.drawString(font, tr(doc.readonly() ? "preset_readonly" : "preset_edit_hint"), 265, 312, 0xFF91A8AD, false);
        }
        String text = pending ? tr("preset_loading").getString() : confirmingDelete ? tr("preset_delete_warning").getString() : message;
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(
                cn.blockforge.generated.createareofreight.LocalizedMessages.component(text), 320);
        for (int i = 0; i < Math.min(2, lines.size()); i++) graphics.drawString(font, lines.get(i), 260, 358 + i * 10, 0xFFFFC76B);
    }

    public boolean scroll(double x, double y, double amount) {
        if (body != null && body.isMouseOver(x, y)) return body.mouseScrolled(x, y, 0, amount);
        return list != null && list.mouseScrolled(x, y, 0, amount);
    }

    public void tooltip(GuiGraphics graphics, Font font, int x, int y, int left, int top) {
        ItemStack stack = list == null ? ItemStack.EMPTY : list.hoveredIcon(x, y);
        if (stack.isEmpty() && x >= left + 386 && x < left + 402 && y >= top + 160 && y < top + 176)
            stack = icons.getOrDefault(selected, ItemStack.EMPTY);
        if (!stack.isEmpty()) graphics.renderTooltip(font, stack, x, y);
    }

    private List<RewardPresetListWidget.Entry> filteredEntries() {
        List<RewardPresetListWidget.Entry> entries = new ArrayList<>();
        for (String id : filtered()) {
            Draft doc = documents.get(id);
            entries.add(new RewardPresetListWidget.Entry(id, doc.values()[0], icons.getOrDefault(id, ItemStack.EMPTY), doc.readonly()));
        }
        return entries;
    }

    private List<String> filtered() {
        List<String> result = new ArrayList<>();
        String needle = search.toLowerCase(java.util.Locale.ROOT);
        documents.forEach((id, doc) -> { if ((id + " " + doc.values()[0]).toLowerCase(java.util.Locale.ROOT).contains(needle)) result.add(id); });
        return result;
    }
    private static Component tr(String key) { return Component.translatable("screen.create_aerofreight.admin_editor." + key); }
    private static void button(Consumer<AbstractWidget> add, int left, int top, int x, int y, int width,
                               String label, Runnable action, boolean active) {
        Button button = AdaptiveButtons.builder(tr(label), b -> action.run()).bounds(left + x, top + y, width, 20).build();
        button.active = active; add.accept(button);
    }
}
