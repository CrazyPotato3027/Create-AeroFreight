# Build from source / 从源码构建

This repository starts at AeroFreight 1.2.0 for Minecraft Java Edition 1.21.1 and NeoForge.

## English

1. Install a JDK 21 and Python 3.11 or later.
2. Run `python scripts/setup-reference.py` from the checkout root. It downloads the pinned upstream archives from Modrinth and the KubeJS Maven repository, verifies SHA-256, and extracts any required nested libraries to `libs/reference/`. If you already downloaded the archives, use `python scripts/setup-reference.py --from-dir /path/to/archives`.
3. Run `./gradlew assemble validateBundledApiDocumentation validateBundledReadme validateJsonResources`. On Windows use `.\gradlew.bat`. Gradle fetches the Minecraft and NeoForge development inputs on the first build and copies the required reference textures into the output. The primary JAR is `build/libs/CreateAeroFreight-1.2.0.jar`.

The compile-time input versions are locked independently of the runtime version ranges in the mod metadata. When testing in Minecraft, install compatible runtime mods in a separate test instance.

## 中文

1. 安装 JDK 21 和 Python 3.11 或更高版本。
2. 在工程根目录执行 `python scripts/setup-reference.py`。脚本从 Modrinth 和 KubeJS Maven 获取固定版本、校验 SHA-256，并将所需的内嵌库解包到 `libs/reference/`。若已经下载好上游文件，可用 `--from-dir` 指定其目录。
3. 执行 `./gradlew assemble validateBundledApiDocumentation validateBundledReadme validateJsonResources`。Windows 下使用 `.\gradlew.bat`。首次构建会获取 Minecraft 和 NeoForge 开发依赖，并在打包时导入所需的参考贴图。JAR 生成于 `build/libs/CreateAeroFreight-1.2.0.jar`。

构建锁定的版本用于编译。运行游戏时使用模组元数据声明的兼容依赖，并建议使用单独的测试实例。
