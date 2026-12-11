The English translation comes first, followed by the Chinese text. / 英文翻译在前，中文在后。

[Build from source / 从源码构建](BUILDING.md) · [MPL-2.0](LICENSE) · [Asset license / 素材授权](ASSET-LICENSE.md)

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

# Create: AeroFreight — Player Guide

> **Namespace migration: 1.0.1.** New namespace: `create_aerofreight`; old IDs remain readable through aliases. Use a separate game instance and a COPY of your old world/configuration. Do not install the old and new JARs together. Saving with this build is not a promise of downgrade compatibility. Voxy integration has not been tested in a live client. See `NAMESPACE-MIGRATION.md` in the JAR.

Author: CrazyPotato3027  
Environment: Minecraft 1.21.1 / NeoForge

## 1. About the Mod

**Create: AeroFreight** is a logistics mod combining Create, Sable, and airship transportation.

Accept an order at a dispatch station, generate physical cargo on a freight platform, transport it to its destination, and deliver it to receive rewards.

The mod mainly provides a framework for deliveries and customization. Administrators can design orders, cargo, rewards, and introduction text to add transportation tasks to a server or modpack.

The mod requires Create, Sable, Create Aeronautics, Simulated, and their dependencies. In multiplayer, both the client and server need compatible versions installed.

## 2. Your First Delivery

New wilderness stations prepare their initial outgoing orders when a player first opens their order screen. Preparation runs in the background and the open screen updates as orders arrive. Unvisited stations can still receive deliveries. Existing station order pools are preserved on upgrade.

1. Find a wilderness dispatch station, or establish your own player dispatch station.
2. Open the station's order screen and review the cargo size, destination, distance, and expected rewards.
3. If using a player dispatch station, claim a freight platform first and enable its **Generate** function.
4. Accept an order. Its cargo will be generated on an available platform.
5. Use an airship or another suitable transportation device to move the physical cargo to the destination.
6. Park the cargo correctly on a receiving platform at the destination, then submit the order using **Deliver**.
7. Collect the item and experience rewards. Rewards that do not fit in your inventory will drop at your feet.

Keep the cargo intact during transportation. Incorrect docking, structural damage, or an unloaded destination chunk may prevent delivery.

## 3. Dispatch Stations and Platform Management

### Wilderness Dispatch Stations

Wilderness dispatch stations provide orders and serve as delivery destinations.

A Normal Order Ticket can refresh a normal order. The **Clear Cargo** function on the order screen clears the mod's cargo from that station's platforms. Check that no cargo there is still needed before using it.

### Player Dispatch Stations

A player dispatch station is bound to the player who places its core.

- **Right-click the front:** open the station's order screen.
- **Right-click the back:** open platform management. Only the station owner or an administrator can do this.
- **Place the core in the static world.** Do not install it on a Sable physical structure.

To manage platforms:

1. Build freight platforms on the horizontal plane one block below the station.
2. Click **Scan** to detect nearby platforms.
3. Double-click an unclaimed platform on the map to claim it.
4. Enable **Generate** and **Deliver** according to how the platform will be used.

| Button | Function |
|---|---|
| Generate | Allows the platform to generate cargo for newly accepted orders. |
| Deliver | Allows the platform to receive incoming cargo; this toggle does not immediately submit an order. |
| Delete | Releases the station's claim on the platform without removing its blocks. |
| Save | Saves the selected platform group's name. |

The platform scan extends 32 blocks in each horizontal direction from the station, covering a **65×65** area. Each station can claim up to **8 platforms**.

Platforms need enough space for the cargo, and the generation area must not be occupied by another structure. A damaged platform may be automatically unclaimed. Repair it, then scan and claim it again.

A player dispatch station needs a usable receiving platform to be a valid delivery destination.

### Dedicated Line Stations

Wild Dedicated Line Cores are public stations. They can generate in declared third-party structures or be placed manually from the creative inventory. A wild core registers itself and binds its usable freight platforms automatically. Use the front to browse and accept orders. Use the rear to browse the lines serving the station or to create a new line. Use the left-hand map tab in the line editor to choose a start, intermediate stops and an end before saving. Dedicated lines can share stations.

The rear list shows all lines serving the station and enables the ones you can edit. Creators and server operators can rename or delete a line and manage its editors. Use **Add players** to select online players by name and avatar. Previously authorized editors retain access while offline.

Each station on the selected dedicated line has independent outbound and return order lists. An order may skip intermediate stops. Its distance is the sum of the legs it covers. Accepted orders retain their original destination and path if the dedicated line is edited or deleted. The Route Map shows dedicated lines with green and red strokes and signboard markers. You can toggle other players’ dedicated lines on the Route Map in both station screens and the Freight Manifest.

In the Editor, use **Orders → Dedicated Line Orders** to configure the shared template pool. Each new order is drawn from eligible templates according to their weights. Use **Global Settings → Dedicated Line Settings** for line limits. The defaults are four dedicated lines per player, 128–4096 blocks between adjacent stops, no total distance limit, and eight pending orders per direction. A dedicated line template's express deadline setting uses seconds. Leave it blank or set it to zero to derive the deadline from the order's distance along the line. There is no bundled dedicated line station structure. Wild Dedicated Line Cores have no recipe. Craft a Player Dedicated Line Core with Brass Casings in the four corners, an Empty Map at the top center, a Book and Quill at the bottom center, and a Player Dispatch Station Core between two Precision Mechanisms in the middle row. It binds to the placer and shares the player station limit. Use its rear to manage platforms and announcements. The top row of the rear platform management screen includes **Edit Lines**.

Dedicated, wilderness, and player stations replenish missed refreshes after their chunks load, up to the space available in each order pool. Wilderness stations start their refresh schedule after the first order-screen visit.

### Notices, Friend Stations, and Likes

- **Notices:** click **Set Notice** in platform management. Orders destined for the station can include its notice. The administrator controls the character limit and forbidden words.
- **Friend stations:** a station owner creates a Friendship Card and gives it to another player. The recipient holds the card and Shift-right-clicks their own player dispatch station to register the friend station. Friendship Cards are reusable.
- **Likes:** use the station's order screen or **Like Nearby Station** in the Freight Manifest. You cannot like your own station. Each player has a one-hour like cooldown.
- **Statistics:** notices can optionally show likes or cumulative cargo deliveries. Player dispatch station cores also support Create Display Links for reading these two statistics.

## 4. Orders and Supporting Items

### Order Types

| Type | Description |
|---|---|
| Normal | Has no delivery countdown after acceptance. |
| Express | Has a delivery time limit; on-time and late deliveries receive different rewards. |
| Special | Designed by an administrator and generated using Special Order Tickets or Custom Order Tickets. |
| Modifier | Combines selectable properties that change transportation requirements and rewards. |

**Normal/Express** describes the timing requirement, while **Special** describes the order's source. A special order can therefore also be an express order.

**No delivery time limit does not mean an unaccepted order stays available forever.** Orders still awaiting acceptance at a station can expire or be refreshed.

### Reward multiplier

Let `d` be the horizontal distance in blocks between the departure station and the destination. The base reward multiplier is `100% + 2% × max(1, ceil(d / 50))`, where `ceil` rounds up. A distance of 500 blocks gives **120%**, and 501 blocks gives **122%**.

For a modifier order, multiply the distance multiplier by the modifier's reward multiplier, round to the nearest whole percent, and clamp the result to **10%–300%**. Cargo size and reward pool entries determine how this percentage affects item quantities. Configured fixed item counts are used before any cargo damage deduction. On-time express deliveries can gain up to a further **50%** from the time bonus, and late delivery can reduce rewards.

Default and modifier cargo lose **2% of their item and experience rewards for each percentage point of integrity lost**. Rewards reach zero at 50% integrity, and cargo below 50% is rejected. Custom NBT cargo requires all original blocks in their original positions. Container contents are outside this check. Cargo assembled before the update retains its existing checks if its original block layout was never recorded.

### Animal orders

Add species in `editor → Global Settings → Available Animals`, then create a template in `editor → Orders → Animal Orders` and publish. Each species has its own maximum order quantity, selection weight and danger reward multiplier. A template quantity of `0` rolls between one and that species' limit. The list and templates start empty.

Bring the required species in freight cages to an enabled receiving platform. The station consumes exactly the requested number of matching occupants and leaves the cages and their ship available for reuse. Station details show a model of the required animal.

### Freight Manifest

Hold a Freight Manifest and right-click to manage accepted orders.

You can review destinations, cargo sizes, expected rewards, and remaining time, and locate cargo, create waypoints, deliver orders, or delete orders. Hover over a reward item to see its detailed tooltip. If there are many rewards, open the full reward list.

Deleting an order may also clean up its cargo. Confirm that you no longer need it before proceeding.

### Freight Compass

Place a Freight Compass in the slot for the corresponding order in the Freight Manifest to bind its destination.

Hold a bound compass and **Shift-right-click** to clear its target. The compass can also work with supported navigation devices.

The client Mod List → Create: AeroFreight → Configure screen lets you independently choose a terrain provider and a waypoint provider: Auto (Xaero first), Xaero, Diorama, or Disabled. Xaero World Map 1.43.0+ supplies terrain; Xaero Minimap supplies waypoints. Diorama 0.13.0+ supplies both using its addon API, including its angled map projection. No map mod is required on the server. Unavailable terrain falls back to the route grid. At extremely distant zoom levels outside Diorama’s supported range, the grid keeps the full route visible.

### Order Tickets

- **Normal Order Ticket:** Shift-right-click a wilderness or player dispatch station to attempt to refresh a normal order.
- **Special Order Ticket:** Shift-right-click a player dispatch station to draw from special order templates that allow ticket refreshing.
- **Custom Order Ticket:** right-click to select and bind a specific special order, then use the ticket to refresh that order.
- **Modifier Order Ticket:** right-click to edit modifiers, confirm the selection, then use it to generate a modifier order.

Refreshing may fail if the order list is full, no platform is available, or no valid destination can be found.

### Packing Machine and Order Machine

The basic production flow is:

**Configured input materials → Packing Machine progress → Packed Cargo item → Order Machine → Order Ticket**

The Order Machine can switch between normal and special modes. Accepted materials, progress values, and input costs depend on the configuration. Use JEI and Ponder for usage information.

### Freight Transmitter and Receiver

- Place a Freight Transmitter on the ground, open it as its owner, and enter up to 100 characters. It uses the station notice blocked terms list. Redstone enables broadcasting. The lamp is dark when idle, green when broadcasting, and red if powered but unable to broadcast.
- Hold right-click on a Freight Receiver and drag to set its horizontal radius from 1 to 64 chunks. Release to save, or press Esc to cancel. It checks every 100 ticks and also checks when redstone turns on. Receivers on moving Sable structures use their current world position.
- The receiver selects the nearest transmitter whose chunk is loaded on the receiver placer's client. The placer must be online in the same dimension. The receiver does not load chunks. A Create Display Link can show the received message, and an Observer facing the receiver pulses when that message changes.

## 5. Custom NBT Files

All paths below are relative to the **active game instance or server root directory**. You do not need to edit files inside the JAR.

| Content | Location |
|---|---|
| Normal and custom cargo NBT | `config/CreateAeroFreight/cargos/` |
| Modifier cargo NBT | `config/CreateAeroFreight/cargos/modifier/` |
| Wilderness station structure NBT | `config/CreateAeroFreight/structures/wildedispatchstaions/` |

**`wildedispatchstaions` is the actual directory name. Keep this spelling.**

To restrict a normal or special order's cargo file by the source station's core biome or dimension, open **Global → Cargo Files** in the editor or edit `config/CreateAeroFreight/orders/create_aerofreight-cargo-placement-common.toml`. Use comma-separated IDs in each field. Biomes also accept tags such as `#minecraft:is_ocean`. Leave a field blank to allow any value. Modifier orders use their existing placement rules.

In the editor, open **Global → Wild Stations** to set the dimensions and biomes for each NBT. Both fields support searchable multi-select. The same settings are available in `config/CreateAeroFreight/stations/create_aerofreight-wild-station-structures-common.toml`.

```toml
structures = [
  "harbor.nbt|enabled=true|minimumDistance=512|chance=70%|dimensions=minecraft:overworld,example:sky|biomes=minecraft:beach,#minecraft:is_ocean"
]
```

Separate entries in each filter with commas. The station core must match one allowed dimension and one allowed biome or biome tag when both filters are present. For the built-in structure set, a blank dimension field uses the Overworld. When both fields are blank, the original Overworld biome tag applies. With dimensions selected, a blank biome field accepts all biomes in those dimensions. A failed check skips the candidate without drawing another template. Existing stations stay in place.

Default cargo files:

| File | Size: width × height × length |
|---|---|
| `small.nbt` | 1×1×1 |
| `medium.nbt` | 2×2×3 |
| `large.nbt` | 3×3×5 |
| `docking.nbt` | 3×3×11 |

### Adding Custom Cargo

1. Prepare an `.nbt` file using the vanilla structure-template format, such as a Create schematic that follows this format.
2. Put the file in the `cargos` folder.
3. Select that NBT file in an order template in the editor.
4. Configure the order type, destination, reward pool, and other parameters.
5. Validate, publish, and reload the configuration.

An order can have multiple NBT candidates with individual selection weights. When the order is generated, one file is selected, and its actual dimensions are shown as the order's cargo size.

Files must pass format and read validation. Large structures increase generation, physics, and synchronization costs, so test them in a separate world first.

Reference cargo using its filename, such as `my_cargo.nbt`, rather than an absolute path.

After adding a wilderness station NBT file, configure the corresponding structure and generation rules in the editor's global settings. Merely placing a file in the directory does not enable it.

## 6. Configuration and the In-Game Editor

Administrators can run:

```text
/create_aerofreight editor
```

The editor manages:

- Normal and special order templates.
- General rewards, special reward pools, and random reward-pool weights.
- Reward presets with data components such as names and enchantments.
- Modifier order parameters.
- Order introductions, commissioners, factions, and variable text.
- Global settings for stations, notices, machines, and more.

After editing, click **Validate, Publish & Reload**. Changes take effect only after validation succeeds. A failed publication displays its reason.

Common directories:

```text
config/CreateAeroFreight/
├─ cargos/                         Cargo NBT
│  └─ modifier/                    Modifier cargo NBT
├─ structures/
│  └─ wildedispatchstaions/        Wilderness station structure NBT
├─ orders/                         Order configuration
│  └─ introductions/               Order introduction templates
├─ rewards/                        Reward pools
│  └─ presets/                     File-based data-component reward presets
├─ stations/                       Station configuration
├─ machines/                       Machine configuration
└─ reward-pool-weights.toml         Random reward-pool weights
```

Additional notes:

- **Server configuration is authoritative in multiplayer.** Changing client configuration does not change server orders.
- **Modpacks that ship reward pool TOML files** must include exactly one file with `kind = "general"` and a non-empty `rewards` list. The default file is `general.toml`. AeroFreight generates the default reward files only when `config/CreateAeroFreight/rewards/` contains no TOML files. A fresh installation can fail to start if the pack ships only custom pools and omits the general reward file.
- `rewardPool=auto` selects a reward pool based on the cargo category.
- `rewardPool=random` draws a pool using the random reward-pool weight configuration.
- A pool's selection weight and the selection weights of items within it are separate settings.
- Some data-component presets are registered through the API or KubeJS and are read-only in the editor. Edit their registration code to change them.
- Default order introductions support client-language translation. Administrator-customized body text keeps its actual original wording.

## 7. Administrator Commands

These commands require **permission level 2 or higher**. Angle brackets indicate required arguments; square brackets indicate optional arguments. Do not type the brackets themselves.

| Command | Function |
|---|---|
| `/create_aerofreight editor` | Opens the in-game configuration editor. |
| `/create_aerofreight reload_config` | Validates and reloads the mod's configuration. |
| `/create_aerofreight spawn_cargo` | Opens the cargo generator; the player must be in Creative mode. |
| `/create_aerofreight list_cargos [page]` | Browses the cargo index. |
| `/create_aerofreight list_cargos <player_name> [page]` | Browses the cargo index for a specific player. |
| `/create_aerofreight cargo_info` | Shows information about the cargo you are looking at. |
| `/create_aerofreight cargo_info <UUID>` | Looks up a specific cargo. |
| `/create_aerofreight clear_cargo <UUID>` | Cleans up cargo with the specified UUID. |
| `/create_aerofreight clear_cargos <online_player>` | Cleans up the specified player's cargo and related orders. |
| `/create_aerofreight clear_cargos orphaned` | Cleans up cargo the mod identifies as having no valid order association. |
| `/create_aerofreight clear_cargos all` | Cleans up all of the mod's cargo and related orders. |

Cargo management commands also have the shorter forms `/list_cargos`, `/cargo_info`, `/clear_cargo`, `/clear_cargos`, and `/spawn_cargo`.

**Cleanup commands actually delete cargo. Do not use them as ordinary refresh commands.** Unloaded cargo may require a persistent deletion record so cleanup can finish when it is subsequently loaded.

## 8. Troubleshooting

**Why can't cargo be generated when I accept an order?**

Check that the platform is claimed, **Generate** is enabled, the platform is large enough, the generation space is clear, and the NBT file is valid.

**The cargo has arrived, but why can't I deliver it?**

Check that this is the destination specified by the order, the cargo is correctly parked on a valid receiving platform, **Deliver** is enabled for that platform, the cargo is intact, and the destination chunk is loaded.

**Why doesn't my new NBT file appear in the dropdown?**

Check that you are editing the correct server or game instance and that the directory and extension are correct. Reopen the editor. Reload after making changes and check any error messages.

**Why did configuration loading fail after editing?**

Read the chat message, then check `logs/latest.log` for the active instance. The log provides configuration error details. Correct the problem and reload again.

**Why must both clients and the server be updated?**

The mod includes custom screens and network synchronization data. Incompatible versions may be unable to connect or read screen information correctly.

This guide reflects the current implementation. Servers and modpacks may change default values through configuration.

---

# Create: AeroFreight 游玩指南

> **命名空间迁移版本：1.0.1。** 新命名空间为 `create_aerofreight`，通过别名读取旧 ID。请使用独立游戏实例及旧存档、配置的副本；禁止同时安装旧版与本版。新版保存后不保证可直接降级，Voxy 尚未经过实际客户端联测。详见 JAR 内 `NAMESPACE-MIGRATION.md`。

作者：CrazyPotato3027  
适用环境：Minecraft 1.21.1 / NeoForge

## 一、模组介绍

**Create: AeroFreight** 是结合机械动力（Create）、Sable 与飞艇运输的物流模组。

在配送站接取订单，通过货运平台生成实体货物，将货物运送至目的地并交付，即可获得奖励。

本模组主要提供配送与自定义框架。管理员可以设计订单、货物、奖励和介绍文本，为服务器或整合包添加运输任务。

模组需要安装 Create、Sable、Create Aeronautics、Simulated 及其相关依赖。多人游戏中，客户端和服务端均需安装兼容版本。

## 二、第一次运输

新生成的野外配送站会在玩家首次打开订单界面时准备初始发货订单；后台准备期间，界面会随着订单就绪而更新。尚未访问的站点仍可接收货物。升级不会重置已有站点的订单池。

1. 找到野外配送站，或建立自己的玩家配送站。
2. 打开配送站订单界面，查看货物规格、目的地、运输距离和预计奖励。
3. 如果使用玩家配送站，先认领货运平台，并启用平台的“生成”功能。
4. 接取订单，货物会在可用的平台上生成。
5. 使用飞艇或其他适合的运输设备，将实体货物运往订单目的地。
6. 将货物正确停放在目的地的交货平台上，通过“交付”按钮提交订单。
7. 领取物品与经验奖励。背包放不下的剩余奖励会掉落在玩家脚下。

运输过程中应保持货物完整。货物停靠位置不正确、结构损坏或目的地区块未加载，都可能导致交付失败。

## 三、配送站与平台管理

### 野外配送站

野外配送站提供可接取的运输订单，并作为订单目的地。

普通订单券可以用于刷新普通订单。订单界面的“清空平台货物”功能用于清理该站平台上的模组货物，使用前请确认没有仍需运输的货物。

### 玩家配送站

放置玩家配送站核心后，站点会与放置者绑定。

- **右键正面**：打开配送站订单界面。
- **右键背面**：打开平台管理界面，限站点所有者或管理员使用。
- **配送站核心应放置在静态世界中**，不要安装在 Sable 物理结构上。

平台管理操作：

1. 在配送站下方一格所在的水平面铺设货运平台。
2. 点击“扫描”，识别周围的平台。
3. 在地图上双击未认领的平台，完成认领。
4. 根据用途启用“生成”和“交货”。

各按钮的含义：

| 按钮 | 功能 |
|---|---|
| 生成 | 允许该平台生成新接订单的货物 |
| 交货 | 允许该平台接收运抵的货物，并非立即提交订单 |
| 删除 | 取消站点对该平台的认领，不会拆除平台方块 |
| 保存 | 保存选中平台编组的名称 |

平台扫描范围为配送站水平方向各延伸 32 格，即 **65×65** 的区域。每个站点最多认领 **8 个平台**。

平台应有足够空间容纳货物，生成位置也不能被其他结构占用。平台损坏后，站点可能自动解除认领，修复后请重新扫描并认领。

玩家配送站需要具备可用于收货的平台，才能作为有效的收货目的地。

### 专线配送站

野外专线核心是无主的公共站点，可以随已声明的第三方结构自然生成，也可从创造模式物品栏手动放置。站点会自动登记并绑定可用货运平台。右键正面浏览和接取订单，右键背面查看本站接入的专线或新建专线。编辑时通过左侧航线图分页选定起点、经停站和终点，然后保存。多条专线可以共用站点。

背面列表显示本站接入的全部专线，有编辑权的专线可以点开。创建者和管理员可以重命名、删除专线并管理编辑权限。点击「添加玩家」可按角色名和头像选择在线玩家。已经授权的编辑者离线后仍保留权限。

同一站点的去程和返程各有独立订单栏。订单可以跳过经停站，里程按经过的各段相加。编辑或删除专线后，已接订单仍按原线路和目的站交付。航线图以绿色、红色双线和告示牌区分专线，站点航线图和货运清单航线图均可开关他人专线。

在 **Editor → 订单 → 专线订单** 配置共享模板池。每份新订单都会按权重从符合条件的模板中随机抽取。在 **全局设定 → 专线设定** 修改上限与距离。默认每人最多创建 4 条专线，相邻站点水平距离为 128～4096 格，总距离不限，每个方向最多 8 个待接订单。快递时限单位为秒，留空或设为 0 时按专线路程计算。模组没有内置专线站点结构，野外专线核心没有合成配方。合成玩家专线核心时，在四角放入黄铜机壳，上方中央放空地图，下方中央放书与笔，中间一排放精密构件、玩家配送站核心、精密构件。玩家专线核心绑定放置者，并与普通玩家配送站共享数量上限。从背面管理平台与公告，也可通过平台管理界面顶部的「编辑专线」进入专线管理。

专线、野外和玩家配送站在区块加载后会根据错过的刷新周期补单，最多补到订单池的空位数。野外配送站仍在首次打开订单界面后才启动订单刷新。

### 公告、友谊站点与点赞

- **公告**：在平台管理中点击“设置公告”。目的地为该站点的订单可附带公告。公告字数上限和违禁词由管理员设置。
- **友谊站点**：由站点所有者生成友谊卡并交给其他玩家。接收者手持友谊卡，按住 Shift 右键自己的玩家配送站，即可登记。友谊卡可以重复使用。
- **点赞**：通过配送站订单界面，或货运清单中的“为附近的配送站点赞”按钮操作。不能给自己的站点点赞，每位玩家有一小时点赞冷却。
- **统计显示**：公告可选择显示点赞数或累计交货数；玩家配送站核心也支持 Create 显示连接器读取这两项统计。

## 四、订单与辅助物品

### 订单类型

| 类型 | 说明 |
|---|---|
| 普通订单 | 接取后没有运输倒计时 |
| 快递订单 | 具有运输时限，按时与超时交付的奖励不同 |
| 特殊订单 | 由管理员设计，通过特殊订单券或自定义订单券生成 |
| 词条订单 | 可组合不同属性，改变运输要求与奖励 |

“普通／快递”表示时效类型，“特殊”表示订单来源，因此特殊订单也可以设置为快递订单。

**注意：没有运输时限，不代表待接订单永远保留。** 配送站内尚未接取的订单仍可能到期或被刷新。

### 奖励倍率

设 `d` 为出发站与目的地之间的水平距离，单位为格。基础奖励倍率为 `100% + 2% × max(1, ceil(d / 50))`，其中 `ceil` 表示向上取整。例如，距离 500 格对应 **120%**，501 格对应 **122%**。

词条订单将距离倍率乘以词条的奖励倍率，四舍五入到整数百分比，再限制在 **10%～300%**。这项倍率与货物规格和奖励池条目一起影响物品数量，配置的固定数量作为货损扣减前的数量。快递提前交付可获得最高 **50%** 的时效加成，超时交付可能降低奖励。

默认货柜和词条货柜每损失 **1 个百分点的完整度**，物品和经验奖励就扣 **2%**。完整度为 50% 时奖励归零，低于 50% 拒收。自定义 NBT 货物要求原有方块全部在位，容器内物品和流体不参与校验。更新前已生成且没有记录原始方块布局的货柜沿用原有检查。

### 生物订单

在 `editor → 全局设定 → 可用生物` 中添加物种，再在 `editor → 订单 → 生物订单` 中建立模板并发布。每个物种可单独设置需求数量上限、出现权重与危险收益倍率。模板数量为 `0` 时，在 1 到该物种上限之间随机取值。名单和模板初始均为空。

将装有指定生物的货笼运到已启用的交货平台。站点会按需求数量收走符合条件的笼内生物，玩家可继续使用货笼和飞船。订单右侧详情显示需求生物的模型。

### 货运清单

手持货运清单右键，可管理已经承接的订单。

可查看目的地、规格、预计奖励和剩余时间，并进行定位、创建路径点、交付或删除订单。鼠标悬停在奖励物品上，可查看物品详细信息；奖励较多时，可打开完整奖励列表。

删除订单可能同时清理对应货物，请确认后操作。

### 货运指南针

将货运指南针放入货运清单中对应订单的槽位，可绑定目的地。

手持已绑定的指南针，**Shift＋右键**可清除定位。指南针也可配合相关导航设备使用。

在客户端「模组 → 机械动力：航空货运 → 配置」中，可独立选择航线图瓦片来源与路径点来源：自动（优先 Xaero）、Xaero、Diorama 或关闭。Xaero 世界地图 1.43.0 及以上版本提供瓦片，Xaero 小地图提供路径点；Diorama 0.13.0 及以上版本通过官方附属接口提供两种功能，并保留其倾斜地图投影。服务端无需安装地图模组。瓦片不可用时回退为棋盘背景；超出 Diorama 可显示缩放范围时，同样以棋盘背景保留完整航线。

### 订单券

- **普通订单券**：Shift＋右键野外或玩家配送站，尝试刷新一笔普通订单。
- **特殊订单券**：Shift＋右键玩家配送站，从允许刷新的特殊订单模板中抽取订单。
- **自定义订单券**：右键选择并绑定某个特殊订单，再用于刷新对应订单。
- **词条订单券**：右键编辑词条，确认后用于生成词条订单。

订单栏已满、没有可用平台或没有有效目的地时，可能无法刷新订单。

### 装货机与订单机

基本生产流程：

**投入配置允许的原料 → 装货机累积进度 → 产出“打包的货物” → 订单机 → 产出订单券**

订单机可切换普通或特殊模式。允许投入的原料、进度和消耗数量由配置决定，可结合 JEI 和思索查看使用方法。

### 货运发信台与收信台

- 将货运发信台放在地面世界。只有放置者能打开界面，最多可输入 100 个字符，违禁词与配送站公告共用。红石通电时开始广播。待机熄灯，正常广播亮绿灯，通电但不能广播时亮红灯。
- 对着货运收信台按住右键并拖动，可设置 1～64 区块的水平接收半径。松开右键保存，按 Esc 取消。收信台每 100 tick 检查一次，收到红石上升沿时也会检查。装在 Sable 结构上时按移动后的世界坐标计算距离。
- 收信台选择放置者客户端已加载范围内最近的有效发信台。放置者须在线且处于同一维度。收信不会加载区块。机械动力显示连接器可以输出接收文字，朝向收信台的侦测器会在文字变化时输出脉冲。

## 五、自定义 NBT 文件

以下路径均相对于**当前游戏实例或服务器的根目录**，不需要修改 JAR 内的文件。

| 内容 | 存放路径 |
|---|---|
| 普通、自定义货物 NBT | `config/CreateAeroFreight/cargos/` |
| 词条货物 NBT | `config/CreateAeroFreight/cargos/modifier/` |
| 野外配送站结构 NBT | `config/CreateAeroFreight/structures/wildedispatchstaions/` |

**`wildedispatchstaions` 是实际目录名称，请保持此拼写。**

在 Editor 的「全局设定 → 货物文件」可按 NBT 设置普通和特殊订单货柜允许生成的维度、群系。也可编辑 `config/CreateAeroFreight/orders/create_aerofreight-cargo-placement-common.toml`。同一栏可填多个 ID，以逗号分隔，群系还支持 `#minecraft:is_ocean` 等标签。限制按发货站核心判定，留空表示该条件不限。词条订单沿用原有生成规则。

在编辑器中打开「全局设定 → 野外站点」，即可为每个 NBT 设置生成维度和群系。两栏都支持搜索和多选。也可以在 `config/CreateAeroFreight/stations/create_aerofreight-wild-station-structures-common.toml` 中设置。

```toml
structures = [
  "harbor.nbt|enabled=true|minimumDistance=512|chance=70%|dimensions=minecraft:overworld,example:sky|biomes=minecraft:beach,#minecraft:is_ocean"
]
```

用逗号分隔同一栏中的多个值。两栏都填写时，站点核心须同时符合一个维度和一个群系或群系标签。内置结构集的维度栏留空时使用主世界。两栏都留空时沿用原有的主世界群系标签。填写维度、群系留空时，所选维度内不限群系。抽中的模板不符合条件时跳过该候选点。已建成的站点保留。

默认货物文件：

| 文件名 | 规格：宽×高×长 |
|---|---|
| `small.nbt` | 1×1×1 |
| `medium.nbt` | 2×2×3 |
| `large.nbt` | 3×3×5 |
| `docking.nbt` | 3×3×11 |

### 添加自定义货物

1. 准备采用原版结构模板格式的 `.nbt` 文件，例如符合该格式的 Create 蓝图。
2. 将文件放入 `cargos` 文件夹。
3. 在 editor 的订单模板中选择该 NBT。
4. 配置订单类型、目的地、奖励池等参数。
5. 校验、发布并热加载。

订单可以配置多个 NBT 候选，并分别设置抽取权重。生成订单时会确定实际使用的文件，订单规格按所选 NBT 的实际尺寸显示。

文件须通过格式和读取校验。大型结构会增加生成、物理运算和同步开销，建议先在测试存档中验证。

引用货物时使用文件名，例如 `my_cargo.nbt`，不要填写绝对路径。

添加野外配送站 NBT 后，还需在 editor 的全局设定中配置对应结构及生成规则，单纯放入文件不会自动启用。

## 六、配置与游戏内编辑器

管理员可使用：

```text
/create_aerofreight editor
```

打开“订单与配置管理”界面，管理：

- 普通与特殊订单模板。
- 通用奖励、特殊奖励池和随机奖励池权重。
- 带名称、附魔等数据组件的奖励预设。
- 词条订单参数。
- 订单介绍、委托人、派系与变量文本。
- 配送站、公告和机器等全局设置。

修改后点击 **“校验、发布并热加载”**。修改只在校验成功后生效，发布失败会显示原因。

常用目录：

```text
config/CreateAeroFreight/
├─ cargos/                         货物 NBT
│  └─ modifier/                    词条货物 NBT
├─ structures/
│  └─ wildedispatchstaions/        野外配送站结构 NBT
├─ orders/                         订单配置
│  └─ introductions/               订单介绍样板
├─ rewards/                        奖励池
│  └─ presets/                     文件形式的数据组件奖励预设
├─ stations/                       配送站配置
├─ machines/                       机器配置
└─ reward-pool-weights.toml         随机奖励池权重
```

补充说明：

- 多人游戏以**服务端配置**为准，修改客户端配置不会改变服务器订单。
- **整合包若附带奖励池 TOML 文件**，须同时包含且只包含一份 `kind = "general"`、`rewards` 列表非空的通用奖励文件，默认文件名为 `general.toml`。只有 `config/CreateAeroFreight/rewards/` 中没有任何 TOML 文件时，模组才会生成默认奖励文件。只附带自定义奖励池而漏掉通用奖励文件，可能导致全新安装的实例启动失败。
- `rewardPool=auto` 表示跟随货物种类选择奖励池。
- `rewardPool=random` 表示按随机奖励池权重配置抽取。
- 奖励池出现权重与池内物品抽取权重是两项独立设置。
- 部分数据组件预设由 API 或 KubeJS 注册，在 editor 中只读，需要修改其注册代码。
- 默认订单介绍支持客户端语言翻译；管理员修改过的自定义正文保留其实际原文。

## 七、管理员指令

以下指令需要 **2 级及以上权限**。尖括号表示必填参数，方括号表示可选参数，输入时不要保留括号。

| 指令 | 功能 |
|---|---|
| `/create_aerofreight editor` | 打开游戏内配置编辑器 |
| `/create_aerofreight reload_config` | 校验并热加载模组配置 |
| `/create_aerofreight spawn_cargo` | 打开货柜生成器，需要玩家处于创造模式 |
| `/create_aerofreight list_cargos [页码]` | 浏览货物索引 |
| `/create_aerofreight list_cargos <玩家名> [页码]` | 浏览指定玩家的货物索引 |
| `/create_aerofreight cargo_info` | 查看正在看向的货物信息 |
| `/create_aerofreight cargo_info <UUID>` | 查询指定货物 |
| `/create_aerofreight clear_cargo <UUID>` | 清理指定 UUID 的货物 |
| `/create_aerofreight clear_cargos <在线玩家>` | 清理指定玩家的货物及相关订单 |
| `/create_aerofreight clear_cargos orphaned` | 清理模组判定为无有效订单关联的孤立货物 |
| `/create_aerofreight clear_cargos all` | 清理全部模组货物及相关订单 |

货物管理指令还提供 `/list_cargos`、`/cargo_info`、`/clear_cargo`、`/clear_cargos` 和 `/spawn_cargo` 简写形式。

**清理指令会实际删除货物，不能当作普通刷新指令使用。** 对于未加载的货物，清理可能需要通过持久化删除记录，在后续加载时完成。

## 八、常见问题

**接取订单后无法生成货物？**

检查平台是否已认领并启用“生成”、平台是否足够大、生成空间是否被占用，以及 NBT 文件是否有效。

**货物已经到站，却无法交付？**

确认到达的是该订单指定的目的地，货物停靠在有效的交货平台上，平台已启用“交货”，货物保持完整，且目的地区块已经加载。

**添加了 NBT，但下拉列表中没有显示？**

检查文件所在的服务器或游戏实例是否正确、目录和扩展名是否正确，再重新打开编辑器。修改后使用热加载，并查看错误提示。

**修改配置后加载失败？**

先查看聊天栏提示，再查看该实例的 `logs/latest.log`。日志会提供相关配置错误信息。修正后重新加载。

**为什么客户端和服务端需要同时更新？**

模组包含自定义界面和网络同步数据。使用不兼容版本可能无法连接或正确读取界面信息。

以上内容按当前实现整理，默认数值可能被服务器或整合包配置调整。
