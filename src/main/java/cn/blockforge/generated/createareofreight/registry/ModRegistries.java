// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.registry;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.block.NavigationChamberArmPoint;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 集中绑定模组的 DeferredRegister；具体注册对象暂时保留原有公开字段以维持兼容。 */
public final class ModRegistries {
    private static final DeferredRegister<ArmInteractionPointType> ARM_POINTS =
            DeferredRegister.create(CreateRegistries.ARM_INTERACTION_POINT_TYPE, GeneratedMod.MOD_ID);

    static {
        ARM_POINTS.register("navigation_chamber", NavigationChamberArmPoint.Type::new);
    }

    private ModRegistries() {}

    public static void register(IEventBus modBus) {
        PrivateRedstone.initialize();
        cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.aliases(GeneratedMod.BLOCKS);
        GeneratedMod.BLOCKS.register(modBus);
        cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.aliases(GeneratedMod.BLOCK_ENTITY_TYPES);
        GeneratedMod.BLOCK_ENTITY_TYPES.register(modBus);
        cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.aliases(GeneratedMod.ITEMS);
        GeneratedMod.ITEMS.register(modBus);
        cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.aliases(GeneratedMod.DATA_COMPONENT_TYPES);
        GeneratedMod.DATA_COMPONENT_TYPES.register(modBus);
        cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.aliases(GeneratedMod.NAVIGATION_TARGETS);
        GeneratedMod.NAVIGATION_TARGETS.register(modBus);
        ARM_POINTS.register(modBus);
        cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.aliases(GeneratedMod.MENUS);
        GeneratedMod.MENUS.register(modBus);
        cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.aliases(GeneratedMod.CREATIVE_TABS);
        GeneratedMod.CREATIVE_TABS.register(modBus);
        cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.aliases(GeneratedMod.STRUCTURE_TYPES);
        GeneratedMod.STRUCTURE_TYPES.register(modBus);
        cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.aliases(GeneratedMod.STRUCTURE_PIECES);
        GeneratedMod.STRUCTURE_PIECES.register(modBus);
    }
}
