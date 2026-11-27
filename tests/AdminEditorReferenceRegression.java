// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.admin.AdminEditorReferenceGraph;

import java.util.List;
import java.util.Map;

/** Covers reward-pool identity and reference cascade rules without starting Minecraft. */
public final class AdminEditorReferenceRegression {
    public static void main(String[] args) {
        List<String> definitions = List.of(
                AdminEditorReferenceGraph.encodePoolDefinition("门", "pool-a.toml"),
                AdminEditorReferenceGraph.encodePoolDefinition("机械", "machinery.toml"));
        Map<String, String> decoded = AdminEditorReferenceGraph.poolFilesById(definitions);
        require("pool-a.toml".equals(decoded.get("门")), "pool definition must retain its physical file");
        require("门".equals(AdminEditorReferenceGraph.poolIdForFile(definitions, "pool-a.toml")),
                "modifier reward-pool file must display its pool id");
        require("unknown.toml".equals(AdminEditorReferenceGraph.poolIdForFile(definitions, "unknown.toml")),
                "unresolved references must remain visible so the administrator can repair them");

        List<String> renamed = AdminEditorReferenceGraph.renamePoolDefinition(definitions, "门", "门与窗");
        require("pool-a.toml".equals(AdminEditorReferenceGraph.poolFilesById(renamed).get("门与窗")),
                "renaming a pool id must keep the stable file identity");
        require("门与窗".equals(AdminEditorReferenceGraph.poolIdForFile(renamed, "pool-a.toml")),
                "renamed pool must immediately display its new id without rewriting the modifier file reference");

        String order = "custom|cargo=建材|rewardPool=门|chance=1";
        String updated = AdminEditorReferenceGraph.replaceOrderRewardPool(order, "门", "门与窗");
        require(updated.contains("rewardPool=门与窗"), "order references must cascade on pool rename");
        require(AdminEditorReferenceGraph.orderUsesRewardPool(updated, "门与窗"),
                "renamed order reference must be discoverable by delete guards");

        String modifier = "易碎|score=-9|rewardPool=pool-a.toml";
        require(AdminEditorReferenceGraph.modifierUsesRewardPoolFile(modifier, "pool-a.toml"),
                "modifier references must be discoverable by delete guards");
        System.out.println("Admin editor reference regression checks passed.");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
