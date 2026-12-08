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
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.AsyncBufferedImage;
import org.junit.Before;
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
 * Runs the whole plugin over a full set of fake inventory slots, which tests drive with container updates and clicks,
 * and checks the pixels each slot draws and the opacity it is left with.
 * Every item is a solid colour of its own, so a pixel shows which sprite it came from and how far one has turned into the other.
 */
abstract class PluginHarness
{
	static final int EMPTY_ID = -1;
	static final int PIE = 2325;
	static final int HALF_PIE = 2333;
	static final int CAKE = 1891;
	static final int SLICE_OF_CAKE = 1893;
	static final int SHARK = 385;
	static final int DOSE_4 = 2436;
	static final int DOSE_3 = 145;
	static final int DOSE_2 = 147;
	static final int SWORD = 1277;
	static final long MS = 1_000_000L;

	static final Map<Integer, Integer> COLOURS = new HashMap<>();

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

	/** How a panel shows a slot with nothing in it. */
	enum Empty
	{
		/** The inventory tab and the Grand Exchange: the empty slot item, hidden. */
		HIDDEN_ITEM(6512, true),
		/** The bank and the deposit box: the empty slot item, shown. */
		SHOWN_ITEM(6512, false),
		/** The shop, price checker, death's coffer and equipment stats: no item, shown. */
		NOTHING(EMPTY_ID, false);

		private final int itemId;
		private final boolean hidden;

		Empty(int itemId, boolean hidden)
		{
			this.itemId = itemId;
			this.hidden = hidden;
		}
	}

	final java.util.List<Integer> openPanels = new java.util.ArrayList<>();
	FakeSlot[] tabSlots;

	/** Where the slots are drawn, which differs between panels. */
	int originX;

	Rectangle bounds(int slot)
	{
		return new Rectangle(originX + slot % 4 * 40, slot / 4 * 36, 36, 32);
	}

	static class FakeSlot
	{
		final Widget widget = mock(Widget.class);
		final AtomicInteger item = new AtomicInteger(EMPTY_ID);
		final AtomicInteger opacity = new AtomicInteger();

		FakeSlot(int parentId, int index, Rectangle bounds, Empty empty)
		{
			when(widget.getParentId()).thenReturn(parentId);
			when(widget.getIndex()).thenReturn(index);
			when(widget.getBounds()).thenReturn(bounds);
			when(widget.getItemId()).thenAnswer(invocation -> item.get() == EMPTY_ID ? empty.itemId : item.get());
			when(widget.getItemQuantity()).thenAnswer(invocation -> item.get() == EMPTY_ID ? empty == Empty.NOTHING ? 0 : 1 : 1);
			when(widget.isHidden()).thenAnswer(invocation -> item.get() == EMPTY_ID && empty.hidden);
			when(widget.getOpacity()).thenAnswer(invocation -> opacity.get());
			when(widget.setOpacity(anyInt())).thenAnswer(invocation ->
			{
				opacity.set(invocation.getArgument(0));
				return widget;
			});
		}
	}

	final Client client = mock(Client.class);
	final ClientThread clientThread = mock(ClientThread.class);
	final ItemManager itemManager = mock(ItemManager.class);
	final InventoryAnimationsConfig config = mock(InventoryAnimationsConfig.class, CALLS_REAL_METHODS);
	final InventoryFadeOutOverlay fadeOut = new InventoryFadeOutOverlay(client, itemManager, config);
	final InventoryScaleInOverlay scaleIn = new InventoryScaleInOverlay(client, itemManager);
	final InventoryAnimationsPlugin plugin = new InventoryAnimationsPlugin();
	final Widget items = mock(Widget.class);
	final FakeSlot[] slots = new FakeSlot[8];
	/** Whether the client announces each redraw, as it does for the inventory tab only. */
	boolean announcesRedraws = true;
	final int[] contents = new int[28];
	int tick = 100;

	/**
	 * Pins every duration to the 150 ms these tests were written around, so that they time the animations and not the defaults,
	 * which {@link InventoryAnimationsConfigTest} covers.
	 */
	static void pinDurations(InventoryAnimationsConfig config)
	{
		doReturn(150).when(config).fadeInDuration();
		doReturn(150).when(config).fadeOutDuration();
		doReturn(150).when(config).scaleInDuration();
		doReturn(150).when(config).scaleOutDuration();
		doReturn(150).when(config).pulseUpDuration();
		doReturn(150).when(config).pulseDownDuration();
		doReturn(150).when(config).eatingDuration();
		doReturn(150).when(config).drinkingDuration();
		doReturn(150).when(config).equipmentDuration();
	}

	void inject(String name, Object value) throws Exception
	{
		final Field field = InventoryAnimationsPlugin.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(plugin, value);
	}

	InventoryFadeIn fadeIn() throws Exception
	{
		final Field field = InventoryAnimationsPlugin.class.getDeclaredField("fadeIn");
		field.setAccessible(true);
		return (InventoryFadeIn) field.get(plugin);
	}

	static AsyncBufferedImage sprite(int itemId)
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
		pinDurations(config);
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
			slots[i] = new FakeSlot(InterfaceID.Inventory.ITEMS, i, bounds(i), Empty.HIDDEN_ITEM);
			when(items.getChild(i)).thenReturn(slots[i].widget);
		}
		tabSlots = slots.clone();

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

	ItemContainer container()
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
	void have(int... ids) throws Exception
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
	void update(int... ids) throws Exception
	{
		announce(ids);
		redraw();
	}

	/** The container's update alone, which reaches the plugin before the client has redrawn any slot. */
	void announce(int... ids)
	{
		Arrays.fill(contents, EMPTY_ID);
		System.arraycopy(ids, 0, contents, 0, ids.length);
		plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.INV, container()));
	}

	/** The client redraws every slot that disagrees with the container, including those it had already moved items between. */
	void redraw()
	{
		for (int i = 0; i < slots.length; i++)
		{
			if (slots[i].item.get() != contents[i])
			{
				slots[i].item.set(contents[i]);
				if (announcesRedraws)
				{
					when(client.getScriptActiveWidget()).thenReturn(slots[i].widget);
					plugin.onScriptPostFired(new ScriptPostFired(ScriptID.INVENTORY_DRAWITEM));
				}
			}
		}
	}

	/** Puts the inventory in a panel in place of the tab, which is then hidden, with its slots as the player already holds them. */
	Widget open(int panelId, Empty empty, int x, boolean announced)
	{
		final Widget panel = mock(Widget.class);
		openPanels.add(panelId);
		when(panel.isHidden()).thenReturn(false);
		when(client.getWidget(panelId)).thenReturn(panel);
		when(items.isHidden()).thenReturn(true);
		originX = x;
		announcesRedraws = announced;
		for (int i = 0; i < slots.length; i++)
		{
			slots[i] = new FakeSlot(panelId, i, bounds(i), empty);
			slots[i].item.set(contents[i]);
			when(panel.getChild(i)).thenReturn(slots[i].widget);
		}
		return panel;
	}

	/** Takes every panel away, so the inventory tab is the one shown again. */
	void closePanels()
	{
		openPanels.forEach(id -> when(client.getWidget((int) id)).thenReturn(null));
		openPanels.clear();
		when(items.isHidden()).thenReturn(false);
		originX = 0;
		announcesRedraws = true;
		System.arraycopy(tabSlots, 0, slots, 0, slots.length);
	}

	/** Shows what the client has drawn in a slot before the container says so, as when it has already moved an item there. */
	void display(int slot, int itemId)
	{
		slots[slot].item.set(itemId);
	}

	void click(String option, int slot, int itemId)
	{
		click(option, MenuAction.CC_OP, slot, itemId);
	}

	void click(String option, MenuAction action, int slot, int itemId)
	{
		click(option, action, InterfaceID.Inventory.ITEMS, slot, itemId);
	}

	void click(String option, MenuAction action, int widgetId, int slot, int itemId)
	{
		final MenuEntry entry = mock(MenuEntry.class);
		when(entry.getOption()).thenReturn(option);
		when(entry.getType()).thenReturn(action);
		when(entry.getParam0()).thenReturn(slot);
		when(entry.getParam1()).thenReturn(widgetId);
		when(entry.getItemId()).thenReturn(itemId);
		plugin.onMenuOptionClicked(new MenuOptionClicked(entry));
	}

	BufferedImage frame(long aheadMs) throws Exception
	{
		final long now = System.nanoTime() + aheadMs * MS;
		fadeIn().update(now);
		final BufferedImage canvas = new BufferedImage(200, 120, BufferedImage.TYPE_INT_ARGB);
		fadeOut.render(canvas.createGraphics(), now);
		scaleIn.render(canvas.createGraphics(), now);
		return canvas;
	}

	int centre(BufferedImage canvas, int slot)
	{
		final Rectangle bounds = bounds(slot);
		return canvas.getRGB(bounds.x + bounds.width / 2, bounds.y + bounds.height / 2);
	}

	static int red(int argb)
	{
		return new Color(argb, true).getRed();
	}

	static int blue(int argb)
	{
		return new Color(argb, true).getBlue();
	}

	/** The slot begins as the sprite it held and ends native, with every frame between a mixture of the two. */
	void assertBlendsFromRedToBlue(int slot) throws Exception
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

	void assertNative(BufferedImage canvas, int... slotIndexes)
	{
		for (int slot : slotIndexes)
		{
			assertEquals("nothing is drawn over slot " + slot, 0, centre(canvas, slot));
			assertEquals("slot " + slot + " is native", 0, slots[slot].opacity.get());
		}
	}

	void assertTouched(int slot)
	{
		assertEquals("slot " + slot + " is held back", 255, slots[slot].opacity.get());
	}
}
