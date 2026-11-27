// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

/** Legacy schema-4 English snapshot. Kept for old saves and integrations; new orders use client language keys. */
public record BuiltinIntroductionEnglish(String templateName, String title, String body,
                                          String commissionerName, String factionName, String signature) {
    public static final BuiltinIntroductionEnglish EMPTY = new BuiltinIntroductionEnglish("", "", "", "", "", "");

    public BuiltinIntroductionEnglish {
        templateName = bounded(templateName, 128);
        title = bounded(title, 256);
        body = bounded(body, 4096);
        commissionerName = bounded(commissionerName, 128);
        factionName = bounded(factionName, 128);
        signature = bounded(signature, 256);
    }

    public boolean isEmpty() { return body.isBlank() && title.isBlank(); }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeBoolean(!isEmpty());
        if (isEmpty()) return;
        buffer.writeUtf(templateName, 128);
        buffer.writeUtf(title, 256);
        buffer.writeUtf(body, 4096);
        buffer.writeUtf(commissionerName, 128);
        buffer.writeUtf(factionName, 128);
        buffer.writeUtf(signature, 256);
    }

    public static BuiltinIntroductionEnglish read(FriendlyByteBuf buffer) {
        return buffer.readBoolean() ? new BuiltinIntroductionEnglish(buffer.readUtf(128), buffer.readUtf(256),
                buffer.readUtf(4096), buffer.readUtf(128), buffer.readUtf(128), buffer.readUtf(256)) : EMPTY;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("TemplateName", templateName);
        tag.putString("Title", title);
        tag.putString("Body", body);
        tag.putString("Commissioner", commissionerName);
        tag.putString("Faction", factionName);
        tag.putString("Signature", signature);
        return tag;
    }

    public static BuiltinIntroductionEnglish load(CompoundTag tag) {
        return tag.isEmpty() ? EMPTY : new BuiltinIntroductionEnglish(tag.getString("TemplateName"),
                tag.getString("Title"), tag.getString("Body"), tag.getString("Commissioner"),
                tag.getString("Faction"), tag.getString("Signature"));
    }

    private static String bounded(String text, int limit) {
        if (text == null) return "";
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        return normalized.length() <= limit ? normalized : normalized.substring(0, limit);
    }
}
