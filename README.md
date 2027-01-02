<div style="text-align: center;" align="center">

![StorageHint Icon](src/main/resources/assets/storagehint/icon.png)

# Storage Hint

**A client-side Fabric mod for Hypixel SkyBlock. Preview storage contents as last seen, with item highlighting for all the rummaging needs.**

</div>

## How it works

Open a storage page once. Upon closing it, the mod saves its items locally, separately for each account and SkyBlock profile. A page that have not opened yet shows "No preview data" instead.

Hover a page in the `Storage` menu to see its preview. In the Rift, hover the Rift Storage icon in the SkyBlock Menu instead. If Rift Storage has two saved pages, press the right arrow key while the preview is shown to switch between them.

A preview is the last state the storage was opened. If a co-op member changes a page, open it again to refresh the preview.

The mod only works while playing SkyBlock, which it tells from the title of the sidebar. If Hypixel's own [Hypixel Mod API](https://modrinth.com/mod/hypixel-mod-api) is installed, the mod uses its answer instead, which is more reliable. 
In lobbies and other games it saves and shows nothing, except for the SkyBlock items in JEI and REI described below.

## Item highlight

This feature requires [JEI](https://modrinth.com/mod/jei) or [REI](https://modrinth.com/mod/rei).

Open any chest-type menu in SkyBlock, point at an item and press `H`. The item can be in JEI, in REI, or in a slot. From then on, every slot that holds this item is covered with a colour, in the menu and in the inventory below it.

- **Matching**: items are told apart by their SkyBlock ID, so a reforge or enchantments make no difference. Pets also count by rarity, and runes, potions, attribute shards and books with one enchantment by level. A plain Minecraft item picked from JEI or REI stands for every SkyBlock item made of it.
- **The list**: your items are at the left edge of the screen. Move the mouse there and press `>` to expand the list. Then you can change a colour, delete an item or clear all of them. It holds up to 64 items, and each new one gets a colour that is not in use yet.
- **Storage**: highlighted items also have their colour in the storage previews. In the storage menu, a page that holds one has the colour of the first one in it. Both can be turned off with `Highlight previews`.

### SkyBlock items in JEI and REI

The mod will attempt to import all SkyBlock items to JEI and REI. All Minecraft item SkyBlock replaced will be hidden. If other mods also add the same items, they are not listed twice. Recipes are not included.

The list comes with the mod. Two possible way to update it:
- **From Hypixel**: the first time logging into SkyBlock, the mod will ask in chat if it may load new items from Hypixel's public API. When confirmed, it does so once, and then again after a SkyBlock update. New pets, books, runes, potions and shards are not in that list.
- **From the item repository**: use the `Update from repository` button in config menu to download the latest full list.

To notice an update, the mod needs the SkyBlock version, which will be sent on join for a period of time after an update.
Meeting an item that no list has also counts as a sign of an update.

> [!TIP]
> Talk to Jerry on your private island and open `Patch Notes` once. This will also enable the mod to read the SkyBlock version.

If new items are loaded during play, chat shows `[Reload item list]` to make them appear at once. `[Always reload]` does that by itself from then on.

## Saved data

Previews are saved in `config/storagehint/cache`, in folders named after the account ID and SkyBlock profile ID. They stay local and are not encrypted.

Deleting the folder is safe as new preview will be saved upon opening the storage pages again.

> [!CAUTION]
> Before sharing the `config` directory or export a modpack, delete or leave out `config/storagehint/cache`.
>
> Those files can expose what storages held, even if the Inventory API in SkyBlock was turned off.

The other files in `config/storagehint` do not name the account or hold any storage pages:

| File                  | Content                                                                                               |
|-----------------------|-------------------------------------------------------------------------------------------------------|
| `config.json`         | The settings                                                                                          |
| `highlights.json`     | The items highlighted by player, with their names and colours                                         |
| `hypixel_items.json`  | Items loaded from Hypixel, the last SkyBlock version seen, and the IDs of seen items that no list has |
| `skyblock_items.json` | The list downloaded from the item repository                                                          |
| `api-test.txt`        | Only after `Save failed IDs`: the items from the last API test that could not be converted            |

## Other mods

If Skyblocker, SkyOcean, Enhanced Storage or Skysoft already shows a storage preview or overlay, Storage Hint gives way to it.

## Settings

Type `/storagehint config` to open the settings screen, which has three tabs and shows samples of choices. With [Mod Menu](https://modrinth.com/mod/modmenu) installed, the config can also be opened from the mod list. The settings are saved in `config/storagehint/config.json`. 
If the mod cannot read that file, it uses the default settings and keeps a copy of the file as `config.json.bak`.

<details open>
 <summary><i><b>List of configurations</b></i></summary>

- **Preview**:
  - Preview style: a grid like the real page, or a compact row of icons.
  - Item names: list one item per row with its name in compact view.
  - View all: show as many rows as fit on the screen in compact view. Scroll with the mouse wheel to see any others.


- **Highlight**:
  - Highlight style: `Steady`, `Blink`, `Pulse` or `Off`. `Off` also hides the list, but keeps its items.
  - Intensity: how strong the colour is, from 20% to 86%.
  - Blink interval and Pulse interval: how long one blink or pulse takes, from 0.5 to 5 seconds.
  - Highlight previews: also highlight items in storage previews, and the pages in the storage menu that hold them.
  - Animate compact view: let highlights in compact previews blink or pulse too. They stay steady otherwise, which is easier to read.
  - Highlight key: opens the game's controls to change the key.
  - SkyBlock items: whether they are listed in JEI and REI.


- **Advanced**:
  - Items from Hypixel: `Ask`, `ON` or `OFF`. This is the answer to the question in chat.
  - Reload automatically: show changed items in JEI and REI without asking.
  - Item repository and Allow HTTP: where the full list is downloaded from. The address must start with `https://` unless you allow HTTP, which is not encrypted.
  - Tools: update the items, test Hypixel's API, delete the downloaded items, or reload JEI and REI.
  - SkyBlock text: the menu titles, sidebar title and chat messages the mod looks for. Change these if Hypixel renames them. In titles, `{page}` is the page number and `*` is any text. Only the ender chest and backpack titles have a page number. A title can have up to three `*`. The button beside each field restores its default.

Both keys are in the game's own controls, under Storage Hint:

- Highlight item (`H`): highlights the item under the mouse. It only works in chest-type menus.
- Switch preview page (right arrow): switches between the pages of Rift Storage. It only works while a preview with another page is shown.

</details>

## Commands

| Command                                           | What it does                                    |
|---------------------------------------------------|-------------------------------------------------|
| `/storagehint`                                    | Shows the version and a link to the source code |
| `/storagehint help`                               | Lists the commands                              |
| `/storagehint config` or `cfg`                    | Opens the settings screen                       |
| `/storagehint style [grid/compact]`               | Changes the preview style                       |
| `/storagehint compact-view name [on/off]`         | Changes **Item names**                          |
| `/storagehint compact-view view-all [on/off]`     | Changes **View all**                            |
| `/storagehint highlight [off/steady/blink/pulse]` | Changes **Highlight style**                     |
| `/storagehint highlight previews [on/off]`        | Changes **Highlight previews**                  |
| `/storagehint highlight animate-compact [on/off]` | Changes **Animate compact view**                |
| `/storagehint items [on/off]`                     | Changes **SkyBlock items**                      |
| `/storagehint items hypixel [on/off]`             | Changes **Items from Hypixel**                  |
| `/storagehint items update`                       | Loads new items from Hypixel now                |
| `/storagehint items reload`                       | Shows changed items in JEI and REI now          |
| `/storagehint items auto-reload [on/off]`         | Changes **Reload automatically**                |

Leave out a value in brackets to see the current one. The commands run on the client and are not sent to the server.

## Hypixel rules

The mod only reads what the server has already sent to the client. It never sends commands, clicks, or opens menus. It sends the server nothing at all by itself. If the Hypixel Mod API is installed, that mod sends Hypixel one small message when the client connect, asking to be told which game the player is in.

Clicks and scrolling on the highlight list are used by the list and do not reach the game. Otherwise, clicking the list would drop the holding item. Also applied when typing a colour value in the picker popup. All other input stays as it is.

Web request and connections are limited to these two scenarios:
- Hypixel's public item list (`api.hypixel.net`): upon accepted, once at first and then only after a sign of a SkyBlock update. At most once a day, or when executed with button in config menu / storage hint's command.
- The item repository (on GitHub by default): only when `Update from repository` is pressed.

A request contains the mod and its version. Nothing about the player or their account is sent.

Hypixel does not approve individual mods, so as with any mod, use it at ones own risk.

## Requirements

Minecraft 26.3, Fabric Loader and Fabric API. Mod Menu and the Hypixel Mod API are optional. Item highlight requires JEI or REI.

## Disclosure

This project is created with personal interest only and has no plan to be published in the future. AI had been used in implementing the design. All assets (icons) are handmade. 

## Licence

[MIT](LICENSE)

The list of SkyBlock items is made from the [NotEnoughUpdates item data](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) (MIT, Copyright © 2020 Moulberry), as converted by [SkyblockAPI/Repo](https://github.com/SkyblockAPI/Repo). 
The [licence text](src/client/resources/META-INF/licenses/NotEnoughUpdates-REPO.txt) is also in the mod's jar.

## Disclaimer

> [!WARNING]
> NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
>
> Storage Hint is a fan-mode mod and is not affiliated with or endorsed by Hypixel.
