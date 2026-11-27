// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.kubejs;

import cn.blockforge.generated.createareofreight.api.CreateAeroFreightApi;
import cn.blockforge.generated.createareofreight.api.order.OrderIntroductionVariable;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.resources.ResourceLocation;

public final class RegisterOrderIntroductionVariablesKubeEvent implements KubeEvent {
    public void register(String id, OrderIntroductionVariable provider) {
        if (id == null || id.indexOf(':') <= 0) {
            throw new IllegalArgumentException("Order introduction variable ID must include a namespace");
        }
        CreateAeroFreightApi.registerOrderIntroductionVariable(ResourceLocation.parse(id), provider);
    }
}
