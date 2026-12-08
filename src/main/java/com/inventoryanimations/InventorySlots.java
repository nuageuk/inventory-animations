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

/** Finds the inventory slots on screen, which are beside the bank while it is open and in the inventory tab otherwise. */
final class InventorySlots
{
	/** The item the client shows in an empty slot. */
	/** How long an animation waits for the client to redraw its slot before giving up on it. */
	static final long REDRAW_TIMEOUT_NANOS = 1_000_000_000L;

	private static final int EMPTY_SLOT_ITEM = 6512;

	private InventorySlots()
	{
	}

	/** Returns the widget holding the slots the player is looking at, or null if there is none. */
	static Widget active(Client client)
	{
		return isBanking(client) ? client.getWidget(InterfaceID.Bankside.ITEMS) : client.getWidget(InterfaceID.Inventory.ITEMS);
	}

	static boolean isBanking(Client client)
	{
		final Widget bankside = client.getWidget(InterfaceID.Bankside.ITEMS);
		return bankside != null && !bankside.isHidden();
	}

	/** Whether the slot belongs to the inventory the player is looking at, rather than the one hidden behind it. */
	static boolean isActive(Client client, Widget slot)
	{
		return slot.getParentId() == (isBanking(client) ? InterfaceID.Bankside.ITEMS : InterfaceID.Inventory.ITEMS);
	}

	/** Empty inventory slots are hidden, but those beside the bank are instead drawn showing the empty slot item. */
	static boolean isEmpty(Widget slot)
	{
		final int itemId = slot.getItemId();
		return slot.isHidden() || itemId == -1 || itemId == EMPTY_SLOT_ITEM;
	}
}
