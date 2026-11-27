// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.jei;

import cn.blockforge.generated.createareofreight.client.ServerDisplayState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * JEI 展示的装货机配方数据：一种可输入物品、它单件增加的装货进度，以及填满所需的总进度。
 * 由服务端下发的装货机展示快照生成，不读取客户端的装货机配置。
 */
public final class PackingMachineRecipeInfo {
    private final ItemStack input;
    private int progressPerItem;
    private int targetScore;

    public PackingMachineRecipeInfo(ItemStack input, int progressPerItem, int targetScore) {
        this.input = input;
        update(progressPerItem, targetScore);
    }

    public ItemStack input() { return input; }
    public int progressPerItem() { return progressPerItem; }
    public int targetScore() { return targetScore; }

    /** JEI 没有删除配方接口；复用对象更新，避免热加载不断堆积旧配方。 */
    public void update(int progressPerItem, int targetScore) {
        this.progressPerItem = Math.max(1, progressPerItem);
        this.targetScore = Math.max(1, targetScore);
    }
    /** 产出 1 个打包货物大约需要投入的件数（向上取整）。 */
    public int requiredCount() {
        return (int) (((long) targetScore + progressPerItem - 1) / progressPerItem);
    }

    /** 按当前会话快照生成配方；尚未同步时不展示本地猜测的配方。 */
    public static List<PackingMachineRecipeInfo> fromSnapshot() {
        var display = ServerDisplayState.current();
        if (display == null) return List.of();
        int target = display.packingTarget();
        List<PackingMachineRecipeInfo> recipes = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Integer> entry : display.packing().entrySet()) {
            int value = entry.getValue();
            if (value <= 0) continue;
            var item = BuiltInRegistries.ITEM.getOptional(entry.getKey());
            if (item.isEmpty() || item.get() == Items.AIR) continue;
            recipes.add(new PackingMachineRecipeInfo(new ItemStack(item.get()), value, target));
        }
        recipes.sort(Comparator.comparingInt((PackingMachineRecipeInfo recipe) -> -recipe.progressPerItem)
                .thenComparing(recipe -> BuiltInRegistries.ITEM.getKey(recipe.input().getItem())));
        return recipes;
    }
}
