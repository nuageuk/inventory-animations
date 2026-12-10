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
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class SpriteBlendTest
{
	private static final int RED = 0xFFFF0000;
	private static final int BLUE = 0xFF0000FF;

	private static BufferedImage solid(int width, int height, int argb)
	{
		final BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < height; y++)
		{
			for (int x = 0; x < width; x++)
			{
				image.setRGB(x, y, argb);
			}
		}
		return image;
	}

	@Test
	public void theEndsAreTheTwoSpritesExactly()
	{
		final BufferedImage from = solid(4, 4, 0x80336699);
		from.setRGB(1, 1, 0);
		final BufferedImage to = solid(4, 4, 0xFFABCDEF);
		to.setRGB(2, 2, 0x01FEDCBA);
		final SpriteBlend blend = new SpriteBlend(from, to, false);

		final BufferedImage start = blend.at(0f);
		for (int y = 0; y < 4; y++)
		{
			for (int x = 0; x < 4; x++)
			{
				assertEquals(from.getRGB(x, y), start.getRGB(x, y));
			}
		}

		final BufferedImage end = blend.at(1f);
		for (int y = 0; y < 4; y++)
		{
			for (int x = 0; x < 4; x++)
			{
				assertEquals(to.getRGB(x, y), end.getRGB(x, y));
			}
		}
	}

	@Test
	public void twoOpaquePixelsStayOpaqueThroughout()
	{
		final SpriteBlend blend = new SpriteBlend(solid(2, 2, RED), solid(2, 2, BLUE), false);

		for (float t = 0f; t <= 1f; t += 0.125f)
		{
			assertEquals("alpha at " + t, 0xFF, blend.at(t).getRGB(0, 0) >>> 24);
		}
		// Half way is an even mix of the two colours, rather than one drawn over the other
		assertEquals(0xFF800080, blend.at(0.5f).getRGB(0, 0));
	}

	@Test
	public void aTransparentPixelFadesInWithItsColourIntactRatherThanDarkened()
	{
		final SpriteBlend blend = new SpriteBlend(solid(1, 1, 0), solid(1, 1, RED), false);

		final int pixel = blend.at(0.5f).getRGB(0, 0);

		assertEquals(0x80, pixel >>> 24);
		assertEquals("red is not darkened by the black of the transparent pixel", 0xFF, pixel >> 16 & 0xFF);
		assertEquals(0, pixel >> 8 & 0xFF);
		assertEquals(0, pixel & 0xFF);
	}

	@Test
	public void spritesOfDifferentSizesStayCentredOnTheSamePoint()
	{
		final SpriteBlend blend = new SpriteBlend(solid(2, 2, RED), solid(6, 4, BLUE), false);

		final BufferedImage start = blend.at(0f);
		assertEquals(6, start.getWidth());
		assertEquals(4, start.getHeight());
		assertEquals(RED, start.getRGB(2, 1));
		assertEquals(RED, start.getRGB(3, 2));
		assertEquals(0, start.getRGB(0, 0));
		assertEquals(BLUE, blend.at(1f).getRGB(0, 0));
	}

	@Test
	public void theResultIsReusedBetweenFrames()
	{
		final SpriteBlend blend = new SpriteBlend(solid(2, 2, RED), solid(2, 2, BLUE), false);

		assertSame(blend.at(0.25f), blend.at(0.75f));
	}

	private static final int GLASS = 0xFFCCCCCC;

	/** A bottle 4 wide and 12 tall whose liquid fills the rows from the given one down. */
	private static BufferedImage bottle(int liquidTop)
	{
		final BufferedImage image = new BufferedImage(4, 12, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 12; y++)
		{
			for (int x = 0; x < 4; x++)
			{
				image.setRGB(x, y, y >= liquidTop ? BLUE : GLASS);
			}
		}
		return image;
	}

	@Test
	public void aDrainingLiquidChangesTopToBottomAndLeavesTheRestStill()
	{
		final SpriteBlend blend = new SpriteBlend(bottle(4), bottle(8), true);

		for (float t : new float[]{0.2f, 0.5f, 0.8f})
		{
			final BufferedImage frame = blend.at(t);
			assertEquals("glass above the liquid is still", GLASS, frame.getRGB(1, 0));
			assertEquals("liquid that stays is still", BLUE, frame.getRGB(1, 11));
		}
		// The change reaches the top changed row before the bottom one, which has not begun while the top has finished
		final BufferedImage frame = blend.at(0.5f);
		final int top = frame.getRGB(1, 4);
		final int bottom = frame.getRGB(1, 7);
		assertTrue("top row has changed more", (top & 0xFF) < (bottom & 0xFF));
		assertEquals("the ends are exact", bottle(4).getRGB(1, 5), blend.at(0f).getRGB(1, 5));
		assertEquals(bottle(8).getRGB(1, 5), blend.at(1f).getRGB(1, 5));
		assertEquals(bottle(8).getRGB(1, 7), blend.at(1f).getRGB(1, 7));
	}

	@Test
	public void aSpriteIsOnlyDrainedWhereThatIsAllowed()
	{
		final SpriteBlend blend = new SpriteBlend(bottle(4), bottle(8), false);
		final BufferedImage frame = blend.at(0.5f);

		assertEquals("every changed row is at the same stage", frame.getRGB(1, 4), frame.getRGB(1, 7));
	}

	@Test
	public void aSpriteThatMostlyChangesIsCrossfadedAsAWhole()
	{
		final SpriteBlend blend = new SpriteBlend(bottle(1), bottle(11), true);
		final BufferedImage frame = blend.at(0.5f);

		assertEquals(frame.getRGB(1, 1), frame.getRGB(1, 10));
	}

	/** GLASS with one level less blue, which is next to no difference. */
	private static final int FAINT = 0xFFCCCCCB;

	/**
	 * A sprite 4 wide and 20 tall, and what it changes to: rows 4 to 9 barely differ, rows 10 and 11 differ
	 * strongly and the rest not at all.
	 */
	private static BufferedImage[] unevenDrain()
	{
		final BufferedImage from = solid(4, 20, GLASS);
		final BufferedImage to = solid(4, 20, GLASS);
		for (int x = 0; x < 4; x++)
		{
			for (int y = 4; y < 10; y++)
			{
				to.setRGB(x, y, FAINT);
			}
			from.setRGB(x, 10, BLUE);
			from.setRGB(x, 11, BLUE);
		}
		return new BufferedImage[]{from, to};
	}

	private static void assertSameImage(String message, BufferedImage expected, BufferedImage actual)
	{
		for (int y = 0; y < expected.getHeight(); y++)
		{
			for (int x = 0; x < expected.getWidth(); x++)
			{
				assertEquals(message + " at " + x + "," + y, expected.getRGB(x, y), actual.getRGB(x, y));
			}
		}
	}

	@Test
	public void aDrainPassesQuicklyOverRowsThatBarelyDiffer()
	{
		final BufferedImage[] sprites = unevenDrain();
		final SpriteBlend blend = new SpriteBlend(sprites[0], sprites[1], true);

		// Counted by row alone, the front would not have reached row 10 until more than half way through
		assertTrue("the level is already moving", (blend.at(0.4f).getRGB(1, 10) & 0xFF) < 0xE6);
		assertTrue("the row below follows it", (blend.at(0.4f).getRGB(1, 11) & 0xFF) > (blend.at(0.4f).getRGB(1, 10) & 0xFF));
		// And it is still on its way late on, rather than over early
		assertTrue("the last row is not finished", (blend.at(0.8f).getRGB(1, 11) & 0xFF) > (GLASS & 0xFF));
	}

	@Test
	public void aDrainStartsAndEndsOnTheTwoSpritesExactly()
	{
		final BufferedImage[] sprites = unevenDrain();
		sprites[0].setRGB(0, 12, 0x80336699);
		sprites[1].setRGB(0, 12, 0);
		sprites[0].setRGB(1, 12, 0);
		sprites[1].setRGB(1, 12, 0x01FF0000);
		sprites[0].setRGB(2, 13, 0xFF302020);
		sprites[1].setRGB(2, 13, 0x40ABCDEF);
		final SpriteBlend blend = new SpriteBlend(sprites[0], sprites[1], true);

		assertSameImage("start", sprites[0], blend.at(0f));
		assertSameImage("end", sprites[1], blend.at(1f));
		assertSameImage("start again", sprites[0], blend.at(0f));
	}

	@Test
	public void aDrainOnlyMovesForwardsAndFromTheTop()
	{
		final BufferedImage[] sprites = unevenDrain();
		final SpriteBlend blend = new SpriteBlend(sprites[0], sprites[1], true);

		int[] previous = {0xFF, 0xFF};
		for (int step = 0; step <= 200; step++)
		{
			final BufferedImage frame = blend.at(step / 200f);
			// Blue falls from 255 to 204 in both rows
			final int[] blue = {frame.getRGB(1, 10) & 0xFF, frame.getRGB(1, 11) & 0xFF};
			assertTrue("row 10 went back at " + step, blue[0] <= previous[0]);
			assertTrue("row 11 went back at " + step, blue[1] <= previous[1]);
			assertTrue("row 11 overtook row 10 at " + step, blue[0] <= blue[1]);
			assertEquals("a row that does not differ stays", GLASS, frame.getRGB(1, 12));
			previous = blue;
		}
	}

	@Test
	public void aCrossfadeTakesNoAccountOfHowMuchEachRowDiffers()
	{
		final BufferedImage[] sprites = unevenDrain();
		final SpriteBlend notAllowed = new SpriteBlend(sprites[0], sprites[1], false);
		final SpriteBlend mostlyChanged = new SpriteBlend(solid(4, 4, BLUE), solid(4, 4, GLASS), true);

		// A quarter of the way from BLUE to GLASS
		assertEquals(0xFF3333F2, notAllowed.at(0.25f).getRGB(1, 10));
		assertEquals(0xFF3333F2, notAllowed.at(0.25f).getRGB(1, 11));
		assertEquals(0xFF3333F2, mostlyChanged.at(0.25f).getRGB(1, 0));
		assertEquals(0xFF3333F2, mostlyChanged.at(0.25f).getRGB(1, 3));
	}
}
