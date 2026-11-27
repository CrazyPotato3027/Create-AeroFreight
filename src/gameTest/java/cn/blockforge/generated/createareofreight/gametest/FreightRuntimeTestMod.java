// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;
@net.neoforged.fml.common.Mod("create_aerofreight_gametest")
public final class FreightRuntimeTestMod {
    public FreightRuntimeTestMod() {
        if (Boolean.getBoolean("aerofreight.testExternalStations")) ExternalStationServerTest.register();
        if (Boolean.getBoolean("aerofreight.testExternalDedicatedStations")) ExternalDedicatedStationServerTest.register();
    }
}
