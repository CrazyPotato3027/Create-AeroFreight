// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.application.station.StationDataRepository;
import net.minecraft.server.level.ServerLevel;

/** 使用 Minecraft SavedData 保存野外站点和玩家站点的仓库实现。 */
public final class SavedDataStationRepository implements StationDataRepository {
    @Override
    public StationWorldData wildStations(ServerLevel level) {
        return StationWorldData.get(level);
    }

    @Override
    public PlayerStationData playerStations(ServerLevel level) {
        return PlayerStationData.get(level);
    }
}
