// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ui;

/** Pure layout rules shared by card overflow buttons and the virtual reward list. */
public final class RewardPreviewLayout {
    private RewardPreviewLayout() {}
    public record Inline(int labelWidth, int icons, int buttonWidth) {}
    public static Inline inline(int width, int labelWidth, int buttonWidth, int previewCount, int total) {
        int available = Math.max(0, width);
        int label = Math.min(available, Math.max(0, labelWidth));
        int capacity = Math.max(0, (available - label - 4) / 19);
        boolean overflow = total > Math.min(capacity, previewCount);
        int button = overflow ? Math.min(available, Math.max(0, buttonWidth)) : 0;
        label = Math.min(label, Math.max(0, available - button - (overflow ? 4 : 0)));
        capacity = Math.max(0, (available - label - 4 - button - (overflow ? 3 : 0)) / 19);
        return new Inline(label, Math.min(previewCount, capacity), button);
    }
    public static int scroll(int position, int delta, int total, int visible) {
        return (int) Math.max(0L, Math.min(Math.max(0L, (long) total - visible), (long) position + delta));
    }
}
