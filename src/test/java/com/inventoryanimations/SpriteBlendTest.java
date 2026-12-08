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
		final SpriteBlend blend = new SpriteBlend(from, to);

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
		final SpriteBlend blend = new SpriteBlend(solid(2, 2, RED), solid(2, 2, BLUE));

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
		final SpriteBlend blend = new SpriteBlend(solid(1, 1, 0), solid(1, 1, RED));

		final int pixel = blend.at(0.5f).getRGB(0, 0);

		assertEquals(0x80, pixel >>> 24);
		assertEquals("red is not darkened by the black of the transparent pixel", 0xFF, pixel >> 16 & 0xFF);
		assertEquals(0, pixel >> 8 & 0xFF);
		assertEquals(0, pixel & 0xFF);
	}

	@Test
	public void spritesOfDifferentSizesStayCentredOnTheSamePoint()
	{
		final SpriteBlend blend = new SpriteBlend(solid(2, 2, RED), solid(6, 4, BLUE));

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
		final SpriteBlend blend = new SpriteBlend(solid(2, 2, RED), solid(2, 2, BLUE));

		assertSame(blend.at(0.25f), blend.at(0.75f));
	}
}
