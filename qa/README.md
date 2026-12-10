# QA tooling

This branch is the release candidate (`main`) plus tooling that is not part of the plugin.
`src/main` is identical to `main`; check with `git diff main -- src/main`.

## Mutation check

`qa/mutation_check.py` breaks each production safeguard in turn and checks that the test suite notices. `qa/mutation-check.sh` runs it, as before.

```
python qa/mutation_check.py            # control run, then every mutant (about an hour); writes qa/mutation-results.txt
python qa/mutation_check.py --list     # the mutants and the duplicates
python qa/mutation_check.py --check    # only apply and compile each mutant (a few minutes)
python qa/mutation_check.py --only X01,D12
python qa/mutation_check.py --mutants qa/selftest_mutants.py   # checks the tool itself
```

Each mutant is applied, compiled, and only then tested. It is reported as `killed` (compiled, and a test failed an assertion), `SURVIVED` (every test passed),
`COMPILE FAILURE`, `NOT APPLIED` (its text is no longer in the source: update it) or `NOT CLASSIFIED` (a build problem). Only `killed` counts as a kill.
It needs a clean `src/main`, runs the unmodified code first, restores each source from a copy held in memory, compares hashes, and reports at the end whether
every source is byte-identical to how it started.

The mutants are in `qa/mutants.py`:

| Ids | Covers |
| --- | --- |
| Q01-Q37 | the original safeguards: restoration, cancellation, interpolation and drain, movement and ghost placement, side and worn-equipment interfaces, trading |
| X01-X26 | lifecycle and event wiring (before render, widget closed, log-out, start-up seeding, shutdown), overlay layers, stall and timeouts, sprite drawing |
| P01-P12 | the sprite provider: the native shadow colour, outline, stack number, noted flag, zoom, and what happens without a sprite |
| D01-D14 | the clamped visibility settings, the equipment slot bounds check and the ghost start marker |
| R01-R12 | the drinking duration range and default, both drinking styles and cancellation |

X24, R10 and R11 are duplicates of Q03, Q17 and Q18 and are not run. Add a mutant whenever a safeguard is added to `src/main`; ids are not reused.

## Stress and timing

`StressTest` prints timings for a full inventory of ghosts and for idle frames. Run it with
`./gradlew test --tests com.inventoryanimations.StressTest -i`. The numbers come from a headless software canvas and
say nothing about client frame rate. The first lines it prints include JIT warm-up, so repeat the run before reading them.

A separate seeded long-session harness, kept outside the repository, drives the real plugin classes over a fake client with a virtual clock
(a copy of `src/main` with the six `System.nanoTime` reads redirected). Its results are recorded under the final automated QA below.
The harness is not published, so those results cannot be reproduced directly from this repository.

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

Interfaces that show the player's inventory beside another panel are handled where their widgets were captured: the bank (inventory and worn equipment views),
the deposit box, a shop, Grand Exchange offers, the price checker, death's coffer and the Equipment Stats screen (`InventorySlots.SIDE_INVENTORIES`).
Item sets and the party chest (`ItemsetsSide.ITEMS`, `PartydropSide.ITEMS`) are not supported, and nothing animates in the inventory during a trade.
The looting bag (`Bankside.LOOTINGBAG_ITEMS`, `WildernessLootingbag.ITEMS`), shop stock (`Shopmain.ITEMS`) and trade offers (`Trademain.CONTAINER`) are not the player's inventory and must never be animated.

## Manual checks: interfaces, compatibility and lifecycle

- [ ] Open a shop, the deposit box, a trade, the Grand Exchange and a price checker while an animation runs, then close them: the inventory icons are native, and nothing replays.
- [ ] In each of those interfaces except a trade, which is excluded, note whether items picked up, deposited or sold animate in the side inventory.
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

## Side inventories: what the diagnostic session showed

One session with a diagnostic build (unpublished, never merged) visited each interface once, with a few items held, and changed the inventory once or more at each.
Neither the build nor its raw log is in this repository, so these observations cannot be reproduced directly from it.
Observed, summarised (the raw log is not kept):

| Panel | Group | Slots | Empty slot | Redraw after the container event |
| --- | --- | --- | --- | --- |
| Inventory tab | 149 | 28, child N is slot N | hidden, empty slot item | after the event, announced by script 6011 |
| Bank side | 15 | 28 | shown, empty slot item | 1 frame |
| Shop side | 301 | 28 and one extra child | shown, no item | 1 frame |
| Death's coffer side | 671 | 28 and one extra child | shown, no item | 1 frame (one visit, one change) |
| Price checker side | 238 | 28 and one extra child | shown, no item | 1 frame |
| Equipment Stats side | 85 | 28 and one extra child | shown, no item | 1 frame |
| Deposit box | 192 | 28, own bounds | shown, empty slot item | not measured |
| Bank worn view side (`Bankside.WORNOPS`, 15/4) | 15 | 28, same layout as 15/3 | shown, empty slot item | not measured |
| Grand Exchange offers side | 467 | 28 | hidden, empty slot item | not measured |

The two unmeasured rows were not measured because the diagnostic compared empty slots as "no item" and so never saw them match.
In every case the panel's widgets still showed the old contents when the container event arrived, and child N held inventory slot N (item and quantity).
The inventory tab was hidden whenever a panel was shown. Clicks report the slot in `param0` and the panel's widget in `param1`.
The shop's stock widget matched none of the inventory, as expected. Item sets and party chests were not visited, so they are not supported, and nothing about trading was captured.
No Instant Inventory or similar prediction plugin was loaded in that session.
Per-script redraw lists from that session are not reliable (nested scripts report the same widget) and were not used.

The Item Stats plugin hides the Grand Exchange offers side inventory while it shows its own panel, so that widget can be hidden while the Grand Exchange is open.

Still to check in the live client:

- [ ] Item sets and the party chest (group and component, slots, empties).
- [x] The Equipment Stats screen's worn icons: appearance, removal and replacement animations accepted in the live client.
- [ ] A drag of an item followed by equipping or dropping it within one tick (see below).

## Manual checks: panels that show the inventory and the ghost position

- [ ] In each of the shop, deposit box, Grand Exchange offers, price checker, death's coffer and Equipment Stats screen: pick up, sell/deposit/equip an item and watch the side inventory. Items fade in where they arrive and out where they leave, and every slot ends normal.
- [ ] Do the same with Animate while banking off: the deposit box does not animate; the shop and Grand Exchange still do.
- [ ] Open and close each panel in the middle of an animation: nothing replays, and no icon stays hidden.
- [ ] Open a trade with the inventory showing: nothing animates in the inventory during the trade, and animations return afterwards.
- [ ] Click a shop's stock, a price checker slot and an offer slot: nothing in the stock or the offers animates.
- [ ] Drag an item to another slot and equip it straight away, then repeat with a drop and with a deposit: the leaving ghost is drawn where the item was dragged to, never at the slot it came from, and no second copy shows. Note whether the ghost is ever missing, which is intended when two slots could have held the item.
- [ ] Drag two different items past each other and equip one at once: no ghost appears in the wrong slot.
- [ ] Graceful legs (or any piece that replaces a worn one): drag it to another slot and equip it at once. The worn piece fades in where you dragged to, with no ghost at the old slot or over the new one. Repeat equipping into an empty worn slot: the ghost leaves from the slot the item was dragged to.

## Worn equipment beside the deposit box and in the bank's worn view

Found with a second diagnostic build (the `[IA-DIAG2]` log; unpublished, not merged, so these findings cannot be reproduced directly from this repository):

- The deposit box shows worn items in `BankDepositbox.SLOT0`-`SLOT13` (192/10-20), one layer per slot as in the other equipment interfaces: three children, the item icon is child 1, hidden when the slot is empty. Its inventory is `BankDepositbox.INVENTORY` (192/24). Only the inventory was mapped before, so worn items leaving the panel were never animated.
- The bank's worn equipment view hides `Bankside.ITEMS` (15/3, self-hidden) and shows the inventory in `Bankside.WORNOPS` (15/4): 28 children, empty slots shown with the empty slot item. Its Wear and Deposit clicks report 15/4 in `param1`. Switching views loads and closes no interface. The worn items there are the existing `Bankmain.WORNSLOT*` layers (12/68-78).
- With `Bankside.ITEMS` hidden, the bank was not taken to be open, so Animate while banking was ignored in that view.

Manual checks (live client; each ends with every slot native):

- [x] Deposit box: right-click Bank on one worn item; Deposit worn items; right-click Remove a worn item. Each leaves its worn slot with a fade, and a removed item arrives in the inventory beside it. Nothing is drawn over an unrelated slot.
- [x] Bank worn view: Remove a worn item (it leaves the worn slot and arrives in the adjacent inventory), right-click Deposit an item from that inventory, and Wear one (it leaves the inventory and fades in on the worn slot).
- [x] Both of the above with Animate while banking off: nothing animates in either interface, and the inventory tab animates as normal afterwards.
- [x] Switch between the bank's inventory and worn views in the middle of an animation: every slot ends native.
- [x] Death's coffer and trading exclusion: a trade shows no animation in the inventory, and the death's coffer inventory animates.
- [ ] Item sets and the party chest remain unsupported until their widgets are captured.

## Manual acceptance record (live client, 2026-12-08)

Accepted, with the production build of `main` at the time (the worn-equipment fix, `7fe3090`, onwards):

- Standard inventory animations, including combo consumption and rapid equipment switching.
- Misplaced ghost correction, including drag-swap-then-equip (no misplaced ghost).
- Grand Exchange side inventory, shop purchases and sales, price checker side inventory (the price checker grid itself is intentionally not animated).
- Death's coffer side inventory, and trading exclusion (nothing animates in the inventory during a trade).
- Equipment Stats screen: appearance, removal and replacement.
- Deposit box: inventory, Deposit all, and the worn panel (right-click Bank, Deposit worn items, Remove).
- Bank worn equipment view: Remove into the adjacent inventory, Deposit from it, and Wear from it.

Not supported: item sets and the party chest (widgets not captured).

Accepted on 2026-12-09, after the sprite change (`369509f`):

- The production build of that change, by eye: the extra outline around animated items is gone and the animations look right.
- Measured on a diagnostic build making the same sprite call (GPU plugin on, stretched mode): pixel-identical to the native slot in all 16 slots probed
  (inventory and worn), including one stack shown as `260k`. Yellow and green stack numbers and noted items were not probed.
  That build is unpublished, so the measurement cannot be reproduced directly from this repository.

The defensive fixes and the longer drinking duration came after that session; see the final manual acceptance below.

## Compatibility with other plugins

Tried alongside this plugin in the live client:

| Plugin | Result |
| --- | --- |
| Inventory Tags | works |
| Item Charges | counters kept |
| Bank Recall | works |
| 117 HD | works |
| Instant Inventory | items update before the animation starts; nothing breaks. Not a priority: the two effects conflict by nature |
| Bank Ballet | works, clashes visually. Not a priority |
| Consumable Cooldowns | the cooldown tint is missing during an animation and reappears abruptly at its end |
| Inventory ReTexture | animations incompatible |

Source review of the last two, at the revisions the Plugin Hub pins (Consumable Cooldowns `452d4b4`, Inventory ReTexture `83d4fdf`):

- Both draw with a `WidgetItemOverlay`. RuneLite renders those right after the interface is drawn (`Hooks.drawInterface`, layer `MANUAL`), so they sit below any `ABOVE_WIDGETS` overlay.
- Consumable Cooldowns draws a semi-transparent fill of the item's shape over each item on cooldown, and nothing else. While our overlay draws the item sprite (which is opaque) above the widgets, that fill is underneath it. When the animation ends the native slot is restored and the fill shows again, which is the abrupt change seen. The tint is covered rather than missing, and no widget opacity is shared. Showing it during an animation would mean drawing in that same pass, which gives up drawing above the widgets (a requirement for these overlays, which are `ABOVE_WIDGETS`), or drawing the other plugin's tint ourselves, which would be specific to it. Left as a documented limitation.
- Inventory ReTexture (Hide original sprite is on by default) sets the opacity of a re-textured item's slot to 255 each time it draws and leaves it there, and draws the replacement icon from its overlay. The two plugins use the same opacity value for "native hidden". Our code treats a slot that is already fully hidden as having nothing to animate (`fade.original >= hidden` in `InventoryFadeIn.step`), so appearance, replacement and pulses are skipped there, and it restores only what it wrote. A removal is different: a harness probe with a slot left at opacity 255 draws the ghost of the original item's sprite, not the replacement icon the player sees (the probe is not published, so this cannot be reproduced directly from this repository). Only ReTexture knows which icon is shown, so showing it correctly needs its mapping. Suppressing the ghost for a slot that another plugin has already hidden is a possible small change, but would make those items never animate, and it was not made without a way to confirm it in the client. A new item arriving in a slot before ReTexture has hidden it still animates as the original item, then changes.

## Release preparation pass (2026-12-09)

Superseded by the final automated QA below; the counts here are those of `978a7f8`.

Automated, run on this branch after merging `main` (`src` identical to `main`):

- Clean build (`./gradlew clean build --offline`): 341 tests, none failing.
- Full mutation run: 37 of 37 killed, none survived or failed to apply, sources restored and the working tree clean afterwards.
- Production LOC (physical / meaningful; the counting method is not recorded): 2,433 / 1,747 before this pass, 2,427 / 1,743 after.

Changes in the pass: the unused no-overlay mode of `InventoryFadeIn` was removed (its tests now use a mock overlay that has no sprite, which fades only; the one test of the removed path was deleted), the unused Lombok dependency was dropped, and the default durations became 100 ms (drinking 400 ms). Tests that time animations pin the old 150 ms in their setup (`PluginHarness.pinDurations`), so their assertions are unchanged; `InventoryAnimationsConfigTest` asserts the new defaults.

Audit findings left as they are:

- Per frame, `InventoryScaleInOverlay.render` re-resolves the active inventory for each animated slot, and `update` and the two overlays each resolve it once. It only happens while something is animating, and it is a handful of widget lookups. No baseline was measured, so it is not claimed to matter.
- `onMenuOptionClicked` names `Bankside.ITEMS` and `BankDepositbox.INVENTORY` when clearing eat clicks. A click in the bank's worn view clears them all instead of one slot, which is the conservative result. A change was tried and dropped because no test could tell the two apart.
- The shutdown and logout resets overlap deliberately; the captured `stopping` fade is guarded by a mutant.

Defaults are written into a profile the first time a plugin loads (`ConfigManager.setDefaultConfiguration` with `override` false), and a saved value is never overwritten. A profile that has already run the plugin keeps 150 ms until its settings are reset, and a new profile gets 100 ms.

Previously accepted by hand (see the record above): all interfaces, the ghost correction, combo consumption, rapid equipment switching, and the compatibility results. Not checked by hand since the defaults changed: how the 100 ms and 400 ms defaults look and feel in the live client. Item sets and the party chest remain unsupported.

## Current baseline (2026-12-10)

This covers version 1.0.0, `main` at `769db13`, merged into this branch (`7213931`); `src` is the same git tree (`815f2c2`) on both.

`769db13` changes only the README, adding that animations do not delay actions and removing phrases this repeated. Its `src` is that of `dd0ad1e`, so what follows
applies to it unchanged. The statement rests on the code, whose only write to a slot is its opacity, and on the hand check recorded at the end of this file;
input latency was not measured, and no test was run for this commit.

`dd0ad1e` is a presentation and documentation change on top of `bafc8c0`. The version, animation behaviour, defaults, configuration keys, positions, ranges and overlay priorities are unchanged.

- Three display strings in `InventoryAnimationsConfig`: the equipment easing label is now "Replace easing", as "Replacement easing" was cut off in the panel,
  and the tooltips of Animate while banking and of Equipment's Enabled name the deposit box.
- The README opens with a comparison of the game with and without the plugin, with the twelve-tile showcase in a collapsed section. It adds a Fast switching
  suggested configuration and notes on responsiveness, Barbarian vial smashing, compatibility and unsupported storage screens.
- The settings screenshot was taken again.

Verification:

- Clean test run (`./gradlew clean test --offline`) on `main`'s working tree, with the source later committed as `dd0ad1e`: 410 tests in 21 classes, 0 failures, 0 errors, 0 skipped.
  RuneLite client 1.13.10. No test was added or changed. The suite was not run again on this branch, which has the same `src`.
- The README's 30 settings match the configuration, and its anchors and image paths resolve.
- The comparison animation is rendered by the plugin classes of `bafc8c0`, whose animation code is the same, on a simulated client. It was accepted by eye and is not a live recording.
- A last dose drunk with the vial removed gets the ordinary removal animation, with Drinking on or off: checked in the code and by running the plugin classes on a simulated client.
- Not checked in the live client: that vial smashing case, the unsupported storage screens, dragging during an animation and the compatibility points the README marks as expected.
- Mutation testing, the seeded stability harness and the local Plugin Hub build approximation were not run again.

## Baseline of the pre-submission commit (2026-12-10)

Superseded by the current baseline above. It covers `main` at `bafc8c0`, merged into this branch (`97c7eb7`); `src` is the same git tree (`b30fa5c`) on both.

`bafc8c0` holds the last changes before Plugin Hub submission, made on top of `05cae8a`. The version is unchanged.

- The description in `runelite-plugin.properties` and `@PluginDescriptor` is now "Bring your inventory to life: items fade, gear blends and potions drain."
- `InventorySlots` takes the empty slot item from `gameval.ItemID.BLANKOBJECT` instead of the literal 6512, which is the same value.
- The README says the drinking animation is not a cooldown timer.

Verification, on `main`'s working tree with the changes later committed as `bafc8c0`:

- Clean build (`./gradlew clean build --refresh-dependencies`): 410 tests in 21 classes, 0 failures, 0 errors, 0 skipped. RuneLite client 1.13.10. No test was added or changed.
- Local approximation of the Plugin Hub `standard` build against RuneLite 1.13.10 on Java 11: successful. It used the Gradle distribution, init script and API recorder
  of the `plugin-hub-tooling` v6 bundle, with the standard build template and the Hub's dependency verification. None of the packager's disallowed APIs is used,
  all 22 classes target Java 11, and the descriptor, properties, icon and licence checks pass.
- This is not an official Plugin Hub result. The packager was not run end to end: its repository clone, commit history step, review bot and CI were not exercised.
- Compiled class comparison with the same build of `05cae8a`: 20 of the 22 class files are byte-identical. `InventoryAnimationsPlugin` differs by its description,
  and `InventorySlots` has the same constants and instructions.
- Not checked in the live client. Mutation testing and the seeded stability harness were not run again. The text of all 98 unique mutants still occurs exactly once
  in the source; none was compiled or run.

## Baseline of the refactor (2026-12-10)

Superseded by the current baseline above. It covers `main` at `05cae8a`, merged into this branch (`4d15503`); `src` is the same git tree (`538bab8`) on both.

`05cae8a` is a behaviour-preserving refactor of the release at `80b2091`. The version is unchanged.

- `InventoryFadeIn.update` and `bindPending` loop over the fades themselves and use each fade's own key, which is the key it is stored under.
- `InventoryTracker.diff` fills the list of slots replaced in place directly, without first building a second list and copying it.
- Five comments were corrected, in `InventoryAnimationsPlugin`, `InventoryFadeIn`, `InventoryFadeOutOverlay`, `InventoryScaleInOverlay` and `InventorySlots`.
- Production code went from 2,564 to 2,561 physical lines, and from 1,821 to 1,818 lines excluding blank and comment lines.

Verification:

- Clean build (`./gradlew clean build --offline`) on `main`'s working tree, with the changes later committed as `05cae8a`: 410 tests in 21 classes, 0 failures, 0 errors, 0 skipped.
  RuneLite client 1.13.9. No test was added or changed. The suite was not run again on this branch, which has the same `src`.
- Compiled class comparison with a fresh build of `80b2091`: 20 of the 22 production class files are byte-identical. Those that differ are `InventoryFadeIn` and `InventoryTracker`,
  and with line numbers and constant pool positions set aside, only the instructions of `InventoryFadeIn.update`, `InventoryFadeIn.bindPending` and `InventoryTracker.diff` changed.
- Not checked in the live client. The manual acceptance recorded below was done before the refactor.
- Mutation testing and the seeded stability harness were not run again. The text of all 98 unique mutants still occurs exactly once in the source; none was compiled or run.

## Baseline of the 1.0.0 release commit (2026-12-10)

Superseded by the current baseline above. It covers `main` at `80b2091`, merged into this branch (`c90a375`).

- Clean build (`./gradlew clean build --offline`) on this branch at `f09b5f5`: 410 tests in 21 classes, 0 failures, 0 errors, 0 skipped. RuneLite client 1.13.9.
  A clean build of a copy of the release files with the version set to 1.0.0 gave the same 410 and `inventory-animations-1.0.0.jar`. `src` had not changed since either.
- `b4f64b6`: the trade confirmation screen is excluded as well as the offer screen, and a trade interface loading or closing clears running animations.
  Before this, a trade opened mid-animation could leave an inventory slot hidden. Three tests were added to `SideInventoriesTest` and one was extended to both screens.
- Mutation testing was not run again. X02 was repointed at the rewritten handler and checked only to apply (`--list`: all 98 unique mutants apply).
  Its result in `qa/mutation-results.txt` is for the earlier form. No mutant covers the confirmation screen or the trade clearing.

## Baseline before the trade correction (2026-12-10)

Superseded by the current baseline above. It covers `main` at `aa0e7cd`, merged into this branch (`871db51`); `src` is identical on both.

- Clean build (`./gradlew clean build --offline`) on this branch: 407 tests in 21 classes, 0 failures, 0 errors, 0 skipped. RuneLite client 1.13.9.
- `0890d40`: a drain now spends time on each row in proportion to how much it differs between the two sprites. Four tests were added to `SpriteBlendTest`.
  One assertion in `ExtendedDrinkingTest` was relaxed, from fully drained to alpha below 40 at 1,700 of 1,800 ms, because the level now finishes later.
- `aa0e7cd`: the defaults are 200 ms for fades, scales, pulses, equipment replacement and eating, and 1,800 ms with Linear easing for drinking.
  Ranges, keys, intensities, the other easings and the Drain style are unchanged. Two waits in `AnimationLifecycleTest` went from 1,000 to 2,500 ms, with the same assertions.
- Accepted by eye in the live client: the revised drain at 400 and 1,800 ms, and a potion moved during the animation returning to its native appearance at once.
- Mutation testing was not run again. R05 was updated for the 1,800 ms drinking default and checked only to apply (`--list`). No mutant covers the new row spacing in `SpriteBlend`.
  The seeded stability harness was not run again either.
- First install, on a throwaway RuneLite home at the login screen, with the plugin loaded as a built-in rather than from the Plugin Hub: all 30 defaults were written
  to the new profile and the plugin started without errors. Three values then edited in that profile were still in place after a restart.

## Final automated QA (2026-12-09)

Superseded by the current baseline above; the results here are those of `cd25eb4`.

Run for `main` at `cd25eb4`, merged into this branch (`79d0a2e`); `src` is identical on both. RuneLite client resolved to 1.13.9 (`build.gradle` asks for `latest.release`).

- Regression suite, clean build, unmodified code: 403 tests in 21 classes, 0 failures, 0 errors, 0 skipped.
- Mutation run: **incomplete**. It was stopped on purpose after 46 of the 98 unique mutants (Q01-Q37, X01-X09). All 46 were killed; X10 was interrupted and 51 were not run.
  `qa/mutation-results.txt` holds the output. All 98 had been confirmed to apply and compile.
- What is known about the 52 without a result in that run, from targeted runs earlier in development (not a substitute for the consolidated run):
  - D01-D14, R01-R09 and R12 were killed by failing tests, with compile failures reported separately.
  - X10-X23, X25, X26 and the changes of P01 and P09-P11 were reported killed by runs that did not separate compile failures from test failures, some of them on older code.
  - P02-P08 and P12 have never been run against the tests.

Seeded stability harness against the final production classes (settle time 3.2 s of virtual time).
The harness is not published, so these results cannot be reproduced directly from this repository.

| Settings | Operations | Handler exceptions | Left over after settling |
| --- | --- | --- | --- |
| Within range, durations 50 to 1,800 ms | 5 seeds x 200,000 | 0 | none |
| Out-of-range visibility | 2 seeds x 100,000 | 0 | none |
| Out-of-range scales | 2 seeds x 100,000 | 0 | none |
| Out-of-range durations up to 3,000 ms | 2 seeds x 100,000 | 0 | none |
| Out-of-range durations up to 2,147,483,647 ms | 2 seeds x 100,000 | 0 | animations still running, as they outlast the settle time |

Heap after garbage collection stayed level in the valid-settings run. The harness uses a fake client, so it says nothing about real widgets, rendering or frame rate.

## Final manual acceptance (v1.0.0)

Partly done. A box is ticked only where the whole line has been checked by hand; notes record what has been checked of the others. Each check ends with every icon looking normal.

- [ ] Reset the plugin's settings to defaults. Eating, equipment swaps, fades, scales and stack pulses look right at 200 ms, and drinking at 1,800 ms.
  The defaults were chosen after trying them in the live client. The check on a reset profile with the final commit is still to do.
- [ ] No extra outline during any animation. Stack numbers (yellow, white and, if to hand, green) and a noted item look the same animating as at rest.
- [ ] Drinking duration slider reaches 1,800 ms; the other durations stop at 600 ms.
- [ ] At 1,800 ms, drink with Drain and with Crossfade.
  Drain accepted at 400 and 1,800 ms (2026-12-10). Crossfade at 1,800 ms not recorded.
- [ ] At 1,800 ms: drink again mid-animation, and finish a potion dose by dose.
- [ ] At 1,800 ms, mid-animation: move the potion, deposit it, and open the bank.
  Moving the potion restores its native appearance at once (2026-12-10). Depositing and opening the bank not recorded.
- [ ] At 1,800 ms, mid-animation: switch the plugin off (the item returns at once), then on (nothing replays).
- [ ] Gear switch, deposit all and withdraw, and hop worlds during an animation.
  Rapid gear switching passed (below). Deposit all, withdraw and world hopping not recorded.
- [x] Rapid gear switching at the 600 ms maximum durations (2026-12-10): passed in the live client.
- [x] Both trade screens are excluded (`b4f64b6`, 2026-12-10): trading acceptance passed in the live client, and the confirmation screen is text-only.
  The trade scenarios were reported as a whole, not one by one.

Animation duration and gameplay responsiveness are separate things. The duration is how long the picture takes to catch up: a worn slot blends from the old item
and an arriving item fades in, for as long as the settings say. Responsiveness is whether clicks and swaps take effect as usual: no gameplay interaction delays or
interference were observed (2026-12-10). This was judged by hand; input latency was not measured.
