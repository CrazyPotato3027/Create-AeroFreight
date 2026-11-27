// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.ReturnOrderOriginsPayload;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.client.ui.OrderTitleBadges;
import cn.blockforge.generated.createareofreight.infrastructure.network.ReturnOrderOrigins;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/** Exercises real origin snapshots, bounded wire decoding and title/badge placements without a game window. */
public final class ReturnOrderRegression {
    public static void main(String[] args) throws Exception {
        BlockPos a = new BlockPos(-123, 64, 458);
        BlockPos b = new BlockPos(456, 81, -789);
        CompoundTag player = new CompoundTag();
        ListTag accepted = new ListTag();
        accepted.add(order(a));
        accepted.add(order(a));
        accepted.add(order(b));
        accepted.add(new CompoundTag());
        player.put(DispatchStationBlock.ACTIVE_ORDERS, accepted);
        CompoundTag before = player.copy();
        var origins = ReturnOrderOrigins.fromPersistentData(player);
        require(player.equals(before), "display snapshots must not mutate accepted orders or cargo data");
        require(origins.positions().size() == 2 && origins.matches(a) && origins.matches(b),
                "all accepted origins must match, with repeated stations deduplicated");
        require(!origins.matches(BlockPos.ZERO) && !origins.matches(a.above()),
                "missing coordinates must not create a zero origin; station coordinates must match exactly");
        require(ReturnOrderOrigins.fromPersistentData(new CompoundTag()).equals(ReturnOrderOrigins.EMPTY),
                "another player with no orders must have no return markers");
        accepted.remove(0);
        require(ReturnOrderOrigins.fromPersistentData(player).matches(a),
                "one cancelled order must not remove an origin still used by another accepted order");
        accepted.remove(0);
        require(!ReturnOrderOrigins.fromPersistentData(player).matches(a),
                "completing or cancelling the last order from a station must remove its return marker");
        accepted.clear();
        require(ReturnOrderOrigins.fromPersistentData(player).equals(ReturnOrderOrigins.EMPTY),
                "completing all orders must clear every marker");
        CompoundTag legacy = order(a);
        legacy.putBoolean(DispatchStationBlock.ACTIVE_ORDER, true);
        require(ReturnOrderOrigins.fromPersistentData(legacy).matches(a), "legacy accepted origins must remain usable");

        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var original = new ReturnOrderOriginsPayload(17, b, origins);
            ReturnOrderOriginsPayload.STREAM_CODEC.encode(bytes, original);
            require(ReturnOrderOriginsPayload.STREAM_CODEC.decode(bytes).equals(original) && !bytes.isReadable(),
                    "wire round trip must preserve origins, station and container identity");
            bytes.clear();
            ReturnOrderOrigins.EMPTY.write(bytes);
            require(ReturnOrderOrigins.read(bytes).equals(ReturnOrderOrigins.EMPTY), "empty wire snapshots must clear state");
            for (int count : new int[]{-1, 513, Integer.MAX_VALUE}) {
                bytes.clear();
                bytes.writeVarInt(count);
                expectInvalid(() -> ReturnOrderOrigins.read(bytes));
            }
            Set<Long> maximum = new HashSet<>();
            for (int i = 0; i < 512; i++) maximum.add(new BlockPos(i, 70, -i).asLong());
            bytes.clear();
            new ReturnOrderOrigins(maximum).write(bytes);
            require(ReturnOrderOrigins.read(bytes).positions().equals(maximum), "maximum accepted-order count must round trip");
        } finally {
            bytes.release();
        }

        // Include extra-wide resource-pack glyphs and icons taking space from the shared header row.
        for (int glyphWidth : new int[]{9, 16, 24}) {
            for (String returnLabel : new String[]{"返", "RE"}) {
                for (int iconOffset : new int[]{0, 14, 20}) {
                    int availableWidth = 178 - 12 - iconOffset;
                    for (boolean friend : new boolean[]{false, true}) {
                        for (boolean returning : new boolean[]{false, true}) {
                            String title = "PFR-12345  很长的订单类型名称".repeat(3);
                            var layout = OrderTitleBadges.layout(title, availableWidth, friend, returning, "友", returnLabel,
                                    text -> width(text, glyphWidth), (text, budget) -> truncate(text, budget, glyphWidth));
                            int titleRight = width(layout.title(), glyphWidth);
                            require((layout.friendX() >= 0) == friend && (layout.returnX() >= 0) == returning,
                                    "friend/return combinations must retain precisely the requested markers");
                            if (friend) require(layout.friendX() >= titleRight + 4
                                            && layout.friendX() + glyphWidth <= availableWidth,
                                    "friend marker must not overlap the title or leave the card");
                            if (returning) {
                                int precedingRight = friend ? layout.friendX() + glyphWidth : titleRight;
                                require(layout.returnX() >= precedingRight + 4
                                                && layout.returnX() + width(returnLabel, glyphWidth) <= availableWidth,
                                        "return marker must follow the friend marker when present, without clipping");
                            }
                        }
                    }
                }
                var friendOnly = OrderTitleBadges.layout("FRT-1", 166, true, false,
                        "友", returnLabel, text -> width(text, glyphWidth), (text, budget) -> truncate(text, budget, glyphWidth));
                var returnOnly = OrderTitleBadges.layout("FRT-1", 166, false, true,
                        "友", returnLabel, text -> width(text, glyphWidth), (text, budget) -> truncate(text, budget, glyphWidth));
                require(friendOnly.friendX() == returnOnly.returnX(), "standalone return marker must occupy the friend marker position");
            }
        }
        require(OrderTitleBadges.RETURN_COLOR == 0xFFFFAAAA, "return marker must be light red");
        Path root = Path.of(args[0]);
        String client = Files.readString(root.resolve("src/main/java/cn/blockforge/generated/createareofreight/ClientModEvents.java"));
        require(client.contains("player.containerMenu.containerId != payload.containerId()")
                        && client.contains("menu.stationPos().equals(payload.stationPos())"),
                "late packets must be ignored when the player's station menu has changed");
        String sharedScreen = Files.readString(root.resolve(
                "src/main/java/cn/blockforge/generated/createareofreight/client/StationOrderScreen.java"));
        require(sharedScreen.contains("OrderTitleBadges.draw"), "the shared title renderer must draw the badges");
        for (String name : new String[]{"DispatchStationScreen", "PlayerDispatchStationScreen"}) {
            String screen = Files.readString(root.resolve("src/main/java/cn/blockforge/generated/createareofreight/client/" + name + ".java"));
            require(screen.contains("drawStationOrderTitle(") && screen.contains("menu.isReturnOrder(order.destination())"),
                    "both station screens must use the same badge layout and viewer-specific matching");
        }
        System.out.println("Return order regression checks passed.");
    }

    private static CompoundTag order(BlockPos source) {
        var tag = new CompoundTag();
        tag.putInt("SourceX", source.getX());
        tag.putInt("SourceY", source.getY());
        tag.putInt("SourceZ", source.getZ());
        return tag;
    }

    private static int width(String text, int glyphWidth) {
        return text.codePoints().map(point -> point < 128 ? 6 : glyphWidth).sum();
    }

    private static String truncate(String text, int budget, int glyphWidth) {
        var visible = new StringBuilder();
        for (int point : text.codePoints().toArray()) {
            int nextWidth = point < 128 ? 6 : glyphWidth;
            if (nextWidth > budget) break;
            visible.appendCodePoint(point);
            budget -= nextWidth;
        }
        return visible.toString();
    }

    private static void expectInvalid(Runnable action) {
        try { action.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("invalid snapshot length was accepted");
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
