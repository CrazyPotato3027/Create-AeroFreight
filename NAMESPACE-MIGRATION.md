# Namespace migration / 命名空间迁移说明

Version: 1.0.1. The namespace migration implementation is integrated into the main project. Previous release JARs and the isolated migration source remain archived.

## Installation
Use a separate Minecraft instance and copies of the old world and config directory. Remove the old JAR from this test instance, install only this migration JAR, and update both client and server. The metadata explicitly rejects simultaneous installation with create_areofreight.

## Data handling
- Commands use only /create_aerofreight; the old /create_areofreight command prefix is not registered. Update commands in existing scripts and retained configuration comments manually.
- Current registration/resource/config names use create_aerofreight. Java package names remain unchanged to preserve extension class names.
- Static registries have old-to-new aliases. Dynamic registry aliases are installed before levels load. Chunk and item serialization writes canonical new IDs as their data is loaded and saved; unloaded chunks and offline players are not force-loaded.
- Current builds load TOML filenames using `create_aerofreight`. The old `create_areofreight` TOML filenames were migrated in earlier releases. Existing files and backups under `config/migration-backups/namespace-v1` can be consulted manually. Existing old item IDs in current config files remain readable through aliases.
- Before levels load, legacy SavedData files such as the cargo index, compass bindings and station-like cooldowns are copied to their corrected filenames when the destination is missing. Existing destination files take precedence without a content comparison. Migration preserves the original files and backups. Station-network storage names without the misspelling stay unchanged.
- Cargo UUIDs, order IDs, player ownership, timestamps, counts and order introductions are retained. Old translation keys and legacy resource entrypoints remain available.
- External old cargo/station NBT palettes are accepted; station/platform metadata lookup recognizes old IDs. Old Sable respawn-grace ticket types remain readable and are expired alongside the new type. Sable region storage is not bulk rewritten.
- Config values may still contain old identifiers until edited/serialized. Backups and compatibility constants intentionally contain the old spelling.

## Verification and limits
Automated tests exercise actual registry aliases, canonical registry serialization, BlockState decoding (the codec family used by Voxy), legacy item decoding, repeated SavedData migration and UUID preservation. A Voxy session with its real persistent cache and a live Sable multiplayer world still requires manual testing. Alias codec tests do not establish that every third-party string comparison or mod-ID dependency supports migration.

Old resource packs and datapacks may require path updates; old addon dependency declarations may require changes even though Java package names were retained. This is not a universal third-party migration tool. Do not delete Sable storage or Voxy caches as part of automatic migration.

## 中文说明
命名空间迁移实现已合并到正常模组源码，版本为 1.0.1。旧版发布包与隔离测试版源码继续归档保留。升级前应备份存档和配置，并先在副本中验证。旧版与本版不得同时安装，联机两端必须更新。

新注册名、指令与配置文件名统一为 create_aerofreight；通过注册别名兼容旧方块、物品、方块实体、数据组件、导航与显示源等。旧区块、容器、离线玩家与 Sable 物理体按正常加载/保存逐步更新，不强制扫描或加载整个世界。

指令仅保留 /create_aerofreight，不再注册旧拼写的指令前缀。已有脚本或配置注释中的旧指令需手动更新；方块和物品的旧注册名别名不受影响。

当前版本读取 `create_aerofreight` 命名的 TOML 配置。旧版曾自动迁移 `create_areofreight` 文件名，遗留文件和 `config/migration-backups/namespace-v1` 内的配置备份可手动查阅。独立存档数据只有在缺少新版文件时才迁移。新版文件已存在时直接使用，跳过新旧内容比较。迁移保留旧文件、UUID、订单、站点关系、计数和冷却。已有介绍原文和指纹不作全文替换，保留旧语言键供其使用。

保存一次不代表所有未加载数据与外部缓存都已转换。Voxy 已覆盖方块状态解码层测试，但未开展实际缓存与客户端联测；Sable 尚未做真实存档联机验收。旧资源包、数据包及依赖旧 mod ID 的其他模组可能需要适配。

回退请恢复升级前的完整备份，不要直接使用旧 JAR 打开本版已保存的唯一存档。升级正式服务器前，应先使用完整存档与配置副本验证。
