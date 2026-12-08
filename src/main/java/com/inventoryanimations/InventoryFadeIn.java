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
import java.util.function.LongSupplier;
import net.runelite.api.Client;
import net.runelite.api.Item;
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
	private static final int UNSET = -1;
	private static final int HIDDEN = 255;
	private static final int ANY_QUANTITY = -1;
	private static final long NOT_STARTED = Long.MIN_VALUE;

	private static class Fade
	{
		private final int key;
		private final int itemId;
		/** The quantity the slot must show before this begins, so the drawn stack number is the updated one. */
		private final int quantity;
		private final long registered;
		/**
		 * Settings are fixed when the fade is registered, so changing them never disturbs a running fade.
		 * A duration of zero means that effect is off.
		 */
		private final long fadeDuration;
		/** Widget opacity when the fade begins; 0 is opaque and 255 is invisible. */
		private final int startOpacity;
		private final long scaleDuration;
		/** The scale the animation starts from, or for a pulse the scale it peaks at before returning to full size. */
		private final float scale;
		private final boolean pulse;
		/** How long the animation lasts, which is known once it is clear whether the scale can be drawn. */
		private long duration;
		private boolean begun;
		private long start = NOT_STARTED;
		/** Set when the overlay draws this item scaled in place of the native sprite, which is held invisible. */
		private BufferedImage sprite;
		/** The item this one replaces, for a transition that interpolates between the two sprites, or UNSET. */
		private int previousId = UNSET;
		private int previousQuantity;
		/** Whether a potion's liquid may drain, which is fixed when the transition is registered. */
		private boolean drain;
		private SpriteBlend blend;
		/** How a transition accelerates, which is fixed when it is registered. */
		private Easing easing;
		private Widget widget;
		/** The opacity the slot had before we touched it, or that another writer last set. */
		private int original;
		/** The opacity we last wrote, or UNSET if we have not written to the current widget. */
		private int applied = UNSET;

		private Fade(int key, int itemId, int quantity, long registered, long fadeDuration, int startOpacity, long scaleDuration, float scale, boolean pulse)
		{
			this.key = key;
			this.itemId = itemId;
			this.quantity = quantity;
			this.registered = registered;
			this.fadeDuration = fadeDuration;
			this.startOpacity = startOpacity;
			this.scaleDuration = scaleDuration;
			this.scale = scale;
			this.pulse = pulse;
		}
	}

	private final Client client;
	private final InventoryAnimationsConfig config;
	/** Null when scaling is not in use, which leaves only the opacity fade. */
	private final InventoryScaleInOverlay scaleIn;
	private final Map<Integer, Fade> fades = new HashMap<>();
	/** Read after a sprite has been fetched, so that the time taken to fetch it is not spent from the animation. */
	private final LongSupplier clock;

	InventoryFadeIn(Client client, InventoryAnimationsConfig config, InventoryScaleInOverlay scaleIn)
	{
		this(client, config, scaleIn, System::nanoTime);
	}

	InventoryFadeIn(Client client, InventoryAnimationsConfig config, InventoryScaleInOverlay scaleIn, LongSupplier clock)
	{
		this.client = client;
		this.config = config;
		this.scaleIn = scaleIn;
		this.clock = clock;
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
		fades.put(slot, new Fade(slot, itemId, ANY_QUANTITY, now,
			fade ? TimeUnit.MILLISECONDS.toNanos(config.fadeInDuration()) : 0,
			255 * (100 - config.fadeInVisibility()) / 100,
			scale ? TimeUnit.MILLISECONDS.toNanos(config.scaleInDuration()) : 0,
			config.scaleInStart() / 100f, false));
	}

	/**
	 * Registers a pulse for a stack whose quantity has just changed; it begins once the slot is redrawn with the new quantity.
	 * A pulse replaces any animation still running on the slot, and is only drawn by the overlay, never as an opacity fade.
	 */
	void pulse(int slot, Item item, boolean increase, long now)
	{
		if (scaleIn == null || !(increase ? config.pulseUp() : config.pulseDown()))
		{
			return;
		}

		cancel(slot);
		fades.put(slot, new Fade(slot, item.getId(), item.getQuantity(), now, 0, 0,
			TimeUnit.MILLISECONDS.toNanos(increase ? config.pulseUpDuration() : config.pulseDownDuration()),
			(increase ? config.pulseUpScale() : config.pulseDownScale()) / 100f, true));
	}

	/** What is changing into what, which decides the settings its transition follows. */
	enum Kind
	{
		EATING, DRINKING, EQUIPMENT
	}

	/**
	 * Registers a transition from the item that was in the slot to the one that has replaced it, in which the overlay interpolates
	 * between their sprites at normal size while the native one is held invisible. It begins once the slot is redrawn,
	 * and only if both sprites are ready, so that otherwise nothing is hidden. It replaces any animation still running on the slot,
	 * and runs for the duration and easing of its kind, as of when it is registered.
	 */
	void transition(int slot, Item before, Item after, Kind kind, long now)
	{
		if (scaleIn == null)
		{
			return;
		}

		cancel(slot);
		final int duration = kind == Kind.EATING ? config.eatingDuration() : kind == Kind.DRINKING ? config.drinkingDuration() : config.equipmentDuration();
		final Fade fade = new Fade(slot, after.getId(), ANY_QUANTITY, now, TimeUnit.MILLISECONDS.toNanos(duration), 0, 0, 1f, false);
		fade.easing = kind == Kind.EATING ? config.eatingEasing() : kind == Kind.DRINKING ? config.drinkingEasing() : config.equipmentEasing();
		fade.drain = kind == Kind.DRINKING && config.drinkingStyle() == DrinkingStyle.DRAIN;
		fade.previousId = before.getId();
		fade.previousQuantity = before.getQuantity();
		fades.put(slot, fade);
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
		// The inventory behind the bank is redrawn too, but its slots are not on screen and must not take the fade
		if (slot == null || !InventorySlots.isActive(client, slot.getIndex(), slot) || slot.isHidden())
		{
			return;
		}

		final Fade fade = fades.get(slot.getIndex());
		if (fade == null || !matches(fade, slot))
		{
			return;
		}

		long stepTime = now;
		if (!fade.begun)
		{
			begin(fade, slot, now);
			stepTime = fade.start;
		}

		if (step(fade, slot, true, stepTime))
		{
			fades.remove(slot.getIndex());
		}
	}

	/** Whether the slot shows what the fade is waiting for, so that it is not drawn from stale contents. */
	private static boolean matches(Fade fade, Widget slot)
	{
		return fade.itemId == slot.getItemId() && (fade.quantity == ANY_QUANTITY || fade.quantity == slot.getItemQuantity());
	}

	private void begin(Fade fade, Widget slot, long now)
	{
		fade.start = acquire(fade, slot) ? Math.max(now, clock.getAsLong()) : now;
	}

	/** Fetches the replacement sprite, and returns whether there is one. The animation has no start until this is done. */
	private boolean acquire(Fade fade, Widget slot)
	{
		fade.begun = true;
		if (fade.previousId != UNSET)
		{
			// Without both sprites there is nothing to interpolate, and the native item is simply left to show
			fade.sprite = scaleIn.sprite(slot);
			final BufferedImage previous = scaleIn.sprite(fade.previousId, fade.previousQuantity);
			if (fade.sprite == null || previous == null)
			{
				fade.sprite = null;
				fade.duration = 0;
				return false;
			}

			fade.blend = new SpriteBlend(previous, fade.sprite, fade.drain);
			fade.duration = fade.fadeDuration;
			return true;
		}

		// The native sprite is only suppressed if there is a replacement ready to draw; otherwise this only fades
		fade.sprite = fade.scaleDuration == 0 ? null : scaleIn.sprite(slot);
		fade.duration = fade.sprite == null ? fade.fadeDuration : Math.max(fade.fadeDuration, fade.scaleDuration);
		return fade.sprite != null;
	}

	/** Advances every begun fade; call each frame before widgets are drawn. */
	void update(long now)
	{
		if (fades.isEmpty())
		{
			return;
		}

		final Widget items = InventorySlots.active(client);
		final boolean visible = items != null && !items.isHidden();
		final boolean spriteFetched = bindPending(items, visible, now);
		// Those bound together start together, once every sprite they needed has been fetched
		final long started = spriteFetched ? Math.max(now, clock.getAsLong()) : now;
		for (Iterator<Map.Entry<Integer, Fade>> it = fades.entrySet().iterator(); it.hasNext(); )
		{
			final Map.Entry<Integer, Fade> entry = it.next();
			final Fade fade = entry.getValue();
			if (!fade.begun)
			{
				continue;
			}

			final Widget slot = InventorySlots.widget(client, items, entry.getKey());
			if (slot == null)
			{
				// Torn down inventory widgets are left alone, but equipment ones are only hidden and may be shown again
				if (isEquipment(fade))
				{
					restore(fade);
				}
				else if (fade.sprite != null)
				{
					scaleIn.remove(entry.getKey());
				}
				it.remove();
			}
			else if (fade.widget != null && fade.widget.getParentId() != slot.getParentId())
			{
				// The slots on screen have moved between the inventory and the bank, so put this one back as it was
				restore(fade);
				it.remove();
			}
			else if (fade.start == NOT_STARTED)
			{
				fade.start = started;
				if (step(fade, slot, !slot.isHidden(), started))
				{
					it.remove();
				}
			}
			else if (step(fade, slot, isEquipment(fade) || visible, now))
			{
				it.remove();
			}
		}
	}

	/**
	 * Drops pending fades that can no longer begin and binds those whose slot now shows its item,
	 * without starting them. Returns whether any of them needed a sprite.
	 */
	private boolean bindPending(Widget items, boolean visible, long now)
	{
		boolean spriteFetched = false;
		for (Iterator<Map.Entry<Integer, Fade>> it = fades.entrySet().iterator(); it.hasNext(); )
		{
			final Map.Entry<Integer, Fade> entry = it.next();
			final Fade fade = entry.getValue();
			if (fade.begun)
			{
				continue;
			}

			final Widget slot = InventorySlots.widget(client, items, entry.getKey());
			if (!(isEquipment(fade) ? slot != null : visible) || now - fade.registered > InventorySlots.REDRAW_TIMEOUT_NANOS)
			{
				it.remove();
			}
			else if (slot != null && (isEquipment(fade) || slot.getParentId() != InterfaceID.Inventory.ITEMS) && matches(fade, slot))
			{
				// Redraws of the slots beside the bank or equipment stats, and of equipment, are not announced, so bind once the slot shows its item
				spriteFetched |= acquire(fade, slot);
			}
		}
		return spriteFetched;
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

		// A fade bound during a redraw holds its first frame until the update gives it a start
		final long elapsed = fade.start == NOT_STARTED ? 0 : now - fade.start;
		final int hidden = fade.sprite == null ? fade.startOpacity : HIDDEN;
		if (!visible || elapsed >= fade.duration || fade.original >= hidden || (fade.sprite != null && mustShowNative(fade, slot, now)))
		{
			restore(fade);
			return true;
		}

		final Easing easing = config.easing();
		if (fade.blend != null)
		{
			fade.applied = HIDDEN;
			scaleIn.show(fade.key, slot, fade.blend.at(fade.easing.apply(elapsed / (float) fade.fadeDuration)), 1f, 1f, now);
		}
		else if (fade.sprite == null)
		{
			final float eased = easing.apply(elapsed / (float) fade.fadeDuration);
			fade.applied = fade.startOpacity + (int) ((fade.original - fade.startOpacity) * eased);
		}
		else
		{
			// The overlay draws both effects, so the native sprite stays hidden until they have both finished
			final float startAlpha = 1f - fade.startOpacity / (float) HIDDEN;
			final float alpha = fade.fadeDuration == 0 ? 1f : startAlpha + (1f - startAlpha) * easing.apply(elapsed / (float) fade.fadeDuration);
			fade.applied = HIDDEN;
			scaleIn.show(fade.key, slot, fade.sprite, scaleAt(fade, elapsed, easing), alpha, now);
		}
		slot.setOpacity(fade.applied);
		return false;
	}

	private static float scaleAt(Fade fade, long elapsed, Easing easing)
	{
		if (fade.scaleDuration == 0)
		{
			return 1f;
		}

		final float progress = elapsed / (float) fade.scaleDuration;
		if (fade.pulse)
		{
			// Out to the peak and back, so the animation starts and ends at full size
			return 1f + (fade.scale - 1f) * easing.apply(1f - Math.abs(2f * progress - 1f));
		}
		return fade.scale + (1f - fade.scale) * easing.apply(progress);
	}

	private static boolean isEquipment(Fade fade)
	{
		return fade.key >= InventorySlots.EQUIPMENT_KEY;
	}

	/** A slot is not left invisible if it is dragged, as that is drawn natively, or if the overlay is not drawing its replacement. */
	private boolean mustShowNative(Fade fade, Widget slot, long now)
	{
		return isDragged(slot) || scaleIn.isStalled(fade.key, now);
	}

	private boolean isDragged(Widget slot)
	{
		final Widget dragged = client.isDraggingWidget() ? client.getDraggedWidget() : null;
		return dragged != null && dragged.getParentId() == slot.getParentId() && dragged.getIndex() == slot.getIndex();
	}

	private void restore(Fade fade)
	{
		if (fade.sprite != null)
		{
			scaleIn.remove(fade.key);
		}

		// Only undo our own write; if someone else has changed the opacity since, leave it alone
		if (fade.applied != UNSET && fade.widget.getOpacity() == fade.applied)
		{
			fade.widget.setOpacity(fade.original);
		}
	}
}
