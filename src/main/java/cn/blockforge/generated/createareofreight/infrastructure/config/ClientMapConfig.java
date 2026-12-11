// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Local-only provider preferences, never synchronized to the server. */
public final class ClientMapConfig {
    public enum Source {
        AUTO, XAERO, DIORAMA, NONE;
        public String translationKey() {
            return "screen.create_aerofreight.map_settings.source." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.EnumValue<Source> MAP_TILES;
    public static final ModConfigSpec.EnumValue<Source> WAYPOINTS;
    static {
        var builder = new ModConfigSpec.Builder();
        MAP_TILES = builder.comment("Route-map terrain. AUTO prefers Xaero World Map, then Diorama. NONE shows the grid.")
                .defineEnum("mapTiles", Source.AUTO);
        WAYPOINTS = builder.comment("Order waypoints. AUTO prefers Xaero Minimap, then Diorama. NONE disables creation.")
                .defineEnum("waypoints", Source.AUTO);
        SPEC = builder.build();
    }
    private ClientMapConfig() {}
}
