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

import java.awt.Color;
import java.awt.image.BufferedImage;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.events.WidgetLoaded;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.doReturn;

/**
 * A potion drunk over the longest duration the settings allow, 1,800 ms, in the situations in which the animation can be cut short.
 * The animation is only a drawing: it never waits for the game, so whatever the game does meanwhile, the native item must be shown again.
 * Frames are drawn some way ahead of the present, and these tests leave 100 ms either side of each time they check.
 */
public class ExtendedDrinkingTest extends PluginHarness
{
	private static final int DOSE_1 = 149;
	private static final int ORANGE = 0xFFFF8000;
	private static final int TOP_ROW = 1;
	private static final int LAST_DRAINED_ROW = 7;
	private static final int LOWER_ROW = 20;

	@Before
	public void useTheLongestDuration()
	{
		doReturn(1800).when(config).drinkingDuration();
	}

	private void drink(int slot, int from, int... after) throws Exception
	{
		click("Drink", slot, from);
		tick++;
		update(after);
	}

	private int pixel(BufferedImage canvas, int slot, int row)
	{
		return canvas.getRGB(bounds(slot).x + 18, bounds(slot).y + row);
	}

	private static int alpha(int argb)
	{
		return new Color(argb, true).getAlpha();
	}

	/** Nothing of the drink is left: the native item shows, and no overlay is drawn over any of the slots. */
	private void assertAllNative() throws Exception
	{
		assertNative(frame(2500), 0, 1, 2, 3);
	}

	@Test
	public void theDrainTakesTheWholeOfItsLongDurationAndEndsNative() throws Exception
	{
		have(DOSE_4);
		drink(0, DOSE_4, DOSE_3);
		assertTouched(0);
		frame(20);

		final BufferedImage early = frame(200);
		assertEquals("the liquid is still all there early on", ORANGE, pixel(early, 0, LAST_DRAINED_ROW));
		final BufferedImage middle = frame(900);
		assertEquals("the top of the liquid has drained away by half way", 0, pixel(middle, 0, TOP_ROW));
		assertEquals("the lower part of what drains is still there", ORANGE, pixel(middle, 0, LAST_DRAINED_ROW));
		assertEquals("what does not change is drawn throughout", ORANGE, pixel(middle, 0, LOWER_ROW));
		final BufferedImage late = frame(1700);
		assertEquals("every part has drained shortly before the end", 0, pixel(late, 0, LAST_DRAINED_ROW));
		assertEquals(ORANGE, pixel(late, 0, LOWER_ROW));
		assertTouched(0);

		assertAllNative();
	}

	@Test
	public void theCrossfadeTakesTheWholeOfItsLongDurationAndEndsNative() throws Exception
	{
		doReturn(DrinkingStyle.CROSSFADE).when(config).drinkingStyle();
		have(DOSE_4);
		drink(0, DOSE_4, DOSE_3);
		assertTouched(0);
		frame(20);

		final BufferedImage middle = frame(900);
		assertTrue("half way, every changing pixel is half transparent", alpha(pixel(middle, 0, TOP_ROW)) > 90 && alpha(pixel(middle, 0, TOP_ROW)) < 170);
		assertTrue("including the lowest of them, which a drain would not have reached yet",
			alpha(pixel(middle, 0, LAST_DRAINED_ROW)) > 90 && alpha(pixel(middle, 0, LAST_DRAINED_ROW)) < 170);
		assertEquals(ORANGE, pixel(middle, 0, LOWER_ROW));
		assertTrue("nearly gone shortly before the end", alpha(pixel(frame(1700), 0, TOP_ROW)) < 40);
		assertTouched(0);

		assertAllNative();
	}

	@Test
	public void eachDrinkingStyleDiffersAtTheSameMoment() throws Exception
	{
		have(DOSE_4);
		drink(0, DOSE_4, DOSE_3);
		frame(20);
		final int drained = alpha(pixel(frame(900), 0, LAST_DRAINED_ROW));
		assertAllNative();

		doReturn(DrinkingStyle.CROSSFADE).when(config).drinkingStyle();
		have(DOSE_4);
		drink(0, DOSE_4, DOSE_3);
		frame(20);
		final int crossfaded = alpha(pixel(frame(900), 0, LAST_DRAINED_ROW));

		assertNotEquals("the drain has not reached the bottom of the liquid, and the crossfade has changed all of it", drained, crossfaded);
	}

	@Test
	public void eatingStillLastsItsOwnDuration() throws Exception
	{
		have(PIE);
		click("Eat", 0, PIE);
		tick++;
		update(HALF_PIE);
		frame(20);

		assertTouched(0);
		assertNative(frame(400), 0);
	}

	// Drinking again before the last drink has finished

	@Test
	public void aSecondDrinkReplacesTheFirstAndEndsNative() throws Exception
	{
		have(DOSE_4);
		drink(0, DOSE_4, DOSE_3);
		frame(20);
		assertEquals(ORANGE, pixel(frame(300), 0, LOWER_ROW));

		drink(0, DOSE_3, DOSE_2);
		assertTouched(0);
		frame(20);
		final BufferedImage middle = frame(900);
		assertEquals("the second drink runs its own full length, not what was left of the first", ORANGE, pixel(middle, 0, LOWER_ROW));
		assertEquals("its own top rows, from the third dose to the second, have drained by half way", 0, pixel(middle, 0, 8));
		assertEquals(ORANGE, pixel(middle, 0, 15));
		assertTouched(0);

		assertAllNative();
	}

	@Test
	public void everyDoseDrunkOneAfterAnotherEndsNative() throws Exception
	{
		have(DOSE_4);
		final int[] doses = {DOSE_4, DOSE_3, DOSE_2, DOSE_1};
		for (int dose = 1; dose < doses.length; dose++)
		{
			drink(0, doses[dose - 1], doses[dose]);
			assertTouched(0);
			frame(20);
			assertTouched(0);
			frame(1700);
			assertTouched(0);
			assertEquals("dose " + dose + " is over", 0, centre(frame(2000), 0));
			assertEquals(0, slots[0].opacity.get());
		}
	}

	@Test
	public void dosesDrunkAtOnceWithoutWaitingEndNative() throws Exception
	{
		have(DOSE_4, DOSE_4);
		drink(0, DOSE_4, DOSE_3, DOSE_4);
		frame(20);
		drink(1, DOSE_4, DOSE_3, DOSE_3);
		frame(40);
		drink(0, DOSE_3, DOSE_2, DOSE_3);
		drink(1, DOSE_3, DOSE_2, DOSE_2);
		drink(0, DOSE_2, DOSE_1, DOSE_2);
		assertTouched(0);
		assertTouched(1);

		frame(900);
		assertAllNative();
	}

	// The potion leaving, or the game getting in the way, during the drink

	@Test
	public void aPotionBankedDuringTheDrinkLeavesItsSlotNativeAndEmpty() throws Exception
	{
		have(DOSE_4, SHARK);
		drink(0, DOSE_4, DOSE_3, SHARK);
		frame(20);
		assertTouched(0);
		frame(600);

		// Deposited: the slot is empty, and the unfinished drink must not go on being drawn over it
		update(EMPTY_ID, SHARK);
		final BufferedImage after = frame(700);
		assertEquals("the native slot is not held back", 0, slots[0].opacity.get());
		assertEquals("the shark is untouched", 0, slots[1].opacity.get());
		assertTrue("the potion's ghost is drawn as it leaves", centre(after, 0) != 0);
		assertAllNative();
	}

	@Test
	public void aPotionMovedToAnotherSlotDuringTheDrinkLeavesBothSlotsNative() throws Exception
	{
		have(DOSE_4, SHARK);
		drink(0, DOSE_4, DOSE_3, SHARK);
		frame(20);
		frame(600);

		update(SHARK, DOSE_3);
		frame(700);
		assertEquals("the slot it left is not held back", 0, slots[0].opacity.get());

		frame(1000);
		assertAllNative();
	}

	@Test
	public void aPotionSwappedWithItsNeighbourDuringTheDrinkLeavesBothSlotsNative() throws Exception
	{
		have(DOSE_4, DOSE_4);
		drink(0, DOSE_4, DOSE_3, DOSE_4);
		frame(20);
		frame(600);

		update(DOSE_4, DOSE_3);
		frame(700);
		frame(1500);
		assertAllNative();
	}

	@Test
	public void theBankOpeningDuringTheDrinkRestoresTheNativeItemAndDoesNotCarryTheDrinkOver() throws Exception
	{
		have(DOSE_4, SHARK);
		drink(0, DOSE_4, DOSE_3, SHARK);
		final FakeSlot tabSlot = slots[0];
		frame(20);
		frame(500);
		assertEquals(255, tabSlot.opacity.get());

		open(InterfaceID.Bankside.ITEMS, Empty.SHOWN_ITEM, 0, false);
		final WidgetLoaded loaded = new WidgetLoaded();
		loaded.setGroupId(InterfaceID.BANKSIDE);
		plugin.onWidgetLoaded(loaded);

		final BufferedImage canvas = frame(600);
		assertEquals("the tab's slot is native again", 0, tabSlot.opacity.get());
		assertEquals("the bank's slot never took the drink", 0, slots[0].opacity.get());
		assertEquals(0, centre(canvas, 0));
		assertNative(frame(2500), 0, 1);
	}

	@Test
	public void theBankedSettingStopsADrinkThatIsStillRunning() throws Exception
	{
		have(DOSE_4);
		doReturn(false).when(config).animateWhileBanking();
		open(InterfaceID.Bankside.ITEMS, Empty.SHOWN_ITEM, 0, false);
		final WidgetLoaded loaded = new WidgetLoaded();
		loaded.setGroupId(InterfaceID.BANKSIDE);
		plugin.onWidgetLoaded(loaded);

		drink(0, DOSE_4, DOSE_3);
		frame(20);

		assertEquals("nothing is held back while banking is not animated", 0, slots[0].opacity.get());
		assertNative(frame(900), 0);
	}

	// Plugin off during the drink

	@Test
	public void switchingThePluginOffDuringTheDrinkRestoresTheNativeItemAtOnce() throws Exception
	{
		have(DOSE_4);
		drink(0, DOSE_4, DOSE_3);
		frame(20);
		assertEquals(255, slots[0].opacity.get());
		assertEquals(ORANGE, pixel(frame(900), 0, LOWER_ROW));

		plugin.shutDown();

		assertEquals("the native item is not left invisible for the rest of the long drink", 0, slots[0].opacity.get());
		assertEquals("and nothing is drawn over it", 0, centre(frame(1000), 0));
		assertNative(frame(2500), 0);
	}

	@Test
	public void switchingThePluginOffAndOnDuringTheDrinkDoesNotResumeIt() throws Exception
	{
		have(DOSE_4);
		drink(0, DOSE_4, DOSE_3);
		frame(20);
		frame(900);

		plugin.shutDown();
		plugin.startUp();

		assertEquals(0, slots[0].opacity.get());
		assertNative(frame(1000), 0);
		assertNative(frame(2500), 0);
	}

	@Test
	public void switchingThePluginOffAfterADrinkHasEndedChangesNothing() throws Exception
	{
		have(DOSE_4);
		drink(0, DOSE_4, DOSE_3);
		frame(20);
		assertAllNative();

		plugin.shutDown();

		assertEquals(0, slots[0].opacity.get());
	}
}
