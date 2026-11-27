// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.event;

import java.util.Locale;

/** 订单生成时使用的配置来源；该值会随订单持久化并出现在生命周期事件中。 */
public enum OrderTemplateSource {
    NORMAL,
    SPECIAL,
    MODIFIER,
    ANIMAL,
    UNKNOWN,
    STATION_ROUTE;

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static OrderTemplateSource fromSerializedName(String value) {
        if (value == null || value.isBlank()) return UNKNOWN;
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return UNKNOWN;
        }
    }
}
