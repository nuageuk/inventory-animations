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
import static org.junit.Assert.assertNull;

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
}
