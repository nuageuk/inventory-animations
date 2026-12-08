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
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Item;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Checks the tracker against every pair of small inventories, rather than against hand-picked examples.
 * Each slot holds nothing, an unstackable item of kind 1 or 2, or a stack of item 3 of one of two sizes, so that identical items,
 * stacks that differ only in size and items of another kind all meet in every arrangement.
 */
public class InventoryTrackerModelTest
{
	private static final int SLOTS = 4;
	private static final int[][] CONTENTS = {{-1, 0}, {1, 1}, {2, 1}, {3, 5}, {3, 9}};

	private static Item[] items(int state)
	{
		final Item[] items = new Item[SLOTS];
		for (int slot = 0; slot < SLOTS; slot++)
		{
			final int[] content = CONTENTS[state % CONTENTS.length];
			state /= CONTENTS.length;
			items[slot] = new Item(content[0], content[1]);
		}
		return items;
	}

	private static int states()
	{
		return (int) Math.pow(CONTENTS.length, SLOTS);
	}

	private static String key(Item item)
	{
		return item.getId() + "x" + item.getQuantity();
	}

	private static String describe(Item[] items)
	{
		final StringBuilder text = new StringBuilder();
		for (Item item : items)
		{
			text.append(item.getId() == -1 ? "-" : key(item)).append(' ');
		}
		return text.toString();
	}

	private static Map<String, Integer> count(Item[] items, List<Integer> slots)
	{
		final Map<String, Integer> counts = new HashMap<>();
		for (int slot : slots)
		{
			counts.merge(key(items[slot]), 1, Integer::sum);
		}
		return counts;
	}

	private static InventoryTracker.Changes diff(Item[] before, Item[] after, Map<Integer, Integer> claims)
	{
		final InventoryTracker tracker = new InventoryTracker();
		tracker.update(before);
		return tracker.update(after, claims);
	}

	@Test
	public void everyReportIsConsistentWithTheSnapshotsWhateverTheOrder()
	{
		for (int from = 0; from < states(); from++)
		{
			for (int to = 0; to < states(); to++)
			{
				final Item[] before = items(from);
				final Item[] after = items(to);
				final String where = describe(before) + "-> " + describe(after);
				final InventoryTracker.Changes changes = diff(before, after, Collections.emptyMap());

				// Slots that changed are exactly those whose id or quantity differ
				final List<Integer> differing = new ArrayList<>();
				for (int slot = 0; slot < SLOTS; slot++)
				{
					if (before[slot].getId() != after[slot].getId() || before[slot].getQuantity() != after[slot].getQuantity())
					{
						differing.add(slot);
					}
				}
				assertEquals(where, differing, changes.changed);

				// Appeared slots hold something new; removed ones are now empty and report what they held
				for (int slot : changes.appeared)
				{
					assertTrue(where, after[slot].getId() != -1 && before[slot].getId() != after[slot].getId());
				}
				for (Map.Entry<Integer, Item> removed : changes.removed.entrySet())
				{
					assertEquals(where, -1, after[removed.getKey()].getId());
					assertEquals(where, key(before[removed.getKey()]), key(removed.getValue()));
				}
				for (int slot : changes.increased)
				{
					assertTrue(where, before[slot].getId() == after[slot].getId() && after[slot].getQuantity() > before[slot].getQuantity());
				}
				for (int slot : changes.decreased)
				{
					assertTrue(where, before[slot].getId() == after[slot].getId() && after[slot].getQuantity() < before[slot].getQuantity());
				}

				// An item is only new, or gone, by as many as there are more of it afterwards than before, among slots that changed item
				final List<Integer> left = new ArrayList<>();
				final List<Integer> arrived = new ArrayList<>();
				for (int slot : differing)
				{
					if (before[slot].getId() != after[slot].getId())
					{
						if (before[slot].getId() != -1)
						{
							left.add(slot);
						}
						if (after[slot].getId() != -1)
						{
							arrived.add(slot);
						}
					}
				}
				final Map<String, Integer> arrivals = count(after, arrived);
				final Map<String, Integer> departures = count(before, left);
				final Map<String, Integer> expectedAppeared = new HashMap<>();
				arrivals.forEach((item, n) ->
				{
					if (n - departures.getOrDefault(item, 0) > 0)
					{
						expectedAppeared.put(item, n - departures.getOrDefault(item, 0));
					}
				});
				assertEquals(where, expectedAppeared, count(after, changes.appeared));
			}
		}
	}

	@Test
	public void rearrangingItemsNeverAppearsOrRemovesAnythingWhateverIsClaimed()
	{
		for (int from = 0; from < states(); from++)
		{
			final Item[] before = items(from);
			if (holdsTwoStacks(before))
			{
				// The game merges stacks of one item, so a rearrangement never starts from two
				continue;
			}
			final List<Integer> order = new ArrayList<>(Arrays.asList(0, 1, 2, 3));
			permute(order, 0, before);
		}
	}

	private static boolean holdsTwoStacks(Item[] items)
	{
		return Arrays.stream(items).filter(item -> item.getId() == 3).count() > 1;
	}

	private void permute(List<Integer> order, int index, Item[] before)
	{
		if (index == order.size())
		{
			final Item[] after = new Item[SLOTS];
			for (int slot = 0; slot < SLOTS; slot++)
			{
				after[slot] = before[order.get(slot)];
			}
			// Every set of slots that could have an eat click waiting, claiming the item each holds
			for (int mask = 0; mask < 1 << SLOTS; mask++)
			{
				final Map<Integer, Integer> claims = new HashMap<>();
				for (int slot = 0; slot < SLOTS; slot++)
				{
					if ((mask >> slot & 1) != 0)
					{
						claims.put(slot, before[slot].getId());
					}
				}
				final InventoryTracker.Changes changes = diff(before, after, claims);
				final String where = describe(before) + "-> " + describe(after) + "claims " + claims;
				if (!changes.appeared.isEmpty() || !changes.removed.isEmpty())
				{
					fail("a rearrangement was reported as appearing or removing: " + where + changes.appeared + changes.removed);
				}
			}
			return;
		}
		for (int i = index; i < order.size(); i++)
		{
			Collections.swap(order, index, i);
			permute(order, index + 1, before);
			Collections.swap(order, index, i);
		}
	}

	@Test
	public void aClaimNeverChangesWhatHappenedToASlotThatWasNotClaimed()
	{
		// A claim only decides whether a replacement is a move, so a slot that is empty afterwards is removed or a move exactly as without it
		for (int from = 0; from < states(); from++)
		{
			for (int to = 0; to < states(); to++)
			{
				final Item[] before = items(from);
				final Item[] after = items(to);
				for (int claimed = 0; claimed < SLOTS; claimed++)
				{
					if (before[claimed].getId() == -1)
					{
						continue;
					}
					final InventoryTracker.Changes plain = diff(before, after, Collections.emptyMap());
					final InventoryTracker.Changes claim = diff(before, after, Collections.singletonMap(claimed, before[claimed].getId()));
					final String where = describe(before) + "-> " + describe(after) + "claim " + claimed;
					// Quantities and the slots that changed are never affected
					assertEquals(where, plain.changed, claim.changed);
					assertEquals(where, plain.increased, claim.increased);
					assertEquals(where, plain.decreased, claim.decreased);
					// A claim can add the claimed slot as an appearance, and can then free a departure that was paired with it
					final List<Integer> extra = new ArrayList<>(claim.appeared);
					extra.removeAll(plain.appeared);
					assertTrue(where, claim.appeared.containsAll(plain.appeared) || extra.isEmpty() || extra.equals(Collections.singletonList(claimed)));
					for (int slot : claim.appeared)
					{
						if (!plain.appeared.contains(slot) && slot != claimed)
						{
							fail("a claim made another slot appear: " + where);
						}
					}
				}
			}
		}
	}
}
