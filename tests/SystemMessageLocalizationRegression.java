// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.BuiltinFreightNames;
import cn.blockforge.generated.createareofreight.LocalizedMessages;
import cn.blockforge.generated.createareofreight.PlayerStationAnnouncementResultPayload;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.block.PlayerPlatformMenu;
import cn.blockforge.generated.createareofreight.block.PlayerDispatchStationMenu;
import cn.blockforge.generated.createareofreight.client.ui.OrderTitleBadges;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.FormattedCharSequence;

import java.nio.file.Files;
import java.nio.file.Path;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

/** Actual translatable components, diagnostic wire round trips and old platform-name metadata. No live worlds. */
public final class SystemMessageLocalizationRegression {
    public static void main(String[] args) throws Exception {
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Path root = Path.of(args[0]);
        JsonObject en = language(root, "en_us"), zh = language(root, "zh_cn");
        Language previous = Language.getInstance();
        try {
            inject(zh);
            String nested = LocalizedMessages.text("message.create_aerofreight.validation.general_entry", "通用奖励第 %s 条%s", 2,
                    LocalizedMessages.text("message.create_aerofreight.validation.preset_missing", "引用了不存在的数据组件预设：%s", "test:preset"));
            IllegalArgumentException failure = LocalizedMessages.failure(nested);
            require(failure.getMessage().contains("通用奖励"), "server logs must retain a readable error message");
            String diagnostic = LocalizedMessages.detail(failure);
            String accepted = LocalizedMessages.encode(Component.translatable("message.create_aerofreight.order_accepted",
                    BuiltinFreightNames.orderTypeComponent("普通"), "FRT-1", BuiltinFreightNames.cargoComponent("农产"), 2, 2, 3, 1500));
            inject(en);
            String acceptedEnglish = LocalizedMessages.component(accepted).getString();
            require(acceptedEnglish.contains("Normal") && acceptedEnglish.contains("Produce") && !hasHan(acceptedEnglish),
                    "server-built messages must resolve all built-in arguments in the client's language");
            String diagnosticEnglish = LocalizedMessages.component(diagnostic).getString();
            require(!hasHan(diagnosticEnglish) && diagnosticEnglish.contains("test:preset") && diagnosticEnglish.contains("2"),
                    "nested diagnostics must preserve arguments without leaking the server language");
            try {
                new cn.blockforge.generated.createareofreight.infrastructure.minecraft.StoredRewardStackPreset(
                        net.minecraft.resources.ResourceLocation.parse("test:empty"), net.minecraft.world.item.ItemStack.EMPTY);
                throw new AssertionError("empty preset should fail");
            } catch (IllegalArgumentException expected) {
                require(LocalizedMessages.component(LocalizedMessages.detail(expected)).getString().equals("Preset item must not be empty"),
                        "underlying preset errors must retain translation metadata through existing exception APIs");
            }
            require(BuiltinFreightNames.orderTypeComponent("长途").getString().equals("Long Haul")
                            && BuiltinFreightNames.orderTypeComponent("超距").getString().equals("Ultra-Long-Haul Order"),
                    "modifier order types must use the common translation path");
            require(Component.translatable("screen.create_aerofreight.route_map.title").getString().equals("Route Map")
                            && Component.translatable("screen.create_aerofreight.route_map.show_other_routes").getString()
                                    .equals("Show other players’ dedicated lines"),
                    "the map title and the dedicated line toggle must describe different features");
            require(BuiltinFreightNames.platformComponent("平台7", true).getString().equals("Platform 7")
                            && BuiltinFreightNames.platformComponent("平台7", false).getString().equals("平台7"),
                    "explicit custom names must remain literal even when they resemble a generated name");
            require(BuiltinFreightNames.stationComponent("野外配送站").getString().equals("Wilde Station")
                            && BuiltinFreightNames.stationComponent("自定义站点").getString().equals("自定义站点"),
                    "only built-in station labels may be translated");
            require(LocalizedMessages.component("第三方错误原文").getString().equals("第三方错误原文")
                            && LocalizedMessages.component("[[caf:broken]]").getString().equals("[[caf:broken]]"),
                    "literal and malformed third-party diagnostics must remain readable without crashing");
            String percentKey = "message.create_aerofreight.validation.structure_chance";
            String percentage = Component.translatable(percentKey, "station.nbt").getString();
            require(percentage.contains("100%") && !percentage.contains("%%") && percentage.contains("station.nbt"),
                    "literal percentage signs in translated validation messages must not break formatting");

            JsonObject third = en.deepCopy();
            third.addProperty("screen.create_aerofreight.order_type.normal", "Normal_FR");
            third.addProperty("freight.create_aerofreight.category.produce", "Produits_FR");
            third.addProperty("message.create_aerofreight.validation.general_entry", "Entrée %s : %s");
            third.addProperty("message.create_aerofreight.validation.preset_missing", "Préréglage absent : %s");
            third.addProperty("screen.create_aerofreight.order_badge.friend", "AMIS");
            third.addProperty("screen.create_aerofreight.order_badge.return", "RETOUR");
            inject(third);
            require(LocalizedMessages.component(accepted).getString().contains("Normal_FR")
                            && LocalizedMessages.component(accepted).getString().contains("Produits_FR")
                            && LocalizedMessages.component(diagnostic).getString().contains("Préréglage absent"),
                    "a third language/resource pack must override already-created nested messages without code changes");
            var layout = OrderTitleBadges.layout("FRT-1234567890".repeat(5), 150, true, true,
                    "AMIS", "RETOUR", text -> text.codePointCount(0, text.length()) * 6,
                    (text, budget) -> text.substring(0, Math.min(text.length(), budget / 6)));
            require(layout.returnX() >= layout.friendX() + 4 * 6 + 4 && layout.returnX() + 6 * 6 <= 150,
                    "resource-pack badge translations must reserve their actual width");
            var announcement = new PlayerStationAnnouncementResultPayload(false, diagnostic, "我的公告正文");
            var wire = Unpooled.buffer();
            try {
                PlayerStationAnnouncementResultPayload.STREAM_CODEC.encode(wire, announcement);
                var decoded = PlayerStationAnnouncementResultPayload.STREAM_CODEC.decode(wire);
                require(decoded.equals(announcement) && !wire.isReadable()
                                && LocalizedMessages.component(decoded.message()).getString().contains("Préréglage absent"),
                        "announcement wire data must preserve language-neutral diagnostics and literal player content");
            } finally { wire.release(); }
            testGroupMetadata();
            testGroupWire(PlayerPlatformMenu.class, true);
            testGroupWire(PlayerDispatchStationMenu.class, false);
            require(en.has("jei.create_aerofreight.order_machine.info"), "Order Machine JEI help must have an English translation");
            for (String key : zh.keySet()) require(en.has(key), "missing English translation: " + key);
        } finally { Language.inject(previous); }
        System.out.println("System message localization passed: locale-independent nested messages, resource-pack overrides and platform metadata/wire compatibility.");
    }

    private static void testGroupMetadata() throws Exception {
        Class<?> group = Class.forName(PlayerStationData.class.getName() + "$PlatformGroup");
        Method load = group.getDeclaredMethod("load", CompoundTag.class), save = group.getDeclaredMethod("save");
        load.setAccessible(true); save.setAccessible(true);
        var field = group.getDeclaredField("defaultName"); field.setAccessible(true);
        CompoundTag old = new CompoundTag(); old.putInt("Id", 1); old.putString("Name", "平台7");
        Object legacy = load.invoke(null, old);
        require(field.getBoolean(legacy), "legacy generated names must be recognized without changing their stored text");
        CompoundTag saved = (CompoundTag) save.invoke(legacy);
        require(saved.getString("Name").equals("平台7") && saved.getBoolean("DefaultName"), "saving must preserve the original name and add optional metadata");
        old.putBoolean("DefaultName", false);
        Object custom = load.invoke(null, old);
        require(!field.getBoolean(custom) && !((CompoundTag) save.invoke(custom)).getBoolean("DefaultName"),
                "an explicit user rename must survive persistence even when it looks generated");
        old.remove("DefaultName"); old.putString("Name", "我的平台");
        require(!field.getBoolean(load.invoke(null, old)), "legacy custom names must remain literal");
    }

    @SuppressWarnings("unchecked")
    private static void testGroupWire(Class<?> menu, boolean full) throws Exception {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            buffer.writeVarInt(1); buffer.writeVarInt(2); buffer.writeUtf("平台7", 24);
            if (full) { for (int i = 0; i < 4; i++) buffer.writeVarInt(i); buffer.writeBoolean(true); buffer.writeBoolean(false); }
            buffer.writeVarInt(5); buffer.writeBoolean(false);
            Method read = menu.getDeclaredMethod("readGroups", RegistryFriendlyByteBuf.class); read.setAccessible(true);
            List<PlayerStationData.GroupView> groups = (List<PlayerStationData.GroupView>) read.invoke(null, buffer);
            require(groups.size() == 1 && groups.getFirst().name().equals("平台7")
                            && !groups.getFirst().defaultName() && groups.getFirst().size() == 5 && !buffer.isReadable(),
                    "station menu snapshots must preserve custom/default flags and consume exactly one group record");
        } finally { buffer.release(); }
    }

    private static JsonObject language(Path root, String locale) throws Exception {
        return JsonParser.parseString(Files.readString(root.resolve("src/main/resources/assets/create_aerofreight/lang/" + locale + ".json"))).getAsJsonObject();
    }
    private static void inject(JsonObject translations) {
        Language.inject(new Language() {
            @Override public String getOrDefault(String key, String fallback) { return translations.has(key) ? translations.get(key).getAsString() : fallback; }
            @Override public boolean has(String key) { return translations.has(key); }
            @Override public boolean isDefaultRightToLeft() { return false; }
            @Override public FormattedCharSequence getVisualOrder(FormattedText text) { return FormattedCharSequence.EMPTY; }
        });
    }
    private static boolean hasHan(String value) { return value.codePoints().anyMatch(point -> point >= 0x4e00 && point <= 0x9fff); }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
