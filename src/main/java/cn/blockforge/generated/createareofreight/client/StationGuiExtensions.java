// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.api.client.StationGuiContext;
import cn.blockforge.generated.createareofreight.api.client.StationGuiIconKind;
import cn.blockforge.generated.createareofreight.api.client.StationGuiLayer;
import cn.blockforge.generated.createareofreight.api.client.StationGuiRenderer;
import cn.blockforge.generated.createareofreight.api.client.OrderIntroductionLayoutRenderer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import org.slf4j.Logger;

import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** 客户端 GUI 扩展注册表和资源包图标清单加载器。 */
public final class StationGuiExtensions {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation ICON_MANIFEST = ResourceLocation.fromNamespaceAndPath(
            "create_aerofreight", "station_gui_icons.json");
    private static final Map<ResourceLocation, RendererRegistration> RENDERERS = new LinkedHashMap<>();
    private static final Map<ResourceLocation, OrderIntroductionLayoutRenderer> INTRODUCTION_LAYOUTS = new LinkedHashMap<>();
    private static final Set<String> BUILTIN_INTRODUCTION_LAYOUTS = Set.of(
            "client_profile", "freight_telegram", "faction_contract", "travel_journal", "mission_briefing");
    private static final Map<StationGuiIconKind, Map<String, ResourceLocation>> REGISTERED_ICONS = iconMaps();
    private static volatile Map<StationGuiIconKind, Map<String, ResourceLocation>> resourceIcons = iconMaps();

    private StationGuiExtensions() {}

    public static synchronized void registerRenderer(ResourceLocation id, StationGuiLayer layer,
                                                     StationGuiRenderer renderer) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(layer, "layer");
        Objects.requireNonNull(renderer, "renderer");
        if (RENDERERS.putIfAbsent(id, new RendererRegistration(layer, renderer)) != null) {
            throw new IllegalArgumentException("Duplicate station GUI renderer id: " + id);
        }
    }

    public static synchronized void registerIcon(StationGuiIconKind kind, String value,
                                                 ResourceLocation sprite) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(sprite, "sprite");
        String key = normalize(value);
        ResourceLocation previous = REGISTERED_ICONS.get(kind).putIfAbsent(key, sprite);
        if (previous != null) {
            throw new IllegalArgumentException("Duplicate station GUI icon key: " + kind + "/" + value);
        }
    }

    public static synchronized void registerOrderIntroductionLayout(ResourceLocation id,
                                                                    OrderIntroductionLayoutRenderer renderer) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(renderer, "renderer");
        if (id.getNamespace().equals("create_aerofreight") && BUILTIN_INTRODUCTION_LAYOUTS.contains(id.getPath()))
            throw new IllegalArgumentException("Cannot replace built-in order introduction layout: " + id);
        if (INTRODUCTION_LAYOUTS.putIfAbsent(id, renderer) != null)
            throw new IllegalArgumentException("Duplicate order introduction layout id: " + id);
    }

    public static Optional<OrderIntroductionLayoutRenderer> orderIntroductionLayout(String value) {
        ResourceLocation id = introductionLayoutId(value);
        if (id == null) return Optional.empty();
        synchronized (StationGuiExtensions.class) {
            return Optional.ofNullable(INTRODUCTION_LAYOUTS.get(id));
        }
    }

    public static Optional<ResourceLocation> icon(StationGuiIconKind kind, String value) {
        String key = normalize(value);
        synchronized (StationGuiExtensions.class) {
            ResourceLocation registered = REGISTERED_ICONS.get(kind).get(key);
            if (registered != null) return Optional.of(registered);
        }
        return Optional.ofNullable(resourceIcons.get(kind).get(key));
    }

    public static void render(StationGuiLayer layer, StationGuiContext context, GuiGraphics graphics,
                              int mouseX, int mouseY, float partialTick) {
        List<Map.Entry<ResourceLocation, RendererRegistration>> snapshot;
        synchronized (StationGuiExtensions.class) {
            snapshot = new ArrayList<>(RENDERERS.entrySet());
        }
        for (Map.Entry<ResourceLocation, RendererRegistration> entry : snapshot) {
            if (entry.getValue().layer() != layer) continue;
            graphics.pose().pushPose();
            try {
                entry.getValue().renderer().render(context, graphics, mouseX, mouseY, partialTick);
            } catch (RuntimeException exception) {
                LOGGER.error("Station GUI renderer {} failed", entry.getKey(), exception);
            } finally {
                graphics.pose().popPose();
            }
        }
    }

    /** 由客户端资源重载监听器调用；资源包可整体覆盖图标清单。 */
    public static void reload(ResourceManager manager) {
        FreightGuiTheme.reload(manager);
        Map<StationGuiIconKind, Map<String, ResourceLocation>> loaded = iconMaps();
        manager.getResource(ICON_MANIFEST).ifPresent(resource -> {
            try (Reader reader = resource.openAsReader()) {
                JsonObject root = GsonHelper.parse(reader);
                readIconSection(root, "order_types", StationGuiIconKind.ORDER_TYPE, loaded);
                readIconSection(root, "cargo_types", StationGuiIconKind.CARGO_TYPE, loaded);
                readIconSection(root, "reward_pools", StationGuiIconKind.REWARD_POOL, loaded);
            } catch (Exception exception) {
                LOGGER.error("Unable to read station GUI icon manifest {}", ICON_MANIFEST, exception);
            }
        });
        resourceIcons = immutableIconMaps(loaded);
    }

    private static void readIconSection(JsonObject root, String field, StationGuiIconKind kind,
                                        Map<StationGuiIconKind, Map<String, ResourceLocation>> target) {
        JsonObject section = root.has(field) && root.get(field).isJsonObject()
                ? root.getAsJsonObject(field) : new JsonObject();
        for (Map.Entry<String, JsonElement> entry : section.entrySet()) {
            if (!entry.getValue().isJsonPrimitive() || !entry.getValue().getAsJsonPrimitive().isString()) {
                LOGGER.warn("Ignoring non-string station GUI icon {}.{}", field, entry.getKey());
                continue;
            }
            ResourceLocation sprite = ResourceLocation.tryParse(entry.getValue().getAsString());
            if (sprite == null) {
                LOGGER.warn("Ignoring invalid station GUI sprite id {}.{}={}",
                        field, entry.getKey(), entry.getValue().getAsString());
                continue;
            }
            target.get(kind).put(normalize(entry.getKey()), sprite);
        }
    }

    private static Map<StationGuiIconKind, Map<String, ResourceLocation>> iconMaps() {
        Map<StationGuiIconKind, Map<String, ResourceLocation>> maps = new EnumMap<>(StationGuiIconKind.class);
        for (StationGuiIconKind kind : StationGuiIconKind.values()) maps.put(kind, new LinkedHashMap<>());
        return maps;
    }

    private static Map<StationGuiIconKind, Map<String, ResourceLocation>> immutableIconMaps(
            Map<StationGuiIconKind, Map<String, ResourceLocation>> source) {
        Map<StationGuiIconKind, Map<String, ResourceLocation>> result = new EnumMap<>(StationGuiIconKind.class);
        for (StationGuiIconKind kind : StationGuiIconKind.values()) {
            result.put(kind, Map.copyOf(source.get(kind)));
        }
        return Map.copyOf(result);
    }

    private static String normalize(String value) {
        String key = Objects.requireNonNull(value, "value").trim().toLowerCase(Locale.ROOT);
        if (key.isEmpty()) throw new IllegalArgumentException("Station GUI icon value cannot be blank");
        return key;
    }

    private static ResourceLocation introductionLayoutId(String value) {
        if (value == null || value.isBlank()) return null;
        String normalized = cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.canonicalId(value.trim().toLowerCase(Locale.ROOT));
        return ResourceLocation.tryParse(normalized.contains(":")
                ? normalized : "create_aerofreight:" + normalized);
    }

    private record RendererRegistration(StationGuiLayer layer, StationGuiRenderer renderer) {}
}
