// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** 并行结构生成与服务器主线程之间的站点登记边界。 */
public interface StationRegistrationService {
    void queueDefault(ServerLevel level, BlockPos anchor);

    void queueCompatible(ServerLevel level, BlockPos anchor);

    void queueRejected(ServerLevel level, BlockPos anchor);

    void drain(ServerLevel level);

    default void queueDefault(ServerLevel level, BlockPos anchor, String template, net.minecraft.world.level.ChunkPos changedChunk) {
        queueDefault(level, anchor);
    }

    default void queueCompatible(ServerLevel level, BlockPos anchor, String template, net.minecraft.world.level.ChunkPos changedChunk) {
        queueCompatible(level, anchor);
    }

    /** A loaded chunk can recover work interrupted by a server restart, without loading any neighbours. */
    default void chunkLoaded(ServerLevel level, net.minecraft.world.level.ChunkPos chunk) {}

    default void queueRefresh(ServerLevel level, BlockPos anchor) { queueCompatible(level, anchor); }

    default void queueRouteStation(ServerLevel level, BlockPos core) {}

    default void unload(ServerLevel level) {}
}
