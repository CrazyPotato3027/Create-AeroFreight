// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.FreightDataVersions;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.OrderProvenanceCodec;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Runtime-backed checks for NBT compatibility; compiled only for the GameTest server. */
@GameTestHolder("create_aerofreight")
@PrefixGameTestTemplate(false)
public final class FreightPersistenceGameTests {
    private FreightPersistenceGameTests() {
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void provenanceRoundTrip(GameTestHelper helper) {
        CompoundTag tag = new CompoundTag();
        OrderProvenanceCodec.write(tag, "normal_heavy", OrderTemplateSource.NORMAL);
        OrderProvenanceCodec.Provenance decoded = OrderProvenanceCodec.read(tag, "");
        helper.assertValueEqual(decoded.templateId(), "normal_heavy", "template id must round-trip");
        helper.assertValueEqual(decoded.source(), OrderTemplateSource.NORMAL, "template source must round-trip");
        helper.assertValueEqual(decoded.dataVersion(), FreightDataVersions.CURRENT_ORDER,
                "order data version must round-trip");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void legacyOrdersUseSafeSourceFallback(GameTestHelper helper) {
        OrderProvenanceCodec.Provenance ordinary = OrderProvenanceCodec.read(new CompoundTag(), "");
        OrderProvenanceCodec.Provenance modifier = OrderProvenanceCodec.read(new CompoundTag(), "legacy_modifier");
        helper.assertValueEqual(ordinary.source(), OrderTemplateSource.UNKNOWN,
                "old ordinary orders cannot invent a template source");
        helper.assertValueEqual(modifier.source(), OrderTemplateSource.MODIFIER,
                "old modifier orders must retain their detectable source");
        helper.assertValueEqual(ordinary.dataVersion(), 0, "old orders without a marker must report version zero");
        helper.succeed();
    }
}
