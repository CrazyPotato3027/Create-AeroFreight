// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.economy;

import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Server-side pricing and account integration. Called on the logical server thread. */
public final class OrderEconomy {
    public static final long MAX_AMOUNT = 9_007_199_254_740_991L;
    public static final int MAX_LINES = 8;

    private OrderEconomy() {}

    public enum Action { DEBIT, REWARD, REFUND }
    public enum Result { SUCCESS, INSUFFICIENT_FUNDS, FAILED, UNKNOWN }
    public enum FeeMode { ATOMIC, ALLOW_SEQUENTIAL_WITH_REFUND }
    public enum IconKind { NONE, ITEM, TEXTURE }

    public record Currency(ResourceLocation id, ResourceLocation provider, String nameKey, String fallbackName,
                           int decimals, IconKind iconKind, ResourceLocation icon) {
        public Currency {
            Objects.requireNonNull(id);
            Objects.requireNonNull(provider);
            Objects.requireNonNull(nameKey);
            Objects.requireNonNull(fallbackName);
            Objects.requireNonNull(iconKind);
            if (nameKey.length() > 128 || fallbackName.isBlank() || fallbackName.length() > 80
                    || decimals < 0 || decimals > 8 || (iconKind != IconKind.NONE) != (icon != null)) {
                throw new IllegalArgumentException("Invalid currency display data: " + id);
            }
        }

        public Component displayName() {
            return nameKey.isBlank() ? Component.literal(fallbackName)
                    : Component.translatableWithFallback(nameKey, fallbackName);
        }
    }

    public record Amount(ResourceLocation currency, long amount) {
        public Amount {
            Objects.requireNonNull(currency);
            if (amount < 1 || amount > MAX_AMOUNT) throw new IllegalArgumentException("Amount outside supported range");
        }
    }

    public record Transaction(MinecraftServer server, UUID id, UUID account, Action action, List<Amount> amounts) {
        public Transaction { amounts = List.copyOf(amounts); }
        public String transactionId() { return id.toString(); }
        public String accountId() { return account.toString(); }
    }

    @FunctionalInterface
    public interface Provider {
        /** FAILED guarantees that the account was not changed. UNKNOWN has no such guarantee. */
        Result transact(Transaction transaction);
        default boolean supportsAtomicDebit() { return false; }
        /** Read-only inquiry. An unrecognized ID may only return FAILED if no mutation is guaranteed. */
        default Result query(Transaction transaction) { return Result.UNKNOWN; }
    }

    @FunctionalInterface
    public interface TransactionHandler { String apply(Transaction transaction); }

    public record PricingContext(String orderId, String templateId, OrderTemplateSource templateSource,
                                 int distanceBlocks, boolean express, String cargoType, int width, int height,
                                 int length, int weight, ResourceLocation dimension, BlockPos source,
                                 BlockPos destination) {}

    @FunctionalInterface
    public interface PricingRule { void price(PricingContext order, PricingBuilder builder); }

    public record Reward(Amount amount, boolean expressMultiplier, boolean integrityMultiplier) {}
    public record Price(List<Reward> rewards, List<Amount> fees, FeeMode feeMode) {
        public Price {
            rewards = List.copyOf(rewards);
            fees = List.copyOf(fees);
            Objects.requireNonNull(feeMode);
        }
    }

    /** The same builder can be used directly by Java or by a KubeJS pricing callback. */
    public static final class PricingBuilder {
        private final List<Reward> rewards = new ArrayList<>();
        private final List<Amount> fees = new ArrayList<>();
        private FeeMode mode = FeeMode.ATOMIC;

        public void reward(String currency, long amount, boolean expressMultiplier, boolean integrityMultiplier) {
            if (amount == 0) return;
            if (rewards.size() >= MAX_LINES) throw new IllegalArgumentException("Too many reward currencies");
            rewards.add(new Reward(new Amount(ResourceLocation.parse(currency), amount), expressMultiplier, integrityMultiplier));
        }
        public void fee(String currency, long amount) {
            if (amount == 0) return;
            if (fees.size() >= MAX_LINES) throw new IllegalArgumentException("Too many fee currencies");
            fees.add(new Amount(ResourceLocation.parse(currency), amount));
        }
        public void allowSequentialFees() { mode = FeeMode.ALLOW_SEQUENTIAL_WITH_REFUND; }
        public Price build() { return new Price(rewards, fees, mode); }
    }
}
