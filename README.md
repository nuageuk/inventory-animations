# Inventory Animations

A RuneLite plugin that adds smooth animations to your inventory and equipment. It is purely cosmetic: it never changes your inventory, clicks, menus, inputs or anything sent to the game. Each effect can be switched off.

## Features

- **Items appearing** fade and scale in.
- **Items leaving** fade and shrink out.
- **Stack changes** pulse when a quantity grows or shrinks.
- **Equipment** is animated in the same way when worn, removed or replaced, including ammunition quantities.
- **Eating** shows the food with bites taken out of it as it fades. Food that leaves something behind, such as a pie, fades into what remains.
- **Drinking** fades a potion into its next dose, or into the empty container.

Equipment, eating and drinking animations are new and have so far only been tested with automated tests, not in the game.

All timings, easing, intensities and each effect's on/off switch are in the plugin settings. Defaults are 150 ms with cubic ease-in-out.

## Where it works

| Interface | Inventory | Equipment |
| --- | --- | --- |
| Inventory and Worn Equipment tabs | Yes | Implemented, awaiting in-game testing |
| Bank (inventory beside the bank, and the bank's worn equipment) | Yes | Implemented, awaiting in-game testing |
| Equipment Stats screen | Not applicable | Implemented, layout unverified |

The bank's own item grid is never animated. Animations beside the bank can be turned off with *Animate while banking*.

## Settings

| Setting | Effect |
| --- | --- |
| Animate while banking | Also animates the inventory and equipment while the bank is open. |
| Animate equipment | Animates items being worn and removed. |
| Animate eating | Bitten-food effect and partly eaten food transitions. |
| Animate drinking | Dose-to-dose and empty-container transitions. |
| Fade in / Fade out / Scale in / Scale out | Enable, duration and intensity of each effect. |
| Stack increase / decrease pulse | Enable, duration and size of the quantity pulses. |
| Easing | Easing curve shared by every effect. |

Eating and drinking reuse the *Fade out* duration and visibility.

## How eating and drinking are detected

An animation is only treated as eating or drinking when you click *Eat* or *Drink* on an inventory slot and that same slot then changes from that same item within a few game ticks. Dropping, banking, trading, equipping, decanting, combining and cooking involve no such click, so they use the ordinary animations. A click the game refuses changes nothing and animates nothing. No item names or lists of foods and potions are used.

## How it works

Native item sprites are never replaced or moved. Fades adjust a slot's opacity, and scaling and leaving effects are drawn by overlays above the interface. If an overlay is not drawn, or the slot is dragged, the native item is shown again immediately. Opening an interface or switching between interfaces never animates items that are already there.

## Compatibility

Compatibility with other plugins has not been tested in the game. Inventory ReTexture also sets slot opacity; the effects stand down for a slot it has hidden, so retextured items are not animated. Plugins that draw over or restyle inventory slots may layer differently with the effects while they run. The effects are drawn by RuneLite's normal overlay system and should work with the GPU and 117 HD plugins, but this is untested.

## Known limitations

- The first bank withdrawal after opening the bank occasionally appears without its animation. The item is unaffected.
- The Equipment Stats screen layout has not been verified in the game, so its slots may not animate.
- Eating and drinking animations depend on the *Eat* and *Drink* menu options, so other consumables, such as items using different options, use the ordinary animations.
- The bitten-food effect is a simple mask, not an image of the real food being bitten.

## Building

```
./gradlew test
```

## Licence

BSD 2-Clause. See [LICENSE](LICENSE).
