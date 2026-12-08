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

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The worn equipment panel of the deposit box and the bank's worn equipment view, as the diagnostic build found them.
 * The deposit box draws worn items in {@code BankDepositbox.SLOTn} layers beside its inventory. The bank's worn view hides
 * {@code Bankside.ITEMS} and shows its inventory in {@code Bankside.WORNOPS}, which has the same slots.
 */
public class BankEquipmentPanelsTest extends PluginHarness
{
	private static final int WEAPON = EquipmentInventorySlot.WEAPON.getSlotIdx();
	private static final int BODY = EquipmentInventorySlot.BODY.getSlotIdx();
	private static final int BODY_LAYER = InterfaceID.BankDepositbox.SLOT4;
	private static final int WEAPON_LAYER = InterfaceID.BankDepositbox.SLOT3;
	private static final int PLATE = PIE;

	/** The panel beside the worn items, and how it shows its empty slots. */
	private static class Side
	{
		private final String name;
		private final int id;
		private final int weaponLayer;
		private final int bodyLayer;

		private Side(String name, int id, int weaponLayer, int bodyLayer)
		{
			this.name = name;
			this.id = id;
			this.weaponLayer = weaponLayer;
			this.bodyLayer = bodyLayer;
		}
	}

	private static final Side[] SIDES = {
		new Side("deposit box", InterfaceID.BankDepositbox.INVENTORY, WEAPON_LAYER, BODY_LAYER),
		new Side("bank worn view", InterfaceID.Bankside.WORNOPS, InterfaceID.Bankmain.WORNSLOT3, InterfaceID.Bankmain.WORNSLOT4),
	};

	private final Item[] worn = new Item[14];
	private FakeSlot weaponIcon;
	private FakeSlot bodyIcon;

	private FakeSlot layer(int layerId, Rectangle bounds)
	{
		final Widget layer = mock(Widget.class);
		when(layer.isHidden()).thenReturn(false);
		final FakeSlot icon = new FakeSlot(layerId, 1, bounds, Empty.HIDDEN_ITEM);
		when(layer.getChild(1)).thenReturn(icon.widget);
		when(client.getWidget(layerId)).thenReturn(layer);
		return icon;
	}

	private void wornChange(int weapon, int body)
	{
		java.util.Arrays.fill(worn, new Item(EMPTY_ID, 0));
		worn[WEAPON] = new Item(weapon, weapon == EMPTY_ID ? 0 : 1);
		worn[BODY] = new Item(body, body == EMPTY_ID ? 0 : 1);
		final ItemContainer container = mock(ItemContainer.class);
		when(container.getItems()).thenReturn(worn.clone());
		plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.WORN, container));
	}

	/** Opens the interface with the given worn items already on show, as the player first sees them. */
	private void opened(Side side, int weapon, int body, int... inventory) throws Exception
	{
		closePanels();
		have(inventory);
		if (side.id == InterfaceID.Bankside.WORNOPS)
		{
			final Widget hiddenItems = mock(Widget.class);
			when(hiddenItems.isHidden()).thenReturn(true);
			when(client.getWidget(InterfaceID.Bankside.ITEMS)).thenReturn(hiddenItems);
			openPanels.add(InterfaceID.Bankside.ITEMS);
		}
		open(side.id, Empty.SHOWN_ITEM, 0, false);
		weaponIcon = layer(side.weaponLayer, new Rectangle(150, 80, 36, 32));
		bodyIcon = layer(side.bodyLayer, new Rectangle(150, 40, 36, 32));
		openPanels.add(side.weaponLayer);
		openPanels.add(side.bodyLayer);
		wornChange(weapon, body);
		weaponIcon.item.set(weapon);
		bodyIcon.item.set(body);
		frame(5000);
	}

	private int weaponCentre(BufferedImage canvas)
	{
		return canvas.getRGB(168, 96);
	}

	private int bodyCentre(BufferedImage canvas)
	{
		return canvas.getRGB(168, 56);
	}

	private void wornLeaves(int weapon, int body)
	{
		wornChange(weapon, body);
		weaponIcon.item.set(weapon);
		bodyIcon.item.set(body);
	}

	@Test
	public void bankingOneWornItemFadesItOutOfItsOwnSlot() throws Exception
	{
		for (Side side : SIDES)
		{
			opened(side, SWORD, PLATE);
			wornLeaves(EMPTY_ID, PLATE);

			final BufferedImage canvas = frame(20);
			assertEquals(side.name + ": the sword leaves its slot", 0xFFFFFFFF, weaponCentre(canvas));
			assertEquals(side.name + ": the other worn item is left alone", 0, bodyCentre(canvas));
			assertEquals(0, weaponIcon.opacity.get());
			assertEquals(0, bodyIcon.opacity.get());
			assertEquals(side.name + ": it is gone once the fade ends", 0, weaponCentre(frame(3000)));
		}
	}

	@Test
	public void depositingAllWornItemsFadesEachOneOut() throws Exception
	{
		for (Side side : SIDES)
		{
			opened(side, SWORD, PLATE);
			wornLeaves(EMPTY_ID, EMPTY_ID);

			final BufferedImage canvas = frame(20);
			assertEquals(side.name, 0xFFFFFFFF, weaponCentre(canvas));
			assertNotEquals(side.name, 0, bodyCentre(canvas));
			final BufferedImage later = frame(3000);
			assertEquals(side.name, 0, weaponCentre(later));
			assertEquals(side.name, 0, bodyCentre(later));
		}
	}

	@Test
	public void removingWornEquipmentIntoTheAdjacentInventoryAnimatesBothSides() throws Exception
	{
		for (Side side : SIDES)
		{
			opened(side, SWORD, EMPTY_ID, SHARK);
			// The container updates are separate, and the worn panel and the inventory are redrawn independently
			wornLeaves(EMPTY_ID, EMPTY_ID);
			update(SHARK, SWORD);
			frame(10);

			assertTouched(1);
			final BufferedImage canvas = frame(60);
			assertNotEquals(side.name + ": the sword leaves the worn panel", 0, weaponCentre(frame(20)));
			assertNotEquals(side.name + ": the sword arrives in the inventory", 0, centre(canvas, 1));
			assertEquals(side.name + ": the shark is left alone", 0, centre(canvas, 0));
			assertNative(frame(3000), 0, 1);
			assertEquals(0, weaponIcon.opacity.get());
		}
	}

	@Test
	public void aWornItemFadesInWhenItIsWornFromTheAdjacentInventory() throws Exception
	{
		for (Side side : SIDES)
		{
			opened(side, EMPTY_ID, EMPTY_ID, SWORD, SHARK);
			click("Wear", MenuAction.CC_OP, side.id, 0, SWORD);
			wornLeaves(SWORD, EMPTY_ID);
			update(EMPTY_ID, SHARK);
			frame(10);

			assertEquals(side.name + ": the worn icon is held back while it fades in", 255, weaponIcon.opacity.get());
			assertEquals(side.name + ": the sword leaves the inventory", 0xFFFFFFFF, centre(frame(20), 0));
			assertNotEquals(side.name + ": the sword appears in the worn panel", 0, weaponCentre(frame(60)));
			frame(3000);
			assertEquals(0, weaponIcon.opacity.get());
			assertEquals(0, slots[0].opacity.get());
		}
	}

	@Test
	public void depositingFromTheAdjacentInventoryFadesTheItemOutOfItsSlot() throws Exception
	{
		for (Side side : SIDES)
		{
			opened(side, SWORD, EMPTY_ID, SHARK, PIE);
			click("Deposit", MenuAction.CC_OP_LOW_PRIORITY, side.id, 1, PIE);
			update(SHARK);

			final BufferedImage canvas = frame(20);
			assertEquals(side.name + ": the pie leaves from its own slot", 0xFFFF0000, centre(canvas, 1));
			assertEquals(side.name, 0, centre(canvas, 0));
			assertEquals(side.name + ": the worn sword is untouched", 0, weaponCentre(canvas));
			assertNative(frame(3000), 0, 1);
		}
	}

	@Test
	public void changesToWornAndInventoryItemsInOneTickAreBothAnimated() throws Exception
	{
		for (Side side : SIDES)
		{
			opened(side, SWORD, EMPTY_ID, SHARK);
			wornLeaves(EMPTY_ID, PLATE);
			update(SHARK, SWORD);
			frame(10);

			assertEquals(255, bodyIcon.opacity.get());
			assertTouched(1);
			frame(60);
			assertNotEquals(side.name, 0, centre(frame(60), 1));
			assertNotEquals(side.name, 0, bodyCentre(frame(60)));
			frame(3000);
			assertEquals(0, bodyIcon.opacity.get());
			assertNative(frame(3000), 0, 1);
		}
	}

	@Test
	public void openingTheInterfaceAnimatesNothing() throws Exception
	{
		for (Side side : SIDES)
		{
			opened(side, SWORD, PLATE, SHARK);
			// The server resends the same containers when an interface opens
			wornChange(SWORD, PLATE);
			update(SHARK);
			final BufferedImage canvas = frame(60);
			assertEquals(side.name, 0, weaponCentre(canvas));
			assertEquals(side.name, 0, bodyCentre(canvas));
			assertEquals(0, weaponIcon.opacity.get());
			assertNative(canvas, 0);
		}
	}

	@Test
	public void bothSidesFollowTheBankingSetting() throws Exception
	{
		doReturn(false).when(config).animateWhileBanking();
		for (Side side : SIDES)
		{
			opened(side, SWORD, EMPTY_ID, SHARK);
			wornLeaves(EMPTY_ID, EMPTY_ID);
			update(SHARK, SWORD);

			final BufferedImage canvas = frame(20);
			assertEquals(side.name, 0, weaponCentre(canvas));
			assertEquals(0, weaponIcon.opacity.get());
			assertNative(frame(60), 0, 1);
		}
	}

	@Test
	public void switchingBetweenTheBankViewsLeavesEverySlotNative() throws Exception
	{
		// The inventory and worn views are two widgets in one interface, so switching loads nothing and announces nothing
		opened(SIDES[1], SWORD, EMPTY_ID, SHARK);
		final FakeSlot wornViewSlot = slots[1];
		update(SHARK, SWORD);
		frame(10);
		assertTouched(1);

		final Widget hiddenWorn = mock(Widget.class);
		when(hiddenWorn.isHidden()).thenReturn(true);
		when(client.getWidget(InterfaceID.Bankside.WORNOPS)).thenReturn(hiddenWorn);
		final Widget items = mock(Widget.class);
		when(items.isHidden()).thenReturn(false);
		final FakeSlot[] bankSlots = new FakeSlot[8];
		for (int i = 0; i < bankSlots.length; i++)
		{
			bankSlots[i] = new FakeSlot(InterfaceID.Bankside.ITEMS, i, bounds(i), Empty.SHOWN_ITEM);
			bankSlots[i].item.set(contents[i]);
			when(items.getChild(i)).thenReturn(bankSlots[i].widget);
		}
		when(client.getWidget(InterfaceID.Bankside.ITEMS)).thenReturn(items);

		final BufferedImage canvas = frame(60);
		frame(3000);
		assertEquals("the slot of the view that went away is native again", 0, wornViewSlot.opacity.get());
		assertEquals("the view now shown never took the animation", 0, bankSlots[1].opacity.get());
		assertEquals(0, centre(canvas, 1));
	}

	@Test
	public void theEquipmentTabAndStatsScreenStillAnimateWornItems() throws Exception
	{
		closePanels();
		weaponIcon = layer(InterfaceID.Wornitems.SLOT3, new Rectangle(150, 80, 36, 32));
		wornChange(EMPTY_ID, EMPTY_ID);
		wornChange(SWORD, EMPTY_ID);
		weaponIcon.item.set(SWORD);
		frame(10);

		assertEquals(255, weaponIcon.opacity.get());
		assertNotEquals(0, weaponCentre(frame(60)));
		frame(3000);
		assertEquals(0, weaponIcon.opacity.get());
	}

	@Test
	public void theDepositBoxWornSlotsAreEachMappedToTheirOwnLayer()
	{
		final int[][] expected = {
			{0, InterfaceID.BankDepositbox.SLOT0}, {1, InterfaceID.BankDepositbox.SLOT1}, {2, InterfaceID.BankDepositbox.SLOT2},
			{3, InterfaceID.BankDepositbox.SLOT3}, {4, InterfaceID.BankDepositbox.SLOT4}, {5, InterfaceID.BankDepositbox.SLOT5},
			{7, InterfaceID.BankDepositbox.SLOT7}, {9, InterfaceID.BankDepositbox.SLOT9}, {10, InterfaceID.BankDepositbox.SLOT10},
			{12, InterfaceID.BankDepositbox.SLOT12}, {13, InterfaceID.BankDepositbox.SLOT13},
		};
		for (int[] pair : expected)
		{
			final FakeSlot icon = layer(pair[1], new Rectangle(0, 0, 36, 32));
			assertEquals("slot " + pair[0], icon.widget, InventorySlots.widget(client, null, InventorySlots.EQUIPMENT_KEY + pair[0]));
		}
	}
}
