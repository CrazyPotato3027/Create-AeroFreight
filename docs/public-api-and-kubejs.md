English comes first, followed by Chinese. / 英文在前，中文在后。

# Create AeroFreight Public API and KubeJS Integration

This guide covers Create AeroFreight public API **version 14** and its stable extension points for other mods and KubeJS scripts.

## 1. Scope and Lifecycle

- Mod ID `create_aerofreight`
- Java API base package `cn.blockforge.generated.createareofreight.api`
- Public API version `CreateAeroFreightApi.VERSION == 14`
- Minimum KubeJS version `2101.7.0`
- Call the Java registration methods during mod startup. Registration rejects duplicate stable IDs.
- Call the client GUI API only during initialization on the physical client.
- Order and cargo lifecycle events fire only on the logical server and cannot be cancelled.
- Place KubeJS static registration handlers in `startup_scripts`. Restart the game or server after editing them. `/kubejs reload` does not rebuild the static registries.
- Place KubeJS lifecycle listeners in `server_scripts`. They can reload with the server scripts.
- The bridge classes load only when KubeJS is installed. The base mod works independently.

Other mods can check the API version at startup.

```java
if (CreateAeroFreightApi.VERSION < 12) {
    throw new IllegalStateException("Create AeroFreight API 12 or later is required");
}
```

## 2. Java Registration API

Use `CreateAeroFreightApi` for registration and lookups.

| Method | Purpose |
|---|---|
| `registerRewardPoolSource(RewardPoolSource)` | Register default reward entries that are merged by cargo type |
| `registerRewardStackCustomizer(RewardStackCustomizer)` | Modify components, enchantments, or other mods' data during reward stack creation |
| `registerRewardStackPreset(RewardStackPreset)` | Register a data component preset for use in config files and the Editor |
| `rewardStackPresetIds()` | Get an immutable list of registered preset IDs |
| `registerCargoSpecification(CargoSpecification)` | Register a physical cargo specification |
| `cargoSpecifications()` | Get an immutable snapshot of the cargo specifications |
| `registerModifier(ModifierDefinition, boolean)` | Register a modifier and specify whether it is the default for its category |
| `modifierDefinitions()` | Get an immutable snapshot of the modifier definitions |
| `registerStationStructure(StationStructureVariant)` | Register a code-defined Wilderness Dispatch Station variant |
| `registerStationTemplate(ResourceLocation, ResourceLocation, int)` | Register a station NBT template from a data pack |
| `registerStationStructureSet(StationStructureSet)` | Enable Wilderness Dispatch Station recognition for a structure set registered in the world |
| `registerOrderIntroductionVariable(ResourceLocation, OrderIntroductionVariable)` | Register a computed placeholder for order introductions |

### 2.1 Reward Pools

A `RewardPoolSource` supplies a unique ID, its availability, the cargo types it covers, and the reward entries for each type. The Chinese strings in this example are cargo type keys used by the mod.

```java
CreateAeroFreightApi.registerRewardPoolSource(new RewardPoolSource() {
    @Override
    public String id() {
        return "example:additional_rewards";
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public Set<String> cargoTypes() {
        return Set.of("机械", "稀有");
    }

    @Override
    public List<RewardEntry> rewardsFor(String cargoType) {
        if ("机械".equals(cargoType)) {
            return List.of(new RewardEntry("minecraft:iron_ingot", 2.0, 1.0));
        }
        return List.of();
    }
});
```

The full `RewardEntry` constructor takes the following arguments.

```java
new RewardEntry(
    "minecraft:diamond_sword", // Item ID
    0.25,                      // Chance weight, greater than 0
    1.0,                       // Quantity weight, greater than 0
    false,                     // Guaranteed appearance
    0,                         // Fixed count. 0 disables it, maximum 4096
    "example:dispatcher_blade"// Data component preset. Empty means no preset
);
```

A reward pool can contain multiple preset rewards. Entries can share the same base item with different presets. Each entry references at most one preset.

The corresponding configuration syntax is shown below.

```toml
rewards = [
    "minecraft:diamond_sword=0.25,1.0;preset=example:dispatcher_blade",
    "minecraft:emerald=1.0,1.0;guaranteed=true;fixed=3",
]
```

### 2.2 Data Component Presets

A `RewardStackPreset` binds a stable preset ID to one base item. AeroFreight applies the preset before running any `RewardStackCustomizer`.

```java
CreateAeroFreightApi.registerRewardStackPreset(new RewardStackPreset() {
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("example", "dispatcher_blade");
    private static final ResourceLocation ITEM =
            ResourceLocation.withDefaultNamespace("diamond_sword");

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public ResourceLocation itemId() {
        return ITEM;
    }

    @Override
    public ItemStack apply(ItemStack stack, RewardStackContext context) {
        ItemStack result = stack.copy();
        result.set(DataComponents.CUSTOM_NAME, Component.literal("Dispatcher Blade"));
        return result;
    }
});
```

`RewardStackContext` provides the following values.

| Field | Meaning |
|---|---|
| `registries()` | Current registry access |
| `rewardSeed()` | Stable random seed for the locked-in reward |
| `stackIndex()` | Index of the stack when one reward is split into multiple stacks |
| `presetId()` | Active preset ID, or `null` when the reward uses no preset |

If a preset is missing or its base item differs from the reward item, the mod keeps the original item and logs a warning. The Editor rejects this configuration at publish time.

### 2.3 Reward Stack Customizers

Use a customizer to generate components for an item type or to integrate item metadata from another mod.

```java
CreateAeroFreightApi.registerRewardStackCustomizer(new RewardStackCustomizer() {
    @Override
    public String id() {
        return "example:diamond_marker";
    }

    @Override
    public boolean supports(ResourceLocation itemId) {
        return itemId.equals(ResourceLocation.withDefaultNamespace("diamond"));
    }

    @Override
    public ItemStack customize(ResourceLocation itemId, ItemStack stack,
                               RewardStackContext context) {
        ItemStack result = stack.copy();
        // Use context.rewardSeed() and context.stackIndex() for reproducible results.
        return result;
    }
});
```

For API and KubeJS presets, AeroFreight creates the base item, applies the data component preset, and runs all matching customizers in registration order. Reward previews and delivery use the same creation process. Presets imported from the main hand through the Editor preserve the complete item components and bypass customizers, so fixed enchantments and other imported data cannot be randomized again.

### 2.4 Cargo Specifications

A `CargoSpecification` defines dimensions, core and shell blocks, random order eligibility, docking behavior, and reward scaling. Each dimension must be positive.

```java
CreateAeroFreightApi.registerCargoSpecification(new CargoSpecification(
    ResourceLocation.fromNamespaceAndPath("example", "compact_cargo"),
    1, 1, 2,
    () -> EXAMPLE_CORE.get(),
    () -> EXAMPLE_SHELL.get(),
    true,                 // Eligible for random orders
    false,                // Docking cargo
    List.of(),            // Legacy core blocks to recognize
    2,                    // Reward unit scale
    1                     // Number of special reward draws
));
```

To use the mod's volume-based interpolation when no reward parameters are specified, call `CargoRewardProfile.forDimensions(width, height, length)`. The built-in sizes retain their established values for `1×1×1`, `2×2×3`, `3×3×5`, and `3×3×11`.

### 2.5 Order Modifiers

```java
CreateAeroFreightApi.registerModifier(
    new ModifierDefinition(
        "example:fragile",
        ModifierCategory.STRENGTH,
        "modifier.example.fragile",
        "modifier.example.fragile.effect",
        5,
        "fragile"
    ),
    false
);
```

The built-in categories are `DIAMETER`, `LENGTH`, `FRICTION`, `MASS`, `ELASTICITY`, `STRENGTH`, `ORDER_TYPE`, `DEADLINE`, and `REWARD_POOL`. Each built-in category can have at most one default modifier. `nameKey` and `effectKey` normally contain translation keys. Prefix a value with `literal:` to display it as literal text.

API version 13 adds `ModifierCategory.CUSTOM`. Players can select multiple custom modifiers. The optional final `ResourceLocation exclusiveGroup` parameter on `ModifierDefinition` creates an exclusive subgroup. Selecting another modifier with the same group ID replaces the current choice. A modifier with no group can be selected independently. Two mods can agree on the same namespaced group ID to share a subgroup. The six-argument constructor still works with no group.

```java
CreateAeroFreightApi.registerModifier(
    new ModifierDefinition(
        "example:bonus_pay", ModifierCategory.CUSTOM,
        "modifier.example.bonus_pay", "modifier.example.bonus_pay.effect",
        5, "bonus_pay", ResourceLocation.fromNamespaceAndPath("example", "freight_bonus")
    ),
    false
);
```

Pass `false` for `defaultForCategory` when registering custom modifiers. Use a namespaced ID for each modifier. Each selected modifier contributes its score once to the existing reward multiplier. The extension can read the selected IDs from the comma-separated third field of `FreightOrderSnapshot.modifierData()` (`v1|1|id1,id2,...`) and implement additional effects through order events. Keep the modifier ID and its group ID stable after publication.

### 2.6 Wilderness Dispatch Station Structures

Register a simple NBT template directly.

```java
CreateAeroFreightApi.registerStationTemplate(
    ResourceLocation.fromNamespaceAndPath("example", "remote_station"),
    ResourceLocation.fromNamespaceAndPath("example", "remote_station"),
    10
);
```

For a more complex structure, implement `StationStructureVariant` with `id()`, `selectionWeight()`, and `place(...)`. The variant places its contents within the station footprint defined by AeroFreight.

### 2.7 External Structure Sets

Minecraft controls natural generation through `worldgen/structure_set`, structures, template pools, and NBT. An AeroFreight declaration identifies the structures to inspect. Put `create_aerofreight:dispatch_station` in the template for a Wilderness Dispatch Station, or `create_aerofreight:dedicated_line_station` for a public Dedicated Line Station. The generated block determines the station type, including when a structure contains both.

For a vanilla data pack, enable a pack with `pack_format: 48` in the world's `datapacks/` folder. Save the declaration as `data/example/create_aerofreight/station_structure_sets/harbors.json`. Its stable ID is `example:harbors`.

```json
{
  "structure_set": "example:harbors",
  "structures": ["example:coastal_harbor"],
  "dimensions": ["minecraft:overworld"]
}
```

`structure_set` refers to a registered structure set. `structures` lists the structures in that set eligible for orders, and `dimensions` lists the dimensions where the mod recognizes them. Both lists need at least one entry. The declaration and the structure set can use different namespaces. A mod JAR can supply server data at the same path, and a KubeJS modpack can put the declaration under `kubejs/data/`. Restart the server or reopen the single-player world after changing world generation definitions. Existing chunks keep their generated structures.

Java mods can register the same declaration during startup.

```java
import cn.blockforge.generated.createareofreight.api.CreateAeroFreightApi;
import cn.blockforge.generated.createareofreight.api.station.StationStructureSet;
import net.minecraft.resources.ResourceLocation;
import java.util.Set;

CreateAeroFreightApi.registerStationStructureSet(new StationStructureSet(
    ResourceLocation.parse("example:harbors"),
    ResourceLocation.parse("example:harbors"),
    Set.of(ResourceLocation.parse("example:coastal_harbor")),
    Set.of(ResourceLocation.parse("minecraft:overworld"))
));
```

- Vanilla random spread and concentric rings placements support orders to stations before their chunks generate. The server selects a structure using the world's active generation conditions and weights, then obtains the core's world coordinates from the vanilla jigsaw layout. The core can be in a child piece. To predict the core, the mod needs a recognizable rigid template piece with an empty processor list and identical core coordinates across all palettes. The search allows up to 512 blocks along each horizontal axis between the core and the start chunk.
- For custom placement types, layouts containing a `list_pool_element`, and other structures whose core cannot be predicted, the mod recognizes the actual core when its chunk loads normally. Prediction and registration require only the core. Deliveries still use the freight platform present in the world.
- Dedicated Line Stations are registered only after the generated core is confirmed. They do not get predicted coordinates or advance orders. A registered station becomes selectable even before it has joined a line. Nearby freight platforms at the floor level directly below the core are bound separately within the structure's pieces once the necessary chunks are loaded.
- Predictions are cached by world, structure set, and start chunk. Stations issuing orders can share the results. Prediction never forces chunks to load. After a data pack reload or server restart, later searches revalidate unconfirmed external predictions. Confirmed cores and accepted order coordinates are retained.
- Turning off `generateWildDispatchStations` stops natural generation and advance orders for the mod's two Wilderness Dispatch Station structure types. External stations using vanilla or third-party structure types still generate under their own rules, and remain eligible for advance orders when they meet the prediction requirements above.

### 2.8 Custom Order Introduction Variables

Since API 12, extensions can register a namespaced ID during startup and use it in an introduction title, body, or signature. Use a token such as `${example:freight_money}` in the Editor or the introduction content TOML. Text in the template's existing `variables.toml` can also reference the token.

```java
CreateAeroFreightApi.registerOrderIntroductionVariable(
    ResourceLocation.fromNamespaceAndPath("example", "freight_money"),
    order -> Long.toString(order.distanceBlocks() * 2L)
);
```

For a 500-block order, `Base pay: ${example:freight_money} credits` displays `Base pay: 1000 credits`. A ViScriptShop integration can reuse the same pricing rule in its settlement script.

`OrderIntroductionVariableContext` is an immutable record with the following accessors.

| Accessors | Order data |
|---|---|
| `orderId()`, `templateId()`, `templateSource()`, `orderType()`, `express()` | Order identity, source, and type |
| `cargoType()`, `cargoTemplate()`, `width()`, `height()`, `length()`, `weight()` | Cargo and dimensions |
| `distanceBlocks()`, `sourceStation()`, `destination()`, `destinationName()`, `dimension()` | Route. Distance is horizontal and measured in blocks |
| `rewardPool()`, `rewardScalePercent()`, `payout()`, `timeLimitTicks()` | Configured reward pool or modifier pool type, scaling, XP calculation input, and time limit |
| `generalRewardsEnabled()`, `specialRewardsEnabled()`, `experienceRewardEnabled()` | Built-in reward switches |

The logical server calls each referenced provider once per generated introduction and saves the expanded text in the existing order snapshot. Existing saved introductions retain their text. If a provisional wilderness order is reassigned, the replacement introduction uses the new destination and distance. Providers should return quickly and have no side effects. Order generation can occur before the carrier is known. Final delivery-time bonuses belong in the settlement handler.

Duplicate IDs are rejected. Return a string of up to 1,024 characters. An empty string removes the token. An unregistered ID, a `null` return, or a failed provider leaves the token visible. Callback results are inserted literally. Editing a default introduction to use custom variables follows the same translation rules as other customized content.

## 3. Java Lifecycle Events

Register listeners on the NeoForge event bus.

```java
NeoForge.EVENT_BUS.addListener(ExampleEvents::onOrderCompleted);

private static void onOrderCompleted(OrderCompletedEvent event) {
    ServerPlayer owner = event.owner();
    ServerPlayer submitter = event.submitter();
    FreightOrderSnapshot order = event.order();
}
```

These events are notifications and cannot be cancelled. Use the read-only snapshots supplied by the public API.

### 3.1 Order Events

| Event | When it fires | Additional fields |
|---|---|---|
| `OrderAcceptedEvent` | After the order, physical cargo, and player's active order record are created | None |
| `OrderCompletedEvent` | After submission, reward settlement, and removal of the active order | `submitter()`, `destinationStation()` |
| `OrderCancelledEvent` | After an unfinished order is removed from the active records | `reason()` |

All order events provide the following accessors.

- `level()` returns the logical server world.
- `ownerId()` returns the order owner's UUID.
- `owner()` returns the online player instance. It can be `null` during offline cleanup.
- `order()` returns an immutable `FreightOrderSnapshot`.

`FreightOrderSnapshot` fields

| Field | Meaning |
|---|---|
| `id` | Order instance ID |
| `templateId` | ID of the template that generated the order. Empty if the source cannot be recovered from old data |
| `templateSource` | `NORMAL`, `SPECIAL`, `MODIFIER`, `ANIMAL`, or `UNKNOWN` |
| `cargoType`, `rewardPool`, `orderType` | Cargo type, reward pool, and order type |
| `express`, `distanceBlocks`, `weight` | Express status, distance in blocks, and weight |
| `width`, `height`, `length` | Cargo dimensions, or the minimum cage dimensions for an animal order |
| `payout` | Configured experience reward for the order |
| `timeLimitTicks`, `acceptedAt`, `deadline` | Time limit and timestamps |
| `rewardScalePercent`, `rewardSeed` | Reward multiplier as a percentage and stable random seed |
| `sourceStation`, `destination`, `destinationName` | Source station, destination, and destination name |
| `cargoOrigin`, `cargoId` | Cargo origin and cargo UUID. For an animal order, the origin is the source station and the cargo UUID is `null`. |
| `animalRequirement` | For `ANIMAL` orders, the immutable `AnimalOrderRequirement`. Returns `null` for other orders. |
| `modifierData` | Modifier order data. Empty for orders without modifiers |
| `deliveryIntegrity` | Cargo integrity at submission, from `0.0` to `1.0` |
| `generalRewardsEnabled` | Whether the mod grants its general item rewards |
| `specialRewardsEnabled` | Whether the mod grants its special item rewards |
| `experienceRewardEnabled` | Whether the mod grants its experience reward |

Use `normalTemplate()`, `specialTemplate()`, and `modifierOrder()` for common checks.

Since API version 11, Java and KubeJS can read all three reward switches from the immutable snapshot. Configure each normal, special, or animal order template in the `editor`, or add `generalRewards=false`, `specialRewards=false`, and `experienceReward=false` to the template row as needed. The modifier order TOML has global switches with the same names. The mod stores the switches when it creates the order. All three default to enabled for older orders without saved switches and for calls to the original Java snapshot constructors.

Disabling an item reward category skips its preview, draw, and item construction. Disabling special rewards also skips random pool selection and default pool fallback. Successful deliveries still fire Java `OrderCompletedEvent` and KubeJS `orderCompleted`, so extensions can grant their own rewards through those events.

`OrderCancellationReason` values are `PLAYER_REQUEST`, `EXPIRED`, `ADMINISTRATOR`, `CARGO_LOST`, `PLATFORM_CLEARED`, and `UNKNOWN`.

#### Animal order templates

Configure the species list in **Global → Available Animals** and the templates in **Orders → Animal Orders** in the `editor`. Both are stored in `config/CreateAeroFreight/orders/create_aerofreight-animal-orders-common.toml`. Define templates in this file or through the editor.

```toml
animals = ["minecraft:sheep|weight=1|danger=1|maxQuantity=3"]
orders = ["sheep_delivery|chance=0.25|species=minecraft:sheep|quantity=2|adultOnly=true|type=normal|rewardPool=auto"]
```

- An `animals` entry defines a species, its relative random weight, its danger multiplier (default `1`), and its maximum quantity per order (default `1`, up to `64`). A weight of `0` excludes the species from random selection, while a template can still specify it as its sole candidate. The optional `cage` field overrides the automatically determined minimum cage as `width x height`, for example `cage=2x3`.
- An `orders` row starts with the template ID. Set `chance` to a relative template weight greater than `0` and at most `1`. `species` accepts comma-separated entity IDs from the available species list. Omit it to use the entire list. `quantity=0` draws a quantity from `1` through the chosen species' limit. A fixed quantity excludes species with a lower limit. Set `adultOnly=true` to require adult animals.
- Animal templates support the usual order type, destination, distance, introduction, and reward settings. The selected species determines the cage size. Animal templates do not accept cargo NBT files.
- Accepting an animal order records the requirement without spawning cargo. On delivery, the station removes the required matching animals from eligible cages and leaves the cages and ship in place. Use `OrderCompletedEvent` or `orderCompleted` to handle settlement. `order.animalRequirement()` exposes `species()`, `quantity()`, `adultOnly()`, `cageWidth()`, `cageHeight()`, and `dangerMultiplier()`.

### 3.2 Cargo Events

| Event | When it fires | Additional fields |
|---|---|---|
| `CargoGeneratedEvent` | After the physical cargo is assembled and its identity is written and indexed | `actor()`, `reason()` |
| `CargoDamagedEvent` | Before a confirmed action removes a block from registered cargo | `blockPosition()`, `blockState()`, `actor()`, `cause()` |
| `CargoSubmittedEvent` | After the destination station confirms and accepts the cargo | `order()`, `carrier()`, `submitter()`, `destinationStation()` |
| `CargoDeletedEvent` | After logical cargo deletion is committed | `actor()`, `reason()` |

All cargo events provide `level()` and an immutable `cargo()`. `FreightCargoSnapshot` contains the following fields and methods.

- `cargoId`, `orderId`, `cargoType`, `ownerId`
- `dimension`, `position`
- `width`, `height`, `length`
- `acceptedAt`
- `orderBound()` indicates whether an order is bound to the cargo

`actor()` can be `null` for automatic generation and background cleanup. `position` can be `null` when the cargo is unloaded or pending deletion.

Generation reasons are `ORDER_ACCEPTED`, `CREATIVE_GENERATOR`, `BLOCK_PLACEMENT`, and `OTHER`.

Damage causes are `PLAYER_BREAK`, `COLLISION`, and `OTHER`. `CargoDamagedEvent.blockPosition()` gives the coordinates inside the Sable sublevel.

Deletion reasons are `SUBMITTED`, `ORDER_CANCELLED`, `EXPIRED`, `ADMINISTRATOR`, `ORPHAN_CLEANUP`, `PLATFORM_CLEARED`, `FELL_OUT_OF_WORLD`, `INTERNAL_ROLLBACK`, and `UNKNOWN`.

Each cargo UUID emits at most one deletion event per lifecycle. Cleanup of unloaded cargo data on disk may still be running in the background when the event fires.

## 4. Client GUI and Artwork API

Use `CreateAeroFreightClientApi` on the physical client.

### 4.1 GUI Decoration Renderers

```java
CreateAeroFreightClientApi.registerStationGuiRenderer(
    ResourceLocation.fromNamespaceAndPath("example", "watermark"),
    StationGuiLayer.FOREGROUND,
    (context, graphics, mouseX, mouseY, partialTick) -> {
        // Draw only.
    }
);
```

The rendering layers run in this order.

- `BACKGROUND` after the fixed background and before order contents.
- `CONTENT` after the built-in order contents and before buttons.
- `FOREGROUND` after buttons and hint text.

`StationGuiContext` provides the screen type, page, GUI bounds, station coordinates, order count, and management permissions. Screen types are `WILD_STATION` and `PLAYER_STATION`. Pages are `ORDERS`, `FRIENDS`, and `SUBMISSIONS`.

### 4.2 Order Card Icons

```java
CreateAeroFreightClientApi.registerStationGuiIcon(
    StationGuiIconKind.CARGO_TYPE,
    "机械",
    ResourceLocation.fromNamespaceAndPath("example", "station_icons/machinery")
);
```

Icon kinds are `ORDER_TYPE`, `CARGO_TYPE`, and `REWARD_POOL`.

### 4.3 Order Introduction Layouts

```java
CreateAeroFreightClientApi.registerOrderIntroductionLayout(
    ResourceLocation.fromNamespaceAndPath("example", "terminal"),
    new OrderIntroductionLayoutRenderer() {
        @Override
        public void renderHeader(OrderIntroductionLayoutContext context,
                                 GuiGraphics graphics) {
            // Draw the header.
        }
    }
);
```

Match the layout ID to the introduction template's `layout` setting. Override `bodyLines(...)` to control wrapping for the body and signature, or `renderBodyLine(...)` to draw each line. The host screen handles panel bounds, clipping, and scrolling. The client falls back to the built-in layout when the custom layout is unavailable.

### 4.4 Resource Pack Overrides

`StationGuiSprites` exposes fixed sprite IDs for wilderness and player stations.

- `background`
- `order_card`
- `details_panel`
- `scrollbar_track`
- `scrollbar_thumb`
- `button`
- `button_hovered`
- `button_disabled`
- `foreground`

Sprite paths in a resource pack

```text
assets/create_aerofreight/textures/gui/sprites/station/wild/...
assets/create_aerofreight/textures/gui/sprites/station/player/...
```

Resource packs can replace these fixed assets. A registered renderer can add dynamic content.

A resource pack can set the font ID, text colors, and theme mode in `assets/create_aerofreight/freight_gui_theme.json`. See the [Dispatch Station GUI Artwork Guide](station-gui-art.md) for fields, font providers, and compatibility with older packs. That guide is bundled with this document under `META-INF/create_aerofreight/` in the JAR.

See the [Block Texture Paths and Resource Pack Overrides](block-textures.md) guide for block textures.

## 5. KubeJS Startup Registration Events

Place the following handlers in `kubejs/startup_scripts/`.

### 5.1 `registerRewardPresets`

```js
AeroFreightEvents.registerRewardPresets(event => {
  event.preset('example:dispatcher_blade', 'minecraft:diamond_sword')
    .name('Dispatcher Blade')
    .lore('Issued by AeroFreight Dispatch')
    .lore('Keep in a safe place')
    .enchant('minecraft:sharpness', 5)
    .customData('{aerofreight_reward:1b,rank:"dispatcher"}')
    .register()
})
```

Builder methods

| Method | Purpose |
|---|---|
| `name(text)` | Set a literal item name |
| `lore(line)` | Add one lore line. Can be called repeatedly |
| `enchant(id, level)` | Add an enchantment with a level from `1` to `255` |
| `customData(snbt)` | Set the `minecraft:custom_data` compound |
| `components(snbt)` | Apply a full data component compound |
| `componentPatch(snbt)` | Alias for `components` |
| `register()` | Register immediately. Otherwise the event registers the preset when it ends |

Example with a complete component compound

```js
AeroFreightEvents.registerRewardPresets(event => {
  event.preset('example:component_item', 'minecraft:paper')
    .components('{"minecraft:custom_name":\'"AeroFreight Voucher"\',"minecraft:custom_model_data":{floats:[1.0f]}}')
})
```

Each preset ID must be unique and stays bound to the base item ID used at registration.

### 5.2 `registerRewardPools`

```js
AeroFreightEvents.registerRewardPools(event => {
  event.source('example:delivery_rewards')
    .add('default', 'minecraft:iron_ingot', 10.0, 5.0)
    .addGuaranteed('农产', 'minecraft:emerald', 1.0)
    .addFixed('机械', 'minecraft:diamond', 2)
    .addPreset('稀有', 'example:dispatcher_blade', 0.25, 1.0)
})
```

Available methods

```text
add(cargoType, itemId, chanceWeight, quantityWeight)
add(cargoType, itemId, chanceWeight, quantityWeight, guaranteed, fixedCount)
add(cargoType, itemId, chanceWeight, quantityWeight, guaranteed, fixedCount, presetId)
addPreset(cargoType, presetId, chanceWeight, quantityWeight)
addGuaranteed(cargoType, itemId, quantityWeight)
addFixed(cargoType, itemId, count)
```

`addPreset` looks up the preset's base item automatically. Register the preset through `registerRewardPresets` first.

### 5.3 `customizeReward`

This startup handler targets an item ID. It runs after the preset is applied whenever the mod builds a reward stack for a preview or delivery.

```js
AeroFreightEvents.customizeReward('minecraft:diamond', event => {
  const stack = event.stack
  stack.setHoverName(Text.of('AeroFreight Diamond'))
  event.stack = stack
})
```

The event exposes `itemId`, `stack`, `registries`, `rewardSeed`, `stackIndex`, `presetId`, and `context`. `presetId` is `null` when the stack uses no preset.

### 5.4 `registerCargoSpecifications`

```js
AeroFreightEvents.registerCargoSpecifications(event => {
  event.create(
    'example:compact_cargo',
    1, 1, 2,
    'example:cargo_core',
    'example:cargo_shell'
  )
    .randomOrderEligible(true)
    .dockingCargo(false)
    .compatibleCore('example:legacy_core')
    .rewardUnitScale(2)
    .specialtyDrawCount(1)
    .register()
})
```

To register a simple specification, call this method directly.

```js
event.register(id, width, height, length, coreBlock, shellBlock, randomOrderEligible)
```

If you omit the reward unit scale or the number of special reward draws, AeroFreight derives the missing values from the cargo dimensions.

### 5.5 `registerModifiers`

```js
AeroFreightEvents.registerModifiers(event => {
  event.register(
    'example:fragile',
    'strength',
    'modifier.example.fragile',
    'modifier.example.fragile.effect',
    5,
    'fragile',
    false
  )
})
```

The optional seventh argument makes the modifier the default for its category. Omit it to use `false`. Category names are case-insensitive, and hyphens are converted to underscores.

For a custom modifier, use `'custom'` as the category and `false` for the default flag. Pass a namespaced group ID as the optional eighth argument. The example registers two choices in the same exclusive subgroup.

```js
AeroFreightEvents.registerModifiers(event => {
  event.register('example:bonus_pay', 'custom',
    'modifier.example.bonus_pay', 'modifier.example.bonus_pay.effect',
    5, 'bonus_pay', false, 'example:freight_bonus')
  event.register('example:higher_pay', 'custom',
    'modifier.example.higher_pay', 'modifier.example.higher_pay.effect',
    10, 'higher_pay', false, 'example:freight_bonus')
})
```

Omit the group argument to allow the modifier to be selected independently. To localize the subgroup label, define `modifier_group.example.freight_bonus` in the language files. If no translation is available, the ticket displays the group ID. In a scripted ticket, if several IDs belong to the same subgroup, the last one takes effect.

#### Create a Modifier Order Ticket with preselected modifiers

In KubeJS 7.2 for Minecraft 1.21.1, use `Item.of(...)` in a server script to create a ticket with the `create_aerofreight:modifier_order_data` item component. This example creates a confirmed ticket with Express and a ×0.5 delivery time limit.

```js
const ticket = Item.of(
  'create_aerofreight:modifier_order_ticket[create_aerofreight:modifier_order_data="v1|1|create_aerofreight:order/express,create_aerofreight:deadline/x050"]'
)
```

- `v1|1|` creates a confirmed ticket. Right-click a Player Dispatch Station with the ticket to try to generate an order.
- `v1|0|` preselects the modifiers and leaves the ticket editable. Right-click the ticket to review the selection and confirm it.
- List registered modifier IDs after the last `|`, separated by commas. The station still checks whether the combination is valid. For example, a time-limit modifier requires Express.

### 5.6 `registerStationStructures`

```js
AeroFreightEvents.registerStationStructures(event => {
  event.registerTemplate(
    'example:remote_station',
    'example:remote_station',
    10
  )
})
```

`registerTemplate` registers an NBT template. Use `registerStructureSet` on the same startup event to integrate a structure set already registered by a data pack or mod.

```js
AeroFreightEvents.registerStationStructures(event => {
  event.registerStructureSet(
    'example:harbors',
    'example:harbors',
    ['example:coastal_harbor'],
    ['minecraft:overworld']
  )
})
```

Put this handler in `kubejs/startup_scripts/`. The structure set itself can come from `kubejs/data/` or from `ServerEvents.generateData` in `kubejs/server_scripts/`. Both follow the [external structure set rules](#27-external-structure-sets).

### 5.7 `registerOrderIntroductionVariables`

Place the registration in `kubejs/startup_scripts/` and restart after changing it. This example is the KubeJS equivalent of the Java registration in [Custom Order Introduction Variables](#28-custom-order-introduction-variables). Register the ID in one place.

```js
AeroFreightEvents.registerOrderIntroductionVariables(event => {
  event.register('example:freight_money', order =>
    String(order.distanceBlocks() * 2))
})
```

Enter `Base pay: ${example:freight_money} credits` in the introduction. To pay the player, apply your currency integration separately in `AeroFreightEvents.orderCompleted` in `kubejs/server_scripts/`.

## 6. KubeJS Server Lifecycle Events

Place these listeners in `kubejs/server_scripts/`.

### 6.1 Order Events

```js
AeroFreightEvents.orderAccepted(event => {
  console.info(`Player ${event.ownerId} accepted order ${event.orderId}`)
  console.info(`Source ${event.templateSource}, template ${event.templateId}`)
})

AeroFreightEvents.orderCompleted(event => {
  console.info(`Player ${event.submitter.name.string} submitted order ${event.orderId}`)
})

AeroFreightEvents.orderCancelled(event => {
  console.info(`Order ${event.orderId} cancelled (${event.reason})`)
})
```

Common fields

- `level`
- `ownerId`
- `owner`, which can be `null` during offline cleanup
- `order`, the complete `FreightOrderSnapshot`
- `orderId`
- `templateId`
- `templateSource`, one of `normal`, `special`, `modifier`, `animal`, or `unknown`

`orderCompleted` also exposes `submitter` and `destinationStation`. `orderCancelled` also exposes `reason` as a lowercase string.

The following listener tests whether both built-in item reward categories are disabled.

```javascript
AeroFreightEvents.orderCompleted(event => {
  const order = event.order
  if (!order.generalRewardsEnabled() && !order.specialRewardsEnabled()) {
    console.info(`Order ${event.orderId} delivered over ${order.distanceBlocks()} blocks`)
  }
})
```

Use `templateSource` and `templateId` to identify the specific template when a player accepts or submits an order. For animal orders, read the selected species and quantity from the order snapshot.

```js
AeroFreightEvents.orderCompleted(event => {
  const animal = event.order.animalRequirement()
  if (animal == null) return
  console.info(`Delivered ${animal.quantity()} × ${animal.species()}`)
})
```

### 6.2 Cargo Events

```js
AeroFreightEvents.cargoGenerated(event => {
  console.info(`Cargo ${event.cargoId} generated (${event.reason})`)
})

AeroFreightEvents.cargoDamaged(event => {
  console.info(`Cargo ${event.cargoId} damaged at ${event.blockPosition}`)
})

AeroFreightEvents.cargoSubmitted(event => {
  console.info(`Player ${event.submitter.name.string} submitted cargo ${event.cargoId}`)
})

AeroFreightEvents.cargoDeleted(event => {
  console.info(`Cargo ${event.cargoId} deleted (${event.reason})`)
})
```

All cargo events expose `level`, `cargo`, `cargoId`, and `orderId`.

| Event | Additional fields |
|---|---|
| `cargoGenerated` | `actor`, `reason` |
| `cargoDamaged` | `blockPosition`, `blockState`, `actor`, `cause` |
| `cargoSubmitted` | `order`, `carrier`, `submitter`, `destinationStation` |
| `cargoDeleted` | `actor`, `reason` |

Reason and cause values are exposed as lowercase strings and have the same meanings as the Java enum values.

## 7. Compatibility and Error Handling

- Keep published IDs stable so existing configurations and saves can resolve them.
- New orders store their template source and ID. Orders created by older versions without source data report `UNKNOWN`. Other saved orders are unaffected.
- Registration rejects duplicate IDs, invalid resource IDs or dimensions, non-positive weights, and fixed counts beyond the allowed range.
- Check any nullable lifecycle event fields, such as players and positions, before using them.
- Keep network access and server state changes out of client renderers.
- Customizers see the stack after the API or KubeJS preset is applied. A preset imported through the Editor bypasses customizers.
- KubeJS static registries initialize once. Restart after adding or removing presets, reward sources, cargo specifications, modifiers, or structures.

## Order Economy (API 14)

A server-side extension can register currencies owned by any economy mod, price individual order templates, and display both payment and fees on the order cards. Reward and fee entries use namespaced currency IDs. A quote can contain up to eight different reward currencies and eight different fee currencies. A currency can appear once in each list. Amounts count the smallest unit, with 0–8 decimal places and an amount limit of 9,007,199,254,740,991 per entry. A zero amount omits an entry.

### Java registration

Import `cn.blockforge.generated.createareofreight.api.CreateAeroFreightApi`, `cn.blockforge.generated.createareofreight.api.economy.OrderEconomy.*`, and `cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource`. Register during mod startup. In this example `economyAdapter` is your implementation of `OrderEconomy.Provider`. Use `ResourceLocation.parse` or an equivalent helper for the namespaced IDs.

```java
var provider = ResourceLocation.parse("pack:wallet");
var credits = ResourceLocation.parse("pack:credits");
var rule = ResourceLocation.parse("pack:distance_pay");
CreateAeroFreightApi.registerEconomyProvider(provider, economyAdapter);
CreateAeroFreightApi.registerOrderCurrency(new Currency(credits, provider,
        "currency.pack.credits", "Credits", 2, IconKind.ITEM,
        ResourceLocation.parse("minecraft:gold_nugget")));
CreateAeroFreightApi.registerOrderPricing(rule, (order, quote) -> {
    quote.reward(credits.toString(), order.distanceBlocks() * 200L, true, true);
    quote.fee(credits.toString(), 1250);
});
CreateAeroFreightApi.bindOrderPricing(OrderTemplateSource.NORMAL, "long_haul", rule);
```

`PricingContext` exposes the order ID, template ID and source, freight distance, express flag, cargo type, dimensions, weight, dimension, departure and destination. The binding uses both source and template ID. Sources include `normal`, `special`, `animal`, `modifier` and `station_route`. IDs and bindings must be unique. Existing offers keep their stored prices. Reassigning an unaccepted provisional destination creates a new quote. The quote is computed on offer generation or reassignment, so keep pricing callbacks fast and free of account side effects.

### KubeJS registration

Write both listeners in `kubejs/startup_scripts/`. The two callbacks passed to `registerProvider` are the mutating operation and an optional read-only transaction lookup. `wallet` below represents your integration with the pack's economy mod. Its methods must return one of the result strings listed below.

```js
AeroFreightEvents.registerOrderEconomies(event => {
  event.registerProvider('pack:wallet', false,
    tx => wallet.transact(tx.accountId(), tx.transactionId(), tx.action().name(), tx.amounts()),
    tx => wallet.query(tx.transactionId()))
  event.registerCurrency('pack:credits', 'pack:wallet', 'currency.pack.credits',
    'Credits', 2, 'item', 'minecraft:gold_nugget')
  event.registerCurrency('pack:vouchers', 'pack:wallet', '',
    'Trade Voucher', 0, 'texture', 'pack:textures/gui/voucher.png')
})

AeroFreightEvents.registerOrderPricing(event => {
  event.register('pack:distance_pay', (order, quote) => {
    quote.reward('pack:credits', order.distanceBlocks() * 200, true, true)
    quote.reward('pack:vouchers', 3, false, false)
    quote.fee('pack:credits', 1250)
    quote.fee('pack:vouchers', 2)
    quote.allowSequentialFees()
  })
  event.bindTemplate('normal', 'long_haul', 'pack:distance_pay')
})
```

Use `none` and a blank final argument for no icon. A texture ID is a full client resource path. A missing texture or item falls back to text. A currency's provider and smallest unit should remain stable between restarts. Currency and rule registration takes effect at startup. A stable fallback name is shown when the translation key is absent.

### Account adapter and recovery contract

| Operation | Meaning |
|---|---|
| `DEBIT` | Check funds and apply the entire deduction in one account operation. `DEBIT` can contain multiple currencies only when the provider advertises atomic debit support. |
| `REFUND` | Return a previously confirmed fee to the original account after an unsuccessful acceptance. |
| `REWARD` | Credit one settled reward entry to the carrier. |
| `SUCCESS` | The operation was applied. |
| `INSUFFICIENT_FUNDS` | Funds were insufficient and no balance changed. |
| `FAILED` | The operation definitely did not change any account. |
| `UNKNOWN` | The outcome is uncertain. An exception is also treated as uncertain. |

The Java callback receives a `Transaction` with the server, account UUID, transaction UUID, action and immutable amounts. KubeJS exposes the same accessors, including the string helpers `accountId()` and `transactionId()`. Each amount exposes `currency()` and `amount()`. Provider callbacks run on the logical server thread. Use fast local account operations and make the result query read-only. Pass `null` for the KubeJS query if unavailable. Return `FAILED` from a query only when the provider can guarantee that the transaction did not mutate the account. Operations with the same transaction ID should be idempotent.

The default fee mode requires one atomic batch when an order lists multiple fee currencies. `allowSequentialFees()` lets the mod debit one currency at a time when a common atomic operation is unavailable, including across providers. A failure refunds earlier confirmed debits. A failed refund or reward stays pending and the server retries known failures with the same IDs. Unknown results are queried before retrying. An interrupted order commit may require reconciling the order and balances with the server log and the world's `data/create_aerofreight_economy` journal. Keep that directory with world backups. The economy mod and Minecraft world storage are independent, so a process crash at the boundary may require administrator review.

`FreightOrderSnapshot.economy()` exposes the stored read-only price on lifecycle events, or `null` for orders without economy data. It contains the quoted base reward and fees. Delivery applies each entry's enabled multipliers, rounds to the nearest smallest unit, and pays the order owner. The preview does not query balances. Existing `orderAccepted` and `orderCompleted` notifications remain available. Remove an older reward script for any template you migrate to the economy API to avoid duplicate payouts.



## Importing Reward Presets from the Main Hand

No API or KubeJS registration is required. An administrator can hold the item in their main hand, open **Rewards → Component presets** in the Editor, and select **Import from Main Hand**. The server copies the item's full components into a separate preset and leaves the held item intact. This button appears on the preset page.

On that page, search by name or ID, scroll through the list, preview items, and edit the preset's display name in the Editor and its item stack SNBT, including `id`, `count`, and `components`. **Save and apply** saves directly, independently of publishing other order settings. Presets registered through the API or KubeJS can be browsed in the Editor and are edited through their registration code.

Files are stored under `config/CreateAeroFreight/rewards/presets/imported_<random_id>.snbt`. The `preset` field is the stable reference ID, `name` labels it in the Editor, and `stack` stores the item and its components. The stored stack count is normalized to 1, and the reward entry determines how many items are granted. The Editor label leaves the item's custom name intact. To reuse a preset, select it from the **Component Preset** dropdown for a general or special reward entry and publish the reward configuration.

Before an edit or deletion, the mod writes a backup to `rewards/presets/backups/`. It rejects deletion of a preset referenced by a published reward pool, changes to an incompatible base item, invalid components, and attempts to overwrite a newer edit by another administrator or an external tool. Remove the reward pool references and publish those changes before deleting the preset. Existing order reward snapshots retain their original values.

The server reads these files at startup and when you run `/create_aerofreight reload_config`. Syntax errors, unavailable items or components, duplicate IDs, and invalid reward references leave the current configuration active. Loading a preset requires the mods that own its item and components. File presets and API presets must use distinct IDs.

Each preset is limited to 64 KiB, with a combined file limit of 512 KiB and a maximum of 128 presets. During import, the mod serializes, restores, and compares the components. It rejects components that cannot be persisted. In multiplayer, preset files live on the server and the client and server must use matching mod versions for this feature.

The **Component Preset** dropdown displays the preset's Editor label and lists presets compatible with the current reward item. Saved references use the stable ID. Scroll with the mouse wheel or drag the scrollbar. Hover over reward pool items, previews, and preset icons to see full item details.

---

# Create AeroFreight 公共 API 与 KubeJS 桥接说明

本文档对应 Create AeroFreight 公共 API **版本 14**，汇总提供给其他模组与 KubeJS 脚本的稳定扩展入口。

## 1. 接入范围与生命周期

- 模组 ID：`create_aerofreight`
- Java API 根包：`cn.blockforge.generated.createareofreight.api`
- 公共 API 版本 `CreateAeroFreightApi.VERSION == 14`
- KubeJS 最低版本：`2101.7.0`
- Java 注册入口应在模组启动阶段调用。重复稳定 ID 会拒绝注册。
- 客户端 GUI API 只能在物理客户端初始化阶段调用。
- 订单与货物生命周期事件只在逻辑服务端发布，不可取消。
- KubeJS 静态注册事件位于 `startup_scripts`，修改后需要重启游戏或服务器。`/kubejs reload` 不会重新建立静态注册表。
- KubeJS 生命周期监听位于 `server_scripts`，可随服务端脚本重载。
- 未安装 KubeJS 时桥接类不会加载，不影响模组原有功能。

其他模组可用下面的版本检查提前拒绝不兼容的 API：

```java
if (CreateAeroFreightApi.VERSION < 12) {
    throw new IllegalStateException("需要 Create AeroFreight API 12 或更高版本");
}
```

## 2. Java 公共注册入口

主入口为 `CreateAeroFreightApi`。

| 方法 | 用途 |
|---|---|
| `registerRewardPoolSource(RewardPoolSource)` | 注册一组按货物种类合并的默认奖励 |
| `registerRewardStackCustomizer(RewardStackCustomizer)` | 在奖励物品构造时修改组件、附魔或其他模组数据 |
| `registerRewardStackPreset(RewardStackPreset)` | 注册可被配置文件和 Editor 引用的数据组件预设 |
| `rewardStackPresetIds()` | 获取当前已注册预设 ID 的不可变列表 |
| `registerCargoSpecification(CargoSpecification)` | 注册货物物理规格 |
| `cargoSpecifications()` | 获取货物规格的不可变快照 |
| `registerModifier(ModifierDefinition, boolean)` | 注册词条，并指定是否为该分类默认词条 |
| `modifierDefinitions()` | 获取词条定义的不可变快照 |
| `registerStationStructure(StationStructureVariant)` | 注册代码实现的野外配送站结构变体 |
| `registerStationTemplate(ResourceLocation, ResourceLocation, int)` | 注册数据包 NBT 站点模板 |
| `registerStationStructureSet(StationStructureSet)` | 让世界中已注册的结构集参与野外配送站识别 |
| `registerOrderIntroductionVariable(ResourceLocation, OrderIntroductionVariable)` | 注册按订单计算的介绍占位符 |

### 2.1 奖励池

`RewardPoolSource` 需要提供唯一 ID、可用状态、货物种类集合及各货物种类的奖励条目。

```java
CreateAeroFreightApi.registerRewardPoolSource(new RewardPoolSource() {
    @Override
    public String id() {
        return "example:additional_rewards";
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public Set<String> cargoTypes() {
        return Set.of("机械", "稀有");
    }

    @Override
    public List<RewardEntry> rewardsFor(String cargoType) {
        if ("机械".equals(cargoType)) {
            return List.of(new RewardEntry("minecraft:iron_ingot", 2.0, 1.0));
        }
        return List.of();
    }
});
```

`RewardEntry` 完整构造参数为：

```java
new RewardEntry(
    "minecraft:diamond_sword", // 物品 ID
    0.25,                      // 几率权重，必须大于 0
    1.0,                       // 数量权重，必须大于 0
    false,                     // 是否固定出现
    0,                         // 固定数量；0 表示禁用，最大 4096
    "example:dispatcher_blade"// 数据组件预设；空字符串表示无预设
);
```

同一奖励池可以添加多个预设奖励，同一种基础物品也可以使用不同预设形成多个独立条目。一个奖励条目只能引用一个预设。

配置文件中的对应格式为：

```toml
rewards = [
    "minecraft:diamond_sword=0.25,1.0;preset=example:dispatcher_blade",
    "minecraft:emerald=1.0,1.0;guaranteed=true;fixed=3",
]
```

### 2.2 数据组件预设

`RewardStackPreset` 将稳定预设 ID 绑定到一种基础物品。预设会先于 `RewardStackCustomizer` 应用。

```java
CreateAeroFreightApi.registerRewardStackPreset(new RewardStackPreset() {
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("example", "dispatcher_blade");
    private static final ResourceLocation ITEM =
            ResourceLocation.withDefaultNamespace("diamond_sword");

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public ResourceLocation itemId() {
        return ITEM;
    }

    @Override
    public ItemStack apply(ItemStack stack, RewardStackContext context) {
        ItemStack result = stack.copy();
        result.set(DataComponents.CUSTOM_NAME, Component.literal("调度员佩剑"));
        return result;
    }
});
```

`RewardStackContext` 提供：

| 字段 | 含义 |
|---|---|
| `registries()` | 当前注册表访问器 |
| `rewardSeed()` | 本次锁定奖励使用的稳定随机种子 |
| `stackIndex()` | 同一种奖励拆分后的堆栈序号 |
| `presetId()` | 当前预设 ID；未使用预设时为 `null` |

预设 ID 不存在或绑定的基础物品不匹配时，运行时会保留原始物品并写入警告；Editor 发布配置时会直接拒绝这种错误配置。

### 2.3 奖励物品修饰器

修饰器适合为某类物品动态生成组件，或者接入其他模组的物品元数据。

```java
CreateAeroFreightApi.registerRewardStackCustomizer(new RewardStackCustomizer() {
    @Override
    public String id() {
        return "example:diamond_marker";
    }

    @Override
    public boolean supports(ResourceLocation itemId) {
        return itemId.equals(ResourceLocation.withDefaultNamespace("diamond"));
    }

    @Override
    public ItemStack customize(ResourceLocation itemId, ItemStack stack,
                               RewardStackContext context) {
        ItemStack result = stack.copy();
        // 使用 context.rewardSeed() 与 context.stackIndex() 可获得可复现结果。
        return result;
    }
});
```

API/KubeJS 预设的实际顺序为：创建基础物品 → 应用数据组件预设 → 按注册顺序运行全部匹配的修饰器。预览和实际发放共用这条构造链路。通过 Editor 从主手导入的成品预设会保留完整物品组件，并跳过后续修饰器，避免固定附魔等数据被再次随机改写。

### 2.4 货物规格

`CargoSpecification` 描述尺寸、核心、外壳、随机订单资格、对接属性和奖励规模。尺寸要求大于零。

```java
CreateAeroFreightApi.registerCargoSpecification(new CargoSpecification(
    ResourceLocation.fromNamespaceAndPath("example", "compact_cargo"),
    1, 1, 2,
    () -> EXAMPLE_CORE.get(),
    () -> EXAMPLE_SHELL.get(),
    true,                 // 可被随机订单选择
    false,                // 是否为对接货物
    List.of(),            // 兼容识别的旧核心方块
    2,                    // 奖励单位倍率
    1                     // 特殊奖励抽取次数
));
```

若未显式指定奖励参数，可通过 `CargoRewardProfile.forDimensions(width, height, length)` 使用模组的体积插值规则。内置规格保持历史值：`1×1×1`、`2×2×3`、`3×3×5`、`3×3×11`。

### 2.5 词条

```java
CreateAeroFreightApi.registerModifier(
    new ModifierDefinition(
        "example:fragile",
        ModifierCategory.STRENGTH,
        "modifier.example.fragile",
        "modifier.example.fragile.effect",
        5,
        "fragile"
    ),
    false
);
```

内置分类有 `DIAMETER`、`LENGTH`、`FRICTION`、`MASS`、`ELASTICITY`、`STRENGTH`、`ORDER_TYPE`、`DEADLINE` 和 `REWARD_POOL`。每个内置分类最多有一个默认词条。`nameKey` 和 `effectKey` 通常填写翻译键，以 `literal:` 开头时按字面文本显示。

API 版本 13 起支持 `ModifierCategory.CUSTOM`。自定义词条可以多选。`ModifierDefinition` 最后一个可选参数 `ResourceLocation exclusiveGroup` 指定互斥子分类。选择同组的新词条时，会替换原来那条。省略子分类的词条可以独立选中。不同模组可以约定同一个带命名空间的组 ID 来实现跨模组互斥。原来的六参数构造器仍可使用，创建的词条没有子分类。

```java
CreateAeroFreightApi.registerModifier(
    new ModifierDefinition(
        "example:bonus_pay", ModifierCategory.CUSTOM,
        "modifier.example.bonus_pay", "modifier.example.bonus_pay.effect",
        5, "bonus_pay", ResourceLocation.fromNamespaceAndPath("example", "freight_bonus")
    ),
    false
);
```

注册自定义词条时，`defaultForCategory` 填 `false`，词条 ID 须包含命名空间。每条实际选中的词条各计一次分，沿用现有的奖励倍率计算。扩展可从 `FreightOrderSnapshot.modifierData()` 的第三段读取以逗号分隔的已选词条 ID（`v1|1|id1,id2,...`），并通过订单事件实现额外效果。发布后应保持词条 ID 和子分类 ID 稳定。

### 2.6 野外配送站结构

简单 NBT 模板可直接注册：

```java
CreateAeroFreightApi.registerStationTemplate(
    ResourceLocation.fromNamespaceAndPath("example", "remote_station"),
    ResourceLocation.fromNamespaceAndPath("example", "remote_station"),
    10
);
```

复杂结构可实现 `StationStructureVariant`，提供 `id()`、`selectionWeight()` 和 `place(...)`。变体只负责在模组规定的站点占地内放置内容。

### 2.7 外部结构集

结构集的自然生成由 Minecraft 的 `worldgen/structure_set`、结构、模板池和 NBT 决定。AeroFreight 接入声明指定其中可以用作野外配送站的结构。模板中的核心使用 `create_aerofreight:dispatch_station`。

普通数据包可在存档的 `datapacks/` 下启用一个 `pack_format: 48` 的包。把声明放在 `data/example/create_aerofreight/station_structure_sets/harbors.json`，此文件的稳定 ID 为 `example:harbors`。

```json
{
  "structure_set": "example:harbors",
  "structures": ["example:coastal_harbor"],
  "dimensions": ["minecraft:overworld"]
}
```

`structure_set` 引用已注册的结构集。`structures` 列出该结构集中参与订单的结构，`dimensions` 列出允许识别的维度，两项都需至少一个值。声明和结构集可以来自不同命名空间。模组 JAR 可提供同路径的服务器数据，KubeJS 整合包也可在 `kubejs/data/` 使用同样的文件。变更世界生成定义后，应重启服务端或重新进入单人世界；已生成区块不会因改动而补生成结构。

Java 模组也可以在启动阶段注册同样的声明。

```java
import cn.blockforge.generated.createareofreight.api.CreateAeroFreightApi;
import cn.blockforge.generated.createareofreight.api.station.StationStructureSet;
import net.minecraft.resources.ResourceLocation;
import java.util.Set;

CreateAeroFreightApi.registerStationStructureSet(new StationStructureSet(
    ResourceLocation.parse("example:harbors"),
    ResourceLocation.parse("example:harbors"),
    Set.of(ResourceLocation.parse("example:coastal_harbor")),
    Set.of(ResourceLocation.parse("minecraft:overworld"))
));
```

- 原版随机扩散和同心环可以参与提前发单。服务端按世界实际生效的生成条件和权重选择结构，再从原版 Jigsaw 拼装结果中计算核心的世界坐标。核心可位于子部件。可预测的核心须在可识别的刚性模板部件中，各材质组的核心坐标须一致，且该部件的处理器列表须为空。搜索按核心与起始区块之间 X/Z 各最多 512 格的范围预留空间。
- 自定义放置类型、包含 `list_pool_element` 的结构，以及无法确定核心的其他结构，随区块正常加载后识别实体核心。预测和登记阶段只要求核心，交付仍按游戏里的实际货运平台判定。
- 同一声明也可识别 `create_aerofreight:dedicated_line_station`。模组按实际生成的核心方块决定站点类型，同一结构包含两种核心时分别登记。专线核心在生成后登记为无主的公共站点，未接入专线也能在选站地图上显示。专线站点不参与预测或提前发单。核心正下一层、位于结构部件范围内的邻近货运平台，在所需区块就绪后单独绑定。
- 预测按世界、结构集和起始区块缓存。结果可由不同发单站共享。预测不会主动加载区块。数据包重载或服务端重启后，未落地的外部记录会在后续搜索中重新校验；已经确认的核心和已承接订单的坐标会保留。
- 关闭 `generateWildDispatchStations` 后，停止本模组两种野外配送站结构类型的自然生成及对应的提前发单。使用原版或第三方结构类型的外部站点继续按自身规则生成，满足上述预测条件时仍可提前发单。

### 2.8 自定义订单介绍变量

API 版本 12 起，扩展可以在启动时注册带命名空间的变量 ID。在 Editor 或订单介绍正文 TOML 的标题、正文和签名中使用 `${example:freight_money}`。样板现有的 `variables.toml` 文案也可以引用该变量。

```java
CreateAeroFreightApi.registerOrderIntroductionVariable(
    ResourceLocation.fromNamespaceAndPath("example", "freight_money"),
    order -> Long.toString(order.distanceBlocks() * 2L)
);
```

例如，填写 `基础报酬：${example:freight_money} 货币`，运距 500 格的订单会显示基础报酬为 1000。接入 ViScriptShop 时，可以在交付结算脚本中复用同一套计价规则。

`OrderIntroductionVariableContext` 是只读记录，可通过以下方法查看订单数据。

| 方法 | 订单数据 |
|---|---|
| `orderId()`、`templateId()`、`templateSource()`、`orderType()`、`express()` | 订单身份、来源和类型 |
| `cargoType()`、`cargoTemplate()`、`width()`、`height()`、`length()`、`weight()` | 货物与规格 |
| `distanceBlocks()`、`sourceStation()`、`destination()`、`destinationName()`、`dimension()` | 航线信息，距离为以格计的水平距离 |
| `rewardPool()`、`rewardScalePercent()`、`payout()`、`timeLimitTicks()` | 配置的奖励池或词条奖励池类型、奖励倍率、经验计算基数和时限 |
| `generalRewardsEnabled()`、`specialRewardsEnabled()`、`experienceRewardEnabled()` | 原生奖励开关 |

逻辑服务端生成介绍时对每个引用的变量求值一次，并将展开后的文本写入现有订单介绍快照。旧订单保留已保存的介绍。临时野外订单改派目的地时，新介绍使用新的目的地和距离。回调应快速返回且无副作用。订单生成时可能还没有承运人，快递时效加成等只有交付时才知道的数据应由结算脚本处理。

重复 ID 会被拒绝。回调可返回最多 1024 个字符的字符串，返回空字符串会移除占位符。ID 未注册、返回 `null` 或求值失败时，会保留原占位符。回调结果按字面插入。使用自定义变量修改默认介绍后，沿用自定义介绍的翻译规则。

## 3. Java 生命周期事件

使用 NeoForge 总线监听：

```java
NeoForge.EVENT_BUS.addListener(ExampleEvents::onOrderCompleted);

private static void onOrderCompleted(OrderCompletedEvent event) {
    ServerPlayer owner = event.owner();
    ServerPlayer submitter = event.submitter();
    FreightOrderSnapshot order = event.order();
}
```

事件只用于通知，不能取消。快照是只读值，不应转换或强制访问模组内部订单实现。

### 3.1 订单事件

| 事件 | 发布时间 | 额外字段 |
|---|---|---|
| `OrderAcceptedEvent` | 订单、物理货物和玩家活动订单全部创建成功后 | 无 |
| `OrderCompletedEvent` | 提交、奖励发放和活动订单移除全部完成后 | `submitter()`、`destinationStation()` |
| `OrderCancelledEvent` | 未完成订单从活动记录移除后 | `reason()` |

所有订单事件均提供：

- `level()`：逻辑服务端世界。
- `ownerId()`：订单持有者 UUID。
- `owner()`：在线时为玩家实例；离线清理事件可能为 `null`。
- `order()`：不可变 `FreightOrderSnapshot`。

`FreightOrderSnapshot` 字段：

| 字段 | 含义 |
|---|---|
| `id` | 订单实例 ID |
| `templateId` | 生成该订单的具体模板 ID；旧数据无法恢复时为空 |
| `templateSource` | `NORMAL`、`SPECIAL`、`MODIFIER`、`ANIMAL` 或 `UNKNOWN` |
| `cargoType`、`rewardPool`、`orderType` | 货物种类、奖励池和订单类型 |
| `express`、`distanceBlocks`、`weight` | 快递状态、距离和重量 |
| `width`、`height`、`length` | 货物规格，生物订单中为最小货笼规格 |
| `payout` | 订单配置的经验奖励 |
| `timeLimitTicks`、`acceptedAt`、`deadline` | 时限和时间戳 |
| `rewardScalePercent`、`rewardSeed` | 奖励倍率与稳定随机种子 |
| `sourceStation`、`destination`、`destinationName` | 起点、目的地及名称 |
| `cargoOrigin`、`cargoId` | 货物原点与 UUID。生物订单以起点配送站作为原点，货柜 UUID 为 `null`。 |
| `animalRequirement` | `ANIMAL` 订单的不可变 `AnimalOrderRequirement`。其他订单返回 `null`。 |
| `modifierData` | 词条订单数据；空字符串表示无词条 |
| `deliveryIntegrity` | 提交时完整度，范围 `0.0–1.0` |
| `generalRewardsEnabled` | 是否发放模组的通用物品奖励 |
| `specialRewardsEnabled` | 是否发放模组的特殊物品奖励 |
| `experienceRewardEnabled` | 是否发放模组的经验奖励 |

便捷判断方法：`normalTemplate()`、`specialTemplate()`、`modifierOrder()`。

API 版本 11 起，Java 和 KubeJS 可通过上述只读快照字段读取三个奖励开关。普通、特殊和生物订单模板可在 `editor` 中逐条设置，或在模板配置行加入 `generalRewards=false`、`specialRewards=false`、`experienceReward=false`。词条订单在词条订单 TOML 中使用同名的全局开关。开关在订单生成时保存，缺少开关的旧订单与旧的 Java 快照构造器默认全部开启。

关闭某类物品奖励会跳过该类奖励的预览、抽取和物品构造。禁用特殊奖励时，也会跳过随机池和默认奖励池的选择。交付成功仍会发布 Java `OrderCompletedEvent` 和 KubeJS `orderCompleted`，扩展可在完成事件中发放自己的奖励。

取消原因 `OrderCancellationReason`：`PLAYER_REQUEST`、`EXPIRED`、`ADMINISTRATOR`、`CARGO_LOST`、`PLATFORM_CLEARED`、`UNKNOWN`。

#### 生物订单模板

在 `editor` 的「全局设定 → 可用生物」设置候选名单，再到「订单 → 生物订单」配置模板。也可以直接编辑 `config/CreateAeroFreight/orders/create_aerofreight-animal-orders-common.toml`，两个列表都保存在这个文件中。

```toml
animals = ["minecraft:sheep|weight=1|danger=1|maxQuantity=3"]
orders = ["sheep_delivery|chance=0.25|species=minecraft:sheep|quantity=2|adultOnly=true|type=normal|rewardPool=auto"]
```

- `animals` 每行设置实体 ID、随机抽取相对权重、危险收益倍率和单张订单需求数量上限。`danger` 默认为 `1`，`maxQuantity` 默认为 `1`，最高为 `64`。权重为 `0` 的生物可作为模板的唯一指定候选。可选的 `cage` 字段覆盖自动测得的最小货笼，格式为底面宽度乘高度，例如 `cage=2x3`。
- `orders` 每行以模板 ID 开头。`chance` 用来设置模板的相对抽取权重，须大于 `0` 且不超过 `1`。`species` 填可用生物名单中的实体 ID，用逗号分隔，省略时使用整个名单。`quantity=0` 表示在 `1` 到所选生物的需求上限之间抽取。设置固定数量时，会排除需求上限不足的生物。`adultOnly=true` 要求提交成年个体。
- 生物模板支持普通或快递、目的地、距离、介绍和奖励等现有模板选项。货笼规格由抽中的生物决定，模板无须填写货柜 NBT。
- 接取生物订单时记录需求，由玩家自行收容生物。交付时只清除合格货笼内所需数量的生物，货笼和船体保留。结算扩展可监听 Java `OrderCompletedEvent` 或 KubeJS `orderCompleted`，通过 `order.animalRequirement()` 读取 `species()`、`quantity()`、`adultOnly()`、`cageWidth()`、`cageHeight()` 和 `dangerMultiplier()`。

### 3.2 货物事件

| 事件 | 发布时间 | 额外字段 |
|---|---|---|
| `CargoGeneratedEvent` | 物理货物组装、登记索引并写入身份后 | `actor()`、`reason()` |
| `CargoDamagedEvent` | 已登记货物的方块即将因确认的破坏行为消失时 | `blockPosition()`、`blockState()`、`actor()`、`cause()` |
| `CargoSubmittedEvent` | 目标站确认并接受货物后 | `order()`、`carrier()`、`submitter()`、`destinationStation()` |
| `CargoDeletedEvent` | 货物逻辑删除已经提交后 | `actor()`、`reason()` |

所有货物事件均提供 `level()` 和不可变的 `cargo()`。`FreightCargoSnapshot` 包含：

- `cargoId`、`orderId`、`cargoType`、`ownerId`
- `dimension`、`position`
- `width`、`height`、`length`
- `acceptedAt`
- `orderBound()`：是否绑定订单

`actor()` 在自动生成、后台清理等路径中可能为 `null`；`position` 在卸载或待删除状态中也可能为 `null`。

货物生成原因：`ORDER_ACCEPTED`、`CREATIVE_GENERATOR`、`BLOCK_PLACEMENT`、`OTHER`。

货物损坏原因：`PLAYER_BREAK`、`COLLISION`、`OTHER`。`CargoDamagedEvent.blockPosition()` 是 Sable 子世界内的坐标。

货物删除原因：`SUBMITTED`、`ORDER_CANCELLED`、`EXPIRED`、`ADMINISTRATOR`、`ORPHAN_CLEANUP`、`PLATFORM_CLEARED`、`FELL_OUT_OF_WORLD`、`INTERNAL_ROLLBACK`、`UNKNOWN`。

同一货物 UUID 在一次生命周期内只会发布一次删除事件。事件发布时，卸载货物的 Sable 磁盘数据可能仍在后台擦除。

## 4. 客户端 GUI 与美术 API

客户端入口为 `CreateAeroFreightClientApi`。

### 4.1 GUI 装饰绘制器

```java
CreateAeroFreightClientApi.registerStationGuiRenderer(
    ResourceLocation.fromNamespaceAndPath("example", "watermark"),
    StationGuiLayer.FOREGROUND,
    (context, graphics, mouseX, mouseY, partialTick) -> {
        // 仅绘制，不修改服务端状态。
    }
);
```

绘制层：

- `BACKGROUND`：固定背景之后、订单内容之前。
- `CONTENT`：原生订单内容之后、按钮之前。
- `FOREGROUND`：按钮和提示文字之后。

`StationGuiContext` 提供：站点界面类型、当前页面、界面矩形、站点坐标、订单数量和管理权限。界面类型为 `WILD_STATION` 或 `PLAYER_STATION`；页面为 `ORDERS`、`FRIENDS` 或 `SUBMISSIONS`。

### 4.2 订单卡片图标

```java
CreateAeroFreightClientApi.registerStationGuiIcon(
    StationGuiIconKind.CARGO_TYPE,
    "机械",
    ResourceLocation.fromNamespaceAndPath("example", "station_icons/machinery")
);
```

图标类别为 `ORDER_TYPE`、`CARGO_TYPE`、`REWARD_POOL`。

### 4.3 订单介绍布局

```java
CreateAeroFreightClientApi.registerOrderIntroductionLayout(
    ResourceLocation.fromNamespaceAndPath("example", "terminal"),
    new OrderIntroductionLayoutRenderer() {
        @Override
        public void renderHeader(OrderIntroductionLayoutContext context,
                                 GuiGraphics graphics) {
            // 绘制标题区域。
        }
    }
);
```

布局 ID 应与介绍样板配置中的 `layout` 一致。可覆盖 `bodyLines(...)` 控制正文与签名的换行，也可覆盖 `renderBodyLine(...)` 改变逐行显示。宿主界面仍负责面板边界、裁剪和滚动。客户端缺少自定义布局时会回退到原生布局。

### 4.4 资源包可覆盖素材

`StationGuiSprites` 暴露野外站和玩家站的固定 sprite ID，包括：

- `background`
- `order_card`
- `details_panel`
- `scrollbar_track`
- `scrollbar_thumb`
- `button`
- `button_hovered`
- `button_disabled`
- `foreground`

资源路径为：

```text
assets/create_aerofreight/textures/gui/sprites/station/wild/...
assets/create_aerofreight/textures/gui/sprites/station/player/...
```

因此固定界面素材可以直接由资源包替换；代码绘制器适合增加动态内容。

资源包可通过 `assets/create_aerofreight/freight_gui_theme.json` 设定字体 ID、字色及主题模式。字段、字体提供器示例和旧资源包兼容规则见 [配送站 GUI 美术扩展](station-gui-art.md)，该文件也与本说明一起打包在 JAR 的 `META-INF/create_aerofreight/` 下。

替换方块贴图时，可查阅 [方块材质目录](block-textures.md)。

## 5. KubeJS 启动期注册事件

下面的事件都写入 `kubejs/startup_scripts/`。

### 5.1 `registerRewardPresets`

```js
AeroFreightEvents.registerRewardPresets(event => {
  event.preset('example:dispatcher_blade', 'minecraft:diamond_sword')
    .name('调度员佩剑')
    .lore('由航空货运调度局签发')
    .lore('请妥善保管')
    .enchant('minecraft:sharpness', 5)
    .customData('{aerofreight_reward:1b,rank:"dispatcher"}')
    .register()
})
```

构造器方法：

| 方法 | 用途 |
|---|---|
| `name(text)` | 设置字面物品名称 |
| `lore(line)` | 增加一行说明，可重复调用 |
| `enchant(id, level)` | 增加附魔；等级范围 `1–255` |
| `customData(snbt)` | 设置 `minecraft:custom_data` compound |
| `components(snbt)` | 应用完整数据组件 compound |
| `componentPatch(snbt)` | `components` 的同义方法 |
| `register()` | 立即登记；省略时事件结束后也会自动登记 |

完整组件示例：

```js
AeroFreightEvents.registerRewardPresets(event => {
  event.preset('example:component_item', 'minecraft:paper')
    .components('{"minecraft:custom_name":\'"航空货运凭证"\',"minecraft:custom_model_data":{floats:[1.0f]}}')
})
```

预设 ID 必须唯一，并且永久绑定到注册时填写的基础物品 ID。

### 5.2 `registerRewardPools`

```js
AeroFreightEvents.registerRewardPools(event => {
  event.source('example:delivery_rewards')
    .add('default', 'minecraft:iron_ingot', 10.0, 5.0)
    .addGuaranteed('农产', 'minecraft:emerald', 1.0)
    .addFixed('机械', 'minecraft:diamond', 2)
    .addPreset('稀有', 'example:dispatcher_blade', 0.25, 1.0)
})
```

可用方法：

```text
add(cargoType, itemId, chanceWeight, quantityWeight)
add(cargoType, itemId, chanceWeight, quantityWeight, guaranteed, fixedCount)
add(cargoType, itemId, chanceWeight, quantityWeight, guaranteed, fixedCount, presetId)
addPreset(cargoType, presetId, chanceWeight, quantityWeight)
addGuaranteed(cargoType, itemId, quantityWeight)
addFixed(cargoType, itemId, count)
```

`addPreset` 会自动读取预设绑定的基础物品，因此预设必须先在 `registerRewardPresets` 中注册。

### 5.3 `customizeReward`

这是按物品 ID 定向的启动事件。每次预览或实际发放奖励堆栈时，在预设应用之后触发。

```js
AeroFreightEvents.customizeReward('minecraft:diamond', event => {
  const stack = event.stack
  stack.setHoverName(Text.of('航空货运钻石'))
  event.stack = stack
})
```

事件字段：`itemId`、`stack`、`registries`、`rewardSeed`、`stackIndex`、`presetId`、`context`。未使用预设时 `presetId` 为 `null`。

### 5.4 `registerCargoSpecifications`

```js
AeroFreightEvents.registerCargoSpecifications(event => {
  event.create(
    'example:compact_cargo',
    1, 1, 2,
    'example:cargo_core',
    'example:cargo_shell'
  )
    .randomOrderEligible(true)
    .dockingCargo(false)
    .compatibleCore('example:legacy_core')
    .rewardUnitScale(2)
    .specialtyDrawCount(1)
    .register()
})
```

简单规格也可以直接调用：

```js
event.register(id, width, height, length, coreBlock, shellBlock, randomOrderEligible)
```

未指定奖励单位和特殊奖励次数时，会按尺寸自动推导。

### 5.5 `registerModifiers`

```js
AeroFreightEvents.registerModifiers(event => {
  event.register(
    'example:fragile',
    'strength',
    'modifier.example.fragile',
    'modifier.example.fragile.effect',
    5,
    'fragile',
    false
  )
})
```

第七个参数表示是否为分类默认词条，可省略并默认为 `false`。分类名不区分大小写，连字符会转换为下划线。

注册自定义词条时，将分类填为 `'custom'`，默认标记填 `false`，并可在第八个参数指定带命名空间的子分类 ID。下面两条词条属于同一个子分类，因此互斥。

```js
AeroFreightEvents.registerModifiers(event => {
  event.register('example:bonus_pay', 'custom',
    'modifier.example.bonus_pay', 'modifier.example.bonus_pay.effect',
    5, 'bonus_pay', false, 'example:freight_bonus')
  event.register('example:higher_pay', 'custom',
    'modifier.example.higher_pay', 'modifier.example.higher_pay.effect',
    10, 'higher_pay', false, 'example:freight_bonus')
})
```

省略子分类参数即可让词条独立多选。可在语言文件中定义 `modifier_group.example.freight_bonus` 来翻译子分类标题，缺少翻译时显示组 ID。脚本直接创建的票券若包含多个同组词条，以最后一项为准。

#### 创建已预选词条的订单券

在 Minecraft 1.21.1 的 KubeJS 7.2 中，可在服务端脚本里用 `Item.of(...)` 创建带有 `create_aerofreight:modifier_order_data` 物品组件的词条订单券。下面的示例创建一张已确认的词条券，选中「快递」和「时限 ×0.5」。

```js
const ticket = Item.of(
  'create_aerofreight:modifier_order_ticket[create_aerofreight:modifier_order_data="v1|1|create_aerofreight:order/express,create_aerofreight:deadline/x050"]'
)
```

- `v1|1|` 表示已确认。手持词条券右键玩家配送站，可尝试生成一张订单。
- `v1|0|` 表示已预选、待确认。右键词条券可打开编辑界面，检查或调整词条后再确认。
- 在最后一个 `|` 后填写已注册的词条 ID，多个 ID 用逗号分隔。配送站仍会校验组合是否合法，例如时限词条必须搭配快递。

### 5.6 `registerStationStructures`

```js
AeroFreightEvents.registerStationStructures(event => {
  event.registerTemplate(
    'example:remote_station',
    'example:remote_station',
    10
  )
})
```

`registerTemplate` 登记 NBT 模板。要接入一个已经由数据包或模组注册的结构集，可以使用同一个启动事件中的 `registerStructureSet`。

```js
AeroFreightEvents.registerStationStructures(event => {
  event.registerStructureSet(
    'example:harbors',
    'example:harbors',
    ['example:coastal_harbor'],
    ['minecraft:overworld']
  )
})
```

该方法写在 `kubejs/startup_scripts/`。结构集本身可来自 `kubejs/data/`，也可由 `kubejs/server_scripts/` 中的 `ServerEvents.generateData` 提供。两种方式均使用 [外部结构集规则](#27-外部结构集)。

### 5.7 `registerOrderIntroductionVariables`

把注册代码放在 `kubejs/startup_scripts/`，修改后重启。下面是 [自定义订单介绍变量](#28-自定义订单介绍变量) 中 Java 示例对应的 KubeJS 写法，同一个 ID 只注册一次即可。

```js
AeroFreightEvents.registerOrderIntroductionVariables(event => {
  event.register('example:freight_money', order =>
    String(order.distanceBlocks() * 2))
})
```

在介绍中填写 `基础报酬：${example:freight_money} 货币`。要实际发放货币，可在 `kubejs/server_scripts/` 的 `AeroFreightEvents.orderCompleted` 监听中调用货币接口。

## 6. KubeJS 服务端生命周期事件

下面的监听写入 `kubejs/server_scripts/`。

### 6.1 订单事件

```js
AeroFreightEvents.orderAccepted(event => {
  console.info(`玩家 ${event.ownerId} 接取订单 ${event.orderId}`)
  console.info(`来源 ${event.templateSource}，模板 ${event.templateId}`)
})

AeroFreightEvents.orderCompleted(event => {
  console.info(`玩家 ${event.submitter.name.string} 提交订单 ${event.orderId}`)
})

AeroFreightEvents.orderCancelled(event => {
  console.info(`订单 ${event.orderId} 被取消，原因 ${event.reason}`)
})
```

通用字段：

- `level`
- `ownerId`
- `owner`，离线清理时可能为 `null`
- `order`，完整的 `FreightOrderSnapshot`
- `orderId`
- `templateId`
- `templateSource`：`normal`、`special`、`modifier`、`animal` 或 `unknown`

`orderCompleted` 另有 `submitter`、`destinationStation`；`orderCancelled` 另有小写字符串 `reason`。

在 `orderCompleted` 中检查订单是否关闭了两类原生物品奖励

```javascript
AeroFreightEvents.orderCompleted(event => {
  const order = event.order
  if (!order.generalRewardsEnabled() && !order.specialRewardsEnabled()) {
    console.info(`订单 ${event.orderId} 已交付，货运距离 ${order.distanceBlocks()} 格`)
  }
})
```

通过 `templateSource` 和 `templateId` 可以判断玩家接取或提交的具体模板。生物订单还可以从订单快照读取本单抽中的实体和需求数量。

```js
AeroFreightEvents.orderCompleted(event => {
  const animal = event.order.animalRequirement()
  if (animal == null) return
  console.info(`已交付 ${animal.quantity()} 只 ${animal.species()}`)
})
```

### 6.2 货物事件

```js
AeroFreightEvents.cargoGenerated(event => {
  console.info(`货物 ${event.cargoId} 已生成，原因 ${event.reason}`)
})

AeroFreightEvents.cargoDamaged(event => {
  console.info(`货物 ${event.cargoId} 在 ${event.blockPosition} 受损`)
})

AeroFreightEvents.cargoSubmitted(event => {
  console.info(`玩家 ${event.submitter.name.string} 提交货物 ${event.cargoId}`)
})

AeroFreightEvents.cargoDeleted(event => {
  console.info(`货物 ${event.cargoId} 已删除，原因 ${event.reason}`)
})
```

通用字段：`level`、`cargo`、`cargoId`、`orderId`。

| 事件 | 附加字段 |
|---|---|
| `cargoGenerated` | `actor`、`reason` |
| `cargoDamaged` | `blockPosition`、`blockState`、`actor`、`cause` |
| `cargoSubmitted` | `order`、`carrier`、`submitter`、`destinationStation` |
| `cargoDeleted` | `actor`、`reason` |

原因值均以小写字符串暴露，其含义与 Java 枚举一致。

## 7. 兼容与错误处理约定

- 稳定 ID 发布后不要改名，否则旧配置或存档无法还原对应来源。
- 订单模板来源和具体模板 ID 会随新订单持久化；旧版本中已经生成且没有来源字段的订单只会显示 `UNKNOWN`，不影响旧存档中的其他订单。
- 注册方法会拒绝重复 ID、非法资源 ID、无效尺寸、非正权重及越界固定数量。
- 生命周期事件中的玩家、位置等带有“可能为空”说明的字段必须先判空。
- 不要在客户端绘制器中访问网络或修改服务端状态。
- API/KubeJS 奖励预设与修饰器同时存在时，修饰器看到的是已应用预设的堆栈；Editor 导入的成品预设跳过修饰器。
- KubeJS 静态注册采用一次性注册表；需要增删预设、奖励源、货物规格、词条或结构时必须重启。

## 订单经济接口（API 14）

整合包可通过 Java 或 KubeJS 注册自己的货币和计价规则，并按模板来源和模板 ID 绑定。服务端保存每张订单的报价，订单卡会展示货币奖励及接单费。每张订单最多可列出 8 种奖励货币和 8 种费用货币，同一种货币在各自列表中只出现一次。金额采用整数最小单位，支持 0～8 位小数，单项金额上限为 9,007,199,254,740,991。金额为 0 时省略该项。通用物品、特殊物品和经验奖励仍可按现有规则独立配置。

### Java 注册方式

在模组启动时通过 `CreateAeroFreightApi` 调用以下方法。类型位于 `cn.blockforge.generated.createareofreight.api.economy.OrderEconomy`。完整注册示例见前面的英文部分。

| 方法 | 用途 |
|---|---|
| `registerEconomyProvider(id, provider)` | 注册原经济模组的扣款、入账和退款适配器。 |
| `registerOrderCurrency(currency)` | 注册货币 ID、适配器 ID、翻译键、备用名称、小数位数和图标。 |
| `registerOrderPricing(id, rule)` | 注册计价规则。回调接收只读订单信息和报价构建器。 |
| `bindOrderPricing(source, templateId, ruleId)` | 将规则绑定到指定来源和 ID 的模板。 |

计价回调可读取订单 ID、模板、货运距离、是否快递、货物类型、尺寸、重量、维度及起点和终点。可绑定的模板来源包括 `normal`、`special`、`animal`、`modifier` 和 `station_route`。报价在订单生成时保存，已有订单保留原有报价。未接取的预测订单改派时，按新目的地重新报价。计价回调只负责计算，建议快速返回。

### KubeJS 注册方式

在 `kubejs/startup_scripts/` 中注册。下例的 `wallet` 代表整合包自己的经济模组适配代码，需连接实际扣费、入账和可选的交易查询。

```js
AeroFreightEvents.registerOrderEconomies(event => {
  event.registerProvider('pack:wallet', false,
    tx => wallet.transact(tx.accountId(), tx.transactionId(), tx.action().name(), tx.amounts()),
    tx => wallet.query(tx.transactionId()))
  event.registerCurrency('pack:credits', 'pack:wallet', 'currency.pack.credits',
    '信用点', 2, 'item', 'minecraft:gold_nugget')
  event.registerCurrency('pack:vouchers', 'pack:wallet', '',
    '贸易券', 0, 'texture', 'pack:textures/gui/voucher.png')
})

AeroFreightEvents.registerOrderPricing(event => {
  event.register('pack:distance_pay', (order, quote) => {
    quote.reward('pack:credits', order.distanceBlocks() * 200, true, true)
    quote.reward('pack:vouchers', 3, false, false)
    quote.fee('pack:credits', 1250)
    quote.fee('pack:vouchers', 2)
    quote.allowSequentialFees()
  })
  event.bindTemplate('normal', 'long_haul', 'pack:distance_pay')
})
```

`reward` 的最后两个参数分别控制是否应用快递时间和货物完整度倍率。信用点设置了两位小数，所以 `1250` 显示为 `12.50`。图标类型可选 `item`、`texture` 或 `none`。贴图使用完整资源路径。图标缺失时显示名称和金额。保留货币 ID、所属适配器和最小单位的稳定性。货币与规则注册在重启后生效。

### 交易契约与故障恢复

交易对象包含服务器、账户 UUID、交易 UUID、操作类型和金额列表。KubeJS 可用 `accountId()` 和 `transactionId()` 获取字符串，使用 `amounts().get(i).currency()` 和 `amounts().get(i).amount()` 读取每一项。操作类型是 `DEBIT`（扣费）、`REFUND`（退费）和 `REWARD`（发奖）。返回值接受 `SUCCESS`、`INSUFFICIENT_FUNDS`、`FAILED` 或 `UNKNOWN`。其中余额不足和确定失败都表示余额未改变。异常按结果未知处理。脚本可以把不支持的查询参数设为 `null`。回调在服务端线程运行，交易查询应为只读。建议适配器按交易 ID 去重。

多币种费用默认要求一个适配器支持原子批量扣款。调用 `allowSequentialFees()` 后，可在没有共同批量能力时逐笔扣款，也可以跨经济模组。若后续步骤失败，航空货运对之前确认成功的扣款发起退款。交付后每笔货币独立结算给订单持有者，已确认到账的项目不会随待处理项目重复发放。确定失败的退款和奖励会用同一个交易 ID 重试。结果未知时先查询交易结果。若服务端在订单提交与外部余额更新的交界处退出，可能需要管理员根据日志和世界目录下的 `data/create_aerofreight_economy` 记录核对，备份存档时请保留该目录。

生命周期的 `FreightOrderSnapshot.economy()` 可读取报价中的基础报酬及费用，没有经济数据的订单返回 `null`。迁移模板时，请同步移除原先为该模板发钱的 `orderCompleted` 脚本，以免重复发奖。



## 从主手导入奖励（无需 API 或 KubeJS 注册）

管理员将目标物品拿在主手，打开 Editor 的“奖励配置 → 数据组件预设”，点击“从主手导入”。服务端直接复制主手物品的完整组件并保存独立预设，不消耗或修改原物品。该按钮只存在于数据组件预设页。

预设页可按名称或 ID 搜索、滚动浏览，查看物品预览，并编辑管理名称和物品堆栈 SNBT（包含 `id`、`count`、`components`）。点击“保存预设并生效”后立即保存；预设管理独立于其它订单配置的发布。API / KubeJS 注册的预设仅可浏览，其修改须通过注册代码完成。

文件保存在 `config/CreateAeroFreight/rewards/presets/imported_<随机ID>.snbt`。`preset` 是稳定引用 ID，`name` 为管理名称，`stack` 保存物品及其组件；数量归一为 1，发奖数量仍由奖励条目控制。管理名称不会覆盖物品自定义名称。导入后，在通用奖励或特殊奖励池条目的“数据组件预设”下拉框中选择该预设，再发布奖励配置即可重复引用。

文件编辑和删除前会生成备份，保存在 `rewards/presets/backups/`。删除正在被已发布奖励池引用的预设、改成与奖励条目不匹配的物品、输入无效组件，以及覆盖其他管理员或外部文件的新修改，都会被拒绝并提示原因。请先移除奖励池中的引用并发布，再删除预设。已有订单的奖励快照不会因预设编辑而改变。

服务器启动和 `/create_aerofreight reload_config` 热加载都会读取这些文件。文件语法、物品、组件、重复 ID 或奖励引用有误时，失败不会替换当前运行配置。缺少所属物品或组件的模组时无法恢复该预设。文件与 API 预设不能使用相同 ID。

单个预设最多 64 KiB，文件总量最多 512 KiB、最多 128 个。导入时会实际保存、恢复并比较组件，不可持久化的临时组件会被明确拒绝。多人游戏中预设文件存放于服务器；使用本功能时服务端、客户端需使用匹配版本的模组。

奖励池的“数据组件预设”下拉框显示管理名称，只列出当前奖励物品可用的预设，保存时仍引用稳定 ID。预设列表支持滚轮与拖动滚动条浏览；奖励池列表、物品预览及预设图标可悬停查看完整物品信息。
