# CobblemonBroadcaster

Server-side Pokémon notifications for Fabric 1.21.1 and Cobblemon 1.8.4. 
This fork builds on [FLalejandro's CobblemonBroadcaster](https://github.com/FLalejandro/CobblemonBroadcaster).

# Configuration

The server creates missing files in `config/CobblemonBroadcaster/` at startup. 
Existing files are preserved. 
Edit [config.yml](src/main/resources/CobblemonBroadcaster/config.yml) for notifications and [world-blacklist.yml](src/main/resources/CobblemonBroadcaster/world-blacklist.yml) for dimensions.

Run `/cobblemonbroadcaster reload` after saving. 
The permission is `cobblemonbroadcaster.reload` with operator level 2 as the fallback. 
If validation fails, both files keep their last working settings. 
If the first load fails, fix the error and reload to enable broadcasts.

New files use `Config-Version: 2.0.0`. 
Both files also accept version `1.2.0` from the original CobblemonBroadcaster. 
When upgrading, check the order of your categories. 
Equal priorities follow YAML order, including for built-in categories such as shiny.

## A first example

```yaml
Config-Version: 2.0.0
shiny_ditto:
  Priority: 200
  Global-Alert: true
  Conditions:
    - shiny
    - species:ditto
  CaptureMessage: "<gold>{player} <yellow>caught a shiny <gold>{pokemon} <yellow>with <gold>{ball}<yellow>!"
  CaptureMessageOthers: "<gold>{player} <yellow>caught a shiny <gold>{pokemon} <yellow>with <gold>{ball}<yellow>! It spawned near <gold>{spawn_player}<yellow>."
```

With Alex as the original spawn player and Sam as the catcher, a client would see “Sam caught a shiny Ditto with Ultra Ball! It spawned near Alex.”

## Category options

Category names, matching types and condition values match case-insensitively. Use unique category names.

| Option          | Default | Behavior                                                                                                                  |
|-----------------|---------|---------------------------------------------------------------------------------------------------------------------------|
| `enabled`       | `true`  | Set to `false` to skip this category for every event.                                                                     |
| `Global-Alert`  | `true`  | Global alerts can reach all online players. Private alerts go only to the player responsible for the event.               |
| `Priority`      | `0`     | Higher wins. Use any unquoted integer. Ties follow file order.                                                            |
| `Match-Type`    | `auto`  | Controls what the category name matches. Mutually exclusive with `Conditions`                                             |
| `Conditions`    | omitted | All listed conditions must pass. The category name becomes a descriptive identifier. Mutually exclusive with `Match-Type` |

Each player receives the highest-ranked eligible message for that event. 
A private rule at 120 and a global rule at 100 give the player the private message & everyone else the global message. 
If the global rule ranks first, everyone gets that message instead. 
If the responsible player is unknown, private delivery is skipped and eligible global rules apply.

### Match-Types

| Type      | Example category  | Matches                                                                                                                      |
|-----------|-------------------|------------------------------------------------------------------------------------------------------------------------------|
| `auto`    | `shiny`           | Shiny status, identifiers from aspects and labels, species IDs and non-standard form names.                                  |
| `aspect`  | `antique`         | A resolved aspect of a Pokémon.                                                                                              |
| `label`   | `starter`         | A label of the current form, including addon and datapack labels. Forms without their own labels inherit the species labels. |
| `species` | `ditto`           | A species path or a full ID such as `"cobblemon:ditto"`. Use the full ID to distinguish namespaces.                          |
| `form`    | `alola`           | The current form name. Explicit form matching includes the standard form, usually `Normal`.                                  |

A bare condition uses automatic matching. 
To restrict it, prefix the identifier with a type, for example `aspect:alpha`, `species:cobblemon:ditto` or `form:antique`. 
Quote exclusions because YAML treats a leading exclamation mark as a tag. 
Conditions test the Pokémon directly and require no other categories.

### Conditions

```yaml
non_shiny_starter:
  Conditions:
    - label:starter
    - "!shiny"
  SpawnMessage: "<green>A wild {pokemon} spawned near you!"
```
This would only display _"A wild X spawned near you!"_ when it is a starter **and not** shiny

Use a non-empty list of strings.
Duplicate conditions, direct contradictions and unknown type prefixes cause a reload error. 
Unknown bare identifiers are permitted for addons, so check their spelling if a rule never fires.

## Events and messages

Use [MiniMessage](https://docs.advntr.dev/minimessage/format.html) formatting or other Minecraft [Color Codes](https://minecraft.wiki/w/Formatting_codes#Java_Edition_2) such as `&6` or `&#FFAA00`. 
Omit a message, leave it empty or set it to `""` to let lower-ranked categories handle that event. 
Boolean `false` is invalid for a message.

| Message                | Trigger                                               | Private recipient and `{player}`                                |
|------------------------|-------------------------------------------------------|-----------------------------------------------------------------|
| `SpawnMessage`         | Natural spawn                                         | Player the Pokémon spawned near                                 |
| `SpawnMessage-Snack`   | PokéSnack lure                                        | Player who placed the snack                                     |
| `SpawnMessage-Fishing` | Pokémon reeled in with a Poké Rod                    | Player who reeled it in                                        |
| `SpawnMessage-Safari`  | Haunted Monitor or sub-dungeon encounter              | Monitor user or player receiving the encounter                  |
| `CaptureMessage`       | Successful capture by player it spawned on            | Catcher                                                         |
| `FaintMessage`         | Wild Pokémon faints in battle by player it spawned on | Source player, or the sole participant if the source is unclear |
| `ReviveMessage`        | Fossil revival with a known player                    | Reviver                                                         |

### CobbleSafari

CobbleSafari is optional. With CobbleSafari 0.4.1 installed, `SpawnMessage-Safari` covers Rotom released from Haunted Monitors and wild sub-dungeon rewards. Ordinary natural spawns in the Safari dimension still use `SpawnMessage`.

```yaml
rotom:
  Match-Type: species
  Global-Alert: false
  SpawnMessage-Safari: "<yellow>You encountered <gold>{pokemon} <yellow>at {x}, {y}, {z}!"
```

Private alerts go to the player who used the monitor or received the encounter. 
The same player is recorded for later captures and faints even if the category has no Safari message. 
Missing or blank messages allow lower-ranked categories to supply a Safari message. 
Doesn't fall back to `SpawnMessage`.

The hooks stay disabled if CobbleSafari is absent or has a different version. The message key is valid in either case.

### When another player catches/defeats the Pokémon

Use `CaptureMessageOthers` & `FaintMessageOthers` to mention the original spawn player only when someone else acts. 
The server compares UUIDs. The choice depends on the two players involved, regardless of who reads the message.

```yaml
shiny:
  Global-Alert: true
  CaptureMessage: "<gold>{player} <yellow>caught a shiny <gold>{pokemon} <yellow>with <gold>{ball}<yellow>!"
  CaptureMessageOthers: "<gold>{player} <yellow>caught a shiny <gold>{pokemon} <yellow>with <gold>{ball}<yellow>! It spawned near <gold>{spawn_player}<yellow>."
  FaintMessage: "<red>A shiny <dark_red>{pokemon} <red>has fainted."
  FaintMessageOthers: "<dark_red>{player} <red>defeated a shiny <dark_red>{pokemon} <red>that spawned near <dark_red>{spawn_player}<red>."
```

If both players are known and their UUIDs differ, the matching category uses its non-blank `Others` message when available. 
Otherwise, it uses its regular message. 
Leave `{spawn_player}` out of regular messages to avoid repeated or unknown names. 
When neither message applies, matching continues to the next category. 
An `Others` message can stand alone. Priority and private recipients stay the same.

## Placeholders

| Placeholder         | Available in                                                                                                          | Meaning                                         |
|---------------------|-----------------------------------------------------------------------------------------------------------------------|-------------------------------------------------|
| `{pokemon}`         | All                                                                                                                   | Pokémon Species name                            |
| `{player}`          | All                                                                                                                   | Player responsible for this event               |
| `{spawn_player}`    | `SpawnMessage`, `SpawnMessage-Snack`, `SpawnMessage-Fishing`, `SpawnMessage-Safari`, `CaptureMessage`, `CaptureMessageOthers`, `FaintMessage` & `FaintMessageOthers` | Original spawn player, PokéSnack placer, angler or Safari encounter player |
| `{ball}`            | `CaptureMessage` & `CaptureMessageOthers`                                                                             | Name of the ball that caught the Pokémon        |
| `{gender}`          | `SpawnMessage`, `SpawnMessage-Snack`, `SpawnMessage-Fishing` & `SpawnMessage-Safari`                                                                                 | Gender symbol (male/female/none)                |
| `{x}`, `{y}`, `{z}` | `SpawnMessage`, `SpawnMessage-Snack`, `SpawnMessage-Fishing` & `SpawnMessage-Safari`                                                                                 | Coordinates of the spawn                        |
| `{dimension}`       | `SpawnMessage`, `SpawnMessage-Snack`, `SpawnMessage-Fishing` & `SpawnMessage-Safari`                                                                                 | Dimension of the spawn                          |
| `{biome}`           | `SpawnMessage`, `SpawnMessage-Snack`, `SpawnMessage-Fishing` & `SpawnMessage-Safari`                                                                                 | Biome of the spawn                              |

An unavailable player name displays as `Unknown`. Spawn attribution is tracked in memory even when no spawn alert is configured. A known name survives logout while the Pokémon stays loaded. Attribution can be lost when a wild Pokémon unloads, the server restarts, or the spawn came from a command. A snack placed by an offline player may only supply a UUID. A capture clears the recorded spawn. Adding `{spawn_player}` does not redirect private notifications.

## Dimension blacklist

```yaml
Config-Version: 2.0.0
Blacklisted-Worlds:
  - "minecraft:the_end"
```

Use full dimension IDs. 
Set `Blacklisted-Worlds: []` to allow every dimension. 
The check applies to the event's world. 
A global announcement from an allowed world still reaches players in other dimensions.