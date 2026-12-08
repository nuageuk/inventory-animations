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
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Draws a scaled copy of an item over a slot whose native sprite is being held invisible.
 * It only draws what {@link InventoryFadeIn} tells it to, so the two can never disagree about whether
 * the item is on screen. It is drawn in RuneLite's layer above all widgets, after everything native has been painted,
 * and only draws slots of the interface that is on screen. The slot widget itself is never resized or moved.
 * Must be used from the client thread.
 */
class InventoryScaleInOverlay extends Overlay
{
	private static class Scaled
	{
		private Widget slot;
		private BufferedImage sprite;
		private float scale;
		private float alpha;
		/** When a frame was first begun without this having been drawn since. */
		private long undrawnSince = DRAWN;
		private boolean stalled;
	}

	/**
	 * How long a sprite may go undrawn before the overlay is taken not to be drawn at all.
	 * This is well beyond the interval between the client's own draws, which is 20 ms.
	 */
	static final long STALL_NANOS = 50_000_000L;
	private static final long DRAWN = Long.MIN_VALUE;

	private final Client client;
	private final ItemManager itemManager;
	private final Map<Integer, Scaled> scaled = new HashMap<>();

	@Inject
	InventoryScaleInOverlay(Client client, ItemManager itemManager)
	{
		this.client = client;
		this.itemManager = itemManager;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	/** Returns the sprite for the slot's current contents, or null if it has not been drawn yet. */
	BufferedImage sprite(Widget slot)
	{
		final int quantity = slot.getItemQuantity();
		final BufferedImage image = itemManager.getImage(slot.getItemId(), quantity, quantity > 1);
		for (int y = 0; y < image.getHeight(); y++)
		{
			for (int x = 0; x < image.getWidth(); x++)
			{
				if ((image.getRGB(x, y) >>> 24) != 0)
				{
					return image;
				}
			}
		}
		return null;
	}

	/** Sets how large and how opaque the slot's sprite is drawn this frame, where 1 is its native size and fully opaque. */
	void show(Widget slot, BufferedImage sprite, float scale, float alpha)
	{
		final Scaled entry = scaled.computeIfAbsent(slot.getIndex(), i -> new Scaled());
		entry.slot = slot;
		entry.sprite = sprite;
		entry.scale = scale;
		entry.alpha = alpha;
	}

	void remove(int slot)
	{
		scaled.remove(slot);
	}

	/**
	 * Call at the start of each frame. This overlay is drawn by RuneLite's layer above all widgets,
	 * which not every interface layout is known to draw, so a sprite that goes unseen for a while is reported.
	 */
	void beginFrame(long now)
	{
		for (Scaled entry : scaled.values())
		{
			if (entry.undrawnSince == DRAWN)
			{
				entry.undrawnSince = now;
			}
			entry.stalled = now - entry.undrawnSince >= STALL_NANOS;
		}
	}

	/** Whether the slot's sprite has not been drawn for some time, so that the native sprite should be shown instead. */
	boolean isStalled(int slot)
	{
		final Scaled entry = scaled.get(slot);
		return entry != null && entry.stalled;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		for (Scaled entry : scaled.values())
		{
			// Only the slots of the inventory the player is looking at, not the one hidden behind the bank
			if (!InventorySlots.isActive(client, entry.slot) || entry.slot.isHidden())
			{
				continue;
			}

			SlotSprite.draw(graphics, entry.sprite, entry.slot.getBounds(), entry.scale, entry.alpha);
			entry.undrawnSince = DRAWN;
			entry.stalled = false;
		}
		return null;
	}
}
