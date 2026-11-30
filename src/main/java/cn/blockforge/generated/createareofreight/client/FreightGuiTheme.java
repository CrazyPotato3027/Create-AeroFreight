// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.OrderDestinationColors;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.api.client.StationGuiSprites;
import cn.blockforge.generated.createareofreight.api.client.StationGuiType;
import cn.blockforge.generated.createareofreight.mixin.client.FontSetsAccessor;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.GsonHelper;
import org.slf4j.Logger;

import java.io.Reader;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Shared presentation for the freight interfaces. Resource lookups happen only on reload. */
final class FreightGuiTheme {
    enum Surface { PLAYER, WILD, MANIFEST, PLATFORM }

    private enum Ink {
        TITLE(0xFF3A2B20), BODY(0xFF413327), MUTED(0xFF52483B),
        ACCENT(0xFF705124), LIKES(0xFF93620E), POSITIVE(0xFF37583A), DANGER(0xFF853B30),
        BUTTON(0xFF382B20), DISABLED(0xFF60574D);

        final int paperColor;
        Ink(int paperColor) { this.paperColor = paperColor; }
    }

    static final ResourceLocation PANEL = sprite("station/shared/panel");
    static final ResourceLocation SELECTED = sprite("station/shared/selected");
    static final ResourceLocation ROW = sprite("station/shared/row");
    static final ResourceLocation MANIFEST_BACKGROUND = sprite("station/manifest/background");
    static final ResourceLocation MANIFEST_CARD = sprite("station/manifest/order_card");
    static final ResourceLocation MANIFEST_INVENTORY = sprite("station/manifest/inventory");
    static final ResourceLocation MANIFEST_SLOT = sprite("station/manifest/slot");
    static final ResourceLocation PLATFORM_BACKGROUND = sprite("station/platform/background");
    static final ResourceLocation PLATFORM_MAP = sprite("station/platform/map");
    static final ResourceLocation ROUTE_BACKGROUND = sprite("route_map/background");
    static final ResourceLocation TRACK = sprite("station/shared/scrollbar_track");
    static final ResourceLocation THUMB = sprite("station/shared/scrollbar_thumb");
    static final int CARD_VERTICAL_PADDING = 2;
    static final int LIKES_TEXT = 0xFFFFC857;
    static final int DELIVERIES_TEXT = 0xFFA8E6A0;

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation SETTINGS = sprite("freight_gui_theme.json");
    private static final ResourceLocation DEFAULTS = sprite("freight_gui_defaults.json");
    private static final ResourceLocation DEFAULT_FONT = sprite("freight_pixel");
    static final FreightGuiTheme LEGACY = new FreightGuiTheme(false, true, Minecraft.DEFAULT_FONT, Map.of(), Set.of(), Map.of());
    private static final FreightGuiTheme PAPER = new FreightGuiTheme(true, false, DEFAULT_FONT, Map.of(), Set.of(), Map.of());
    private static volatile Map<Surface, FreightGuiTheme> themes = Map.of();

    final boolean paper;
    private final boolean textShadow;
    private final ResourceLocation fontId;
    private final Map<Ink, Integer> ink;
    private final Set<ResourceLocation> spriteOverrides;
    private final Map<Integer, CardSprites> cardSprites;
    private Font scopedFont;

    private FreightGuiTheme(boolean paper, boolean textShadow, ResourceLocation fontId, Map<Ink, Integer> ink,
                            Set<ResourceLocation> spriteOverrides, Map<Integer, CardSprites> cardSprites) {
        this.paper = paper;
        this.textShadow = textShadow;
        this.fontId = fontId;
        this.ink = ink;
        this.spriteOverrides = spriteOverrides;
        this.cardSprites = cardSprites;
    }

    static FreightGuiTheme of(Surface surface) {
        return themes.getOrDefault(surface, PAPER);
    }

    static FreightGuiTheme of(StationGuiType type) {
        return of(type == StationGuiType.PLAYER_STATION ? Surface.PLAYER : Surface.WILD);
    }

    static void reload(ResourceManager manager) {
        var defaults = manager.getResource(DEFAULTS);
        String builtinPack = defaults.map(Resource::sourcePackId).orElse("");
        Settings settings = manager.getResource(SETTINGS).or(() -> defaults)
                .map(resource -> loadSettings(resource, manager)).orElse(Settings.DEFAULT);
        List<String> packOrder = manager.listPacks().map(PackResources::packId).toList();
        var result = new EnumMap<Surface, FreightGuiTheme>(Surface.class);
        for (Surface surface : Surface.values()) {
            Set<ResourceLocation> overrides = new HashSet<>();
            for (ResourceLocation id : stationSprites(surface)) {
                if (manager.getResource(spriteFile(id)).filter(resource -> !builtinPack.equals(resource.sourcePackId())).isPresent()) {
                    overrides.add(id);
                }
            }
            boolean paper = settings.style.equals("paper")
                    || (settings.style.equals("auto") && overrides.isEmpty());
            result.put(surface, new FreightGuiTheme(paper, settings.textShadow, settings.font, settings.ink,
                    Set.copyOf(overrides), paper ? loadCardSprites(surface, manager, packOrder) : Map.of()));
        }
        themes = Map.copyOf(result);
    }

    private static Map<Integer, CardSprites> loadCardSprites(Surface surface, ResourceManager manager,
                                                            List<String> packOrder) {
        ResourceLocation fallback = switch (surface) {
            case PLAYER -> StationGuiSprites.PLAYER_CARD;
            case WILD -> StationGuiSprites.WILD_CARD;
            case MANIFEST -> MANIFEST_CARD;
            case PLATFORM -> null;
        };
        if (fallback == null) return Map.of();

        int fallbackPriority = spritePriority(manager, packOrder, fallback);
        String group = surface == Surface.MANIFEST ? "manifest" : "shared";
        Map<Integer, CardSprites> sprites = new HashMap<>();
        for (var swatch : OrderDestinationColors.SWATCHES) {
            String path = "station/" + group + "/order_card_variants/" + swatch.name();
            ResourceLocation left = sprite(path + "_left");
            ResourceLocation right = sprite(path + "_right");
            sprites.put(swatch.color(), new CardSprites(
                    preferredSprite(manager, packOrder, left, fallback, fallbackPriority),
                    preferredSprite(manager, packOrder, right, fallback, fallbackPriority)));
        }
        return Map.copyOf(sprites);
    }

    private static ResourceLocation preferredSprite(ResourceManager manager, List<String> packOrder,
                                                     ResourceLocation variant, ResourceLocation fallback,
                                                     int fallbackPriority) {
        int priority = spritePriority(manager, packOrder, variant);
        return priority > -2 && priority >= fallbackPriority ? variant : fallback;
    }

    private static int spritePriority(ResourceManager manager, List<String> packOrder, ResourceLocation sprite) {
        return manager.getResource(spriteFile(sprite)).map(resource -> packOrder.indexOf(resource.sourcePackId()))
                .orElse(-2);
    }

    private static ResourceLocation spriteFile(ResourceLocation sprite) {
        return sprite.withPath("textures/gui/sprites/" + sprite.getPath() + ".png");
    }

    private static List<ResourceLocation> stationSprites(Surface surface) {
        StationGuiType type = switch (surface) {
            case PLAYER -> StationGuiType.PLAYER_STATION;
            case WILD -> StationGuiType.WILD_STATION;
            default -> null;
        };
        if (type == null) return List.of();
        return List.of(StationGuiSprites.background(type), StationGuiSprites.card(type),
                StationGuiSprites.detailsPanel(type), StationGuiSprites.scrollbarTrack(type),
                StationGuiSprites.scrollbarThumb(type), StationGuiSprites.button(type, true, false),
                StationGuiSprites.button(type, true, true), StationGuiSprites.button(type, false, false),
                StationGuiSprites.foreground(type));
    }

    private static Settings loadSettings(Resource resource, ResourceManager manager) {
        try (Reader reader = resource.openAsReader()) {
            JsonObject root = GsonHelper.parse(reader);
            int version = GsonHelper.getAsInt(root, "version", 1);
            if (version != 1) throw new IllegalArgumentException("unsupported version " + version);
            String style = GsonHelper.getAsString(root, "style", "auto");
            if (!Set.of("auto", "paper", "legacy").contains(style)) {
                throw new IllegalArgumentException("style must be auto, paper, or legacy");
            }
            ResourceLocation font = ResourceLocation.tryParse(GsonHelper.getAsString(root, "font", DEFAULT_FONT.toString()));
            if (font == null || (!font.equals(Minecraft.DEFAULT_FONT)
                    && manager.getResource(font.withPath("font/" + font.getPath() + ".json")).isEmpty())) {
                LOGGER.warn("Unknown font in {} from {}; using {}", SETTINGS, resource.sourcePackId(), DEFAULT_FONT);
                font = DEFAULT_FONT;
            }
            var ink = new EnumMap<Ink, Integer>(Ink.class);
            JsonObject colors = GsonHelper.getAsJsonObject(root, "colors", new JsonObject());
            for (Ink role : Ink.values()) {
                String name = role.name().toLowerCase(Locale.ROOT);
                if (!colors.has(name)) continue;
                var entry = colors.get(name);
                String value = entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isString() ? entry.getAsString() : "";
                if (value.matches("#[0-9a-fA-F]{6}")) {
                    ink.put(role, 0xFF000000 | Integer.parseInt(value.substring(1), 16));
                } else {
                    LOGGER.warn("Ignoring invalid {}.colors.{} in {}: expected #RRGGBB, got {}",
                            SETTINGS, name, resource.sourcePackId(), value);
                }
            }
            return new Settings(style, GsonHelper.getAsBoolean(root, "text_shadow", false), font, Map.copyOf(ink));
        } catch (Exception exception) {
            LOGGER.warn("Unable to read {} from {}; using defaults", SETTINGS, resource.sourcePackId(), exception);
            return Settings.DEFAULT;
        }
    }

    Font font(Font vanilla) {
        if (fontId.equals(Minecraft.DEFAULT_FONT)) return vanilla;
        if (scopedFont == null) {
            var lookup = ((FontSetsAccessor) vanilla).aerofreight$getFontSets();
            scopedFont = new Font(id -> lookup.apply(id.equals(Minecraft.DEFAULT_FONT) ? fontId : id), false);
        }
        return scopedFont;
    }

    boolean blit(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height) {
        if (!paper && !spriteOverrides.contains(sprite)) return false;
        graphics.blitSprite(sprite, x, y, width, height);
        return true;
    }

    boolean blitBatched(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height) {
        if (!paper && !spriteOverrides.contains(sprite)) return false;
        BatchedGuiSprite.blit(graphics, sprite, x, y, width, height);
        return true;
    }

    void panel(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
               int legacyFill, int legacyBorder) {
        if (paper) {
            blit(graphics, sprite, x, y, width, height);
        } else {
            graphics.fill(x, y, x + width, y + height, legacyFill);
            graphics.renderOutline(x, y, width, height, legacyBorder);
        }
    }

    void orderCard(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
                   int tint, boolean selected, boolean alternate, int legacyFill, int legacyBorder) {
        if (!paper) {
            graphics.fill(x, y, x + width, y + height, legacyFill);
            blit(graphics, sprite, x, y, width, height);
            graphics.renderOutline(x, y, width, height, legacyBorder);
            if (selected) graphics.renderOutline(x + 2, y + 2, width - 4, height - 4, 0xFFEAF6F4);
            return;
        }
        CardSprites variants = cardSprites.get(tint);
        ResourceLocation card = variants == null ? sprite : alternate ? variants.right() : variants.left();
        boolean composite = !card.equals(sprite);
        int cardY = composite ? y - CARD_VERTICAL_PADDING : y;
        int cardHeight = composite ? height + 2 * CARD_VERTICAL_PADDING : height - 3;
        blit(graphics, card, x, cardY, width, cardHeight);
        if (selected) {
            graphics.renderOutline(x, cardY, width, composite ? cardHeight - 3 : cardHeight, tint);
        }
    }

    static ResourceLocation button(Surface surface, boolean active, boolean hover) {
        String group = surface == Surface.MANIFEST ? "manifest" : "platform";
        return sprite("station/" + group + "/button" + (active ? (hover ? "_hovered" : "") : "_disabled"));
    }

    int color(int legacyColor) {
        Ink role = switch (legacyColor & 0xFFFFFF) {
            case 0xFFFFFF, 0xF2D39B, 0xF2E7CE, 0xF6E2B7 -> Ink.TITLE;
            case 0xB9C7C8, 0xB9D6D0, 0x9FC1C2, 0x9AAEB7 -> Ink.MUTED;
            case 0xFFD45C, 0xFFFF55, 0xF2C574 -> Ink.ACCENT;
            case LIKES_TEXT & 0xFFFFFF -> Ink.LIKES;
            case 0x9ED8A6, DELIVERIES_TEXT & 0xFFFFFF, 0x55FF55 -> Ink.POSITIVE;
            case 0xFF8A72, 0xFF8F7A, 0xFF6B6B, 0xFF8888, 0xFF5555, 0xFFAAAA -> Ink.DANGER;
            case 0xA0A0A0 -> Ink.DISABLED;
            default -> Ink.BODY;
        };
        return color(role, legacyColor);
    }

    private int color(Ink role, int legacyColor) {
        return ink.getOrDefault(role, paper ? role.paperColor : legacyColor);
    }

    int buttonColor(boolean active) {
        return active ? color(Ink.BUTTON, 0xFFFFFFFF) : color(Ink.DISABLED, 0xFFA0A0A0);
    }

    Component buttonLabel(Component label, boolean active) {
        if (!paper && ink.isEmpty() || label.getStyle().getColor() == null) return label;
        return label.copy().withStyle(style -> style.withColor((active
                ? color(style.getColor().getValue()) : buttonColor(false)) & 0xFFFFFF));
    }

    Component orderType(Component type) {
        return type.getStyle().getColor() == null || (!paper && ink.isEmpty()) ? type
                : type.copy().withStyle(style -> style.withColor(color(style.getColor().getValue()) & 0xFFFFFF));
    }

    void draw(GuiGraphics g, Font f, String text, int x, int y, int color) { draw(g, f, text, x, y, color, true); }
    void draw(GuiGraphics g, Font f, Component text, int x, int y, int color) { draw(g, f, text, x, y, color, true); }
    void draw(GuiGraphics g, Font f, FormattedCharSequence text, int x, int y, int color) {
        draw(g, f, text, x, y, color, true);
    }
    boolean shadow(boolean requested) { return textShadow && requested; }

    static String ellipsize(Font font, String text, int width) {
        if (width <= 0) return "";
        if (font.width(text) <= width) return text;
        int ellipsisWidth = font.width("…");
        if (width < ellipsisWidth) return font.plainSubstrByWidth(text, width);
        return font.plainSubstrByWidth(text, width - ellipsisWidth).stripTrailing() + "…";
    }

    void draw(GuiGraphics g, Font f, String text, int x, int y, int color, boolean shadow) {
        g.drawString(f, text, x, y, color(color), shadow(shadow));
    }
    void draw(GuiGraphics g, Font f, Component text, int x, int y, int color, boolean shadow) {
        g.drawString(f, text, x, y, color(color), shadow(shadow));
    }
    void draw(GuiGraphics g, Font f, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
        g.drawString(f, text, x, y, color(color), shadow(shadow));
    }

    static ResourceLocation sprite(String name) {
        return ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, name);
    }

    private record CardSprites(ResourceLocation left, ResourceLocation right) {}

    private record Settings(String style, boolean textShadow, ResourceLocation font, Map<Ink, Integer> ink) {
        private static final Settings DEFAULT = new Settings("auto", false, DEFAULT_FONT, Map.of());
    }
}
