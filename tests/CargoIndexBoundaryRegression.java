// SPDX-License-Identifier: MPL-2.0

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 保护货物索引的删除边界、加载前隔离和管理员指令权限。 */
public final class CargoIndexBoundaryRegression {
    private CargoIndexBoundaryRegression() {
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String service = read(root, "src/main/java/cn/blockforge/generated/createareofreight/CargoIndexService.java");
        String assembly = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/CargoAssembly.java");
        String removal = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/DispatchStationBlock.java");
        String physicalCargo = read(root, "src/main/java/cn/blockforge/generated/createareofreight/application/cargo/PhysicalCargoService.java");
        String playerStation = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/PlayerDispatchStationBlock.java");
        String commands = read(root, "src/main/java/cn/blockforge/generated/createareofreight/infrastructure/neoforge/ServerEvents.java");
        String mixin = read(root, "src/main/java/cn/blockforge/generated/createareofreight/mixin/sable/SubLevelHoldingChunkMapMixin.java");
        String cargoDataMixin = read(root, "src/main/java/cn/blockforge/generated/createareofreight/mixin/sable/ServerSubLevelCargoDataMixin.java");
        String betterTpsMixin = read(root, "src/main/java/cn/blockforge/generated/createareofreight/mixin/sable/BetterTpsHoldingPromoterMixin.java");
        String mixinConfig = read(root, "src/main/resources/create_aerofreight.mixins.json");
        String index = read(root, "src/main/java/cn/blockforge/generated/createareofreight/CargoIndexSavedData.java");
        String manifest = read(root, "src/main/java/cn/blockforge/generated/createareofreight/item/FreightManifestMenu.java");
        String lifecycle = read(root, "src/main/java/cn/blockforge/generated/createareofreight/infrastructure/neoforge/FreightLifecycleEvents.java");

        require(!service.contains("getAllSubLevels()"), "货物维护和清理不得遍历 Sable 物理子世界列表");
        require(service.contains("for (CargoIndexSavedData.CargoRecord record : index.records())"),
                "货物维护必须只遍历独立 UUID 索引");
        require(service.contains("index.isPendingDeletion(uuid) || index.isOrderReferenceInvalidated(uuid)"),
                "未加载结构和已删除货物的离线订单引用必须跨维度拦截");
        require(service.contains("public static void finishLoadedDeletion(ServerLevel level, UUID uuid")
                        && service.contains("index.invalidateOrderReference(record.uuid())"),
                "已删除物理货物必须立即退出活动索引，并用隐藏凭据延迟清理离线订单");
        String maintenance = method(service, "public static void tick(ServerLevel level)");
        require(maintenance.contains("index.pendingDeletionRecords()")
                        && !maintenance.contains("if (!record.pendingDeletion())")
                        && !maintenance.contains("index.remove"),
                "定时删除只能遍历待删除子索引，普通货物不得因 holding 区块退出内存而丢失索引");
        require(service.contains("record.unloadPosition() == null ? CargoRuntimeState.INDEXED")
                        && service.contains(": CargoRuntimeState.UNLOADED"),
                "已记录卸载位置的磁盘货物必须显示为未加载，不能误报仅索引可见");
        String uncertainCompletion = method(service,
                "public static void completeDeletion(MinecraftServer server, String rawUuid)");
        String confirmedCompletion = method(service,
                "public static void completeConfirmedDeletion(MinecraftServer server, String rawUuid)");
        require(uncertainCompletion.contains("index.unlinkOrderReference(uuid)")
                        && !uncertainCompletion.contains("removeIndexRecord")
                        && confirmedCompletion.contains("removeIndexRecord(level, index, uuid)")
                        && confirmedCompletion.contains("index.markDeletionTombstone(uuid)"),
                "未知磁盘状态只能解除订单关联，确认物理删除后必须结束活动索引并隔离残留 holding");
        String wildDelivery = method(removal,
                "public static boolean deliverActiveOrder(Player player, String orderId, BlockPos stationPos)");
        String playerDelivery = method(playerStation,
                "private static boolean submitOrderAtDestination(ServerPlayer requester, BlockPos stationPos, String orderId,");
        String platformDelivery = method(playerStation,
                "public static boolean submitAtPlatform(ServerLevel level, BlockPos platformPos, ServerPlayer submitter)");
        require(wildDelivery.indexOf("postCargoDeleted") < wildDelivery.indexOf("completeConfirmedDeletion")
                        && playerDelivery.indexOf("postCargoDeleted") < playerDelivery.indexOf("completeConfirmedDeletion")
                        && platformDelivery.indexOf("postCargoDeleted") < platformDelivery.indexOf("completeConfirmedDeletion"),
                "三条正常交货路径必须先发布删除事件，再结束索引并释放事件去重 UUID");
        String cancellation = method(removal,
                "public static boolean deleteActiveOrder(Player player, String orderId)");
        require(cancellation.indexOf("postCargoDeleted") < cancellation.indexOf("completeConfirmedDeletion")
                        && cancellation.contains("PlayerDeleteOutcome.LOADED_REMOVED")
                        && cancellation.contains("PlayerDeleteOutcome.UNLOADED_ERASED"),
                "玩家取消订单只能在明确删除活动或磁盘货物后完成索引收尾");
        require(assembly.contains("CargoIndexService.completeConfirmedDeletion(")
                        && service.contains("private static void finishStoredDeletion")
                        && count(service, "finishStoredDeletion(level, record") >= 3,
                "装配回滚和已擦除 holding 货物必须完成索引收尾，不能留下待删除记录");
        require(service.contains("private static void removeIndexRecord(ServerLevel level")
                        && service.contains("FreightLifecycleEvents.clearDeletionNotification(level.getServer(), uuid)")
                        && count(service, "index.remove(") == 1
                        && lifecycle.contains("public static void clearDeletionNotification(MinecraftServer server, UUID cargoId)"),
                "货物索引删除必须统一释放删除事件去重集合中的 UUID");
        String voidRemoval = method(service, "private static void finishObservedVoidRemovals");
        String indexEntryDeletion = method(service, "public static boolean deleteIndexEntry");
        require(voidRemoval.indexOf("postCargoDeleted") < voidRemoval.indexOf("removeIndexRecord")
                        && indexEntryDeletion.indexOf("postCargoDeleted") < indexEntryDeletion.indexOf("removeIndexRecord"),
                "删除事件必须先于索引收尾发布，防止 UUID 在清理后被重新加入去重集合");
        require(!removal.contains("cleanupExpiredTaggedCargo")
                        && removal.contains("CargoIndexService.cleanupExpiredCargo"),
                "超时货物清理必须使用 UUID 索引，禁止恢复 Sable 子世界扫描");
        require(assembly.contains("CargoIndexService.register(subLevel)"), "新组装货物必须立即登记索引");
        require(physicalCargo.contains("CargoIndexService.markForDeletion(level, cargo.getUniqueId())"),
                "正常删除必须先写待删除索引");
        require(mixin.contains("method = \"loadHoldingSubLevel\"")
                        && mixin.contains("shouldBlockHoldingLoad(level, holding)")
                        && mixin.contains("callback.cancel()"),
                "待删除货物必须在 Sable 完整加载前被拦截");
        require(cargoDataMixin.contains("method = \"setUserDataTag\", at = @At(\"TAIL\")")
                        && cargoDataMixin.contains("CargoIndexService.queueIndexRestore(")
                        && maintenance.contains("container.getSubLevel(uuid) instanceof ServerSubLevel cargo")
                        && maintenance.contains("restoreIndexAfterHoldingLoad(cargo)")
                        && service.contains("userData.getBoolean(CARGO_MARKER)"),
                "旧版本误删索引的磁盘货物重新加载后必须按货物标记自愈，且不得登记其它物理结构");
        require(betterTpsMixin.contains("@Pseudo")
                        && betterTpsMixin.contains("@ModifyVariable(method = \"promote(Ljava/util/Collection;)V\"")
                        && betterTpsMixin.contains("shouldBlockHoldingLoad(level, holding)")
                        && betterTpsMixin.contains("restoreQuarantined(holdingMap, holding)")
                        && mixin.contains("BetterTpsHoldingStorage.isActive(holdingMap)"),
                "事务引擎应在任何组成员解码之前单独拦截待删货物，并保留无法确认删除的数据");
        require(service.contains("new SubLevelObserver()")
                        && service.contains("onSubLevelRemoved(SubLevel subLevel, SubLevelRemovalReason reason)")
                        && service.contains("reason == SubLevelRemovalReason.UNLOADED")
                        && service.contains("recordUnloadPosition(cargo)")
                        && !mixinConfig.contains("SubLevelUnloadMixin"),
                "最后位置只能在 Sable 的 UNLOADED 移除边界记录一次");
        require(index.contains("UnloadPosition")
                        && index.contains("recordUnloadPosition(UUID uuid, BlockPos position)")
                        && index.contains("LastKnownPosition"),
                "货物索引必须单独持久化卸载位置，并兼容旧存档的最后位置键");
        require(index.contains("retainText(current == null ? \"\" : current.orderId(), orderId)")
                        && index.contains("current != null && current.owner() != null ? current.owner() : owner")
                        && index.contains("public void unlinkOrderReference(UUID uuid)")
                        && !index.contains("withoutOrderReference()"),
                "订单号、货物类型和绑定者只能由空值补全，解除订单时不得清空索引身份");
        require(assembly.contains("public static void tagOrderIdentity")
                        && removal.contains("CargoAssembly.tagOrderIdentity(cargo, order.id()")
                        && playerStation.contains("CargoAssembly.tagOrderIdentity(cargo, selected.id()"),
                "野外与玩家配送站接单必须一次写入完整货物身份，避免分步刷新留下空字段");
        require(commands.contains("cargo_info.unload_position")
                        && commands.contains("positionDisplay(record.unloadPosition())")
                        && commands.contains("valueOrDash(cargo.record().orderId())"),
                "管理员索引指令必须显示订单号和最近卸载位置");
        String observed = method(service, "public static void onSubLevelRemoving");
        require(service.contains("container.addObserver(CARGO_OBSERVER)")
                        && commands.contains("CargoIndexService.observeCargoRemovals(level)")
                        && observed.contains("reason != SubLevelRemovalReason.REMOVED || !cargo.isRemoved() || !marked")
                        && observed.contains("bounds.minY() < SableConfig.SUB_LEVEL_REMOVE_MIN.getAsDouble()")
                        && observed.contains("events.pendingVoidRemovals.add(uuid)")
                        && voidRemoval.contains("container.getSubLevel(uuid) != null")
                        && !voidRemoval.contains("container.removeSubLevel")
                        && !service.contains("removeCargoBelowVoid")
                        && !service.contains("VOID_DELETE_Y"),
                "Void loss must follow Sable's height limit and confirmed observer notifications without scanning active cargo");
        require(service.contains("VoidLostOrderReferences") || index.contains("VoidLostOrderReferences"),
                "离线玩家的虚空丢失原因必须持久保存到下次登录");
        require(removal.contains("message.create_aerofreight.cargo_fell_into_void")
                        && removal.contains("withStyle(ChatFormatting.RED)"),
                "掉入虚空后必须向接单玩家发送红色提示并移除订单");
        require(manifest.contains("currentCargoLocation")
                        && manifest.contains("message.create_aerofreight.cargo_last_location"),
                "货运清单定位按钮必须支持显示卸载前位置");
        require(commands.contains("private static LiteralArgumentBuilder<CommandSourceStack> adminCommand")
                        && commands.contains("source.hasPermission(ADMIN_PERMISSION_LEVEL)")
                        && count(commands, "dispatcher.register(adminCommand(") == 6
                        && !commands.contains("dispatcher.register(Commands.literal("),
                "全部根指令必须通过统一管理员入口注册，后续新增指令不得绕过权限边界");
        require(commands.contains("literal(\"list_cargos\")")
                        && commands.contains("literal(\"cargo_info\")")
                        && commands.contains("literal(\"clear_cargo\")")
                        && count(commands, "UuidArgument.uuid()") == 4,
                "索引列表、单货物查询和按 UUID 删除指令必须完整注册");
        require(count(commands, "literal(\"all\")") == 2
                        && count(commands, "EntityArgument.player()") == 2
                        && count(commands, "clearPlayerCargos(context.getSource()") == 2,
                "全量清理必须要求 all 参数，并提供按在线玩家名称清理分支");
        require(service.contains("public static List<CargoView> list(MinecraftServer server)")
                        && service.contains("public static List<CargoView> list(MinecraftServer server, UUID owner)")
                        && service.contains("public static CargoView find(MinecraftServer server, UUID uuid)")
                        && service.contains("public static CargoView findLookedAt(ServerPlayer player, double maximumDistance)")
                        && service.contains("public static ClearOneResult clearOne(MinecraftServer server, UUID uuid)")
                        && service.contains("public static ClearResult clearOwner(MinecraftServer server, UUID owner)")
                        && service.contains("owner.equals(record.owner())"),
                "管理指令必须通过货物索引服务查询和删除");
        require(count(commands, "literal(\"orphaned\")") == 2
                        && commands.contains("clearOrphanedCargos(context.getSource())")
                        && service.contains("public static ClearResult clearOrphaned(MinecraftServer server)")
                        && service.contains("CargoIndexSavedData::isOrphan"),
                "clear_cargos orphaned 必须同时注册顶层和模组命名空间管理员指令");
        require(service.contains("public static boolean deleteIndexEntry")
                        && service.contains("index.markDeletionTombstone(uuid)")
                        && service.contains("clearOnlinePlayerOrder(")
                        && service.contains("server, uuid, OrderCancellationReason.ADMINISTRATOR)")
                        && index.contains("DeletedCargoTombstones")
                        && index.contains("isDeletionTombstone(UUID uuid)")
                        && service.contains("!index.isPendingDeletion(uuid) && !tombstoned"),
                "GUI 删除索引后必须隐藏记录、清理订单，并隔离可能仍在磁盘中的同 UUID 货物");
        String playerDelete = method(service, "public static PlayerDeleteOutcome deleteOwnedOrderCargo");
        require(playerDelete.indexOf("index.markPendingDeletion(uuid)")
                        < playerDelete.indexOf("SubLevelContainer.getContainer(level)")
                        && playerDelete.contains("if (container == null) return PlayerDeleteOutcome.PENDING")
                        && !playerDelete.contains("index.clearPendingDeletion(uuid)"),
                "玩家删除未加载货物时必须先持久化隔离，并允许 Sable 容器或磁盘 holding 尚未载入");
        String eraseHolding = method(service, "private static boolean eraseStoredHolding");
        String finishBlockedHolding = method(service, "private static boolean finishBlockedHoldingStorage");
        require(eraseHolding.indexOf("holding.pointer() == null")
                        < eraseHolding.indexOf("CargoHoldingStorage.erase(holdingMap, holding)")
                        && eraseHolding.contains("catch (IOException | RuntimeException exception)")
                        && finishBlockedHolding.contains("holding.pointer() == null) return !BetterTpsHoldingStorage.isActive(holdingMap)"),
                "Sable 过渡态 Holding 的空磁盘指针不得传入存储接口，事务引擎须保留尚未确认的删除");
        require(index.contains("LinkedOrderCargos")
                        && index.contains("ReconciledOrderOwners")
                        && index.contains("public void reconcileOrderLinks")
                        && index.contains("public boolean isOrphan")
                        && removal.contains("CargoIndexService.reconcileOwnerOrders"),
                "孤立判定必须使用持久化订单关联，并由玩家完整订单快照对账");
        require(service.contains("isMarkedCargo(ServerSubLevel cargo)")
                        && service.contains("isMarkedCargo(HoldingSubLevel holding)")
                        && service.contains("if (isMarkedCargo(holding)) return true"),
                "清理前必须核对本模组货物标记，禁止影响其它 Sable 物理结构");
        require(service.contains("deleteOwnedOrderCargo(MinecraftServer server, UUID uuid")
                        && service.contains("owner.equals(record.owner())")
                        && service.contains("orderId.equals(record.orderId())")
                        && service.contains("PlayerDeleteOutcome.UNLOADED_ERASED")
                        && playerDelete.contains("return PlayerDeleteOutcome.PENDING"),
                "玩家删除未加载货物必须校验所有者和订单号，并以持久化隔离收尾暂不可见的 holding 存储");
        require(removal.contains("CargoIndexService.deleteOwnedOrderCargo")
                        && removal.contains("if (!deleteOutcome.successful())")
                        && removal.contains("active.remove(order)"),
                "货运清单必须在货物清理成功后才删除玩家订单");
        require(commands.contains("final int pageSize = 10")
                        && count(commands, "IntegerArgumentType.integer(1)") == 4
                        && count(commands, "StringArgumentType.word()") == 2
                        && count(commands, "cargoInfoLookedAt(context.getSource())") == 2,
                "索引列表必须每页最多十条并支持翻页，cargo_info 无参数时必须按视线查询");
        require(commands.contains("cargo.dimension().toString(), cargo.record().uuid().toString()")
                        && commands.contains("cargo.dimension().toString()), false)")
                        && commands.contains("result.dimension().toString()"),
                "指令聊天包中的维度和 UUID 必须先转换为字符串，禁止传入不可编码对象");
        System.out.println("Cargo index boundary regression checks passed.");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(relative), StandardCharsets.UTF_8);
    }

    private static int count(String text, String needle) {
        int count = 0;
        for (int index = 0; (index = text.indexOf(needle, index)) >= 0; index += needle.length()) count++;
        return count;
    }

    private static String method(String source, String signature) {
        int start = source.indexOf(signature);
        require(start >= 0, "缺少方法: " + signature);
        int open = source.indexOf('{', start);
        int depth = 0;
        for (int index = open; index < source.length(); index++) {
            char value = source.charAt(index);
            if (value == '{') depth++;
            if (value == '}' && --depth == 0) return source.substring(start, index + 1);
        }
        throw new AssertionError("方法括号不完整: " + signature);
    }

    private static String section(String source, String startMarker, String endMarker) {
        int start = source.indexOf(startMarker);
        require(start >= 0, "缺少片段: " + startMarker);
        int end = source.indexOf(endMarker, start + startMarker.length());
        require(end > start, "缺少片段结束: " + endMarker);
        return source.substring(start, end);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
