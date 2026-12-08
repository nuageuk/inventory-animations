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
		keyName = "animateEquipment",
		name = "Animate equipment",
		description = "Animate items being worn and removed, in the worn equipment, equipment stats and bank equipment views",
		position = 1
	)
	default boolean animateEquipment()
	{
		return true;
	}

	@ConfigItem(
		keyName = "animateFood",
		name = "Animate eating",
		description = "Show eaten food with bites taken out of it, and partly eaten food changing into what remains. Uses the fade out duration and visibility",
		position = 2
	)
	default boolean animateFood()
	{
		return true;
	}

	@ConfigItem(
		keyName = "animatePotions",
		name = "Animate drinking",
		description = "Show a drunk potion fading into its next dose or empty container. Uses the fade out duration and visibility",
		position = 3
	)
	default boolean animatePotions()
	{
		return true;
	}

	@ConfigItem(
		keyName = "animateWhileBanking",
		name = "Animate while banking",
		description = "Also animate the inventory and equipment while the bank is open. The bank's own items are never animated",
		position = 4
	)
	default boolean animateWhileBanking()
	{
		return true;
	}

	@ConfigSection(
		name = "Fade in",
		description = "Items appearing in the inventory or equipment",
		position = 6
	)
	String FADE_IN_SECTION = "fadeInSection";

	@ConfigSection(
		name = "Fade out",
		description = "Items leaving the inventory or equipment",
		position = 7
	)
	String FADE_OUT_SECTION = "fadeOutSection";

	@ConfigSection(
		name = "Scale in",
		description = "Items appearing in the inventory or equipment",
		position = 8
	)
	String SCALE_IN_SECTION = "scaleInSection";

	@ConfigSection(
		name = "Scale out",
		description = "Items leaving the inventory or equipment",
		position = 9
	)
	String SCALE_OUT_SECTION = "scaleOutSection";

	@ConfigSection(
		name = "Stack increase pulse",
		description = "Stacks that gain items",
		position = 10
	)
	String PULSE_UP_SECTION = "pulseUpSection";

	@ConfigSection(
		name = "Stack decrease pulse",
		description = "Stacks that lose items",
		position = 11
	)
	String PULSE_DOWN_SECTION = "pulseDownSection";

	@ConfigItem(
		keyName = "easing",
		name = "Easing",
		description = "How the fade and scale animations accelerate over their duration",
		position = 5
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
		return 150;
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
		return 150;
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
		return 150;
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
		return 150;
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
		return 150;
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
		return 150;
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
}
