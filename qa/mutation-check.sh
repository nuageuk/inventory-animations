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

mutate "no overlay stall recovery" $M/InventoryFadeIn.java \
	"return isDragged(slot) || scaleIn.isStalled(fade.key, now);" "return isDragged(slot);"
mutate "no drag fallback" $M/InventoryFadeIn.java \
	"return isDragged(slot) || scaleIn" "return false || scaleIn"
mutate "equipment not restored when its interface hides" $M/InventoryFadeIn.java \
	"if (isEquipment(fade))
				{
					restore(fade);
				}
				else if" "if (false)
				{
					restore(fade);
				}
				else if"
mutate "other actions on the slot do not cancel an eat click" $M/InventoryAnimationsPlugin.java \
	"			else
			{
				consumptions.remove(event.getParam0());
			}" "			else
			{
			}"
mutate "eat click never expires" $M/InventoryAnimationsPlugin.java \
	"CONSUMPTION_TICKS = 2" "CONSUMPTION_TICKS = 2000"
mutate "crossfade ghost ignores its successor" $M/InventoryFadeOutOverlay.java \
	"return ghost.successor == EMPTY ? InventorySlots.isEmpty(slot) : slot.getItemId() == ghost.successor && !slot.isHidden();" \
	"return InventorySlots.isEmpty(slot);"
mutate "shutdown keeps animations" $M/InventoryAnimationsPlugin.java \
	"			equipmentTracker.reset();
			consumptions.clear();
			clearAnimations();
		});" "			equipmentTracker.reset();
			consumptions.clear();
		});"
mutate "item families are not recognised" $M/InventoryAnimationsPlugin.java \
	"ItemVariationMapping.map(before.getId()) == ItemVariationMapping.map(items[slot].getId())" "false"
mutate "ghost drawn over a hidden inventory tab" $M/InventoryFadeOutOverlay.java \
	"|| entry.getKey() < InventorySlots.EQUIPMENT_KEY && !inventoryShown" ""
