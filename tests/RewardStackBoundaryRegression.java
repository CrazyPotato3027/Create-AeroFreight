// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

// Run with JDK 21: java tests/RewardStackBoundaryRegression.java .
/** 验证奖励预览与发放通过同一个可扩展物品构造边界。 */
public final class RewardStackBoundaryRegression {
    private static final String PACKAGE_PATH = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String factoryContract = read(root, "application/reward/RewardStackFactory.java");
        String customizerContract = read(root, "api/reward/RewardStackCustomizer.java");
        String factory = read(root, "infrastructure/minecraft/DefaultRewardStackFactory.java");
        String services = read(root, "bootstrap/RewardServices.java");
        String rewards = read(root, "FreightRewards.java");
        String station = read(root, "block/DispatchStationBlock.java");
        String book = read(root, "compat/reward/EnchantedBookRewardCustomizer.java");
        String tavern = read(root, "compat/reward/KaleidoscopeTavernRewardCustomizer.java");

        require(factoryContract.contains("void register(RewardStackCustomizer customizer)")
                        && factoryContract.contains("ItemStack preview(")
                        && factoryContract.contains("List<ItemStack> delivery("),
                "stack factory must expose registration, preview and delivery operations");
        require(customizerContract.contains("interface RewardStackCustomizer")
                        && customizerContract.contains("boolean supports(ResourceLocation itemId)")
                        && customizerContract.contains("ItemStack customize("),
                "special item behavior must use a dedicated customizer contract");
        require(factory.contains("CopyOnWriteArrayList")
                        && factory.contains("sizingStack.getMaxStackSize()")
                        && factory.contains("stackIndex++")
                        && factory.contains("customizer.supports(itemId)"),
                "default factory must safely register decorators and split delivery stacks");

        require(services.contains("RewardStackFactory STACKS")
                        && services.contains("stacks.register(new EnchantedBookRewardCustomizer())")
                        && services.contains("stacks.register(new KaleidoscopeTavernRewardCustomizer())"),
                "reward composition root must register both existing special-item handlers");
        require(rewards.contains("RewardServices.stacks().preview(")
                        && !rewards.contains("Enchantments.")
                        && !rewards.contains("kaleidoscope_tavern"),
                "reward calculation must delegate preview construction without concrete integrations");
        require(station.contains("RewardServices.stacks().delivery(")
                        && station.contains("player.addItem(stack);")
                        && station.contains("if (!stack.isEmpty())")
                        && station.contains("player.drop(stack, false);")
                        && !station.contains("createRewardBook(")
                        && !station.contains("createItemReward("),
                "delivery must use the same stack factory as previews and drop inventory overflow at the player");

        require(book.contains("(context.rewardSeed() + context.stackIndex()) ^ SEED_SALT")
                        && book.contains("enchanted.setCount(stack.getCount())"),
                "enchanted books must preserve deterministic per-book selection and preview counts");
        require(tavern.contains("COMMON_BREW_LEVEL = 3")
                        && tavern.contains("stack.set(brewLevel, COMMON_BREW_LEVEL)"),
                "Tavern drinks must retain common quality metadata");

        System.out.println("奖励物品边界回归通过：预览、发放、附魔书和酒馆品质共享可注册构造流程。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(PACKAGE_PATH + relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
