# QA tooling

This branch is the release candidate (`main`) plus tooling that is not part of the plugin.
`src/main` is identical to `main`; check with `git diff main -- src/main`.

## Mutation check

`qa/mutation-check.sh` breaks each production safeguard in turn, runs the test suite, and reports whether any test failed.
A mutant that survives means a safeguard has no test that depends on it. It restores the sources afterwards and needs a clean `src/main`.

```
bash qa/mutation-check.sh
```

Each line prints `killed` (a test failed, which is wanted) or `SURVIVED`.
The mutants cover restoration (opacity guard, parent change, interface hidden, end of animation, shutdown), cancellation (new item, other clicks,
drag, stall by time and by frames), and the shared interpolation (easing, premultiplied alpha, drain threshold and style).
Add a mutant here whenever a safeguard is added to `src/main`.

## Stress and timing

`StressTest` prints timings for a full inventory of ghosts and for idle frames. Run it with
`./gradlew test --tests com.inventoryanimations.StressTest -i`. The numbers come from a headless software canvas and
say nothing about client frame rate. The first lines it prints include JIT warm-up, so repeat the run before reading them.

## Manual checks: several things consumed in one tick

These need the live client, since the automated tests cannot show how the client orders its events.
Use a quiet area, with Eating and Drinking both on and the defaults for everything else. Tick the item off only if each slot animates and then looks native.

- [ ] Whole pie in one slot, half pie of the same kind in another: eat the whole pie, then the half, as close together as the game allows. Both slots should animate (the whole pie into its half, the half out).
- [ ] The same, but drop the half pie in the tick after clicking Eat on the whole one. The whole pie should still blend into its half.
- [ ] Pie and a potion in one tick: the pie blends and the potion drains, neither cutting the other short.
- [ ] Pie, potion and karambwan (or another combo food) in one tick: all three slots animate.
- [ ] Two potions of the same kind with different doses in two slots (4 and 3 doses): drink both in one tick. Both drain.
- [ ] Three identical potions: drink the first and the third. Only those two animate; the middle one stays still.
- [ ] Click Eat on a second food while the eating delay refuses it: the first food animates and the second slot does nothing.
- [ ] Click Eat, then Use or Drop on the same slot, in one tick: that slot is not animated as eating, and a food in another slot eaten in the same tick still is.
- [ ] Eat a pie in consecutive ticks across slots (pie, then its half, then a second pie): each change animates once and ends native.
- [ ] With heavy lag (or a brief disconnect), eat a pie: if the inventory only updates three or more ticks later it is not animated, which is intended. Note how often this happens, since it is the one remaining way a pie can change without animating.
- [ ] Open the bank, or switch the plugin off, in the middle of two simultaneous animations: both slots return to normal.

## Review notes: what the tests cannot settle

Verified from the RuneLite API sources, or by tests in this repository:

- Eat and drink clicks are only taken as consumption when the clicked slot then changes, within two ticks, from the clicked item to a different one. The label alone is never enough.
- `InventoryTrackerModelTest` checks the tracker against every pair of 4-slot inventories (identical items, stacks, other items), and every rearrangement with every set of waiting clicks.
- Any combination of the nine settings tried keeps eating, drinking and the generic fades independent, and ends every slot native.
- A worn item changed while its tab is hidden is not replayed when the tab is shown, and hiding the tab mid-animation restores the icon.

Cannot be established from container snapshots, so the tracker stays conservative:

- A stack that moves while its size changes is reported as one slot emptying and another appearing (a ghost and a fade-in).
- Two slots changing at once where one's new item looks like the other's old item cannot be told from a move unless an eat or drink click is waiting for the first slot. With one, the click decides.
- A crafted item that equals an item another slot loses in the same update is taken to be that item moving.
- Two refused clicks followed by a swap of those two items is reported as a swap, not as eating.

Interfaces that show the player's inventory beside another panel use the same inventory script (6011) as the bank's. Only the bank's and the Equipment Stats inventory are handled.
The RuneLite API names, among others, these side inventories: `Shopside.ITEMS`, `BankDepositbox.INVENTORY`, `GeOffersSide.ITEMS`, `GePricecheckerSide.ITEMS`, `DeathCofferSide.ITEMS`,
`PartydropSide.ITEMS`, `ItemsetsSide.ITEMS` and `Tradeside.SIDE_LAYER`. Which of them draw the real inventory with that script is not in the API sources and has not been checked in the client,
so none is supported. The looting bag (`Bankside.LOOTINGBAG_ITEMS`, `WildernessLootingbag.ITEMS`), shop stock (`Shopmain.ITEMS`) and trade offers (`Trademain.CONTAINER`) are not the player's inventory and must never be animated.
While one of these interfaces replaces the inventory tab, pending animations are dropped rather than drawn.

## Manual checks: interfaces, compatibility and lifecycle

- [ ] Open a shop, the deposit box, a trade, the Grand Exchange and a price checker while an animation runs, then close them: the inventory icons are native, and nothing replays.
- [ ] In each of those interfaces, note whether items picked up, deposited or sold animate in the side inventory. Record the widget ids from the widget inspector for any that do, so support can be considered.
- [ ] Use a shop, a looting bag and a trade offer: none of their contents animate.
- [ ] Swap two items in the inventory (drag) while an Eat click is waiting on one of them: both icons are native with no blend.
- [ ] With Menu Entry Swapper making Eat or Drink the left-click, and with shift-click set to Drop: eating and drinking still animate, and a shift-click drop of food does not blend.
- [ ] With Instant Inventory, Inventory ReTexture, Inventory Tags and Item Charges on: icons and tags still show correctly during and after an animation, and a charged item changing charge crossfades.
- [ ] With Consumable Cooldowns on: eating twice in a tick animates only what the server accepts.
- [ ] Drag a slot while another animates, then release: both end native.
- [ ] Switch between fixed, resizable classic and resizable modern layouts mid-animation: icons are native and no ghost is left behind.
- [ ] Die and respawn, hop worlds, log out and in, and switch RuneLite profiles: no animation replays and nothing stays hidden. Note whether the death's inventory loss shows ghosts.
- [ ] Switch the plugin off and on repeatedly during animations: every icon ends native.
- [ ] Craft, fletch, make potions, clean herbs, open caskets and uncharge items: each change looks sensible (a replaced item fades in, a used one fades out) and none blends as if eaten.
- [ ] Switch several worn items at once with a gear switch, including a two-handed weapon, ammunition and a charged amulet: each slot animates, and none stays hidden.

## Side inventories: evidence and the diagnostic build

From the RuneLite sources (API 1.13.9 and the client plugins), none verified against the live client:

- `EquipmentSide.ITEMS` slots are drawn by script 154 (`INTERFACE_INV_DRAW_SLOT_BIG`), not 6011, so they are never announced; the plugin binds them once the slot shows its item.
- The Anti Drag plugin treats `BankDepositbox.INVENTORY` as a container whose dynamic children are slots, built by script 144.
- The Item Stats plugin hides `GeOffersSide.ITEMS` while it shows its own panel, so that widget can be hidden although the Grand Exchange is open.
- Nothing in the sources gives the slot-to-child mapping, the redraw script or the timing of `Shopside`, `GeOffersSide`, `GePricecheckerSide`, `DeathCofferSide`, `PartydropSide` or `ItemsetsSide`.

None of these is supported until the diagnostic output below shows, for each, that child N holds inventory slot N, that its contents follow the inventory, and when it is redrawn.

`diag/side-inventory-widgets` (local, not for merging) adds `SideInventoryDiagnostics`, which only reads widgets and logs `[IA-DIAG]` lines to `~/.runelite/logs/client.log`.
Run it with `git checkout diag/side-inventory-widgets` then `./gradlew run`, and with a few items in the inventory open each of: a shop, the deposit box, the Grand Exchange offer screen, the price checker,
the death coffer, a party chest, an item sets screen, Equipment Stats and the bank. At each, pick up or drop an item once and click an item once. Then send the `[IA-DIAG]` lines.
Per interface it reports whether the widget is shown, its bounds and parent, how many children there are and how many match the real inventory slot by slot (item and quantity),
how many frames the widget takes to follow an inventory change, which scripts redraw its children, and what a click reports. The shop's stock widget is included for contrast and must not match.
Trading is not covered.
