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
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetUtil;

/**
 * Finds the slots on screen. Each animated slot has a key: inventory slots use their index, and equipment slots
 * use {@link #EQUIPMENT_KEY} plus their {@link EquipmentInventorySlot} index, so the two never collide.
 * The inventory slots are in a panel beside the bank (or its worn equipment view), equipment stats screen, shop, deposit box, Grand Exchange, price checker or death's coffer while one is open,
 * and in the inventory tab otherwise. Only widgets that show the player's own inventory are listed, never the stock, offers or storage beside them.
 */
final class InventorySlots
{
	/** How long an animation waits for the client to redraw its slot before giving up on it. */
	static final long REDRAW_TIMEOUT_NANOS = 1_000_000_000L;

	/**
	 * The inventories shown in place of the inventory tab, each a container of slots in inventory order. Their empty slots differ:
	 * hidden or visible with the empty slot item, or visible and holding nothing. The bank shows its worn equipment view with
	 * {@link InterfaceID.Bankside#WORNOPS} in place of {@link InterfaceID.Bankside#ITEMS}, which is then hidden.
	 */
	private static final int[] SIDE_INVENTORIES = {
		InterfaceID.Bankside.ITEMS, InterfaceID.Bankside.WORNOPS, InterfaceID.EquipmentSide.ITEMS, InterfaceID.Shopside.ITEMS, InterfaceID.BankDepositbox.INVENTORY,
		InterfaceID.GeOffersSide.ITEMS, InterfaceID.GePricecheckerSide.ITEMS, InterfaceID.DeathCofferSide.ITEMS
	};

	/** What the offer and confirmation screens of a trade show, during which nothing is animated. */
	private static final int[] TRADING = {InterfaceID.Tradeside.SIDE_LAYER, InterfaceID.Trademain.CONTAINER, InterfaceID.Tradeconfirm.UNIVERSE};

	/** The key of the first equipment slot, which is above every inventory slot. */
	static final int EQUIPMENT_KEY = 100;

	/** The item the client shows in an empty slot. */
	private static final int EMPTY_SLOT_ITEM = ItemID.BLANKOBJECT;

	/** The item icon is the second child of each equipment slot's layer. */
	private static final int EQUIPMENT_ICON_CHILD = 1;

	/** Per equipment slot, the layer in the worn equipment tab, the equipment stats screen, the bank and the deposit box. */
	private static final int[][] EQUIPMENT_LAYERS = new int[EquipmentInventorySlot.AMMO.getSlotIdx() + 1][];

	static
	{
		EQUIPMENT_LAYERS[EquipmentInventorySlot.HEAD.getSlotIdx()] = new int[]{InterfaceID.Wornitems.SLOT0, InterfaceID.Equipment.SLOT0, InterfaceID.Bankmain.WORNSLOT0, InterfaceID.BankDepositbox.SLOT0};
		EQUIPMENT_LAYERS[EquipmentInventorySlot.CAPE.getSlotIdx()] = new int[]{InterfaceID.Wornitems.SLOT1, InterfaceID.Equipment.SLOT1, InterfaceID.Bankmain.WORNSLOT1, InterfaceID.BankDepositbox.SLOT1};
		EQUIPMENT_LAYERS[EquipmentInventorySlot.AMULET.getSlotIdx()] = new int[]{InterfaceID.Wornitems.SLOT2, InterfaceID.Equipment.SLOT2, InterfaceID.Bankmain.WORNSLOT2, InterfaceID.BankDepositbox.SLOT2};
		EQUIPMENT_LAYERS[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new int[]{InterfaceID.Wornitems.SLOT3, InterfaceID.Equipment.SLOT3, InterfaceID.Bankmain.WORNSLOT3, InterfaceID.BankDepositbox.SLOT3};
		EQUIPMENT_LAYERS[EquipmentInventorySlot.BODY.getSlotIdx()] = new int[]{InterfaceID.Wornitems.SLOT4, InterfaceID.Equipment.SLOT4, InterfaceID.Bankmain.WORNSLOT4, InterfaceID.BankDepositbox.SLOT4};
		EQUIPMENT_LAYERS[EquipmentInventorySlot.SHIELD.getSlotIdx()] = new int[]{InterfaceID.Wornitems.SLOT5, InterfaceID.Equipment.SLOT5, InterfaceID.Bankmain.WORNSLOT5, InterfaceID.BankDepositbox.SLOT5};
		EQUIPMENT_LAYERS[EquipmentInventorySlot.LEGS.getSlotIdx()] = new int[]{InterfaceID.Wornitems.SLOT7, InterfaceID.Equipment.SLOT7, InterfaceID.Bankmain.WORNSLOT7, InterfaceID.BankDepositbox.SLOT7};
		EQUIPMENT_LAYERS[EquipmentInventorySlot.GLOVES.getSlotIdx()] = new int[]{InterfaceID.Wornitems.SLOT9, InterfaceID.Equipment.SLOT9, InterfaceID.Bankmain.WORNSLOT9, InterfaceID.BankDepositbox.SLOT9};
		EQUIPMENT_LAYERS[EquipmentInventorySlot.BOOTS.getSlotIdx()] = new int[]{InterfaceID.Wornitems.SLOT10, InterfaceID.Equipment.SLOT10, InterfaceID.Bankmain.WORNSLOT10, InterfaceID.BankDepositbox.SLOT10};
		EQUIPMENT_LAYERS[EquipmentInventorySlot.RING.getSlotIdx()] = new int[]{InterfaceID.Wornitems.SLOT12, InterfaceID.Equipment.SLOT12, InterfaceID.Bankmain.WORNSLOT12, InterfaceID.BankDepositbox.SLOT12};
		EQUIPMENT_LAYERS[EquipmentInventorySlot.AMMO.getSlotIdx()] = new int[]{InterfaceID.Wornitems.SLOT13, InterfaceID.Equipment.SLOT13, InterfaceID.Bankmain.WORNSLOT13, InterfaceID.BankDepositbox.SLOT13};
	}

	private InventorySlots()
	{
	}

	/** Returns the widget holding the inventory slots the player is looking at, or null if there is none or a trade is open. */
	static Widget active(Client client)
	{
		return isShown(client, TRADING) ? null : client.getWidget(activeId(client));
	}

	/** Whether the widget is one of the inventories that stand in for the inventory tab. */
	static boolean isSideInventory(int widgetId)
	{
		return contains(SIDE_INVENTORIES, widgetId);
	}

	/** Whether the interface group holds one of them. */
	static boolean isSideInventoryGroup(int groupId)
	{
		return isInGroup(SIDE_INVENTORIES, groupId);
	}

	/** Whether the interface group is part of a trade. */
	static boolean isTradingGroup(int groupId)
	{
		return isInGroup(TRADING, groupId);
	}

	private static boolean isInGroup(int[] ids, int groupId)
	{
		for (int id : ids)
		{
			if (WidgetUtil.componentToInterface(id) == groupId)
			{
				return true;
			}
		}
		return false;
	}

	private static boolean contains(int[] ids, int id)
	{
		for (int candidate : ids)
		{
			if (candidate == id)
			{
				return true;
			}
		}
		return false;
	}

	private static boolean isShown(Client client, int... ids)
	{
		for (int id : ids)
		{
			final Widget widget = client.getWidget(id);
			if (widget != null && !widget.isHidden())
			{
				return true;
			}
		}
		return false;
	}

	private static int activeId(Client client)
	{
		for (int id : SIDE_INVENTORIES)
		{
			if (isShown(client, id))
			{
				return id;
			}
		}
		return InterfaceID.Inventory.ITEMS;
	}

	/**
	 * Returns the widget currently showing the slot with the given key, or null if it is not on screen.
	 * Of an equipment slot, this is its icon in whichever equipment interface is visible.
	 * Inventory slots are looked up in the given {@link #active} widget, which lets a caller resolve many slots at once.
	 */
	static Widget widget(Client client, Widget items, int key)
	{
		if (key < EQUIPMENT_KEY)
		{
			return items == null ? null : items.getChild(key);
		}

		final int slotIndex = key - EQUIPMENT_KEY;
		final int[] layers = slotIndex < EQUIPMENT_LAYERS.length ? EQUIPMENT_LAYERS[slotIndex] : null;
		if (layers == null)
		{
			return null;
		}

		for (int id : layers)
		{
			final Widget layer = client.getWidget(id);
			if (layer != null && !layer.isHidden())
			{
				return layer.getChild(EQUIPMENT_ICON_CHILD);
			}
		}
		return null;
	}

	/** Whether the bank or a deposit box is open. */
	static boolean isBanking(Client client)
	{
		return isShown(client, InterfaceID.Bankside.ITEMS, InterfaceID.Bankside.WORNOPS, InterfaceID.BankDepositbox.INVENTORY);
	}

	/** Whether the widget is the one on screen for the key, rather than one hidden behind it. */
	static boolean isActive(Client client, int key, Widget slot)
	{
		if (key >= EQUIPMENT_KEY)
		{
			return widget(client, null, key) == slot;
		}
		return !isShown(client, TRADING) && slot.getParentId() == activeId(client);
	}

	/** Empty inventory slots are hidden, but those beside the bank are instead drawn showing the empty slot item. */
	static boolean isEmpty(Widget slot)
	{
		final int itemId = slot.getItemId();
		return slot.isHidden() || itemId == -1 || itemId == EMPTY_SLOT_ITEM;
	}
}
