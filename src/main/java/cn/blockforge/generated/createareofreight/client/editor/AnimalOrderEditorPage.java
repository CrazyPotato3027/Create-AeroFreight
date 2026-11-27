// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.editor;

import cn.blockforge.generated.createareofreight.AnimalOrderConfig;
import cn.blockforge.generated.createareofreight.client.ui.AdaptiveButtons;
import cn.blockforge.generated.createareofreight.client.ui.AnimalOrderPreview;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static cn.blockforge.generated.createareofreight.client.editor.AdminEditorLayout.*;

/** Drafts and controls for the two animal tabs in the main order editor. */
public final class AnimalOrderEditorPage {
    private static final AdminEditorLayout LAYOUT = new AdminEditorLayout(false);
    private static final int INPUT_OFFSET = 182;
    private static final int PREVIEW_HEIGHT = 76;
    private static final List<String> SPECIES_FIELDS = List.of("weight", "danger", "maxquantity", "cage");
    private static final List<String> TEMPLATE_FIELDS = List.of("id", "species", "quantity", "adultonly", "type",
            "generalrewards", "specialrewards", "rewardpool", "chance", "lockintroduction", "introductiontemplate",
            "introductioncontent", "destination", "mindistance", "maxdistance", "experiencereward", "payout");
    private static final List<String> TOGGLES = List.of("adultonly", "generalrewards", "specialrewards", "experiencereward", "lockintroduction");
    private static final String PENDING_SPECIES_SETTINGS = "|weight=1|danger=1|maxQuantity=1";
    private static final String ALL_SPECIES = "*";
    private static final int MAX_SPECIES_LENGTH = 2048;

    private final boolean speciesPage;
    private final List<String> rows;
    private final List<String> availableSpecies;
    private final Supplier<List<String>> poolOptions;
    private final Runnable rebuild;
    private final AnimalOrderPreview preview = new AnimalOrderPreview();
    private final Map<String, String> fields = new LinkedHashMap<>();
    private List<Entry> shown = List.of();
    private boolean picking;
    private boolean dirty;
    private String query = "";
    private int selected = -1;
    private Entry candidate;
    private Button confirmButton;
    private int listScroll;
    private int formScroll;
    private int left, top;
    private Font font;
    private float scale;
    private Component error = Component.empty();
    private AnimalOrderConfig.Inspection inspection;

    public AnimalOrderEditorPage(boolean speciesPage, List<String> rows, List<String> availableSpecies,
                                 Supplier<List<String>> poolOptions, Runnable rebuild) {
        this.speciesPage = speciesPage;
        this.rows = rows;
        this.availableSpecies = availableSpecies;
        this.poolOptions = poolOptions;
        this.rebuild = rebuild;
        resetSelection();
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("screen.create_aerofreight.animal." + key, args);
    }

    private static Component editorText(String key, Object... args) {
        return Component.translatable("screen.create_aerofreight.admin_editor." + key, args);
    }

    public void resetSelection() {
        picking = false;
        candidate = null;
        query = "";
        listScroll = 0;
        select(rows.isEmpty() ? -1 : 0);
    }

    public void init(Font font, int left, int top, float scale, Consumer<AbstractWidget> widgets, Dropdown speciesDropdown) {
        this.font = font;
        this.left = left;
        this.top = top;
        this.scale = scale;
        confirmButton = null;
        refreshList();

        boolean searchAnimals = speciesPage;
        Component placeholder = searchAnimals ? tr("search") : editorText("search_hint");
        EditBox search = new EditBox(font, left + LIST_X, top + LAYOUT.searchY(), LAYOUT.listPanelWidth(), 20, editorText("search"));
        search.setMaxLength(160);
        search.setValue(query);
        search.setHint(placeholder);
        widgets.accept(search);

        int buttonY = top + 326;
        if (picking) {
            widgets.accept(AdaptiveButtons.builder(tr("back"), button -> back())
                    .bounds(left + LIST_X, buttonY, 70, 20).build());
            confirmButton = AdaptiveButtons.builder(tr("confirm_add"), button -> confirmCandidate())
                    .bounds(left + 86, buttonY, 152, 20).build();
            confirmButton.active = candidate != null;
            widgets.accept(confirmButton);
            search.setResponder(this::updateSearch);
            return;
        }

        var add = AdaptiveButtons.builder(editorText("add"), button -> add())
                .bounds(left + LIST_X, buttonY, 70, 20).build();
        add.active = !speciesPage || !query.isBlank();
        widgets.accept(add);
        search.setResponder(value -> {
            updateSearch(value);
            add.active = !speciesPage || !query.isBlank();
        });
        var remove = AdaptiveButtons.builder(editorText("delete"), button -> remove())
                .bounds(left + 166, buttonY, 72, 20).build();
        remove.active = selected >= 0;
        widgets.accept(remove);
        if (selected < 0) return;

        var names = names();
        for (int index = formScroll; index < Math.min(formScroll + visibleFields(), names.size()); index++) {
            String key = names.get(index);
            int x = left + FORM_X + INPUT_OFFSET;
            int y = formY() + (index - formScroll) * FORM_ROW_HEIGHT - 4;
            int width = FORM_WIDTH - INPUT_OFFSET - 16;
            if (key.equals("species")) {
                var selectedSpecies = selectedSpecies();
                String label = selectedSpecies.isEmpty() ? tr("all_species").getString()
                        : selectedSpecies.size() == 1 ? speciesName(selectedSpecies.getFirst())
                        : tr("species_count", selectedSpecies.size()).getString();
                widgets.accept(AdaptiveButtons.builder(Component.literal(label + " ▼"),
                        button -> speciesDropdown.open(x, y, width)).bounds(x, y, width, 20).build());
                continue;
            }
            if (TOGGLES.contains(key)) {
                boolean enabled = Boolean.parseBoolean(fields.getOrDefault(key, "false"));
                widgets.accept(AdaptiveButtons.builder(editorText(enabled ? "checkbox.enabled" : "checkbox.disabled"), button -> {
                    setField(key, Boolean.toString(!enabled));
                    rebuild.run();
                }).bounds(x, y, width, 20).build());
                continue;
            }
            EditBox box = new EditBox(font, x, y, width, 20, tr(key));
            box.setMaxLength(128);
            box.setValue(fields.getOrDefault(key, ""));
            if (key.equals("quantity") || key.equals("cage")) box.setHint(tr(key + "_hint"));
            box.setResponder(value -> setField(key, value));
            widgets.accept(box);
        }
    }

    private void setField(String key, String value) {
        fields.put(key, value);
        dirty = true;
        if (key.equals("cage")) inspection = null;
    }

    private void updateSearch(String value) {
        query = value;
        listScroll = 0;
        refreshList();
    }

    private List<String> selectedSpecies() {
        return java.util.Arrays.stream(fields.getOrDefault("species", "").split(","))
                .map(String::trim).filter(id -> !id.isBlank()).map(AnimalOrderEditorPage::canonicalId).distinct().toList();
    }

    public List<String> speciesOptions() {
        var options = new LinkedHashSet<String>();
        options.add(ALL_SPECIES);
        availableSpecies.stream().map(AnimalOrderEditorPage::id).map(AnimalOrderEditorPage::canonicalId)
                .sorted(Comparator.comparing(this::speciesName, String.CASE_INSENSITIVE_ORDER).thenComparing(id -> id))
                .forEach(options::add);
        options.addAll(selectedSpecies());
        return List.copyOf(options);
    }

    public String speciesOptionLabel(String id) {
        if (id.equals(ALL_SPECIES)) return tr("all_species").getString();
        return speciesName(id) + " [" + id + "]";
    }

    public boolean isSpeciesOptionSelected(String id) {
        var selectedSpecies = selectedSpecies();
        return id.equals(ALL_SPECIES) ? selectedSpecies.isEmpty() : selectedSpecies.contains(id);
    }

    public void toggleSpecies(String id) {
        if (id.equals(ALL_SPECIES)) {
            setField("species", "");
        } else {
            var next = new ArrayList<>(selectedSpecies());
            if (!next.remove(id)) next.add(id);
            String result = String.join(",", next);
            if (result.length() > MAX_SPECIES_LENGTH) {
                error = tr("invalid_fields");
                return;
            }
            setField("species", result);
        }
        error = Component.empty();
    }

    private static String canonicalId(String id) {
        ResourceLocation parsed = ResourceLocation.tryParse(id);
        return parsed == null ? id : parsed.toString();
    }

    private String speciesName(String id) {
        ResourceLocation parsed = ResourceLocation.tryParse(id);
        return parsed == null ? id : AnimalOrderPreview.name(parsed).getString();
    }

    private List<String> names() { return speciesPage ? SPECIES_FIELDS : TEMPLATE_FIELDS; }
    private int formY() { return top + LAYOUT.formY() + (speciesPage ? PREVIEW_HEIGHT : 0); }
    private int formHeight() { return top + PANEL_BOTTOM - formY() - 5; }
    private int visibleFields() { return formHeight() / FORM_ROW_HEIGHT; }

    private void refreshList() {
        String search = query.toLowerCase(Locale.ROOT).strip();
        List<Entry> choices = new ArrayList<>();
        if (picking && !search.isEmpty()) {
            var existing = rows.stream().map(AnimalOrderEditorPage::id).map(ResourceLocation::tryParse).collect(Collectors.toSet());
            for (var entry : BuiltInRegistries.ENTITY_TYPE.entrySet()) {
                var type = entry.getValue();
                var id = entry.getKey().location();
                if (!type.canSerialize() || type == EntityType.ARMOR_STAND || type == EntityType.PLAYER || existing.contains(id)) continue;
                var choice = new Entry(-1, id.toString(), type.getDescription().getString());
                if (choice.matches(search)) choices.add(choice);
            }
            choices.sort(Comparator.comparing(Entry::name, String.CASE_INSENSITIVE_ORDER).thenComparing(Entry::id));
        } else if (!picking) {
            for (int index = 0; index < rows.size(); index++) {
                String id = id(rows.get(index));
                ResourceLocation species = speciesPage ? ResourceLocation.tryParse(id) : null;
                var choice = new Entry(index, id, species == null ? id : AnimalOrderPreview.name(species).getString());
                if (choice.matches(search)) choices.add(choice);
            }
        }
        shown = choices;
        if (candidate != null && !shown.contains(candidate)) selectCandidate(null);
        setListScroll(listScroll);
    }

    private static String id(String row) { return row.split("\\|", 2)[0].trim(); }

    private void select(int index) {
        selected = index;
        fields.clear();
        inspection = null;
        dirty = false;
        error = Component.empty();
        formScroll = 0;
        if (index < 0) return;
        String[] parts = rows.get(index).split("\\|");
        fields.put("id", parts[0]);
        if (speciesPage) fields.putAll(Map.of("weight", "1", "danger", "1", "maxquantity", "1"));
        else fields.putAll(Map.of("chance", "0.25", "quantity", "0", "type", "normal", "adultonly", "false",
                "rewardpool", "auto", "generalrewards", "true", "specialrewards", "true", "experiencereward", "true"));
        for (int i = 1; i < parts.length; i++) {
            String[] pair = parts[i].split("=", 2);
            if (pair.length == 2) fields.put(pair[0].trim().toLowerCase(Locale.ROOT), pair[1].trim());
        }
    }

    private String row() {
        StringBuilder result = new StringBuilder(fields.getOrDefault("id", "").trim());
        fields.forEach((key, value) -> {
            if (value.contains("|") || value.contains("\n")) throw new IllegalArgumentException("|");
            if (!key.equals("id") && !value.isBlank()) result.append('|').append(key).append('=').append(value.trim());
        });
        return result.toString();
    }

    public boolean commit() {
        if (selected < 0 || !dirty) return true;
        try {
            String row = row();
            if (speciesPage) AnimalOrderConfig.parseSpecies(row);
            else {
                var template = AnimalOrderConfig.parseTemplate(row);
                String pool = template.order().rewardPool();
                if (!pool.equalsIgnoreCase("auto") && !poolOptions.get().contains(pool)) {
                    error = tr("pool_invalid");
                    return false;
                }
            }
            for (int index = 0; index < rows.size(); index++) {
                if (index != selected && id(rows.get(index)).equals(id(row))) {
                    error = tr("duplicate");
                    return false;
                }
            }
            rows.set(selected, row);
            dirty = false;
            error = Component.empty();
            refreshList();
            return true;
        } catch (IllegalArgumentException exception) {
            error = tr("invalid_fields");
            return false;
        }
    }

    private void add() {
        if ((speciesPage && query.isBlank()) || !commit()) return;
        if (speciesPage) {
            picking = true;
            selectCandidate(null);
            listScroll = 0;
            rebuild.run();
            return;
        }
        int next = 1;
        String name = "animal_1";
        while (containsId(name)) name = "animal_" + ++next;
        appendAndSelect(name + "|chance=0.25|quantity=0|type=normal");
    }

    private boolean containsId(String value) { return rows.stream().anyMatch(row -> id(row).equals(value)); }

    private void selectCandidate(Entry entry) {
        candidate = entry;
        inspection = null;
        error = Component.empty();
        if (confirmButton != null) confirmButton.active = candidate != null;
    }

    private void back() {
        picking = false;
        selectCandidate(null);
        listScroll = 0;
        rebuild.run();
    }

    private void confirmCandidate() {
        if (candidate == null) return;
        String row = candidate.id() + PENDING_SPECIES_SETTINGS;
        var level = Minecraft.getInstance().level;
        if (level != null && AnimalOrderConfig.inspect(level, AnimalOrderConfig.parseSpecies(row)).status() == AnimalOrderConfig.Status.UNSAVABLE) {
            error = tr("status.unsavable");
            return;
        }
        picking = false;
        selectCandidate(null);
        appendAndSelect(row);
    }

    private void appendAndSelect(String row) {
        rows.add(row);
        query = "";
        select(rows.size() - 1);
        listScroll = rows.size();
        rebuild.run();
    }

    private void remove() {
        if (selected < 0) return;
        rows.remove(selected);
        select(rows.isEmpty() ? -1 : Math.min(selected, rows.size() - 1));
        rebuild.run();
    }

    public boolean mouseClicked(double x, double y, int button) {
        if (button != 0 || x < left + LIST_X || x >= left + LAYOUT.listContentRight() || y < top + LAYOUT.listY()
                || y >= top + LAYOUT.listY() + LAYOUT.visibleListRows() * LIST_ROW_HEIGHT) return false;
        int index = listScroll + ((int) y - top - LAYOUT.listY()) / LIST_ROW_HEIGHT;
        if (index >= shown.size()) return true;
        Entry entry = shown.get(index);
        if (picking) selectCandidate(entry);
        else if (entry.index() != selected && commit()) {
            select(entry.index());
            rebuild.run();
        }
        return true;
    }

    public boolean mouseScrolled(double x, double y, double dy) {
        int step = (int) Math.signum(dy);
        if (x >= left + LIST_X && x < left + LIST_X + LAYOUT.listPanelWidth()
                && y >= top + LAYOUT.listY() && y < top + PANEL_BOTTOM) {
            setListScroll(listScroll - step);
            return true;
        }
        if (!picking && selected >= 0 && x >= left + FORM_X && x < left + FORM_X + FORM_WIDTH
                && y >= formY() && y < top + PANEL_BOTTOM) {
            setFormScroll(Math.clamp(formScroll - step, 0, Math.max(0, names().size() - visibleFields())));
            return true;
        }
        return false;
    }

    private void setListScroll(int offset) {
        listScroll = Math.clamp(offset, 0, Math.max(0, shown.size() - LAYOUT.visibleListRows()));
    }

    private void setFormScroll(int offset) {
        if (offset == formScroll) return;
        formScroll = offset;
        rebuild.run();
    }

    public void render(GuiGraphics graphics, Scrollbar scrollbar) {
        graphics.drawString(font, picking ? tr("picker") : editorText("entries", shown.size()), left + LIST_X, top + 58, 0xFFD8E1E2, false);
        graphics.drawString(font, editorText("form"), left + FORM_X, top + 58, 0xFFD8E1E2, false);
        for (int index = listScroll; index < Math.min(shown.size(), listScroll + LAYOUT.visibleListRows()); index++) {
            Entry entry = shown.get(index);
            int row = index - listScroll;
            int y = top + LAYOUT.listY() + row * LIST_ROW_HEIGHT;
            boolean active = picking ? entry.equals(candidate) : entry.index() == selected;
            int color = active ? 0xFF17656D : row % 2 == 0 ? 0xFF303A40 : 0xFF2A3338;
            graphics.fill(left + LIST_X + 1, y, left + LAYOUT.listContentRight(), y + LIST_ROW_HEIGHT - 1, color);
            int nameX = left + LIST_X + 6;
            int width = LAYOUT.listContentRight() - LIST_X - 12;
            String name = speciesPage ? entry.name() : (entry.index() + 1) + ". " + entry.name();
            line(graphics, Component.literal(name), nameX, y + (speciesPage ? 3 : 8), width, 0xFFF1F4F4);
            if (speciesPage) line(graphics, Component.literal(entry.id()), nameX, y + 13, width, 0xFFB5C4C7);
        }
        scrollbar.draw(graphics, left + LAYOUT.listScrollbarX(), top + LAYOUT.listY(), LAYOUT.listHeight(),
                shown.size(), LAYOUT.visibleListRows(), listScroll, this::setListScroll);
        if (shown.isEmpty()) graphics.drawCenteredString(font, editorText("empty"), left + LIST_X + LAYOUT.listPanelWidth() / 2,
                top + LAYOUT.listY() + 88, 0xFFFFC76B);

        if (speciesPage && (picking ? candidate != null : selected >= 0)) renderSpecies(graphics);
        if (picking && candidate == null) {
            line(graphics, tr("picker_hint"), left + FORM_X + 6, top + LAYOUT.formY(), FORM_WIDTH - 18, 0xFF91A8AD);
        } else if (!picking && selected >= 0) {
            var names = names();
            for (int index = formScroll; index < Math.min(formScroll + visibleFields(), names.size()); index++) {
                int y = formY() + (index - formScroll) * FORM_ROW_HEIGHT - 4;
                AdaptiveButtons.renderFieldLabel(graphics, font, tr(names.get(index)), left + FORM_X + 5, y, INPUT_OFFSET - 13, 20, 0xFFF1F4F4);
            }
            scrollbar.draw(graphics, left + FORM_X + FORM_WIDTH - SCROLLBAR_WIDTH, formY(), formHeight(),
                    names.size(), visibleFields(), formScroll, this::setFormScroll);
        }
    }

    public Component error() { return error; }

    public void tooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (speciesPage && inspection != null && mouseX >= left + FORM_X && mouseX < left + FORM_X + FORM_WIDTH
                && mouseY >= top + LAYOUT.formY() && mouseY < formY()) {
            graphics.renderTooltip(font, statusText(), mouseX, mouseY);
        }
    }

    private Component statusText() {
        return tr("status." + inspection.status().name().toLowerCase(Locale.ROOT));
    }

    private void renderSpecies(GuiGraphics graphics) {
        ResourceLocation resource = ResourceLocation.tryParse(picking ? candidate.id() : fields.getOrDefault("id", ""));
        if (resource == null) return;
        int x = left + FORM_X + 6, y = top + LAYOUT.formY();
        int size = 60;
        graphics.fill(x, y, x + size, y + size, 0xFF1B2227);
        graphics.renderOutline(x, y, size, size, 0xFF6F8288);
        graphics.enableScissor((int) Math.floor((x + 1) * scale), (int) Math.floor((y + 1) * scale),
                (int) Math.ceil((x + size - 1) * scale), (int) Math.ceil((y + size - 1) * scale));
        try { preview.render(graphics, resource, true, x, y, size, size); }
        finally { graphics.disableScissor(); }
        int tx = x + size + 8;
        int space = left + FORM_X + FORM_WIDTH - tx - 8;
        line(graphics, AnimalOrderPreview.name(resource), tx, y + 2, space, 0xFFF1F4F4);
        line(graphics, Component.literal(resource.toString()), tx, y + 13, space, 0xFFB5C4C7);
        var level = Minecraft.getInstance().level;
        if (inspection == null && level != null) {
            try {
                var species = AnimalOrderConfig.parseSpecies(picking ? candidate.id() + PENDING_SPECIES_SETTINGS : row());
                inspection = AnimalOrderConfig.inspect(level, species);
            } catch (IllegalArgumentException exception) {
                inspection = new AnimalOrderConfig.Inspection(AnimalOrderConfig.Status.UNKNOWN, null);
            }
        }
        if (inspection == null) return;
        if (inspection.cage() != null) line(graphics, tr("size", inspection.cage().width(), inspection.cage().height()), tx, y + 24, space, 0xFFF1F4F4);
        int ty = y + (inspection.cage() == null ? 24 : 35);
        for (var fragment : font.split(statusText(), space)) {
            if (ty + font.lineHeight > y + size) break;
            graphics.drawString(font, fragment, tx, ty, inspection.status() == AnimalOrderConfig.Status.AVAILABLE ? 0xFFB5C4C7 : 0xFFFFC76B, false);
            ty += font.lineHeight;
        }
    }

    private void line(GuiGraphics graphics, Component text, int x, int y, int width, int color) {
        graphics.drawString(font, font.plainSubstrByWidth(text.getString(), width), x, y, color, false);
    }

    @FunctionalInterface
    public interface Dropdown {
        void open(int x, int y, int width);
    }

    @FunctionalInterface
    public interface Scrollbar {
        void draw(GuiGraphics graphics, int x, int y, int height, int total, int visible, int scroll, IntConsumer change);
    }

    private record Entry(int index, String id, String name) {
        boolean matches(String filter) {
            return id.toLowerCase(Locale.ROOT).contains(filter) || name.toLowerCase(Locale.ROOT).contains(filter);
        }
    }
}
