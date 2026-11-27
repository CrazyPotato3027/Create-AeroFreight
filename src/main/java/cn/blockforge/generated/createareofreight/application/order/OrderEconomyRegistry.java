// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.order;

import cn.blockforge.generated.createareofreight.api.economy.OrderEconomy.*;
import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public final class OrderEconomyRegistry {
    private static final Map<ResourceLocation, Provider> PROVIDERS = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, Currency> CURRENCIES = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, PricingRule> RULES = new ConcurrentHashMap<>();
    private static final Map<Template, ResourceLocation> BINDINGS = new ConcurrentHashMap<>();

    private OrderEconomyRegistry() {}
    private record Template(OrderTemplateSource source, String id) {}

    public static void registerProvider(ResourceLocation id, Provider provider) { register(PROVIDERS, id, provider); }
    public static void registerCurrency(Currency currency) { register(CURRENCIES, currency.id(), currency); }
    public static void registerRule(ResourceLocation id, PricingRule rule) { register(RULES, id, rule); }
    public static void bind(OrderTemplateSource source, String templateId, ResourceLocation ruleId) {
        if (source == OrderTemplateSource.UNKNOWN || templateId.isBlank()) throw new IllegalArgumentException("Invalid template binding");
        register(BINDINGS, new Template(Objects.requireNonNull(source), templateId), ruleId);
    }
    private static <K,V> void register(Map<K,V> map, K key, V value) {
        if (map.putIfAbsent(key, value) != null) throw new IllegalArgumentException("Duplicate freight economy registration: " + key);
    }
    static boolean owns(ResourceLocation provider, Amount amount) {
        Currency currency = CURRENCIES.get(amount.currency());
        return currency != null && currency.provider().equals(provider);
    }
    static Provider provider(ResourceLocation id) { return PROVIDERS.get(id); }
    static boolean available(Currency saved) {
        Currency current = CURRENCIES.get(saved.id());
        return current != null && current.decimals() == saved.decimals() && current.provider().equals(saved.provider())
                && provider(saved.provider()) != null;
    }

    public static OrderEconomyQuote quote(PricingContext context) {
        ResourceLocation ruleId = BINDINGS.get(new Template(context.templateSource(), context.templateId()));
        if (ruleId == null) return OrderEconomyQuote.NONE;
        try {
            PricingBuilder builder = new PricingBuilder();
            Objects.requireNonNull(RULES.get(ruleId), "Unknown freight pricing rule").price(context, builder);
            Price price = builder.build();
            var rewardIds = new HashSet<ResourceLocation>();
            var feeIds = new HashSet<ResourceLocation>();
            var rewards = price.rewards().stream().map(r -> line(r.amount(), r.expressMultiplier(),
                    r.integrityMultiplier(), rewardIds)).toList();
            var fees = price.fees().stream().map(f -> line(f, false, false, feeIds)).toList();
            if (fees.size() > 1 && price.feeMode() == FeeMode.ATOMIC && !atomic(fees))
                throw new IllegalArgumentException("Multiple fee currencies require atomic debit or explicit sequential fees");
            return new OrderEconomyQuote(rewards, fees, price.feeMode(), false);
        } catch (RuntimeException failure) {
            LogUtils.getLogger().error("Invalid freight economy quote for {} ({})", context.templateId(), ruleId, failure);
            return OrderEconomyQuote.UNAVAILABLE;
        }
    }

    private static OrderEconomyQuote.Line line(Amount amount, boolean express, boolean integrity,
                                                HashSet<ResourceLocation> ids) {
        if (!ids.add(amount.currency())) throw new IllegalArgumentException("Duplicate currency " + amount.currency());
        Currency currency = Objects.requireNonNull(CURRENCIES.get(amount.currency()), "Unregistered currency");
        if (!available(currency)) throw new IllegalArgumentException("Unavailable currency " + currency.id());
        return new OrderEconomyQuote.Line(currency, amount.amount(), express, integrity);
    }

    static boolean atomic(java.util.List<OrderEconomyQuote.Line> fees) {
        ResourceLocation id = fees.getFirst().currency().provider();
        Provider provider = provider(id);
        return provider != null && provider.supportsAtomicDebit()
                && fees.stream().allMatch(line -> line.currency().provider().equals(id));
    }
}
