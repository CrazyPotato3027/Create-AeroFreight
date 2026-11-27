// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.StationWorldData;
import dev.ryanhcode.sable.Sable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3d;

/** 从货运清单访问玩家水平半径内最近的真实配送站。 */
public final class NearbyDispatchStationAccess {
    public static final int HORIZONTAL_RADIUS = 32;
    private static final int WILD_ANCHOR_SEARCH_MARGIN = 10;

    private NearbyDispatchStationAccess() {
    }

    public static boolean openNearest(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return false;
        Vector3d globalFeet = globalFeet(player);
        BlockPos searchOrigin = BlockPos.containing(globalFeet.x, globalFeet.y, globalFeet.z);
        StationTarget nearest = null;

        for (BlockPos anchor : StationWorldData.get(level).positionsNearHorizontal(
                searchOrigin, HORIZONTAL_RADIUS + WILD_ANCHOR_SEARCH_MARGIN)) {
            BlockPos core = DispatchStationBlock.stationCorePosition(level, anchor);
            if (!isLoadedBlock(level, core, GeneratedMod.DISPATCH_STATION.get())) continue;
            nearest = nearer(nearest, StationTarget.wild(anchor, core), globalFeet);
        }
        for (PlayerStationData.StationView station : PlayerStationData.get(level)
                .stationsNearHorizontal(searchOrigin, HORIZONTAL_RADIUS)) {
            BlockPos core = station.position();
            if (!level.hasChunkAt(core) || !RouteDispatchStationBlock.isPlayerStation(level.getBlockState(core))
                    || PlayerDispatchStationBlock.isOnPhysicalStructure(level, core)) continue;
            nearest = nearer(nearest, StationTarget.player(core), globalFeet);
        }

        if (nearest == null) {
            player.displayClientMessage(Component.translatable(
                    "message.create_aerofreight.nearby_station_not_found", HORIZONTAL_RADIUS)
                    .withStyle(ChatFormatting.RED), false);
            return true;
        }
        if (nearest.playerStation()) {
            PlayerDispatchStationBlock.openMenu(player, nearest.anchor(),
                    PlayerDispatchStationMenu.MODE_ORDERS, true);
        } else {
            DispatchStationBlock.openMenu(player, nearest.anchor(), true);
        }
        return true;
    }

    /** Sable 会把附着在物理体上的实体脚部坐标换算到主世界坐标系。 */
    public static BlockPos nearestPlayerStation(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vector3d feet = globalFeet(player);
        BlockPos origin = BlockPos.containing(feet.x, feet.y, feet.z);
        StationTarget nearest = null;
        for (var station : PlayerStationData.get(level).stationsNearHorizontal(origin, HORIZONTAL_RADIUS)) {
            BlockPos core = station.position();
            if (!level.hasChunkAt(core) || !RouteDispatchStationBlock.isPlayerOwnedStation(level.getBlockState(core))
                    || PlayerDispatchStationBlock.isOnPhysicalStructure(level, core)) continue;
            nearest = nearer(nearest, StationTarget.player(core), feet);
        }
        return nearest == null ? null : nearest.core();
    }

    private static Vector3d globalFeet(Player player) {
        return Sable.HELPER.getFeetPos(player, 0.0F);
    }

    public static boolean isWithinHorizontalRange(Player player, BlockPos stationCore) {
        Vector3d globalFeet = globalFeet(player);
        return horizontalDistanceSqr(globalFeet, stationCore) <= (double) HORIZONTAL_RADIUS * HORIZONTAL_RADIUS;
    }

    private static boolean isLoadedBlock(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.Block block) {
        return level.hasChunkAt(pos) && level.getBlockState(pos).is(block);
    }

    private static StationTarget nearer(StationTarget current, StationTarget candidate, Vector3d origin) {
        double distance = horizontalDistanceSqr(origin, candidate.core());
        if (distance > (double) HORIZONTAL_RADIUS * HORIZONTAL_RADIUS) return current;
        if (current == null) return candidate;
        double currentDistance = horizontalDistanceSqr(origin, current.core());
        if (distance < currentDistance) return candidate;
        if (distance > currentDistance) return current;
        return candidate.core().asLong() < current.core().asLong() ? candidate : current;
    }

    private static double horizontalDistanceSqr(Vector3d origin, BlockPos target) {
        double dx = target.getX() + 0.5D - origin.x;
        double dz = target.getZ() + 0.5D - origin.z;
        return dx * dx + dz * dz;
    }

    private record StationTarget(BlockPos anchor, BlockPos core, boolean playerStation) {
        private static StationTarget wild(BlockPos anchor, BlockPos core) {
            return new StationTarget(anchor.immutable(), core.immutable(), false);
        }

        private static StationTarget player(BlockPos core) {
            return new StationTarget(core.immutable(), core.immutable(), true);
        }
    }
}
