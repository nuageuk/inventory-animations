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
import java.awt.image.BufferedImage;
import java.util.Random;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.client.game.ItemManager;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Large batches and rapid consecutive changes, to check that nothing accumulates or throws. */
public class StressTest
{
	private static final long MS = 1_000_000L;

	@Test
	public void trackerSurvivesManyRandomInventoryRewrites()
	{
		final InventoryTracker tracker = new InventoryTracker();
		final Random random = new Random(1);
		for (int round = 0; round < 20_000; round++)
		{
			final Item[] items = new Item[28];
			for (int i = 0; i < items.length; i++)
			{
				items[i] = random.nextInt(3) == 0 ? new Item(-1, 0) : new Item(random.nextInt(6), 1 + random.nextInt(3));
			}
			final InventoryTracker.Changes changes = tracker.update(items);
			assertTrue(changes.changed.containsAll(changes.appeared));
			assertTrue(changes.changed.containsAll(changes.removed.keySet()));
			assertTrue(changes.before.keySet().containsAll(changes.removed.keySet()));
		}
	}

	@Test
	public void everyGhostOfAFullInventoryExpiresAndNothingIsRetained()
	{
		final Client client = mock(Client.class);
		final ItemManager itemManager = mock(ItemManager.class);
		final Widget items = mock(Widget.class);
		final InventoryAnimationsConfig config = mock(InventoryAnimationsConfig.class, CALLS_REAL_METHODS);
		final InventoryFadeOutOverlay overlay = new InventoryFadeOutOverlay(client, itemManager, config);
		when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(items);
		when(itemManager.getImage(anyInt(), anyInt(), anyBoolean())).thenReturn(new AsyncBufferedImage(mock(ClientThread.class), 36, 32, BufferedImage.TYPE_INT_ARGB));
		for (int slot = 0; slot < 28; slot++)
		{
			final Widget widget = mock(Widget.class);
			when(widget.isHidden()).thenReturn(true);
			when(widget.getBounds()).thenReturn(new Rectangle(slot * 40, 0, 36, 32));
			when(items.getChild(slot)).thenReturn(widget);
		}

		final BufferedImage canvas = new BufferedImage(1200, 40, BufferedImage.TYPE_INT_ARGB);
		drawFrames(overlay, canvas, false);
		final long now = drawFrames(overlay, canvas, true) + 5_000 * MS;
		overlay.render(canvas.createGraphics(), now);
		overlay.render(canvas.createGraphics(), now + MS);
		// With every ghost expired a further render draws nothing, however many frames there are
		final BufferedImage blank = new BufferedImage(1200, 40, BufferedImage.TYPE_INT_ARGB);
		overlay.render(blank.createGraphics(), now + 2 * MS);
		assertEquals(0, blank.getRGB(10, 10));
	}

	private long drawFrames(InventoryFadeOutOverlay overlay, BufferedImage canvas, boolean eaten)
	{
		long now = 0;
		final long started = System.nanoTime();
		// Eaten and plain ghosts replaced again and again, as when eating or banking quickly
		for (int frame = 0; frame < 400; frame++)
		{
			if (frame % 10 == 0)
			{
				for (int slot = 0; slot < 28; slot++)
				{
					if (slot % 2 == 0 && eaten)
					{
						overlay.addEaten(slot, new Item(385, 1), now);
					}
					else
					{
						overlay.add(slot, new Item(385, 1), now);
					}
				}
			}
			overlay.render(canvas.createGraphics(), now);
			now += 20 * MS;
		}
		System.out.println("400 frames of up to 28 " + (eaten ? "eaten and plain" : "plain") + " ghosts drawn in " + (System.nanoTime() - started) / MS + " ms");

		return now;
	}

	@Test
	public void idleFramesLookUpNothingAndAllocateNothingToKeep()
	{
		final Client client = mock(Client.class);
		final ItemManager itemManager = mock(ItemManager.class);
		final InventoryAnimationsConfig config = mock(InventoryAnimationsConfig.class, CALLS_REAL_METHODS);
		final InventoryFadeIn fadeIn = new InventoryFadeIn(client, config, null);
		final InventoryFadeOutOverlay fadeOut = new InventoryFadeOutOverlay(client, itemManager, config);
		final InventoryScaleInOverlay scaleIn = new InventoryScaleInOverlay(client, itemManager);
		final Graphics2D graphics = mock(Graphics2D.class);

		final long started = System.nanoTime();
		for (int frame = 0; frame < 1_000_000; frame++)
		{
			fadeIn.update(frame);
			fadeOut.render(graphics, frame);
			scaleIn.render(graphics, frame);
		}
		System.out.println("idle frame (all three) took " + (System.nanoTime() - started) / 1_000_000 + " ns on average");

		// With nothing animating, a frame touches neither the client nor the graphics
		verifyNoInteractions(client, graphics);
	}
}
