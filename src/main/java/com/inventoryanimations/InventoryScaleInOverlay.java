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
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Draws a scaled copy of an item over a slot whose native sprite is being held invisible.
 * It only draws what {@link InventoryFadeIn} tells it to, once per frame, so the two can never disagree
 * about whether the item is on screen. The slot widget itself is never resized or moved.
 * Must be used from the client thread.
 */
class InventoryScaleInOverlay extends Overlay
{
	static final float START_SCALE = 0.65f;

	private static class Scaled
	{
		private Widget slot;
		private BufferedImage sprite;
		private float scale;
	}

	private final ItemManager itemManager;
	private final Map<Integer, Scaled> scaled = new HashMap<>();

	@Inject
	InventoryScaleInOverlay(ItemManager itemManager)
	{
		this.itemManager = itemManager;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.MANUAL);
		drawAfterInterface(InterfaceID.INVENTORY);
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

	/** Sets how large the slot's sprite is drawn this frame, where 1 is its native size. */
	void show(Widget slot, BufferedImage sprite, float scale)
	{
		final Scaled entry = scaled.computeIfAbsent(slot.getIndex(), i -> new Scaled());
		entry.slot = slot;
		entry.sprite = sprite;
		entry.scale = scale;
	}

	void remove(int slot)
	{
		scaled.remove(slot);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (scaled.isEmpty())
		{
			return null;
		}

		final Object interpolation = graphics.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		for (Scaled entry : scaled.values())
		{
			final Rectangle bounds = entry.slot.getBounds();
			final int width = Math.round(entry.sprite.getWidth() * entry.scale);
			final int height = Math.round(entry.sprite.getHeight() * entry.scale);
			graphics.drawImage(entry.sprite, bounds.x + (bounds.width - width) / 2,
				bounds.y + (bounds.height - height) / 2, width, height, null);
		}
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, interpolation);
		return null;
	}
}
