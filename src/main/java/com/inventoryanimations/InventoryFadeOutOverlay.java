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
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Draws a fading and shrinking copy of an item that has just left the inventory or equipment over its now empty slot.
 * The ghost never covers a slot that holds an item, and never reacts to input.
 * The overlay is drawn in RuneLite's layer above all widgets, after everything native has been painted,
 * over whichever inventory interface is on screen.
 * Must be used from the client thread.
 */
class InventoryFadeOutOverlay extends Overlay
{
	/** Marks a ghost that has not been drawn yet. A real start may be any value, including zero, which the clock can return. */
	private static final long NOT_STARTED = Long.MIN_VALUE;

	private static class Ghost
	{
		private final Item item;
		private final long registered;
		/** The sprite, built the first time the ghost is drawn and kept until it ends, or null if the client could not build one. */
		private BufferedImage image;
		private boolean imageBuilt;
		/**
		 * Settings are fixed when the ghost is registered, so changing them never disturbs a running animation.
		 * A duration of zero means that effect is off.
		 */
		private final long fadeDuration;
		private final float startAlpha;
		private final long scaleDuration;
		private final float endScale;
		private final Easing easing;
		/** How long the ghost lasts, which is as long as its longest effect. */
		private final long duration;
		private long start = NOT_STARTED;

		private Ghost(Item item, long registered, long fadeDuration, float startAlpha, long scaleDuration, float endScale, Easing easing)
		{
			this.item = item;
			this.registered = registered;
			this.fadeDuration = fadeDuration;
			this.startAlpha = startAlpha;
			this.scaleDuration = scaleDuration;
			this.endScale = endScale;
			this.easing = easing;
			this.duration = Math.max(fadeDuration, scaleDuration);
		}
	}

	private final Client client;
	private final ItemSprites sprites;
	private final InventoryAnimationsConfig config;
	private final Map<Integer, Ghost> ghosts = new HashMap<>();

	@Inject
	InventoryFadeOutOverlay(Client client, ItemSprites sprites, InventoryAnimationsConfig config)
	{
		this.client = client;
		this.sprites = sprites;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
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
			// A profile edited by hand can hold what the settings panel would not allow
			Math.max(0, Math.min(100, config.fadeOutVisibility())) / 100f,
			scale ? TimeUnit.MILLISECONDS.toNanos(config.scaleOutDuration()) : 0,
			config.scaleOutEnd() / 100f, config.easing()));
	}

	void cancel(int slot)
	{
		ghosts.remove(slot);
	}

	void clear()
	{
		ghosts.clear();
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		render(graphics, System.nanoTime());
		return null;
	}

	void render(Graphics2D graphics, long now)
	{
		if (ghosts.isEmpty())
		{
			return;
		}

		// Slots of a hidden inventory read as empty, but nothing is shown to leave them
		final Widget items = InventorySlots.active(client);
		final boolean inventoryShown = items != null && !items.isHidden();
		for (Iterator<Map.Entry<Integer, Ghost>> it = ghosts.entrySet().iterator(); it.hasNext(); )
		{
			final Map.Entry<Integer, Ghost> entry = it.next();
			final Ghost ghost = entry.getValue();
			final Widget slot = InventorySlots.widget(client, items, entry.getKey());
			if (slot == null || !isLive(ghost, slot, now) || entry.getKey() < InventorySlots.EQUIPMENT_KEY && !inventoryShown)
			{
				it.remove();
				continue;
			}

			if (!InventorySlots.isEmpty(slot))
			{
				// The slot has not been redrawn yet, so the item is still drawn natively
				continue;
			}

			if (ghost.start == NOT_STARTED)
			{
				ghost.start = now;
			}
			draw(graphics, ghost, slot.getBounds(), now - ghost.start);
		}
	}

	private static boolean isLive(Ghost ghost, Widget slot, long now)
	{
		if (ghost.start == NOT_STARTED)
		{
			return now - ghost.registered <= InventorySlots.REDRAW_TIMEOUT_NANOS;
		}

		// A slot that holds something other than what was expected has received something new
		return InventorySlots.isEmpty(slot) && now - ghost.start < ghost.duration;
	}

	private void draw(Graphics2D graphics, Ghost ghost, Rectangle bounds, long elapsed)
	{
		final float alpha = ghost.fadeDuration == 0 ? 1f : ghost.startAlpha * (1f - ghost.easing.apply(elapsed / (float) ghost.fadeDuration));
		final float scale = ghost.scaleDuration == 0 ? 1f : 1f - (1f - ghost.endScale) * ghost.easing.apply(elapsed / (float) ghost.scaleDuration);
		if (!ghost.imageBuilt)
		{
			ghost.imageBuilt = true;
			ghost.image = sprites.create(ghost.item.getId(), ghost.item.getQuantity());
		}
		// Without a sprite there is nothing to draw, and the ghost simply ends on time
		if (ghost.image != null)
		{
			SlotSprite.draw(graphics, ghost.image, bounds, scale, alpha);
		}
	}
}
