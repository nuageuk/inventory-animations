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

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.Overlay;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class InventoryScaleInOverlayTest
{
	private static final int RED = 0xFFFF0000;
	private static final int BLUE = 0xFF0000FF;

	private final InventoryScaleInOverlay overlay = new InventoryScaleInOverlay(mock(ItemManager.class));
	private final BufferedImage canvas = new BufferedImage(300, 40, BufferedImage.TYPE_INT_ARGB);
	private final Graphics2D graphics = canvas.createGraphics();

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

	/** A slot widget at the given index, drawn left to right across the canvas. */
	private static Widget slot(int index, int x)
	{
		final Widget widget = mock(Widget.class);
		when(widget.getIndex()).thenReturn(index);
		when(widget.getBounds()).thenReturn(new Rectangle(x, 4, 36, 32));
		return widget;
	}

	@Test
	public void isDrawnAfterBothInventoryInterfaces()
	{
		final Overlay expected = new Overlay()
		{
			{
				drawAfterInterface(InterfaceID.INVENTORY);
				drawAfterInterface(InterfaceID.BANKSIDE);
			}

			@Override
			public Dimension render(Graphics2D graphics)
			{
				return null;
			}
		};

		assertEquals(expected.getDrawHooks(), overlay.getDrawHooks());
	}

	@Test
	public void drawsEverySlotWhenSeveralAreAnimatingAtOnce()
	{
		overlay.show(slot(12, 10), solid(RED), 0.9f, 1f);
		overlay.show(slot(14, 110), solid(BLUE), 0.9f, 1f);

		overlay.render(graphics);

		assertEquals(RED, canvas.getRGB(28, 20));
		assertEquals(BLUE, canvas.getRGB(128, 20));
	}

	@Test
	public void drawsEverySlotWhateverTheirOrder()
	{
		// The later slot is registered first and holds the other sprite, as when two stacks swap places
		overlay.show(slot(14, 110), solid(RED), 0.9f, 1f);
		overlay.show(slot(12, 10), solid(BLUE), 0.9f, 1f);

		overlay.render(graphics);

		assertEquals(BLUE, canvas.getRGB(28, 20));
		assertEquals(RED, canvas.getRGB(128, 20));
	}

	@Test
	public void drawsEverySlotAcrossRepeatedFrames()
	{
		overlay.show(slot(12, 10), solid(RED), 0.9f, 1f);
		overlay.show(slot(14, 110), solid(BLUE), 0.9f, 1f);

		overlay.render(graphics);
		overlay.render(graphics);
		overlay.remove(12);
		overlay.render(graphics);

		assertEquals(BLUE, canvas.getRGB(128, 20));
	}
}
