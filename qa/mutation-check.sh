#!/usr/bin/env bash
# Breaks each production safeguard in turn and checks that the test suite notices.
set -u
cd "$(dirname "$0")/.."
M=src/main/java/com/inventoryanimations

if ! git diff --quiet -- src/main; then
	echo "src/main has uncommitted changes; commit or stash them first" >&2
	exit 1
fi

mutate() {
	local name="$1" file="$2" from="$3" to="$4"
	python - "$file" "$from" "$to" <<'PY' || { echo "$name => mutation did not apply"; return; }
import sys
path, old, new = sys.argv[1:4]
text = open(path, encoding='utf8').read()
if text.count(old) != 1:
    sys.exit(1)
open(path, 'w', encoding='utf8').write(text.replace(old, new))
PY
	if ./gradlew.bat test --offline -q >/dev/null 2>&1; then
		echo "$name => SURVIVED"
	else
		echo "$name => killed"
	fi
	git checkout -q -- src/main
}

# Multi-line sources are written with $'...' so that tabs and newlines match the files exactly
mutate "no overlay stall recovery" $M/InventoryFadeIn.java 	"return isDragged(slot) || scaleIn.isStalled(fade.key, now);" "return isDragged(slot);"
mutate "stall judged by time alone, so a low frame rate is cut short" $M/InventoryScaleInOverlay.java 	"entry.shownSinceDrawn >= STALL_FRAMES && " ""
mutate "no drag fallback" $M/InventoryFadeIn.java 	"return isDragged(slot) || scaleIn" "return false || scaleIn"
mutate "restores over another writer's opacity" $M/InventoryFadeIn.java 	"if (fade.applied != UNSET && fade.widget.getOpacity() == fade.applied)" "if (fade.applied != UNSET)"
mutate "slots that move between interfaces are not restored" $M/InventoryFadeIn.java 	"else if (fade.widget != null && fade.widget.getParentId() != slot.getParentId())" "else if (false)"
mutate "equipment not restored when its interface hides" $M/InventoryFadeIn.java 	$'if (isEquipment(fade))
				{
					restore(fade);' $'if (false)
				{
					restore(fade);'
mutate "a finished animation leaves its slot hidden" $M/InventoryFadeIn.java 	$'			restore(fade);
			return true;' $'			return true;'
mutate "a new item does not cancel the animation on its slot" $M/InventoryAnimationsPlugin.java 	$'			fadeOut.cancel(key);
			fadeIn.cancel(key);' $'			fadeOut.cancel(key);'
mutate "other actions on the slot do not cancel an eat click" $M/InventoryAnimationsPlugin.java 	$'			else
			{
				consumptions.remove(event.getParam0());
			}' $'			else
			{
			}'
mutate "eat click never expires" $M/InventoryAnimationsPlugin.java 	"CONSUMPTION_TICKS = 2" "CONSUMPTION_TICKS = 2000"
mutate "shutdown keeps animations" $M/InventoryAnimationsPlugin.java 	$'			stopping.restoreAll();
' ""
mutate "shutdown restores whatever is running by then, not what it stopped" $M/InventoryAnimationsPlugin.java 	"stopping.restoreAll();" "fadeIn.restoreAll();"
mutate "ghost drawn over a hidden inventory tab" $M/InventoryFadeOutOverlay.java 	"|| entry.getKey() < InventorySlots.EQUIPMENT_KEY && !inventoryShown" ""
mutate "blend ignores the transition's easing" $M/InventoryFadeIn.java 	"fade.blend.at(fade.easing.apply(elapsed / (float) fade.fadeDuration))" "fade.blend.at(elapsed / (float) fade.fadeDuration)"
mutate "blend uses straight rather than premultiplied alpha" $M/SpriteBlend.java 	"return Math.min(255, Math.round(weighted / alpha));" 	"return Math.min(255, Math.round((from >> shift & 0xFF) + ((to >> shift & 0xFF) - (from >> shift & 0xFF)) * t));"
mutate "drain applies however much of the sprite changes" $M/SpriteBlend.java 	"changed <= visible / 2" "changed <= visible"
mutate "drain never applies" $M/SpriteBlend.java 	"drainable && changed > 0" "false && changed > 0"
mutate "drain does not follow the drinking style" $M/InventoryFadeIn.java 	"kind == Kind.DRINKING && config.drinkingStyle() == DrinkingStyle.DRAIN" "kind == Kind.DRINKING"
mutate "a consumed slot is not told apart from a move" $M/InventoryAnimationsPlugin.java 	"tracker.update(items, pendingConsumptions())" "tracker.update(items)"
mutate "a consumed slot is claimed even when its old item moved elsewhere" $M/InventoryTracker.java 	"if (other == from || newIds[other] != ids[from] || newQuantities[other] != quantities[from])" "if (true)"
mutate "an expired eat click still claims its slot" $M/InventoryAnimationsPlugin.java 	"if (client.getTickCount() - consumption.tick <= CONSUMPTION_TICKS)
			{
				pending.put" "if (true)
			{
				pending.put"
mutate "two replaced slots that swap their items are treated as replacements" $M/InventoryTracker.java 	"if (!replacedInPlace.contains(other) || other == slot)" "if (!replacedInPlace.contains(other))"
mutate "a removed item's ghost is not moved to where it was seen" $M/InventoryAnimationsPlugin.java 	"final int seenAt = equipment ? slot : seenAt(slot, changes.removed.get(slot), items, changes);" "final int seenAt = slot;"
mutate "a ghost is drawn even when several slots could have held the item, or one has been replaced" $M/InventoryAnimationsPlugin.java 	"			if (items[other].getId() != -1 || found != -1)
			{
				return -1;" "			if (items[other].getId() != -1 || found != -1)
			{
				return slot;"
mutate "trading does not stop the inventory being resolved" $M/InventorySlots.java 	"return isShown(client, TRADING) ? null : client.getWidget(activeId(client));" "return client.getWidget(activeId(client));"
mutate "trading does not stop a slot being active" $M/InventorySlots.java 	"return !isShown(client, TRADING) && slot.getParentId() == activeId(client);" "return slot.getParentId() == activeId(client);"
mutate "the deposit box is not banking" $M/InventorySlots.java 	"InterfaceID.Bankside.WORNOPS, InterfaceID.BankDepositbox.INVENTORY);" "InterfaceID.Bankside.WORNOPS);"
mutate "the bank worn view is not banking" $M/InventorySlots.java 	"InterfaceID.Bankside.ITEMS, InterfaceID.Bankside.WORNOPS, InterfaceID.BankDepositbox.INVENTORY);" "InterfaceID.Bankside.ITEMS, InterfaceID.BankDepositbox.INVENTORY);"
mutate "the bank worn view's inventory is not resolved" $M/InventorySlots.java 	"InterfaceID.Bankside.WORNOPS, InterfaceID.EquipmentSide.ITEMS," "InterfaceID.EquipmentSide.ITEMS,"
mutate "the deposit box worn slots are not resolved" $M/InventorySlots.java 	"InterfaceID.Bankmain.WORNSLOT3, InterfaceID.BankDepositbox.SLOT3}" "InterfaceID.Bankmain.WORNSLOT3}"
mutate "the deposit box worn body slot is not resolved" $M/InventorySlots.java 	"InterfaceID.Bankmain.WORNSLOT4, InterfaceID.BankDepositbox.SLOT4}" "InterfaceID.Bankmain.WORNSLOT4}"
mutate "opening a panel does not clear the animations under way" $M/InventorySlots.java 	"if (WidgetUtil.componentToInterface(id) == groupId)" "if (false)"
mutate "the shop's inventory is not resolved" $M/InventorySlots.java 	"InterfaceID.Shopside.ITEMS, " ""
mutate "the empty slot item is not taken as empty" $M/InventorySlots.java 	"itemId == EMPTY_SLOT_ITEM" "false"
mutate "the click that moved an item is not used to place its ghost" $M/InventoryAnimationsPlugin.java 	"if (clickedItem == removed.getId() && clickedSlot != slot" "if (false && clickedItem == removed.getId() && clickedSlot != slot"
mutate "a ghost is drawn over the item that replaced it where it was moved to" $M/InventoryAnimationsPlugin.java 	"return items[clickedSlot].getId() == -1 ? clickedSlot : -1;" "return clickedSlot;"
mutate "a ghost is relocated over an item that has arrived" $M/InventoryAnimationsPlugin.java 	"if (items[other].getId() != -1 || found != -1)" "if (found != -1)"
