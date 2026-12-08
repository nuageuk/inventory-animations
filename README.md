# Inventory Animations

Smooth animations for your inventory and equipment. The plugin is purely cosmetic: it never changes your inventory, clicks, menus or inputs, and nothing is sent to the game. Every effect can be switched off.

## Features

- **Items appearing** fade and scale in.
- **Items leaving** fade and shrink out.
- **Stack changes** pulse when a quantity grows or shrinks.
- **Equipment** is animated in the same way when you wear, remove or replace an item, including ammunition quantities.
- **Eating** shows food with bites taken out of it as it fades. Food that leaves something behind, such as a pie, fades into what remains.
- **Drinking** fades a potion into its next dose, or into the empty container.

Animations work in the inventory, the Worn Equipment tab, the Equipment Stats screen, and the inventory and worn equipment beside the bank. The bank's own item grid is never animated.

## Configuration

| Setting | Effect |
| --- | --- |
| Animate while banking | Also animates the inventory and equipment while the bank is open. |
| Animate equipment | Animates items being worn and removed. |
| Animate eating | Bitten-food effect and partly eaten food transitions. |
| Animate drinking | Dose-to-dose and empty-container transitions. |
| Fade in / Fade out | Enable, duration and starting visibility. |
| Scale in / Scale out | Enable, duration and starting or ending size. |
| Stack increase / decrease pulse | Enable, duration and size of the quantity pulses. |
| Easing | The easing curve shared by every effect. |

Defaults are 150 ms with ease-in-out cubic easing. Eating and drinking use the *Fade out* duration and visibility.

## How eating and drinking are detected

An item counts as eaten or drunk when you click *Eat* or *Drink* on it and that same slot then changes from that item. Dropping, banking, trading, equipping, decanting, combining and cooking use the ordinary animations instead, as does a click the game refuses. Item names and food lists are not used.

## Compatibility

The effects are drawn by RuneLite's overlay system, and the plugin always returns to the game's own item display if an effect cannot be drawn or an item is being dragged. Plugins that restyle or hide inventory slots, such as Inventory ReTexture, may prevent those slots from animating.

## Known limitations

- The first bank withdrawal after opening the bank occasionally appears without its animation. The item is unaffected.
- Only items with the *Eat* or *Drink* menu option get the eating and drinking effects.
- The bitten-food effect is a simple mask, not a picture of the real food being bitten.

## Building

```
./gradlew test
```

## Licence

BSD 2-Clause. See [LICENSE](LICENSE).
