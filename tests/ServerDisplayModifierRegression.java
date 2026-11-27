// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.ModifierOrderConfig;
import cn.blockforge.generated.createareofreight.api.CreateAeroFreightApi;
import cn.blockforge.generated.createareofreight.api.modifier.ModifierCategory;
import cn.blockforge.generated.createareofreight.api.modifier.ModifierDefinition;
import cn.blockforge.generated.createareofreight.compat.kubejs.RegisterModifiersKubeEvent;
import cn.blockforge.generated.createareofreight.modifier.ModifierCatalog;
import cn.blockforge.generated.createareofreight.modifier.ModifierOrderSnapshot;
import com.electronwill.nightconfig.core.CommentedConfig;
import dev.latvian.mods.rhino.ContextFactory;
import dev.latvian.mods.rhino.ScriptableObject;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** 服务端专有词条、默认值、热加载和互斥词条的显示解析必须使用给定目录。 */
public final class ServerDisplayModifierRegression {
    public static void main(String[] args) throws Exception {
        var diameter = definition("server:diameter", ModifierCategory.DIAMETER, 10, "5");
        var fallbackLength = definition("server:default_length", ModifierCategory.LENGTH, 90, "11");
        var firstPool = definition("server:first_pool", ModifierCategory.REWARD_POOL, 3, "旧奖励池");
        var secondPool = definition("server:second_pool", ModifierCategory.REWARD_POOL, 7, "新奖励池");
        var defaults = Map.of(ModifierCategory.LENGTH, fallbackLength.id());
        var definitions = List.of(diameter, fallbackLength, firstPool, secondPool);
        var selected = List.of(diameter.id(), firstPool.id(), secondPool.id(), secondPool.id(), "client:unknown");
        var resolved = ModifierOrderSnapshot.resolveAttributes(selected, definitions, defaults);
        require(resolved.width() == 5 && resolved.height() == 5 && resolved.length() == 11,
                "服务端自定义尺寸和默认长度必须生效");
        require(resolved.rewardPool().equals("新奖励池") && resolved.score() == 17,
                "同类词条只计算最后一项，重复 ID 与未知 ID 不得增加评分，未选默认项也不增加评分");
        require(resolved.rewardScalePercent() == 117, "奖励倍率必须保持既有算法");
        var changed = definition("server:second_pool", ModifierCategory.REWARD_POOL, -25, "热加载后的奖励池");
        var reloaded = ModifierOrderSnapshot.resolveAttributes(selected,
                List.of(diameter, fallbackLength, firstPool, changed), defaults);
        require(reloaded.rewardPool().equals("热加载后的奖励池") && reloaded.score() == -15,
                "同一票券必须按新的服务端目录更新显示");
        require(ModifierOrderSnapshot.resolveAttributes(List.of(), List.of(), Map.of()).width() == 2,
                "空目录必须保留安全默认值");
        checkCustomModifiers();
        System.out.println("Server display modifier regression checks passed.");
    }

    private static void checkCustomModifiers() throws ReflectiveOperationException {
        var config = CommentedConfig.inMemory();
        config.set("rewardPoolModifiers", List.of());
        ModifierOrderConfig.SPEC.correct(config);
        var loadedConfig = Class.forName("net.neoforged.fml.config.LoadedConfig")
                .getDeclaredConstructor(CommentedConfig.class, Path.class, ModConfig.class);
        loadedConfig.setAccessible(true);
        ModifierOrderConfig.SPEC.acceptConfig((IConfigSpec.ILoadedConfig) loadedConfig.newInstance(config, null, null));

        var sharedGroup = ResourceLocation.parse("example:handling");
        var first = new ModifierDefinition("example:first", ModifierCategory.CUSTOM,
                "literal:First", "literal:Effect", 20, "first", sharedGroup);
        CreateAeroFreightApi.registerModifier(first, false);
        var rhino = new ContextFactory().enter();
        var scope = rhino.initStandardObjects();
        ScriptableObject.putProperty(scope, "event", rhino.javaToJS(new RegisterModifiersKubeEvent(), scope), rhino);
        rhino.evaluateString(scope, """
                event.register('other:replacement', 'custom', 'literal:Replacement', 'literal:Effect', 30, 'next', false, 'example:handling');
                event.register('other:separate', 'custom', 'literal:Separate subgroup', 'literal:Effect', 4, 'separate', false, 'other:handling');
                event.register('other:free', 'custom', 'literal:Independent', 'literal:Effect', 2, 'free');
                event.register('example:free', 'custom', 'literal:Independent', 'literal:Effect', 3, 'free', false);
                """, "startup_scripts/test_modifiers.js", 1, null);

        String diameter = "create_aerofreight:dimension/diameter_wide";
        String replacement = "other:replacement";
        String separate = "other:separate";
        String oldTicket = "v1|1|" + diameter;
        var legacy = ModifierOrderSnapshot.decode(oldTicket);
        require(legacy.confirmed() && legacy.attributes().width() == 3 && legacy.encode().equals(oldTicket),
                "旧票券必须保留既有尺寸、确认状态和编码");
        var selected = ModifierOrderSnapshot.empty().toggle(diameter).toggle(first.id())
                .toggle("example:free").toggle("other:free").toggle(separate);
        require(selected.canToggle(replacement), "已选同组词条时必须可以切换");
        selected = selected.toggle(replacement);
        require(!selected.selectedIds().contains(first.id()) && selected.selectedIds().size() == 5,
                "不同模组同组替换，异组和无分组的选项可以同时保留");
        require(selected.attributes().width() == 3 && selected.attributes().score() == 51
                        && selected.attributes().rewardScalePercent() == 151,
                "内置词条和每条有效的自定义词条各计分一次");
        require(selected.toggle(replacement).selectedIds().size() == 4,
                "取消一个词条不能清除其它自定义项");
        require(ModifierOrderSnapshot.decode(selected.confirm().encode()).equals(selected.confirm()),
                "新票券必须沿用 v1 编码并保留同组替换后的选择");
        for (int i = 0; i < 8; i++) {
            var option = definition("example:optional_" + i, ModifierCategory.CUSTOM, 1, "option");
            CreateAeroFreightApi.registerModifier(option, false);
            selected = selected.toggle(option.id());
        }
        require(ModifierOrderSnapshot.decode(selected.confirm().encode()).selectedIds().size() == 13
                        && selected.attributes().score() == 59,
                "多选超过九项后必须完整保存和计分");

        List<String> scripted = List.of(first.id(), replacement, replacement, separate, "absent:unknown");
        var definitions = CreateAeroFreightApi.modifierDefinitions();
        require(ModifierCatalog.selectedDefinitions(scripted, definitions).stream().map(ModifierDefinition::id).toList()
                        .equals(List.of(replacement, separate))
                        && ModifierOrderSnapshot.resolveAttributes(scripted, definitions, Map.of()).score() == 34,
                "脚本手写的同组词条以最后一项为准，显示和计分使用同一套规则");
        var big = definition("other:big", ModifierCategory.CUSTOM, Integer.MAX_VALUE, "big");
        var bigger = definition("example:big", ModifierCategory.CUSTOM, Integer.MAX_VALUE, "big");
        require(ModifierOrderSnapshot.resolveAttributes(List.of(big.id(), bigger.id()), List.of(big, bigger), Map.of())
                        .rewardScalePercent() == 300,
                "大量自定义分数不能整数溢出，也不能超出原有奖励倍率范围");
    }

    private static ModifierDefinition definition(String id, ModifierCategory category, int score, String value) {
        return new ModifierDefinition(id, category, "literal:名称", "literal:说明", score, value);
    }
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
