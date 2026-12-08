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
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Draws a fading and shrinking copy of an item that has just left the inventory over its now empty slot.
 * The ghost never covers a slot that holds an item, and never reacts to input.
 * The client may draw both inventory interfaces in a frame, but the ghosts are drawn only once per frame.
 * Must be used from the client thread.
 */
class InventoryFadeOutOverlay extends Overlay
{
	/** How long to wait for a slot to be redrawn as empty before giving up on its pending ghost. */
	static final long PENDING_TIMEOUT_NANOS = 1_000_000_000L;

	private static class Ghost
	{
		private final Item item;
		private final long registered;
		/**
		 * Settings are fixed when the ghost is registered, so changing them never disturbs a running animation.
		 * A duration of zero means that effect is off.
		 */
		private final long fadeDuration;
		private final float startAlpha;
		private final long scaleDuration;
		private final float endScale;
		/** How long the ghost lasts, which is as long as its longest effect. */
		private final long duration;
		private long start;

		private Ghost(Item item, long registered, long fadeDuration, float startAlpha, long scaleDuration, float endScale)
		{
			this.item = item;
			this.registered = registered;
			this.fadeDuration = fadeDuration;
			this.startAlpha = startAlpha;
			this.scaleDuration = scaleDuration;
			this.endScale = endScale;
			this.duration = Math.max(fadeDuration, scaleDuration);
		}
	}

	private final Client client;
	private final ItemManager itemManager;
	private final InventoryAnimationsConfig config;
	private final Map<Integer, Ghost> ghosts = new HashMap<>();
	private boolean drawnThisFrame;

	@Inject
	InventoryFadeOutOverlay(Client client, ItemManager itemManager, InventoryAnimationsConfig config)
	{
		this.client = client;
		this.itemManager = itemManager;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.MANUAL);
		drawAfterInterface(InterfaceID.INVENTORY);
		drawAfterInterface(InterfaceID.BANKSIDE);
	}

	/** Registers a ghost for an item that has just left a slot; it is drawn once the slot is redrawn empty. */
	void add(int slot, Item item, long now)
	{
		final boolean fade = config.fadeOut();
		final boolean scale = config.scaleOut();
		if (!fade && !scale)
		{
			return;
		}

		ghosts.put(slot, new Ghost(item, now,
			fade ? TimeUnit.MILLISECONDS.toNanos(config.fadeOutDuration()) : 0,
			config.fadeOutVisibility() / 100f,
			scale ? TimeUnit.MILLISECONDS.toNanos(config.scaleOutDuration()) : 0,
			config.scaleOutEnd() / 100f));
	}

	void cancel(int slot)
	{
		ghosts.remove(slot);
	}

	void clear()
	{
		ghosts.clear();
	}

	/** Call at the start of each frame, so that the ghosts are drawn again. */
	void beginFrame()
	{
		drawnThisFrame = false;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!drawnThisFrame)
		{
			drawnThisFrame = true;
			render(graphics, System.nanoTime());
		}
		return null;
	}

	void render(Graphics2D graphics, long now)
	{
		if (ghosts.isEmpty())
		{
			return;
		}

		final Widget items = InventorySlots.active(client);
		for (Iterator<Map.Entry<Integer, Ghost>> it = ghosts.entrySet().iterator(); it.hasNext(); )
		{
			final Map.Entry<Integer, Ghost> entry = it.next();
			final Ghost ghost = entry.getValue();
			final Widget slot = items == null ? null : items.getChild(entry.getKey());
			if (slot == null || !isLive(ghost, slot, now))
			{
				it.remove();
				continue;
			}

			if (!InventorySlots.isEmpty(slot))
			{
				// The slot has not been redrawn as empty yet, so the item is still drawn natively
				continue;
			}

			if (ghost.start == 0)
			{
				ghost.start = now;
			}
			draw(graphics, ghost, slot.getBounds(), now - ghost.start);
		}
	}

	private static boolean isLive(Ghost ghost, Widget slot, long now)
	{
		if (ghost.start == 0)
		{
			return now - ghost.registered <= PENDING_TIMEOUT_NANOS;
		}

		// A slot that is no longer empty has received something new
		return InventorySlots.isEmpty(slot) && now - ghost.start < ghost.duration;
	}

	private void draw(Graphics2D graphics, Ghost ghost, Rectangle bounds, long elapsed)
	{
		final Easing easing = config.easing();
		final float alpha = ghost.fadeDuration == 0 ? 1f : ghost.startAlpha * (1f - easing.apply(elapsed / (float) ghost.fadeDuration));
		final float scale = ghost.scaleDuration == 0 ? 1f : 1f - (1f - ghost.endScale) * easing.apply(elapsed / (float) ghost.scaleDuration);
		SlotSprite.draw(graphics, itemManager.getImage(ghost.item.getId(), ghost.item.getQuantity(), ghost.item.getQuantity() > 1),
			bounds, scale, alpha);
	}
}
