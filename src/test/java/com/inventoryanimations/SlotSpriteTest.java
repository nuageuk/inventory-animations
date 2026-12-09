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

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class SlotSpriteTest
{
	private static final int RED = 0xFFFF0000;

	private static BufferedImage solid(int argb)
	{
		final BufferedImage image = new BufferedImage(36, 32, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < image.getHeight(); y++)
		{
			for (int x = 0; x < image.getWidth(); x++)
			{
				image.setRGB(x, y, argb);
			}
		}
		return image;
	}

	private final BufferedImage canvas = new BufferedImage(50, 40, BufferedImage.TYPE_INT_ARGB);
	private final Graphics2D graphics = canvas.createGraphics();

	@Test
	public void drawsOnGraphicsWithNoInterpolationHintSet()
	{
		// The client's graphics carry no interpolation hint, which cannot be set back once changed
		assertNull(graphics.getRenderingHint(RenderingHints.KEY_INTERPOLATION));

		SlotSprite.draw(graphics, solid(RED), new Rectangle(0, 0, 36, 32), 1f, 1f);

		assertEquals(RED, canvas.getRGB(18, 16));
	}

	@Test
	public void leavesAnAbsentInterpolationHintAbsent()
	{
		SlotSprite.draw(graphics, solid(RED), new Rectangle(0, 0, 36, 32), 0.5f, 0.5f);

		assertNull(graphics.getRenderingHint(RenderingHints.KEY_INTERPOLATION));
	}

	@Test
	public void leavesEveryGraphicsSettingAsItFoundThem()
	{
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		graphics.setComposite(AlphaComposite.SrcOver.derive(0.25f));
		graphics.setColor(Color.GREEN);
		graphics.setClip(new Rectangle(2, 2, 40, 30));
		graphics.translate(1, 1);
		final RenderingHints hints = (RenderingHints) graphics.getRenderingHints().clone();
		final AffineTransform transform = graphics.getTransform();
		final Rectangle clip = graphics.getClipBounds();

		SlotSprite.draw(graphics, solid(RED), new Rectangle(0, 0, 36, 32), 0.5f, 0.5f);

		assertEquals(hints, graphics.getRenderingHints());
		assertEquals(AlphaComposite.SrcOver.derive(0.25f), graphics.getComposite());
		assertEquals(Color.GREEN, graphics.getColor());
		assertEquals(clip, graphics.getClipBounds());
		assertEquals(transform, graphics.getTransform());
	}

	@Test
	public void drawsTheImageCentredAtTheGivenScale()
	{
		SlotSprite.draw(graphics, solid(RED), new Rectangle(0, 0, 36, 32), 0.5f, 1f);

		// 36x32 at half size is 18x16, which sits 9 and 8 pixels in from the bounds
		assertEquals(RED, canvas.getRGB(9, 8));
		assertEquals(RED, canvas.getRGB(26, 23));
		assertEquals(0, canvas.getRGB(8, 8));
		assertEquals(0, canvas.getRGB(27, 24));
	}

	@Test
	public void disposesItsCopyOfTheGraphicsOnceDrawn()
	{
		final Graphics2D own = mock(Graphics2D.class);
		final Graphics2D copy = mock(Graphics2D.class);
		when(own.create()).thenReturn(copy);

		SlotSprite.draw(own, solid(RED), new Rectangle(0, 0, 36, 32), 1f, 1f);

		verify(copy).dispose();
	}

	@Test
	public void disposesItsCopyOfTheGraphicsWhenDrawingFails()
	{
		final Graphics2D own = mock(Graphics2D.class);
		final Graphics2D copy = mock(Graphics2D.class);
		when(own.create()).thenReturn(copy);
		final IllegalStateException failure = new IllegalStateException("draw failed");
		doThrow(failure).when(copy).drawImage(any(BufferedImage.class), anyInt(), anyInt(), anyInt(), anyInt(), isNull());

		try
		{
			SlotSprite.draw(own, solid(RED), new Rectangle(0, 0, 36, 32), 0.5f, 1f);
			fail("a failure to draw is not hidden");
		}
		catch (IllegalStateException e)
		{
			assertEquals(failure, e);
		}

		verify(copy).dispose();
	}

	@Test
	public void asksForBilinearInterpolationOnItsCopyOnly()
	{
		final Graphics2D own = mock(Graphics2D.class);
		final Graphics2D copy = mock(Graphics2D.class);
		when(own.create()).thenReturn(copy);

		SlotSprite.draw(own, solid(RED), new Rectangle(0, 0, 36, 32), 0.5f, 1f);

		verify(copy).setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		verify(own, org.mockito.Mockito.never()).setRenderingHint(any(RenderingHints.Key.class), any());
	}

	@Test
	public void aShrunkenSpriteIsSmoothedNotSampled()
	{
		// Alternating black and white columns. Nearest neighbour would keep only pure black or white; smoothing averages neighbours into grey.
		final BufferedImage stripes = new BufferedImage(36, 32, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < stripes.getHeight(); y++)
		{
			for (int x = 0; x < stripes.getWidth(); x++)
			{
				stripes.setRGB(x, y, x % 2 == 0 ? 0xFF000000 : 0xFFFFFFFF);
			}
		}

		SlotSprite.draw(graphics, stripes, new Rectangle(0, 0, 36, 32), 0.5f, 1f);

		int grey = 0;
		for (int x = 9; x < 27; x++)
		{
			final int red = (canvas.getRGB(x, 16) >> 16) & 0xFF;
			if (red > 0x20 && red < 0xDF)
			{
				grey++;
			}
		}
		assertNotEquals("some of the pixels are an average of two stripes", 0, grey);
	}
}
