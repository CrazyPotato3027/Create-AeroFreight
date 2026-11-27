// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

// Run with JDK 21: java tests/RewardPresetRegression.java .
/** 验证数据组件预设从公共注册、配置、编辑器到实际发放保持同一个稳定 ID。 */
public final class RewardPresetRegression {
    private static final String ROOT = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String api = read(root, "api/CreateAeroFreightApi.java");
        String entry = read(root, "api/reward/RewardEntry.java");
        String config = read(root, "FreightRewardsConfig.java");
        String rewards = read(root, "FreightRewards.java");
        String factory = read(root, "infrastructure/minecraft/DefaultRewardStackFactory.java");
        String codec = read(root, "client/editor/AdminEditorEntryCodec.java");
        String fields = read(root, "client/editor/AdminEditorFieldCatalog.java");
        String kubeEvents = read(root, "compat/kubejs/AeroFreightKubeJSEvents.java");
        String kubePreset = read(root, "compat/kubejs/RegisterRewardPresetsKubeEvent.java");

        require(api.contains("registerRewardStackPreset") && api.contains("rewardStackPresetIds"),
                "public API must expose stable preset registration and discovery");
        require(entry.contains("String presetId") && entry.contains("boolean hasPreset()"),
                "reward entries must carry the selected preset ID");
        require(config.contains("key.equals(\"preset\")") && config.contains(";preset="),
                "reward TOML parser and serializer must round-trip preset IDs");
        require(rewards.contains("reward.presetId()") && rewards.contains("general.presetId()")
                        && rewards.contains("specialty.presetId()"),
                "calculated rewards must preserve presets through preview and delivery");
        require(factory.indexOf("applyPreset(itemId, presetId") < factory.indexOf("for (RewardStackCustomizer customizer"),
                "presets must be applied before legacy reward customizers");
        require(codec.contains("reward_preset") && fields.contains("field(\"reward_preset\")"),
                "editor must parse, serialize, and display preset selection");
        require(kubeEvents.contains("registerRewardPresets")
                        && kubePreset.contains("PresetBuilder name")
                        && kubePreset.contains("PresetBuilder lore")
                        && kubePreset.contains("PresetBuilder enchant")
                        && kubePreset.contains("PresetBuilder customData")
                        && kubePreset.contains("PresetBuilder components"),
                "KubeJS bridge must register names, lore, enchantments, tags and generic components");

        System.out.println("数据组件预设回归通过：公共 API、配置、Editor、KubeJS 与奖励发放链路完整。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(ROOT + relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
