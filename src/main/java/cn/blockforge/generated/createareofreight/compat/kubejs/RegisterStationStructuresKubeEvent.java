// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.kubejs;

import cn.blockforge.generated.createareofreight.api.CreateAeroFreightApi;
import cn.blockforge.generated.createareofreight.api.station.StationStructureSet;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.stream.Collectors;

/** Registers templates and bindings to structure sets provided by the world. */
public final class RegisterStationStructuresKubeEvent implements KubeEvent {
    public void registerTemplate(String variantId, String templateId, int selectionWeight) {
        CreateAeroFreightApi.registerStationTemplate(
                ResourceLocation.parse(variantId), ResourceLocation.parse(templateId), selectionWeight);
    }

    public void registerStructureSet(String id, String structureSet, List<String> structures, List<String> dimensions) {
        CreateAeroFreightApi.registerStationStructureSet(new StationStructureSet(ResourceLocation.parse(id),
                ResourceLocation.parse(structureSet),
                structures.stream().map(ResourceLocation::parse).collect(Collectors.toSet()),
                dimensions.stream().map(ResourceLocation::parse).collect(Collectors.toSet())));
    }
}
