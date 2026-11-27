// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.client.ui.AdaptiveButtons;
import cn.blockforge.generated.createareofreight.client.XaeroWaypointBridge;
import cn.blockforge.generated.createareofreight.WaypointSyncPayload;
import cn.blockforge.generated.createareofreight.client.ui.OrderTypeDisplay;
import cn.blockforge.generated.createareofreight.client.ui.WidgetClipBounds;
import cn.blockforge.generated.createareofreight.BuiltinFreightNames;
import cn.blockforge.generated.createareofreight.client.ui.DefaultFreightDisplay;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

/** Exercise actual locale switching and widget construction without launching a game window. */
public final class UiLocalizationRegression {
    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        Language previous = Language.getInstance();
        try {
            checkLanguage(root, "en_us", "Normal", "Express");
            checkLanguage(root, "zh_cn", "普通", "快递");
            checkLanguage(root, "en_us", "Normal", "Express");
        } finally {
            Language.inject(previous);
        }

        var clicks = new AtomicInteger();
        var tooltip = Tooltip.create(Component.literal("Full English label"));
        var button = AdaptiveButtons.builder(Component.literal("Very long English button label"), b -> clicks.incrementAndGet())
                .bounds(196, 34, 44, 20).tooltip(tooltip).build();
        require(button.getX() == 196 && button.getY() == 34 && button.getWidth() == 44 && button.getHeight() == 20,
                "adaptive text must not change the button's clickable bounds");
        require(button.getTooltip() == tooltip, "the standard builder must retain its tooltip");
        button.onPress();
        require(clicks.get() == 1, "changing the renderer must preserve the original click callback");

        // Long-button clipping must use physical GUI coordinates at every screen size.
        for (float scale : new float[]{0.35F, 0.5F, 0.75F, 1.0F}) {
            Matrix4f pose = new Matrix4f().scale(scale, scale, 1).translate(17, 11, 0);
            WidgetClipBounds clip = WidgetClipBounds.transformed(pose, 199, 34, 237, 54);
            for (Vector3f point : new Vector3f[]{new Vector3f(199, 34, 0), new Vector3f(236.5F, 53.5F, 0)}) {
                point.mulPosition(pose);
                require(point.x >= clip.left() && point.x < clip.right() && point.y >= clip.top() && point.y < clip.bottom(),
                        "a scaled button's visible label must remain inside its clipping rectangle");
            }
            if (scale == 0.35F) require(clip.right() < 199,
                    "the small-window case must reproduce the old untransformed-clip failure");
        }
        System.out.println("UI localization regression passed: locale switching, button actions and scaled clipping.");
    }

    private static void checkLanguage(Path root, String locale, String normal, String express) throws Exception {
        JsonObject translations = JsonParser.parseString(Files.readString(root.resolve(
                "src/main/resources/assets/create_aerofreight/lang/" + locale + ".json"))).getAsJsonObject();
        Language.inject(new Language() {
            @Override public String getOrDefault(String key, String fallback) {
                return translations.has(key) ? translations.get(key).getAsString() : fallback;
            }
            @Override public boolean has(String key) { return translations.has(key); }
            @Override public boolean isDefaultRightToLeft() { return false; }
            @Override public FormattedCharSequence getVisualOrder(FormattedText text) { return FormattedCharSequence.EMPTY; }
        });
        require(OrderTypeDisplay.text("普通").equals(normal) && OrderTypeDisplay.text("Normal").equals(normal),
                "normal order names must follow the current client language");
        require(OrderTypeDisplay.text("快递").equals(express) && OrderTypeDisplay.text("express").equals(express),
                "express order names must follow the current client language");
        require(OrderTypeDisplay.text("My custom type").equals("My custom type"), "custom type names must remain unchanged");
        require(Component.translatable("screen.create_aerofreight.create_waypoint").getString()
                        .equals(locale.equals("en_us") ? "Waypoint" : "创建路径点"),
                "the waypoint button must use the short localized label");
        var freightType = XaeroWaypointBridge.class.getDeclaredMethod("freightType", WaypointSyncPayload.class);
        var waypointName = XaeroWaypointBridge.class.getDeclaredMethod("waypointName", String.class, String.class);
        var matchesName = XaeroWaypointBridge.class.getDeclaredMethod("isOrderWaypointName", String.class, String.class);
        freightType.setAccessible(true);
        waypointName.setAccessible(true);
        matchesName.setAccessible(true);
        for (String type : new String[]{"普通", "快递", "Normal", "Express"}) {
            CompoundTag data = new CompoundTag();
            data.putString("Type", type);
            String initials = (String) freightType.invoke(null, new WaypointSyncPayload(data));
            String expected = type.equals("快递") || type.equals("Express") ? express : normal;
            require(initials.equals(expected) && waypointName.invoke(null, "FRT-1", initials).equals(expected + "FRT-1"),
                    "waypoint names and initials must follow the client language");
        }
        for (String prefix : new String[]{"普通", "快递", "Normal", "Express", "长途", "专线", "generated_mod_order_"}) {
            require((boolean) matchesName.invoke(null, prefix + "FRT-1", "FRT-1")
                            && !(boolean) matchesName.invoke(null, prefix + "FRT-10", "FRT-1"),
                    "waypoint cleanup must recognize both languages without deleting another order");
        }
        for (String type : new String[]{"普通", "Normal"}) {
            require(OrderTypeDisplay.component(type).getString().equals(normal)
                            && OrderTypeDisplay.component(type).getStyle().getColor().getValue() == 0xFFFFFF,
                    "normal station labels must remain white in every language");
        }
        for (String type : new String[]{"快递", "Express"}) {
            require(OrderTypeDisplay.component(type).getString().equals(express)
                            && OrderTypeDisplay.component(type).getStyle().getColor().getValue() == 0x9ED8A6,
                    "express station labels must remain light green in every language");
        }
        Component title = Component.literal("FRT-1  ").append(OrderTypeDisplay.component("express"));
        require(title.getStyle().getColor() == null && title.getSiblings().getFirst().getStyle().getColor().getValue() == 0x9ED8A6,
                "type color must not leak into the order number or following badges");
        require(BuiltinFreightNames.cargoComponent("农产").getString().equals(locale.equals("en_us") ? "Produce" : "农产")
                        && DefaultFreightDisplay.pool("default").equals(locale.equals("en_us") ? "Default" : "默认"),
                "built-in category and reward pool labels must follow the current client language");
        require(DefaultFreightDisplay.pool("服务器奖励池").equals("服务器奖励池")
                        && DefaultFreightDisplay.cargo("Custom cargo").equals("Custom cargo"),
                "administrator-defined names must not be interpreted as translation keys");
        require(!locale.equals("en_us") || DefaultFreightDisplay.option("农产").equals("Produce [农产]"),
                "editor labels must retain the persistent identifier alongside its English display name");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
