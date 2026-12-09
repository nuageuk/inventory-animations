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

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

public class InventoryAnimationsConfigTest
{
	private final InventoryAnimationsConfig config = mock(InventoryAnimationsConfig.class, CALLS_REAL_METHODS);

	@Test
	public void defaultsToEaseInOutCubic()
	{
		assertEquals(Easing.EASE_IN_OUT_CUBIC, config.easing());
	}

	@Test
	public void defaultsToAnimatingWhileBanking()
	{
		assertTrue(config.animateWhileBanking());
	}

	@Test
	public void defaultsToFadingInFromInvisible()
	{
		assertTrue(config.fadeIn());
		assertEquals(100, config.fadeInDuration());
		assertEquals(0, config.fadeInVisibility());
	}

	@Test
	public void defaultsToFadingOutFromFullyVisible()
	{
		assertTrue(config.fadeOut());
		assertEquals(100, config.fadeOutDuration());
		assertEquals(100, config.fadeOutVisibility());
	}

	@Test
	public void defaultsToScalingInFromSixtyFivePercent()
	{
		assertTrue(config.scaleIn());
		assertEquals(100, config.scaleInDuration());
		assertEquals(65, config.scaleInStart());
	}

	@Test
	public void defaultsToPulsingGrowingStacksTowardsOneHundredFifteenPercent()
	{
		assertTrue(config.pulseUp());
		assertEquals(100, config.pulseUpDuration());
		assertEquals(115, config.pulseUpScale());
	}

	@Test
	public void defaultsToPulsingShrinkingStacksTowardsEightyFivePercent()
	{
		assertTrue(config.pulseDown());
		assertEquals(100, config.pulseDownDuration());
		assertEquals(85, config.pulseDownScale());
	}

	@Test
	public void defaultsToScalingOutToSixtyFivePercent()
	{
		assertTrue(config.scaleOut());
		assertEquals(100, config.scaleOutDuration());
		assertEquals(65, config.scaleOutEnd());
	}

	@Test
	public void everythingShownAtTheTopOfThePanelHasItsOwnPosition() throws Exception
	{
		final Set<Integer> positions = new HashSet<>();
		int shown = 0;
		for (Method method : InventoryAnimationsConfig.class.getDeclaredMethods())
		{
			final ConfigItem item = method.getAnnotation(ConfigItem.class);
			if (item != null && item.section().isEmpty())
			{
				shown++;
				assertTrue(item.keyName(), positions.add(item.position()));
			}
		}
		for (Field field : InventoryAnimationsConfig.class.getDeclaredFields())
		{
			final ConfigSection section = field.getAnnotation(ConfigSection.class);
			if (section != null)
			{
				shown++;
				assertTrue(section.name(), positions.add(section.position()));
			}
		}
		assertEquals(shown, positions.size());
	}

	@Test
	public void newTogglesDefaultToOn()
	{
		assertTrue(config.animateEquipment());
		assertTrue(config.animateFood());
		assertTrue(config.animatePotions());
	}

	@Test
	public void eatingAndDrinkingEachHaveTheirOwnSectionWithDurationAndEasing() throws Exception
	{
		assertEquals(DrinkingStyle.DRAIN, config.drinkingStyle());
		assertEquals("Drain", DrinkingStyle.DRAIN.toString());
		assertEquals("Crossfade", DrinkingStyle.CROSSFADE.toString());
		assertEquals(100, config.equipmentDuration());
		assertEquals(Easing.EASE_IN_OUT_CUBIC, config.equipmentEasing());
		assertEquals(InventoryAnimationsConfig.EQUIPMENT_SECTION, InventoryAnimationsConfig.class.getMethod("animateEquipment").getAnnotation(ConfigItem.class).section());
		assertEquals(100, config.eatingDuration());
		assertEquals(400, config.drinkingDuration());
		assertEquals(Easing.EASE_IN_OUT_CUBIC, config.eatingEasing());
		assertEquals(Easing.EASE_IN_OUT_CUBIC, config.drinkingEasing());
		for (String name : new String[]{"eatingDuration", "equipmentDuration"})
		{
			final Range range = InventoryAnimationsConfig.class.getMethod(name).getAnnotation(Range.class);
			assertEquals(name, 50, range.min());
			assertEquals(name, 600, range.max());
		}
		// A potion can be drunk over as long as 1,800 ms, which is what some players' own pacing is
		final Range drinking = InventoryAnimationsConfig.class.getMethod("drinkingDuration").getAnnotation(Range.class);
		assertEquals(50, drinking.min());
		assertEquals(1800, drinking.max());
		assertEquals(InventoryAnimationsConfig.EATING_SECTION, InventoryAnimationsConfig.class.getMethod("animateFood").getAnnotation(ConfigItem.class).section());
		assertEquals(InventoryAnimationsConfig.DRINKING_SECTION, InventoryAnimationsConfig.class.getMethod("animatePotions").getAnnotation(ConfigItem.class).section());
	}

	@Test
	public void everythingInsideASectionHasItsOwnPositionWithinIt() throws Exception
	{
		final Map<String, Set<Integer>> positions = new HashMap<>();
		for (Method method : InventoryAnimationsConfig.class.getDeclaredMethods())
		{
			final ConfigItem item = method.getAnnotation(ConfigItem.class);
			if (item != null && !item.section().isEmpty())
			{
				assertTrue(item.keyName(), positions.computeIfAbsent(item.section(), key -> new HashSet<>()).add(item.position()));
			}
		}
	}

	@Test
	public void existingKeysAreKept()
	{
		final Set<String> keys = new HashSet<>();
		for (Method method : InventoryAnimationsConfig.class.getDeclaredMethods())
		{
			final ConfigItem item = method.getAnnotation(ConfigItem.class);
			if (item != null)
			{
				keys.add(item.keyName());
			}
		}
		for (String key : new String[]{"animateEquipment", "animateFood", "animatePotions", "drinkingStyle", "animateWhileBanking", "easing", "fadeIn", "fadeOut", "scaleIn", "scaleOut", "pulseUp", "pulseDown"})
		{
			assertTrue(key, keys.contains(key));
		}
	}

	@Test
	public void onlyTheDrinkingDurationHasTheLongerRange() throws Exception
	{
		int durations = 0;
		for (Method method : InventoryAnimationsConfig.class.getDeclaredMethods())
		{
			final Units units = method.getAnnotation(Units.class);
			final Range range = method.getAnnotation(Range.class);
			if (units == null || !Units.MILLISECONDS.equals(units.value()) || range == null)
			{
				continue;
			}
			durations++;
			assertEquals(method.getName(), 50, range.min());
			assertEquals(method.getName(), method.getName().equals("drinkingDuration") ? 1800 : 600, range.max());
		}
		// The three of eating, drinking and equipment and the six of fade, scale and pulse
		assertEquals(9, durations);
	}

	@Test
	public void theDrinkingDurationKeepsItsDefaultAndEverySavedValueOfBeforeStaysInRange() throws Exception
	{
		final Range range = InventoryAnimationsConfig.class.getMethod("drinkingDuration").getAnnotation(Range.class);

		assertEquals(400, config.drinkingDuration());
		// Values stored under the earlier range, from its minimum to its maximum, are all still allowed
		for (int saved : new int[]{50, 100, 400, 599, 600})
		{
			assertTrue(saved >= range.min() && saved <= range.max());
		}
	}
}
