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

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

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

	@Test
	public void drawsOnGraphicsWithNoInterpolationHintSet()
	{
		final BufferedImage canvas = new BufferedImage(50, 40, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = canvas.createGraphics();

		// The client's graphics carry no interpolation hint, and restoring "no hint" is not a valid setting
		SlotSprite.draw(graphics, solid(RED), new Rectangle(0, 0, 36, 32), 1f, 1f);

		assertEquals(RED, canvas.getRGB(18, 16));
	}

	@Test
	public void leavesTheGraphicsAsItFoundThem()
	{
		final BufferedImage canvas = new BufferedImage(50, 40, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = canvas.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		final Object composite = graphics.getComposite();

		SlotSprite.draw(graphics, solid(RED), new Rectangle(0, 0, 36, 32), 0.5f, 0.5f);

		assertEquals(RenderingHints.VALUE_INTERPOLATION_BICUBIC, graphics.getRenderingHint(RenderingHints.KEY_INTERPOLATION));
		assertEquals(composite, graphics.getComposite());
	}
}
