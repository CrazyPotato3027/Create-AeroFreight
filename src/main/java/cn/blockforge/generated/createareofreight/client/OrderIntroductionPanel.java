// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.OrderIntroduction;
import cn.blockforge.generated.createareofreight.StationStatistics;
import cn.blockforge.generated.createareofreight.client.ui.DefaultFreightDisplay;
import cn.blockforge.generated.createareofreight.client.ui.GuiPixelAlignment;
import cn.blockforge.generated.createareofreight.api.client.OrderIntroductionLayoutContext;
import cn.blockforge.generated.createareofreight.api.client.OrderIntroductionLayoutRenderer;
import cn.blockforge.generated.createareofreight.api.client.StationGuiType;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.yggdrasil.ProfileResult;
import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Set;
import org.slf4j.Logger;

/** 两种配送站共用的结构化订单介绍标题与正文排版。 */
final class OrderIntroductionPanel {
    private static final ResourceLocation STEVE_SKIN = ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");
    static final int HEADER_HEIGHT = 43;
    static final int LINE_HEIGHT = 10;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<UUID, CompletableFuture<PlayerSkin>> PLAYER_SKINS = new ConcurrentHashMap<>();
    private static final Set<String> REPORTED_LAYOUT_FAILURES = ConcurrentHashMap.newKeySet();
    private static final OrderIntroductionLayoutRenderer DEFAULT_RENDERER = new OrderIntroductionLayoutRenderer() {
        @Override
        public void renderHeader(OrderIntroductionLayoutContext context, GuiGraphics graphics) {
            renderDefaultHeader(graphics, context.font(), context.introduction(), theme(context),
                    context.x(), context.y(), context.width());
        }

        @Override
        public void renderBodyLine(OrderIntroductionLayoutContext context, GuiGraphics graphics,
                                   FormattedCharSequence line, int lineIndex, int x, int y) {
            graphics.pose().pushPose();
            GuiPixelAlignment.translate(graphics, x, y);
            theme(context).draw(graphics, context.font(), line, 0, 0, 0xFFD5E0E0);
            graphics.pose().popPose();
        }
    };

    private OrderIntroductionPanel() {}

    static List<FormattedCharSequence> bodyLines(Font font, OrderIntroduction introduction, int width) {
        OrderIntroduction effective = DefaultFreightDisplay.introduction(introduction);
        OrderIntroductionLayoutRenderer renderer = renderer(effective);
        try {
            List<FormattedCharSequence> lines = renderer.bodyLines(font, effective, width);
            if (lines != null) return List.copyOf(lines);
        } catch (RuntimeException exception) {
            reportFailure(effective.layout(), exception);
        }
        return DEFAULT_RENDERER.bodyLines(font, effective, width);
    }

    static boolean hasStationAnnouncement(StationStatistics announcement) {
        return announcement != null && announcement.hasAnnouncement();
    }

    static List<FormattedCharSequence> announcementLines(Font font, StationStatistics announcement, int width,
                                                         FreightGuiTheme theme) {
        if (!hasStationAnnouncement(announcement)) return List.of();
        int available = Math.max(1, width);
        List<FormattedCharSequence> lines = new ArrayList<>();
        if (announcement.showLikes()) lines.addAll(font.split(Component.translatable(
                "screen.create_aerofreight.station_total_likes", announcement.likes())
                .withStyle(style -> style.withColor(theme.color(FreightGuiTheme.LIKES_TEXT) & 0xFFFFFF)), available));
        if (announcement.showDeliveries()) lines.addAll(font.split(Component.translatable(
                "screen.create_aerofreight.station_total_deliveries", announcement.deliveries())
                .withStyle(style -> style.withColor(theme.color(0xFFA8E6A0) & 0xFFFFFF)), available));
        if (!lines.isEmpty() && !announcement.announcement().isBlank()) lines.add(FormattedCharSequence.EMPTY);
        if (!announcement.announcement().isBlank())
            lines.addAll(font.split(Component.literal(announcement.announcement()), available));
        return lines;
    }

    static void renderAnnouncementHeader(GuiGraphics graphics, Font font, StationStatistics announcement,
                                         int x, int y, int width, FreightGuiTheme theme) {
        cn.blockforge.generated.createareofreight.client.ui.AdaptiveButtons.renderFieldLabel(graphics, font,
                Component.translatable("screen.create_aerofreight.destination_station_announcement"),
                x + 7, y + 4, width - 14, 11, theme.color(0xFFFFD45C));
        String station = announcement.ownerName();
        if (!station.isBlank()) {
            theme.draw(graphics, font, FreightGuiTheme.ellipsize(font, station, width - 14), x + 7, y + 17, 0xFF9FC1C2);
        }
        graphics.fill(x + 6, y + 29, x + width - 6, y + 30, theme.paper ? 0xFFD6C8AE : 0xFF49636B);
    }

    static void renderHeader(GuiGraphics graphics, Font font, OrderIntroduction introduction,
                             StationGuiType stationType, int x, int y, int width, int height) {
        OrderIntroduction effective = DefaultFreightDisplay.introduction(introduction);
        OrderIntroductionLayoutContext context = new OrderIntroductionLayoutContext(
                stationType, effective, font, x, y, width, height);
        OrderIntroductionLayoutRenderer renderer = renderer(effective);
        try {
            renderer.renderHeader(context, graphics);
            return;
        } catch (RuntimeException exception) {
            reportFailure(effective.layout(), exception);
        }
        DEFAULT_RENDERER.renderHeader(context, graphics);
    }

    static void renderBodyLine(GuiGraphics graphics, Font font, OrderIntroduction introduction,
                               StationGuiType stationType, int panelX, int panelY, int panelWidth, int panelHeight,
                               FormattedCharSequence line, int lineIndex, int x, int y) {
        OrderIntroduction effective = DefaultFreightDisplay.introduction(introduction);
        OrderIntroductionLayoutContext context = new OrderIntroductionLayoutContext(
                stationType, effective, font, panelX, panelY, panelWidth, panelHeight);
        OrderIntroductionLayoutRenderer renderer = renderer(effective);
        try {
            renderer.renderBodyLine(context, graphics, line, lineIndex, x, y);
            return;
        } catch (RuntimeException exception) {
            reportFailure(effective.layout(), exception);
        }
        DEFAULT_RENDERER.renderBodyLine(context, graphics, line, lineIndex, x, y);
    }

    private static void renderDefaultHeader(GuiGraphics graphics, Font font, OrderIntroduction introduction,
                                            FreightGuiTheme theme, int x, int y, int width) {
        if (introduction == null || introduction.isEmpty()) {
            theme.draw(graphics, font, Component.translatable("screen.create_aerofreight.order_description"),
                    x + 7, y + 6, 0xFFF2D39B);
            return;
        }
        int accent = 0xFF000000 | introduction.accentColor();
        int secondary = 0xFF000000 | introduction.secondaryColor();
        graphics.fill(x + 1, y + 1, x + 4, y + HEADER_HEIGHT - 2, accent);
        graphics.fill(x + 5, y + 18, x + width - 6, y + 19, secondary);
        String templateName = introduction.templateDisplayName().isBlank()
                ? introduction.templateId() : introduction.templateDisplayName();
        // Let the right-hand name extend leftward, reserving a gap before the title.
        String displayedName = FreightGuiTheme.ellipsize(font, templateName, Math.max(0, (width - 16) / 2));
        int nameX = x + width - 7 - font.width(displayedName);
        int titleWidth = Math.max(0, nameX - (x + 9) - 10);
        theme.draw(graphics, font, FreightGuiTheme.ellipsize(font, introduction.title(), titleWidth), x + 9, y + 6, 0xFFF2E7CE);
        theme.draw(graphics, font, displayedName, nameX, y + 6, theme.paper ? 0xFFFFD45C : accent);

        int badgeX = x + 8;
        int badgeY = y + 23;
        graphics.fill(badgeX, badgeY, badgeX + 13, badgeY + 13, secondary);
        graphics.renderOutline(badgeX, badgeY, 13, 13, accent);
        if (!renderPlayerAvatar(graphics, introduction.avatar(), badgeX + 1, badgeY + 1, 11)) {
            String initial = introduction.commissionerName().isBlank() ? "?"
                    : introduction.commissionerName().substring(0, 1);
            graphics.drawString(font, initial, badgeX + 4, badgeY + 3, 0xFFFFFFFF, theme.shadow(true));
        }
        String commissioner = introduction.commissionerName();
        String faction = introduction.factionName();
        theme.draw(graphics, font, FreightGuiTheme.ellipsize(font, commissioner, width / 3), x + 26, y + 23, 0xFFE6ECEB);
        theme.draw(graphics, font, FreightGuiTheme.ellipsize(font, faction, width / 2), x + 26, y + 34, 0xFF9FC1C2);
    }

    private static FreightGuiTheme theme(OrderIntroductionLayoutContext context) {
        FreightGuiTheme theme = FreightGuiTheme.of(context.stationType());
        return theme.paper && !usesBuiltinLayout(context.introduction()) ? FreightGuiTheme.LEGACY : theme;
    }

    static boolean usesBuiltinLayout(OrderIntroduction introduction) {
        return renderer(introduction) == DEFAULT_RENDERER;
    }

    private static OrderIntroductionLayoutRenderer renderer(OrderIntroduction introduction) {
        return StationGuiExtensions.orderIntroductionLayout(introduction.layout()).orElse(DEFAULT_RENDERER);
    }

    private static void reportFailure(String layout, RuntimeException exception) {
        String id = layout == null || layout.isBlank() ? "create_aerofreight:default" : layout;
        if (REPORTED_LAYOUT_FAILURES.add(id))
            LOGGER.error("Order introduction layout {} failed; using the built-in layout", id, exception);
    }

    private static boolean renderPlayerAvatar(GuiGraphics graphics, String avatar, int x, int y, int size) {
        if ("steve".equals(avatar)) {
            PlayerFaceRenderer.draw(graphics, STEVE_SKIN, x, y, size);
            return true;
        }
        UUID profileId = playerProfileId(avatar);
        if (profileId == null) return false;
        PlayerFaceRenderer.draw(graphics, playerSkin(profileId), x, y, size);
        return true;
    }

    static PlayerSkin playerSkin(UUID profileId) {
        CompletableFuture<PlayerSkin> future = PLAYER_SKINS.computeIfAbsent(profileId,
                OrderIntroductionPanel::loadPlayerSkin);
        return future.getNow(DefaultPlayerSkin.get(profileId));
    }

    private static CompletableFuture<PlayerSkin> loadPlayerSkin(UUID profileId) {
        Minecraft minecraft = Minecraft.getInstance();
        return CompletableFuture.supplyAsync(() -> {
                    ProfileResult result = minecraft.getMinecraftSessionService().fetchProfile(profileId, false);
                    return result == null ? new GameProfile(profileId, "") : result.profile();
                }, Util.backgroundExecutor())
                .thenCompose(profile -> minecraft.getSkinManager().getOrLoad(profile))
                .exceptionally(ignored -> DefaultPlayerSkin.get(profileId));
    }

    private static UUID playerProfileId(String avatar) {
        if (avatar == null || !avatar.toLowerCase(Locale.ROOT).startsWith("player:")) return null;
        String value = avatar.substring("player:".length()).trim();
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

}
