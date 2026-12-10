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
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetUtil;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The panels that show the player's own inventory in place of the inventory tab, as the diagnostic build found them:
 * each holds the slots in inventory order, shows empty slots in one of three ways and redraws them without announcing it.
 */
public class SideInventoriesTest extends PluginHarness
{
	private static final int WHITE = 0xFFFFFFFF;

	private static class Panel
	{
		private final String name;
		private final int id;
		private final Empty empty;
		private final int x;
		private final boolean announced;

		private Panel(String name, int id, Empty empty, int x, boolean announced)
		{
			this.name = name;
			this.id = id;
			this.empty = empty;
			this.x = x;
			this.announced = announced;
		}
	}

	private static final Panel[] PANELS = {
		new Panel("bank", InterfaceID.Bankside.ITEMS, Empty.SHOWN_ITEM, 0, false),
		new Panel("bank worn equipment view", InterfaceID.Bankside.WORNOPS, Empty.SHOWN_ITEM, 0, false),
		new Panel("equipment stats", InterfaceID.EquipmentSide.ITEMS, Empty.NOTHING, 0, false),
		new Panel("shop", InterfaceID.Shopside.ITEMS, Empty.NOTHING, 0, false),
		new Panel("deposit box", InterfaceID.BankDepositbox.INVENTORY, Empty.SHOWN_ITEM, 25, false),
		new Panel("Grand Exchange offers", InterfaceID.GeOffersSide.ITEMS, Empty.HIDDEN_ITEM, 0, false),
		new Panel("Grand Exchange offers if its redraws were announced", InterfaceID.GeOffersSide.ITEMS, Empty.HIDDEN_ITEM, 0, true),
		new Panel("price checker", InterfaceID.GePricecheckerSide.ITEMS, Empty.NOTHING, 0, false),
		new Panel("death's coffer", InterfaceID.DeathCofferSide.ITEMS, Empty.NOTHING, 0, false),
	};

	private void opened(Panel panel)
	{
		open(panel.id, panel.empty, panel.x, panel.announced);
		final WidgetLoaded loaded = new WidgetLoaded();
		loaded.setGroupId(WidgetUtil.componentToInterface(panel.id));
		plugin.onWidgetLoaded(loaded);
	}

	@Test
	public void itemsAppearingBesideEveryPanelAnimateInTheSlotsOfThatPanel() throws Exception
	{
		for (Panel panel : PANELS)
		{
			closePanels();
			have(SWORD);
			opened(panel);
			update(SWORD, SHARK);

			frame(10);
			assertTouched(1);
			final BufferedImage canvas = frame(60);
			assertNotEquals(panel.name + ": the new item is drawn in its slot", 0, centre(canvas, 1));
			assertEquals(panel.name + ": the unchanged item is left alone", 0, centre(canvas, 0));
			assertNative(frame(3000), 0, 1);
			assertEquals(panel.name, 0, slots[0].opacity.get());
		}
	}

	@Test
	public void itemsLeavingEveryPanelFadeOutFromTheirOwnSlot() throws Exception
	{
		for (Panel panel : PANELS)
		{
			closePanels();
			have(SWORD, SHARK);
			opened(panel);
			update(SWORD);

			final BufferedImage canvas = frame(20);
			assertEquals(panel.name + ": the shark leaves from slot 1", 0xFF00FF00, centre(canvas, 1));
			assertEquals(panel.name, 0, centre(canvas, 0));
			assertNative(frame(3000), 0, 1);
		}
	}

	@Test
	public void anAnimationInTheTabIsNotCarriedOverToAPanelOpenedDuringIt() throws Exception
	{
		for (Panel panel : PANELS)
		{
			closePanels();
			have(SWORD);
			final FakeSlot tabSlot = slots[1];
			update(SWORD, SHARK);
			frame(20);
			assertEquals(255, tabSlot.opacity.get());

			opened(panel);
			final BufferedImage canvas = frame(30);
			assertEquals(panel.name + ": the tab's slot is native again", 0, tabSlot.opacity.get());
			assertEquals(panel.name + ": the panel's slot never took the animation", 0, slots[1].opacity.get());
			assertEquals(panel.name, 0, centre(canvas, 1));
		}
	}

	@Test
	public void aGhostStartedInTheTabDoesNotReplayInAPanelOpenedDuringIt() throws Exception
	{
		for (Panel panel : PANELS)
		{
			closePanels();
			have(SWORD, SHARK);
			update(SWORD);
			opened(panel);

			assertEquals(panel.name, 0, centre(frame(20), 1));
		}
	}

	@Test
	public void openingAPanelDoesNotAnimateTheItemsInIt() throws Exception
	{
		for (Panel panel : PANELS)
		{
			closePanels();
			have(SWORD, SHARK);
			opened(panel);
			assertNative(frame(100), 0, 1, 2, 3);
			update(SWORD, SHARK);
			assertNative(frame(100), 0, 1, 2, 3);
		}
	}

	@Test
	public void theDepositBoxFollowsTheBankingSettingAndTheOtherPanelsDoNot() throws Exception
	{
		doReturn(false).when(config).animateWhileBanking();
		for (Panel panel : PANELS)
		{
			closePanels();
			have(SWORD);
			opened(panel);
			update(SWORD, SHARK);
			frame(10);

			final boolean banking = panel.id == InterfaceID.Bankside.ITEMS || panel.id == InterfaceID.Bankside.WORNOPS
				|| panel.id == InterfaceID.BankDepositbox.INVENTORY;
			assertEquals(panel.name, banking ? 0 : 255, slots[1].opacity.get());
			if (banking)
			{
				assertEquals(panel.name + ": nothing is drawn while banking is off", 0, centre(frame(60), 1));
			}
			frame(3000);
		}
	}

	@Test
	public void aPanelThatIsLoadedButHiddenLeavesTheTabInUse() throws Exception
	{
		final Widget hidden = mock(Widget.class);
		when(hidden.isHidden()).thenReturn(true);
		for (Panel panel : PANELS)
		{
			when(client.getWidget(panel.id)).thenReturn(hidden);
		}
		have(SWORD);
		update(SWORD, SHARK);

		assertTouched(1);
		assertNotEquals(0, centre(frame(60), 1));
	}

	@Test
	public void whenSeveralPanelsAreShownTheFirstOneListedIsUsed() throws Exception
	{
		have(SWORD);
		open(InterfaceID.Shopside.ITEMS, Empty.NOTHING, 0, false);
		final FakeSlot shopSlot = slots[1];
		open(InterfaceID.GePricecheckerSide.ITEMS, Empty.NOTHING, 0, false);
		final FakeSlot checkerSlot = slots[1];
		slots[1] = shopSlot;
		update(SWORD, SHARK);
		frame(10);

		assertEquals("the shop is listed before the price checker", 255, shopSlot.opacity.get());
		assertEquals(0, checkerSlot.opacity.get());
	}

	/** The two screens of a trade: the offer, with its inventory panel beside it, and the confirmation. */
	private static final int[][] TRADE_SCREENS = {
		{InterfaceID.Trademain.CONTAINER, InterfaceID.Tradeside.SIDE_LAYER},
		{InterfaceID.Tradeconfirm.UNIVERSE},
	};

	private void openTrade(int[] screen)
	{
		final Widget trade = mock(Widget.class);
		for (int id : screen)
		{
			when(client.getWidget(id)).thenReturn(trade);
		}
		for (int id : screen)
		{
			final WidgetLoaded loaded = new WidgetLoaded();
			loaded.setGroupId(WidgetUtil.componentToInterface(id));
			plugin.onWidgetLoaded(loaded);
		}
	}

	private void leaveTrade(int[] screen)
	{
		for (int id : screen)
		{
			when(client.getWidget(id)).thenReturn(null);
		}
		for (int id : screen)
		{
			plugin.onWidgetClosed(new WidgetClosed(WidgetUtil.componentToInterface(id), 0, true));
		}
	}

	@Test
	public void nothingIsAnimatedOnEitherTradeScreen() throws Exception
	{
		for (int[] screen : TRADE_SCREENS)
		{
			have(SWORD, SHARK);
			openTrade(screen);
			update(SWORD, EMPTY_ID, PIE);

			assertEquals("the redrawn slot is not taken", 0, slots[2].opacity.get());
			assertNative(frame(60), 0, 1, 2);
			leaveTrade(screen);
		}
	}

	@Test
	public void anAnimationUnderWayWhenATradeScreenOpensIsPutBackAndNeverReplayed() throws Exception
	{
		for (int[] screen : TRADE_SCREENS)
		{
			have(SWORD, SHARK);
			update(SWORD, EMPTY_ID, PIE);
			frame(20);
			assertTouched(2);

			openTrade(screen);
			assertNative(frame(30), 0, 1, 2);
			leaveTrade(screen);
			assertNative(frame(40), 0, 1, 2);
		}
	}

	@Test
	public void whatChangedDuringATradeDoesNotAnimateOnLeavingEitherScreen() throws Exception
	{
		for (int[] screen : TRADE_SCREENS)
		{
			have(SWORD, SHARK);
			openTrade(screen);
			// The screen goes before anything has been redrawn or rendered since the change
			announce(SWORD, EMPTY_ID, PIE);
			leaveTrade(screen);
			redraw();

			assertEquals(0, slots[2].opacity.get());
			assertNative(frame(60), 0, 1, 2);
		}
	}

	@Test
	public void nothingIsAnimatedWhileTradingEvenWithAnInventoryWidgetStillShown() throws Exception
	{
		final Widget trade = mock(Widget.class);
		when(trade.isHidden()).thenReturn(false);
		when(client.getWidget(InterfaceID.Tradeside.SIDE_LAYER)).thenReturn(trade);
		have(SWORD, SHARK);

		// The inventory tab is still shown, and a shop panel is loaded too
		update(SWORD, SHARK, PIE);
		update(SWORD, PIE);
		assertNative(frame(60), 0, 1, 2);
		assertEquals(0, centre(frame(60), 1));
		verify(client, never()).getWidget(InterfaceID.Shopmain.ITEMS);
	}

	@Test
	public void theTradeWindowAloneStopsEverythingBeingDrawn() throws Exception
	{
		final Widget trade = mock(Widget.class);
		when(trade.isHidden()).thenReturn(false);
		when(client.getWidget(InterfaceID.Trademain.CONTAINER)).thenReturn(trade);
		opened(PANELS[3]);
		have(SWORD);
		update(SWORD, SHARK);
		update();

		assertNative(frame(60), 0, 1);
	}

	@Test
	public void animationsResumeOnceTheTradeHasClosed() throws Exception
	{
		for (int[] screen : TRADE_SCREENS)
		{
			have(SWORD);
			openTrade(screen);
			update(SWORD, SHARK);
			frame(60);

			leaveTrade(screen);
			update(SWORD, SHARK, PIE);
			assertEquals("what changed after the trade animates again", 255, slots[2].opacity.get());
			assertNative(frame(3000), 0, 1, 2);
		}
	}

	@Test
	public void theStockOfAShopIsNeverTakenForTheInventory() throws Exception
	{
		final Widget stock = mock(Widget.class);
		when(stock.isHidden()).thenReturn(false);
		when(client.getWidget(InterfaceID.Shopmain.ITEMS)).thenReturn(stock);
		when(items.isHidden()).thenReturn(true);
		have(SWORD);
		update(SWORD, SHARK);

		assertNative(frame(60), 0, 1);
		verify(client, never()).getWidget(InterfaceID.Shopmain.ITEMS);
	}
}
