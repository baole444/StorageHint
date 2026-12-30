# Storage Hint

A client-side Fabric mod for Hypixel SkyBlock. Hover an ender chest page or backpack in the storage menu to preview the items it last held, without opening it.

## How it works

Open a storage page once. When you close it, the mod saves its items on your computer, separately for each account and SkyBlock profile. A page you have not opened yet shows "No preview data" instead.

A preview is the last state you saw. If a co-op member changes a page, open it again to refresh the preview.

## Other mods

If Skyblocker, SkyOcean, Enhanced Storage or Skysoft already shows a storage preview or overlay, Storage Hint gives way to it.

## Settings

Install [Mod Menu](https://modrinth.com/mod/modmenu) to open the settings screen, which shows a sample preview of your choices, or edit `config/storagehint/config.json`.

- **Preview style:** a grid like the real page, or a compact row of icons.
- **Item names:** list one item per row with its name in compact view.
- **View all:** show as many rows as fit on the screen in compact view. Scroll with the mouse wheel to see any others.
- **Menu titles and profile message:** change these if Hypixel renames its menus. In titles, `{page}` is the page number and `*` is any text.

## Hypixel rules

The mod only reads what the server has already sent you. It never sends packets or commands, clicks, or opens menus. Hypixel does not approve individual mods, so as with any mod, you use it at your own risk.

## Requirements

Minecraft 26.3, Fabric Loader and Fabric API.

## Licence

[MIT](LICENSE)
