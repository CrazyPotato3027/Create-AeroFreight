// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.RewardPoolWeightsConfig;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Exercises actual pool selection, disabled/missing pools and malformed administrator input. */
public final class RewardPoolWeightsRegression {
    public static void main(String[] args) throws Exception {
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var defaults = RewardPoolWeightsConfig.defaults();
        Map<String, Double> expected = Map.of("农产", 12D, "畜产", 12D, "矿物", 12D, "建材", 12D,
                "下界", 8D, "末地", 8D, "机械", 10D, "熟食", 12D, "酒水", 12D, "稀有", 2D);
        Map<String, Integer> actual = new LinkedHashMap<>();
        for (int i = 0; i < 100; i++) {
            double unit = (i + 0.5D) / 100D;
            String selected = RewardPoolWeightsConfig.select(defaults, expected.keySet(), () -> unit);
            actual.merge(selected, 1, Integer::sum);
        }
        expected.forEach((id, count) -> require(actual.get(id) == count.intValue(), "default probability changed: " + id));

        var rows = List.of("custom|weight=3", "agriculture|weight=1", "disabled|weight=0", "removed|weight=1000000");
        var available = Set.of("custom", "agriculture", "disabled");
        require(RewardPoolWeightsConfig.select(rows, available, () -> 0.5D).equals("custom"), "custom pool must participate");
        require(RewardPoolWeightsConfig.select(rows, available, () -> 0.9D).equals("agriculture"), "relative weights must apply");
        require(RewardPoolWeightsConfig.select(rows, Set.of("disabled"), () -> 0D).equals("default"), "safe fallback must not select disabled pool");
        require(!RewardPoolWeightsConfig.hasEnabledPool(rows, Set.of("disabled")), "all-zero/missing candidates must fail validation");
        require(RewardPoolWeightsConfig.editorRows(rows, List.of("custom", "new_pool"))
                .equals(List.of("custom|weight=3.0", "new_pool|weight=0.0")), "new pools must start disabled; stale IDs stay out of the editor");
        for (String invalid : List.of("missing", "|weight=2", "a|weight=-1", "a|weight=NaN", "a|weight=Infinity", "a|weight=1000001", "a|weight=oops"))
            reject(() -> RewardPoolWeightsConfig.parse(invalid));
        reject(() -> RewardPoolWeightsConfig.weights(List.of("a|weight=1", "a|weight=2")));
        require(RewardPoolWeightsConfig.parse("decimal|weight=0.025").weight() == 0.025D, "decimal weights must work");
        editorSnapshotRoundTrip(rows);
        System.out.println("Reward pool weights regression passed.");
    }

    private static void editorSnapshotRoundTrip(List<String> rows) throws Exception {
        var type = cn.blockforge.generated.createareofreight.admin.AdminOrderEditorService.Snapshot.class;
        var fields = type.getRecordComponents();
        Object[] values = new Object[fields.length];
        for (int i = 0; i < fields.length; i++) {
            Class<?> fieldType = fields[i].getType();
            values[i] = fieldType == int.class ? 1 : fieldType == long.class ? 1L
                    : fieldType == double.class ? 1.0D : List.of();
            if (fields[i].getName().equals("rewardPoolWeights")) values[i] = rows;
        }
        var snapshot = type.getDeclaredConstructors()[0].newInstance(values);
        var encoded = cn.blockforge.generated.createareofreight.admin.AdminOrderEditorService.encode(
                (cn.blockforge.generated.createareofreight.admin.AdminOrderEditorService.Snapshot) snapshot);
        require(cn.blockforge.generated.createareofreight.admin.AdminOrderEditorService.readList(encoded, "rewardPoolWeights").equals(rows),
                "publishing must preserve exact pool IDs and weights");
        var access = net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(net.minecraft.core.registries.BuiltInRegistries.REGISTRY);
        var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), access);
        try {
            Class<?> menu = cn.blockforge.generated.createareofreight.admin.AdminOrderEditorMenu.class;
            var write = menu.getDeclaredMethod("writeSnapshot", net.minecraft.network.RegistryFriendlyByteBuf.class, type);
            var read = menu.getDeclaredMethod("readSnapshot", net.minecraft.network.RegistryFriendlyByteBuf.class);
            write.setAccessible(true); read.setAccessible(true);
            write.invoke(null, buffer, snapshot);
            var decoded = (cn.blockforge.generated.createareofreight.admin.AdminOrderEditorService.Snapshot) read.invoke(null, buffer);
            require(decoded.rewardPoolWeights().equals(rows) && buffer.readableBytes() == 0,
                    "server-to-client editor snapshots must retain all weights and consume the complete packet");
        } finally { buffer.release(); }
    }

    private static void reject(Runnable action) {
        try { action.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("invalid configuration was accepted");
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
