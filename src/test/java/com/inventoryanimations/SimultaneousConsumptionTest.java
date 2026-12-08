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

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.ScriptID;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.AsyncBufferedImage;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Runs the whole plugin over a full set of fake slots in which several items are eaten or drunk in the same tick,
 * and checks the pixels each slot draws, the opacity it is left with and which slots are never touched.
 * Every item is a solid colour of its own, so a pixel shows which sprite it came from and how far one has turned into the other.
 */
public class SimultaneousConsumptionTest
{
	private static final int EMPTY_ID = -1;
	private static final int PIE = 2325;
	private static final int HALF_PIE = 2333;
	private static final int CAKE = 1891;
	private static final int SLICE_OF_CAKE = 1893;
	private static final int SHARK = 385;
	private static final int DOSE_4 = 2436;
	private static final int DOSE_3 = 145;
	private static final int DOSE_2 = 147;
	private static final int SWORD = 1277;
	private static final long MS = 1_000_000L;

	private static final Map<Integer, Integer> COLOURS = new HashMap<>();

	static
	{
		COLOURS.put(PIE, 0xFFFF0000);
		COLOURS.put(HALF_PIE, 0xFF0000FF);
		COLOURS.put(CAKE, 0xFFFFFF00);
		COLOURS.put(SLICE_OF_CAKE, 0xFF00FFFF);
		COLOURS.put(SHARK, 0xFF00FF00);
		COLOURS.put(DOSE_4, 0xFFFF8000);
		COLOURS.put(DOSE_3, 0xFFFF8000);
		COLOURS.put(DOSE_2, 0xFFFF8000);
		COLOURS.put(SWORD, 0xFFFFFFFF);
	}

	private static Rectangle bounds(int slot)
	{
		return new Rectangle(slot % 4 * 40, slot / 4 * 36, 36, 32);
	}

	private static class FakeSlot
	{
		private final Widget widget = mock(Widget.class);
		private final AtomicInteger item = new AtomicInteger(EMPTY_ID);
		private final AtomicInteger opacity = new AtomicInteger();

		private FakeSlot(int index)
		{
			when(widget.getParentId()).thenReturn(InterfaceID.Inventory.ITEMS);
			when(widget.getIndex()).thenReturn(index);
			when(widget.getBounds()).thenReturn(bounds(index));
			when(widget.getItemId()).thenAnswer(invocation -> item.get());
			when(widget.isHidden()).thenAnswer(invocation -> item.get() == EMPTY_ID);
			when(widget.getOpacity()).thenAnswer(invocation -> opacity.get());
			when(widget.setOpacity(anyInt())).thenAnswer(invocation ->
			{
				opacity.set(invocation.getArgument(0));
				return widget;
			});
		}
	}

	private final Client client = mock(Client.class);
	private final ClientThread clientThread = mock(ClientThread.class);
	private final ItemManager itemManager = mock(ItemManager.class);
	private final InventoryAnimationsConfig config = mock(InventoryAnimationsConfig.class, CALLS_REAL_METHODS);
	private final InventoryFadeOutOverlay fadeOut = new InventoryFadeOutOverlay(client, itemManager, config);
	private final InventoryScaleInOverlay scaleIn = new InventoryScaleInOverlay(client, itemManager);
	private final InventoryAnimationsPlugin plugin = new InventoryAnimationsPlugin();
	private final Widget items = mock(Widget.class);
	private final FakeSlot[] slots = new FakeSlot[8];
	private final int[] contents = new int[28];
	private int tick = 100;

	private void inject(String name, Object value) throws Exception
	{
		final Field field = InventoryAnimationsPlugin.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(plugin, value);
	}

	private InventoryFadeIn fadeIn() throws Exception
	{
		final Field field = InventoryAnimationsPlugin.class.getDeclaredField("fadeIn");
		field.setAccessible(true);
		return (InventoryFadeIn) field.get(plugin);
	}

	private static AsyncBufferedImage sprite(int itemId)
	{
		final AsyncBufferedImage image = new AsyncBufferedImage(mock(ClientThread.class), 36, 32, BufferedImage.TYPE_INT_ARGB);
		final int colour = COLOURS.getOrDefault(itemId, 0xFF808080);
		for (int y = 0; y < 32; y++)
		{
			for (int x = 0; x < 36; x++)
			{
				// A potion with fewer doses has less liquid, so its top rows are empty, which is what makes a drink drain
				final boolean emptied = itemId == DOSE_3 && y < 8 || itemId == DOSE_2 && y < 16;
				image.setRGB(x, y, emptied ? 0 : colour);
			}
		}
		return image;
	}

	@Before
	public void setUp() throws Exception
	{
		doReturn(Easing.LINEAR).when(config).eatingEasing();
		doReturn(Easing.LINEAR).when(config).drinkingEasing();
		doAnswer(invocation ->
		{
			((Runnable) invocation.getArgument(0)).run();
			return null;
		}).when(clientThread).invoke(any(Runnable.class));
		when(itemManager.getImage(anyInt(), anyInt(), anyBoolean())).thenAnswer(invocation -> sprite(invocation.getArgument(0)));
		when(client.getTickCount()).thenAnswer(invocation -> tick);
		when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(items);
		for (int i = 0; i < slots.length; i++)
		{
			slots[i] = new FakeSlot(i);
			when(items.getChild(i)).thenReturn(slots[i].widget);
		}

		inject("client", client);
		inject("clientThread", clientThread);
		inject("overlayManager", mock(OverlayManager.class));
		inject("config", config);
		inject("fadeOut", fadeOut);
		inject("scaleIn", scaleIn);
		plugin.startUp();

		Arrays.fill(contents, EMPTY_ID);
		// The first snapshot is the baseline
		plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.INV, container()));
	}

	private ItemContainer container()
	{
		final Item[] all = new Item[contents.length];
		for (int i = 0; i < all.length; i++)
		{
			all[i] = new Item(contents[i], contents[i] == EMPTY_ID ? 0 : 1);
		}
		final ItemContainer container = mock(ItemContainer.class);
		when(container.getItems()).thenReturn(all);
		return container;
	}

	/** Holds the given items from the first slot on without animating anything, as if they had been there all along. */
	private void have(int... ids) throws Exception
	{
		Arrays.fill(contents, EMPTY_ID);
		System.arraycopy(ids, 0, contents, 0, ids.length);
		plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.INV, container()));
		for (int i = 0; i < slots.length; i++)
		{
			slots[i].item.set(contents[i]);
		}
		frame(5000);
		for (FakeSlot slot : slots)
		{
			assertEquals(0, slot.opacity.get());
		}
	}

	/** One container update, which the client then redraws slot by slot. */
	private void update(int... ids) throws Exception
	{
		final int[] before = contents.clone();
		Arrays.fill(contents, EMPTY_ID);
		System.arraycopy(ids, 0, contents, 0, ids.length);
		plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.INV, container()));
		for (int i = 0; i < slots.length; i++)
		{
			if (contents[i] != before[i])
			{
				slots[i].item.set(contents[i]);
				when(client.getScriptActiveWidget()).thenReturn(slots[i].widget);
				plugin.onScriptPostFired(new ScriptPostFired(ScriptID.INVENTORY_DRAWITEM));
			}
		}
	}

	private void click(String option, int slot, int itemId)
	{
		click(option, MenuAction.CC_OP, slot, itemId);
	}

	private void click(String option, MenuAction action, int slot, int itemId)
	{
		final MenuEntry entry = mock(MenuEntry.class);
		when(entry.getOption()).thenReturn(option);
		when(entry.getType()).thenReturn(action);
		when(entry.getParam0()).thenReturn(slot);
		when(entry.getParam1()).thenReturn(InterfaceID.Inventory.ITEMS);
		when(entry.getItemId()).thenReturn(itemId);
		plugin.onMenuOptionClicked(new MenuOptionClicked(entry));
	}

	private BufferedImage frame(long aheadMs) throws Exception
	{
		final long now = System.nanoTime() + aheadMs * MS;
		fadeIn().update(now);
		final BufferedImage canvas = new BufferedImage(200, 120, BufferedImage.TYPE_INT_ARGB);
		fadeOut.render(canvas.createGraphics(), now);
		scaleIn.render(canvas.createGraphics(), now);
		return canvas;
	}

	private static int centre(BufferedImage canvas, int slot)
	{
		final Rectangle bounds = bounds(slot);
		return canvas.getRGB(bounds.x + bounds.width / 2, bounds.y + bounds.height / 2);
	}

	private static int red(int argb)
	{
		return new Color(argb, true).getRed();
	}

	private static int blue(int argb)
	{
		return new Color(argb, true).getBlue();
	}

	/** The slot begins as the sprite it held and ends native, with every frame between a mixture of the two. */
	private void assertBlendsFromRedToBlue(int slot) throws Exception
	{
		assertEquals("the native item is held back while the blend is drawn", 255, slots[slot].opacity.get());
		// Frames are drawn a little after the animation began, so these leave room for the time the test itself takes
		final int start = centre(frame(0), slot);
		assertTrue("slot " + slot + " starts as what it held", red(start) > 170 && blue(start) < 85);
		final int middle = centre(frame(70), slot);
		assertTrue("slot " + slot + " is part way", red(middle) > 40 && blue(middle) > 40);
		final int late = centre(frame(105), slot);
		assertTrue("slot " + slot + " ends as what it became", blue(late) > 140 && red(late) < 115);
	}

	private void assertNative(BufferedImage canvas, int... slotIndexes)
	{
		for (int slot : slotIndexes)
		{
			assertEquals("nothing is drawn over slot " + slot, 0, centre(canvas, slot));
			assertEquals("slot " + slot + " is native", 0, slots[slot].opacity.get());
		}
	}

	private void assertTouched(int slot)
	{
		assertEquals("slot " + slot + " is held back", 255, slots[slot].opacity.get());
	}

	@Test
	public void twoDifferentFoodsEatenInOneTickBothBlendAndEndNative() throws Exception
	{
		have(PIE, CAKE);
		click("Eat", 0, PIE);
		click("Eat", 1, CAKE);
		tick++;
		update(HALF_PIE, SLICE_OF_CAKE);

		assertBlendsFromRedToBlue(0);
		final BufferedImage mid = frame(75);
		final int cake = centre(mid, 1);
		assertTrue("the cake is part way between its two sprites", red(cake) > 60 && red(cake) < 255 && blue(cake) > 60);
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void foodAndAPotionConsumedInOneTickBothAnimate() throws Exception
	{
		have(PIE, DOSE_4);
		click("Eat", 0, PIE);
		click("Drink", 1, DOSE_4);
		tick++;
		update(HALF_PIE, DOSE_3);

		assertTouched(0);
		assertTouched(1);
		final BufferedImage mid = frame(75);
		assertTrue(blue(centre(mid, 0)) > 60 && red(centre(mid, 0)) > 60);
		assertEquals("the unchanged lower liquid is still drawn while the potion drains", 0xFFFF8000, mid.getRGB(bounds(1).x + 18, bounds(1).y + 28));
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void threeIndependentConsumptionsInOneContainerUpdateAllAnimate() throws Exception
	{
		have(PIE, DOSE_4, CAKE, SHARK);
		click("Eat", 0, PIE);
		click("Drink", 1, DOSE_4);
		click("Eat", 2, CAKE);
		tick++;
		update(HALF_PIE, DOSE_3, SLICE_OF_CAKE, SHARK);

		assertTouched(0);
		assertTouched(1);
		assertTouched(2);
		assertEquals("the shark was not consumed", 0, slots[3].opacity.get());
		final BufferedImage mid = frame(75);
		assertTrue(blue(centre(mid, 0)) > 60 && red(centre(mid, 0)) > 60);
		assertTrue(blue(centre(mid, 2)) > 60 && red(centre(mid, 2)) > 60);
		assertEquals(0, centre(mid, 3));
		assertNative(frame(1000), 0, 1, 2, 3);
	}

	@Test
	public void aPieBecomingItsHalfBlendsWhileAPotionDrainsInAnotherSlot() throws Exception
	{
		have(PIE, DOSE_4);
		click("Drink", 1, DOSE_4);
		tick++;
		update(PIE, DOSE_3);
		frame(40);
		assertTouched(1);

		click("Eat", 0, PIE);
		tick++;
		update(HALF_PIE, DOSE_3);

		assertTouched(0);
		assertTouched(1);
		final BufferedImage mid = frame(75);
		assertTrue("the pie blends", blue(centre(mid, 0)) > 60 && red(centre(mid, 0)) > 60);
		assertTrue("the potion is still being drawn after the pie changed", centre(mid, 1) != 0);
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void aSuccessfulEatAlongsideARefusedOneAnimatesOnlyTheSuccessfulOne() throws Exception
	{
		have(PIE, SHARK);
		click("Eat", 0, PIE);
		click("Eat", 1, SHARK);
		tick++;
		// The server refused the shark, as the first bite was still being eaten
		update(HALF_PIE, SHARK);

		assertTouched(0);
		assertEquals(0, slots[1].opacity.get());
		assertBlendsFromRedToBlue(0);
		assertEquals("the refused food is never drawn over", 0, centre(frame(75), 1));
		assertNative(frame(1000), 0, 1);

		// The refused click still waits for its slot, and is taken for eating if the shark is then eaten within the window
		tick++;
		update(HALF_PIE);
		assertTrue("the shark leaves rather than blending", centre(frame(30), 1) != 0);
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void anUnrelatedActionOnOneSlotOnlyForgetsThatSlotsClick() throws Exception
	{
		have(PIE, DOSE_4);
		click("Eat", 0, PIE);
		click("Drink", 1, DOSE_4);
		click("Use", MenuAction.WIDGET_TARGET, 1, DOSE_4);
		tick++;
		update(HALF_PIE, DOSE_3);

		assertTouched(0);
		// A drunk dose is drawn at full size from the start, but one that is only scaling in has not yet grown to the slot's corners
		final BufferedImage start = frame(0);
		final Rectangle potion = bounds(1);
		assertEquals("the potion is no longer taken as drunk", 0, start.getRGB(potion.x + 1, potion.y + potion.height - 2));
		assertTrue(centre(frame(70), 0) != 0);
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void identicalConsumablesInSeveralSlotsAreMatchedToTheirOwnClicks() throws Exception
	{
		have(DOSE_4, DOSE_4, DOSE_4);
		click("Drink", 0, DOSE_4);
		click("Drink", 2, DOSE_4);
		tick++;
		update(DOSE_3, DOSE_4, DOSE_3);

		assertTouched(0);
		assertEquals("the potion that was not drunk is left alone", 0, slots[1].opacity.get());
		assertTouched(2);
		assertEquals(0, centre(frame(75), 1));
		assertNative(frame(1000), 0, 1, 2);
	}

	@Test
	public void aPieBecomingItsHalfBlendsWhenAnotherHalfIsEatenInTheSameUpdate() throws Exception
	{
		have(PIE, HALF_PIE);
		click("Eat", 0, PIE);
		click("Eat", 1, HALF_PIE);
		tick++;
		// The half pie that is finished is indistinguishable from the one the whole pie became
		update(HALF_PIE);

		assertBlendsFromRedToBlue(0);
		assertTrue("the finished half pie leaves", centre(frame(30), 1) != 0);
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void aDoseDrunkWhileAnotherPotionBecomesThatDoseStillDrains() throws Exception
	{
		have(DOSE_4, DOSE_3);
		click("Drink", 0, DOSE_4);
		click("Drink", 1, DOSE_3);
		tick++;
		update(DOSE_3, DOSE_2);

		assertTouched(0);
		assertTouched(1);
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void cancellingOneTransitionLeavesTheOtherToFinish() throws Exception
	{
		have(PIE, CAKE);
		click("Eat", 0, PIE);
		click("Eat", 1, CAKE);
		tick++;
		update(HALF_PIE, SLICE_OF_CAKE);
		frame(30);

		// The half pie is eaten up while the cake is still blending
		click("Eat", 0, HALF_PIE);
		tick++;
		update(EMPTY_ID, SLICE_OF_CAKE);

		assertEquals("the cancelled transition leaves its slot native", 0, slots[0].opacity.get());
		assertTouched(1);
		final BufferedImage mid = frame(75);
		assertTrue("the cake carries on", red(centre(mid, 1)) > 60 && blue(centre(mid, 1)) > 60);
		assertNative(frame(1000), 0, 1);
	}

	@Test
	public void aTransitionFinishingDoesNotDisturbOneStartedLater() throws Exception
	{
		have(PIE, CAKE);
		click("Eat", 0, PIE);
		tick++;
		update(HALF_PIE, CAKE);
		frame(300);
		click("Eat", 1, CAKE);
		tick++;
		update(HALF_PIE, SLICE_OF_CAKE);
		frame(70);
		assertEquals("the first has finished", 0, slots[0].opacity.get());
		assertTouched(1);
		assertNative(frame(2000), 0, 1);
	}

	@Test
	public void shuttingDownMidwayRestoresEverySimultaneousTransition() throws Exception
	{
		have(PIE, DOSE_4, CAKE);
		click("Eat", 0, PIE);
		click("Drink", 1, DOSE_4);
		click("Eat", 2, CAKE);
		tick++;
		update(HALF_PIE, DOSE_3, SLICE_OF_CAKE);
		frame(40);
		assertTouched(0);
		assertTouched(1);
		assertTouched(2);

		plugin.shutDown();

		assertNative(frame(60), 0, 1, 2);
	}

	@Test
	public void openingTheBankMidwayRestoresEverySimultaneousTransition() throws Exception
	{
		have(PIE, DOSE_4, CAKE);
		click("Eat", 0, PIE);
		click("Drink", 1, DOSE_4);
		click("Eat", 2, CAKE);
		tick++;
		update(HALF_PIE, DOSE_3, SLICE_OF_CAKE);
		frame(40);

		final WidgetLoaded bank = new WidgetLoaded();
		bank.setGroupId(InterfaceID.BANKSIDE);
		plugin.onWidgetLoaded(bank);

		assertNative(frame(60), 0, 1, 2);
	}

	@Test
	public void turningFoodOffLeavesPotionsAnimatingInTheSameTick() throws Exception
	{
		doReturn(false).when(config).animateFood();
		have(PIE, DOSE_4);
		click("Eat", 0, PIE);
		click("Drink", 1, DOSE_4);
		tick++;
		update(HALF_PIE, DOSE_3);

		assertTouched(1);
		assertNative(frame(2000), 0, 1);
	}

	@Test
	public void everyCombinationOfSettingsKeepsEatingAndDrinkingIndependentAndEndsNative() throws Exception
	{
		for (int mask = 0; mask < 1 << 9; mask++)
		{
			final boolean fadeIn = (mask & 1) != 0;
			final boolean scaleIn = (mask & 2) != 0;
			final boolean fadeOutOn = (mask & 4) != 0;
			final boolean food = (mask & 8) != 0;
			final boolean potions = (mask & 16) != 0;
			final boolean pulses = (mask & 32) != 0;
			final boolean banking = (mask & 64) != 0;
			final boolean drain = (mask & 128) != 0;
			final boolean changeMidway = (mask & 256) != 0;
			doReturn(fadeIn).when(config).fadeIn();
			doReturn(scaleIn).when(config).scaleIn();
			doReturn(fadeOutOn).when(config).fadeOut();
			doReturn(food).when(config).animateFood();
			doReturn(potions).when(config).animatePotions();
			doReturn(pulses).when(config).pulseUp();
			doReturn(pulses).when(config).pulseDown();
			doReturn(banking).when(config).animateWhileBanking();
			doReturn(drain ? DrinkingStyle.DRAIN : DrinkingStyle.CROSSFADE).when(config).drinkingStyle();
			final String where = "settings " + mask;

			have(PIE, DOSE_4, SHARK);
			click("Eat", 0, PIE);
			click("Drink", 1, DOSE_4);
			tick++;
			update(HALF_PIE, DOSE_3, SHARK);

			// Eating and drinking follow only their own settings, not the generic fades
			if (food)
			{
				assertEquals(where + " food", 255, slots[0].opacity.get());
				assertTrue(where + " food drawn", centre(frame(70), 0) != 0);
			}
			if (potions)
			{
				assertEquals(where + " potion", 255, slots[1].opacity.get());
			}
			assertEquals(where + " the shark is untouched", 0, slots[2].opacity.get());
			if (changeMidway)
			{
				doReturn(false).when(config).animateFood();
				doReturn(false).when(config).animatePotions();
				doReturn(false).when(config).fadeIn();
				doReturn(false).when(config).scaleIn();
				frame(30);
			}

			assertNative(frame(5000), 0, 1, 2);
			update(HALF_PIE, DOSE_3, SHARK, CAKE);
			update(HALF_PIE, DOSE_3, SHARK);
			assertNative(frame(5000), 0, 1, 2, 3);
		}
	}
}
