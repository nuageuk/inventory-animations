# Inventory Animations

<img src="assets/inventory-animations-logo.png" alt="Inventory Animations logo" width="96">

Items in RuneScape snap in and out of existence. Inventory Animations gives your inventory and worn equipment smooth fades, scaling and pulses instead, and shows food and potions being eaten and drunk. It is purely cosmetic, and nothing is sent to the game.

**Animations never delay your actions.** Gear switches, eating, drinking, banking and other inventory interactions remain fully responsive while animations are playing. You do not need to wait for an animation to finish before interacting with an item again.

Only the visual appearance changes. Native click areas, menus and game mechanics remain untouched.

[Installation](#installation)

<img src="assets/demos/comparison.png" alt="The same changes without and with the plugin: a potion draining dose by dose to an empty vial, a helm and weapon blending into their replacements, and logs fading as they are dropped and picked up" width="688">

<sub>The demonstrations on this page are rendered by the plugin's own animation code using the game's item sprites. They are not in-game recordings.</sub>

<details>
<summary>All twelve animations</summary>

<img src="assets/demos/gameplay-showcase.png" alt="Twelve animations playing together: picking up, dropping, stacks growing and shrinking, eating, drinking with Drain and Crossfade, equipping, swapping, removing and banking" width="820">

</details>

## Features

- **Items appearing and leaving** fade and scale, with either effect on its own if you prefer.
- **Stacks** swell briefly when they gain items and shrink briefly when they lose them.
- **Worn equipment** animates too, and a replaced item blends into the new one.
- **Food** that leaves something behind, such as a pie, blends into what remains.
- **Potions** drain into the next dose, or crossfade.
- **Banking** animates the inventory beside the bank and your worn items.
- **Everything is adjustable:** each effect can be switched off, retimed and tuned.

Items that only move or swap slots are not treated as new.

### Gear switches

The slots that change in a switch animate in both your inventory and your equipment.

<img src="assets/demos/gear-switch.png" alt="A switch from melee to ranged gear and back on the Equipment Stats screen, with worn items blending into their replacements" width="580">

<details>
<summary>Worn Equipment tab and bank equipment view</summary>

| Worn Equipment tab | Bank worn equipment |
| :---: | :---: |
| <img src="assets/demos/equipment-worn-tab.png" alt="A helm and a weapon being equipped and removed in the Worn Equipment tab" width="300"> | <img src="assets/demos/equipment-bank.png" alt="A helm being worn from the bank, then all worn items being deposited" width="300"> |

</details>

> [!CAUTION]
> **Player-to-player trading is intentionally excluded from all animations.**
>
> Both the trade offer and confirmation screens remain completely untouched. Inventory animations are disabled throughout trading, preserving native item appearance, quantities and interactions.
>
> Normal animations resume once the trade has closed.

## Customisation

<img src="assets/demos/customisation-showcase.png" alt="Sixteen tiles comparing fade only, scale only, both together, stack pulses, Drain and Crossfade at 400 and 1,800 ms, and the four easing curves" width="820">

<sub>Fades, scales, pulses and easing are shown at 600 ms, longer than the 200 ms default, so the differences are easy to see.</sub>

- **Fade, scale or both:** switch off **Scale in** to fade only, or **Fade in** to scale only. **Scale out** and **Fade out** work the same way for items leaving.
- **Strength:** set how faint or small items start or end, and how far stacks swell or shrink.
- **Speed:** 50 to 600 ms, set separately for each effect, and up to 1,800 ms for drinking.
- **Drinking style:** **Drain** or **Crossfade**.

### Easing

Easing changes the pace of an animation without changing its length.

| Easing | How it moves |
| --- | --- |
| Linear | At a steady pace from start to finish |
| Ease-in cubic | Starts gently and finishes quickly |
| Ease-out cubic | Starts quickly and settles gently |
| Ease-in-out cubic | Gentle at both ends and quicker in the middle |

The **Easing** setting at the top of the panel covers fades, scales and pulses. Equipment replacement, eating and drinking each have their own.

### Suggested configurations

These are starting points to set up by hand; the plugin has no built-in presets. Anything not mentioned stays at its default, and **Off** means untick **Enabled** in that section.

- **Balanced (default):** press **Reset** at the bottom of the panel. Effects last 200 ms with Ease-in-out cubic, and potions drain over 1,800 ms with Linear easing.
- **Snappy:** set every duration to 100 ms, and drinking to 400 ms. Set all four easing settings to Ease-out cubic.
- **Smooth:** set fade, scale, equipment and eating durations to 400 ms, and both stack pulses to 300 ms.
- **Minimal:** turn **Scale in**, **Scale out** and both stack pulses off. Set drinking to **Crossfade** at 400 ms.
- **Potions only:** turn **Fade in**, **Fade out**, **Scale in**, **Scale out**, both stack pulses, **Equipment** and **Eating** off. Leave **Drinking** as it is.
- **Fast switching:** for recognising new items sooner.
  - **Fade in:** **Duration** 100 ms and **Starting visibility** 75%.
  - **Scale in:** **Duration** 100 ms and **Starting scale** 90%.
  - **Easing** (top of the panel): Ease-out cubic.
  - **Equipment** and **Drinking:** Off.

In **Fast switching**, turning **Equipment** off also stops worn items animating when they are equipped, removed or stacked, as replacements have no switch of their own. If you still want worn equipment to animate, leave **Equipment** on and set **Replacement duration** to 50 ms instead. With **Drinking** off, a new potion dose still fades and scales in, using the settings above. To see new items sooner still, raise the starting visibility and scale further, or turn **Fade in** and **Scale in** off. For completely immediate feedback, also turn off **Fade out** and **Scale out** (the copies of items that have left), both stack pulses and **Eating**.

### Responsiveness

A slot may already hold something new, or be empty, while its animation is still playing, and your clicks act on what is really there. Settings that show items faster help you recognise them sooner.

Fade and scale have separate durations and run independently. An animation that uses both ends when the longer one finishes.

## Eating and drinking

Food eaten whole leaves like any other item. Food that leaves something behind blends into it. A potion changes into its next dose, and the last dose into the empty container, without changing size or position.

With Barbarian vial smashing enabled, the final dose removes the vial from your inventory, triggering the normal item removal animation instead.

| Drain (default) | Crossfade |
| :---: | :---: |
| <img src="assets/demos/potion-drain.png" alt="A four-dose potion draining down to an empty vial" width="300"> | <img src="assets/demos/potion-crossfade.png" alt="The same potion crossfading from each dose to the next" width="300"> |

- **Drain** lowers the liquid from the top down. Where a sprite changes too much for that to work, it crossfades instead.
- **Crossfade** blends the whole sprite at once.

By default a drink takes 1,800 ms, about the length of the usual three-tick delay between potions. The level does not fall at an even speed, even with Linear easing: the drain spends longer on the parts of the sprite that change most. It is not a cooldown timer: it begins when your inventory updates, runs for the time you set and does not follow game ticks.

An item counts as eaten or drunk when you click **Eat** or **Drink** on it and that slot then changes. Other changes, such as dropping, banking or decanting, use the ordinary animations. So do partly eaten food and potion doses while **Eating** or **Drinking** is switched off.

## Supported interfaces

Only your own inventory and worn equipment are animated.

| | Where |
| --- | --- |
| **Inventory** | The inventory tab, and your inventory beside the bank, a deposit box, a shop, Grand Exchange offers, the price checker, death's coffer and Equipment Stats |
| **Worn equipment** | The Worn Equipment tab, Equipment Stats, the bank's worn equipment view and the deposit box |

The bank's item grid, shop stock, Grand Exchange offers and other containers are never animated. Other storage screens, such as group storage, the seed vault, item sets and party chests, are not supported: the inventory they show beside them is not animated either.

**Animate while banking** controls the bank, its worn equipment view and the deposit box. It does not affect the other screens.

## Settings

<details>
<summary>Screenshot of the settings panel with the default values</summary>

<img src="assets/screenshots/settings.png" alt="The Inventory Animations settings panel with every section open" width="242">

</details>

<details>
<summary>Every setting, with its default and range</summary>

### General (top of the panel)

| Setting | Default | Description |
| --- | --- | --- |
| Animate while banking | On | Also animate the inventory and equipment while the bank or a deposit box is open |
| Easing | Ease-in-out cubic | The easing of fades, scales and pulses: any of the four listed under [Easing](#easing) |

### Fade in

| Setting | Default | Description |
| --- | --- | --- |
| Enabled | On | Fade items in when they appear |
| Duration | 200 ms (50 to 600) | How long the fade-in lasts |
| Starting visibility | 0% (0 to 100) | How visible the item is when the fade-in begins |

### Fade out

| Setting | Default | Description |
| --- | --- | --- |
| Enabled | On | Fade items out when they leave |
| Duration | 200 ms (50 to 600) | How long the fade-out lasts |
| Starting visibility | 100% (0 to 100) | How visible the item is when the fade-out begins |

### Scale in

| Setting | Default | Description |
| --- | --- | --- |
| Enabled | On | Grow items to full size as they appear |
| Duration | 200 ms (50 to 600) | How long the scale-in lasts |
| Starting scale | 65% (10 to 100) | The size the item starts at |

### Scale out

| Setting | Default | Description |
| --- | --- | --- |
| Enabled | On | Shrink items as they leave |
| Duration | 200 ms (50 to 600) | How long the scale-out lasts |
| Ending scale | 65% (10 to 100) | The size the item shrinks to |

### Stack increase pulse

| Setting | Default | Description |
| --- | --- | --- |
| Enabled | On | Briefly grow a stack when its quantity increases |
| Duration | 200 ms (50 to 600) | How long the pulse lasts |
| Peak scale | 115% (100 to 120) | The largest size reached |

### Stack decrease pulse

| Setting | Default | Description |
| --- | --- | --- |
| Enabled | On | Briefly shrink a stack when its quantity decreases |
| Duration | 200 ms (50 to 600) | How long the pulse lasts |
| Lowest scale | 85% (50 to 100) | The smallest size reached |

### Equipment

| Setting | Default | Description |
| --- | --- | --- |
| Enabled | On | Animate worn items at all: appearing, leaving, changing and stacking |
| Replacement duration | 200 ms (50 to 600) | How long a worn item takes to change into its replacement, including a change of charge |
| Replace easing | Ease-in-out cubic | The easing of a replacement |

### Eating

| Setting | Default | Description |
| --- | --- | --- |
| Enabled | On | Blend partly eaten food into what remains |
| Duration | 200 ms (50 to 600) | How long the blend lasts |
| Easing | Ease-in-out cubic | The easing of the blend |

### Drinking

| Setting | Default | Description |
| --- | --- | --- |
| Enabled | On | Animate a drunk potion changing into its next dose or empty container |
| Style | Drain | **Drain** or **Crossfade** |
| Duration | 1,800 ms (50 to 1,800) | How long the change lasts |
| Easing | Linear | The easing of the change |

</details>

Worn items that are equipped or removed use the fade and scale sections, like inventory items, and worn stacks use the pulse sections.

## Compatibility and limitations

Scaling, pulses, replacements, eating, drinking and items leaving are drawn above the interface, so while one plays it can cover what other plugins draw on that slot. A fade-in with **Scale in** off instead fades the game's own item.

Dragging an item ends an effect drawn above the interface and shows the game's own item; a fade on the game's item carries on while you drag. The game's item is also shown if an effect cannot be drawn.

Results below were seen in game. Points marked *expected* follow from the order in which RuneLite draws and have not been checked on screen.

| Tried alongside | Result |
| --- | --- |
| Inventory Tags | Works. *Expected:* while an animation plays, tags may be covered by the animated sprite, or show before the item has finished appearing |
| Item Charges | Works, and counters are kept. *Expected:* a counter may be covered while an animation plays |
| Bank Recall, 117 HD | Work |
| Consumable Cooldowns | Visual only: the cooldown tint is hidden during an animation and returns when it ends |
| Bank Ballet | Visual only: the two animations can clash |
| Instant Inventory | Visual only: items update before the animation starts |
| Inventory ReTexture | Incompatible: retextured items may not animate, or may animate as the original item |

If you rely on seeing cooldowns, turn **Drinking** off. A new dose then only fades and scales in, which covers the tint for 200 ms by default instead of 1,800 ms. *Expected:* to keep the tint visible throughout, turn **Scale in** and **Eating** off as well, so that new items only fade, as the game's own item.

Known limitations:

- The first bank withdrawal after opening the bank occasionally appears without its animation. The item is unaffected.
- Only items with an **Eat** or **Drink** menu option get the eating and drinking effects.

## Installation

In RuneLite, open the Plugin Hub, search for **Inventory Animations** and install it.

## License

BSD 2-Clause. See [LICENSE](LICENSE).
