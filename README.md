<div style="text-align: center;" align="center">

![StorageHint Icon](src/main/resources/assets/storagehint/icon.png)

# Storage Hint

**A client-side Fabric mod for Hypixel SkyBlock. Preview your storage items as how you last saw them.**

</div>

## How it works

Open a storage page once. When you close it, the mod saves its items on your computer, separately for each account and SkyBlock profile. A page you have not opened yet shows "No preview data" instead.

A preview is the last state you saw. If a co-op member changes a page, open it again to refresh the preview.

The mod only works while you are playing SkyBlock, which it tells from the title of the sidebar. If you have Hypixel's own [Hypixel Mod API](https://modrinth.com/mod/hypixel-mod-api) installed, the mod uses its answer instead, which is more reliable. In lobbies and other games it saves and shows nothing.

## Your saved data

Previews are saved in `config/storagehint/cache`, in folders named after your account ID and SkyBlock profile ID. They stay on your computer and are not encrypted.

**Before you share your `config` folder or export a modpack, delete or leave out `config/storagehint/cache`.** Anyone who gets those files can see what your storage held, even if you turned off the Inventory API in SkyBlock. Deleting the folder is safe: open your storage pages again to save new previews.

## Other mods

If Skyblocker, SkyOcean, Enhanced Storage or Skysoft already shows a storage preview or overlay, Storage Hint gives way to it.

## Settings

Type `/storagehint config` to open the settings screen, which shows a sample preview of your choices. With [Mod Menu](https://modrinth.com/mod/modmenu) installed, you can also open it from the mod list. The settings are saved in `config/storagehint/config.json`. If the mod cannot read that file, it uses the default settings and keeps a copy of the file as `config.json.bak`.

- **Preview style:** a grid like the real page, or a compact row of icons.
- **Item names:** list one item per row with its name in compact view.
- **View all:** show as many rows as fit on the screen in compact view. Scroll with the mouse wheel to see any others.
- **Menu titles, profile message and sidebar title:** change these if Hypixel renames them. In titles, `{page}` is the page number and `*` is any text. A title can have up to three `*`.

## Commands

| Command                                       | What it does                                    |
|-----------------------------------------------|-------------------------------------------------|
| `/storagehint`                                | Shows the version and a link to the source code |
| `/storagehint help`                           | Lists the commands                              |
| `/storagehint config` or `cfg`                | Opens the settings screen                       |
| `/storagehint style [grid/compact]`           | Changes the preview style                       |
| `/storagehint compact-view name [on/off]`     | Changes **Item names**                          |
| `/storagehint compact-view view-all [on/off]` | Changes **View all**                            |

Leave out the value to see the current one. The commands run on your computer and are not sent to the server.

## Hypixel rules

The mod only reads what the server has already sent you. It never sends commands, clicks, or opens menus. It sends nothing at all by itself. If you install the Hypixel Mod API, that mod sends Hypixel one small message when you connect, asking to be told which game you are in. Hypixel does not approve individual mods, so as with any mod, you use it at your own risk.

## Requirements

Minecraft 26.3, Fabric Loader and Fabric API. Mod Menu and the Hypixel Mod API are optional.

## Licence

[MIT](LICENSE)
