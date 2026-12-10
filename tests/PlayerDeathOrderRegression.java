// SPDX-License-Identifier: MPL-2.0

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 保护死亡重生后进行中货运订单的持久化契约。 */
public final class PlayerDeathOrderRegression {
    private PlayerDeathOrderRegression() {
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String events = read(root,
                "src/main/java/cn/blockforge/generated/createareofreight/infrastructure/neoforge/ServerEvents.java");
        String orders = read(root,
                "src/main/java/cn/blockforge/generated/createareofreight/block/DispatchStationBlock.java");
        String cargoIndex = read(root,
                "src/main/java/cn/blockforge/generated/createareofreight/CargoIndexService.java");
        String cargoData = read(root,
                "src/main/java/cn/blockforge/generated/createareofreight/CargoIndexSavedData.java");

        require(events.contains("gameBus.addListener(ServerEvents::onPlayerClone)")
                        && events.contains("private static void onPlayerClone(PlayerEvent.Clone event)")
                        && events.contains("DispatchStationBlock.copyActiveOrders(original, replacement)"),
                "NeoForge 玩家复制事件必须迁移进行中的货运订单");
        require(events.contains("gameBus.addListener(ServerEvents::onPlayerDeath)")
                        && events.contains("CargoIndexService.retainOwnerCargosDuringRespawn")
                        && cargoIndex.contains("DEATH_PROTECTION_RECHECK_TICKS = 200L")
                        && cargoIndex.contains("RESPAWN_TRACKING_SETTLE_TICKS = 40L")
                        && cargoIndex.contains("container.addForceLoadTicket(cargo, RESPAWN_GRACE_TICKET, expiresAt)")
                        && cargoIndex.contains("container.removeForceLoadTicket(cargo, RESPAWN_GRACE_TICKET, key)")
                        && cargoIndex.contains("owner != null && owner.isDeadOrDying()")
                        && cargoIndex.contains("replaceRespawnTicket(container, index, cargo, gameTime + DEATH_PROTECTION_RECHECK_TICKS)")
                        && cargoData.contains("long respawnGraceUntil")
                        && cargoData.contains("tag.putLong(\"RespawnGraceUntil\", respawnGraceUntil)"),
                "死亡前必须保留已加载货物，停留在死亡界面时续期，并在生命周期结束后释放票据");
        require(events.contains("gameBus.addListener(ServerEvents::onPlayerRespawn)")
                        && events.contains("private static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event)")
                        && events.contains("gameBus.addListener(ServerEvents::onPlayerLoggedOut)")
                        && events.contains("private static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event)")
                        && events.contains("CargoIndexService.scheduleOwnerCargoRelease")
                        && events.contains("CargoIndexService.RESPAWN_TRACKING_SETTLE_TICKS"),
                "重生和退出服务器后必须将长期死亡保护切换为短延迟释放");
        require(!cargoIndex.contains("SubLevelLoadingTicket::getKey")
                        && !cargoIndex.contains("ticket.getType()")
                        && cargoIndex.contains("invokeTicketAccessor(ticket, \"key\", \"getKey\")"),
                "票据维护不得直接链接 Sable 2.0.3/2.0.5 已变化的访问器");
        require(cargoIndex.contains("index.ownedCargoUuids(owner)")
                        && cargoIndex.contains("container.getSubLevel(record.uuid())")
                        && !method(cargoIndex, "public static void retainOwnerCargosDuringRespawn")
                        .contains("getHoldingSubLevel"),
                "重生保护只能按货物索引选择当前玩家的已加载货物");
        String maintenance = method(cargoIndex, "private static void releaseExpiredRespawnTickets");
        require(maintenance.contains("index.protectedCargoUuids()")
                        && !maintenance.contains("index.records()")
                        && cargoData.contains("data.trackProtection(record)")
                        && cargoData.contains("respawnProtectedUuids.remove(uuid)")
                        && cargoData.contains("cargosByOwner"),
                "保护票据维护必须只检查保护索引，死亡时仅查询该玩家的货物，并在旧存档读取和移除时同步索引");
        String observer = method(cargoIndex, "public static void onSubLevelRemoving");
        require(observer.contains("reason == SubLevelRemovalReason.REMOVED")
                        && observer.contains("releaseRespawnTickets(container, index, cargo)")
                        && observer.indexOf("releaseRespawnTickets") < observer.indexOf("!cargo.isRemoved()"),
                "永久移除时必须在 Sable 脱离结构前清除保护票据，包括已标记 removed 的结构");
        String copyMethod = method(orders, "public static void copyActiveOrders");
        require(copyMethod.contains("source.getList(ACTIVE_ORDERS, Tag.TAG_COMPOUND).copy()"),
                "订单列表必须深拷贝，避免新旧玩家实体共享可变 NBT");
        require(!copyMethod.contains("removeCargo")
                        && !copyMethod.contains("completeDeletion")
                        && !copyMethod.contains("clearContent"),
                "玩家实体复制不得删除订单、货物或指南针数据");
        System.out.println("Player death order persistence regression checks passed.");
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

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(relative), StandardCharsets.UTF_8);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
