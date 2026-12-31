<div style="text-align: center;" align="center">

![StorageHint Icon](src/main/resources/assets/storagehint/icon.png)

# Storage Hint

**A client-side Fabric mod for Hypixel SkyBlock. Preview the storage items as how you last saw them.**

</div>

## How it works

Open a storage page once. Upon closing it, the mod saves its items locally, separately for each account and SkyBlock profile. A page that have not opened yet shows "No preview data" instead.

Hover a page in the `Storage` menu to see its preview. In the Rift, hover the Rift Storage icon in the SkyBlock Menu instead. If Rift Storage has two saved pages, press the right arrow key while the preview is shown to switch between them.

A preview is the last state the storage was opened. If a co-op member changes a page, open it again to refresh the preview.

The mod only works while you are playing SkyBlock, which it tells from the title of the sidebar. If Hypixel's own [Hypixel Mod API](https://modrinth.com/mod/hypixel-mod-api) is installed, the mod uses its answer instead, which is more reliable. In lobbies and other games it saves and shows nothing.

## Saved data

Previews are saved in `config/storagehint/cache`, in folders named after your account ID and SkyBlock profile ID. They stay on your computer and are not encrypted.

**Before sharing the `config` directory or export a modpack, delete or leave out `config/storagehint/cache`.** Anyone who gets those files can see what storages held, even if the Inventory API in SkyBlock was turned off.
Deleting the folder is safe: open the storage pages again to save new previews.

## Other mods

If Skyblocker, SkyOcean, Enhanced Storage or Skysoft already shows a storage preview or overlay, Storage Hint gives way to it.

## Settings

Type `/storagehint config` to open the settings screen, which shows a sample preview of choices. With [Mod Menu](https://modrinth.com/mod/modmenu) installed, the config can also be opened from the mod list. The settings are saved in `config/storagehint/config.json`. 
If the mod cannot read that file, it uses the default settings and keeps a copy of the file as `config.json.bak`.

- **Preview style:** a grid like the real page, or a compact row of icons.
- **Item names:** list one item per row with its name in compact view.
- **View all:** show as many rows as fit on the screen in compact view. Scroll with the mouse wheel to see any others.
- **Switch preview page:** the key that switches between the pages of Rift Storage. Change it in the game's own controls, under Storage Hint. It only works while a preview with another page is shown.
- **Menu titles, profile message and sidebar title:** change these if Hypixel renames them. In titles, `{page}` is the page number and `*` is any text. The Rift Storage title has no page number. A title can have up to three `*`. The button beside each field restores its default.

## Commands

| Command                                       | What it does                                    |
|-----------------------------------------------|-------------------------------------------------|
| `/storagehint`                                | Shows the version and a link to the source code |
| `/storagehint help`                           | Lists the commands                              |
| `/storagehint config` or `cfg`                | Opens the settings screen                       |
| `/storagehint style [grid/compact]`           | Changes the preview style                       |
| `/storagehint compact-view name [on/off]`     | Changes **Item names**                          |
| `/storagehint compact-view view-all [on/off]` | Changes **View all**                            |

Leave out the value to see the current one. The commands run on the client and are not sent to the server.

## Hypixel rules

The mod only reads what the server has already sent to the client. It never sends commands, clicks, or opens menus. It sends nothing at all by itself. If the Hypixel Mod API is installed, that mod sends Hypixel one small message when the client connect, asking to be told which game the player is in. 
Hypixel does not approve individual mods, so as with any mod, use it at ones own risk.

## Requirements

Minecraft 26.3, Fabric Loader and Fabric API. Mod Menu and the Hypixel Mod API are optional.

## Disclosure

This project is create with personal interest only and has no plan to be published in the future. AI had been used in implementing the design. All assets (icons) are handmade. 

## Licence

[MIT](LICENSE)
