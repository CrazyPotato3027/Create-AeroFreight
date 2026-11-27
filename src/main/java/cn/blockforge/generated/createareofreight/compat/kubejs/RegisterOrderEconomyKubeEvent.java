// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.kubejs;

import cn.blockforge.generated.createareofreight.api.CreateAeroFreightApi;
import cn.blockforge.generated.createareofreight.api.economy.OrderEconomy.*;
import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;
import java.util.Objects;

public final class RegisterOrderEconomyKubeEvent implements KubeEvent {
    public void registerProvider(String providerId, boolean atomicDebit, TransactionHandler transact,
                                 TransactionHandler query) {
        Objects.requireNonNull(transact, "transact");
        CreateAeroFreightApi.registerEconomyProvider(id(providerId), new Provider() {
            @Override public Result transact(Transaction transaction) { return parse(transact.apply(transaction)); }
            @Override public boolean supportsAtomicDebit() { return atomicDebit; }
            @Override public Result query(Transaction transaction) {
                return query == null ? Result.UNKNOWN : parse(query.apply(transaction));
            }
        });
    }

    public void registerCurrency(String currencyId, String providerId, String nameKey, String fallbackName,
                                 int decimals, String iconKind, String iconId) {
        CreateAeroFreightApi.registerOrderCurrency(new Currency(id(currencyId), id(providerId), nameKey, fallbackName,
                decimals, IconKind.valueOf(iconKind.toUpperCase(Locale.ROOT)),
                iconId == null || iconId.isBlank() ? null : id(iconId)));
    }

    public void register(String ruleId, PricingRule rule) {
        CreateAeroFreightApi.registerOrderPricing(id(ruleId), rule);
    }

    public void bindTemplate(String source, String templateId, String ruleId) {
        CreateAeroFreightApi.bindOrderPricing(OrderTemplateSource.fromSerializedName(source), templateId, id(ruleId));
    }

    private static ResourceLocation id(String value) {
        if (value == null || value.indexOf(':') <= 0) throw new IllegalArgumentException("Expected a namespaced ID");
        return ResourceLocation.parse(value);
    }

    private static Result parse(String value) {
        return value == null ? Result.UNKNOWN : Result.valueOf(value.toUpperCase(Locale.ROOT));
    }
}
