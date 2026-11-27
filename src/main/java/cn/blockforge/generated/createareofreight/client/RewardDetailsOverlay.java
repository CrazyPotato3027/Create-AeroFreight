// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.OrderRewardSnapshot;
import cn.blockforge.generated.createareofreight.RewardDetailsPayload;
import cn.blockforge.generated.createareofreight.RewardDetailsRequestPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import java.util.LinkedHashMap;
import java.util.Map;

/** Virtual list: only a bounded set of viewed rows is retained on the client. */
final class RewardDetailsOverlay {
    private static int nextRequest;
    private final int containerId;
    private final String orderId;
    private final long orderTime;
    private final Map<Integer, ItemStack> rows = new LinkedHashMap<>();
    private int total, scroll, x, y, width, height, visibleRows = 1, pendingRequest;
    private long token, sentAt, receivedAt;
    private String error = "";
    private boolean dragging, closed;

    RewardDetailsOverlay(int containerId, String orderId, long orderTime, int total) {
        this.containerId = containerId; this.orderId = orderId; this.orderTime = orderTime;
        this.total = total;
        request(0);
    }

    boolean closed() { return closed; }

    private void request(int offset) {
        pendingRequest = ++nextRequest;
        sentAt = System.nanoTime();
        PacketDistributor.sendToServer(new RewardDetailsRequestPayload(containerId, pendingRequest,
                orderId, orderTime, token, offset));
    }

    void tick() {
        long now = System.nanoTime();
        if (pendingRequest != 0) {
            if (now - sentAt > 10_000_000_000L) { pendingRequest = 0; error = "timeout"; }
            return;
        }
        if (!error.isEmpty() || now - sentAt < 150_000_000L) return;
        for (int i = scroll; i < Math.min(total, scroll + visibleRows); i++) {
            if (!rows.containsKey(i)) { request(i); return; }
        }
        // Also validate quiet open windows, so configuration reloads and removed orders cannot stay stale.
        if (now - receivedAt > 1_000_000_000L) request(scroll);
    }

    void accept(RewardDetailsPayload payload) {
        if (payload.containerId() != containerId || payload.requestId() != pendingRequest) return;
        pendingRequest = 0;
        var data = payload.data();
        String failure = data.getString("Error");
        if (failure.equals("rate")) return;
        if (!failure.isEmpty()) { error = failure; rows.clear(); return; }
        int newTotal = data.getInt("Total"), first = data.getInt("Offset");
        var entries = data.getList("Entries", Tag.TAG_COMPOUND);
        if (newTotal < 0 || first < 0 || first > newTotal || entries.size() > OrderRewardSnapshot.PAGE_STACKS
                || (long) first + entries.size() > newTotal || (first < newTotal && entries.isEmpty())) {
            error = "encoding"; rows.clear(); return;
        }
        if (token != data.getLong("Snapshot")) { rows.clear(); scroll = 0; }
        token = data.getLong("Snapshot"); total = newTotal;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, total - visibleRows)));
        var client = Minecraft.getInstance();
        if (client.level == null) return;
        for (int i = 0; i < entries.size(); i++) {
            ItemStack stack = OrderRewardSnapshot.decodeStack(entries.getCompound(i), client.level.registryAccess());
            if (stack.isEmpty()) { error = "encoding"; rows.clear(); return; }
            rows.put(first + i, stack);
        }
        while (rows.size() > 192) rows.remove(rows.keySet().iterator().next());
        receivedAt = System.nanoTime(); error = "";
    }

    void render(GuiGraphics graphics, Font font, int left, int top, int hostWidth, int hostHeight,
                int mouseX, int mouseY, FreightGuiTheme theme) {
        width = Math.min(348, hostWidth - 16); height = Math.min(308, hostHeight - 24);
        x = left + (hostWidth - width) / 2; y = top + (hostHeight - height) / 2;
        visibleRows = Math.max(1, (height - 78) / 24);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, total - visibleRows)));
        graphics.fill(left, top, left + hostWidth, top + hostHeight, 0xD0000000);
        theme.panel(graphics, FreightGuiTheme.PANEL, x, y, width, height, 0xFF202D34, 0xFFB9D6D0);
        theme.draw(graphics, font, font.plainSubstrByWidth(Component.translatable(
                "screen.create_aerofreight.reward_details.title", orderId).getString(), width - 42), x + 10, y + 10, 0xFFFFD45C);
        theme.draw(graphics, font, Component.translatable("screen.create_aerofreight.reward_details.total", total), x + 10, y + 26, 0xFFB9D6D0);
        theme.draw(graphics, font, "X", x + width - 20, y + 10, 0xFFFFFFFF);
        ItemStack hovered = null;
        if (!error.isEmpty()) graphics.drawWordWrap(font, Component.translatable(
                "screen.create_aerofreight.reward_details." + error), x + 12, y + 54, width - 34, 0xFFFF8888);
        for (int row = 0; error.isEmpty() && row < visibleRows && scroll + row < total; row++) {
            int rowY = y + 44 + row * 24;
            if (!theme.blit(graphics, row % 2 == 0 ? FreightGuiTheme.ROW : FreightGuiTheme.PANEL,
                    x + 8, rowY, width - 26, 23)) {
                graphics.fill(x + 8, rowY, x + width - 18, rowY + 23, row % 2 == 0 ? 0xFF2B3A42 : 0xFF25333A);
            }
            ItemStack stack = rows.get(scroll + row);
            if (stack == null) { theme.draw(graphics, font, "...", x + 14, rowY + 7, 0xFF9AAEB7); continue; }
            graphics.renderItem(stack, x + 12, rowY + 3);
            theme.draw(graphics, font, font.plainSubstrByWidth(stack.getHoverName().getString(), width - 116),
                    x + 36, rowY + 7, 0xFFE5ECEE);
            String quantity = "×" + stack.getCount();
            theme.draw(graphics, font, quantity, x + width - 24 - font.width(quantity), rowY + 7, 0xFFFFD45C);
            if (mouseX >= x + 12 && mouseX < x + 28 && mouseY >= rowY + 3 && mouseY < rowY + 19) hovered = stack;
        }
        int trackHeight = visibleRows * 24;
        graphics.fill(x + width - 13, y + 44, x + width - 8, y + 44 + trackHeight, 0xFF101C22);
        theme.blit(graphics, FreightGuiTheme.TRACK, x + width - 13, y + 44, 5, trackHeight);
        if (total > visibleRows) {
            int thumb = Math.max(12, (int) ((long) trackHeight * visibleRows / total));
            int thumbY = y + 44 + (int) ((long) (trackHeight - thumb) * scroll / Math.max(1, total - visibleRows));
            graphics.fill(x + width - 13, thumbY, x + width - 8, thumbY + thumb, 0xFFB9D6D0);
            theme.blit(graphics, FreightGuiTheme.THUMB, x + width - 13, thumbY, 5, thumb);
        }
        theme.draw(graphics, font, Component.translatable("screen.create_aerofreight.reward_details.refresh"), x + width - 42, y + height - 19, 0xFFB9D6D0);
        String status = error.isEmpty() ? "hint" : "retry";
        theme.draw(graphics, font, font.plainSubstrByWidth(Component.translatable(
                "screen.create_aerofreight.reward_details." + status).getString(), width - 70), x + 10, y + height - 19,
                error.isEmpty() ? 0xFF9AAEB7 : 0xFFFF8888);
        if (hovered != null && error.isEmpty()) graphics.renderTooltip(font, hovered, mouseX, mouseY);
    }

    void click(double mouseX, double mouseY, int button) {
        if (button != 0) return;
        if (mouseX >= x + width - 28 && mouseX < x + width && mouseY >= y && mouseY < y + 30) { closed = true; return; }
        if (mouseX >= x + width - 55 && mouseX < x + width && mouseY >= y + height - 30 && mouseY < y + height) {
            rows.clear(); error = ""; token = 0; scroll = 0; request(0); return;
        }
        if (mouseX >= x + width - 18 && mouseX < x + width && mouseY >= y + 44 && mouseY < y + 44 + visibleRows * 24) {
            int track = visibleRows * 24;
            int thumb = Math.max(12, (int) ((long) track * visibleRows / Math.max(visibleRows, total)));
            dragging = scrollbarDrag.begin(mouseX, mouseY, x + width - 18, y + 44, 18, track,
                    thumb, scroll, Math.max(0, total - visibleRows));
            drag(mouseY);
        }
    }

    private void move(int amount) { scroll = cn.blockforge.generated.createareofreight.client.ui.RewardPreviewLayout.scroll(scroll, amount, total, visibleRows); }
    void scroll(double amount) { move(-(int) Math.signum(amount) * 3); }
    void drag(double mouseY) {
        if (!dragging) return;
        int track = visibleRows * 24;
        int thumb = Math.max(12, (int) ((long) track * visibleRows / Math.max(visibleRows, total)));
        scroll = scrollbarDrag.position(mouseY, y + 44, track, thumb, Math.max(0, total - visibleRows));
    }
    private final cn.blockforge.generated.createareofreight.client.ui.ScrollbarDrag scrollbarDrag =
            new cn.blockforge.generated.createareofreight.client.ui.ScrollbarDrag();
    void release() { dragging = false; scrollbarDrag.release(); }
    void key(int key) {
        if (key == GLFW.GLFW_KEY_ESCAPE) closed = true;
        else if (key == GLFW.GLFW_KEY_DOWN) move(1);
        else if (key == GLFW.GLFW_KEY_UP) move(-1);
        else if (key == GLFW.GLFW_KEY_PAGE_DOWN) move(visibleRows);
        else if (key == GLFW.GLFW_KEY_PAGE_UP) move(-visibleRows);
        else if (key == GLFW.GLFW_KEY_HOME) scroll = 0;
        else if (key == GLFW.GLFW_KEY_END) scroll = Math.max(0, total - visibleRows);
    }
}
