// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.order;

import cn.blockforge.generated.createareofreight.api.economy.OrderEconomy.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** Immutable offer, active-order and client display data. */
public record OrderEconomyQuote(List<Line> rewards, List<Line> fees, FeeMode feeMode, boolean unavailable) {
    public static final OrderEconomyQuote NONE = new OrderEconomyQuote(List.of(), List.of(), FeeMode.ATOMIC, false);
    public static final OrderEconomyQuote UNAVAILABLE = new OrderEconomyQuote(List.of(), List.of(), FeeMode.ATOMIC, true);

    public OrderEconomyQuote {
        rewards = List.copyOf(rewards);
        fees = List.copyOf(fees);
    }

    public boolean present() { return unavailable || !rewards.isEmpty() || !fees.isEmpty(); }

    public Price apiPrice() {
        if (!present() || unavailable) return null;
        return new Price(rewards.stream().map(line -> new Reward(line.asAmount(), line.expressMultiplier(),
                line.integrityMultiplier())).toList(), fees.stream().map(Line::asAmount).toList(), feeMode);
    }

    public record Line(Currency currency, long amount, boolean expressMultiplier, boolean integrityMultiplier) {
        public boolean variable() { return expressMultiplier || integrityMultiplier; }
        public String formattedAmount() { return BigDecimal.valueOf(amount, currency.decimals()).toPlainString(); }
        public Line settle(double express, double integrity) {
            double multiplier = (expressMultiplier ? express : 1.0) * (integrityMultiplier ? integrity : 1.0);
            long result = BigDecimal.valueOf(amount).multiply(BigDecimal.valueOf(multiplier))
                    .setScale(0, RoundingMode.HALF_UP)
                    .min(BigDecimal.valueOf(cn.blockforge.generated.createareofreight.api.economy.OrderEconomy.MAX_AMOUNT))
                    .longValueExact();
            return new Line(currency, result, false, false);
        }
        public Amount asAmount() { return new Amount(currency.id(), amount); }
    }

    public void save(CompoundTag order) {
        if (!present()) return;
        CompoundTag tag = new CompoundTag();
        tag.put("Rewards", writeLines(rewards));
        tag.put("Fees", writeLines(fees));
        tag.putBoolean("Sequential", feeMode == FeeMode.ALLOW_SEQUENTIAL_WITH_REFUND);
        tag.putBoolean("Unavailable", unavailable);
        order.put("Economy", tag);
    }

    public static OrderEconomyQuote load(CompoundTag order) {
        if (!order.contains("Economy", Tag.TAG_COMPOUND)) return NONE;
        CompoundTag tag = order.getCompound("Economy");
        try {
            return new OrderEconomyQuote(readLines(tag.getList("Rewards", Tag.TAG_COMPOUND)),
                    readLines(tag.getList("Fees", Tag.TAG_COMPOUND)), tag.getBoolean("Sequential")
                            ? FeeMode.ALLOW_SEQUENTIAL_WITH_REFUND : FeeMode.ATOMIC, tag.getBoolean("Unavailable"));
        } catch (IllegalArgumentException | NullPointerException invalid) {
            return UNAVAILABLE;
        }
    }

    private static ListTag writeLines(List<Line> lines) {
        ListTag list = new ListTag();
        for (Line line : lines) {
            Currency currency = line.currency();
            CompoundTag tag = new CompoundTag();
            tag.putString("Id", currency.id().toString());
            tag.putString("Provider", currency.provider().toString());
            tag.putString("NameKey", currency.nameKey());
            tag.putString("Name", currency.fallbackName());
            tag.putInt("Decimals", currency.decimals());
            tag.putString("IconKind", currency.iconKind().name());
            if (currency.icon() != null) tag.putString("Icon", currency.icon().toString());
            tag.putLong("Amount", line.amount());
            tag.putBoolean("Express", line.expressMultiplier());
            tag.putBoolean("Integrity", line.integrityMultiplier());
            list.add(tag);
        }
        return list;
    }

    private static List<Line> readLines(ListTag list) {
        if (list.size() > cn.blockforge.generated.createareofreight.api.economy.OrderEconomy.MAX_LINES)
            throw new IllegalArgumentException("Too many currency lines");
        List<Line> lines = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            ResourceLocation id = ResourceLocation.parse(tag.getString("Id"));
            long amount = new Amount(id, tag.getLong("Amount")).amount();
            IconKind iconKind = IconKind.valueOf(tag.getString("IconKind"));
            lines.add(new Line(new Currency(id, ResourceLocation.parse(tag.getString("Provider")), tag.getString("NameKey"),
                    tag.getString("Name"), tag.getInt("Decimals"), iconKind,
                    iconKind == IconKind.NONE ? null : ResourceLocation.parse(tag.getString("Icon"))),
                    amount, tag.getBoolean("Express"), tag.getBoolean("Integrity")));
        }
        return lines;
    }

    public void write(net.minecraft.network.FriendlyByteBuf buffer) {
        CompoundTag tag = new CompoundTag();
        save(tag);
        buffer.writeNbt(tag);
    }

    public static OrderEconomyQuote read(net.minecraft.network.FriendlyByteBuf buffer) {
        CompoundTag tag = buffer.readNbt();
        return tag == null ? NONE : load(tag);
    }
}
