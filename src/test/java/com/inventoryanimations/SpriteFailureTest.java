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
import net.runelite.api.widgets.Widget;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * What the animations do when the client gives no sprite, or fails to build one. An animation that cannot draw its sprite
 * must leave the native item showing, and a ghost that cannot be drawn must be skipped without disturbing any other.
 * Failures are not swallowed: they reach RuneLite, which logs them, and the plugin is left in a state it recovers from.
 */
public class SpriteFailureTest extends PluginHarness
{
	private static BufferedImage blank()
	{
		return new BufferedImage(36, 32, BufferedImage.TYPE_INT_ARGB);
	}

	private void noSpriteFor(int itemId)
	{
		when(sprites.create(eq(itemId), anyInt())).thenReturn(null);
	}

	private void failsFor(int itemId, RuntimeException failure)
	{
		when(sprites.create(eq(itemId), anyInt())).thenThrow(failure);
	}

	@Test
	public void theHarnessSpritesDoAnimateWhenTheyAreAvailable() throws Exception
	{
		have(PIE);
		click("Eat", 0, PIE);
		tick++;
		update(HALF_PIE);

		assertTouched(0);
	}

	// What the client gives back when it has nothing

	@Test
	public void aConsumptionWithoutTheNewSpriteLeavesTheNativeItemShowing() throws Exception
	{
		have(PIE);
		noSpriteFor(HALF_PIE);
		click("Eat", 0, PIE);
		tick++;
		update(HALF_PIE);

		assertNative(frame(0), 0);
		assertNative(frame(60), 0);
		assertNative(frame(1000), 0);
	}

	@Test
	public void aConsumptionWithoutThePreviousSpriteLeavesTheNativeItemShowing() throws Exception
	{
		have(PIE);
		noSpriteFor(PIE);
		click("Eat", 0, PIE);
		tick++;
		update(HALF_PIE);

		assertNative(frame(0), 0);
		assertNative(frame(60), 0);
		assertNative(frame(1000), 0);
	}

	@Test
	public void aNewItemWithoutASpriteIsNeverHeldInvisible() throws Exception
	{
		have();
		noSpriteFor(SHARK);
		update(SHARK);

		// Without a sprite the item only fades in natively, which is not held invisible, and nothing is drawn over it
		assertEquals(0, centre(frame(0), 0));
		assertEquals(0, centre(frame(60), 0));
		assertNative(frame(1000), 0);
	}

	@Test
	public void aSpriteWithNothingToDrawLeavesTheNativeItemShowing() throws Exception
	{
		have();
		when(sprites.create(eq(SHARK), anyInt())).thenReturn(blank());
		update(SHARK);

		assertEquals(0, centre(frame(0), 0));
		assertNative(frame(1000), 0);
	}

	@Test
	public void theScaleInOverlayTakesNoSpriteAndABlankOneAlikeForNothingToDraw()
	{
		when(sprites.create(1, 1)).thenReturn(null);
		when(sprites.create(2, 1)).thenReturn(blank());
		final BufferedImage drawn = sprite(PIE);
		when(sprites.create(3, 1)).thenReturn(drawn);

		assertNull(scaleIn.sprite(1, 1));
		assertNull(scaleIn.sprite(2, 1));
		assertSame(drawn, scaleIn.sprite(3, 1));
	}

	@Test
	public void aGhostWithoutASpriteDrawsNothingAndEndsOnTime() throws Exception
	{
		have(SHARK);
		noSpriteFor(SHARK);
		update();

		assertNative(frame(0), 0);
		assertNative(frame(30), 0);
		assertNative(frame(1000), 0);
		// Built once, however many frames it was due to be drawn for
		verify(sprites, times(1)).create(eq(SHARK), anyInt());
	}

	@Test
	public void aGhostWithoutASpriteDoesNotAffectTheGhostsNextToIt() throws Exception
	{
		have(SHARK, PIE);
		noSpriteFor(SHARK);
		update();

		final BufferedImage canvas = frame(30);

		assertEquals("the ghost that cannot be drawn leaves its slot empty", 0, centre(canvas, 0));
		assertTrue("the other ghost is drawn", centre(canvas, 1) != 0);
		assertNative(frame(1000), 0, 1);
	}

	// What happens when the client fails

	@Test
	public void aFailureBuildingTheSpriteOfAConsumptionIsNotHiddenAndLeavesTheNativeItemShowing() throws Exception
	{
		have(PIE);
		final IllegalStateException failure = new IllegalStateException("sprite failed");
		failsFor(HALF_PIE, failure);
		click("Eat", 0, PIE);
		tick++;

		try
		{
			update(HALF_PIE);
			fail("the failure is not swallowed");
		}
		catch (IllegalStateException e)
		{
			assertSame(failure, e);
		}

		assertEquals("the native item was never held back", 0, slots[0].opacity.get());
		// The client goes on drawing frames, and nothing then hides the item or draws over it
		assertNative(frame(0), 0);
		assertNative(frame(60), 0);
		assertNative(frame(1000), 0);
		redraw();
		assertNative(frame(1000), 0);
	}

	@Test
	public void aFailureBuildingTheSpriteOfANewItemLeavesTheSlotNative() throws Exception
	{
		have();
		failsFor(SHARK, new IllegalStateException("sprite failed"));

		try
		{
			update(SHARK);
			fail("the failure is not swallowed");
		}
		catch (IllegalStateException expected)
		{
			// reaches the caller
		}

		assertNative(frame(0), 0);
		assertNative(frame(1000), 0);
	}

	@Test
	public void aFailureBuildingAGhostIsNotHiddenAndIsNotRepeatedEveryFrame() throws Exception
	{
		have(SHARK, PIE);
		final IllegalStateException failure = new IllegalStateException("sprite failed");
		failsFor(SHARK, failure);
		update();

		try
		{
			frame(0);
			fail("the failure is not swallowed");
		}
		catch (IllegalStateException e)
		{
			assertSame(failure, e);
		}

		// The same failure is not raised again on every following frame, and the other ghost is still drawn
		assertNotNull(frame(10));
		assertNative(frame(1000), 0, 1);
		verify(sprites, times(1)).create(eq(SHARK), anyInt());
	}
}
