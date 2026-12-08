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
import java.util.HashSet;
import java.util.Set;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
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
		assertEquals(150, config.fadeInDuration());
		assertEquals(0, config.fadeInVisibility());
	}

	@Test
	public void defaultsToFadingOutFromFullyVisible()
	{
		assertTrue(config.fadeOut());
		assertEquals(150, config.fadeOutDuration());
		assertEquals(100, config.fadeOutVisibility());
	}

	@Test
	public void defaultsToScalingInFromSixtyFivePercent()
	{
		assertTrue(config.scaleIn());
		assertEquals(150, config.scaleInDuration());
		assertEquals(65, config.scaleInStart());
	}

	@Test
	public void defaultsToPulsingGrowingStacksTowardsOneHundredFifteenPercent()
	{
		assertTrue(config.pulseUp());
		assertEquals(150, config.pulseUpDuration());
		assertEquals(115, config.pulseUpScale());
	}

	@Test
	public void defaultsToPulsingShrinkingStacksTowardsEightyFivePercent()
	{
		assertTrue(config.pulseDown());
		assertEquals(150, config.pulseDownDuration());
		assertEquals(85, config.pulseDownScale());
	}

	@Test
	public void defaultsToScalingOutToSixtyFivePercent()
	{
		assertTrue(config.scaleOut());
		assertEquals(150, config.scaleOutDuration());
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
}
