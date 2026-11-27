// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.kubejs;

import cn.blockforge.generated.createareofreight.api.reward.RewardStackContext;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/** 允许启动脚本修改一次奖励堆栈；同一事件实例只对应一个实际堆栈。 */
public final class RewardCustomizeKubeEvent implements KubeEvent {
    private final ResourceLocation itemId;
    private final RewardStackContext context;
    private ItemStack stack;

    RewardCustomizeKubeEvent(ResourceLocation itemId, ItemStack stack, RewardStackContext context) {
        this.itemId = Objects.requireNonNull(itemId, "itemId");
        this.stack = Objects.requireNonNull(stack, "stack");
        this.context = Objects.requireNonNull(context, "context");
    }

    public ResourceLocation getItemId() { return itemId; }
    public ItemStack getStack() { return stack; }
    public void setStack(ItemStack stack) { this.stack = Objects.requireNonNull(stack, "stack"); }
    public RegistryAccess getRegistries() { return context.registries(); }
    public long getRewardSeed() { return context.rewardSeed(); }
    public int getStackIndex() { return context.stackIndex(); }
    public ResourceLocation getPresetId() { return context.presetId(); }
    public RewardStackContext getContext() { return context; }
}
