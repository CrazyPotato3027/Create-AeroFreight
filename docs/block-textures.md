English comes first, followed by Chinese. / 英文在前，中文在后。

# Block Texture Paths and Resource Pack Overrides

Block textures are grouped by block or shared material under `src/main/resources/assets/create_aerofreight/textures/block/` in the source tree. To replace a texture in a resource pack, use the corresponding path starting at `assets/create_aerofreight/` in the pack.

| Folder | Contents |
| --- | --- |
| `dispatch_station/` | Wild Dispatch Station Core, with six faces `front`, `back`, `left`, `right`, `top`, and `bottom` |
| `player_dispatch_station/` | Player Dispatch Station Core. Six separate face textures, with a light green P on top |
| `order_machine/` | Order Machine faces `front`, `back`, `left`, `right`, `top`, and `down` |
| `packing_machine/` | Packing Machine faces `front`, `back`, `left`, `right`, `top`, and `down` |
| `freight_platform/` | Freight Platform textures, including `base` and `rim` |
| `freight_docking_interface/` | Cargo Interface |
| `cargo_shell_small/` | Small Cargo Shell textures `shell`, `panel`, `front`, and `top` |
| `cargo_shell_medium/` | Medium Cargo Shell textures `shell` and `panel` |
| `cargo_shell_large/` | Large Cargo Shell textures `shell` and `panel` |
| `cargo_shell_yellow/` | Yellow Cargo Shell textures `shell` and `panel` |
| `modifier_cargo_shell/` | Modifier Cargo Shell textures `shell` and `panel` |
| `cargo_shell_shared/` | Shared `rim_metal` trim for the cargo shells |
| `cargo_frame/` | Cargo Mechanical Frame |
| `cargo_container_small/` | Existing textures for the small cargo container |
| `cargo_container_medium/` | Existing textures for the medium cargo container |
| `cargo_container_large/` | Existing textures for the large cargo container |
| `freight_headset/` | Blue and black textures for the freight headset block model |

The table omits the `.png` extension. The two station types use independent sets of six face textures and can be reskinned separately. The `textures` entries in `models/block/` and `models/item/` identify which images a model uses.

For example, the front face of the Wild Dispatch Station Core uses the following resource path.

```text
assets/create_aerofreight/textures/block/dispatch_station/front.png
```

The model references that image as follows.

```json
"south": "create_aerofreight:block/dispatch_station/front"
```

The model texture references follow this directory layout. Block registry IDs, model IDs, blockstates, and model geometry are unchanged by the directory reorganization. Use the paths above when overriding these block textures. Item, GUI, and entity textures are kept in their respective folders.

See the [Dispatch Station GUI Artwork Guide](station-gui-art.md) for GUI sprites, interface text colors, and fonts.

---

# 方块材质目录

方块材质位于 `src/main/resources/assets/create_aerofreight/textures/block/`，按方块或共用材质分类。

| 文件夹 | 内容 |
| --- | --- |
| `dispatch_station/` | 野外配送站核心：`front`、`back`、`left`、`right`、`top`、`bottom` 六面 |
| `player_dispatch_station/` | 玩家配送站核心：独立的六面材质，顶面有浅绿色 P |
| `order_machine/` | 订单机：`front`、`back`、`left`、`right`、`top`、`down` |
| `packing_machine/` | 装货机：`front`、`back`、`left`、`right`、`top`、`down` |
| `freight_platform/` | 货运平台：`base`、`rim` 等 |
| `freight_docking_interface/` | 货柜接口 |
| `cargo_shell_small/` | 小型货柜外壳：`shell`、`panel`、`front`、`top` |
| `cargo_shell_medium/` | 中型货柜外壳：`shell`、`panel` |
| `cargo_shell_large/` | 大型货柜外壳：`shell`、`panel` |
| `cargo_shell_yellow/` | 黄色货柜外壳：`shell`、`panel` |
| `modifier_cargo_shell/` | 词条货柜外壳：`shell`、`panel` |
| `cargo_shell_shared/` | 各货柜外壳共用的 `rim_metal` 金属边框 |
| `cargo_frame/` | 机械框架 |
| `cargo_container_small/` | 小型货柜原有图片 |
| `cargo_container_medium/` | 中型货柜原有图片 |
| `cargo_container_large/` | 大型货柜原有图片 |
| `freight_headset/` | 耳机方块模型使用的蓝色、黑色图片 |

表中省略了 `.png` 后缀。两种配送站各自包含六面，资源包可以分别替换两者的外观。实际使用哪张图片，以 `models/block/` 或 `models/item/` 中的 `textures` 声明为准。

例如，野外核心正面的资源位置为：

```text
assets/create_aerofreight/textures/block/dispatch_station/front.png
```

模型中的对应引用为：

```json
"south": "create_aerofreight:block/dispatch_station/front"
```

本次归类同时更新了模型材质引用。方块注册 ID、模型 ID、方块状态与模型几何保持不变。自定义资源包替换这些方块材质时，需使用新的文件路径；物品、GUI 和实体材质仍在各自原有分类目录中。
