// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import cn.blockforge.generated.createareofreight.api.event.AnimalOrderRequirement;
import cn.blockforge.generated.createareofreight.application.order.RouteOrderPath;
import cn.blockforge.generated.createareofreight.infrastructure.network.OrderNetworkProtocol;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.OrderProvenanceCodec;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.ResourceIdReader;
import cn.blockforge.generated.createareofreight.application.order.OrderEconomyQuote;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import cn.blockforge.generated.createareofreight.item.FreightCompassItem;
import cn.blockforge.generated.createareofreight.modifier.ModifierOrderSnapshot;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** 玩家已经接取的订单及其对应货柜状态。 */
public final class ActiveFreightOrder {
    private final String id;
    private final String cargoType;
    private final String rewardPool;
    private final String orderTemplateId;
    private final OrderTemplateSource orderTemplateSource;
    private final boolean express;
    private final int distanceBlocks;
    private final int weight;
    private final int width;
    private final int height;
    private final int length;
    private final int payout;
    private final long timeLimitTicks;
    private final int rewardScalePercent;
    private final long rewardSeed;
    private final long acceptedAt;
    private final long deadline;
    private final BlockPos sourceStation;
    private final BlockPos destination;
    private final String destinationName;
    private final BlockPos cargoOrigin;
    private final String cargoSublevelUuid;
    private ResourceLocation orderDimension;
    private ItemStack compass;
    private AnimalOrderRequirement animalRequirement;
    private RouteOrderPath routePath;
    private String modifierData = "";
    private OrderEconomyQuote economy = OrderEconomyQuote.NONE;
    private UUID economySettlementId;
    private OrderRewardOptions rewardOptions = OrderRewardOptions.ALL;
    /** 客户端界面使用的服务端奖励物品快照。 */
    private List<ItemStack> rewardPreview = List.of();
    private int rewardPreviewTotal;
    /** 词条订单在服务端解析得到的显示类型。 */
    private String displayOrderType = "";
    /** 仅在本次交货移除货物前计算，不写入存档。 */
    private double deliveryIntegrity = 1.0D;

    private ActiveFreightOrder(String id, String cargoType, String rewardPool, boolean express, int distanceBlocks, int weight,
                               int width, int height, int length, int payout, long timeLimitTicks,
                               int rewardScalePercent, long rewardSeed, long acceptedAt,
                               long deadline, BlockPos sourceStation, BlockPos destination, String destinationName,
                               BlockPos cargoOrigin, String cargoSublevelUuid, ItemStack compass,
                               String orderTemplateId, OrderTemplateSource orderTemplateSource) {
        this.id = id;
        this.cargoType = cargoType;
        this.rewardPool = rewardPool == null || rewardPool.isBlank() ? cargoType : rewardPool;
        this.orderTemplateId = orderTemplateId == null ? "" : orderTemplateId;
        this.orderTemplateSource = orderTemplateSource == null
                ? OrderTemplateSource.UNKNOWN : orderTemplateSource;
        this.express = express;
        this.distanceBlocks = Math.max(1, distanceBlocks);
        this.weight = weight;
        this.width = width;
        this.height = height;
        this.length = length;
        this.payout = payout;
        this.timeLimitTicks = timeLimitTicks;
        this.rewardScalePercent = Math.max(1, rewardScalePercent);
        this.rewardSeed = rewardSeed;
        this.acceptedAt = acceptedAt;
        this.deadline = deadline;
        this.sourceStation = sourceStation.immutable();
        this.destination = destination.immutable();
        this.destinationName = destinationName == null || destinationName.isBlank() ? "野外配送站" : destinationName;
        this.cargoOrigin = cargoOrigin.immutable();
        this.cargoSublevelUuid = cargoSublevelUuid;
        // 旧存档中的原版指南针只保留供玩家取回；新绑定仅接受独立货运指南针。
        this.compass = FreightCompassItem.isFreightCompass(compass) || compass.is(Items.COMPASS)
                ? compass.copyWithCount(1) : ItemStack.EMPTY;
    }

    public static ActiveFreightOrder accept(StationWorldData.FreightOrder order, BlockPos sourceStation,
                                            BlockPos cargoOrigin, String cargoSublevelUuid, long acceptedAt) {
        long deadline = order.express() ? acceptedAt + order.timeLimitTicks() : 0L;
        ActiveFreightOrder active = new ActiveFreightOrder(order.id(), order.cargoType(), order.rewardPool(), order.express(), order.distanceBlocks(),
                order.weight(), order.width(), order.height(), order.length(), order.payout(), order.timeLimitTicks(),
                order.rewardScalePercent(), order.rewardSeed(), acceptedAt, deadline, sourceStation, order.destination(),
                order.destinationName(), cargoOrigin, cargoSublevelUuid, ItemStack.EMPTY,
                order.orderTemplateId(), order.orderTemplateSource());
        active.modifierData = order.modifierData();
        active.animalRequirement = order.animalRequirement();
        active.routePath = order.routePath();
        active.rewardOptions = order.rewardOptions();
        active.economy = order.economy();
        if (active.economy.present()) active.economySettlementId = UUID.randomUUID();
        return active;
    }

    /** New orders record the world containing both stations and the generated cargo. */
    public static ActiveFreightOrder accept(StationWorldData.FreightOrder order, BlockPos sourceStation,
                                            BlockPos cargoOrigin, String cargoSublevelUuid, long acceptedAt,
                                            ServerLevel level) {
        ActiveFreightOrder active = accept(order, sourceStation, cargoOrigin, cargoSublevelUuid, acceptedAt);
        active.orderDimension = level.dimension().location();
        return active;
    }

    public ResourceLocation orderDimension() { return orderDimension; }

    /** Unresolved legacy orders are checked once per period, without being abandoned forever. */
    public ResourceLocation maintenanceDimension(ResourceLocation ownerDimension) {
        return orderDimension == null ? ownerDimension : orderDimension;
    }

    public boolean isInDimension(Level level) {
        // Unknown legacy dimensions remain deliverable after the existing cargo UUID/physical checks.
        return orderDimension == null || orderDimension.equals(level.dimension().location());
    }

    /** Never infer a legacy order's world from the player's current dimension or coordinates alone. */
    private void resolveLegacyDimension(ServerLevel level) {
        if (orderDimension != null || animalOrder() || level == null) return;
        CargoIndexService.CargoLocation location = CargoIndexService.locate(level.getServer(), cargoSublevelUuid);
        if (location != null) orderDimension = location.dimension();
    }

    /** 将 r21 的单订单字段迁移到新的订单列表。 */
    public static ActiveFreightOrder fromLegacy(CompoundTag data) {
        cn.blockforge.generated.createareofreight.infrastructure.persistence.FreightDataVersions
                .requireSupportedOrder(data, "Legacy player order");
        boolean express = data.getLong("TimeLimitTicks") > 0L;
        long deadline = data.getLong("Deadline");
        long timeLimitTicks = data.getLong("TimeLimitTicks");
        long acceptedAt = data.contains("AcceptedAt", Tag.TAG_LONG)
                ? data.getLong("AcceptedAt") : Math.max(0L, deadline - timeLimitTicks);
        return new ActiveFreightOrder(data.getString("OrderId"), data.getString("CargoType"), data.getString("CargoType"), express,
                Math.max(1, (int) Math.ceil(Math.max(1L, timeLimitTicks) / 2400.0) * 16),
                data.getInt("Weight"), data.getInt("Width"), data.getInt("Height"), data.getInt("Length"),
                data.getInt("Payout"), timeLimitTicks, data.contains("RewardScalePercent", Tag.TAG_INT)
                        ? data.getInt("RewardScalePercent") : 100,
                data.contains("RewardSeed", Tag.TAG_LONG) ? data.getLong("RewardSeed") : data.getString("OrderId").hashCode(),
                acceptedAt, deadline,
                new BlockPos(data.getInt("SourceX"), data.getInt("SourceY"), data.getInt("SourceZ")),
                new BlockPos(data.getInt("DestinationX"), data.getInt("DestinationY"), data.getInt("DestinationZ")),
                data.contains("DestinationName", Tag.TAG_STRING) ? data.getString("DestinationName") : "野外配送站",
                new BlockPos(data.getInt("CargoX"), data.getInt("CargoY"), data.getInt("CargoZ")),
                data.getString("CargoSubLevelUuid"), ItemStack.EMPTY, "", OrderTemplateSource.UNKNOWN);
    }

    public String id() { return id; }
    public String cargoType() { return cargoType; }
    public String rewardPool() { return rewardPool; }
    public String orderTemplateId() { return orderTemplateId; }
    public OrderTemplateSource orderTemplateSource() { return orderTemplateSource; }
    public boolean express() { return express; }
    public String orderType() {
        if (!displayOrderType.isBlank()) return displayOrderType;
        return modifierData.isBlank() ? (express ? "快递" : "普通")
                : ModifierOrderSnapshot.decode(modifierData).attributes().displayOrderType();
    }
    public AnimalOrderRequirement animalRequirement() { return animalRequirement; }
    public RouteOrderPath routePath() { return routePath; }
    public boolean animalOrder() { return orderTemplateSource == OrderTemplateSource.ANIMAL; }
    public OrderEconomyQuote economy() { return economy; }
    public UUID economySettlementId() { return economySettlementId; }
    public OrderRewardOptions rewardOptions() { return rewardOptions; }
    public List<ItemStack> rewardPreview() { return rewardPreview; }
    public int rewardPreviewTotal() { return Math.max(rewardPreviewTotal, rewardPreview.size()); }
    public int distanceBlocks() { return distanceBlocks; }
    /** 兼容旧调用名；返回实际水平货运距离（方块）。 */
    @Deprecated
    public int distanceChunks() { return distanceBlocks; }
    public int weight() { return weight; }
    public int width() { return width; }
    public int height() { return height; }
    public int length() { return length; }
    public int payout() { return payout; }
    public int rewardScalePercent() { return rewardScalePercent; }
    public long rewardSeed() { return rewardSeed; }
    public long timeLimitTicks() { return timeLimitTicks; }
    public long acceptedAt() { return acceptedAt; }
    public long deadline() { return deadline; }
    public BlockPos sourceStation() { return sourceStation; }
    public BlockPos destination() { return destination; }
    public String destinationName() { return destinationName; }
    public BlockPos cargoOrigin() { return cargoOrigin; }
    public String cargoSublevelUuid() { return cargoSublevelUuid; }
    public String modifierData() { return modifierData; }
    public boolean modifierOrder() { return !modifierData.isBlank(); }
    public double deliveryIntegrity() { return deliveryIntegrity; }
    public void setDeliveryIntegrity(double value) {
        deliveryIntegrity = Math.max(0.0D, Math.min(1.0D, value));
    }
    public ItemStack compass() { return compass; }
    public void setCompass(ItemStack stack) {
        compass = FreightCompassItem.isFreightCompass(stack) || stack.is(Items.COMPASS)
                ? stack.copyWithCount(1) : ItemStack.EMPTY;
    }
    /** 返回承接后距离送达时限的剩余 tick；普通订单返回 0。 */
    public long remainingTicks(long gameTime) {
        return express && deadline > 0L ? Math.max(0L, deadline - gameTime) : 0L;
    }

    public boolean isLate(long gameTime) { return express && deadline > 0L && gameTime > deadline; }

    public void write(RegistryFriendlyByteBuf buffer) {
        OrderNetworkProtocol.writeHeader(buffer);
        buffer.writeUtf(id, 32);
        buffer.writeUtf(cargoType, 32);
        buffer.writeUtf(rewardPool, 128);
        buffer.writeBoolean(express);
        buffer.writeVarInt(distanceBlocks);
        buffer.writeVarInt(weight);
        buffer.writeVarInt(width);
        buffer.writeVarInt(height);
        buffer.writeVarInt(length);
        buffer.writeVarInt(payout);
        buffer.writeVarLong(timeLimitTicks);
        buffer.writeVarInt(rewardScalePercent);
        buffer.writeVarLong(rewardSeed);
        buffer.writeVarLong(acceptedAt);
        buffer.writeVarLong(deadline);
        buffer.writeBlockPos(sourceStation);
        buffer.writeBlockPos(destination);
        buffer.writeUtf(destinationName, 32);
        buffer.writeBlockPos(cargoOrigin);
        buffer.writeUtf(cargoSublevelUuid, 40);
        buffer.writeUtf(orderDimension == null ? "" : orderDimension.toString(), 256);
        buffer.writeUtf(modifierData, ModifierOrderSnapshot.MAX_ENCODED_LENGTH);
        buffer.writeUtf(orderTemplateId, 128);
        buffer.writeUtf(orderTemplateSource.serializedName(), 16);
        buffer.writeUtf(orderType(), 32);
        if (animalOrder()) AnimalOrderRequirement.writeOptional(buffer, animalRequirement);
        if (orderTemplateSource == OrderTemplateSource.STATION_ROUTE) RouteOrderPath.write(buffer, routePath);
        OrderRewardSnapshot.write(buffer, OrderRewardSnapshot.calculate(rewardPool, weight,
                width, height, length, rewardScalePercent, rewardSeed, modifierData,
                rewardOptions, buffer.registryAccess(), animalRequirement));
        economy.write(buffer);
    }

    public static ActiveFreightOrder read(RegistryFriendlyByteBuf buffer) {
        OrderNetworkProtocol.readHeader(buffer);
        String id = buffer.readUtf(32);
        String cargoType = buffer.readUtf(32);
        String rewardPool = buffer.readUtf(128);
        boolean express = buffer.readBoolean();
        int distanceBlocks = buffer.readVarInt();
        int weight = buffer.readVarInt();
        int width = buffer.readVarInt();
        int height = buffer.readVarInt();
        int length = buffer.readVarInt();
        int payout = buffer.readVarInt();
        long timeLimitTicks = buffer.readVarLong();
        int rewardScalePercent = buffer.readVarInt();
        long rewardSeed = buffer.readVarLong();
        long acceptedAt = buffer.readVarLong();
        long deadline = buffer.readVarLong();
        BlockPos sourceStation = buffer.readBlockPos();
        BlockPos destination = buffer.readBlockPos();
        String destinationName = buffer.readUtf(32);
        BlockPos cargoOrigin = buffer.readBlockPos();
        String cargoSublevelUuid = buffer.readUtf(40);
        ResourceLocation orderDimension = ResourceIdReader.parse(buffer.readUtf(256));
        String modifierData = buffer.readUtf(ModifierOrderSnapshot.MAX_ENCODED_LENGTH);
        String orderTemplateId = buffer.readUtf(128);
        OrderTemplateSource orderTemplateSource = OrderTemplateSource.fromSerializedName(buffer.readUtf(16));
        String displayOrderType = buffer.readUtf(32);
        AnimalOrderRequirement animal = orderTemplateSource == OrderTemplateSource.ANIMAL
                ? AnimalOrderRequirement.readOptional(buffer) : null;
        RouteOrderPath route = orderTemplateSource == OrderTemplateSource.STATION_ROUTE ? RouteOrderPath.read(buffer) : null;
        OrderRewardSnapshot.Summary summary = OrderRewardSnapshot.readSummary(buffer);
        ActiveFreightOrder order = new ActiveFreightOrder(id, cargoType, rewardPool, express, distanceBlocks,
                weight, width, height, length, payout, timeLimitTicks, rewardScalePercent, rewardSeed,
                acceptedAt, deadline, sourceStation, destination, destinationName, cargoOrigin,
                cargoSublevelUuid, ItemStack.EMPTY, orderTemplateId, orderTemplateSource);
        order.modifierData = modifierData;
        order.displayOrderType = displayOrderType;
        order.animalRequirement = animal;
        order.routePath = route;
        order.orderDimension = orderDimension;
        order.rewardPreview = summary.stacks();
        order.rewardPreviewTotal = summary.total();
        order.economy = OrderEconomyQuote.read(buffer);
        return order;
    }

    public CompoundTag save(ServerLevel level) {
        CompoundTag tag = new CompoundTag();
        rewardOptions.save(tag);
        economy.save(tag);
        if (economySettlementId != null) tag.putUUID("EconomySettlementId", economySettlementId);
        if (animalOrder() && animalRequirement != null) animalRequirement.save(tag);
        tag.putString("Id", id);
        tag.putString("CargoType", cargoType);
        tag.putString("RewardPool", rewardPool);
        tag.putBoolean("Express", express);
        tag.putInt("DistanceBlocks", distanceBlocks);
        tag.putInt("Weight", weight);
        tag.putInt("Width", width);
        tag.putInt("Height", height);
        tag.putInt("Length", length);
        tag.putInt("Payout", payout);
        tag.putLong("TimeLimitTicks", timeLimitTicks);
        tag.putInt("RewardScalePercent", rewardScalePercent);
        tag.putLong("RewardSeed", rewardSeed);
        tag.putLong("AcceptedAt", acceptedAt);
        tag.putLong("Deadline", deadline);
        tag.putInt("SourceX", sourceStation.getX());
        tag.putInt("SourceY", sourceStation.getY());
        tag.putInt("SourceZ", sourceStation.getZ());
        tag.putInt("DestinationX", destination.getX());
        tag.putInt("DestinationY", destination.getY());
        tag.putInt("DestinationZ", destination.getZ());
        tag.putString("DestinationName", destinationName);
        tag.putInt("CargoX", cargoOrigin.getX());
        tag.putInt("CargoY", cargoOrigin.getY());
        tag.putInt("CargoZ", cargoOrigin.getZ());
        tag.putString("CargoSubLevelUuid", cargoSublevelUuid);
        if (orderDimension != null) tag.putString("OrderDimension", orderDimension.toString());
        if (!modifierData.isBlank()) tag.putString("ModifierData", modifierData);
        if (routePath != null) routePath.save(tag);
        OrderProvenanceCodec.write(tag, orderTemplateId, orderTemplateSource);
        if (!compass.isEmpty()) {
            tag.put("Compass", compass.save(level.registryAccess()));
        }
        return tag;
    }

    public static ActiveFreightOrder load(CompoundTag tag, ServerLevel level) {
        boolean express = tag.getBoolean("Express");
        long timeLimitTicks = tag.getLong("TimeLimitTicks");
        int distanceBlocks = tag.contains("DistanceBlocks", Tag.TAG_INT)
                ? tag.getInt("DistanceBlocks")
                : tag.contains("DistanceChunks", Tag.TAG_INT) ? Math.max(1, tag.getInt("DistanceChunks") * 16)
                : Math.max(1, (int) Math.ceil(Math.max(1L, timeLimitTicks) / 60.0));
        ItemStack compass = tag.contains("Compass", Tag.TAG_COMPOUND)
                ? ItemStack.parseOptional(level.registryAccess(), tag.getCompound("Compass")) : ItemStack.EMPTY;
        OrderProvenanceCodec.Provenance provenance = OrderProvenanceCodec.read(
                tag, tag.getString("ModifierData"));
        ActiveFreightOrder order = new ActiveFreightOrder(tag.getString("Id"), tag.getString("CargoType"),
                tag.contains("RewardPool", Tag.TAG_STRING) ? tag.getString("RewardPool") : tag.getString("CargoType"),
                express, distanceBlocks,
                tag.getInt("Weight"), tag.getInt("Width"), tag.getInt("Height"), tag.getInt("Length"),
                tag.getInt("Payout"), timeLimitTicks, tag.contains("RewardScalePercent", Tag.TAG_INT)
                        ? tag.getInt("RewardScalePercent") : 100,
                tag.contains("RewardSeed", Tag.TAG_LONG) ? tag.getLong("RewardSeed") : tag.getString("Id").hashCode(),
                tag.getLong("AcceptedAt"), tag.getLong("Deadline"),
                new BlockPos(tag.getInt("SourceX"), tag.getInt("SourceY"), tag.getInt("SourceZ")),
                new BlockPos(tag.getInt("DestinationX"), tag.getInt("DestinationY"), tag.getInt("DestinationZ")),
                tag.contains("DestinationName", Tag.TAG_STRING) ? tag.getString("DestinationName") : "野外配送站",
                new BlockPos(tag.getInt("CargoX"), tag.getInt("CargoY"), tag.getInt("CargoZ")),
                tag.getString("CargoSubLevelUuid"), compass, provenance.templateId(), provenance.source());
        order.modifierData = tag.getString("ModifierData");
        order.routePath = RouteOrderPath.load(tag);
        if (order.animalOrder()) order.animalRequirement = AnimalOrderRequirement.load(tag);
        order.rewardOptions = OrderRewardOptions.load(tag);
        order.economy = OrderEconomyQuote.load(tag);
        if (tag.hasUUID("EconomySettlementId")) order.economySettlementId = tag.getUUID("EconomySettlementId");
        order.orderDimension = ResourceIdReader.parse(tag.getString("OrderDimension"));
        order.resolveLegacyDimension(level);
        return order;
    }
}
