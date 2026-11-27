# 系统文字与资源包翻译

## 添加或覆盖语言

本轮整理的聊天提示、订单类型、内置货物分类、系统默认站点/平台名称、公告校验、编辑器校验和数据组件预设提示，都使用客户端翻译键。
服务端发送翻译键和参数，不按服务端语言生成最终句子。相同服务器上的玩家可使用不同语言和资源包。

在有效的资源包中添加：

```text
assets/create_aerofreight/lang/<语言代码>.json
```

例如，`fr_fr.json` 可以覆盖：

```json
{
  "screen.create_aerofreight.order_type.normal": "Normal",
  "screen.create_aerofreight.order_type.express": "Express",
  "screen.create_aerofreight.order_type.long_haul": "Longue distance",
  "screen.create_aerofreight.order_type.ultra_long_haul": "Très longue distance",
  "screen.create_aerofreight.order_badge.friend": "AMI",
  "screen.create_aerofreight.order_badge.return": "RET",
  "screen.create_aerofreight.wild_station_name": "Station de livraison sauvage",
  "screen.create_aerofreight.platform_default_name": "Plateforme %s",
  "message.create_aerofreight.validation.preset_missing": "Préréglage introuvable : %s",
  "message.create_aerofreight.validation.announcement_length": "L'annonce contient %s caractères ; la limite est %s."
}
```

完整键集合以模组内 `assets/create_aerofreight/lang/en_us.json`、`zh_cn.json` 为准。
未覆盖的键沿用 Minecraft 的语言回退机制；无需在 Java 中增加语言判断，也无需修改服务器配置。

## 参数和宽度

- 保留 `%s` 占位符的数量和含义；需要调整顺序时可使用 `%1$s`、`%2$s`。
- 带参数的翻译中，字面百分号写成 `%%`，例如 `100%%`。
- 参数可能包含另一段可翻译文本，例如接单提示里的订单类型和货物种类；不要把参数固定写入句子。
- “友/返”标记按翻译后的实际字体宽度留出空间。建议使用简短缩写，避免标题可用空间过小。

## 原文与存档

- 玩家名称、公告正文、管理员自定义货物名称、配置 ID、NBT 文件名等保持原文；不会自动机器翻译。
- 内部订单类型、货物分类 ID 和已有订单字段保持原值。翻译只影响显示。
- 平台增加可选的 `DefaultName` 标记，用于区分系统默认名与玩家自定义名。已有存档缺少此标记时，按历史默认命名形式识别；原名称不改写。
- 平台名称输入框保留存储原文，列表等显示标签使用默认名翻译，避免打开并保存界面时把译文误写成自定义名称。
- 老存档中曾被玩家明确命名为“平台1”等历史默认形式的名字无法从旧数据中可靠区分。更新后重新保存该名称，即明确作为自定义名称，之后不会被翻译或自动重新编号。
- 介绍正文、委托人/派系配置等管理员编写的内容仍按原有配置规则处理；本文不会将配置正文自动转换为翻译键。

## 默认订单介绍

新生成的内置默认介绍支持客户端资源包翻译。五种样板的名称、标题、四篇正文、委托人、派系和签名，
以及规格、运输要求、距离等级等变量文本，都收录在标准 `lang/en_us.json` 和 `lang/zh_cn.json` 中。
为其他语言添加相应 JSON 文件即可，不需要增加 Java 中的语言判断。

键的格式如下（`travel_journal` 为航路手记，其余样板 ID 同配置目录）：

```json
{
  "introduction.create_aerofreight.travel_journal.name": "Carnet de route",
  "introduction.create_aerofreight.travel_journal.title": "Au prochain pilote",
  "introduction.create_aerofreight.travel_journal.body.1": "Destination : ${destination}\nCargaison : ${cargo_description}\nDistance : ${distance}",
  "introduction.create_aerofreight.travel_journal.commissioner.ai_luo": "Ai Luo",
  "introduction.create_aerofreight.travel_journal.faction": "Guilde des navigateurs",
  "introduction.create_aerofreight.travel_journal.signature": "Bon voyage, ${commissioner}",
  "introduction.create_aerofreight.variable.cargo_description_medium": "un lot de ${cargo_type}"
}
```

介绍文本使用 `${变量名}`，不是系统消息的 `%s`。可用变量为：
`order_id`、`order_type`、`cargo_type`、`cargo_template`、`cargo_size`、`cargo_scale`、`cargo_description`、
`scale_intro`、`distance`、`distance_tier`、`destination`、`commissioner`、`faction`、`delivery_priority`、
`deadline_note`、`cargo_handling`、`route_note`。
变量文本可以引用其他变量；循环引用、未知变量或超长文本会让相应字段回退到保存的原文。
玩家站名和自定义货物类别等运行时原文作为文字插入，不会被再次解释为变量。

服务端仅在所选正文、标题、签名、样板名称、完整变量词库、所选委托人及派系名称均与内置默认内容一致时，
附加默认介绍翻译信息。仅保留默认 ID、但改写实际文字的配置不会启用此功能。
翻译信息还绑定生成时的完整介绍文字；快照文字后来被修改后，旧翻译信息不能覆盖它。
匹配规则、出现权重、颜色、布局和头像不被翻译改写。

存档始终保留完整原文，客户端翻译结果不回写存档或服务器配置。
语言切换及资源包重载会刷新显示。未提供的语言键先使用 Minecraft 的标准语言回退；
仍缺失的介绍字段使用该订单保存的原文，不显示裸翻译键。
旧订单不通过 ID 猜测翻译：没有新翻译信息的旧订单保留原文；已有旧英文快照的订单继续保留原有英文切换。
编辑器中的配置输入框仍编辑服务端原文，避免把客户端译文保存为服务器自定义内容。

## 同步与扩展代码

当前网络协议登记版本为 `13`，服务端和客户端应同步更新，以正确读取默认介绍的翻译信息等同步字段。

普通聊天优先直接发送 `Component.translatable(key, args...)`，参数中的内置名称也应是可翻译的 Component。
不能在服务端先调用 `getString()` 再发送，否则会固定为服务端解析的文字。

对于仍使用 String 的内部诊断接口，`LocalizedMessages.text(key, fallback, args...)` 保留翻译信息，接收端通过 `LocalizedMessages.component(value)` 还原。
嵌套校验原因也保留各自的翻译键。`failure/stateFailure` 让日志保留可读原因，传送错误时使用 `detail(exception)` 取得语言无关的数据。
这些字符串仅用于运行时系统消息，不应写入订单标识、公告正文或玩家自定义名称。
