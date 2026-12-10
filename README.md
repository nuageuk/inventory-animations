# Inventory Animations

<!--
CAPTURE (logo): assets/inventory-animations-logo.png - the plugin icon, shown here at width 96, as in Bank Recall.
Uncomment once the file exists:
<img src="assets/inventory-animations-logo.png" alt="Inventory Animations logo" width="96">
-->

Items in RuneScape snap in and out of existence. Inventory Animations gives your inventory and worn equipment smooth fades, scaling and pulses instead, and shows food and potions being eaten and drunk. It is purely cosmetic: it never changes your inventory, clicks, menus or inputs, and nothing is sent to the game.

<!--
CAPTURE (hero): assets/demos/hero.gif - a short mixed clip: withdraw, equip, eat, drink. Uncomment once captured:
![Inventory Animations in action](assets/demos/hero.gif)
-->

## Inventory

Items fade and scale in when they appear and fade and shrink out when they leave. Items that move or swap slots are not treated as appearing or leaving.

The same animations play wherever the game shows your own inventory: in the inventory tab and in the panel beside the bank, a deposit box, a shop, the Grand Exchange offer screen and price checker, the death's coffer and the Equipment Stats screen. Nothing else is animated: not a shop's stock, offers, the bank's contents, trades or other containers.

<!--
CAPTURE (inventory fade-in): assets/demos/inventory-fade-in.gif - picking up or withdrawing items with the default settings.
CAPTURE (inventory fade-out): assets/demos/inventory-fade-out.gif - dropping items with the default settings.
| Items appearing | Items leaving |
| :---: | :---: |
| <img src="assets/demos/inventory-fade-in.gif" alt="Items fading and scaling in" width="300"> | <img src="assets/demos/inventory-fade-out.gif" alt="Items fading and shrinking out" width="300"> |
-->

### Stack pulses

A stack briefly grows when its quantity increases and shrinks when it decreases.

<!--
CAPTURE (quantity pulses): assets/demos/stack-pulses.gif - a stack of runes or coins gaining and then losing quantity.
![A stack pulsing as its quantity changes](assets/demos/stack-pulses.gif)
-->

## Banking

The inventory beside the bank or in a deposit box animates as you deposit and withdraw. The bank's own item grid is never animated. Turn this off with **Animate while banking**.

<!--
CAPTURE (banking): assets/demos/bank-side-animations.gif - withdrawing and depositing with the bank open.
![The inventory beside the bank animating](assets/demos/bank-side-animations.gif)
-->

## Equipment

Worn items fade and scale in when you equip them and fade and shrink out when you remove them. When one worn item replaces another, the old item blends smoothly into the new one instead. Stacks such as ammunition pulse as they change. Equipping from the inventory animates the inventory slot and the worn slot separately.

<!--
CAPTURE (worn equipment): assets/demos/equipment-worn-tab.gif - equipping and removing items in the Worn Equipment tab.
CAPTURE (bank equipment): assets/demos/equipment-bank.gif - Deposit worn items with the bank's worn equipment showing.
| Worn Equipment tab | Bank worn equipment |
| :---: | :---: |
| <img src="assets/demos/equipment-worn-tab.gif" alt="Equipping and removing items in the Worn Equipment tab" width="300"> | <img src="assets/demos/equipment-bank.gif" alt="Depositing worn items" width="300"> |
-->

### Replacements

A worn item that is replaced by another, or that changes, such as an amulet losing a charge, blends into its new version rather than appearing to be equipped again. Animations are drawn wherever the game shows your worn items: the Worn Equipment tab, the Equipment Stats screen, the bank's worn equipment view and the deposit box.

<!--
CAPTURE (equipment replacement): assets/demos/equipment-replacement.gif - swapping one weapon for another and an amulet of glory changing charge, in the Worn Equipment tab.
![A worn weapon blending into its replacement](assets/demos/equipment-replacement.gif)
-->

## Eating and drinking

### Eating

Food that is eaten whole fades and shrinks out like any other item. Food that leaves something behind, such as a pie, blends smoothly into what remains.

<!--
CAPTURE (food): assets/demos/eating-partial.gif - eating a pie through both halves.
![A pie being eaten in two halves](assets/demos/eating-partial.gif)
-->

### Drinking

A drunk potion drains smoothly into its next dose, with the liquid lowering from the top down, and the last dose changes into the empty container. The sprites stay at their normal size and position throughout.

<!--
CAPTURE (potion drain): assets/demos/drinking-potion-doses.gif - a four-dose potion drunk down to the vial with the Drain style.
![A potion draining from one dose to the next](assets/demos/drinking-potion-doses.gif)
-->

If a potion changes too much for a drain to make sense, or you prefer it, the **Crossfade** style blends the two sprites instead.

<!--
CAPTURE (potion crossfade): assets/demos/drinking-potion-crossfade.gif - the same potion drunk with Drinking > Style set to Crossfade.
![A potion crossfading from one dose to the next](assets/demos/drinking-potion-crossfade.gif)
-->

### How eating and drinking are detected

An item counts as eaten or drunk when you click **Eat** or **Drink** on it and that same slot then changes from that item. Dropping, banking, trading, equipping, decanting, combining and cooking use the ordinary animations instead, as does a click the game refuses or that you follow with another action on that item. Item names and food lists are not used.

## Settings

<!--
CAPTURE (settings): assets/screenshots/settings.png - the plugin's settings panel in RuneLite, with the sections collapsed.
<img src="assets/screenshots/settings.png" alt="The Inventory Animations settings panel" width="238">
-->

| Setting | Default | Description |
| --- | --- | --- |
| Animate while banking | On | Also animates the inventory and equipment while the bank or a deposit box is open |
| Easing | Ease in-out cubic | The easing curve shared by the fade, scale and pulse effects |

Each effect has its own section with an on/off switch, a duration (50 to 600 ms, 200 ms by default) and an intensity:

| Section | Intensity | Default |
| --- | --- | --- |
| Fade in | Starting visibility | 0% |
| Fade out | Starting visibility | 100% |
| Scale in | Starting size | 65% |
| Scale out | Ending size | 65% |
| Stack increase pulse | Peak size | 115% |
| Stack decrease pulse | Lowest size | 85% |

**Equipment**, **Eating** and **Drinking** have their own sections, each with an on/off switch, a duration and an easing curve. Equipment and Eating last 50 to 600 ms, 200 ms by default, with Ease in-out cubic easing. Drinking lasts 50 to 1,800 ms, 1,800 ms by default, with Linear easing:

| Section | Controls |
| --- | --- |
| Equipment | Whether worn items animate at all, and how a worn item blends into the one that replaces it or into its changed version |
| Eating | Transitions between the stages of partly eaten food, such as a pie |
| Drinking | Transitions between potion doses, including the last dose into its empty container. The style can be **Drain** (the default) or **Crossfade** |

Food that is eaten whole uses the **Fade out** and **Scale out** sections like any other item that leaves.

The drinking animation is only visual: it does not follow game ticks or show when you can drink again.

## Compatibility

The effects are drawn by RuneLite's normal overlay system. The plugin never changes an item, only how it is drawn, and it returns to the game's own item display if an effect cannot be drawn or the item is being dragged.

- Effects are drawn above the interface, so while an item animates it covers what other plugins draw on it. Consumable Cooldowns' tint, for example, reappears when the animation ends.
- Plugins that hide or replace item sprites, such as Inventory ReTexture, are not supported: the items they change may not animate, or may animate as the original item.
- Plugins that animate or change the inventory themselves, such as Bank Ballet and Instant Inventory, work alongside these effects but the two may look odd together. Turn off whichever you prefer.

## Known limitations

- The first bank withdrawal after opening the bank occasionally appears without its animation. The item is unaffected.
- Only items with the **Eat** or **Drink** menu option get the eating and drinking effects.
- Screens that show your inventory but are not listed under Inventory, such as item sets and party chests, are not animated yet, and nothing is animated while trading.

## Installation

In RuneLite, open the Plugin Hub, search for **Inventory Animations** and install it.

## License

BSD 2-Clause. See [LICENSE](LICENSE).
