// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.order;

/** Computes a literal value on the logical server while generating an order introduction. */
@FunctionalInterface
public interface OrderIntroductionVariable {
    /** Return {@code null} to leave the placeholder intact, or an empty string to remove it. */
    String resolve(OrderIntroductionVariableContext order);
}
