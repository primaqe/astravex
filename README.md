# Astravex

A client-side Fabric mod for Hypixel SkyBlock (Minecraft 26.2). It only shows information and never plays for you.

| Part | What it does | Command |
|---|---|---|
| Items | Searches every storage you have opened, opens it on a click and lights up the slot. Leads you to chests on your island | `/av find <item>` |
| Crafting | Breaks an item down into everything it needs, uses what you own and picks the cheaper of buying and crafting | `/av crafting` |
| Money | Measures your own coins per hour for each activity, costs included, and ranks them | `/av money` |
| Trades | Follows what you bought and sold, and tells you when an item reaches your price | `/av trades` |
| Ready check | Compares your gear, pet, God Potion, arrows and free slots with your saved setup when a fight begins | `/av ready` |
| Ghost runs | Times a route from start to finish and shows a ghost of your best run | `/av ghosts`, `/av finish` |
| Player size | Makes your own player model wider, taller or deeper (0.1x to 5x). Only you see it; hitbox and reach stay normal | `/av size` |
| Gear lab | Compares two setups by the damage you really dealt, and says when the difference may be luck | `/av lab` |
| Bestiary | Lists the tiers you are closest to and counts your kills on from there | `/av bestiary` |
| Customize | Looks, interface, fight and world features, each with its own switch (see below) | `/av customize` |

`/av` or `/astravex` opens the menu. Keys can be set in Options > Controls.

## Customize

`Live view` shows the game next to the options. Nothing here is sent to the server or seen by others.

| Tab | Features |
|---|---|
| Looks | Item in hand (place, turn and size, also per item), swing style, item looks (name, dye, texture), trails and auras, pet style, giant camera, capes and wings, emotes (hold B), item inspect (hold H), outfit saver |
| Interface | Theme, scoreboard and player list, better tooltips, quick wheel (hold V), event island, pet XP card, bestiary tracker |
| Fights | Damage numbers and record hit, cooldown ring, slayer card, hit feedback, health warning, combo meter |
| World | Sky, time of day, fog and block outline, performance mode |

Off at first: trails, hit feedback, capes and wings, the sky and performance mode.

![Capes, wings and emotes](docs/looks.png)

**Your own cape or wings:** put a PNG or JPG into `config/astravex/pictures` (there is a button for the folder) and choose it under `Cape and wings`. A cape is 10 wide and 16 high; for wings, draw the right one with the shoulder at the left edge.
**Outfits:** six places for everything on the Looks tab and your player size. `/av outfit <1-6>` puts one on.

## Updates

Astravex can look for new versions on a GitHub page once an hour, and installs one when you click `Update` in the settings. The file has to match the checksum GitHub lists, and it takes the old one's place after the game has closed.
For a new version, raise `version` in `gradle.properties`, build, and publish a release with the tag `v<version>` that holds the jar under its own name. The page it looks at stands in `src/main/resources/assets/astravex/update.json`.

## Install

Put the jar from the [latest release](https://github.com/primaqe/astravex/releases/latest) and Fabric API into the `mods` folder. It works next to RNG Helper.

## Good to know

- A storage is known once you have opened it, and counts are as old as your last look.
- Money counts purse changes, items picked up and sacks. The sack message has to be switched on in SkyBlock's settings. Buying, selling and moving items in menus doesn't count as income; dungeon and Kuudra reward chests do.
- The bestiary knows an area once you have opened it there. Kills are counted for mobs you hit, or for close ones that die while no other player is near.
- The pet XP card reads the pet from Hypixel's player list, so its Pet widget has to be on.
- Commands are only sent when you click something.
- Prices come from Hypixel's public bazaar API and lb.tricked.pro. Nothing about you is sent, and it can be switched off.
- Everything is saved in `config/astravex`, separately for each SkyBlock profile.

## Build

`gradlew build` compiles and runs the unit tests. `gradlew runClientGameTest` plays through the mod in a real client and takes screenshots.
`tools/` holds the scripts that made the icons, the item list and the recipes.

The font is Inter (SIL Open Font License), see `LICENSE-Inter-font.txt`.

Recipes and NPC prices come from the [NotEnoughUpdates item repository](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) (MIT License), see `LICENSE-recipe-data.txt`.
