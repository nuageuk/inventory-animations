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

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class EasingTest
{
	private static final float DELTA = 0.0001f;

	@Test
	public void everyEasingStartsAtZeroAndEndsAtOne()
	{
		for (Easing easing : Easing.values())
		{
			assertEquals(easing.name(), 0f, easing.apply(0f), DELTA);
			assertEquals(easing.name(), 1f, easing.apply(1f), DELTA);
		}
	}

	@Test
	public void linearIsUnchanged()
	{
		assertEquals(0.25f, Easing.LINEAR.apply(0.25f), DELTA);
		assertEquals(0.5f, Easing.LINEAR.apply(0.5f), DELTA);
	}

	@Test
	public void easeInCubicStartsSlowly()
	{
		assertEquals(0.125f, Easing.EASE_IN_CUBIC.apply(0.5f), DELTA);
		assertEquals(0.015625f, Easing.EASE_IN_CUBIC.apply(0.25f), DELTA);
	}

	@Test
	public void easeOutCubicStartsQuickly()
	{
		assertEquals(0.875f, Easing.EASE_OUT_CUBIC.apply(0.5f), DELTA);
		assertEquals(0.578125f, Easing.EASE_OUT_CUBIC.apply(0.25f), DELTA);
	}

	@Test
	public void easeInOutCubicIsSymmetricAboutTheMidpoint()
	{
		assertEquals(0.5f, Easing.EASE_IN_OUT_CUBIC.apply(0.5f), DELTA);
		assertEquals(0.0625f, Easing.EASE_IN_OUT_CUBIC.apply(0.25f), DELTA);
		assertEquals(0.9375f, Easing.EASE_IN_OUT_CUBIC.apply(0.75f), DELTA);
	}

	@Test
	public void everyEasingNeverDecreases()
	{
		for (Easing easing : Easing.values())
		{
			float previous = easing.apply(0f);
			for (int i = 1; i <= 1000; i++)
			{
				final float current = easing.apply(i / 1000f);
				assertTrue(easing.name() + " at " + i, current >= previous);
				previous = current;
			}
		}
	}

	@Test
	public void progressOutsideTheRangeIsClamped()
	{
		for (Easing easing : Easing.values())
		{
			assertEquals(easing.name(), 0f, easing.apply(-0.5f), DELTA);
			assertEquals(easing.name(), 0f, easing.apply(-100f), DELTA);
			assertEquals(easing.name(), 1f, easing.apply(1.5f), DELTA);
			assertEquals(easing.name(), 1f, easing.apply(100f), DELTA);
		}
	}

	@Test
	public void displaysReadableNames()
	{
		assertEquals("Ease-out cubic", Easing.EASE_OUT_CUBIC.toString());
	}
}
