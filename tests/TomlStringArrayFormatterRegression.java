// SPDX-License-Identifier: MPL-2.0

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 保护订单与野外站点配置的逐行排版、写入安全边界和热加载接线。 */
public final class TomlStringArrayFormatterRegression {
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String formatter = read(root, "src/main/java/cn/blockforge/generated/createareofreight/infrastructure/config/TomlStringArrayFormatter.java");
        String configs = read(root, "src/main/java/cn/blockforge/generated/createareofreight/infrastructure/config/ModConfigs.java");
        String bootstrap = read(root, "src/main/java/cn/blockforge/generated/createareofreight/bootstrap/ModBootstrap.java");
        String editor = read(root, "src/main/java/cn/blockforge/generated/createareofreight/admin/AdminOrderEditorService.java");

        require(formatter.contains("create_aerofreight-normal-order-templates-common.toml")
                        && formatter.contains("create_aerofreight-special-order-templates-common.toml")
                        && formatter.contains("create_aerofreight-wild-station-structures-common.toml")
                        && count(formatter, "\"orders\"") >= 2
                        && formatter.contains("\"structures\""),
                "格式化器必须只管理普通订单、特殊订单和野外站点字符串数组");
        require(formatter.contains("append(',').append(newline)")
                        && formatter.contains("rawStringValues")
                        && formatter.contains("if (current != '\"') return null")
                        && formatter.contains("source.substring(0, opening)")
                        && formatter.contains("source.substring(closing + 1)"),
                "格式化器必须逐行输出字符串条目，并在遇到不支持内容时保留原文及数组外注释");
        require(formatter.contains("StandardCopyOption.ATOMIC_MOVE")
                        && formatter.contains("StandardCopyOption.REPLACE_EXISTING")
                        && formatter.contains("path.startsWith(configRoot)"),
                "格式化器必须限制配置根目录并以原子替换方式写回");
        require(configs.contains("modBus.addListener(ModConfigs::onConfigLoading)")
                        && configs.contains("TomlStringArrayFormatter.formatLoadedFile")
                        && configs.contains("TomlStringArrayFormatter.formatManagedFiles()")
                        && bootstrap.contains("ModConfigs.register(modBus, modContainer)"),
                "配置首次加载和热加载都必须接入格式化器");
        require(editor.indexOf("atomicWrite(entry.getKey(), entry.getValue())")
                        < editor.indexOf("ModConfigs.reloadAll()"),
                "编辑器发布后必须通过统一热加载入口完成逐行格式化");
        System.out.println("TOML string array formatter regression checks passed.");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(relative), StandardCharsets.UTF_8);
    }

    private static int count(String text, String needle) {
        int result = 0;
        for (int index = 0; (index = text.indexOf(needle, index)) >= 0; index += needle.length()) result++;
        return result;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
