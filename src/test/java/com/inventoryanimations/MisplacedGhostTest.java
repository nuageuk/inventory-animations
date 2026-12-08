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

import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * An item can leave the inventory by a different slot from the one the container reports, when the client has already moved it
 * on screen and the move and the removal reach the plugin in one update. The leaving ghost belongs where the player saw the item.
 */
public class MisplacedGhostTest extends PluginHarness
{
	private static final int WHITE = 0xFFFFFFFF;

	private void assertGhostAt(BufferedImage canvas, int slot)
	{
		assertEquals("the ghost is drawn in slot " + slot, WHITE, centre(canvas, slot));
	}

	private void assertNoGhostAnywhere(BufferedImage canvas)
	{
		for (int slot = 0; slot < slots.length; slot++)
		{
			assertEquals("nothing is drawn in slot " + slot, 0, centre(canvas, slot));
		}
	}

	@Test
	public void anItemMovedAndRemovedInOneUpdateLeavesFromWhereItWasSeen() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		// The player dragged the sword from slot 3 to slot 6, and then equipped it, before the server's one update
		display(3, EMPTY_ID);
		display(6, SWORD);
		update();

		final BufferedImage canvas = frame(20);
		assertGhostAt(canvas, 6);
		assertEquals("nothing is left behind at the slot the container reported", 0, centre(canvas, 3));
		assertNative(frame(2000), 0, 1, 2, 3, 4, 5, 6, 7);
	}

	@Test
	public void anItemDroppedAfterBeingMovedLeavesFromWhereItWasSeen() throws Exception
	{
		// A drop or a deposit changes the container exactly as equipping does
		have(PIE, EMPTY_ID, EMPTY_ID, SWORD);
		display(3, EMPTY_ID);
		display(7, SWORD);
		update(PIE);

		final BufferedImage canvas = frame(20);
		assertGhostAt(canvas, 7);
		assertEquals(0, centre(canvas, 3));
		assertEquals("the pie is untouched", 0, slots[0].opacity.get());
	}

	@Test
	public void anItemEatenWholeAfterBeingMovedLeavesFromWhereItWasSeen() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, PIE);
		display(3, EMPTY_ID);
		display(6, PIE);
		click("Eat", 6, PIE);
		tick++;
		update();

		final BufferedImage canvas = frame(20);
		assertEquals("the pie leaves where it was", 0xFFFF0000, centre(canvas, 6));
		assertEquals(0, centre(canvas, 3));
	}

	@Test
	public void anOrdinaryRemovalStillLeavesFromItsOwnSlot() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		update();

		assertGhostAt(frame(20), 3);
	}

	@Test
	public void aMoveInOneUpdateThenARemovalInTheNextLeavesFromTheMovedSlot() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		update(EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		frame(2000);
		update();

		final BufferedImage canvas = frame(20);
		assertGhostAt(canvas, 6);
		assertEquals(0, centre(canvas, 3));
	}

	@Test
	public void aSlotThatHasNotBeenRedrawnStillShowingTheItemKeepsItsGhostThere() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		// The slot has not been redrawn: it still shows the sword, so the ghost waits for it to clear and does not look elsewhere
		display(6, SWORD);
		update();

		assertGhostAt(frame(20), 3);
	}

	@Test
	public void ofTwoIdenticalItemsTheOneSeenAtTheNewSlotIsTheOneThatLeaves() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD, EMPTY_ID, SWORD);
		display(3, EMPTY_ID);
		display(6, SWORD);
		update(EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);

		final BufferedImage canvas = frame(20);
		assertGhostAt(canvas, 6);
		assertEquals("the sword that stayed is not covered", 0, centre(canvas, 5));
	}

	@Test
	public void whenSeveralSlotsCouldHaveHeldTheItemNoGhostIsDrawn() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		display(3, EMPTY_ID);
		display(6, SWORD);
		display(7, SWORD);
		update();

		assertNoGhostAnywhere(frame(20));
		assertNative(frame(2000), 0, 1, 2, 3, 4, 5, 6, 7);
	}

	@Test
	public void whenNoSlotShowsTheItemTheGhostStaysWhereTheContainerPutIt() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		display(3, EMPTY_ID);
		update();

		assertGhostAt(frame(20), 3);
	}

	@Test
	public void aSwapThenARemovalOfOneOfThemDrawsNoMisplacedGhost() throws Exception
	{
		have(PIE, SWORD);
		// The pie and the sword swapped on screen, then the pie was equipped: the container only shows the sword now at slot 0
		display(0, SWORD);
		display(1, PIE);
		update(SWORD);

		final BufferedImage canvas = frame(20);
		assertNotEquals("no ghost of the sword over the pie's old slot", WHITE, centre(canvas, 1));
		assertNative(frame(2000), 0, 1, 2, 3, 4, 5, 6, 7);
	}

	@Test
	public void aGhostMovedToAnotherSlotIsReplacedByAnItemArrivingThere() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		display(3, EMPTY_ID);
		display(6, SWORD);
		update();
		frame(20);

		update(EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, SHARK);
		final BufferedImage canvas = frame(20);
		assertNotEquals("the sword ghost is gone from slot 6", WHITE, centre(canvas, 6));
		assertNative(frame(2000), 0, 1, 2, 3, 4, 5, 6, 7);
	}

	@Test
	public void aMovedRemovalAndAMealEatenInTheSameTickBothAnimate() throws Exception
	{
		have(PIE, EMPTY_ID, EMPTY_ID, SWORD);
		display(3, EMPTY_ID);
		display(6, SWORD);
		click("Eat", 0, PIE);
		tick++;
		update(HALF_PIE);

		assertTouched(0);
		final BufferedImage canvas = frame(70);
		assertTrue("the pie blends in its own slot", blue(centre(canvas, 0)) > 40 && red(centre(canvas, 0)) > 40);
		assertGhostAt(canvas, 6);
		assertNative(frame(2000), 0, 1, 2, 3, 4, 5, 6, 7);
	}

	@Test
	public void anItemMovedAndEquippedOverAWornOneIsReplacedInPlaceWithNoGhost() throws Exception
	{
		// Equipping swaps the worn item into the slot the clicked one was in, so on screen the item is replaced where it was moved to
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		display(3, EMPTY_ID);
		display(6, SWORD);
		click("Wear", 6, SWORD);
		update(EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, SHARK);

		final BufferedImage canvas = frame(20);
		assertEquals("no ghost at the slot the container reported", 0, centre(canvas, 3));
		assertNotEquals("no sword ghost over the item that arrived", WHITE, centre(canvas, 6));
		assertNative(frame(2000), 0, 1, 2, 3, 4, 5, 6, 7);
	}

	@Test
	public void theSameWhenTheClientHasNotYetRedrawnTheMove() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		click("Wear", 6, SWORD);
		update(EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, SHARK);

		final BufferedImage canvas = frame(20);
		assertEquals("the widget still showed the sword at slot 3, but the click shows it was at slot 6", 0, centre(canvas, 3));
		assertNotEquals(WHITE, centre(canvas, 6));
	}

	@Test
	public void withoutAClickAnItemSeenWhereAnotherArrivedHasNoGhostEither() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		display(3, EMPTY_ID);
		display(6, SWORD);
		update(EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, SHARK);

		assertEquals(0, centre(frame(20), 3));
	}

	@Test
	public void aClickShowsWhereAnItemWasMovedWhenNothingArrivesThere() throws Exception
	{
		// Equipping into an empty worn slot, before the client has redrawn the move
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		click("Wear", 6, SWORD);
		update();

		final BufferedImage canvas = frame(20);
		assertGhostAt(canvas, 6);
		assertEquals(0, centre(canvas, 3));
	}

	@Test
	public void aClickOnTheSlotTheItemLeftFromChangesNothing() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		click("Wear", 3, SWORD);
		update();

		assertGhostAt(frame(20), 3);
	}

	@Test
	public void aClickTooLongAgoIsNotEvidence() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		click("Wear", 6, SWORD);
		tick += 3;
		update();

		assertGhostAt(frame(20), 3);
	}

	@Test
	public void aClickOnAnotherItemIsNotEvidence() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD, EMPTY_ID, EMPTY_ID, PIE);
		click("Wear", 6, PIE);
		update(EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, PIE);

		assertGhostAt(frame(20), 3);
	}

	@Test
	public void aClickOnAnIdenticalItemThatStayedIsNotEvidence() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD, EMPTY_ID, EMPTY_ID, SWORD);
		click("Wear", 6, SWORD);
		update(EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);

		assertGhostAt(frame(20), 3);
		assertEquals("the sword that stayed is not covered", 0, centre(frame(20), 6));
	}

	@Test
	public void anItemMovedToALowerSlotAndEquippedOverAWornOneLeavesNoGhostEither() throws Exception
	{
		// As in the logs, where the slot that gains the displaced item comes before the slot the container emptied
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		click("Wear", 3, SWORD);
		update(EMPTY_ID, EMPTY_ID, EMPTY_ID, SHARK);

		final BufferedImage canvas = frame(20);
		assertEquals("no ghost at the slot the container emptied", 0, centre(canvas, 6));
		assertNotEquals("no sword ghost over the item that arrived", WHITE, centre(canvas, 3));
	}

	@Test
	public void withoutAClickAnItemSeenAtALowerSlotWhereAnotherArrivedHasNoGhostEither() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		display(6, EMPTY_ID);
		display(3, SWORD);
		update(EMPTY_ID, EMPTY_ID, EMPTY_ID, SHARK);

		final BufferedImage canvas = frame(20);
		assertEquals(0, centre(canvas, 6));
		assertNotEquals(WHITE, centre(canvas, 3));
	}

	@Test
	public void noGhostFlashesOverTheSlotThatGainsTheDisplacedItemBeforeItIsRedrawn() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		click("Wear", 6, SWORD);
		announce(EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, SHARK);

		// Nothing has been redrawn yet, so slot 6 still reads empty, and a ghost registered there would show at once
		assertEquals(0, centre(frame(5), 6));
		redraw();
		assertNotEquals(WHITE, centre(frame(10), 6));
		assertEquals(0, centre(frame(10), 3));
	}

	@Test
	public void noGhostFlashesOverALowerSlotThatGainsTheDisplacedItemBeforeItIsRedrawn() throws Exception
	{
		// The slot that gains the item comes before the one the container emptied, so nothing later clears a ghost put there
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		click("Wear", 3, SWORD);
		announce(EMPTY_ID, EMPTY_ID, EMPTY_ID, SHARK);

		assertEquals(0, centre(frame(5), 3));
		assertEquals(0, centre(frame(5), 6));
		redraw();
		assertNotEquals(WHITE, centre(frame(10), 3));
	}

	@Test
	public void noGhostFlashesOverALowerSlotWhereTheItemWasSeenAndAnotherArrivedBeforeItIsRedrawn() throws Exception
	{
		have(EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, EMPTY_ID, SWORD);
		display(6, EMPTY_ID);
		display(3, SWORD);
		announce(EMPTY_ID, EMPTY_ID, EMPTY_ID, SHARK);
		// The widget at slot 3 has not yet been redrawn to show the arrival, and reads empty
		display(3, EMPTY_ID);

		assertEquals(0, centre(frame(5), 3));
		redraw();
		assertNotEquals(WHITE, centre(frame(10), 3));
	}
}
