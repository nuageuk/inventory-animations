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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Item;

/**
 * Compares successive inventory snapshots to find slots whose contents changed.
 * An item that merely moved, or swapped with another, is reported as neither appeared nor removed.
 */
class InventoryTracker
{
	private static final int EMPTY = -1;

	static class Changes
	{
		/** Slots whose item id or quantity differs from the previous snapshot. */
		final List<Integer> changed = new ArrayList<>();
		/** What each changed slot held before, if it was not empty. */
		final Map<Integer, Item> before = new LinkedHashMap<>();
		/** Slots that now hold an item which did not previously exist elsewhere in the inventory. */
		final List<Integer> appeared = new ArrayList<>();
		/** Slots that are now empty, with the item that was removed from each. Moves and replacements are excluded. */
		final Map<Integer, Item> removed = new LinkedHashMap<>();
		/** Slots whose item stayed the same but whose stack grew or shrank. */
		final List<Integer> increased = new ArrayList<>();
		final List<Integer> decreased = new ArrayList<>();
	}

	private int[] ids;
	private int[] quantities;

	/**
	 * Records a snapshot and returns what changed since the previous one.
	 * The first snapshot after construction or {@link #reset()} is a baseline and reports nothing.
	 */
	Changes update(Item[] items)
	{
		final int[] newIds = new int[items.length];
		final int[] newQuantities = new int[items.length];
		for (int i = 0; i < items.length; i++)
		{
			newIds[i] = items[i] == null ? EMPTY : items[i].getId();
			newQuantities[i] = items[i] == null ? 0 : items[i].getQuantity();
		}

		final Changes changes = new Changes();
		if (ids != null)
		{
			diff(newIds, newQuantities, changes);
		}
		ids = newIds;
		quantities = newQuantities;
		return changes;
	}

	void reset()
	{
		ids = null;
		quantities = null;
	}

	private void diff(int[] newIds, int[] newQuantities, Changes changes)
	{
		// Items that left a slot or arrived in one, ignoring same-item quantity changes
		final List<Integer> left = new ArrayList<>();
		final List<Integer> arrived = new ArrayList<>();
		for (int slot = 0; slot < newIds.length; slot++)
		{
			final int oldId = slot < ids.length ? ids[slot] : EMPTY;
			final int oldQuantity = slot < ids.length ? quantities[slot] : 0;
			if (oldId == newIds[slot] && oldQuantity == newQuantities[slot])
			{
				continue;
			}

			changes.changed.add(slot);
			if (oldId != EMPTY)
			{
				changes.before.put(slot, new Item(oldId, oldQuantity));
			}
			if (oldId == newIds[slot])
			{
				(newQuantities[slot] > oldQuantity ? changes.increased : changes.decreased).add(slot);
			}
			else
			{
				if (oldId != EMPTY)
				{
					left.add(slot);
				}
				if (newIds[slot] != EMPTY)
				{
					arrived.add(slot);
				}
			}
		}

		// Pair each arrival with at most one identical departure; a pair is a move or swap
		for (int slot : arrived)
		{
			final int match = findDeparture(left, slot, newIds, newQuantities);
			if (match == -1)
			{
				changes.appeared.add(slot);
			}
			else
			{
				left.remove(Integer.valueOf(match));
			}
		}

		for (int slot : left)
		{
			if (newIds[slot] == EMPTY)
			{
				changes.removed.put(slot, changes.before.get(slot));
			}
		}
	}

	private int findDeparture(List<Integer> left, int arrivedSlot, int[] newIds, int[] newQuantities)
	{
		for (int slot : left)
		{
			if (ids[slot] == newIds[arrivedSlot] && quantities[slot] == newQuantities[arrivedSlot])
			{
				return slot;
			}
		}
		return -1;
	}
}
