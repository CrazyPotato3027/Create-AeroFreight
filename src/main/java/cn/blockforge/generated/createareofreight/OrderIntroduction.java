// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

/** 订单生成时固化的介绍快照；配置热加载只影响之后生成的订单。 */
public record OrderIntroduction(int schemaVersion, String templateId, String templateDisplayName,
                                String layout, String title,
                                String body, String commissionerId, String commissionerName,
                                String factionId, String factionName, String signature,
                                String avatar, int accentColor, int secondaryColor,
                                String destinationStationName, String destinationStationAnnouncement,
                                BuiltinIntroductionEnglish builtinEnglish,
                                BuiltinIntroductionTranslation builtinTranslation) {
    public static final int CURRENT_SCHEMA = 5;
    public static final OrderIntroduction EMPTY = new OrderIntroduction(CURRENT_SCHEMA, "", "", "mission_briefing",
            "", "", "", "", "", "", "", "", 0xD0A85C, 0x49636B, "", "");

    /** Retain the schema-4 constructor for integrations and previously saved English snapshots. */
    public OrderIntroduction(int schemaVersion, String templateId, String templateDisplayName,
                             String layout, String title, String body, String commissionerId,
                             String commissionerName, String factionId, String factionName,
                             String signature, String avatar, int accentColor, int secondaryColor,
                             String destinationStationName, String destinationStationAnnouncement,
                             BuiltinIntroductionEnglish builtinEnglish) {
        this(schemaVersion, templateId, templateDisplayName, layout, title, body, commissionerId,
                commissionerName, factionId, factionName, signature, avatar, accentColor, secondaryColor,
                destinationStationName, destinationStationAnnouncement, builtinEnglish, BuiltinIntroductionTranslation.EMPTY);
    }

    /** Keep the original schema-3 constructor available to existing integrations. */
    public OrderIntroduction(int schemaVersion, String templateId, String templateDisplayName,
                             String layout, String title, String body, String commissionerId,
                             String commissionerName, String factionId, String factionName,
                             String signature, String avatar, int accentColor, int secondaryColor,
                             String destinationStationName, String destinationStationAnnouncement) {
        this(schemaVersion, templateId, templateDisplayName, layout, title, body, commissionerId,
                commissionerName, factionId, factionName, signature, avatar, accentColor, secondaryColor,
                destinationStationName, destinationStationAnnouncement, BuiltinIntroductionEnglish.EMPTY);
    }

    public OrderIntroduction {
        templateId = clean(templateId, 64);
        templateDisplayName = clean(templateDisplayName, 128);
        layout = clean(layout, 64);
        title = clean(title, 256);
        body = clean(body, 4096);
        commissionerId = clean(commissionerId, 64);
        commissionerName = clean(commissionerName, 128);
        factionId = clean(factionId, 64);
        factionName = clean(factionName, 128);
        signature = clean(signature, 256);
        avatar = clean(avatar, 128);
        destinationStationName = clean(destinationStationName, 128);
        destinationStationAnnouncement = cleanCodePoints(destinationStationAnnouncement,
                PlayerStationAnnouncementConfig.ABSOLUTE_MAX_LENGTH);
        builtinEnglish = builtinEnglish == null ? BuiltinIntroductionEnglish.EMPTY : builtinEnglish;
        builtinTranslation = builtinTranslation == null ? BuiltinIntroductionTranslation.EMPTY : builtinTranslation;
        accentColor &= 0xFFFFFF;
        secondaryColor &= 0xFFFFFF;
    }

    /** 保留 schema 2 的完整构造签名，避免扩展模组重新编译前失去源代码兼容。 */
    public OrderIntroduction(int schemaVersion, String templateId, String templateDisplayName,
                             String layout, String title, String body, String commissionerId,
                             String commissionerName, String factionId, String factionName,
                             String signature, String avatar, int accentColor, int secondaryColor) {
        this(schemaVersion, templateId, templateDisplayName, layout, title, body, commissionerId,
                commissionerName, factionId, factionName, signature, avatar, accentColor, secondaryColor,
                "", "");
    }

    /** 保留旧构造签名，便于已编译的扩展模组迁移；缺少显示名称时使用样板 ID。 */
    public OrderIntroduction(int schemaVersion, String templateId, String layout, String title,
                             String body, String commissionerId, String commissionerName,
                             String factionId, String factionName, String signature,
                             String avatar, int accentColor, int secondaryColor) {
        this(schemaVersion, templateId, templateId, layout, title, body, commissionerId, commissionerName,
                factionId, factionName, signature, avatar, accentColor, secondaryColor, "", "");
    }

    public boolean isEmpty() {
        return body.isBlank() && title.isBlank();
    }

    public OrderIntroduction withTemplateDisplayName(String displayName) {
        String normalized = clean(displayName, 128);
        if (templateDisplayName.equals(normalized)) return this;
        return new OrderIntroduction(CURRENT_SCHEMA, templateId, normalized, layout, title, body,
                commissionerId, commissionerName, factionId, factionName, signature, avatar,
                accentColor, secondaryColor, destinationStationName, destinationStationAnnouncement);
    }

    public OrderIntroduction withDestinationStationAnnouncement(String stationName, String announcement) {
        return new OrderIntroduction(CURRENT_SCHEMA, templateId, templateDisplayName, layout, title, body,
                commissionerId, commissionerName, factionId, factionName, signature, avatar,
                accentColor, secondaryColor, stationName, announcement, builtinEnglish, builtinTranslation);
    }

    public OrderIntroduction withBuiltinEnglish(BuiltinIntroductionEnglish english) {
        return withTranslations(CURRENT_SCHEMA, english, builtinTranslation);
    }

    public OrderIntroduction withBuiltinTranslation(BuiltinIntroductionTranslation translation) {
        return withTranslations(CURRENT_SCHEMA, builtinEnglish, translation);
    }

    private OrderIntroduction withTranslations(int schema, BuiltinIntroductionEnglish english,
                                               BuiltinIntroductionTranslation translation) {
        return new OrderIntroduction(schema, templateId, templateDisplayName, layout, title, body,
                commissionerId, commissionerName, factionId, factionName, signature, avatar,
                accentColor, secondaryColor, destinationStationName, destinationStationAnnouncement, english, translation);
    }

    /** A display-only view: identity, appearance, avatar and player announcements stay untouched. */
    public OrderIntroduction englishView() {
        if (builtinEnglish.isEmpty()) return this;
        return new OrderIntroduction(CURRENT_SCHEMA, templateId, builtinEnglish.templateName(), layout,
                builtinEnglish.title(), builtinEnglish.body(), commissionerId, builtinEnglish.commissionerName(),
                factionId, builtinEnglish.factionName(), builtinEnglish.signature(), avatar, accentColor,
                secondaryColor, destinationStationName, destinationStationAnnouncement);
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(schemaVersion);
        buffer.writeUtf(templateId, 64);
        buffer.writeUtf(templateDisplayName, 128);
        buffer.writeUtf(layout, 64);
        buffer.writeUtf(title, 256);
        buffer.writeUtf(body, 4096);
        buffer.writeUtf(commissionerId, 64);
        buffer.writeUtf(commissionerName, 128);
        buffer.writeUtf(factionId, 64);
        buffer.writeUtf(factionName, 128);
        buffer.writeUtf(signature, 256);
        buffer.writeUtf(avatar, 128);
        buffer.writeInt(accentColor);
        buffer.writeInt(secondaryColor);
        buffer.writeUtf(destinationStationName, 128);
        buffer.writeUtf(destinationStationAnnouncement, 1_200);
        if (schemaVersion >= 4) builtinEnglish.write(buffer);
        if (schemaVersion >= 5) builtinTranslation.write(buffer);
    }

    public static OrderIntroduction read(FriendlyByteBuf buffer) {
        int schema = buffer.readVarInt();
        OrderIntroduction result = new OrderIntroduction(schema, buffer.readUtf(64), buffer.readUtf(128),
                buffer.readUtf(64), buffer.readUtf(256), buffer.readUtf(4096), buffer.readUtf(64), buffer.readUtf(128),
                buffer.readUtf(64), buffer.readUtf(128), buffer.readUtf(256), buffer.readUtf(128),
                buffer.readInt(), buffer.readInt(), buffer.readUtf(128), buffer.readUtf(1_200));
        BuiltinIntroductionEnglish english = schema >= 4 ? BuiltinIntroductionEnglish.read(buffer) : BuiltinIntroductionEnglish.EMPTY;
        BuiltinIntroductionTranslation translation = schema >= 5 ? BuiltinIntroductionTranslation.read(buffer) : BuiltinIntroductionTranslation.EMPTY;
        return result.withTranslations(schema, english, translation);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Schema", schemaVersion);
        tag.putString("Template", templateId);
        tag.putString("TemplateDisplayName", templateDisplayName);
        tag.putString("Layout", layout);
        tag.putString("Title", title);
        tag.putString("Body", body);
        tag.putString("CommissionerId", commissionerId);
        tag.putString("Commissioner", commissionerName);
        tag.putString("FactionId", factionId);
        tag.putString("Faction", factionName);
        tag.putString("Signature", signature);
        tag.putString("Avatar", avatar);
        tag.putInt("Accent", accentColor);
        tag.putInt("Secondary", secondaryColor);
        tag.putString("DestinationStationName", destinationStationName);
        tag.putString("DestinationStationAnnouncement", destinationStationAnnouncement);
        if (!builtinEnglish.isEmpty()) tag.put("BuiltinEnglish", builtinEnglish.save());
        if (!builtinTranslation.isEmpty()) tag.put("BuiltinTranslation", builtinTranslation.save());
        return tag;
    }

    public static OrderIntroduction load(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return EMPTY;
        String templateId = tag.getString("Template");
        String displayName = tag.contains("TemplateDisplayName") ? tag.getString("TemplateDisplayName") : "";
        return new OrderIntroduction(tag.getInt("Schema"), templateId, displayName, tag.getString("Layout"),
                tag.getString("Title"), tag.getString("Body"), tag.getString("CommissionerId"),
                tag.getString("Commissioner"), tag.getString("FactionId"), tag.getString("Faction"),
                tag.getString("Signature"), tag.getString("Avatar"), tag.getInt("Accent"),
                tag.getInt("Secondary"), tag.getString("DestinationStationName"),
                tag.getString("DestinationStationAnnouncement"),
                BuiltinIntroductionEnglish.load(tag.getCompound("BuiltinEnglish")),
                BuiltinIntroductionTranslation.load(tag.getCompound("BuiltinTranslation")));
    }

    private static String clean(String value, int maximum) {
        if (value == null) return "";
        String normalized = value.replace("\r\n", "\n").replace('\r', '\n');
        return normalized.length() <= maximum ? normalized : normalized.substring(0, maximum);
    }

    private static String cleanCodePoints(String value, int maximum) {
        String normalized = clean(value, Math.max(maximum * 4, maximum));
        int count = normalized.codePointCount(0, normalized.length());
        if (count <= maximum) return normalized;
        return normalized.substring(0, normalized.offsetByCodePoints(0, maximum));
    }
}
