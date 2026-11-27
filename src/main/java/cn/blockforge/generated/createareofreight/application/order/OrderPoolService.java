// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.order;

import cn.blockforge.generated.createareofreight.StationWorldData;

import java.util.List;

/** Shared lifecycle operations for pending orders held by wild and player stations. */
public final class OrderPoolService {
    private OrderPoolService() {
    }

    public static int expire(List<StationWorldData.FreightOrder> orders, long gameTime) {
        int before = orders.size();
        orders.removeIf(order -> order.isExpired(gameTime));
        return before - orders.size();
    }

    public static StationWorldData.FreightOrder at(
            List<StationWorldData.FreightOrder> orders, int index, long gameTime) {
        expire(orders, gameTime);
        return index >= 0 && index < orders.size() ? orders.get(index) : null;
    }

    public static boolean removeById(List<StationWorldData.FreightOrder> orders, String orderId) {
        return orders.removeIf(order -> order.id().equals(orderId));
    }

    public static void makeRoomForOne(List<StationWorldData.FreightOrder> orders, int maximumSize) {
        if (maximumSize > 0 && orders.size() >= maximumSize) orders.remove(0);
    }
}
