// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.client;

import net.minecraft.resources.ResourceLocation;

/**
 * 可由资源包覆盖的固定 GUI sprite ID。对应文件位于
 * {@code assets/create_aerofreight/textures/gui/sprites/station/...}。
 */
public final class StationGuiSprites {
    public static final ResourceLocation WILD_BACKGROUND = id("station/wild/background");
    public static final ResourceLocation WILD_CARD = id("station/wild/order_card");
    public static final ResourceLocation WILD_DETAILS_PANEL = id("station/wild/details_panel");
    public static final ResourceLocation WILD_SCROLLBAR_TRACK = id("station/wild/scrollbar_track");
    public static final ResourceLocation WILD_SCROLLBAR_THUMB = id("station/wild/scrollbar_thumb");
    public static final ResourceLocation WILD_BUTTON = id("station/wild/button");
    public static final ResourceLocation WILD_BUTTON_HOVERED = id("station/wild/button_hovered");
    public static final ResourceLocation WILD_BUTTON_DISABLED = id("station/wild/button_disabled");
    public static final ResourceLocation WILD_FOREGROUND = id("station/wild/foreground");

    public static final ResourceLocation PLAYER_BACKGROUND = id("station/player/background");
    public static final ResourceLocation PLAYER_CARD = id("station/player/order_card");
    public static final ResourceLocation PLAYER_DETAILS_PANEL = id("station/player/details_panel");
    public static final ResourceLocation PLAYER_SCROLLBAR_TRACK = id("station/player/scrollbar_track");
    public static final ResourceLocation PLAYER_SCROLLBAR_THUMB = id("station/player/scrollbar_thumb");
    public static final ResourceLocation PLAYER_BUTTON = id("station/player/button");
    public static final ResourceLocation PLAYER_BUTTON_HOVERED = id("station/player/button_hovered");
    public static final ResourceLocation PLAYER_BUTTON_DISABLED = id("station/player/button_disabled");
    public static final ResourceLocation PLAYER_FOREGROUND = id("station/player/foreground");

    private StationGuiSprites() {}

    public static ResourceLocation background(StationGuiType type) {
        return type == StationGuiType.WILD_STATION ? WILD_BACKGROUND : PLAYER_BACKGROUND;
    }

    public static ResourceLocation card(StationGuiType type) {
        return type == StationGuiType.WILD_STATION ? WILD_CARD : PLAYER_CARD;
    }

    public static ResourceLocation detailsPanel(StationGuiType type) {
        return type == StationGuiType.WILD_STATION ? WILD_DETAILS_PANEL : PLAYER_DETAILS_PANEL;
    }

    public static ResourceLocation scrollbarTrack(StationGuiType type) {
        return type == StationGuiType.WILD_STATION ? WILD_SCROLLBAR_TRACK : PLAYER_SCROLLBAR_TRACK;
    }

    public static ResourceLocation scrollbarThumb(StationGuiType type) {
        return type == StationGuiType.WILD_STATION ? WILD_SCROLLBAR_THUMB : PLAYER_SCROLLBAR_THUMB;
    }

    public static ResourceLocation button(StationGuiType type, boolean active, boolean hovered) {
        if (!active) return type == StationGuiType.WILD_STATION ? WILD_BUTTON_DISABLED : PLAYER_BUTTON_DISABLED;
        if (hovered) return type == StationGuiType.WILD_STATION ? WILD_BUTTON_HOVERED : PLAYER_BUTTON_HOVERED;
        return type == StationGuiType.WILD_STATION ? WILD_BUTTON : PLAYER_BUTTON;
    }

    public static ResourceLocation foreground(StationGuiType type) {
        return type == StationGuiType.WILD_STATION ? WILD_FOREGROUND : PLAYER_FOREGROUND;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("create_aerofreight", path);
    }
}
