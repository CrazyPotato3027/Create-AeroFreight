// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.CargoIndexService;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 管理员货物索引的十条分页管理菜单。 */
public final class CargoListMenu extends AbstractContainerMenu {
    public static final int PAGE_SIZE = 10;
    public static final int PREVIOUS_PAGE_BUTTON = 0;
    public static final int NEXT_PAGE_BUTTON = 1;
    public static final int DELETE_ENTRY_BUTTON_BASE = 100;

    private final List<Entry> entries;
    private final int total;
    private final int page;
    private final int pageCount;
    private final UUID ownerFilter;
    private final String ownerName;

    public CargoListMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readBoolean() ? buffer.readUUID() : null, buffer.readUtf(32), readEntries(buffer));
    }

    private CargoListMenu(int containerId, int total, int page, int pageCount, UUID ownerFilter,
                          String ownerName, List<Entry> entries) {
        super(GeneratedMod.CARGO_LIST_MENU.get(), containerId);
        this.total = total;
        this.page = page;
        this.pageCount = pageCount;
        this.ownerFilter = ownerFilter;
        this.ownerName = ownerName;
        this.entries = List.copyOf(entries);
    }

    /** 返回 false 表示请求页码超出范围。 */
    public static boolean open(ServerPlayer player, int requestedPage, UUID ownerFilter, String ownerName) {
        List<CargoIndexService.CargoView> cargos = ownerFilter == null
                ? CargoIndexService.list(player.getServer())
                : CargoIndexService.list(player.getServer(), ownerFilter);
        int pageCount = Math.max(1, (cargos.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        if (requestedPage < 1 || requestedPage > pageCount) return false;
        int first = (requestedPage - 1) * PAGE_SIZE;
        int end = Math.min(cargos.size(), first + PAGE_SIZE);
        List<Entry> entries = new ArrayList<>(Math.max(0, end - first));
        for (int index = first; index < end; index++) {
            CargoIndexService.CargoView cargo = cargos.get(index);
            var record = cargo.record();
            String owner = record.owner() == null ? "-" : player.getServer().getProfileCache().get(record.owner())
                    .map(profile -> profile.getName() + " (" + record.owner() + ")")
                    .orElse(record.owner().toString());
            String unloadPosition = record.unloadPosition() == null ? ""
                    : record.unloadPosition().getX() + ", " + record.unloadPosition().getY() + ", "
                    + record.unloadPosition().getZ();
            entries.add(new Entry(index + 1, cargo.dimension().toString(), record.uuid().toString(),
                    record.orderId(), record.cargoType(), owner, record.acceptedAt(), unloadPosition,
                    cargo.state().translationKey()));
        }
        Snapshot snapshot = new Snapshot(cargos.size(), requestedPage, pageCount, ownerFilter,
                ownerName == null ? "" : ownerName, entries);
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, menuPlayer) -> new CargoListMenu(containerId, snapshot.total(),
                        snapshot.page(), snapshot.pageCount(), snapshot.ownerFilter(), snapshot.ownerName(),
                        snapshot.entries()),
                Component.translatable("screen.create_aerofreight.cargo_list.title")),
                buffer -> writeSnapshot(buffer, snapshot));
        return true;
    }

    private static void writeSnapshot(RegistryFriendlyByteBuf buffer, Snapshot snapshot) {
        buffer.writeVarInt(snapshot.total());
        buffer.writeVarInt(snapshot.page());
        buffer.writeVarInt(snapshot.pageCount());
        buffer.writeBoolean(snapshot.ownerFilter() != null);
        if (snapshot.ownerFilter() != null) buffer.writeUUID(snapshot.ownerFilter());
        buffer.writeUtf(snapshot.ownerName(), 32);
        buffer.writeVarInt(snapshot.entries().size());
        for (Entry entry : snapshot.entries()) entry.write(buffer);
    }

    private static List<Entry> readEntries(RegistryFriendlyByteBuf buffer) {
        int count = Math.min(PAGE_SIZE, buffer.readVarInt());
        List<Entry> result = new ArrayList<>(count);
        for (int index = 0; index < count; index++) result.add(Entry.read(buffer));
        return result;
    }

    public List<Entry> entries() { return entries; }
    public int total() { return total; }
    public int page() { return page; }
    public int pageCount() { return pageCount; }
    public String ownerName() { return ownerName; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || !serverPlayer.hasPermissions(2)) return false;
        int entryIndex = id - DELETE_ENTRY_BUTTON_BASE;
        if (entryIndex >= 0 && entryIndex < entries.size()) {
            Entry entry = entries.get(entryIndex);
            boolean deleted;
            try {
                deleted = CargoIndexService.deleteIndexEntry(serverPlayer.getServer(), UUID.fromString(entry.uuid()));
            } catch (IllegalArgumentException exception) {
                deleted = false;
            }
            String messageKey = deleted ? "screen.create_aerofreight.cargo_list.deleted"
                    : "screen.create_aerofreight.cargo_list.delete_failed";
            serverPlayer.displayClientMessage(Component.translatable(messageKey, entry.uuid()), false);
            if (!open(serverPlayer, page, ownerFilter, ownerName)) {
                open(serverPlayer, Math.max(1, page - 1), ownerFilter, ownerName);
            }
            return true;
        }
        int target = id == PREVIOUS_PAGE_BUTTON ? page - 1
                : id == NEXT_PAGE_BUTTON ? page + 1 : page;
        if (target == page || target < 1 || target > pageCount) return false;
        return open(serverPlayer, target, ownerFilter, ownerName);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return !(player instanceof ServerPlayer serverPlayer) || serverPlayer.hasPermissions(2);
    }

    private record Snapshot(int total, int page, int pageCount, UUID ownerFilter, String ownerName,
                            List<Entry> entries) {}

    public record Entry(int number, String dimension, String uuid, String orderId, String cargoType,
                        String owner, long acceptedAt, String unloadPosition, String statusKey) {
        private void write(RegistryFriendlyByteBuf buffer) {
            buffer.writeVarInt(number);
            buffer.writeUtf(dimension, 128);
            buffer.writeUtf(uuid, 40);
            buffer.writeUtf(orderId, 64);
            buffer.writeUtf(cargoType, 64);
            buffer.writeUtf(owner, 96);
            buffer.writeVarLong(Math.max(0L, acceptedAt));
            buffer.writeUtf(unloadPosition, 64);
            buffer.writeUtf(statusKey, 128);
        }

        private static Entry read(RegistryFriendlyByteBuf buffer) {
            return new Entry(buffer.readVarInt(), buffer.readUtf(128), buffer.readUtf(40),
                    buffer.readUtf(64), buffer.readUtf(64), buffer.readUtf(96), buffer.readVarLong(),
                    buffer.readUtf(64), buffer.readUtf(128));
        }
    }
}
