// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.simulated;

import cn.blockforge.generated.createareofreight.CargoIndexService;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.index.SimTags;
import dev.simulated_team.simulated.network.packets.PlaceMergingGluePacket;
import foundry.veil.api.network.handler.ServerPacketContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 订单货物不允许被合并胶（黏液球）粘到其它 Sable 结构上。
 * 服务端在处理请求之前按未偏移的点击面两端各查一次，先点货物还是先点船都会被拦下。
 * 普通结构之间的粘合、货柜接口对接和牵引器抓取不经过此包，不受影响。
 */
@Mixin(value = PlaceMergingGluePacket.class, remap = false)
public abstract class PlaceMergingGlueMixin {
    @Inject(method = "handle", at = @At("HEAD"), cancellable = true)
    private void createAeroFreight$rejectCargoGlue(ServerPacketContext context, CallbackInfo callback) {
        PlaceMergingGluePacket packet = (PlaceMergingGluePacket) (Object) this;
        Level level = context.level();
        ServerPlayer player = context.player();
        ItemStack stack = player.getItemInHand(packet.hand());
        if (!stack.is(SimTags.Items.MERGING_GLUE)) return;
        // 与原逻辑一致：胶块落在点击面的相邻格，结构归属按该格判定。
        SubLevel parent = Sable.HELPER.getContaining(level,
                packet.parentPos().relative(packet.parentFacing()));
        SubLevel child = Sable.HELPER.getContaining(level,
                packet.childPos().relative(packet.childFacing()));
        if (parent == null || child == null) return;
        if (!CargoIndexService.isMarkedCargo(parent) && !CargoIndexService.isMarkedCargo(child)) return;
        player.displayClientMessage(
                Component.translatable("message.create_aerofreight.cargo_glue_blocked"), true);
        callback.cancel();
    }
}
