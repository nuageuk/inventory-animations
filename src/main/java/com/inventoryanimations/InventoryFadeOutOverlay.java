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
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Draws a fading and shrinking copy of an item that has just left the inventory over its now empty slot.
 * The ghost never covers a slot that holds an item, and never reacts to input.
 * The overlay is drawn in RuneLite's layer above all widgets, after everything native has been painted,
 * over whichever inventory interface is on screen.
 * Must be used from the client thread.
 */
class InventoryFadeOutOverlay extends Overlay
{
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
		/** The item that takes the slot over while the ghost is drawn over it, or EMPTY if the slot is left empty. */
		private final int successor;
		/** Whether bites are taken out of the ghost, as of food being eaten. */
		private final boolean bitten;
		/** How long the ghost lasts, which is as long as its longest effect. */
		private final long duration;
		private long start;
		/** The circle each bite takes out of the slot, which is known once the sprite has been drawn. */
		private Ellipse2D[] bitesTaken;
		private int bites;
		private Area mask;

		private Ghost(Item item, long registered, long fadeDuration, float startAlpha, long scaleDuration, float endScale, int successor, boolean bitten)
		{
			this.successor = successor;
			this.bitten = bitten;
			this.item = item;
			this.registered = registered;
			this.fadeDuration = fadeDuration;
			this.startAlpha = startAlpha;
			this.scaleDuration = scaleDuration;
			this.endScale = endScale;
			this.duration = Math.max(fadeDuration, scaleDuration);
		}
	}

	private static final int EMPTY = -1;
	/** Where each bite starts, as fractions of the width and height of the area of the sprite that is visible. */
	private static final float[][] BITES = {{1f, 0f}, {0f, 0.5f}, {0.6f, 1f}};

	private final Client client;
	private final ItemManager itemManager;
	private final InventoryAnimationsConfig config;
	private final Map<Integer, Ghost> ghosts = new HashMap<>();

	@Inject
	InventoryFadeOutOverlay(Client client, ItemManager itemManager, InventoryAnimationsConfig config)
	{
		this.client = client;
		this.itemManager = itemManager;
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
			config.fadeOutVisibility() / 100f,
			scale ? TimeUnit.MILLISECONDS.toNanos(config.scaleOutDuration()) : 0,
			config.scaleOutEnd() / 100f, EMPTY, false));
	}

	/** Registers a ghost of food that was eaten, which has bites taken out of it as it fades. */
	void addEaten(int slot, Item item, long now)
	{
		ghosts.put(slot, new Ghost(item, now, 2 * TimeUnit.MILLISECONDS.toNanos(config.fadeOutDuration()),
			config.fadeOutVisibility() / 100f, 0, 1f, EMPTY, true));
	}

	/** Registers a ghost of an item that was consumed in part, which fades out over the item that takes its place. */
	void addConsumed(int slot, Item item, int successor, long now)
	{
		ghosts.put(slot, new Ghost(item, now, TimeUnit.MILLISECONDS.toNanos(config.fadeOutDuration()),
			config.fadeOutVisibility() / 100f, 0, 1f, successor, false));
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

			if (!isReplaced(ghost, slot))
			{
				// The slot has not been redrawn yet, so the item is still drawn natively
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
			return now - ghost.registered <= InventorySlots.REDRAW_TIMEOUT_NANOS;
		}

		// A slot that holds something other than what was expected has received something new
		return isReplaced(ghost, slot) && now - ghost.start < ghost.duration;
	}

	private static boolean isReplaced(Ghost ghost, Widget slot)
	{
		return ghost.successor == EMPTY ? InventorySlots.isEmpty(slot) : slot.getItemId() == ghost.successor && !slot.isHidden();
	}

	private void draw(Graphics2D graphics, Ghost ghost, Rectangle bounds, long elapsed)
	{
		final Easing easing = config.easing();
		// Food stays whole while it is bitten, and only fades once most of it has gone
		final float progress = ghost.bitten ? Math.max(0f, 2f * elapsed / ghost.fadeDuration - 1f) : elapsed / (float) ghost.fadeDuration;
		final float alpha = ghost.fadeDuration == 0 ? 1f : ghost.startAlpha * (1f - easing.apply(progress));
		final float scale = ghost.scaleDuration == 0 ? 1f : 1f - (1f - ghost.endScale) * easing.apply(elapsed / (float) ghost.scaleDuration);
		final BufferedImage image = itemManager.getImage(ghost.item.getId(), ghost.item.getQuantity(), ghost.item.getQuantity() > 1);
		SlotSprite.draw(graphics, image, bounds, scale, alpha, ghost.bitten ? mask(ghost, image, bounds, elapsed) : null);
	}

	/** The shape left of the sprite, which loses another bite for each quarter of the time its bites take. */
	private static Area mask(Ghost ghost, BufferedImage image, Rectangle bounds, long elapsed)
	{
		final int bites = Math.min(BITES.length, (int) (4 * elapsed / ghost.duration));
		if (ghost.mask == null || bites != ghost.bites || ghost.bitesTaken == null)
		{
			if (ghost.bitesTaken == null)
			{
				ghost.bitesTaken = biteCircles(image, bounds);
			}

			ghost.bites = bites;
			ghost.mask = new Area(new Rectangle(bounds.width, bounds.height));
			for (int i = 0; i < bites && ghost.bitesTaken != null; i++)
			{
				ghost.mask.subtract(new Area(ghost.bitesTaken[i]));
			}
		}
		return ghost.mask;
	}

	/**
	 * Places each bite on the nearest visible pixel to where it starts, so that it takes something out of any sprite however small
	 * or irregular. Returns null until the sprite has any visible pixels, as it may still be loading.
	 */
	private static Ellipse2D[] biteCircles(BufferedImage image, Rectangle bounds)
	{
		int minX = image.getWidth();
		int minY = image.getHeight();
		int maxX = -1;
		int maxY = -1;
		for (int y = 0; y < image.getHeight(); y++)
		{
			for (int x = 0; x < image.getWidth(); x++)
			{
				if ((image.getRGB(x, y) >>> 24) != 0)
				{
					minX = Math.min(minX, x);
					minY = Math.min(minY, y);
					maxX = Math.max(maxX, x);
					maxY = Math.max(maxY, y);
				}
			}
		}
		if (maxX == -1)
		{
			return null;
		}

		// The sprite is drawn centred in the slot
		final float left = (bounds.width - image.getWidth()) / 2f;
		final float top = (bounds.height - image.getHeight()) / 2f;
		final float radius = Math.max(3f, 0.3f * Math.max(maxX - minX, maxY - minY));
		final Ellipse2D[] circles = new Ellipse2D[BITES.length];
		for (int i = 0; i < BITES.length; i++)
		{
			final float startX = minX + BITES[i][0] * (maxX - minX);
			final float startY = minY + BITES[i][1] * (maxY - minY);
			float nearest = Float.MAX_VALUE;
			int biteX = minX;
			int biteY = minY;
			for (int y = minY; y <= maxY; y++)
			{
				for (int x = minX; x <= maxX; x++)
				{
					final float distance = (x - startX) * (x - startX) + (y - startY) * (y - startY);
					if (distance < nearest && (image.getRGB(x, y) >>> 24) != 0)
					{
						nearest = distance;
						biteX = x;
						biteY = y;
					}
				}
			}
			circles[i] = new Ellipse2D.Float(left + biteX + 0.5f - radius, top + biteY + 0.5f - radius, 2 * radius, 2 * radius);
		}
		return circles;
	}
}
