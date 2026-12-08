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

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import net.runelite.api.MenuAction;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

/** Several things eaten or drunk in the same tick: every slot must animate on its own and end native. */
public class SimultaneousConsumptionTest extends PluginHarness
{
	@Test
	public void twoDifferentFoodsEatenInOneTickBothBlendAndEndNative() throws Exception
	{
		have(PIE, CAKE);
		click("Eat", 0, PIE);
		click("Eat", 1, CAKE);
		tick++;
		update(HALF_PIE, SLICE_OF_CAKE);

		assertBlendsFromRedToBlue(0);
		final BufferedImage mid = frame(75);
		final int cake = centre(mid, 1);
		assertTrue("the cake is part way between its two sprites", red(cake) > 60 && red(cake) < 255 && blue(cake) > 60);
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void foodAndAPotionConsumedInOneTickBothAnimate() throws Exception
	{
		have(PIE, DOSE_4);
		click("Eat", 0, PIE);
		click("Drink", 1, DOSE_4);
		tick++;
		update(HALF_PIE, DOSE_3);

		assertTouched(0);
		assertTouched(1);
		final BufferedImage mid = frame(75);
		assertTrue(blue(centre(mid, 0)) > 60 && red(centre(mid, 0)) > 60);
		assertEquals("the unchanged lower liquid is still drawn while the potion drains", 0xFFFF8000, mid.getRGB(bounds(1).x + 18, bounds(1).y + 28));
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void threeIndependentConsumptionsInOneContainerUpdateAllAnimate() throws Exception
	{
		have(PIE, DOSE_4, CAKE, SHARK);
		click("Eat", 0, PIE);
		click("Drink", 1, DOSE_4);
		click("Eat", 2, CAKE);
		tick++;
		update(HALF_PIE, DOSE_3, SLICE_OF_CAKE, SHARK);

		assertTouched(0);
		assertTouched(1);
		assertTouched(2);
		assertEquals("the shark was not consumed", 0, slots[3].opacity.get());
		final BufferedImage mid = frame(75);
		assertTrue(blue(centre(mid, 0)) > 60 && red(centre(mid, 0)) > 60);
		assertTrue(blue(centre(mid, 2)) > 60 && red(centre(mid, 2)) > 60);
		assertEquals(0, centre(mid, 3));
		assertNative(frame(1000), 0, 1, 2, 3);
	}

	@Test
	public void aPieBecomingItsHalfBlendsWhileAPotionDrainsInAnotherSlot() throws Exception
	{
		have(PIE, DOSE_4);
		click("Drink", 1, DOSE_4);
		tick++;
		update(PIE, DOSE_3);
		frame(40);
		assertTouched(1);

		click("Eat", 0, PIE);
		tick++;
		update(HALF_PIE, DOSE_3);

		assertTouched(0);
		assertTouched(1);
		final BufferedImage mid = frame(75);
		assertTrue("the pie blends", blue(centre(mid, 0)) > 60 && red(centre(mid, 0)) > 60);
		assertTrue("the potion is still being drawn after the pie changed", centre(mid, 1) != 0);
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void aSuccessfulEatAlongsideARefusedOneAnimatesOnlyTheSuccessfulOne() throws Exception
	{
		have(PIE, SHARK);
		click("Eat", 0, PIE);
		click("Eat", 1, SHARK);
		tick++;
		// The server refused the shark, as the first bite was still being eaten
		update(HALF_PIE, SHARK);

		assertTouched(0);
		assertEquals(0, slots[1].opacity.get());
		assertBlendsFromRedToBlue(0);
		assertEquals("the refused food is never drawn over", 0, centre(frame(75), 1));
		assertNative(frame(1000), 0, 1);

		// The refused click still waits for its slot, and is taken for eating if the shark is then eaten within the window
		tick++;
		update(HALF_PIE);
		assertTrue("the shark leaves rather than blending", centre(frame(30), 1) != 0);
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void anUnrelatedActionOnOneSlotOnlyForgetsThatSlotsClick() throws Exception
	{
		have(PIE, DOSE_4);
		click("Eat", 0, PIE);
		click("Drink", 1, DOSE_4);
		click("Use", MenuAction.WIDGET_TARGET, 1, DOSE_4);
		tick++;
		update(HALF_PIE, DOSE_3);

		assertTouched(0);
		// A drunk dose is drawn at full size from the start, but one that is only scaling in has not yet grown to the slot's corners
		final BufferedImage start = frame(0);
		final Rectangle potion = bounds(1);
		assertEquals("the potion is no longer taken as drunk", 0, start.getRGB(potion.x + 1, potion.y + potion.height - 2));
		assertTrue(centre(frame(70), 0) != 0);
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void identicalConsumablesInSeveralSlotsAreMatchedToTheirOwnClicks() throws Exception
	{
		have(DOSE_4, DOSE_4, DOSE_4);
		click("Drink", 0, DOSE_4);
		click("Drink", 2, DOSE_4);
		tick++;
		update(DOSE_3, DOSE_4, DOSE_3);

		assertTouched(0);
		assertEquals("the potion that was not drunk is left alone", 0, slots[1].opacity.get());
		assertTouched(2);
		assertEquals(0, centre(frame(75), 1));
		assertNative(frame(1000), 0, 1, 2);
	}

	@Test
	public void aPieBecomingItsHalfBlendsWhenAnotherHalfIsEatenInTheSameUpdate() throws Exception
	{
		have(PIE, HALF_PIE);
		click("Eat", 0, PIE);
		click("Eat", 1, HALF_PIE);
		tick++;
		// The half pie that is finished is indistinguishable from the one the whole pie became
		update(HALF_PIE);

		assertBlendsFromRedToBlue(0);
		assertTrue("the finished half pie leaves", centre(frame(30), 1) != 0);
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void aDoseDrunkWhileAnotherPotionBecomesThatDoseStillDrains() throws Exception
	{
		have(DOSE_4, DOSE_3);
		click("Drink", 0, DOSE_4);
		click("Drink", 1, DOSE_3);
		tick++;
		update(DOSE_3, DOSE_2);

		assertTouched(0);
		assertTouched(1);
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void cancellingOneTransitionLeavesTheOtherToFinish() throws Exception
	{
		have(PIE, CAKE);
		click("Eat", 0, PIE);
		click("Eat", 1, CAKE);
		tick++;
		update(HALF_PIE, SLICE_OF_CAKE);
		frame(30);

		// The half pie is eaten up while the cake is still blending
		click("Eat", 0, HALF_PIE);
		tick++;
		update(EMPTY_ID, SLICE_OF_CAKE);

		assertEquals("the cancelled transition leaves its slot native", 0, slots[0].opacity.get());
		assertTouched(1);
		final BufferedImage mid = frame(75);
		assertTrue("the cake carries on", red(centre(mid, 1)) > 60 && blue(centre(mid, 1)) > 60);
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void aTransitionFinishingDoesNotDisturbOneStartedLater() throws Exception
	{
		have(PIE, CAKE);
		click("Eat", 0, PIE);
		tick++;
		update(HALF_PIE, CAKE);
		frame(300);
		click("Eat", 1, CAKE);
		tick++;
		update(HALF_PIE, SLICE_OF_CAKE);
		frame(70);
		assertEquals("the first has finished", 0, slots[0].opacity.get());
		assertTouched(1);
		assertNative(frame(2000), 0, 1);
	}

	@Test
	public void shuttingDownMidwayRestoresEverySimultaneousTransition() throws Exception
	{
		have(PIE, DOSE_4, CAKE);
		click("Eat", 0, PIE);
		click("Drink", 1, DOSE_4);
		click("Eat", 2, CAKE);
		tick++;
		update(HALF_PIE, DOSE_3, SLICE_OF_CAKE);
		frame(40);
		assertTouched(0);
		assertTouched(1);
		assertTouched(2);

		plugin.shutDown();

		assertNative(frame(60), 0, 1, 2);
	}

	@Test
	public void openingTheBankMidwayRestoresEverySimultaneousTransition() throws Exception
	{
		have(PIE, DOSE_4, CAKE);
		click("Eat", 0, PIE);
		click("Drink", 1, DOSE_4);
		click("Eat", 2, CAKE);
		tick++;
		update(HALF_PIE, DOSE_3, SLICE_OF_CAKE);
		frame(40);

		final WidgetLoaded bank = new WidgetLoaded();
		bank.setGroupId(InterfaceID.BANKSIDE);
		plugin.onWidgetLoaded(bank);

		assertNative(frame(60), 0, 1, 2);
	}

	@Test
	public void turningFoodOffLeavesPotionsAnimatingInTheSameTick() throws Exception
	{
		doReturn(false).when(config).animateFood();
		have(PIE, DOSE_4);
		click("Eat", 0, PIE);
		click("Drink", 1, DOSE_4);
		tick++;
		update(HALF_PIE, DOSE_3);

		assertTouched(1);
		assertNative(frame(2000), 0, 1);
	}

	@Test
	public void everyCombinationOfSettingsKeepsEatingAndDrinkingIndependentAndEndsNative() throws Exception
	{
		for (int mask = 0; mask < 1 << 9; mask++)
		{
			final boolean fadeIn = (mask & 1) != 0;
			final boolean scaleIn = (mask & 2) != 0;
			final boolean fadeOutOn = (mask & 4) != 0;
			final boolean food = (mask & 8) != 0;
			final boolean potions = (mask & 16) != 0;
			final boolean pulses = (mask & 32) != 0;
			final boolean banking = (mask & 64) != 0;
			final boolean drain = (mask & 128) != 0;
			final boolean changeMidway = (mask & 256) != 0;
			doReturn(fadeIn).when(config).fadeIn();
			doReturn(scaleIn).when(config).scaleIn();
			doReturn(fadeOutOn).when(config).fadeOut();
			doReturn(food).when(config).animateFood();
			doReturn(potions).when(config).animatePotions();
			doReturn(pulses).when(config).pulseUp();
			doReturn(pulses).when(config).pulseDown();
			doReturn(banking).when(config).animateWhileBanking();
			doReturn(drain ? DrinkingStyle.DRAIN : DrinkingStyle.CROSSFADE).when(config).drinkingStyle();
			final String where = "settings " + mask;

			have(PIE, DOSE_4, SHARK);
			click("Eat", 0, PIE);
			click("Drink", 1, DOSE_4);
			tick++;
			update(HALF_PIE, DOSE_3, SHARK);

			// Eating and drinking follow only their own settings, not the generic fades
			if (food)
			{
				assertEquals(where + " food", 255, slots[0].opacity.get());
				assertTrue(where + " food drawn", centre(frame(70), 0) != 0);
			}
			if (potions)
			{
				assertEquals(where + " potion", 255, slots[1].opacity.get());
			}
			assertEquals(where + " the shark is untouched", 0, slots[2].opacity.get());
			if (changeMidway)
			{
				doReturn(false).when(config).animateFood();
				doReturn(false).when(config).animatePotions();
				doReturn(false).when(config).fadeIn();
				doReturn(false).when(config).scaleIn();
				frame(30);
			}

			assertNative(frame(5000), 0, 1, 2);
			update(HALF_PIE, DOSE_3, SHARK, CAKE);
			update(HALF_PIE, DOSE_3, SHARK);
			assertNative(frame(5000), 0, 1, 2, 3);
		}
	}
}
