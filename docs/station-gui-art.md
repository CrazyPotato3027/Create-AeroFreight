English comes first, followed by Chinese. / 英文在前，中文在后。

# Dispatch Station GUI Artwork Guide

Dispatch station order screens use an off-white paper theme by default. Backgrounds, introduction panels, buttons, and scrollbars still use their existing asset paths. Order cards can use artwork selected by destination color, with support for the older generic sprite. The foreground sprite is transparent by default. Themes for the Player Dispatch Station, Wilderness Dispatch Station, and Freight Manifest are client resources and require no changes to saves or server configuration.

The default theme mode is `auto`. When a resource pack overrides a dispatch station screen's legacy artwork, the screen restores the original dark background, text colors, and drawing order, then draws the pack's artwork. Missing sprites use their original programmatic appearance. Overriding only the icon list leaves the screen in its current theme. A resource pack made for the paper theme can select it explicitly with `style: "paper"`.

Overrides follow client resource pack priority. In NeoForge, place your pack above **Mod Resources** to give it priority.

## Fixed Asset Paths

These files are GUI sprites. They can use any pixel dimensions, and the game scales them to fit the target area. Override the following paths in the resource pack.

```text
assets/create_aerofreight/textures/gui/sprites/station/wild/background.png
assets/create_aerofreight/textures/gui/sprites/station/wild/order_card.png
assets/create_aerofreight/textures/gui/sprites/station/wild/details_panel.png
assets/create_aerofreight/textures/gui/sprites/station/wild/scrollbar_track.png
assets/create_aerofreight/textures/gui/sprites/station/wild/scrollbar_thumb.png
assets/create_aerofreight/textures/gui/sprites/station/wild/button.png
assets/create_aerofreight/textures/gui/sprites/station/wild/button_hovered.png
assets/create_aerofreight/textures/gui/sprites/station/wild/button_disabled.png
assets/create_aerofreight/textures/gui/sprites/station/wild/foreground.png

assets/create_aerofreight/textures/gui/sprites/station/player/background.png
assets/create_aerofreight/textures/gui/sprites/station/player/order_card.png
assets/create_aerofreight/textures/gui/sprites/station/player/details_panel.png
assets/create_aerofreight/textures/gui/sprites/station/player/scrollbar_track.png
assets/create_aerofreight/textures/gui/sprites/station/player/scrollbar_thumb.png
assets/create_aerofreight/textures/gui/sprites/station/player/button.png
assets/create_aerofreight/textures/gui/sprites/station/player/button_hovered.png
assets/create_aerofreight/textures/gui/sprites/station/player/button_disabled.png
assets/create_aerofreight/textures/gui/sprites/station/player/foreground.png
```

Both dispatch station main panels are 380 GUI pixels wide. Their height depends on the number of rows in the delivery area at the bottom. The introduction sidebar is normally 190 GUI pixels wide and can shrink in narrow windows. The game scales `details_panel.png` to fit the introduction area on the right. If a station notice is present, the introduction occupies roughly two-thirds of the sidebar. The foreground sprite is drawn after the main panel's text and buttons and can contain borders, highlights, and badges. Keep interactive areas transparent.

Other GUI assets are also under `assets/create_aerofreight/textures/gui/sprites/`. The Freight Manifest uses `background`, `order_card`, `inventory`, `slot`, and the three button states under `station/manifest/`. Platform management uses `background`, `map`, and the three button states under `station/platform/`. Shared paper panels, row backgrounds, and scrollbars are under `station/shared/`. The Route Map frame is at `route_map/background.png`. You can override these assets with PNGs and their corresponding `.png.mcmeta` files.

The Route Map and order introduction sidebar tabs use `tab_closed.png`, `tab_open.png`, and their respective `_highlighted` variants under `route_map/` and `order_details/`. The default sprites are 22×60 pixels. Each tab extends 20 GUI pixels beyond its panel.

### Destination-Colored Order Cards

Each sprite contains light grid paper, a darker header with binding holes, and a flat, offset backing sheet in a darker color. The client selects the sprite based on the order's destination color and its column. A resource pack can replace individual variants.

| Screen | Path relative to `assets/create_aerofreight/textures/gui/sprites/` | Image size | Logical nine-slice size |
| --- | --- | --- | --- |
| Player and Wilderness Dispatch Stations | `station/shared/order_card_variants/<color>_<column>.png` | 356×252 | 178×126 |
| Freight Manifest | `station/manifest/order_card_variants/<color>_<column>.png` | 380×216 | 190×108 |

Color names are `red`, `orange`, `yellow`, `green`, `cyan`, `blue`, `purple`, and `white`. Column names are `left` and `right`. For example, `station/shared/order_card_variants/blue_left.png` is the blue card for the left column of either dispatch station screen. In `auto` mode, overriding only these colored variants keeps the paper theme active.

Include the corresponding `.png.mcmeta` with `nine_slice` and `stretch_inner` enabled. The built-in nine-slice sprites keep 6 pixels at the top, 8 at the bottom, and 3 on each side. Only the center stretches when the platform selector expands. The paper theme falls back to the generic `order_card.png` if a variant is missing or the generic card comes from a higher-priority pack. When a pack supplies both, the specific variant takes priority. The `legacy` mode continues to use the original paths for each station screen.

## Text Colors and Fonts

A resource pack can provide `assets/create_aerofreight/freight_gui_theme.json`. The fields below form the stable version 1 format. Omitted fields use the mod's defaults. Reload client resources to apply pack changes.

```json
{
  "version": 1,
  "style": "paper",
  "text_shadow": false,
  "font": "example:freight",
  "colors": {
    "title": "#3A2B20",
    "body": "#413327",
    "muted": "#52483B",
    "accent": "#705124",
    "likes": "#93620E",
    "positive": "#37583A",
    "danger": "#853B30",
    "button": "#382B20",
    "disabled": "#60574D"
  }
}
```

Set `style` to `auto` to detect legacy artwork per screen, `paper` for the off-white theme, or `legacy` for the original dark theme. `font` takes a standard Minecraft font ID and defaults to `create_aerofreight:freight_pixel`, which references vanilla Minecraft fonts and uses vanilla Unicode glyphs for Chinese. A resource pack can override `assets/create_aerofreight/font/freight_pixel.json` or specify its own font, such as `assets/example/font/freight.json` in the example above. Custom fonts can supply missing glyphs, including Chinese characters, with `{"type":"reference","id":"create_aerofreight:freight_pixel"}`. If the selected font cannot be found, the screen uses the mod's default font.

Theme colors apply to titles, body text, hints, emphasized numbers, positive messages, warnings, and buttons drawn by the mod. Custom introduction layouts and renderer extensions can use their own colors. Vanilla inputs, item icons, and text painted into resource pack sprites use their respective renderers.

`text_shadow` defaults to `false`. Set it to `true` to enable shadows for themed text.

## Icon Mapping

A resource pack can override `assets/create_aerofreight/station_gui_icons.json` to map actual data values to GUI sprite IDs. The cargo type key in this example matches the value stored by the mod.

```json
{
  "order_types": {
    "normal": "example:station_icons/order_normal"
  },
  "cargo_types": {
    "农产": "example:station_icons/cargo_farm"
  },
  "reward_pools": {
    "default": "example:station_icons/reward_default"
  }
}
```

Put the example sprites under `assets/example/textures/gui/sprites/station_icons/` in your resource pack. Matching ignores leading and trailing spaces and differences in letter case. Reload client resources to apply pack changes without restarting the world or server.

## Code Extensions

During client initialization, compatible mods can register icons through `CreateAeroFreightClientApi.registerStationGuiIcon`. Code registrations take priority over the resource pack's icon mapping. `registerStationGuiRenderer` adds dynamic decorations to the background, content, or foreground layer. The drawing context exposes read-only layout information, station coordinates, the page, and the order count.

## Order Introduction Layouts

Compatible mods can register a namespaced order introduction layout during client initialization.

```java
CreateAeroFreightClientApi.registerOrderIntroductionLayout(
        ResourceLocation.fromNamespaceAndPath("examplemod", "letter"),
        new ExampleLetterRenderer());
```

Set `layout` in the introduction's `template.toml` to `examplemod:letter`. Implement `OrderIntroductionLayoutRenderer` to customize the header, body line wrapping, and drawing of each body line. `OrderIntroductionLayoutContext` provides the read-only introduction, station type, font, and panel bounds. The host screen handles clipping and scrolling. Draw within the context's rectangle and keep network and file access out of render calls.

Registration rejects duplicate IDs and attempts to use a built-in `create_aerofreight` layout ID. The interface falls back to the built-in layout if the client lacks the layout referenced by the server or if a third-party renderer throws an exception. Registered third-party layouts keep the original dark introduction panel so their existing text colors stay readable. Existing layout IDs, drawing layers, and panel coordinate APIs remain compatible.

---

# 配送站订单 GUI 美术扩展

配送站订单界面默认使用米白工单主题。背景、介绍栏、按钮和滚动条继续使用原有素材路径，订单卡片支持按目的地色签选图，也兼容原有的通用贴图。前景图默认透明。玩家配送站、野外配送站和货运清单的 UI 主题是客户端资源，无需修改存档或服务器配置。

默认采用 `auto` 模式。资源包覆盖某个配送站界面的旧贴图时，该界面恢复原有深色底板、字色及绘制顺序，再叠加资源包提供的贴图；缺少的贴图沿用原来的代码外观。只覆盖图标清单不会触发深色模式。为米白主题制作的资源包可通过下方的 `style: "paper"` 声明使用浅色主题。

资源覆盖遵循客户端资源包的顺序。若使用 NeoForge 的「Mod Resources」条目，请将自己的资源包放在它上方，使覆盖实际生效。

## 固定素材路径

素材均为 GUI sprite，可以使用任意像素尺寸，游戏会缩放到目标区域。资源包应覆盖以下文件：

```text
assets/create_aerofreight/textures/gui/sprites/station/wild/background.png
assets/create_aerofreight/textures/gui/sprites/station/wild/order_card.png
assets/create_aerofreight/textures/gui/sprites/station/wild/details_panel.png
assets/create_aerofreight/textures/gui/sprites/station/wild/scrollbar_track.png
assets/create_aerofreight/textures/gui/sprites/station/wild/scrollbar_thumb.png
assets/create_aerofreight/textures/gui/sprites/station/wild/button.png
assets/create_aerofreight/textures/gui/sprites/station/wild/button_hovered.png
assets/create_aerofreight/textures/gui/sprites/station/wild/button_disabled.png
assets/create_aerofreight/textures/gui/sprites/station/wild/foreground.png

assets/create_aerofreight/textures/gui/sprites/station/player/background.png
assets/create_aerofreight/textures/gui/sprites/station/player/order_card.png
assets/create_aerofreight/textures/gui/sprites/station/player/details_panel.png
assets/create_aerofreight/textures/gui/sprites/station/player/scrollbar_track.png
assets/create_aerofreight/textures/gui/sprites/station/player/scrollbar_thumb.png
assets/create_aerofreight/textures/gui/sprites/station/player/button.png
assets/create_aerofreight/textures/gui/sprites/station/player/button_hovered.png
assets/create_aerofreight/textures/gui/sprites/station/player/button_disabled.png
assets/create_aerofreight/textures/gui/sprites/station/player/foreground.png
```

两种配送站的订单主界面均宽 `380` 个 GUI 像素，高度随底部交货区的行数变化。介绍侧页宽度通常为 `190`，窄窗口下可收窄。`details_panel.png` 会缩放到右侧的介绍区域，有公告时介绍约占侧页的三分之二。前景素材在主界面的按钮和文字之后绘制，适合边框、高光和角标。交互区应保留透明。

新界面素材也位于 `assets/create_aerofreight/textures/gui/sprites/`。货运清单读取 `station/manifest/` 下的 `background`、`order_card`、`inventory`、`slot` 和三种 `button`。平台管理读取 `station/platform/` 下的 `background`、`map` 和三种 `button`。通用纸面、行底色和滚动条位于 `station/shared/`，航线图外框位于 `route_map/background.png`。这些资源同样可以用 PNG 和对应的 `.png.mcmeta` 覆盖。

航线图与订单介绍的侧页标签分别读取 `route_map/` 和 `order_details/` 下的 `tab_closed.png`、`tab_open.png` 及各自的 `_highlighted` 版本。默认素材为 22×60 像素，两侧各向界面外突出 20 像素。

### 订单色签贴图

每张贴图包含浅方格纸面、深色装订孔签头和平直错开的深色叠纸。客户端按订单目的地的色签与卡片所在列选择贴图。资源包可以按需替换任意一张：

| 界面 | 贴图路径（相对于 `assets/create_aerofreight/textures/gui/sprites/`） | 贴图尺寸 | 九宫格逻辑尺寸 |
| --- | --- | --- | --- |
| 玩家与野外配送站 | `station/shared/order_card_variants/<颜色>_<列>.png` | 356×252 | 178×126 |
| 货运清单 | `station/manifest/order_card_variants/<颜色>_<列>.png` | 380×216 | 190×108 |

颜色文件名为 `red`、`orange`、`yellow`、`green`、`cyan`、`blue`、`purple` 和 `white`，列名为 `left` 或 `right`。例如 `station/shared/order_card_variants/blue_left.png` 用于两个配送站界面左列的蓝色色签。只覆盖这些彩色变体时，`auto` 模式会继续显示米白主题。

建议同时提供对应的 `.png.mcmeta`，使用 `nine_slice` 并开启 `stretch_inner`。内置贴图的九宫格保留上 6、下 8、左右各 3 像素，展开平台选择时只拉伸卡片中部。指定变体缺失，或该界面的旧 `order_card.png` 来自更高优先级的资源包时，米白主题使用旧路径的通用贴图。同一资源包同时提供通用贴图与指定变体时，优先使用指定变体。`legacy` 模式继续读取各配送站原有的素材路径。

## 字色与字形

资源包可提供 `assets/create_aerofreight/freight_gui_theme.json`。以下字段是版本 1 的稳定接口，省略字段时使用模组默认值。修改资源包后重新加载客户端资源即可。

```json
{
  "version": 1,
  "style": "paper",
  "text_shadow": false,
  "font": "example:freight",
  "colors": {
    "title": "#3A2B20",
    "body": "#413327",
    "muted": "#52483B",
    "accent": "#705124",
    "likes": "#93620E",
    "positive": "#37583A",
    "danger": "#853B30",
    "button": "#382B20",
    "disabled": "#60574D"
  }
}
```

`style` 可为 `auto`（按界面识别旧贴图）、`paper`（米白工单）或 `legacy`（原深色风格）。`font` 是标准 Minecraft 字体 ID，默认为 `create_aerofreight:freight_pixel`，引用原版 Minecraft 字库，中文使用原版 Unicode 字形。资源包可覆盖 `assets/create_aerofreight/font/freight_pixel.json`，也可以指定自己的字体，例如上例的 `assets/example/font/freight.json`。自定义字体可通过 `{"type":"reference","id":"create_aerofreight:freight_pixel"}` 补齐中文等字符。找不到所选字体资源时回退到模组默认字体。

主题字色作用于模组绘制的标题、正文、辅助提示、强调数字、正向提示、警告与按钮。自定义介绍样式和绘制扩展仍可用自己的颜色，原版输入控件、物品图标及资源包绘制在贴图内的文字由各自的渲染器负责。

`text_shadow` 默认为 `false`。设为 `true` 可重新启用主题文字的阴影。

## 类型图标清单

资源包可以覆盖 `assets/create_aerofreight/station_gui_icons.json`，把实际数据值映射到 GUI sprite ID：

```json
{
  "order_types": {
    "normal": "example:station_icons/order_normal"
  },
  "cargo_types": {
    "农产": "example:station_icons/cargo_farm"
  },
  "reward_pools": {
    "default": "example:station_icons/reward_default"
  }
}
```

上例素材文件应位于资源包的 `assets/example/textures/gui/sprites/station_icons/`。键匹配时忽略首尾空格和英文大小写。修改资源包后使用资源重载即可更新，不需要重启世界或服务器。

## 代码扩展

兼容模组可在客户端初始化阶段调用 `CreateAeroFreightClientApi.registerStationGuiIcon` 注册图标；代码注册优先于资源清单。`registerStationGuiRenderer` 可按背景、内容和前景三层增加动态装饰。绘制上下文只包含只读布局、站点坐标、页面和订单数量，不开放订单修改入口。

## 订单介绍样式

兼容模组可以在客户端初始化阶段注册带命名空间的订单介绍样式：

```java
CreateAeroFreightClientApi.registerOrderIntroductionLayout(
        ResourceLocation.fromNamespaceAndPath("examplemod", "letter"),
        new ExampleLetterRenderer());
```

随后把样板 `template.toml` 中的 `layout` 设为 `examplemod:letter`。实现类使用 `OrderIntroductionLayoutRenderer`，可以定义标题、正文换行和每一行正文的绘制方式；`OrderIntroductionLayoutContext` 提供只读订单介绍、配送站类型、字体和面板边界。宿主界面继续负责裁剪与滚动，因此实现应把内容限制在上下文给出的矩形内，并避免在绘制期间执行网络或文件访问。

样式 ID 重复或占用 `create_aerofreight` 的内置样式 ID 时，注册会立即失败。服务器样板引用的样式未在客户端注册，或第三方渲染器抛出异常时，界面会回退到模组原生样式。
已经注册的第三方介绍样式保留原深色介绍纸面，方便继续使用原先的字色。现有布局 ID、绘制层级和面板坐标接口保持兼容。
