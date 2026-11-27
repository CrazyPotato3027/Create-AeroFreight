// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.reward;

import cn.blockforge.generated.createareofreight.*;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.block.DispatchStationMenu;
import cn.blockforge.generated.createareofreight.block.PlayerDispatchStationMenu;
import cn.blockforge.generated.createareofreight.block.RouteDispatchStationMenu;
import cn.blockforge.generated.createareofreight.infrastructure.config.ModConfigs;
import cn.blockforge.generated.createareofreight.item.FreightManifestMenu;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Main-thread, menu-scoped snapshots. Values never retain the weak menu key or its player. */
public final class RewardDetailsService {
    private static final Map<AbstractContainerMenu, Session> SESSIONS = new WeakHashMap<>();
    private static long nextSnapshot;
    private RewardDetailsService() {}

    public static void close(AbstractContainerMenu menu, net.minecraft.world.entity.player.Player player) {
        if (player instanceof ServerPlayer) SESSIONS.remove(menu);
    }

    public static CompoundTag handle(ServerPlayer player, RewardDetailsRequestPayload request) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu instanceof DispatchStationMenu station && !player.serverLevel().hasChunkAt(station.stationPos())) return error("unavailable");
        if (request.containerId() != menu.containerId || !menu.stillValid(player)) return error("unavailable");
        Session session = SESSIONS.computeIfAbsent(menu, ignored -> new Session());
        long now = System.nanoTime();
        if (session.lastRequest != 0 && now - session.lastRequest < 100_000_000L) return error("rate");
        session.lastRequest = now;
        PreviewSource source = find(player, menu, request.orderId(), request.orderTime());
        if (source == null) { SESSIONS.remove(menu); return error("unavailable"); }
        long revision = ModConfigs.orderDisplayRevision();
        boolean reset = session.stacks == null || !session.id.equals(request.orderId())
                || session.time != request.orderTime() || session.revision != revision;
        if (reset) {
            try { session.stacks = source.calculate(player); }
            catch (RuntimeException exception) { SESSIONS.remove(menu); return error("encoding"); }
            session.id = request.orderId(); session.time = request.orderTime();
            session.revision = revision; session.token = ++nextSnapshot;
        }
        int offset = request.snapshotId() == session.token ? request.offset() : 0;
        CompoundTag result = OrderRewardSnapshot.page(session.stacks, offset, player.registryAccess());
        result.putLong("Snapshot", session.token);
        return result;
    }

    private static CompoundTag error(String key) {
        CompoundTag result = new CompoundTag(); result.putString("Error", key); return result;
    }

    private static PreviewSource find(ServerPlayer player, AbstractContainerMenu menu, String id, long time) {
        if (menu instanceof DispatchStationMenu station) {
            return StationWorldData.get(player.serverLevel()).ordersAt(station.stationPos(), player.serverLevel().getGameTime())
                    .stream().filter(o -> o.id().equals(id) && o.createdAt() == time).findFirst()
                    .map(PreviewSource::of).orElse(null);
        }
        if (menu instanceof PlayerDispatchStationMenu station && station.mode() == PlayerDispatchStationMenu.MODE_ORDERS) {
            return PlayerStationData.get(player.serverLevel()).ordersAt(station.stationPos(), player.serverLevel().getGameTime())
                    .stream().map(PlayerStationData.StationOrderView::order)
                    .filter(o -> o.id().equals(id) && o.createdAt() == time).findFirst().map(PreviewSource::of).orElse(null);
        }
        if (menu instanceof RouteDispatchStationMenu route) {
            return java.util.stream.Stream.concat(route.selectedOffers(player, 1).stream(), route.selectedOffers(player, -1).stream())
                    .filter(o -> o.id().equals(id) && o.createdAt() == time).findFirst().map(PreviewSource::of).orElse(null);
        }
        if (menu instanceof FreightManifestMenu manifest && manifest.visibleOrders().stream()
                .anyMatch(o -> o.id().equals(id) && o.acceptedAt() == time)) {
            return DispatchStationBlock.activeOrders(player.serverLevel(), player).stream()
                    .filter(o -> o.id().equals(id) && o.acceptedAt() == time).findFirst().map(PreviewSource::of).orElse(null);
        }
        return null;
    }

    private record PreviewSource(String pool, int weight, int width, int height, int length,
                                 int scale, long seed, String modifier, OrderRewardOptions options,
                                 cn.blockforge.generated.createareofreight.api.event.AnimalOrderRequirement animal) {
        static PreviewSource of(StationWorldData.FreightOrder o) {
            return new PreviewSource(o.rewardPool(), o.weight(), o.width(), o.height(), o.length(),
                    o.rewardScalePercent(), o.rewardSeed(), o.modifierData(), o.rewardOptions(), o.animalRequirement());
        }
        static PreviewSource of(ActiveFreightOrder o) {
            return new PreviewSource(o.rewardPool(), o.weight(), o.width(), o.height(), o.length(),
                    o.rewardScalePercent(), o.rewardSeed(), o.modifierData(), o.rewardOptions(), o.animalRequirement());
        }
        List<ItemStack> calculate(ServerPlayer player) {
            return OrderRewardSnapshot.calculate(pool, weight, width, height, length, scale, seed, modifier,
                    options, player.registryAccess(), animal);
        }
    }
    private static final class Session {
        private String id = "";
        private long time, token, revision, lastRequest;
        private List<ItemStack> stacks;
    }
}
