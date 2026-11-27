// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.client.ui.ContainerTextInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.lwjgl.glfw.GLFW;

/**
 * 重新打开菜单时保留按钮点击前的鼠标位置，避免服务端刷新菜单把光标强制移到屏幕中心。
 */
public abstract class CursorPreservingContainerScreen<T extends AbstractContainerMenu>
        extends AbstractContainerScreen<T> {
    private static final int SCREEN_MARGIN = 8;
    private static final long RESTORE_TIMEOUT_NANOS = 2_000_000_000L;
    private static double pendingX;
    private static double pendingY;
    private static long pendingUntil;
    private static Minecraft pendingMinecraft;
    private static CursorPreservingContainerScreen<?> pendingSource;
    private static Class<?> pendingScreenType;
    private float interfaceScale = 1.0F;
    private RewardDetailsOverlay rewardDetails;
    private final java.util.List<ScrollTarget> scrollTargets = new java.util.ArrayList<>();
    private final cn.blockforge.generated.createareofreight.client.ui.ScrollbarDrag scrollbarDrag =
            new cn.blockforge.generated.createareofreight.client.ui.ScrollbarDrag();
    private ScrollTarget draggedScrollTarget;
    private record ScrollTarget(int x, int y, int width, int height, int thumb, int scroll, int maximum,
                                java.util.function.IntConsumer change) {}
    private final java.util.List<RewardLink> rewardLinks = new java.util.ArrayList<>();
    private record RewardLink(String id, long time, int total, RewardDisplay.Row row) {}
    private final java.util.List<OrderTextTooltip> orderTextTooltips = new java.util.ArrayList<>();
    private record OrderTextTooltip(int x, int y, int width, Component text) {}

    protected CursorPreservingContainerScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    /** 在会导致服务端重新打开菜单的按钮动作之前调用。 */
    protected final void preserveMouseOnMenuRefresh() {
        if (minecraft == null) return;
        pendingX = minecraft.mouseHandler.xpos();
        pendingY = minecraft.mouseHandler.ypos();
        pendingUntil = System.nanoTime() + RESTORE_TIMEOUT_NANOS;
        pendingMinecraft = minecraft;
        pendingSource = this;
        pendingScreenType = getClass();
    }

    protected final CursorPreservingContainerScreen<?> previousScreenOnMenuRefresh() {
        return pendingSource != this && pendingMinecraft == minecraft && pendingScreenType == getClass()
                && System.nanoTime() < pendingUntil ? pendingSource : null;
    }

    @Override
    protected void init() {
        interfaceScale = Math.min(1.0F, Math.min(
                (float) Math.max(1, width - SCREEN_MARGIN) / minimumLayoutWidth(),
                (float) Math.max(1, height - SCREEN_MARGIN) / imageHeight));
        super.init();
        font = guiTheme().font(minecraft.font);
        int virtualWidth = Math.max(imageWidth, (int) Math.floor(width / interfaceScale));
        int virtualHeight = Math.max(imageHeight, (int) Math.floor(height / interfaceScale));
        leftPos = (virtualWidth - imageWidth) / 2;
        leftPos += (leftExtension(virtualWidth) - guiRightExtension()) / 2;
        topPos = (virtualHeight - imageHeight) / 2;
    }

    protected int minimumLayoutWidth() { return imageWidth; }

    protected int leftExtension(int virtualWidth) { return 0; }

    protected int guiLeftExtension() { return 0; }

    protected int guiRightExtension() { return 0; }

    FreightGuiTheme guiTheme() { return FreightGuiTheme.LEGACY; }

    @Override
    public void render(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        font = guiTheme().font(minecraft.font);
        rewardLinks.clear();
        orderTextTooltips.clear();
        scrollTargets.clear();
        clearExpiredMousePosition();
        if (pendingSource != null && pendingSource != this) {
            if (pendingScreenType == getClass()) restorePendingMouse();
            else clearPendingMousePosition();
        }
        graphics.pose().pushPose();
        graphics.pose().scale(interfaceScale, interfaceScale, 1.0F);
        int interfaceMouseX = toInterface(mouseX);
        int interfaceMouseY = toInterface(mouseY);
        super.render(graphics, interfaceMouseX, interfaceMouseY, partialTick);
        if (rewardDetails != null && rewardDetails.closed()) rewardDetails = null;
        if (rewardDetails == null) renderCustomTooltip(graphics, interfaceMouseX, interfaceMouseY);
        else {
            graphics.flush();
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 700);
            rewardDetails.render(graphics, font, leftPos, topPos, imageWidth, imageHeight,
                    interfaceMouseX, interfaceMouseY, guiTheme());
            graphics.flush();
            graphics.pose().popPose();
        }
        graphics.pose().popPose();
    }

    /**
     * 子界面可在这里绘制非容器槽位的原版提示框。调用发生在界面、按钮和普通槽位提示之后，
     * 并且鼠标坐标已经换算到自适应界面坐标系。
     */
    protected void renderCustomTooltip(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY) {
    }

    protected final void drawOrderCardText(GuiGraphics graphics, String text, int x, int y, int width, int color,
                                           boolean rightAligned) {
        String visible = FreightGuiTheme.ellipsize(font, text, width);
        if (!visible.equals(text)) {
            orderTextTooltips.add(new OrderTextTooltip(x, y, width, Component.literal(text)));
        }
        int drawX = rightAligned ? x + width - font.width(visible) : x;
        drawOrderTextAtPixel(graphics, visible, drawX, y, color, 1.0F);
    }

    protected final void drawOrderDestination(GuiGraphics graphics, Component stationName, BlockPos pos,
                                              int x, int y, int width, int color) {
        String coordinates = Component.translatable("screen.create_aerofreight.order_card_xyz",
                pos.getX(), pos.getY(), pos.getZ()).getString();
        String name = stationName.getString();
        String visible = Component.translatable("screen.create_aerofreight.order_card_destination", name, coordinates).getString();
        if (font.width(visible) > width) {
            String withoutName = Component.translatable("screen.create_aerofreight.order_card_destination", "", coordinates).getString();
            String shortName = FreightGuiTheme.ellipsize(font, name, width - font.width(withoutName));
            visible = Component.translatable("screen.create_aerofreight.order_card_destination", shortName, coordinates).getString();
            if (shortName.isEmpty() || font.width(visible) > width) visible = coordinates;
        }
        orderTextTooltips.add(new OrderTextTooltip(x, y, width,
                Component.translatable("screen.create_aerofreight.destination_with_name",
                        stationName, pos.getX(), pos.getY(), pos.getZ())));
        drawOrderCoordinates(graphics, visible, x, y, width, color);
    }

    protected final void drawOrderCoordinates(GuiGraphics graphics, String coordinates, int x, int y, int width, int color) {
        int textWidth = font.width(coordinates);
        // Keep coordinates complete even with unusually wide resource-pack fonts.
        drawOrderTextAtPixel(graphics, coordinates, x, y, color, textWidth <= width ? 1.0F : (float) width / textWidth);
    }

    private void drawOrderTextAtPixel(GuiGraphics graphics, String text, int x, int y, int color, float scale) {
        graphics.pose().pushPose();
        cn.blockforge.generated.createareofreight.client.ui.GuiPixelAlignment.translate(graphics, x, y);
        graphics.pose().scale(scale, scale, 1);
        guiTheme().draw(graphics, font, text, 0, 0, color, rewardTextShadow());
        graphics.pose().popPose();
    }

    final net.minecraft.client.gui.Font currencyFont() { return font; }

    final void registerEconomyTooltip(int x, int y, int width, java.util.List<Component> details) {
        var text = Component.empty();
        for (Component line : details) {
            if (!text.getSiblings().isEmpty()) text.append("\n");
            text.append(line);
        }
        orderTextTooltips.add(0, new OrderTextTooltip(x, y, width, text));
    }

    protected final void confirmEconomyAcceptance(cn.blockforge.generated.createareofreight.application.order.OrderEconomyQuote quote, Runnable accept) {
        if (quote.unavailable()) return;
        if (quote.fees().isEmpty()) {
            accept.run();
            return;
        }
        var body = Component.empty();
        for (Component line : CurrencyOrderDisplay.details(quote, true, false)) {
            if (!body.getSiblings().isEmpty()) body.append("\n");
            body.append(line);
        }
        minecraft.setScreen(new net.minecraft.client.gui.screens.ConfirmScreen(confirmed -> {
            minecraft.setScreen(this);
            if (confirmed) accept.run();
        }, CurrencyOrderDisplay.text("confirm"), body));
    }

    protected final boolean renderOrderTextTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        for (OrderTextTooltip tooltip : orderTextTooltips) {
            if (mouseX >= tooltip.x() && mouseX < tooltip.x() + tooltip.width()
                    && mouseY >= tooltip.y() && mouseY < tooltip.y() + font.lineHeight) {
                // Tooltip positioning uses actual GUI dimensions, independent of the container's scale.
                graphics.pose().pushPose();
                graphics.pose().scale(1.0F / interfaceScale, 1.0F / interfaceScale, 1.0F);
                graphics.renderTooltip(font, font.split(tooltip.text(), Math.max(1, Math.min(220, width - 20))),
                        scissorStart(mouseX), scissorStart(mouseY));
                graphics.pose().popPose();
                return true;
            }
        }
        return false;
    }

    @Override
    public void renderBackground(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY,
                                 float partialTick) {
        // 全屏暗化层使用真实界面坐标；容器本体继续处于外层自适应缩放坐标系。
        graphics.pose().pushPose();
        graphics.pose().scale(1.0F / interfaceScale, 1.0F / interfaceScale, 1.0F);
        renderTransparentBackground(graphics);
        graphics.pose().popPose();
        renderBg(graphics, partialTick, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (handleRewardDetailsClick(mouseX, mouseY, button)) return true;
        if (handleScrollbarClick(mouseX, mouseY, button)) return true;
        return super.mouseClicked(toInterface(mouseX), toInterface(mouseY), button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (handleScrollbarRelease(button)) return true;
        if (hasRewardDetails()) { rewardDetails.release(); return true; }
        if (button == 0 && isDragging() && getFocused() != null) {
            getFocused().mouseReleased(toInterface(mouseX), toInterface(mouseY), button);
            setDragging(false);
            return true;
        }
        return super.mouseReleased(toInterface(mouseX), toInterface(mouseY), button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (hasRewardDetails()) { rewardDetails.drag(toInterface(mouseY)); return true; }
        if (handleScrollbarDrag(mouseY, button)) return true;
        // AbstractContainerScreen handles item dragging itself and does not forward this event
        // to focused child widgets. Forward captured widget gestures before its slot handler.
        if (button == 0 && isDragging() && getFocused() != null) {
            getFocused().mouseDragged(toInterface(mouseX), toInterface(mouseY), button,
                    dragX / interfaceScale, dragY / interfaceScale);
            return true;
        }
        return super.mouseDragged(toInterface(mouseX), toInterface(mouseY), button,
                dragX / interfaceScale, dragY / interfaceScale);
    }

    /** Register the exact painted geometry each frame; input uses the same scaled coordinates. */
    protected final void registerScrollbar(int x, int y, int width, int height, int thumb, int scroll,
                                           int maximum, java.util.function.IntConsumer change) {
        if (maximum > 0) scrollTargets.add(new ScrollTarget(x, y, width, height, thumb, scroll, maximum, change));
    }
    protected final void clearScrollbarTargets() { scrollTargets.clear(); }

    @Override public void resize(Minecraft minecraft, int width, int height) {
        handleScrollbarRelease(0);
        setDragging(false);
        super.resize(minecraft, width, height);
    }
    protected final boolean handleScrollbarClick(double mouseX, double mouseY, int button) {
        if (button != 0 || hasRewardDetails()) return false;
        for (int i = scrollTargets.size() - 1; i >= 0; i--) {
            ScrollTarget target = scrollTargets.get(i);
            if (scrollbarDrag.begin(toInterface(mouseX), toInterface(mouseY), target.x(), target.y(),
                    target.width(), target.height(), target.thumb(), target.scroll(), target.maximum())) {
                draggedScrollTarget = target;
                target.change().accept(scrollbarDrag.position(toInterface(mouseY), target.y(), target.height(),
                        target.thumb(), target.maximum()));
                return true;
            }
        }
        return false;
    }
    protected final boolean handleScrollbarDrag(double mouseY, int button) {
        if (button != 0 || draggedScrollTarget == null || !scrollbarDrag.dragging()) return false;
        ScrollTarget target = draggedScrollTarget;
        target.change().accept(scrollbarDrag.position(toInterface(mouseY), target.y(), target.height(),
                target.thumb(), target.maximum()));
        return true;
    }
    protected final boolean handleScrollbarRelease(int button) {
        if (button != 0 || draggedScrollTarget == null) return false;
        draggedScrollTarget = null;
        scrollbarDrag.release();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (hasRewardDetails()) { rewardDetails.scroll(scrollY); return true; }
        return super.mouseScrolled(toInterface(mouseX), toInterface(mouseY), scrollX, scrollY);
    }

    protected final java.util.List<RewardDisplay.RewardIcon> drawOrderRewards(
            net.minecraft.client.gui.GuiGraphics graphics, int x, int y,
            java.util.List<net.minecraft.world.item.ItemStack> stacks, int total, String orderId, long orderTime,
            int maxWidth, int clipTop, int clipBottom) {
        RewardDisplay.Row row = RewardDisplay.drawRow(graphics, font, x, y, stacks, total, maxWidth,
                rewardTextShadow(), guiTheme());
        if (row.hidden() > 0 && y >= clipTop && y + 16 <= clipBottom)
            rewardLinks.add(new RewardLink(orderId, orderTime, total, row));
        return row.icons();
    }

    protected boolean rewardTextShadow() { return true; }

    protected final boolean hasRewardDetails() { return rewardDetails != null && !rewardDetails.closed(); }

    protected final boolean handleRewardDetailsClick(double mouseX, double mouseY, int button) {
        if (hasRewardDetails()) { rewardDetails.click(toInterface(mouseX), toInterface(mouseY), button); return true; }
        if (button != 0) return false;
        double x = toInterface(mouseX), y = toInterface(mouseY);
        for (RewardLink link : rewardLinks) {
            RewardDisplay.Row row = link.row();
            if (x >= row.moreX() && x < row.moreX() + row.moreWidth() && y >= row.y() && y < row.y() + 16) {
                rewardDetails = new RewardDetailsOverlay(menu.containerId, link.id(), link.time(), link.total());
                return true;
            }
        }
        return false;
    }

    public final void onRewardDetails(cn.blockforge.generated.createareofreight.RewardDetailsPayload payload) {
        if (hasRewardDetails() && payload.containerId() == menu.containerId) rewardDetails.accept(payload);
    }

    @Override protected void containerTick() {
        super.containerTick();
        if (hasRewardDetails()) rewardDetails.tick();
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (hasRewardDetails()) {
            if (minecraft.options.keyInventory.matches(keyCode, scanCode)) rewardDetails.key(GLFW.GLFW_KEY_ESCAPE);
            else rewardDetails.key(keyCode);
            return true;
        }
        if (minecraft != null
                && ContainerTextInput.handleShortcut(minecraft.options, getFocused(), keyCode, scanCode, modifiers)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** 供包含地图或滚动区的子界面在自定义命中检测前换算鼠标坐标。 */
    protected final double toInterface(double coordinate) {
        return coordinate / interfaceScale;
    }

    protected final int toInterface(int coordinate) {
        return (int) Math.floor(coordinate / interfaceScale);
    }

    /** 将自适应界面坐标换回真实屏幕坐标，供 JEI 等外部 GUI 覆盖层使用。 */
    public final int toScreenCoordinate(int interfaceCoordinate) {
        return (int) Math.floor(interfaceCoordinate * interfaceScale);
    }

    /**
     * 返回容器经自适应缩放后在 Minecraft GUI 坐标系中的真实边界。
     * JEI 等覆盖层不能直接使用 {@link #leftPos}、{@link #topPos} 与原始图片尺寸，
     * 否则在 {@code interfaceScale < 1} 时会把侧栏绘制到容器上方。
     */
    public final int scaledGuiLeft() {
        return (int) Math.floor((leftPos - guiLeftExtension()) * interfaceScale);
    }

    public final int scaledGuiTop() {
        return (int) Math.floor(topPos * interfaceScale);
    }

    public final int scaledGuiWidth() {
        int right = (int) Math.ceil((leftPos + imageWidth + guiRightExtension()) * interfaceScale);
        return Math.max(1, right - scaledGuiLeft());
    }

    public final int scaledGuiHeight() {
        int bottom = (int) Math.ceil((topPos + imageHeight) * interfaceScale);
        return Math.max(1, bottom - scaledGuiTop());
    }

    /** 子界面在 super.render 之后绘制最高层浮窗时使用相同缩放。 */
    protected final float interfaceScale() {
        return interfaceScale;
    }

    /** GuiGraphics 的 scissor 不读取 PoseStack，裁剪框必须显式换回屏幕坐标。 */
    protected final int scissorStart(int interfaceCoordinate) {
        return (int) Math.floor(interfaceCoordinate * interfaceScale);
    }

    protected final int scissorEnd(int interfaceCoordinate) {
        return (int) Math.ceil(interfaceCoordinate * interfaceScale);
    }

    private void restorePendingMouse() {
        if (pendingMinecraft != minecraft || System.nanoTime() > pendingUntil) {
            clearPendingMousePosition();
            return;
        }
        GLFW.glfwSetCursorPos(minecraft.getWindow().getWindow(), pendingX, pendingY);
        clearPendingMousePosition();
    }

    private static void clearExpiredMousePosition() {
        if (pendingMinecraft != null && System.nanoTime() > pendingUntil) clearPendingMousePosition();
    }

    private static void clearPendingMousePosition() {
        pendingMinecraft = null;
        pendingSource = null;
        pendingScreenType = null;
        pendingUntil = 0L;
    }
}
