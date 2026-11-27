// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.item;

import cn.blockforge.generated.createareofreight.FreightOrdersConfig;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.SpecialFreightOrdersConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 自定义订单券的特殊模板选择菜单。 */
public final class CustomOrderTicketMenu extends AbstractContainerMenu {
    public static final int PAGE_SIZE = 6;
    public static final int PREVIOUS_PAGE_BUTTON = 0;
    public static final int NEXT_PAGE_BUTTON = 1;
    public static final int BIND_BUTTON_BASE = 100;

    private final InteractionHand hand;
    private final int page;
    private final int pageCount;
    private final int total;
    private final List<Entry> entries;

    public CustomOrderTicketMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, readHand(buffer), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                readEntries(buffer));
    }

    private CustomOrderTicketMenu(int containerId, InteractionHand hand, int page, int pageCount,
                                  int total, List<Entry> entries) {
        super(GeneratedMod.CUSTOM_ORDER_TICKET_MENU.get(), containerId);
        this.hand = hand;
        this.page = page;
        this.pageCount = pageCount;
        this.total = total;
        this.entries = List.copyOf(entries);
    }

    public static boolean open(ServerPlayer player, InteractionHand hand, int requestedPage) {
        ItemStack ticket = player.getItemInHand(hand);
        if (!ticket.is(GeneratedMod.CUSTOM_ORDER_TICKET.get()) || CustomOrderTicketItem.isBound(ticket)) return false;
        List<FreightOrdersConfig.OrderTemplate> templates = SpecialFreightOrdersConfig.templates();
        int pageCount = Math.max(1, (templates.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = Math.max(0, Math.min(pageCount - 1, requestedPage));
        int start = page * PAGE_SIZE;
        int end = Math.min(templates.size(), start + PAGE_SIZE);
        List<Entry> entries = new ArrayList<>(Math.max(0, end - start));
        for (int index = start; index < end; index++) entries.add(Entry.of(templates.get(index)));
        Snapshot snapshot = new Snapshot(hand, page, pageCount, templates.size(), entries);
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, menuPlayer) -> new CustomOrderTicketMenu(containerId,
                        snapshot.hand(), snapshot.page(), snapshot.pageCount(), snapshot.total(), snapshot.entries()),
                Component.translatable("screen.create_aerofreight.custom_ticket.title")),
                buffer -> writeSnapshot(buffer, snapshot));
        return true;
    }

    private static InteractionHand readHand(RegistryFriendlyByteBuf buffer) {
        return buffer.readVarInt() == InteractionHand.OFF_HAND.ordinal()
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    private static void writeSnapshot(RegistryFriendlyByteBuf buffer, Snapshot snapshot) {
        buffer.writeVarInt(snapshot.hand().ordinal());
        buffer.writeVarInt(snapshot.page());
        buffer.writeVarInt(snapshot.pageCount());
        buffer.writeVarInt(snapshot.total());
        buffer.writeVarInt(snapshot.entries().size());
        for (Entry entry : snapshot.entries()) entry.write(buffer);
    }

    private static List<Entry> readEntries(RegistryFriendlyByteBuf buffer) {
        int count = Math.min(PAGE_SIZE, Math.max(0, buffer.readVarInt()));
        List<Entry> entries = new ArrayList<>(count);
        for (int index = 0; index < count; index++) entries.add(Entry.read(buffer));
        return entries;
    }

    public List<Entry> entries() { return entries; }
    public int page() { return page; }
    public int pageCount() { return pageCount; }
    public int total() { return total; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer)) return false;
        int entry = id - BIND_BUTTON_BASE;
        if (entry >= 0 && entry < entries.size()) {
            if (!CustomOrderTicketItem.bind(serverPlayer, hand, entries.get(entry).id())) return false;
            serverPlayer.displayClientMessage(Component.translatable(
                    "message.create_aerofreight.custom_ticket_bound", entries.get(entry).id()), false);
            serverPlayer.closeContainer();
            return true;
        }
        int target = id == PREVIOUS_PAGE_BUTTON ? page - 1
                : id == NEXT_PAGE_BUTTON ? page + 1 : page;
        if (target == page || target < 0 || target >= pageCount) return false;
        return open(serverPlayer, hand, target);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        if (!(player instanceof ServerPlayer)) return true;
        ItemStack stack = player.getItemInHand(hand);
        return stack.is(GeneratedMod.CUSTOM_ORDER_TICKET.get()) && !CustomOrderTicketItem.isBound(stack);
    }

    private record Snapshot(InteractionHand hand, int page, int pageCount, int total, List<Entry> entries) {}

    public record Entry(String id, String cargoType, int width, int height, int length,
                        boolean randomSize, int orderType, double chance, int payout,
                        BlockPos destination, String cargoTemplate) {
        private static Entry of(FreightOrdersConfig.OrderTemplate template) {
            int type = template.express() == null ? -1 : template.express() ? 1 : 0;
            return new Entry(template.id(), template.cargoType(), template.width(), template.height(),
                    template.length(), template.randomSize(), type, template.chance(),
                    template.rewardOptions().experienceEnabled() ? template.payout() : 0,
                    template.fixedDestination(), template.cargoTemplate() == null ? "" : template.cargoTemplate());
        }

        private void write(RegistryFriendlyByteBuf buffer) {
            buffer.writeUtf(id, 128);
            buffer.writeUtf(cargoType, 128);
            buffer.writeVarInt(width);
            buffer.writeVarInt(height);
            buffer.writeVarInt(length);
            buffer.writeBoolean(randomSize);
            buffer.writeByte(orderType);
            buffer.writeDouble(chance);
            buffer.writeVarInt(payout);
            buffer.writeBoolean(destination != null);
            if (destination != null) buffer.writeBlockPos(destination);
            buffer.writeUtf(cargoTemplate, 128);
        }

        private static Entry read(RegistryFriendlyByteBuf buffer) {
            String id = buffer.readUtf(128);
            String cargo = buffer.readUtf(128);
            int width = buffer.readVarInt();
            int height = buffer.readVarInt();
            int length = buffer.readVarInt();
            boolean randomSize = buffer.readBoolean();
            int type = buffer.readByte();
            double chance = buffer.readDouble();
            int payout = buffer.readVarInt();
            BlockPos destination = buffer.readBoolean() ? buffer.readBlockPos() : null;
            return new Entry(id, cargo, width, height, length, randomSize, type, chance, payout,
                    destination, buffer.readUtf(128));
        }
    }
}
