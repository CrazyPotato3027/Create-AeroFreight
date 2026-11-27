// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.simulated;

import cn.blockforge.generated.createareofreight.FreightCompassBindingSavedData;
import cn.blockforge.generated.createareofreight.item.FreightCompassItem;
import cn.blockforge.generated.createareofreight.item.FreightCompassTarget;
import dev.simulated_team.simulated.content.blocks.nav_table.NavTableBlockEntity;
import dev.simulated_team.simulated.content.blocks.nav_table.navigation_target.NavigationTarget;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/** 让 Simulated 导航台读取本模组自己的订单目标，不依赖磁石或玩家当前坐标。 */
public final class FreightCompassNavigationTarget implements NavigationTarget {
    @Override
    public Vec3 getTarget(NavTableBlockEntity table, ItemStack stack) {
        FreightCompassTarget target = FreightCompassItem.target(stack);
        // Simulated 的父类来自运行时 Create；经原版 BlockEntity 边界读取世界可避免额外打包 Create。
        Level level = ((BlockEntity) (Object) table).getLevel();
        if (target == null || level == null || !level.dimension().equals(target.destination().dimension())) {
            return null;
        }
        if (!level.isClientSide() && level.getServer() != null
                && !FreightCompassBindingSavedData.get(level.getServer()).isActive(target)) {
            return null;
        }
        return Vec3.atCenterOf(target.destination().pos());
    }
}
