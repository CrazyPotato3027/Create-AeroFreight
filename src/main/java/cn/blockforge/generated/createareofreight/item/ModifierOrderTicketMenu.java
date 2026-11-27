// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.item;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.api.modifier.ModifierCategory;
import cn.blockforge.generated.createareofreight.modifier.ModifierCatalog;
import cn.blockforge.generated.createareofreight.api.modifier.ModifierDefinition;
import cn.blockforge.generated.createareofreight.modifier.ModifierOrderSnapshot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** 服务端权威的词条选择菜单，按钮仅提交注册表索引。 */
public final class ModifierOrderTicketMenu extends AbstractContainerMenu {
    public static final int TOGGLE_BUTTON_BASE = 100;
    public static final int CONFIRM_BUTTON = 10;

    private final InteractionHand hand;
    private final List<String> selectedIds;
    private final ModifierOrderSnapshot.Attributes attributes;
    private final List<Entry> entries;

    public ModifierOrderTicketMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        super(GeneratedMod.MODIFIER_ORDER_TICKET_MENU.get(), containerId);
        this.hand = readHand(buffer);
        this.selectedIds = readSelectedIds(buffer);
        this.attributes = readAttributes(buffer);
        this.entries = List.copyOf(readEntries(buffer));
    }

    private ModifierOrderTicketMenu(int containerId, InteractionHand hand,
                                    ModifierOrderSnapshot snapshot, List<Entry> entries) {
        super(GeneratedMod.MODIFIER_ORDER_TICKET_MENU.get(), containerId);
        this.hand = hand;
        this.selectedIds = List.copyOf(snapshot.selectedIds());
        this.attributes = snapshot.attributes();
        this.entries = List.copyOf(entries);
    }

    public static boolean open(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(GeneratedMod.MODIFIER_ORDER_TICKET.get())) return false;
        ModifierOrderSnapshot snapshot = ModifierOrderTicketItem.snapshot(stack);
        if (snapshot.confirmed()) return false;
        List<Entry> entries = ModifierCatalog.definitions().stream()
                .map(definition -> Entry.of(definition, snapshot.canToggle(definition.id())))
                .toList();
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, menuPlayer) -> new ModifierOrderTicketMenu(
                        containerId, hand, snapshot, entries),
                Component.translatable("screen.create_aerofreight.modifier_ticket.title")),
                buffer -> write(buffer, hand, snapshot, entries));
        return true;
    }

    private static void write(RegistryFriendlyByteBuf buffer, InteractionHand hand,
                              ModifierOrderSnapshot snapshot, List<Entry> entries) {
        buffer.writeVarInt(hand.ordinal());
        writeSelectedIds(buffer, snapshot.selectedIds());
        writeAttributes(buffer, snapshot.attributes());
        buffer.writeVarInt(entries.size());
        for (Entry entry : entries) entry.write(buffer);
    }

    private static InteractionHand readHand(RegistryFriendlyByteBuf buffer) {
        return buffer.readVarInt() == InteractionHand.OFF_HAND.ordinal()
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    private static void writeSelectedIds(RegistryFriendlyByteBuf buffer, List<String> selectedIds) {
        buffer.writeVarInt(selectedIds.size());
        for (String id : selectedIds) buffer.writeUtf(id, 128);
    }

    private static List<String> readSelectedIds(RegistryFriendlyByteBuf buffer) {
        int count = readCount(buffer);
        List<String> selectedIds = new ArrayList<>(count);
        for (int index = 0; index < count; index++) selectedIds.add(buffer.readUtf(128));
        return List.copyOf(selectedIds);
    }

    private static void writeAttributes(RegistryFriendlyByteBuf buffer,
                                        ModifierOrderSnapshot.Attributes attributes) {
        buffer.writeVarInt(attributes.width());
        buffer.writeVarInt(attributes.height());
        buffer.writeVarInt(attributes.length());
        buffer.writeUtf(attributes.friction(), 256);
        buffer.writeUtf(attributes.mass(), 256);
        buffer.writeUtf(attributes.elasticity(), 256);
        buffer.writeUtf(attributes.strength(), 256);
        buffer.writeUtf(attributes.orderType(), 256);
        buffer.writeDouble(attributes.deadlineMultiplier());
        buffer.writeUtf(attributes.rewardPool(), 256);
        buffer.writeVarInt(attributes.score());
        buffer.writeVarInt(attributes.rewardScalePercent());
        buffer.writeUtf(attributes.templateName(), 256);
    }

    private static ModifierOrderSnapshot.Attributes readAttributes(RegistryFriendlyByteBuf buffer) {
        return new ModifierOrderSnapshot.Attributes(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readUtf(256), buffer.readUtf(256), buffer.readUtf(256), buffer.readUtf(256),
                buffer.readUtf(256), buffer.readDouble(), buffer.readUtf(256), buffer.readVarInt(),
                buffer.readVarInt(), buffer.readUtf(256));
    }

    private static List<Entry> readEntries(RegistryFriendlyByteBuf buffer) {
        int count = readCount(buffer);
        List<Entry> entries = new ArrayList<>(count);
        for (int index = 0; index < count; index++) entries.add(Entry.read(buffer));
        return entries;
    }

    private static int readCount(RegistryFriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > buffer.readableBytes()) {
            throw new io.netty.handler.codec.DecoderException("Invalid modifier ticket list size: " + count);
        }
        return count;
    }

    public List<String> selectedIds() { return selectedIds; }
    public ModifierOrderSnapshot.Attributes attributes() { return attributes; }
    public List<Entry> entries() { return entries; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer)) return false;
        ItemStack stack = serverPlayer.getItemInHand(hand);
        if (!stack.is(GeneratedMod.MODIFIER_ORDER_TICKET.get())) return false;
        ModifierOrderSnapshot current = ModifierOrderTicketItem.snapshot(stack);
        if (current.confirmed()) return false;
        if (id == CONFIRM_BUTTON) {
            ModifierOrderSnapshot confirmed = current.confirm();
            if (!confirmed.confirmed()) return false;
            ModifierOrderTicketItem.setSnapshot(stack, confirmed);
            serverPlayer.displayClientMessage(Component.translatable(
                    "message.create_aerofreight.modifier_ticket_bound"), false);
            serverPlayer.closeContainer();
            return true;
        }
        int index = id - TOGGLE_BUTTON_BASE;
        if (index < 0 || index >= entries.size()) return false;
        String selectedId = entries.get(index).id();
        ModifierOrderSnapshot updated = current.toggle(selectedId);
        if (updated == current) {
            serverPlayer.displayClientMessage(Component.translatable(
                    "message.create_aerofreight.modifier_ticket_incompatible")
                    .withStyle(ChatFormatting.RED), false);
            return false;
        }
        ModifierOrderTicketItem.setSnapshot(stack, updated);
        return open(serverPlayer, hand);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) {
        if (!(player instanceof ServerPlayer)) return true;
        ItemStack stack = player.getItemInHand(hand);
        return stack.is(GeneratedMod.MODIFIER_ORDER_TICKET.get())
                && !ModifierOrderTicketItem.snapshot(stack).confirmed();
    }

    public record Entry(String id, ModifierCategory category, String nameKey, String effectKey, int score,
                        boolean toggleable, @Nullable ResourceLocation exclusiveGroup) {
        private static Entry of(ModifierDefinition definition, boolean toggleable) {
            return new Entry(definition.id(), definition.category(), definition.nameKey(),
                    definition.effectKey(), definition.score(), toggleable, definition.exclusiveGroup());
        }

        private void write(RegistryFriendlyByteBuf buffer) {
            buffer.writeUtf(id, 128);
            buffer.writeEnum(category);
            buffer.writeUtf(nameKey, 256);
            buffer.writeUtf(effectKey, 256);
            buffer.writeVarInt(score);
            buffer.writeBoolean(toggleable);
            buffer.writeNullable(exclusiveGroup, (output, group) -> output.writeResourceLocation(group));
        }

        private static Entry read(RegistryFriendlyByteBuf buffer) {
            return new Entry(buffer.readUtf(128), buffer.readEnum(ModifierCategory.class), buffer.readUtf(256),
                    buffer.readUtf(256), buffer.readVarInt(), buffer.readBoolean(),
                    buffer.readNullable(net.minecraft.network.FriendlyByteBuf::readResourceLocation));
        }
    }
}

