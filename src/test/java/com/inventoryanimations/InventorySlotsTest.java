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

import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class InventorySlotsTest
{
	private final Client client = mock(Client.class);
	private final Widget inventory = mock(Widget.class);
	private final Widget bankside = mock(Widget.class);

	private static Widget slotUnder(int parentId, int itemId, boolean hidden)
	{
		final Widget slot = mock(Widget.class);
		when(slot.getParentId()).thenReturn(parentId);
		when(slot.getItemId()).thenReturn(itemId);
		when(slot.isHidden()).thenReturn(hidden);
		return slot;
	}

	@Test
	public void usesTheInventoryWhenThereIsNoBank()
	{
		when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(inventory);

		assertEquals(inventory, InventorySlots.active(client));
		assertFalse(InventorySlots.isBanking(client));
	}

	@Test
	public void usesTheSlotsBesideTheBankWhileItIsOpen()
	{
		when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(inventory);
		when(client.getWidget(InterfaceID.Bankside.ITEMS)).thenReturn(bankside);
		when(inventory.isHidden()).thenReturn(true);

		assertEquals(bankside, InventorySlots.active(client));
		assertTrue(InventorySlots.isBanking(client));
	}

	@Test
	public void goesBackToTheInventoryOnceTheBankSideIsHidden()
	{
		when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(inventory);
		when(client.getWidget(InterfaceID.Bankside.ITEMS)).thenReturn(bankside);
		when(bankside.isHidden()).thenReturn(true);

		assertEquals(inventory, InventorySlots.active(client));
		assertFalse(InventorySlots.isBanking(client));
	}

	@Test
	public void hasNoSlotsWhenNothingIsLoaded()
	{
		assertNull(InventorySlots.active(client));
	}

	@Test
	public void onlyTheSlotsOnScreenAreActive()
	{
		final Widget main = slotUnder(InterfaceID.Inventory.ITEMS, 385, false);
		final Widget side = slotUnder(InterfaceID.Bankside.ITEMS, 385, false);
		final Widget bank = slotUnder(InterfaceID.Bankmain.ITEMS, 385, false);

		assertTrue(InventorySlots.isActive(client, main));
		assertFalse(InventorySlots.isActive(client, side));
		assertFalse(InventorySlots.isActive(client, bank));

		// Both inventories can be visible for a moment while the bank opens, but the bank's counts
		when(client.getWidget(InterfaceID.Bankside.ITEMS)).thenReturn(bankside);

		assertFalse(InventorySlots.isActive(client, main));
		assertTrue(InventorySlots.isActive(client, side));
		assertFalse(InventorySlots.isActive(client, bank));
	}

	@Test
	public void recognisesBothKindsOfEmptySlot()
	{
		// Slots in the inventory are hidden when empty, while those beside the bank show the empty slot item
		assertTrue(InventorySlots.isEmpty(slotUnder(InterfaceID.Inventory.ITEMS, -1, true)));
		assertTrue(InventorySlots.isEmpty(slotUnder(InterfaceID.Bankside.ITEMS, 6512, false)));
		assertTrue(InventorySlots.isEmpty(slotUnder(InterfaceID.Bankside.ITEMS, -1, false)));
		assertFalse(InventorySlots.isEmpty(slotUnder(InterfaceID.Bankside.ITEMS, 385, false)));
		assertFalse(InventorySlots.isEmpty(slotUnder(InterfaceID.Inventory.ITEMS, 385, false)));
	}
}
