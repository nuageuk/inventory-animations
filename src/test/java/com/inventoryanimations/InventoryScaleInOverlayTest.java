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
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import org.junit.Test;
import static com.inventoryanimations.InventoryScaleInOverlay.STALL_NANOS;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class InventoryScaleInOverlayTest
{
	private static final int RED = 0xFFFF0000;
	private static final int BLUE = 0xFF0000FF;
	private static final int INVENTORY = InterfaceID.Inventory.ITEMS;
	private static final int BANKSIDE = InterfaceID.Bankside.ITEMS;

	private final Client client = mock(Client.class);
	private final InventoryScaleInOverlay overlay = new InventoryScaleInOverlay(client, mock(ItemManager.class));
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
		return slot(index, x, InterfaceID.Inventory.ITEMS);
	}

	private static Widget slot(int index, int x, int parentId)
	{
		final Widget widget = mock(Widget.class);
		when(widget.getIndex()).thenReturn(index);
		when(widget.getParentId()).thenReturn(parentId);
		when(widget.getBounds()).thenReturn(new Rectangle(x, 4, 36, 32));
		return widget;
	}

	private static Overlay hookedAfter(int interfaceId)
	{
		return new Overlay()
		{
			{
				drawAfterInterface(interfaceId);
			}

			@Override
			public Dimension render(Graphics2D graphics)
			{
				return null;
			}
		};
	}

	@Test
	public void eachInterfaceHasItsOwnOverlayDrawnAfterOnlyThatInterface()
	{
		assertEquals(2, overlay.overlays().size());
		assertEquals(hookedAfter(InterfaceID.INVENTORY).getDrawHooks(), overlay.overlays().get(0).getDrawHooks());
		// The bank side draws in RuneLite's layer above all widgets, so that nothing native paints over it
		assertTrue(overlay.overlays().get(1).getDrawHooks().isEmpty());
		assertEquals(OverlayLayer.ABOVE_WIDGETS, overlay.overlays().get(1).getLayer());
	}

	@Test
	public void drawsEverySlotWhenSeveralAreAnimatingAtOnce()
	{
		overlay.show(slot(12, 10), solid(RED), 0.9f, 1f);
		overlay.show(slot(14, 110), solid(BLUE), 0.9f, 1f);

		overlay.draw(graphics, INVENTORY);

		assertEquals(RED, canvas.getRGB(28, 20));
		assertEquals(BLUE, canvas.getRGB(128, 20));
	}

	@Test
	public void drawsEverySlotWhateverTheirOrder()
	{
		// The later slot is registered first and holds the other sprite, as when two stacks swap places
		overlay.show(slot(14, 110), solid(RED), 0.9f, 1f);
		overlay.show(slot(12, 10), solid(BLUE), 0.9f, 1f);

		overlay.draw(graphics, INVENTORY);

		assertEquals(BLUE, canvas.getRGB(28, 20));
		assertEquals(RED, canvas.getRGB(128, 20));
	}

	@Test
	public void drawsEverySlotAcrossRepeatedFrames()
	{
		overlay.show(slot(12, 10), solid(RED), 0.9f, 1f);
		overlay.show(slot(14, 110), solid(BLUE), 0.9f, 1f);

		overlay.draw(graphics, INVENTORY);
		overlay.show(slot(12, 10), solid(RED), 0.9f, 1f);
		overlay.show(slot(14, 110), solid(BLUE), 0.9f, 1f);
		overlay.draw(graphics, INVENTORY);
		overlay.remove(12);
		overlay.show(slot(14, 110), solid(BLUE), 0.9f, 1f);
		overlay.draw(graphics, INVENTORY);

		assertEquals(BLUE, canvas.getRGB(128, 20));
	}

	private int alphaAt(int x)
	{
		return canvas.getRGB(x, 20) >>> 24;
	}

	private void openBank()
	{
		when(client.getWidget(InterfaceID.Bankside.ITEMS)).thenReturn(mock(Widget.class));
	}

	/** The client draws the interfaces in either order, and each hook is called once in the frame. */
	private void drawFrame(int first, int second)
	{
		overlay.draw(graphics, first);
		overlay.draw(graphics, second);
	}

	@Test
	public void aSlotIsCompositedOnceWhicheverInterfaceIsDrawnFirst()
	{
		openBank();
		overlay.show(slot(14, 110, BANKSIDE), solid(RED), 1f, 0.5f);

		drawFrame(INVENTORY, BANKSIDE);
		final int bankLast = alphaAt(128);
		canvas.setRGB(128, 20, 0);
		drawFrame(BANKSIDE, INVENTORY);

		// Each is the 50% of a single draw, not the 75% of two
		assertEquals(128, bankLast, 1);
		assertEquals(bankLast, alphaAt(128));
	}

	@Test
	public void onlyTheInterfaceOnScreenDrawsItsSlots()
	{
		overlay.show(slot(12, 10, INVENTORY), solid(RED), 1f, 1f);
		overlay.show(slot(14, 110, BANKSIDE), solid(BLUE), 1f, 1f);

		drawFrame(BANKSIDE, INVENTORY);
		assertEquals(RED, canvas.getRGB(28, 20));
		assertEquals(0, alphaAt(128));

		// The bank opens, so the slots beside it replace the inventory's
		canvas.setRGB(28, 20, 0);
		openBank();
		drawFrame(INVENTORY, BANKSIDE);

		assertEquals(0, alphaAt(28));
		assertEquals(BLUE, canvas.getRGB(128, 20));

		// The bank closes again
		canvas.setRGB(128, 20, 0);
		when(client.getWidget(InterfaceID.Bankside.ITEMS)).thenReturn(null);
		drawFrame(BANKSIDE, INVENTORY);

		assertEquals(RED, canvas.getRGB(28, 20));
		assertEquals(0, alphaAt(128));
	}

	private static final long MS = 1_000_000L;

	@Test
	public void banksideSpriteNotDrawnForSeveralFramesIsStalled()
	{
		openBank();
		overlay.show(slot(14, 110, BANKSIDE), solid(RED), 1f, 1f);

		overlay.beginFrame(10 * MS);
		overlay.beginFrame(10 * MS + STALL_NANOS - MS);
		assertFalse(overlay.isStalled(14));
		overlay.beginFrame(10 * MS + STALL_NANOS);
		assertTrue(overlay.isStalled(14));
	}

	@Test
	public void drawingTheBanksideSpriteClearsTheStall()
	{
		openBank();
		overlay.show(slot(14, 110, BANKSIDE), solid(RED), 1f, 1f);
		overlay.beginFrame(10 * MS);
		overlay.beginFrame(10 * MS + STALL_NANOS - MS);

		overlay.draw(graphics, BANKSIDE);
		overlay.beginFrame(10 * MS + STALL_NANOS);
		overlay.beginFrame(10 * MS + 2 * STALL_NANOS - 2 * MS);

		assertFalse(overlay.isStalled(14));
	}

	@Test
	public void inventorySpriteIsNeverStalled()
	{
		overlay.show(slot(12, 10, INVENTORY), solid(RED), 1f, 1f);

		overlay.beginFrame(10 * MS);
		overlay.beginFrame(10 * MS + 10 * STALL_NANOS);

		assertFalse(overlay.isStalled(12));
	}

	@Test
	public void removedSpriteIsNotStalled()
	{
		openBank();
		overlay.show(slot(14, 110, BANKSIDE), solid(RED), 1f, 1f);
		overlay.beginFrame(10 * MS);
		overlay.beginFrame(10 * MS + STALL_NANOS);

		overlay.remove(14);

		assertFalse(overlay.isStalled(14));
	}

	@Test
	public void doesNotDrawAHiddenSlot()
	{
		final Widget hidden = slot(12, 10);
		when(hidden.isHidden()).thenReturn(true);
		overlay.show(hidden, solid(RED), 0.9f, 1f);

		overlay.draw(graphics, INVENTORY);

		assertTrue(alphaAt(28) == 0);
	}
}
