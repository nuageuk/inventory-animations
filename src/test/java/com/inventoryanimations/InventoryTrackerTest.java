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
import net.runelite.api.Item;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class InventoryTrackerTest
{
	private static final int SHARK = 385;
	private static final int LOBSTER = 379;
	private static final int COINS = 995;

	private final InventoryTracker tracker = new InventoryTracker();

	/** Builds an inventory from consecutive (id, quantity) pairs, one pair per slot. */
	private static Item[] inventory(int... idQuantityPairs)
	{
		final Item[] items = new Item[idQuantityPairs.length / 2];
		for (int i = 0; i < items.length; i++)
		{
			items[i] = new Item(idQuantityPairs[i * 2], idQuantityPairs[i * 2 + 1]);
		}
		return items;
	}

	@Before
	public void baseline()
	{
		tracker.update(inventory(SHARK, 1, SHARK, 1, -1, 0, -1, 0, COINS, 100));
	}

	@Test
	public void firstSnapshotIsBaseline()
	{
		final InventoryTracker fresh = new InventoryTracker();
		final InventoryTracker.Changes changes = fresh.update(inventory(SHARK, 1));
		assertTrue(changes.changed.isEmpty());
		assertTrue(changes.appeared.isEmpty());
	}

	@Test
	public void stackGrowthIsReportedAsIncreased()
	{
		final InventoryTracker.Changes changes = tracker.update(inventory(SHARK, 1, SHARK, 1, -1, 0, -1, 0, COINS, 150));

		assertEquals(Arrays.asList(4), changes.increased);
		assertTrue(changes.decreased.isEmpty());
	}

	@Test
	public void stackShrinkageIsReportedAsDecreased()
	{
		final InventoryTracker.Changes changes = tracker.update(inventory(SHARK, 1, SHARK, 1, -1, 0, -1, 0, COINS, 40));

		assertEquals(Arrays.asList(4), changes.decreased);
		assertTrue(changes.increased.isEmpty());
	}

	@Test
	public void unchangedQuantityIsNeitherIncreasedNorDecreased()
	{
		final InventoryTracker.Changes changes = tracker.update(inventory(SHARK, 1, SHARK, 1, -1, 0, -1, 0, COINS, 100));

		assertTrue(changes.increased.isEmpty());
		assertTrue(changes.decreased.isEmpty());
	}

	@Test
	public void appearancesRemovalsAndReplacementsAreNotQuantityChanges()
	{
		// Slot 0 is emptied, slot 2 gains a lobster, and slot 4 swaps its coins for a lobster
		final InventoryTracker.Changes changes = tracker.update(inventory(-1, 0, SHARK, 1, LOBSTER, 1, -1, 0, LOBSTER, 1));

		assertTrue(changes.increased.isEmpty());
		assertTrue(changes.decreased.isEmpty());
	}

	@Test
	public void movesAreNotQuantityChanges()
	{
		final InventoryTracker.Changes changes = tracker.update(inventory(SHARK, 1, -1, 0, SHARK, 1, -1, 0, COINS, 100));

		assertTrue(changes.increased.isEmpty());
		assertTrue(changes.decreased.isEmpty());
	}

	@Test
	public void baselineSnapshotReportsNoQuantityChanges()
	{
		final InventoryTracker fresh = new InventoryTracker();
		final InventoryTracker.Changes changes = fresh.update(inventory(COINS, 5));

		assertTrue(changes.increased.isEmpty());
		assertTrue(changes.decreased.isEmpty());
	}

	@Test
	public void snapshotAfterResetIsBaseline()
	{
		tracker.reset();
		assertTrue(tracker.update(inventory(LOBSTER, 1, -1, 0)).appeared.isEmpty());
	}

	@Test
	public void unchangedInventoryReportsNothing()
	{
		final InventoryTracker.Changes changes = tracker.update(inventory(SHARK, 1, SHARK, 1, -1, 0, -1, 0, COINS, 100));
		assertTrue(changes.changed.isEmpty());
		assertTrue(changes.appeared.isEmpty());
	}

	@Test
	public void pickedUpItemAppears()
	{
		final InventoryTracker.Changes changes = tracker.update(inventory(SHARK, 1, SHARK, 1, LOBSTER, 1, -1, 0, COINS, 100));
		assertEquals(Arrays.asList(2), changes.changed);
		assertEquals(Arrays.asList(2), changes.appeared);
	}

	@Test
	public void removedItemChangesButDoesNotAppear()
	{
		final InventoryTracker.Changes changes = tracker.update(inventory(-1, 0, SHARK, 1, -1, 0, -1, 0, COINS, 100));
		assertEquals(Arrays.asList(0), changes.changed);
		assertTrue(changes.appeared.isEmpty());
	}

	@Test
	public void stackQuantityChangeDoesNotAppear()
	{
		final InventoryTracker.Changes changes = tracker.update(inventory(SHARK, 1, SHARK, 1, -1, 0, -1, 0, COINS, 250));
		assertEquals(Arrays.asList(4), changes.changed);
		assertTrue(changes.appeared.isEmpty());
	}

	@Test
	public void movedItemDoesNotAppear()
	{
		final InventoryTracker.Changes changes = tracker.update(inventory(-1, 0, SHARK, 1, SHARK, 1, -1, 0, COINS, 100));
		assertEquals(Arrays.asList(0, 2), changes.changed);
		assertTrue(changes.appeared.isEmpty());
	}

	@Test
	public void swappedItemsDoNotAppear()
	{
		final InventoryTracker.Changes changes = tracker.update(inventory(COINS, 100, SHARK, 1, -1, 0, -1, 0, SHARK, 1));
		assertEquals(Arrays.asList(0, 4), changes.changed);
		assertTrue(changes.appeared.isEmpty());
	}

	@Test
	public void movingOneOfSeveralDuplicatesDoesNotAppear()
	{
		final InventoryTracker.Changes changes = tracker.update(inventory(SHARK, 1, -1, 0, SHARK, 1, -1, 0, COINS, 100));
		assertTrue(changes.appeared.isEmpty());
	}

	@Test
	public void duplicateArrivalsBeyondDeparturesAppear()
	{
		// One shark moves from slot 0 to slot 2 while a second and third arrive
		final InventoryTracker.Changes changes = tracker.update(inventory(-1, 0, SHARK, 1, SHARK, 1, SHARK, 1, COINS, 100));
		assertEquals(Arrays.asList(0, 2, 3), changes.changed);
		assertEquals(Arrays.asList(3), changes.appeared);
	}

	@Test
	public void replacedItemAppearsAsNewItem()
	{
		final InventoryTracker.Changes changes = tracker.update(inventory(SHARK, 1, LOBSTER, 1, -1, 0, -1, 0, COINS, 100));
		assertEquals(Arrays.asList(1), changes.appeared);
	}

	@Test
	public void stackSplitAppearsBecauseQuantityDiffers()
	{
		// 100 coins become 60 + 40: the 40 is a new stack in a new slot
		final InventoryTracker.Changes changes = tracker.update(inventory(SHARK, 1, SHARK, 1, -1, 0, COINS, 40, COINS, 60));
		assertEquals(Arrays.asList(3), changes.appeared);
	}

	@Test
	public void removedItemIsReportedWithItsPreviousContents()
	{
		final InventoryTracker.Changes changes = tracker.update(inventory(SHARK, 1, SHARK, 1, -1, 0, -1, 0, -1, 0));
		assertEquals(Arrays.asList(4), new ArrayList<>(changes.removed.keySet()));
		assertEquals(COINS, changes.removed.get(4).getId());
		assertEquals(100, changes.removed.get(4).getQuantity());
	}

	@Test
	public void removingOneOfSeveralDuplicatesReportsOnlyThatSlot()
	{
		final InventoryTracker.Changes changes = tracker.update(inventory(SHARK, 1, -1, 0, -1, 0, -1, 0, COINS, 100));
		assertEquals(Arrays.asList(1), new ArrayList<>(changes.removed.keySet()));
		assertEquals(SHARK, changes.removed.get(1).getId());
	}

	@Test
	public void movedAndSwappedItemsAreNotRemoved()
	{
		assertTrue(tracker.update(inventory(-1, 0, SHARK, 1, SHARK, 1, -1, 0, COINS, 100)).removed.isEmpty());
		assertTrue(tracker.update(inventory(COINS, 100, SHARK, 1, SHARK, 1, -1, 0, -1, 0)).removed.isEmpty());
	}

	@Test
	public void removalBeyondArrivalsIsStillReported()
	{
		// Both sharks leave their slots and one reappears elsewhere, so exactly one shark was removed
		final InventoryTracker.Changes changes = tracker.update(inventory(-1, 0, -1, 0, SHARK, 1, -1, 0, COINS, 100));
		assertEquals(1, changes.removed.size());
		assertTrue(changes.appeared.isEmpty());
	}

	@Test
	public void replacedItemIsNotRemoved()
	{
		assertTrue(tracker.update(inventory(SHARK, 1, LOBSTER, 1, -1, 0, -1, 0, COINS, 100)).removed.isEmpty());
	}

	@Test
	public void stackQuantityChangeIsNotRemoved()
	{
		assertTrue(tracker.update(inventory(SHARK, 1, SHARK, 1, -1, 0, -1, 0, COINS, 40)).removed.isEmpty());
	}

	private static final int PIE = 2325;
	private static final int HALF_PIE = 2333;

	@Test
	public void aReplacementIsNotAMoveJustBecauseAnIdenticalItemLeftAnotherSlot()
	{
		final InventoryTracker pies = new InventoryTracker();
		pies.update(inventory(PIE, 1, HALF_PIE, 1, -1, 0));
		final InventoryTracker plain = new InventoryTracker();
		plain.update(inventory(PIE, 1, HALF_PIE, 1, -1, 0));
		final InventoryTracker.Changes unclaimed = plain.update(inventory(HALF_PIE, 1, -1, 0, -1, 0));
		assertTrue("without a click the new half is taken for the old one moving", unclaimed.appeared.isEmpty());
		assertTrue(unclaimed.removed.isEmpty());

		final InventoryTracker.Changes changes = pies.update(inventory(HALF_PIE, 1, -1, 0, -1, 0), java.util.Collections.singletonMap(0, PIE));
		assertEquals(Arrays.asList(0), changes.appeared);
		assertEquals(Arrays.asList(1), new ArrayList<>(changes.removed.keySet()));
	}

	@Test
	public void aReplacementWhoseOldItemMovedElsewhereIsStillAMove()
	{
		tracker.update(inventory(PIE, 1, COINS, 5, -1, 0));
		final InventoryTracker.Changes changes = tracker.update(inventory(COINS, 5, PIE, 1, -1, 0), java.util.Collections.singletonMap(0, PIE));
		assertTrue(changes.appeared.isEmpty());
		assertTrue(changes.removed.isEmpty());
	}

	@Test
	public void aReplacementIsOnlyClaimedForTheItemItWasExpectedToLose()
	{
		tracker.update(inventory(PIE, 1, HALF_PIE, 1, -1, 0));
		final InventoryTracker.Changes changes = tracker.update(inventory(HALF_PIE, 1, -1, 0, -1, 0), java.util.Collections.singletonMap(0, SHARK));
		assertTrue(changes.appeared.isEmpty());
	}

	@Test
	public void aClaimedSlotThatOnlyChangedQuantityIsNotReplaced()
	{
		tracker.update(inventory(PIE, 3, HALF_PIE, 1));
		final InventoryTracker.Changes changes = tracker.update(inventory(PIE, 2, HALF_PIE, 1), java.util.Collections.singletonMap(0, PIE));
		assertTrue(changes.appeared.isEmpty());
		assertEquals(Arrays.asList(0), changes.decreased);
	}

	@Test
	public void aClaimedSlotThatEmptiedIsRemovedNotReplaced()
	{
		tracker.update(inventory(PIE, 1, -1, 0));
		final InventoryTracker.Changes changes = tracker.update(inventory(-1, 0, -1, 0), java.util.Collections.singletonMap(0, PIE));
		assertTrue(changes.appeared.isEmpty());
		assertEquals(Arrays.asList(0), new ArrayList<>(changes.removed.keySet()));
	}

	@Test
	public void twoReplacementsThatEachBecomeTheOthersOldItemAreBothReplaced()
	{
		tracker.update(inventory(PIE, 1, HALF_PIE, 1, -1, 0));
		final java.util.Map<Integer, Integer> claims = new java.util.HashMap<>();
		claims.put(0, PIE);
		claims.put(1, HALF_PIE);
		final InventoryTracker.Changes changes = tracker.update(inventory(HALF_PIE, 1, 7, 1, -1, 0), claims);
		assertEquals(Arrays.asList(0, 1), changes.appeared);
	}

	@Test
	public void twoReplacedSlotsThatSwapTheirItemsAreMoves()
	{
		tracker.update(inventory(PIE, 1, HALF_PIE, 1, -1, 0));
		final java.util.Map<Integer, Integer> claims = new java.util.HashMap<>();
		claims.put(0, PIE);
		claims.put(1, HALF_PIE);
		final InventoryTracker.Changes changes = tracker.update(inventory(HALF_PIE, 1, PIE, 1, -1, 0), claims);
		assertTrue(changes.appeared.isEmpty());
		assertTrue(changes.removed.isEmpty());
	}

	private static final int GRIMY_HERB = 199;
	private static final int CLEAN_HERB = 249;
	private static final int LEATHER = 1741;
	private static final int GLOVES = 1059;
	private static final int LOGS = 1511;
	private static final int NOTED_LOGS = 1512;

	@Test
	public void cleaningOneHerbOfSeveralAppearsAsTheCleanHerbOnly()
	{
		tracker.update(inventory(GRIMY_HERB, 1, GRIMY_HERB, 1, -1, 0));
		final InventoryTracker.Changes changes = tracker.update(inventory(CLEAN_HERB, 1, GRIMY_HERB, 1, -1, 0));
		assertEquals(Arrays.asList(0), changes.appeared);
		assertTrue(changes.removed.isEmpty());
	}

	@Test
	public void craftingSomethingThatAlreadyExistsElsewhereStillAppears()
	{
		tracker.update(inventory(LEATHER, 1, GLOVES, 1, -1, 0));
		final InventoryTracker.Changes changes = tracker.update(inventory(GLOVES, 1, GLOVES, 1, -1, 0));
		assertEquals(Arrays.asList(0), changes.appeared);
		assertTrue(changes.removed.isEmpty());
	}

	@Test
	public void unnotingAStackIsAReplacementNotAMove()
	{
		tracker.update(inventory(NOTED_LOGS, 5, -1, 0));
		final InventoryTracker.Changes changes = tracker.update(inventory(LOGS, 1, LOGS, 1));
		assertEquals(Arrays.asList(0, 1), changes.appeared);
	}

	@Test
	public void splittingAStackKeepsTheRemainderAndAddsTheSplitPart()
	{
		tracker.update(inventory(COINS, 100, -1, 0));
		final InventoryTracker.Changes changes = tracker.update(inventory(COINS, 40, COINS, 60));
		assertEquals(Arrays.asList(0), changes.decreased);
		assertEquals(Arrays.asList(1), changes.appeared);
	}

	@Test
	public void movingAStackWhileItsQuantityChangesIsConservativelyARemovalAndAnAppearance()
	{
		tracker.update(inventory(COINS, 100, -1, 0));
		final InventoryTracker.Changes changes = tracker.update(inventory(-1, 0, COINS, 90));
		assertEquals(Arrays.asList(1), changes.appeared);
		assertEquals(Arrays.asList(0), new ArrayList<>(changes.removed.keySet()));
	}
}
