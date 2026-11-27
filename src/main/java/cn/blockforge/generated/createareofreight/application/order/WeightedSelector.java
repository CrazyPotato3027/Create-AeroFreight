// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.order;

import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.ToDoubleFunction;

/** Shared, deterministic weighted selection used by order and cargo-template pools. */
public final class WeightedSelector {
    private WeightedSelector() {
    }

    public static <T> T select(List<T> candidates, ToDoubleFunction<T> weight,
                               DoubleSupplier randomUnit) {
        if (candidates == null || candidates.isEmpty()) return null;
        double maximum = 0.0D;
        for (T candidate : candidates) {
            double value = weight.applyAsDouble(candidate);
            if (!Double.isFinite(value) || value < 0.0D) return candidates.get(0);
            maximum = Math.max(maximum, value);
        }
        if (maximum <= 0.0D) return candidates.get(0);

        double total = 0.0D;
        for (T candidate : candidates) total += weight.applyAsDouble(candidate) / maximum;

        double roll = Math.max(0.0D, Math.min(Math.nextDown(1.0D), randomUnit.getAsDouble())) * total;
        for (T candidate : candidates) {
            roll -= weight.applyAsDouble(candidate) / maximum;
            if (roll < 0.0D) return candidate;
        }
        return candidates.get(candidates.size() - 1);
    }
}
