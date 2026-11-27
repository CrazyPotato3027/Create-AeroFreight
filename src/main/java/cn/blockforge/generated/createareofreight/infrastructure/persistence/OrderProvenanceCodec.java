// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.persistence;

import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Centralizes stable template identity persistence and migration from pre-provenance orders. */
public final class OrderProvenanceCodec {
    private OrderProvenanceCodec() {
    }

    public record Provenance(String templateId, OrderTemplateSource source, int dataVersion) {
    }

    public static void write(CompoundTag tag, String templateId, OrderTemplateSource source) {
        FreightDataVersions.requireSupportedOrder(tag, "Order write");
        tag.putInt(FreightPersistenceSchema.ORDER_DATA_VERSION, FreightDataVersions.CURRENT_ORDER);
        if (templateId != null && !templateId.isBlank())
            tag.putString(FreightPersistenceSchema.ORDER_TEMPLATE_ID, templateId);
        tag.putString(FreightPersistenceSchema.ORDER_TEMPLATE_SOURCE, (source == null
                ? OrderTemplateSource.UNKNOWN : source).serializedName());
    }

    public static Provenance read(CompoundTag tag, String modifierData) {
        int version = FreightDataVersions.requireSupportedOrder(tag, "Order " + tag.getString("Id"));
        String templateId = tag.contains(FreightPersistenceSchema.ORDER_TEMPLATE_ID, Tag.TAG_STRING)
                ? tag.getString(FreightPersistenceSchema.ORDER_TEMPLATE_ID) : "";
        OrderTemplateSource source = tag.contains(FreightPersistenceSchema.ORDER_TEMPLATE_SOURCE, Tag.TAG_STRING)
                ? OrderTemplateSource.fromSerializedName(tag.getString(FreightPersistenceSchema.ORDER_TEMPLATE_SOURCE))
                : modifierData == null || modifierData.isBlank()
                ? OrderTemplateSource.UNKNOWN : OrderTemplateSource.MODIFIER;
        return new Provenance(templateId, source, version);
    }
}
