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
import net.runelite.api.EquipmentInventorySlot;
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

		assertTrue(InventorySlots.isActive(client, 0, main));
		assertFalse(InventorySlots.isActive(client, 0, side));
		assertFalse(InventorySlots.isActive(client, 0, bank));

		// Both inventories can be visible for a moment while the bank opens, but the bank's counts
		when(client.getWidget(InterfaceID.Bankside.ITEMS)).thenReturn(bankside);

		assertFalse(InventorySlots.isActive(client, 0, main));
		assertTrue(InventorySlots.isActive(client, 0, side));
		assertFalse(InventorySlots.isActive(client, 0, bank));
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

	private Widget layerWithIcon(int layerId, boolean hidden)
	{
		final Widget layer = mock(Widget.class);
		final Widget icon = mock(Widget.class);
		when(layer.isHidden()).thenReturn(hidden);
		when(layer.getChild(1)).thenReturn(icon);
		when(client.getWidget(layerId)).thenReturn(layer);
		return icon;
	}

	@Test
	public void findsEachEquipmentSlotInWhicheverInterfaceIsVisible()
	{
		final int weapon = InventorySlots.EQUIPMENT_KEY + EquipmentInventorySlot.WEAPON.getSlotIdx();
		final Widget worn = layerWithIcon(InterfaceID.Wornitems.SLOT3, true);
		final Widget stats = layerWithIcon(InterfaceID.Equipment.SLOT3, true);
		final Widget bank = layerWithIcon(InterfaceID.Bankmain.WORNSLOT3, true);
		assertNull(InventorySlots.widget(client, null, weapon));

		when(client.getWidget(InterfaceID.Bankmain.WORNSLOT3).isHidden()).thenReturn(false);
		assertEquals(bank, InventorySlots.widget(client, null, weapon));
		assertTrue(InventorySlots.isActive(client, weapon, bank));
		assertFalse(InventorySlots.isActive(client, weapon, worn));

		when(client.getWidget(InterfaceID.Equipment.SLOT3).isHidden()).thenReturn(false);
		assertEquals(stats, InventorySlots.widget(client, null, weapon));

		when(client.getWidget(InterfaceID.Wornitems.SLOT3).isHidden()).thenReturn(false);
		assertEquals(worn, InventorySlots.widget(client, null, weapon));
	}

	@Test
	public void mapsEveryEquipmentSlotToItsOwnLayersAndLeavesTheRestUnmapped()
	{
		final int[][] expected = {
			{0, InterfaceID.Wornitems.SLOT0}, {1, InterfaceID.Wornitems.SLOT1}, {2, InterfaceID.Wornitems.SLOT2},
			{3, InterfaceID.Wornitems.SLOT3}, {4, InterfaceID.Wornitems.SLOT4}, {5, InterfaceID.Wornitems.SLOT5},
			{7, InterfaceID.Wornitems.SLOT7}, {9, InterfaceID.Wornitems.SLOT9}, {10, InterfaceID.Wornitems.SLOT10},
			{12, InterfaceID.Wornitems.SLOT12}, {13, InterfaceID.Wornitems.SLOT13},
		};
		for (int[] pair : expected)
		{
			final Widget icon = layerWithIcon(pair[1], false);
			assertEquals("slot " + pair[0], icon, InventorySlots.widget(client, null, InventorySlots.EQUIPMENT_KEY + pair[0]));
		}
		// The slot indices with no widget in any interface are never animated
		for (int unmapped : new int[]{6, 8, 11})
		{
			assertNull(InventorySlots.widget(client, null, InventorySlots.EQUIPMENT_KEY + unmapped));
		}
	}

	@Test
	public void usesTheSlotsBesideTheEquipmentStatsScreenWhileItIsOpen()
	{
		final Widget equipmentSide = mock(Widget.class);
		final Widget slot = slotUnder(InterfaceID.EquipmentSide.ITEMS, 385, false);
		when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(inventory);
		when(client.getWidget(InterfaceID.EquipmentSide.ITEMS)).thenReturn(equipmentSide);
		when(equipmentSide.getChild(4)).thenReturn(slot);

		assertEquals(equipmentSide, InventorySlots.active(client));
		assertEquals(slot, InventorySlots.widget(client, InventorySlots.active(client), 4));
		assertTrue(InventorySlots.isActive(client, 4, slot));
		assertFalse(InventorySlots.isActive(client, 4, slotUnder(InterfaceID.Inventory.ITEMS, 385, false)));
		// It is the equipment stats screen being open that moves the slots, not the bank
		assertFalse(InventorySlots.isBanking(client));

		when(equipmentSide.isHidden()).thenReturn(true);
		assertEquals(inventory, InventorySlots.active(client));
	}

	@Test
	public void anEquipmentKeyBeyondTheKnownSlotsHasNoWidgetAndIsNeverActive()
	{
		final Widget icon = layerWithIcon(InterfaceID.Wornitems.SLOT13, false);
		final int beyond = InventorySlots.EQUIPMENT_KEY + EquipmentInventorySlot.AMMO.getSlotIdx() + 1;

		assertEquals("the last known slot is still found", icon, InventorySlots.widget(client, null, beyond - 1));
		assertNull(InventorySlots.widget(client, null, beyond));
		assertNull(InventorySlots.widget(client, null, beyond + 100));
		assertNull(InventorySlots.widget(client, null, Integer.MAX_VALUE));
		assertFalse(InventorySlots.isActive(client, beyond, icon));
		assertFalse(InventorySlots.isActive(client, Integer.MAX_VALUE, icon));
	}
}
