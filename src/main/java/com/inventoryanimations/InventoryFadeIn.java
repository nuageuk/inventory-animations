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

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;

/**
 * Animates newly appeared inventory items in, by animating the opacity of their native slot widgets.
 * Where an {@link InventoryScaleInOverlay} is available the native sprite is instead held invisible
 * while the overlay draws it scaling up.
 * Only the opacity is touched, never the item, bounds or visibility, so clicks behave as normal.
 * Must be used from the client thread.
 * <p>
 * Inventory events arrive before the client redraws the slots, so a slot widget still holds its
 * previous contents at that point. A fade is therefore pending until the slot is redrawn with the
 * expected item, and only then begins.
 */
class InventoryFadeIn
{
	/** How long to wait for the redraw of a slot before giving up on its pending fade. */
	static final long PENDING_TIMEOUT_NANOS = 1_000_000_000L;
	private static final int UNSET = -1;
	private static final int HIDDEN = 255;

	private static class Fade
	{
		private final int itemId;
		private final long registered;
		/**
		 * Settings are fixed when the fade is registered, so changing them never disturbs a running fade.
		 * A duration of zero means that effect is off.
		 */
		private final long fadeDuration;
		/** Widget opacity when the fade begins; 0 is opaque and 255 is invisible. */
		private final int startOpacity;
		private final long scaleDuration;
		private final float startScale;
		/** How long the animation lasts, which is known once it is clear whether the scale can be drawn. */
		private long duration;
		private boolean begun;
		private long start;
		/** Set when the overlay draws this item scaled in place of the native sprite, which is held invisible. */
		private BufferedImage sprite;
		private Widget widget;
		/** The opacity the slot had before we touched it, or that another writer last set. */
		private int original;
		/** The opacity we last wrote, or UNSET if we have not written to the current widget. */
		private int applied = UNSET;

		private Fade(int itemId, long registered, long fadeDuration, int startOpacity, long scaleDuration, float startScale)
		{
			this.itemId = itemId;
			this.registered = registered;
			this.fadeDuration = fadeDuration;
			this.startOpacity = startOpacity;
			this.scaleDuration = scaleDuration;
			this.startScale = startScale;
		}
	}

	private final Client client;
	private final InventoryAnimationsConfig config;
	/** Null when scaling is not in use, which leaves only the opacity fade. */
	private final InventoryScaleInOverlay scaleIn;
	private final Map<Integer, Fade> fades = new HashMap<>();

	InventoryFadeIn(Client client, InventoryAnimationsConfig config)
	{
		this(client, config, null);
	}

	InventoryFadeIn(Client client, InventoryAnimationsConfig config, InventoryScaleInOverlay scaleIn)
	{
		this.client = client;
		this.config = config;
		this.scaleIn = scaleIn;
	}

	/** Registers a fade for an item that has just appeared in a slot; it begins once the slot is redrawn. */
	void expect(int slot, int itemId, long now)
	{
		final boolean fade = config.fadeIn();
		final boolean scale = scaleIn != null && config.scaleIn();
		if (!fade && !scale)
		{
			return;
		}

		final Fade existing = fades.get(slot);
		if (existing != null && existing.itemId == itemId)
		{
			return;
		}

		cancel(slot);
		fades.put(slot, new Fade(itemId, now,
			fade ? TimeUnit.MILLISECONDS.toNanos(config.fadeInDuration()) : 0,
			255 * (100 - config.fadeInVisibility()) / 100,
			scale ? TimeUnit.MILLISECONDS.toNanos(config.scaleInDuration()) : 0,
			config.scaleInStart() / 100f));
	}

	void cancel(int slot)
	{
		final Fade fade = fades.remove(slot);
		if (fade != null)
		{
			restore(fade);
		}
	}

	void restoreAll()
	{
		fades.values().forEach(this::restore);
		fades.clear();
	}

	/** Call when the client has just drawn an inventory slot; begins or reapplies that slot's fade. */
	void onSlotDrawn(Widget slot, long now)
	{
		if (slot == null || slot.getParentId() != InterfaceID.Inventory.ITEMS)
		{
			return;
		}

		final Fade fade = fades.get(slot.getIndex());
		if (fade == null || fade.itemId != slot.getItemId())
		{
			return;
		}

		if (!fade.begun)
		{
			fade.begun = true;
			fade.start = now;
			// The native sprite is only suppressed if there is a replacement ready to draw; otherwise this only fades
			fade.sprite = fade.scaleDuration == 0 ? null : scaleIn.sprite(slot);
			fade.duration = fade.sprite == null ? fade.fadeDuration : Math.max(fade.fadeDuration, fade.scaleDuration);
		}

		if (step(fade, slot, !slot.isHidden(), now))
		{
			fades.remove(slot.getIndex());
		}
	}

	/** Advances every begun fade; call each frame before widgets are drawn. */
	void update(long now)
	{
		if (fades.isEmpty())
		{
			return;
		}

		final Widget items = client.getWidget(InterfaceID.Inventory.ITEMS);
		final boolean visible = items != null && !items.isHidden();
		for (Iterator<Map.Entry<Integer, Fade>> it = fades.entrySet().iterator(); it.hasNext(); )
		{
			final Map.Entry<Integer, Fade> entry = it.next();
			final Fade fade = entry.getValue();
			if (!fade.begun)
			{
				if (!visible || now - fade.registered > PENDING_TIMEOUT_NANOS)
				{
					it.remove();
				}
				continue;
			}

			final Widget slot = items == null ? null : items.getChild(entry.getKey());
			if (slot == null)
			{
				// The widgets have been torn down, so there is nothing left to restore
				if (fade.sprite != null)
				{
					scaleIn.remove(entry.getKey());
				}
				it.remove();
			}
			else if (step(fade, slot, visible, now))
			{
				it.remove();
			}
		}
	}

	/** Applies the fade's current opacity to the slot, and returns whether the fade has finished. */
	private boolean step(Fade fade, Widget slot, boolean visible, long now)
	{
		if (slot != fade.widget)
		{
			// First write, or a rebuilt widget: forget anything written to the old one
			fade.widget = slot;
			fade.applied = UNSET;
		}

		final int current = slot.getOpacity();
		if (current != fade.applied)
		{
			// The slot was reset by a redraw or changed by another plugin; that is the opacity to return to
			fade.original = current;
		}

		final long elapsed = now - fade.start;
		final int hidden = fade.sprite == null ? fade.startOpacity : HIDDEN;
		if (!visible || elapsed >= fade.duration || fade.original >= hidden || (fade.sprite != null && isDragged(slot)))
		{
			restore(fade);
			return true;
		}

		final Easing easing = config.easing();
		if (fade.sprite == null)
		{
			final float eased = easing.apply(elapsed / (float) fade.fadeDuration);
			fade.applied = fade.startOpacity + (int) ((fade.original - fade.startOpacity) * eased);
		}
		else
		{
			// The overlay draws both effects, so the native sprite stays hidden until they have both finished
			final float startAlpha = 1f - fade.startOpacity / (float) HIDDEN;
			final float alpha = fade.fadeDuration == 0 ? 1f : startAlpha + (1f - startAlpha) * easing.apply(elapsed / (float) fade.fadeDuration);
			final float scale = fade.scaleDuration == 0 ? 1f : fade.startScale + (1f - fade.startScale) * easing.apply(elapsed / (float) fade.scaleDuration);
			fade.applied = HIDDEN;
			scaleIn.show(slot, fade.sprite, scale, alpha);
		}
		slot.setOpacity(fade.applied);
		return false;
	}

	/** A dragged slot is drawn natively at the cursor, so it must not be hidden. */
	private boolean isDragged(Widget slot)
	{
		final Widget dragged = client.isDraggingWidget() ? client.getDraggedWidget() : null;
		return dragged != null && dragged.getParentId() == slot.getParentId() && dragged.getIndex() == slot.getIndex();
	}

	private void restore(Fade fade)
	{
		if (fade.sprite != null)
		{
			scaleIn.remove(fade.widget.getIndex());
		}

		// Only undo our own write; if someone else has changed the opacity since, leave it alone
		if (fade.applied != UNSET && fade.widget.getOpacity() == fade.applied)
		{
			fade.widget.setOpacity(fade.original);
		}
	}
}
