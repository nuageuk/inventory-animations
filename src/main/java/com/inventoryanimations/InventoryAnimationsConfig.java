/*
 * Copyright (c) 2026, Oliver <oliver.boniface7@gmail.com>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * * Redistributions of source code must retain the above copyright notice, this
 *   list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright notice,
 *   this list of conditions and the following disclaimer in the documentation
 *   and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
 * FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
 * DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
 * SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
 * CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
 * OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
 * OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.inventoryanimations;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(InventoryAnimationsConfig.GROUP)
public interface InventoryAnimationsConfig extends Config
{
	String GROUP = "inventoryanimations";

	@ConfigItem(
		keyName = "animateWhileBanking",
		name = "Animate while banking",
		description = "Also animate the inventory and equipment while the bank or a deposit box is open. The bank's own items are never animated",
		position = 1
	)
	default boolean animateWhileBanking()
	{
		return true;
	}

	@ConfigSection(
		name = "Fade in",
		description = "Items appearing in the inventory or equipment",
		position = 3
	)
	String FADE_IN_SECTION = "fadeInSection";

	@ConfigSection(
		name = "Fade out",
		description = "Items leaving the inventory or equipment",
		position = 4
	)
	String FADE_OUT_SECTION = "fadeOutSection";

	@ConfigSection(
		name = "Scale in",
		description = "Items appearing in the inventory or equipment",
		position = 5
	)
	String SCALE_IN_SECTION = "scaleInSection";

	@ConfigSection(
		name = "Scale out",
		description = "Items leaving the inventory or equipment",
		position = 6
	)
	String SCALE_OUT_SECTION = "scaleOutSection";

	@ConfigSection(
		name = "Stack increase pulse",
		description = "Stacks that gain items",
		position = 7
	)
	String PULSE_UP_SECTION = "pulseUpSection";

	@ConfigSection(
		name = "Stack decrease pulse",
		description = "Stacks that lose items",
		position = 8
	)
	String PULSE_DOWN_SECTION = "pulseDownSection";

	@ConfigSection(
		name = "Equipment",
		description = "Worn items appearing, leaving and being replaced",
		position = 9
	)
	String EQUIPMENT_SECTION = "equipmentSection";

	@ConfigSection(
		name = "Eating",
		description = "Partly eaten food turning into what remains",
		position = 10
	)
	String EATING_SECTION = "eatingSection";

	@ConfigSection(
		name = "Drinking",
		description = "Potion doses turning into the next dose or an empty container",
		position = 11
	)
	String DRINKING_SECTION = "drinkingSection";

	@ConfigItem(
		keyName = "easing",
		name = "Easing",
		description = "How fades, scales and pulses accelerate over their duration. Equipment replacements, eating and drinking have their own easing",
		position = 2
	)
	default Easing easing()
	{
		return Easing.EASE_IN_OUT_CUBIC;
	}

	@ConfigItem(
		keyName = "fadeIn",
		name = "Enabled",
		description = "Fade items in when they appear in the inventory or equipment",
		section = FADE_IN_SECTION,
		position = 0
	)
	default boolean fadeIn()
	{
		return true;
	}

	@Range(min = 50, max = 600)
	@Units(Units.MILLISECONDS)
	@ConfigItem(
		keyName = "fadeInDuration",
		name = "Duration",
		description = "How long the fade-in lasts",
		section = FADE_IN_SECTION,
		position = 1
	)
	default int fadeInDuration()
	{
		return 200;
	}

	@Range(max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "fadeInVisibility",
		name = "Starting visibility",
		description = "How visible the item is when the fade-in begins",
		section = FADE_IN_SECTION,
		position = 2
	)
	default int fadeInVisibility()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "fadeOut",
		name = "Enabled",
		description = "Fade items out when they leave the inventory or equipment",
		section = FADE_OUT_SECTION,
		position = 0
	)
	default boolean fadeOut()
	{
		return true;
	}

	@Range(min = 50, max = 600)
	@Units(Units.MILLISECONDS)
	@ConfigItem(
		keyName = "fadeOutDuration",
		name = "Duration",
		description = "How long the fade-out lasts",
		section = FADE_OUT_SECTION,
		position = 1
	)
	default int fadeOutDuration()
	{
		return 200;
	}

	@Range(max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "fadeOutVisibility",
		name = "Starting visibility",
		description = "How visible the item is when the fade-out begins",
		section = FADE_OUT_SECTION,
		position = 2
	)
	default int fadeOutVisibility()
	{
		return 100;
	}

	@ConfigItem(
		keyName = "scaleIn",
		name = "Enabled",
		description = "Grow items to full size as they appear, alongside any fade",
		section = SCALE_IN_SECTION,
		position = 0
	)
	default boolean scaleIn()
	{
		return true;
	}

	@Range(min = 50, max = 600)
	@Units(Units.MILLISECONDS)
	@ConfigItem(
		keyName = "scaleInDuration",
		name = "Duration",
		description = "How long the scale-in lasts",
		section = SCALE_IN_SECTION,
		position = 1
	)
	default int scaleInDuration()
	{
		return 200;
	}

	@Range(min = 10, max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "scaleInStart",
		name = "Starting scale",
		description = "How large the item is, compared with its full size, when the scale-in begins",
		section = SCALE_IN_SECTION,
		position = 2
	)
	default int scaleInStart()
	{
		return 65;
	}

	@ConfigItem(
		keyName = "scaleOut",
		name = "Enabled",
		description = "Shrink items as they leave, alongside any fade",
		section = SCALE_OUT_SECTION,
		position = 0
	)
	default boolean scaleOut()
	{
		return true;
	}

	@Range(min = 50, max = 600)
	@Units(Units.MILLISECONDS)
	@ConfigItem(
		keyName = "scaleOutDuration",
		name = "Duration",
		description = "How long the scale-out lasts",
		section = SCALE_OUT_SECTION,
		position = 1
	)
	default int scaleOutDuration()
	{
		return 200;
	}

	@Range(min = 10, max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "scaleOutEnd",
		name = "Ending scale",
		description = "How large the item is, compared with its full size, when the scale-out ends",
		section = SCALE_OUT_SECTION,
		position = 2
	)
	default int scaleOutEnd()
	{
		return 65;
	}

	@ConfigItem(
		keyName = "pulseUp",
		name = "Enabled",
		description = "Briefly grow a stack when its quantity increases",
		section = PULSE_UP_SECTION,
		position = 0
	)
	default boolean pulseUp()
	{
		return true;
	}

	@Range(min = 50, max = 600)
	@Units(Units.MILLISECONDS)
	@ConfigItem(
		keyName = "pulseUpDuration",
		name = "Duration",
		description = "How long the pulse lasts",
		section = PULSE_UP_SECTION,
		position = 1
	)
	default int pulseUpDuration()
	{
		return 200;
	}

	// Inventory slots are 36x32 pixels on a 42x36 grid, so this stays clear of neighbouring items
	@Range(min = 100, max = 120)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "pulseUpScale",
		name = "Peak scale",
		description = "How large the stack is, compared with its full size, at the peak of the pulse",
		section = PULSE_UP_SECTION,
		position = 2
	)
	default int pulseUpScale()
	{
		return 115;
	}

	@ConfigItem(
		keyName = "pulseDown",
		name = "Enabled",
		description = "Briefly shrink a stack when its quantity decreases",
		section = PULSE_DOWN_SECTION,
		position = 0
	)
	default boolean pulseDown()
	{
		return true;
	}

	@Range(min = 50, max = 600)
	@Units(Units.MILLISECONDS)
	@ConfigItem(
		keyName = "pulseDownDuration",
		name = "Duration",
		description = "How long the pulse lasts",
		section = PULSE_DOWN_SECTION,
		position = 1
	)
	default int pulseDownDuration()
	{
		return 200;
	}

	@Range(min = 50, max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "pulseDownScale",
		name = "Lowest scale",
		description = "How large the stack is, compared with its full size, at the bottom of the pulse",
		section = PULSE_DOWN_SECTION,
		position = 2
	)
	default int pulseDownScale()
	{
		return 85;
	}

	@ConfigItem(
		keyName = "animateFood",
		name = "Enabled",
		description = "Blend partly eaten food into what remains. Food that is eaten whole fades out as usual",
		section = EATING_SECTION,
		position = 0
	)
	default boolean animateFood()
	{
		return true;
	}

	@Range(min = 50, max = 600)
	@Units(Units.MILLISECONDS)
	@ConfigItem(
		keyName = "eatingDuration",
		name = "Duration",
		description = "How long the transition lasts",
		section = EATING_SECTION,
		position = 1
	)
	default int eatingDuration()
	{
		return 200;
	}

	@ConfigItem(
		keyName = "eatingEasing",
		name = "Easing",
		description = "How the transition accelerates over its duration",
		section = EATING_SECTION,
		position = 2
	)
	default Easing eatingEasing()
	{
		return Easing.EASE_IN_OUT_CUBIC;
	}

	@ConfigItem(
		keyName = "animatePotions",
		name = "Enabled",
		description = "Blend a drunk potion into its next dose or empty container",
		section = DRINKING_SECTION,
		position = 0
	)
	default boolean animatePotions()
	{
		return true;
	}

	@ConfigItem(
		keyName = "drinkingStyle",
		name = "Style",
		description = "Drain lowers the liquid from the top down where only part of the potion changes, and crossfades otherwise. Crossfade always blends the whole sprite",
		section = DRINKING_SECTION,
		position = 1
	)
	default DrinkingStyle drinkingStyle()
	{
		return DrinkingStyle.DRAIN;
	}

	@Range(min = 50, max = 1800)
	@Units(Units.MILLISECONDS)
	@ConfigItem(
		keyName = "drinkingDuration",
		name = "Duration",
		description = "How long the transition lasts",
		section = DRINKING_SECTION,
		position = 2
	)
	default int drinkingDuration()
	{
		return 1800;
	}

	@ConfigItem(
		keyName = "drinkingEasing",
		name = "Easing",
		description = "How the transition accelerates over its duration",
		section = DRINKING_SECTION,
		position = 3
	)
	default Easing drinkingEasing()
	{
		return Easing.LINEAR;
	}

	@ConfigItem(
		keyName = "animateEquipment",
		name = "Enabled",
		description = "Animate worn items appearing, leaving, changing and stacking, in the worn equipment, equipment stats, bank equipment and deposit box views",
		section = EQUIPMENT_SECTION,
		position = 0
	)
	default boolean animateEquipment()
	{
		return true;
	}

	@Range(min = 50, max = 600)
	@Units(Units.MILLISECONDS)
	@ConfigItem(
		keyName = "equipmentDuration",
		name = "Replacement duration",
		description = "How long a worn item takes to change into the one that replaces it, including a change of charge",
		section = EQUIPMENT_SECTION,
		position = 1
	)
	default int equipmentDuration()
	{
		return 200;
	}

	@ConfigItem(
		keyName = "equipmentEasing",
		name = "Replace easing",
		description = "How a replacement accelerates over its duration",
		section = EQUIPMENT_SECTION,
		position = 2
	)
	default Easing equipmentEasing()
	{
		return Easing.EASE_IN_OUT_CUBIC;
	}
}
