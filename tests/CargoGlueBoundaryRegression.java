// SPDX-License-Identifier: MPL-2.0

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 保护合并胶拦截：货物结构不得被黏液球粘到其它 Sable 结构，且不误伤普通结构。 */
public final class CargoGlueBoundaryRegression {
    private CargoGlueBoundaryRegression() {
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String mixin = read(root,
                "src/main/java/cn/blockforge/generated/createareofreight/mixin/simulated/PlaceMergingGlueMixin.java");
        String mixins = read(root, "src/main/resources/create_aerofreight.mixins.json");
        String service = read(root, "src/main/java/cn/blockforge/generated/createareofreight/CargoIndexService.java");

        require(mixin.contains("@Mixin(value = PlaceMergingGluePacket.class, remap = false)"),
                "合并胶拦截必须挂在 Simulated 的 PlaceMergingGluePacket 上");
        require(mixin.contains("method = \"handle\"") && mixin.contains("at = @At(\"HEAD\")")
                        && mixin.contains("cancellable = true"),
                "拦截必须在服务端处理请求的 HEAD 处取消，避免留下胶块或统计");
        require(mixin.contains("packet.parentPos().relative(packet.parentFacing())")
                        && mixin.contains("packet.childPos().relative(packet.childFacing())"),
                "两端结构必须按点击面相邻格查询，与合并胶的实际落点一致");
        require(mixin.contains("CargoIndexService.isMarkedCargo(parent)")
                        && mixin.contains("CargoIndexService.isMarkedCargo(child)"),
                "两端都要检查货物标记，先点货物或先点船都必须被拦下");
        require(mixin.indexOf("CargoIndexService.isMarkedCargo") < mixin.indexOf("callback.cancel()"),
                "货物判定必须先于取消，普通结构之间的粘合不得被误伤");
        require(mixin.contains("stack.is(SimTags.Items.MERGING_GLUE)"),
                "只有合并胶（黏液球）请求进入货物判定");
        require(mixin.contains("player.displayClientMessage(")
                        && mixin.contains("message.create_aerofreight.cargo_glue_blocked"),
                "拒绝时必须提示玩家改用货柜接口");
        require(mixins.contains("\"simulated.PlaceMergingGlueMixin\""),
                "合并胶拦截必须注册进 mixin 配置");
        require(service.contains("public static boolean isMarkedCargo(SubLevel cargo)"),
                "兼容层必须能按 Sable 通用子世界类型查询货物标记");

        for (String language : new String[]{"en_us", "zh_cn", "zh_hk", "zh_tw"}) {
            String lang = read(root, "src/main/resources/assets/create_aerofreight/lang/" + language + ".json");
            require(lang.contains("\"message.create_aerofreight.cargo_glue_blocked\""),
                    "缺少 cargo_glue_blocked 本地化: " + language);
        }
        System.out.println("Cargo glue boundary regression checks passed.");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(relative), StandardCharsets.UTF_8);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
