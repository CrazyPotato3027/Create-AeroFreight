// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.admin;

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

/** 管理员订单与奖励配置编辑器菜单；配置发布仍由服务端载荷处理。 */
public final class AdminOrderEditorMenu extends AbstractContainerMenu {
    private final AdminOrderEditorService.Snapshot snapshot;
    private long lastPresetRequestTick = Long.MIN_VALUE;
    public void checkPresetRequestRate(long tick) {
        if (lastPresetRequestTick != Long.MIN_VALUE && tick - lastPresetRequestTick < 4)
            throw new IllegalArgumentException("操作过于频繁，请稍后重试");
        lastPresetRequestTick = tick;
    }

    public AdminOrderEditorMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, readSnapshot(buffer));
    }

    private AdminOrderEditorMenu(int containerId, AdminOrderEditorService.Snapshot snapshot) {
        super(GeneratedMod.ADMIN_ORDER_EDITOR_MENU.get(), containerId);
        this.snapshot = snapshot;
    }

    public static boolean open(ServerPlayer player) {
        if (!player.hasPermissions(2)) return false;
        AdminOrderEditorService.Snapshot snapshot = AdminOrderEditorService.snapshot();
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, menuPlayer) -> new AdminOrderEditorMenu(containerId, snapshot),
                Component.translatable("screen.create_aerofreight.admin_editor.title")),
                buffer -> writeSnapshot(buffer, snapshot));
        return true;
    }

    public AdminOrderEditorService.Snapshot snapshot() {
        return snapshot;
    }

    private static void writeSnapshot(RegistryFriendlyByteBuf buffer, AdminOrderEditorService.Snapshot snapshot) {
        writeList(buffer, snapshot.normalOrders());
        writeList(buffer, snapshot.specialOrders());
        writeList(buffer, snapshot.generalRewards());
        writeList(buffer, snapshot.specialRewards());
        writeList(buffer, snapshot.rewardPoolDefinitions());
        writeList(buffer, snapshot.sizeOptions());
        writeList(buffer, snapshot.orderTypeOptions());
        writeList(buffer, snapshot.rewardPoolOptions());
        buffer.writeVarInt(snapshot.normalMinDistance());
        buffer.writeVarInt(snapshot.normalMaxDistance());
        buffer.writeVarInt(snapshot.repeatDestinationChancePercent());
        buffer.writeVarLong(snapshot.maxAcceptedOrderLifetimeMinutes());
        buffer.writeVarInt(snapshot.normalTicketCost());
        buffer.writeVarInt(snapshot.specialTicketCost());
        buffer.writeVarInt(snapshot.packingTargetScore());
        writeList(buffer, snapshot.packingInputs());
        writeList(buffer, snapshot.wildStationStructures());
        writeList(buffer, snapshot.wildStationFiles());
        writeList(buffer, snapshot.cargoFiles());
        writeList(buffer, snapshot.cargoFileDetails());
        buffer.writeVarInt(snapshot.maxPlayerDispatchStations());
        buffer.writeVarInt(snapshot.maxActiveOrders());
        buffer.writeVarInt(snapshot.announcementMaxLength());
        writeList(buffer, snapshot.announcementForbiddenWords());
        writeList(buffer, snapshot.modifierRewardPools());
        writeList(buffer, snapshot.rewardPoolFiles());
        writeList(buffer, snapshot.rewardPresetIds());
        buffer.writeVarInt(snapshot.longHaulMinDistance());
        buffer.writeVarInt(snapshot.longHaulMaxDistance());
        buffer.writeVarInt(snapshot.dedicatedLineMinDistance());
        buffer.writeVarInt(snapshot.dedicatedLineMaxDistance());
        buffer.writeVarInt(snapshot.maxCollisionBreaksPerTick());
        buffer.writeDouble(snapshot.minIntegrityRewardMultiplier());
        writeList(buffer, snapshot.introductionTemplates());
        writeList(buffer, snapshot.introductionVariants());
        writeList(buffer, snapshot.introductionVariables());
        writeList(buffer, snapshot.introductionCommissioners());
        writeList(buffer, snapshot.introductionFactions());
        writeList(buffer, snapshot.rewardPoolWeights());
        writeList(buffer, snapshot.animalSpecies());
        writeList(buffer, snapshot.animalOrders());
        writeList(buffer, snapshot.cargoPlacement());
        writeList(buffer, snapshot.routeOrders());
        buffer.writeNbt(snapshot.routeSettings().save());
    }

    private static AdminOrderEditorService.Snapshot readSnapshot(RegistryFriendlyByteBuf buffer) {
        List<String> normal = readList(buffer);
        List<String> special = readList(buffer);
        List<String> generalRewards = readList(buffer);
        List<String> specialRewards = readList(buffer);
        List<String> rewardPoolDefinitions = readList(buffer);
        List<String> sizes = readList(buffer);
        List<String> orderTypes = readList(buffer);
        List<String> rewardPools = readList(buffer);
        int normalMinDistance = buffer.readVarInt();
        int normalMaxDistance = buffer.readVarInt();
        int repeatDestinationChance = buffer.readVarInt();
        long maxOrderLifetime = buffer.readVarLong();
        int normalTicketCost = buffer.readVarInt();
        int specialTicketCost = buffer.readVarInt();
        int packingTargetScore = buffer.readVarInt();
        List<String> packingInputs = readList(buffer);
        List<String> wildStationStructures = readList(buffer);
        List<String> wildStationFiles = readList(buffer);
        List<String> cargoFiles = readList(buffer);
        List<String> cargoFileDetails = readList(buffer);
        int maxPlayerStations = buffer.readVarInt();
        int maxActiveOrders = buffer.readVarInt();
        int announcementMaxLength = buffer.readVarInt();
        List<String> announcementForbiddenWords = readList(buffer);
        List<String> modifierRewardPools = readList(buffer);
        List<String> rewardPoolFiles = readList(buffer);
        List<String> rewardPresetIds = readList(buffer);
        int longHaulMinDistance = buffer.readVarInt();
        int longHaulMaxDistance = buffer.readVarInt();
        int dedicatedLineMinDistance = buffer.readVarInt();
        int dedicatedLineMaxDistance = buffer.readVarInt();
        int maxCollisionBreaks = buffer.readVarInt();
        double minIntegrityMultiplier = buffer.readDouble();
        List<String> introductionTemplates = readList(buffer);
        List<String> introductionVariants = readList(buffer);
        List<String> introductionVariables = readList(buffer);
        List<String> introductionCommissioners = readList(buffer);
        List<String> introductionFactions = readList(buffer);
        List<String> rewardPoolWeights = readList(buffer);
        return new AdminOrderEditorService.Snapshot(normal, special, generalRewards, specialRewards,
                rewardPoolDefinitions,
                sizes, orderTypes, rewardPools, normalMinDistance, normalMaxDistance,
                repeatDestinationChance, maxOrderLifetime, normalTicketCost, specialTicketCost,
                packingTargetScore, packingInputs, wildStationStructures, wildStationFiles, cargoFiles,
                cargoFileDetails,
                maxPlayerStations, maxActiveOrders, announcementMaxLength, announcementForbiddenWords,
                modifierRewardPools, rewardPoolFiles, rewardPresetIds,
                longHaulMinDistance, longHaulMaxDistance, dedicatedLineMinDistance,
                dedicatedLineMaxDistance, maxCollisionBreaks, minIntegrityMultiplier,
                introductionTemplates, introductionVariants, introductionVariables,
                introductionCommissioners, introductionFactions, rewardPoolWeights, readList(buffer), readList(buffer),
                readList(buffer), readList(buffer), AdminOrderEditorService.RouteSettings.read(buffer.readNbt()));
    }

    private static void writeList(RegistryFriendlyByteBuf buffer, List<String> entries) {
        buffer.writeVarInt(entries.size());
        for (String entry : entries) buffer.writeUtf(entry, AdminOrderEditorService.MAX_ENTRY_LENGTH);
    }

    private static List<String> readList(RegistryFriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > buffer.readableBytes()) {
            throw new io.netty.handler.codec.DecoderException("Invalid order editor list size: " + count);
        }
        List<String> entries = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            entries.add(buffer.readUtf(AdminOrderEditorService.MAX_ENTRY_LENGTH));
        }
        return List.copyOf(entries);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return !(player instanceof ServerPlayer serverPlayer) || serverPlayer.hasPermissions(2);
    }
}
