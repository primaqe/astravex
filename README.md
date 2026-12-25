# Astravex

A client-side Fabric mod for Hypixel SkyBlock (Minecraft 26.2). It only shows information and never plays for you.

| Part | What it does | Command |
|---|---|---|
| Items | Searches every storage you have opened, opens it on a click and lights up the slot. Leads you to chests on your island | `/avx find <item>` |
| Crafting | Breaks an item down into everything it needs, uses what you own and picks the cheaper of buying and crafting | `/avx crafting` |
| Shopping list | Keeps what you still need on the screen and ticks it off as you get it. A recipe's whole list goes on it with one click | `/avx shopping` |
| Finish item | Lists the enchants, stars, books, gems, scrolls and drill parts an item is still missing, the cheapest first. Hold Shift over any item to see the same in its tooltip | `/avx upgrades` |
| History | What came into your inventory and what left it, when, and from or to where | `/avx history` |
| Loan book | What you lent and borrowed. Notes it from your last trades and reminds you when the other player is online | `/avx loans` |
| Tidy up | Finds split stacks and says how many slots you would free | `/avx tidy` |
| Money | Measures your own coins per hour for each activity, costs included, and ranks them | `/avx money` |
| Trades | Follows what you bought and sold, and tells you when an item reaches your price | `/avx trades` |
| Order watch | Tells you when a bazaar order was probably outbid, without opening the bazaar | `/avx orders` |
| Sell planner | Compares selling at once, a sell offer and the NPC for everything you own, with the time it should take | `/avx sell` |
| Craft flips | Lists what sells for more than its parts cost, after tax and only with parts you can really get | `/avx flips` |
| Goals | Time to the next collection tier and to the skill level you choose, the cheapest missing magical power, and the museum donations with the most XP for your coins | `/avx collections`, `/avx skills`, `/avx accessories`, `/avx museum` |
| Ready check | Compares your gear, pet, God Potion, arrows and free slots with your saved setup when a fight begins | `/avx ready` |
| Ghost runs | Times a route from start to finish and shows a ghost of your best run | `/avx ghosts`, `/avx finish` |
| Player size | Makes your own player model wider, taller or deeper (0.1x to 5x). Only you see it; hitbox and reach stay normal | `/avx size` |
| Fitting room | Tries any armor, dye or helmet skin on a turning model, with the price of it all | `/avx fitting` |
| Gear lab | Compares two setups by the damage you really dealt, and says when the difference may be luck | `/avx lab` |
| Bestiary | Lists the tiers you are closest to and counts your kills on from there | `/avx bestiary` |
| Helpers | Open by themselves beside the menu they are about (accessory bag, museum, bestiary, collections, skills, bazaar, storages, forge), or as a card while you stand at the place | `/avx customize` |
| Screen editor | Moves, scales and switches off everything Astravex draws on your screen and beside menus | `/avx edit` |
| Customize | Looks, interface, fight and world features, each with its own switch (see below) | `/avx customize` |

`/avx` or `/astravex` opens the menu, `/avx help` lists every command. Keys can be set in Options > Controls.

## Customize

`Live view` shows the game next to the options. Nothing here is sent to the server or seen by others.

| Tab | Features |
|---|---|
| Looks | Items: item in hand (place, turn and size, also per item), item looks (name, dye, texture), enchantment glint, swing style, item inspect (press H: throw, catch, spin and both sides of the blade). You: capes and wings (still, moving or your own GIF), hats and halos, trails and auras, emotes (hold B), giant camera, name style (colors, icon and glow for your own name). Pets: pet style, shoulder buddy. Plus match my armor (cape, wings, hat, trail, glint and menus take the colors of your armor) and the outfit saver |
| Interface | Theme, menu themes for chests, better tooltips, slot lock and binding, quick wheel (hold V), scoreboard and player list, event island, big callouts for the messages you choose, clean chat (stacks repeats, shows the time, copies on click, hides spam) |
| Progress | Collection tracker, skill goals, bestiary tracker, pet XP card, accessory helper, museum helper, craft flips. Your items: history, loan book, item story (since when you have it, what you paid, kills), finish item, shopping list, tidy-up. Money: order watch, sell planner, price jump alert, chest value for dungeon and Kuudra rewards |
| Fights | Buff timers, mana forecast, Damage numbers and record hit, cooldown ring, slayer card, hit feedback, health warning, combo meter |
| World | Sky, time of day, fog and block outline, performance mode |

Off at first: name style, match my armor, trails, hit feedback, capes and wings, hats, glint, shoulder buddy, menu themes, the sky and performance mode.

![Capes, wings and emotes](docs/looks.png)

![Slot binding, menu theme, buff timers and craft flips](docs/new.png)

**Your own cape or wings:** put a PNG, JPG or GIF (capes only) into `config/astravex/pictures` (there is a button for the folder) and choose it under `Cape and wings`. A cape is 10 wide and 16 high; for wings, draw the right one with the shoulder at the left edge.
**Search:** the magnifier in the menu, Ctrl+F or `/avx search` finds features, single options, settings, commands, your items and recipes, and a click takes you there.

**Screen editor:** `/avx edit`, or `Edit screen` in Customize and the settings. Drag a part, turn the mouse wheel for its size, use the arrow keys for single steps. Shift places it without snapping. The Delete key or the Delete button switches the chosen part off; its switch brings it back. The button at the top of the box chooses the situation: what you change under `Everywhere` counts for all places, while the hub, your island, the Garden, dungeons, Kuudra, the mining, combat and foraging islands and the Rift can each differ from it. `Beside menus` and `Reward chests` are for the panels next to menus.

**Quiet signs and anvils:** Minecraft sends the text of signs and anvils back to the server even if you typed nothing. Where the server used translations or key names, that text comes from your own language, resource packs, mods and controls. Astravex keeps such text to itself, and selects it so that typing replaces it. Press End first if you want to edit it; then it is sent. All translations are treated alike, so the server gets no answer rather than a wrong one, and it can notice that. On a sign you typed on, translated lines you did not touch are sent empty. In an anvil, an item whose name is a translation loses that name when you take the result; a note above the anvil tells you. It only works on servers and can be switched off in Customize.

**Hotkeys:** every key can be changed in the options of its feature, or all of them in `/avx settings`.

**Slot lock:** open your inventory and press L over a slot to lock it. Hold L and move to the hotbar to bind the two: a shift-click then swaps them. L does nothing outside the inventory, but locked slots stay protected everywhere, also from dropping. In dungeons the drop key stays free, as it uses your class ability there.
**Outfits:** six places for everything on the Looks tab and your player size. `/avx outfit <1-6>` puts one on.

## Updates

Astravex can look for new versions on a GitHub page once an hour, and installs one when you click `Update` in the settings. The file has to match the checksum GitHub lists, and it takes the old one's place after the game has closed.
For a new version, raise `version` in `gradle.properties`, build, and publish a release with the tag `v<version>` that holds the jar under its own name. The page it looks at stands in `src/main/resources/assets/astravex/update.json`.

## Install

Put the jar from the [latest release](https://github.com/primaqe/astravex/releases/latest) and Fabric API into the `mods` folder. It works next to RNG Helper.

## Good to know

- A storage is known once you have opened it, and counts are as old as your last look.
- Money counts purse changes, items picked up and sacks. The sack message has to be switched on in SkyBlock's settings. Buying, selling and moving items in menus doesn't count as income; dungeon and Kuudra reward chests do.
- Collections, the accessory bag and the museum are known once you have opened their pages. Skills come from the player list, the text above the hotbar and the skill menu.
- Bazaar orders are known once you have opened "Manage Orders", new ones from the chat. Prices are a few minutes old, so "outbid" means probably.
- An item's story begins when this mod first sees it. Kills count for the item in your hand.
- Match my armor puts your old colors back when you switch it off.
- Auctions have no sales numbers, so check how often something sells before you craft it for a flip.
- The bestiary knows an area once you have opened it there. Kills are counted for mobs you hit, or for close ones that die while no other player is near.
- The pet style finds your pet by its name tag. Tags don't say whose pet it is, so next to somebody with the same one it takes the one that stays with you.
- The shoulder buddy takes its picture from your pet. For hidden pets and real animals, open your Pets menu once.
- The pet XP card reads the pet from Hypixel's player list, so its Pet widget has to be on.
- Commands are only sent when you click something.
- Prices come from Hypixel's public bazaar API and lb.tricked.pro. Nothing about you is sent, and it can be switched off.
- Everything is saved in `config/astravex`, separately for each SkyBlock profile.

## Build

`gradlew build` compiles and runs the unit tests. `gradlew runClientGameTest` plays through the mod in a real client and takes screenshots.
`tools/` holds the scripts that made the icons, the item list, the recipes and the goals.

The font is Inter (SIL Open Font License), see `LICENSE-Inter-font.txt`.

Recipes and NPC prices come from the [NotEnoughUpdates item repository](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) (MIT License), see `LICENSE-recipe-data.txt`.
