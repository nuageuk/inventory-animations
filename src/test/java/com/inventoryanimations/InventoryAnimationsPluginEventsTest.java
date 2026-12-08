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

import java.lang.reflect.Field;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Before;
import org.junit.Test;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Checks which animations the plugin asks for as the inventory and equipment containers change. */
public class InventoryAnimationsPluginEventsTest
{
	private static final int WEAPON = InventorySlots.EQUIPMENT_KEY + EquipmentInventorySlot.WEAPON.getSlotIdx();
	private static final int AMMO = InventorySlots.EQUIPMENT_KEY + EquipmentInventorySlot.AMMO.getSlotIdx();
	private static final int SWORD = 1277;
	private static final int OTHER_SWORD = 1279;
	private static final int ARROWS = 882;
	private static final Item EMPTY = new Item(-1, 0);

	private final Client client = mock(Client.class);
	private final InventoryAnimationsConfig config = mock(InventoryAnimationsConfig.class, CALLS_REAL_METHODS);
	private final InventoryFadeOutOverlay fadeOut = mock(InventoryFadeOutOverlay.class);
	private final InventoryFadeIn fadeIn = mock(InventoryFadeIn.class);
	private final InventoryAnimationsPlugin plugin = new InventoryAnimationsPlugin();

	private void inject(String name, Object value) throws Exception
	{
		final Field field = InventoryAnimationsPlugin.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(plugin, value);
	}

	@Before
	public void setUp() throws Exception
	{
		inject("client", client);
		inject("clientThread", mock(ClientThread.class));
		inject("overlayManager", mock(OverlayManager.class));
		inject("config", config);
		inject("fadeOut", fadeOut);
		inject("scaleIn", mock(InventoryScaleInOverlay.class));
		plugin.startUp();
		inject("fadeIn", fadeIn);
		worn(EMPTY, EMPTY);
		verifyNoInteractions(fadeIn, fadeOut);
	}

	private static Item[] equipment(Item weapon, Item ammo)
	{
		final Item[] items = new Item[14];
		java.util.Arrays.fill(items, EMPTY);
		items[EquipmentInventorySlot.WEAPON.getSlotIdx()] = weapon;
		items[EquipmentInventorySlot.AMMO.getSlotIdx()] = ammo;
		return items;
	}

	private void change(int containerId, Item[] items)
	{
		final ItemContainer container = mock(ItemContainer.class);
		when(container.getItems()).thenReturn(items);
		plugin.onItemContainerChanged(new ItemContainerChanged(containerId, container));
	}

	private static GameStateChanged gameState(GameState state)
	{
		final GameStateChanged event = new GameStateChanged();
		event.setGameState(state);
		return event;
	}

	private void worn(Item weapon, Item ammo)
	{
		change(InventoryID.WORN, equipment(weapon, ammo));
	}

	@Test
	public void afterLoggingOutTheNextSnapshotIsABaselineAndAnimatesNothing()
	{
		plugin.onGameStateChanged(gameState(GameState.LOGIN_SCREEN));
		worn(new Item(SWORD, 1), new Item(ARROWS, 50));
		// Logging out dropped the baseline, so what is worn after logging in is not new
		verify(fadeIn, never()).expect(anyInt(), anyInt(), anyLong());
		verify(fadeOut, never()).add(anyInt(), org.mockito.ArgumentMatchers.any(), anyLong());
	}

	@Test
	public void equippingIntoAnEmptySlotFadesTheItemIn()
	{
		worn(new Item(SWORD, 1), EMPTY);

		verify(fadeIn).expect(eq(WEAPON), eq(SWORD), anyLong());
		verify(fadeOut, never()).add(anyInt(), org.mockito.ArgumentMatchers.any(), anyLong());
	}

	@Test
	public void unequippingFadesAGhostOut()
	{
		worn(new Item(SWORD, 1), EMPTY);
		worn(EMPTY, EMPTY);

		verify(fadeOut).add(eq(WEAPON), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == SWORD), anyLong());
		verify(fadeIn, org.mockito.Mockito.atLeastOnce()).cancel(WEAPON);
	}

	@Test
	public void replacingAWornItemCrossfadesIntoTheNewOneWithoutFadingItInOrOutSeparately()
	{
		worn(new Item(SWORD, 1), EMPTY);
		worn(new Item(OTHER_SWORD, 1), EMPTY);

		verify(fadeIn).transition(eq(WEAPON), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == SWORD), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == OTHER_SWORD), eq(InventoryFadeIn.Kind.EQUIPMENT), anyLong());
		verify(fadeIn, never()).expect(eq(WEAPON), eq(OTHER_SWORD), anyLong());
		verify(fadeOut, never()).add(anyInt(), org.mockito.ArgumentMatchers.any(), anyLong());
		verify(fadeOut, org.mockito.Mockito.atLeastOnce()).cancel(WEAPON);
	}

	@Test
	public void changingAStackOfAmmunitionPulsesRatherThanReplaces()
	{
		worn(EMPTY, new Item(ARROWS, 50));
		worn(EMPTY, new Item(ARROWS, 49));

		verify(fadeIn).pulse(eq(AMMO), org.mockito.ArgumentMatchers.argThat(item -> item.getQuantity() == 49), eq(false), anyLong());
		verify(fadeIn, org.mockito.Mockito.times(1)).expect(eq(AMMO), eq(ARROWS), anyLong());
	}

	@Test
	public void usingTheLastAmmunitionFadesItOut()
	{
		worn(EMPTY, new Item(ARROWS, 1));
		worn(EMPTY, EMPTY);

		verify(fadeOut).add(eq(AMMO), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == ARROWS), anyLong());
	}

	@Test
	public void equipmentSlotsNeverShareAnimationsWithTheInventorySlotsOfTheSameIndex()
	{
		change(InventoryID.INV, new Item[]{EMPTY, EMPTY, EMPTY, EMPTY});
		change(InventoryID.INV, new Item[]{EMPTY, EMPTY, EMPTY, new Item(SWORD, 1)});

		verify(fadeIn).expect(eq(3), eq(SWORD), anyLong());
		verify(fadeIn, never()).expect(eq(WEAPON), anyInt(), anyLong());
	}

	@Test
	public void equippingFromTheInventoryAnimatesBothSlotsIndependently()
	{
		change(InventoryID.INV, new Item[]{EMPTY, EMPTY, EMPTY, new Item(SWORD, 1)});
		change(InventoryID.INV, new Item[]{EMPTY, EMPTY, EMPTY, EMPTY});
		worn(new Item(SWORD, 1), EMPTY);

		verify(fadeOut).add(eq(3), org.mockito.ArgumentMatchers.any(), anyLong());
		verify(fadeIn).expect(eq(WEAPON), eq(SWORD), anyLong());
	}

	@Test
	public void turningEquipmentAnimationsOffStillTracksTheBaseline()
	{
		doReturn(false).when(config).animateEquipment();
		worn(new Item(SWORD, 1), EMPTY);
		verifyNoInteractions(fadeIn, fadeOut);

		doReturn(true).when(config).animateEquipment();
		worn(new Item(SWORD, 1), EMPTY);
		// Nothing changed since the sword was worn, so turning the setting on animates nothing
		verifyNoInteractions(fadeIn, fadeOut);
	}

	@Test
	public void equipmentFollowsTheBankingSetting()
	{
		final Widget bankside = mock(Widget.class);
		when(client.getWidget(InterfaceID.Bankside.ITEMS)).thenReturn(bankside);
		doReturn(false).when(config).animateWhileBanking();

		worn(new Item(SWORD, 1), EMPTY);

		verifyNoInteractions(fadeIn, fadeOut);
	}

	private static final int PIE = 2325;
	private static final int HALF_PIE = 2333;
	private static final int DOSE_4 = 2436;
	private static final int DOSE_3 = 145;
	private static final int VIAL = 229;
	private static final int DOSE_2 = 147;
	private static final int ITEM_SLOT = 5;

	private void inventory(Item... slots)
	{
		final Item[] items = new Item[28];
		java.util.Arrays.fill(items, EMPTY);
		System.arraycopy(slots, 0, items, ITEM_SLOT, slots.length);
		change(InventoryID.INV, items);
	}

	private void click(String option, int itemId)
	{
		click(option, ITEM_SLOT, itemId);
	}

	private void click(String option, int slot, int itemId)
	{
		click(option, MenuAction.CC_OP, InterfaceID.Inventory.ITEMS, slot, itemId);
	}

	private void click(String option, MenuAction action, int widgetId, int slot, int itemId)
	{
		final MenuEntry entry = mock(MenuEntry.class);
		when(entry.getOption()).thenReturn(option);
		when(entry.getType()).thenReturn(action);
		when(entry.getParam0()).thenReturn(slot);
		when(entry.getParam1()).thenReturn(widgetId);
		when(entry.getItemId()).thenReturn(itemId);
		plugin.onMenuOptionClicked(new MenuOptionClicked(entry));
	}

	private void assertNotTakenForConsumption()
	{
		verify(fadeIn, never()).transition(anyInt(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), anyLong());
	}

	@Test
	public void foodThatIsEatenWholeFadesOutLikeAnyOtherItem()
	{
		inventory(new Item(PIE, 1));
		click("Eat", PIE);
		inventory(EMPTY);

		verify(fadeOut).add(eq(ITEM_SLOT), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == PIE), anyLong());
		verify(fadeIn, never()).transition(anyInt(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), anyLong());
	}

	@Test
	public void partlyEatenFoodBlendsIntoWhatRemains()
	{
		inventory(new Item(PIE, 1));
		click("Eat", PIE);
		inventory(new Item(HALF_PIE, 1));

		verify(fadeIn).transition(eq(ITEM_SLOT), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == PIE), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == HALF_PIE), eq(InventoryFadeIn.Kind.EATING), anyLong());
		verify(fadeIn, never()).expect(anyInt(), eq(HALF_PIE), anyLong());
		verify(fadeOut, never()).add(anyInt(), org.mockito.ArgumentMatchers.any(), anyLong());
	}

	@Test
	public void aDrunkDoseBlendsIntoTheNextDoseAndTheLastIntoItsContainer()
	{
		inventory(new Item(DOSE_4, 1));
		click("Drink", DOSE_4);
		inventory(new Item(DOSE_3, 1));
		click("Drink", DOSE_3);
		inventory(new Item(VIAL, 1));

		verify(fadeIn).transition(eq(ITEM_SLOT), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == DOSE_4), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == DOSE_3), eq(InventoryFadeIn.Kind.DRINKING), anyLong());
		verify(fadeIn).transition(eq(ITEM_SLOT), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == DOSE_3), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == VIAL), eq(InventoryFadeIn.Kind.DRINKING), anyLong());
	}

	@Test
	public void changesWithoutAnEatOrDrinkClickAreNotConsumption()
	{
		inventory(new Item(PIE, 1));
		inventory(EMPTY);
		inventory(new Item(DOSE_4, 1));
		// Decanting, combining and the like replace items in place without any click on them
		inventory(new Item(DOSE_3, 1));

		verify(fadeIn, never()).transition(anyInt(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), anyLong());
		verify(fadeOut).add(eq(ITEM_SLOT), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == PIE), anyLong());
	}

	@Test
	public void aClickOnADifferentItemThanTheOneThatChangedIsNotConsumption()
	{
		inventory(new Item(PIE, 1));
		click("Eat", HALF_PIE);
		inventory(new Item(HALF_PIE, 1));

		verify(fadeIn, never()).transition(anyInt(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), anyLong());
		verify(fadeIn).expect(eq(ITEM_SLOT), eq(HALF_PIE), anyLong());
	}

	@Test
	public void aClickTheServerRefusedIsNotConsumptionWhenTheSlotChangesLater()
	{
		when(client.getTickCount()).thenReturn(10);
		inventory(new Item(PIE, 1));
		click("Eat", PIE);

		// The click was refused, and the pie is dropped much later
		when(client.getTickCount()).thenReturn(13);
		inventory(new Item(HALF_PIE, 1));

		verify(fadeIn, never()).transition(anyInt(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), anyLong());
		verify(fadeIn).expect(eq(ITEM_SLOT), eq(HALF_PIE), anyLong());
	}

	@Test
	public void eatingAndDrinkingEachHaveTheirOwnToggle()
	{
		doReturn(false).when(config).animateFood();
		inventory(new Item(PIE, 1), new Item(DOSE_4, 1));
		click("Eat", PIE);
		inventory(new Item(HALF_PIE, 1), new Item(DOSE_4, 1));
		verify(fadeIn, never()).transition(anyInt(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), anyLong());
		verify(fadeIn).expect(eq(ITEM_SLOT), eq(HALF_PIE), anyLong());

		doReturn(false).when(config).animatePotions();
		click("Drink", ITEM_SLOT + 1, DOSE_4);
		inventory(EMPTY, new Item(DOSE_3, 1));
		verify(fadeIn).expect(eq(ITEM_SLOT + 1), eq(DOSE_3), anyLong());
		verify(fadeIn, never()).transition(anyInt(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), anyLong());
	}

	private static final int SHIELD = InventorySlots.EQUIPMENT_KEY + EquipmentInventorySlot.SHIELD.getSlotIdx();
	private static final int HEAD = InventorySlots.EQUIPMENT_KEY + EquipmentInventorySlot.HEAD.getSlotIdx();
	private static final int GLORY_4 = 1712;
	private static final int GLORY_3 = 1710;
	private static final int TWO_HANDED_SWORD = 1307;
	private static final int DEFENDER = 8844;

	private void wornSlots(int... slotsAndItems)
	{
		final Item[] items = new Item[14];
		java.util.Arrays.fill(items, EMPTY);
		for (int i = 0; i < slotsAndItems.length; i += 2)
		{
			items[slotsAndItems[i]] = new Item(slotsAndItems[i + 1], 1);
		}
		change(InventoryID.WORN, items);
	}

	@Test
	public void aTwoHandedWeaponDisplacesTheShield()
	{
		wornSlots(EquipmentInventorySlot.WEAPON.getSlotIdx(), SWORD, EquipmentInventorySlot.SHIELD.getSlotIdx(), DEFENDER);
		wornSlots(EquipmentInventorySlot.WEAPON.getSlotIdx(), TWO_HANDED_SWORD);

		verify(fadeIn).transition(eq(WEAPON), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == SWORD), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == TWO_HANDED_SWORD), eq(InventoryFadeIn.Kind.EQUIPMENT), anyLong());
		verify(fadeIn, never()).expect(eq(WEAPON), eq(TWO_HANDED_SWORD), anyLong());
		verify(fadeOut).add(eq(SHIELD), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == DEFENDER), anyLong());
		verify(fadeOut, never()).add(eq(WEAPON), org.mockito.ArgumentMatchers.any(), anyLong());
	}

	@Test
	public void depositingEverythingWornFadesEverySlotOut()
	{
		wornSlots(0, 1137, 1, 1007, 3, SWORD, 5, DEFENDER, 13, ARROWS);
		wornSlots();

		verify(fadeOut).add(eq(HEAD), org.mockito.ArgumentMatchers.any(), anyLong());
		verify(fadeOut).add(eq(InventorySlots.EQUIPMENT_KEY + 1), org.mockito.ArgumentMatchers.any(), anyLong());
		verify(fadeOut).add(eq(WEAPON), org.mockito.ArgumentMatchers.any(), anyLong());
		verify(fadeOut).add(eq(SHIELD), org.mockito.ArgumentMatchers.any(), anyLong());
		verify(fadeOut).add(eq(AMMO), org.mockito.ArgumentMatchers.any(), anyLong());
		// Only the five items worn at the start were faded in
		verify(fadeIn, org.mockito.Mockito.times(5)).expect(anyInt(), anyInt(), anyLong());
	}

	@Test
	public void aWornItemLosingAChargeCrossfadesInsteadOfBeingEquippedAgain()
	{
		wornSlots(EquipmentInventorySlot.AMULET.getSlotIdx(), GLORY_4);
		wornSlots(EquipmentInventorySlot.AMULET.getSlotIdx(), GLORY_3);

		final int amulet = InventorySlots.EQUIPMENT_KEY + 2;
		verify(fadeIn, never()).expect(eq(amulet), eq(GLORY_3), anyLong());
		verify(fadeIn).transition(eq(amulet), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == GLORY_4), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == GLORY_3), eq(InventoryFadeIn.Kind.EQUIPMENT), anyLong());
		verify(fadeOut, never()).add(anyInt(), org.mockito.ArgumentMatchers.any(), anyLong());
	}

	@Test
	public void swappingBetweenCosmeticVariantsOfAnItemIsNotHidden()
	{
		// An abyssal whip and its volcanic recolour are one family, but swapping them is a visible change
		wornSlots(EquipmentInventorySlot.WEAPON.getSlotIdx(), 4151);
		wornSlots(EquipmentInventorySlot.WEAPON.getSlotIdx(), 12773);

		verify(fadeIn).transition(eq(WEAPON), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == 4151), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == 12773), eq(InventoryFadeIn.Kind.EQUIPMENT), anyLong());
	}

	@Test
	public void aWornReplacementDoesNotDependOnTheFadeSettings()
	{
		doReturn(false).when(config).fadeOut();
		doReturn(false).when(config).fadeIn();
		doReturn(false).when(config).scaleIn();
		wornSlots(EquipmentInventorySlot.AMULET.getSlotIdx(), GLORY_4);
		wornSlots(EquipmentInventorySlot.AMULET.getSlotIdx(), GLORY_3);

		verify(fadeIn).transition(eq(InventorySlots.EQUIPMENT_KEY + 2), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == GLORY_4), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == GLORY_3), eq(InventoryFadeIn.Kind.EQUIPMENT), anyLong());
	}

	@Test
	public void aDifferentAmuletReplacingAnotherCrossfades()
	{
		wornSlots(EquipmentInventorySlot.AMULET.getSlotIdx(), GLORY_4);
		wornSlots(EquipmentInventorySlot.AMULET.getSlotIdx(), 1731);

		verify(fadeIn).transition(eq(InventorySlots.EQUIPMENT_KEY + 2), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == GLORY_4), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == 1731), eq(InventoryFadeIn.Kind.EQUIPMENT), anyLong());
	}

	@Test
	public void aWornReplacementIsNotAnimatedWhenEquipmentIsOff()
	{
		doReturn(false).when(config).animateEquipment();
		wornSlots(EquipmentInventorySlot.AMULET.getSlotIdx(), GLORY_4);
		wornSlots(EquipmentInventorySlot.AMULET.getSlotIdx(), GLORY_3);

		verify(fadeIn, never()).transition(anyInt(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), anyLong());
	}

	@Test
	public void theClickMayTakeUpToTwoTicksToShow()
	{
		when(client.getTickCount()).thenReturn(10);
		inventory(new Item(PIE, 1));
		click("Eat", PIE);
		when(client.getTickCount()).thenReturn(12);
		inventory(new Item(HALF_PIE, 1));

		verify(fadeIn).transition(eq(ITEM_SLOT), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == HALF_PIE), eq(InventoryFadeIn.Kind.EATING), anyLong());
	}

	@Test
	public void droppingAfterARefusedEatClickIsNotEating()
	{
		inventory(new Item(PIE, 1));
		click("Eat", PIE);
		click("Drop", MenuAction.CC_OP_LOW_PRIORITY, InterfaceID.Inventory.ITEMS, ITEM_SLOT, PIE);
		inventory(EMPTY);

		assertNotTakenForConsumption();
		verify(fadeOut).add(eq(ITEM_SLOT), org.mockito.ArgumentMatchers.any(), anyLong());
	}

	@Test
	public void anotherActionOnTheSlotAfterAnEatClickMeansALaterReplacementIsNotEating()
	{
		inventory(new Item(PIE, 1));
		click("Eat", PIE);
		click("Use", MenuAction.WIDGET_TARGET, InterfaceID.Inventory.ITEMS, ITEM_SLOT, PIE);
		inventory(new Item(HALF_PIE, 1));

		assertNotTakenForConsumption();
	}

	@Test
	public void depositingAfterARefusedEatClickIsNotEating()
	{
		inventory(new Item(PIE, 1));
		click("Eat", PIE);
		click("Deposit inventory", MenuAction.CC_OP, InterfaceID.Bankmain.DEPOSITINV, -1, -1);
		inventory(EMPTY);

		assertNotTakenForConsumption();
	}

	@Test
	public void depositingTheSlotAfterARefusedEatClickIsNotEating()
	{
		inventory(new Item(PIE, 1));
		click("Eat", PIE);
		click("Deposit-1", MenuAction.CC_OP, InterfaceID.Bankside.ITEMS, ITEM_SLOT, PIE);
		inventory(EMPTY);

		assertNotTakenForConsumption();
	}

	@Test
	public void anEntryAddedByAPluginIsNotAnEatClick()
	{
		inventory(new Item(PIE, 1));
		click("Eat", MenuAction.RUNELITE, InterfaceID.Inventory.ITEMS, ITEM_SLOT, PIE);
		inventory(EMPTY);

		assertNotTakenForConsumption();
	}

	@Test
	public void walkingOrAttackingAfterTheClickDoesNotCancelIt()
	{
		inventory(new Item(PIE, 1));
		click("Eat", PIE);
		click("Walk here", MenuAction.WALK, 0, 0, -1);
		inventory(new Item(HALF_PIE, 1));

		verify(fadeIn).transition(eq(ITEM_SLOT), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == HALF_PIE), eq(InventoryFadeIn.Kind.EATING), anyLong());
	}

	@Test
	public void movingTheClickedItemAwayIsNotEating()
	{
		inventory(new Item(PIE, 1));
		click("Eat", PIE);
		// The pie is shuffled into another slot instead
		final Item[] items = new Item[28];
		java.util.Arrays.fill(items, EMPTY);
		items[ITEM_SLOT + 3] = new Item(PIE, 1);
		change(InventoryID.INV, items);

		assertNotTakenForConsumption();
		verify(fadeOut, never()).add(anyInt(), org.mockito.ArgumentMatchers.any(), anyLong());
	}

	@Test
	public void aStackShrinkingWhenEatenOnlyPulsesAndSpendsTheClick()
	{
		inventory(new Item(PIE, 3));
		click("Eat", PIE);
		inventory(new Item(PIE, 2));
		inventory(EMPTY);

		assertNotTakenForConsumption();
		verify(fadeIn).pulse(eq(ITEM_SLOT), org.mockito.ArgumentMatchers.any(), eq(false), anyLong());
	}

	@Test
	public void loggingOutForgetsAPendingClick()
	{
		inventory(new Item(PIE, 1));
		click("Eat", PIE);
		plugin.onGameStateChanged(gameState(GameState.HOPPING));
		inventory(new Item(PIE, 1));
		inventory(EMPTY);

		assertNotTakenForConsumption();
	}

	@Test
	public void eachRapidDoseClickIsMatchedToItsOwnChange()
	{
		inventory(new Item(DOSE_4, 1));
		click("Drink", DOSE_4);
		click("Drink", DOSE_4);
		inventory(new Item(DOSE_3, 1));

		verify(fadeIn, org.mockito.Mockito.times(1)).transition(eq(ITEM_SLOT), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.argThat(item -> item.getId() == DOSE_3), eq(InventoryFadeIn.Kind.DRINKING), anyLong());
	}

	private static boolean is(Item item, int id)
	{
		return item.getId() == id;
	}

	private void verifyEating(int slot, int from, int to)
	{
		verify(fadeIn).transition(eq(slot), org.mockito.ArgumentMatchers.argThat(item -> is(item, from)), org.mockito.ArgumentMatchers.argThat(item -> is(item, to)), eq(InventoryFadeIn.Kind.EATING), anyLong());
	}

	@Test
	public void aPieBecomingAHalfIsStillEatenWhenAnotherHalfLeavesItsSlotInTheSameUpdate()
	{
		inventory(new Item(PIE, 1), new Item(HALF_PIE, 1));
		click("Eat", PIE);
		click("Eat", ITEM_SLOT + 1, HALF_PIE);
		// The half in the second slot is finished at the same moment, which looks like the new half having moved
		inventory(new Item(HALF_PIE, 1), EMPTY);

		verifyEating(ITEM_SLOT, PIE, HALF_PIE);
		verify(fadeIn, never()).expect(anyInt(), eq(HALF_PIE), anyLong());
		verify(fadeOut).add(eq(ITEM_SLOT + 1), org.mockito.ArgumentMatchers.argThat(item -> is(item, HALF_PIE)), anyLong());
	}

	@Test
	public void aPieBecomingAHalfIsStillEatenWhenAnotherHalfIsDroppedInTheSameUpdate()
	{
		inventory(new Item(PIE, 1), new Item(HALF_PIE, 1));
		click("Eat", PIE);
		click("Drop", MenuAction.CC_OP_LOW_PRIORITY, InterfaceID.Inventory.ITEMS, ITEM_SLOT + 1, HALF_PIE);
		inventory(new Item(HALF_PIE, 1), EMPTY);

		verifyEating(ITEM_SLOT, PIE, HALF_PIE);
		verify(fadeOut).add(eq(ITEM_SLOT + 1), org.mockito.ArgumentMatchers.argThat(item -> is(item, HALF_PIE)), anyLong());
	}

	@Test
	public void aPotionDoseIsStillDrunkWhenAnotherPotionOfTheDoseItBecameIsDrunkInTheSameUpdate()
	{
		inventory(new Item(DOSE_4, 1), new Item(DOSE_3, 1));
		click("Drink", DOSE_4);
		click("Drink", ITEM_SLOT + 1, DOSE_3);
		inventory(new Item(DOSE_3, 1), new Item(DOSE_2, 1));

		verify(fadeIn).transition(eq(ITEM_SLOT), org.mockito.ArgumentMatchers.argThat(item -> is(item, DOSE_4)), org.mockito.ArgumentMatchers.argThat(item -> is(item, DOSE_3)), eq(InventoryFadeIn.Kind.DRINKING), anyLong());
		verify(fadeIn).transition(eq(ITEM_SLOT + 1), org.mockito.ArgumentMatchers.argThat(item -> is(item, DOSE_3)), org.mockito.ArgumentMatchers.argThat(item -> is(item, DOSE_2)), eq(InventoryFadeIn.Kind.DRINKING), anyLong());
		verify(fadeIn, never()).expect(anyInt(), anyInt(), anyLong());
	}

	@Test
	public void anExpiredEatClickDoesNotMakeAReplacementOutOfALookalikeLeavingAnotherSlot()
	{
		when(client.getTickCount()).thenReturn(10);
		inventory(new Item(PIE, 1), new Item(HALF_PIE, 1));
		click("Eat", PIE);
		when(client.getTickCount()).thenReturn(13);
		// Too late to be that click's doing, so this is taken for the half pie moving, as it would be without any click
		inventory(new Item(HALF_PIE, 1), EMPTY);

		assertNotTakenForConsumption();
		verify(fadeIn, never()).expect(anyInt(), eq(HALF_PIE), anyLong());
	}
}
