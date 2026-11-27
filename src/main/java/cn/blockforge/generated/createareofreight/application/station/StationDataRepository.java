// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station;

import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.StationWorldData;
import net.minecraft.server.level.ServerLevel;

/** 站点存档访问契约，业务服务不直接依赖 NeoForge SavedData 的获取方式。 */
public interface StationDataRepository {
    StationWorldData wildStations(ServerLevel level);

    PlayerStationData playerStations(ServerLevel level);
}
