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
