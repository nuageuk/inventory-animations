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
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.ScriptID;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.AsyncBufferedImage;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Runs the plugin with its real tracker, fades and overlays over fake widgets that behave like the client's,
 * and checks the pixels drawn and the opacities left behind. Each frame is drawn at a time some way ahead of the present.
 */
public class AnimationLifecycleTest
{
	private static final long MS = 1_000_000L;
	private static final int RED = 0xFFFF0000;
	private static final int SWORD = 1277;
	private static final int OTHER_SWORD = 1279;
	private static final int PIE = 2325;
	private static final int EMPTY_ID = -1;
	private static final int SWORD_SLOT = 3;
	private static final int PIE_SLOT = 5;
	private static final int WEAPON = InventorySlots.EQUIPMENT_KEY + EquipmentInventorySlot.WEAPON.getSlotIdx();
	private static final Rectangle SWORD_SLOT_BOUNDS = new Rectangle(40, 60, 36, 32);
	private static final Rectangle PIE_SLOT_BOUNDS = new Rectangle(100, 60, 36, 32);
	private static final Rectangle WEAPON_BOUNDS = new Rectangle(200, 60, 36, 32);

	/** A widget whose item and opacity are changed the way the client changes them. */
	private static class FakeSlot
	{
		private final Widget widget = mock(Widget.class);
		private final AtomicInteger item;
		private final AtomicInteger opacity = new AtomicInteger();

		private FakeSlot(int parentId, int index, Rectangle bounds, int item)
		{
			this.item = new AtomicInteger(item);
			when(widget.getParentId()).thenReturn(parentId);
			when(widget.getIndex()).thenReturn(index);
			when(widget.getBounds()).thenReturn(bounds);
			when(widget.getItemId()).thenAnswer(invocation -> this.item.get());
			when(widget.isHidden()).thenAnswer(invocation -> this.item.get() == EMPTY_ID);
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
	private final ItemSprites sprites = mock(ItemSprites.class);
	private final InventoryAnimationsConfig config = mock(InventoryAnimationsConfig.class, CALLS_REAL_METHODS);
	private final InventoryFadeOutOverlay fadeOut = new InventoryFadeOutOverlay(client, sprites, config);
	private final InventoryScaleInOverlay scaleIn = new InventoryScaleInOverlay(client, sprites);
	private final InventoryAnimationsPlugin plugin = new InventoryAnimationsPlugin();
	private final Widget items = mock(Widget.class);
	private final Map<Integer, FakeSlot> inventory = new HashMap<>();
	private FakeSlot sword;
	private FakeSlot pie;
	private FakeSlot weapon;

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

	@Before
	public void setUp() throws Exception
	{
		doReturn(Easing.LINEAR).when(config).easing();
		doAnswer(invocation ->
		{
			((Runnable) invocation.getArgument(0)).run();
			return null;
		}).when(clientThread).invoke(any(Runnable.class));
		final AsyncBufferedImage image = new AsyncBufferedImage(mock(ClientThread.class), 36, 32, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 32; y++)
		{
			for (int x = 0; x < 36; x++)
			{
				image.setRGB(x, y, RED);
			}
		}
		when(sprites.create(anyInt(), anyInt())).thenReturn(image);

		when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(items);
		sword = inventorySlot(SWORD_SLOT, SWORD_SLOT_BOUNDS, SWORD);
		pie = inventorySlot(PIE_SLOT, PIE_SLOT_BOUNDS, PIE);
		final Widget layer = mock(Widget.class);
		weapon = new FakeSlot(InterfaceID.Wornitems.SLOT3, 1, WEAPON_BOUNDS, EMPTY_ID);
		when(layer.getChild(1)).thenReturn(weapon.widget);
		when(client.getWidget(InterfaceID.Wornitems.SLOT3)).thenReturn(layer);

		inject("client", client);
		inject("clientThread", clientThread);
		inject("overlayManager", mock(OverlayManager.class));
		inject("config", config);
		inject("fadeOut", fadeOut);
		inject("scaleIn", scaleIn);
		plugin.startUp();

		// The first snapshots are baselines
		inventoryChanges(SWORD, PIE);
		wornChanges(EMPTY_ID);
	}

	private FakeSlot inventorySlot(int index, Rectangle bounds, int item)
	{
		final FakeSlot slot = new FakeSlot(InterfaceID.Inventory.ITEMS, index, bounds, item);
		when(items.getChild(index)).thenReturn(slot.widget);
		inventory.put(index, slot);
		return slot;
	}

	private void change(int containerId, Item[] contents)
	{
		final ItemContainer container = mock(ItemContainer.class);
		when(container.getItems()).thenReturn(contents);
		plugin.onItemContainerChanged(new ItemContainerChanged(containerId, container));
	}

	/** Reports the inventory with the given items in the sword and pie slots, which the client then redraws. */
	private void inventoryChanges(int inSwordSlot, int inPieSlot)
	{
		final Item[] contents = new Item[28];
		java.util.Arrays.fill(contents, new Item(EMPTY_ID, 0));
		contents[SWORD_SLOT] = new Item(inSwordSlot, inSwordSlot == EMPTY_ID ? 0 : 1);
		contents[PIE_SLOT] = new Item(inPieSlot, inPieSlot == EMPTY_ID ? 0 : 1);
		change(InventoryID.INV, contents);
		redraw(sword, inSwordSlot);
		redraw(pie, inPieSlot);
	}

	/** The client redraws a slot after its container changes, which its script announces. */
	private void redraw(FakeSlot slot, int item)
	{
		if (slot.item.getAndSet(item) != item)
		{
			when(client.getScriptActiveWidget()).thenReturn(slot.widget);
			plugin.onScriptPostFired(new ScriptPostFired(ScriptID.INVENTORY_DRAWITEM));
		}
	}

	private void wornChanges(int inWeaponSlot)
	{
		final Item[] contents = new Item[14];
		java.util.Arrays.fill(contents, new Item(EMPTY_ID, 0));
		contents[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(inWeaponSlot, inWeaponSlot == EMPTY_ID ? 0 : 1);
		change(InventoryID.WORN, contents);
		weapon.item.set(inWeaponSlot);
	}

	private void click(String option, int slot, int itemId)
	{
		final MenuEntry entry = mock(MenuEntry.class);
		when(entry.getOption()).thenReturn(option);
		when(entry.getType()).thenReturn(MenuAction.CC_OP);
		when(entry.getParam0()).thenReturn(slot);
		when(entry.getParam1()).thenReturn(InterfaceID.Inventory.ITEMS);
		when(entry.getItemId()).thenReturn(itemId);
		plugin.onMenuOptionClicked(new MenuOptionClicked(entry));
	}

	/** Draws both overlays the given number of milliseconds ahead of the present, as the client does each frame. */
	private BufferedImage frame(long aheadMs) throws Exception
	{
		return frameAt(System.nanoTime() + aheadMs * MS);
	}

	private BufferedImage frameAt(long now) throws Exception
	{
		fadeIn().update(now);
		final BufferedImage canvas = new BufferedImage(300, 120, BufferedImage.TYPE_INT_ARGB);
		fadeOut.render(canvas.createGraphics(), now);
		scaleIn.render(canvas.createGraphics(), now);
		return canvas;
	}

	private static int pixel(BufferedImage canvas, Rectangle slot)
	{
		return canvas.getRGB(slot.x + slot.width / 2, slot.y + slot.height / 2);
	}

	@Test
	public void equippingFromTheInventoryAnimatesBothSlotsThenLeavesBothNative() throws Exception
	{
		inventoryChanges(EMPTY_ID, PIE);
		wornChanges(SWORD);

		frame(20);
		final BufferedImage during = frame(60);
		assertNotEquals("the sword ghost leaves its inventory slot", 0, pixel(during, SWORD_SLOT_BOUNDS));
		assertNotEquals("the sword scales into its worn slot", 0, pixel(during, WEAPON_BOUNDS));
		assertEquals("the native worn icon is held back while it is drawn", 255, weapon.opacity.get());
		assertEquals("nothing is drawn over the unchanged pie", 0, pixel(during, PIE_SLOT_BOUNDS));

		final BufferedImage after = frame(500);
		assertEquals(0, pixel(after, SWORD_SLOT_BOUNDS));
		assertEquals(0, pixel(after, WEAPON_BOUNDS));
		assertEquals(0, weapon.opacity.get());
	}

	@Test
	public void switchingTheWornItemMidAnimationNeverLeavesTheIconHidden() throws Exception
	{
		wornChanges(SWORD);
		frame(20);
		assertEquals(255, weapon.opacity.get());

		wornChanges(OTHER_SWORD);
		frame(40);
		assertNotEquals(0, pixel(frame(60), WEAPON_BOUNDS));

		frame(800);
		assertEquals(0, pixel(frame(900), WEAPON_BOUNDS));
		assertEquals(0, weapon.opacity.get());
	}

	@Test
	public void disablingThePluginMidAnimationRestoresEveryNativeIcon() throws Exception
	{
		wornChanges(SWORD);
		frame(20);
		assertEquals(255, weapon.opacity.get());

		plugin.shutDown();

		assertEquals(0, weapon.opacity.get());
	}

	@Test
	public void switchingThePluginOffAndStraightOnStillRestoresTheIconsTheOldAnimationsHid() throws Exception
	{
		wornChanges(SWORD);
		frame(20);
		assertEquals(255, weapon.opacity.get());

		// The client thread runs what it is given a little later, by which time the plugin has started again
		final java.util.List<Runnable> queued = new java.util.ArrayList<>();
		doAnswer(invocation -> queued.add(invocation.getArgument(0))).when(clientThread).invoke(any(Runnable.class));
		plugin.shutDown();
		plugin.startUp();
		queued.forEach(Runnable::run);

		assertEquals(0, weapon.opacity.get());
	}

	@Test
	public void openingTheBankMidAnimationRestoresNativeIconsAndForgetsGhosts() throws Exception
	{
		inventoryChanges(EMPTY_ID, PIE);
		wornChanges(SWORD);
		frame(20);

		plugin.onWidgetLoaded(new WidgetLoaded());
		final WidgetLoaded bank = new WidgetLoaded();
		bank.setGroupId(InterfaceID.BANKSIDE);
		plugin.onWidgetLoaded(bank);

		final BufferedImage canvas = frame(30);
		assertEquals(0, weapon.opacity.get());
		assertEquals(0, pixel(canvas, SWORD_SLOT_BOUNDS));
		assertEquals(0, pixel(canvas, WEAPON_BOUNDS));
	}

	@Test
	public void eatingWhileTheFoodIsStillScalingInRestoresItAndFadesItOut() throws Exception
	{
		inventoryChanges(SWORD, EMPTY_ID);
		inventoryChanges(SWORD, PIE);
		frame(20);
		assertEquals(255, pie.opacity.get());

		click("Eat", PIE_SLOT, PIE);
		inventoryChanges(SWORD, EMPTY_ID);

		final BufferedImage canvas = frame(40);
		assertEquals("the scale-in is cancelled and the slot is native again", 0, pie.opacity.get());
		assertNotEquals("the eaten pie leaves a ghost", 0, canvas.getRGB(PIE_SLOT_BOUNDS.x + 18, PIE_SLOT_BOUNDS.y + 16));
		assertEquals(0, pixel(frame(1000), PIE_SLOT_BOUNDS));
	}

	@Test
	public void aPotionDoseBlendsIntoTheNextWhileTheNativeItemIsRestoredAtTheEnd() throws Exception
	{
		click("Eat", PIE_SLOT, PIE);
		inventoryChanges(SWORD, OTHER_SWORD);
		frame(20);
		assertEquals("the native item is held while the blend is drawn", 255, pie.opacity.get());
		// Neither a fade nor a scale is running over the replacement, so a sprite that does not change stays fully opaque
		assertEquals(RED, frame(40).getRGB(PIE_SLOT_BOUNDS.x + 18, PIE_SLOT_BOUNDS.y + 16));

		frame(600);
		assertEquals(0, pixel(frame(700), PIE_SLOT_BOUNDS));
		assertEquals(0, pie.opacity.get());
	}

	@Test
	public void aReplacementIsCutShortByANewItemEvenWhenFadeInAndScaleInAreOff() throws Exception
	{
		doReturn(false).when(config).fadeIn();
		doReturn(false).when(config).scaleIn();
		click("Eat", PIE_SLOT, PIE);
		inventoryChanges(SWORD, OTHER_SWORD);
		frame(20);
		assertEquals(255, pie.opacity.get());

		// Something else lands in the slot, as when it is decanted or swapped by the server
		inventoryChanges(SWORD, SWORD);
		final BufferedImage canvas = frame(40);

		assertEquals("the slot is native again", 0, pie.opacity.get());
		assertEquals("the old blend is no longer drawn over the new item", 0, pixel(canvas, PIE_SLOT_BOUNDS));
	}

	@Test
	public void anOverlayThatIsNotBeingDrawnShowsTheNativeItemAgain() throws Exception
	{
		wornChanges(SWORD);
		// Updates run but the overlay is never drawn, as when the layer it belongs to is not rendered
		final long drawn = System.nanoTime() + 20 * MS;
		fadeIn().update(drawn);
		assertEquals(255, weapon.opacity.get());

		fadeIn().update(drawn + MS);
		fadeIn().update(drawn + 2 * MS);
		assertEquals("a few frames are not yet taken as a stall", 255, weapon.opacity.get());

		fadeIn().update(drawn + InventoryScaleInOverlay.STALL_NANOS + MS);

		assertEquals(0, weapon.opacity.get());
	}

	@Test
	public void aLowFrameRateDoesNotCutAnAnimationShortAsAStall() throws Exception
	{
		wornChanges(SWORD);

		// 15 FPS: the overlay is drawn every frame, but the frames are further apart than the stall interval
		frame(20);
		assertNotEquals(0, pixel(frame(86), WEAPON_BOUNDS));
		assertEquals("the native icon is still held while the overlay draws", 255, weapon.opacity.get());

		frame(152);
		assertEquals(0, pixel(frame(500), WEAPON_BOUNDS));
		assertEquals(0, weapon.opacity.get());
	}

	@Test
	public void rapidRandomChangesAlwaysEndWithEverythingNativeAndNothingDrawn() throws Exception
	{
		final java.util.Random random = new java.util.Random(7);
		final int[] ids = {EMPTY_ID, SWORD, OTHER_SWORD, PIE};
		for (int step = 0; step < 3_000; step++)
		{
			switch (random.nextInt(4))
			{
				case 0:
					inventoryChanges(ids[random.nextInt(ids.length)], ids[random.nextInt(ids.length)]);
					break;
				case 1:
					wornChanges(ids[random.nextInt(ids.length)]);
					break;
				case 2:
					click(random.nextBoolean() ? "Eat" : "Drink", random.nextBoolean() ? SWORD_SLOT : PIE_SLOT, ids[1 + random.nextInt(3)]);
					break;
				default:
					frame(random.nextInt(120));
			}
		}

		// Whatever was under way, a long enough wait leaves the native items showing and nothing drawn over them
		frame(5_000);
		final BufferedImage canvas = frame(5_100);
		assertEquals(0, weapon.opacity.get());
		assertEquals(0, sword.opacity.get());
		assertEquals(0, pie.opacity.get());
		for (Rectangle bounds : new Rectangle[]{SWORD_SLOT_BOUNDS, PIE_SLOT_BOUNDS, WEAPON_BOUNDS})
		{
			assertEquals(0, pixel(canvas, bounds));
		}
	}

	/**
	 * Changes, clicks, drags, rebuilt and hidden widgets, the bank opening and settings flipping, at frame gaps from 16 ms to a stall,
	 * on several seeds. However the run goes, nothing may be left invisible, and nothing may be left drawn.
	 */
	@Test
	public void randomisedLifecyclesAlwaysSettleNativeWhateverHappensToTheWidgetsAndSettings() throws Exception
	{
		final int[] ids = {EMPTY_ID, SWORD, OTHER_SWORD, PIE};
		final long[] gaps = {16, 20, 33, 66, 66, 150, 400};
		final Widget layer = client.getWidget(InterfaceID.Wornitems.SLOT3);
		for (long seed = 1; seed <= 25; seed++)
		{
			final java.util.Random random = new java.util.Random(seed);
			long now = System.nanoTime() + 10_000 * MS * seed;
			for (int step = 0; step < 600; step++)
			{
				switch (random.nextInt(12))
				{
					case 0:
					case 1:
						inventoryChanges(ids[random.nextInt(ids.length)], ids[random.nextInt(ids.length)]);
						break;
					case 2:
						wornChanges(ids[random.nextInt(ids.length)]);
						break;
					case 3:
						click(random.nextBoolean() ? "Eat" : "Drink", random.nextBoolean() ? SWORD_SLOT : PIE_SLOT, ids[1 + random.nextInt(3)]);
						break;
					case 4:
						// The interface is closed, or its widgets are rebuilt, or it comes back
						when(client.getWidget(InterfaceID.Wornitems.SLOT3)).thenReturn(random.nextBoolean() ? null : layer);
						break;
					case 5:
						when(client.isDraggingWidget()).thenReturn(random.nextBoolean());
						when(client.getDraggedWidget()).thenReturn(random.nextBoolean() ? sword.widget : weapon.widget);
						break;
					case 6:
						final WidgetLoaded loaded = new WidgetLoaded();
						loaded.setGroupId(InterfaceID.BANKSIDE);
						plugin.onWidgetLoaded(loaded);
						break;
					case 7:
						doReturn(random.nextBoolean()).when(config).fadeIn();
						doReturn(random.nextBoolean()).when(config).scaleIn();
						doReturn(random.nextBoolean()).when(config).fadeOut();
						doReturn(random.nextBoolean()).when(config).animateEquipment();
						doReturn(random.nextBoolean()).when(config).animatePotions();
						doReturn(random.nextBoolean() ? DrinkingStyle.DRAIN : DrinkingStyle.CROSSFADE).when(config).drinkingStyle();
						break;
					default:
						now += gaps[random.nextInt(gaps.length)] * MS;
						frameAt(now);
				}
			}

			// Put everything back, and let whatever is left run out
			when(client.getWidget(InterfaceID.Wornitems.SLOT3)).thenReturn(layer);
			when(client.isDraggingWidget()).thenReturn(false);
			frameAt(now + 5_000 * MS);
			final BufferedImage canvas = frameAt(now + 5_100 * MS);
			assertEquals("seed " + seed, 0, weapon.opacity.get());
			assertEquals("seed " + seed, 0, sword.opacity.get());
			assertEquals("seed " + seed, 0, pie.opacity.get());
			for (Rectangle bounds : new Rectangle[]{SWORD_SLOT_BOUNDS, PIE_SLOT_BOUNDS, WEAPON_BOUNDS})
			{
				assertEquals("seed " + seed, 0, pixel(canvas, bounds));
			}
		}
	}

	@Test
	public void everyDoseOfAPotionBlendsIntoTheNext() throws Exception
	{
		final int[] doses = {3000, 3002, 3004, 3006, 229};
		inventoryChanges(SWORD, doses[0]);
		frame(1000);
		for (int dose = 1; dose < doses.length; dose++)
		{
			click("Drink", PIE_SLOT, doses[dose - 1]);
			inventoryChanges(SWORD, doses[dose]);
			assertEquals("dose " + dose + " is blended", 255, pie.opacity.get());
			assertEquals(RED, frame(20).getRGB(PIE_SLOT_BOUNDS.x + 18, PIE_SLOT_BOUNDS.y + 16));
			frame(1000);
			assertEquals("dose " + dose + " ends native", 0, pie.opacity.get());
		}
	}

	@Test
	public void dosesDrunkBeforeTheLastBlendHasFinishedStillEndNative() throws Exception
	{
		final int[] doses = {3000, 3002, 3004, 3006, 229};
		inventoryChanges(SWORD, doses[0]);
		frame(1000);
		for (int dose = 1; dose < doses.length; dose++)
		{
			click("Drink", PIE_SLOT, doses[dose - 1]);
			inventoryChanges(SWORD, doses[dose]);
			assertEquals("dose " + dose + " is blended", 255, pie.opacity.get());
			frame(20);
		}
		frame(1000);
		assertEquals(0, pie.opacity.get());
	}

	@Test
	public void replacingTheWornWeaponBlendsItIntoTheNewOneThenRestoresTheNativeIcon() throws Exception
	{
		wornChanges(SWORD);
		frame(1000);
		assertEquals(0, weapon.opacity.get());

		wornChanges(OTHER_SWORD);
		frame(20);
		assertEquals("the native icon is held while the blend is drawn", 255, weapon.opacity.get());
		assertEquals("no fade or scale runs over the replacement", RED, frame(40).getRGB(WEAPON_BOUNDS.x + 18, WEAPON_BOUNDS.y + 16));
		assertEquals("nothing is drawn in the inventory for it", 0, pixel(frame(40), SWORD_SLOT_BOUNDS));

		assertEquals(0, pixel(frame(1000), WEAPON_BOUNDS));
		assertEquals(0, weapon.opacity.get());
	}

	@Test
	public void aWornReplacementStalledOrInterruptedByAnotherChangeEndsNative() throws Exception
	{
		wornChanges(SWORD);
		frame(1000);
		wornChanges(OTHER_SWORD);
		frame(20);
		assertEquals(255, weapon.opacity.get());

		// Replaced again before the first has finished, then taken off
		wornChanges(SWORD);
		frame(20);
		wornChanges(EMPTY_ID);
		frame(1000);
		assertEquals(0, weapon.opacity.get());
		assertEquals(0, pixel(frame(2000), WEAPON_BOUNDS));
	}

	@Test
	public void aWornChangeMadeWhileTheEquipmentTabIsHiddenIsNotReplayedWhenItIsShown() throws Exception
	{
		final Widget layer = client.getWidget(InterfaceID.Wornitems.SLOT3);
		when(client.getWidget(InterfaceID.Wornitems.SLOT3)).thenReturn(null);

		wornChanges(SWORD);
		frame(20);
		when(client.getWidget(InterfaceID.Wornitems.SLOT3)).thenReturn(layer);

		final BufferedImage shown = frame(60);
		assertEquals("nothing is replayed over the icon", 0, pixel(shown, WEAPON_BOUNDS));
		assertEquals(0, weapon.opacity.get());
		assertEquals(0, pixel(frame(2000), WEAPON_BOUNDS));
	}

	@Test
	public void theEquipmentTabBeingHiddenMidAnimationRestoresTheIconAndDoesNotResumeWhenShownAgain() throws Exception
	{
		final Widget layer = client.getWidget(InterfaceID.Wornitems.SLOT3);
		wornChanges(SWORD);
		frame(20);
		assertEquals(255, weapon.opacity.get());

		when(client.getWidget(InterfaceID.Wornitems.SLOT3)).thenReturn(null);
		frame(40);
		assertEquals("the icon is native while the tab is away", 0, weapon.opacity.get());
		when(client.getWidget(InterfaceID.Wornitems.SLOT3)).thenReturn(layer);

		assertEquals(0, pixel(frame(60), WEAPON_BOUNDS));
		assertEquals(0, weapon.opacity.get());
	}

	private static GameStateChanged state(GameState gameState)
	{
		final GameStateChanged event = new GameStateChanged();
		event.setGameState(gameState);
		return event;
	}

	private int previousIdOfFade(int key) throws Exception
	{
		final Field fades = InventoryFadeIn.class.getDeclaredField("fades");
		fades.setAccessible(true);
		final Object fade = ((Map<?, ?>) fades.get(fadeIn())).get(key);
		if (fade == null)
		{
			return -2;
		}
		final Field previous = fade.getClass().getDeclaredField("previousId");
		previous.setAccessible(true);
		return previous.getInt(fade);
	}

	@Test
	public void theBeforeRenderEventAdvancesTheAnimations() throws Exception
	{
		wornChanges(SWORD);
		plugin.onBeforeRender(new BeforeRender());
		assertEquals("the render event begins the pending worn fade", 255, weapon.opacity.get());
	}

	@Test
	public void closingASidePanelRestoresNativeIconsAndForgetsGhosts() throws Exception
	{
		inventoryChanges(EMPTY_ID, PIE);
		wornChanges(SWORD);
		frame(20);
		assertEquals(255, weapon.opacity.get());
		assertNotEquals(0, pixel(frame(30), SWORD_SLOT_BOUNDS));

		plugin.onWidgetClosed(new WidgetClosed(InterfaceID.BANKSIDE, 0, true));

		assertEquals(0, weapon.opacity.get());
		assertEquals(0, pixel(frame(40), SWORD_SLOT_BOUNDS));
	}

	@Test
	public void aScriptThatIsNotTheSlotDrawIsIgnored() throws Exception
	{
		final Item[] contents = new Item[28];
		java.util.Arrays.fill(contents, new Item(EMPTY_ID, 0));
		contents[SWORD_SLOT] = new Item(SWORD, 1);
		contents[PIE_SLOT] = new Item(OTHER_SWORD, 1);
		change(InventoryID.INV, contents);
		pie.item.set(OTHER_SWORD);
		when(client.getScriptActiveWidget()).thenReturn(pie.widget);

		plugin.onScriptPostFired(new ScriptPostFired(1));

		assertEquals("another script does not begin the fade", 0, pie.opacity.get());
	}

	@Test
	public void loggingOutDropsTheInventoryBaseline() throws Exception
	{
		plugin.onGameStateChanged(state(GameState.LOGIN_SCREEN));
		inventoryChanges(SWORD, EMPTY_ID);
		assertEquals("what is missing after logging in is not a removal", 0, pixel(frame(30), PIE_SLOT_BOUNDS));
	}

	@Test
	public void loggingOutDropsAnEatClickSoALaterChangeIsNotAMeal() throws Exception
	{
		click("Eat", PIE_SLOT, PIE);
		plugin.onGameStateChanged(state(GameState.LOGIN_SCREEN));
		inventoryChanges(SWORD, PIE);
		inventoryChanges(SWORD, OTHER_SWORD);
		assertEquals("a click from before logging out does not make a later change a meal", -1, previousIdOfFade(PIE_SLOT));
	}

	@Test
	public void loggingOutRestoresIconsAndForgetsGhosts() throws Exception
	{
		inventoryChanges(EMPTY_ID, PIE);
		wornChanges(SWORD);
		frame(20);
		assertEquals(255, weapon.opacity.get());

		plugin.onGameStateChanged(state(GameState.LOGIN_SCREEN));

		assertEquals(0, weapon.opacity.get());
		assertEquals(0, pixel(frame(40), SWORD_SLOT_BOUNDS));
	}

	@Test
	public void shuttingDownForgetsGhosts() throws Exception
	{
		inventoryChanges(EMPTY_ID, PIE);
		assertNotEquals(0, pixel(frame(30), SWORD_SLOT_BOUNDS));

		plugin.shutDown();

		assertEquals(0, pixel(frame(40), SWORD_SLOT_BOUNDS));
	}

	@Test
	public void shuttingDownDropsAnEatClick() throws Exception
	{
		click("Eat", PIE_SLOT, PIE);
		plugin.shutDown();
		plugin.startUp();
		inventoryChanges(SWORD, PIE);
		inventoryChanges(SWORD, OTHER_SWORD);
		assertEquals(-1, previousIdOfFade(PIE_SLOT));
	}

	@Test
	public void shuttingDownDropsBothBaselines() throws Exception
	{
		plugin.shutDown();
		plugin.startUp();
		inventoryChanges(SWORD, EMPTY_ID);
		wornChanges(SWORD);
		assertEquals("no baseline was kept, so the removal is not a removal", 0, pixel(frame(30), PIE_SLOT_BOUNDS));
		assertEquals("no baseline was kept, so the worn item does not animate", 0, weapon.opacity.get());
	}

	@Test
	public void startingUpSeedsBothBaselinesFromWhatIsHeld() throws Exception
	{
		final Item[] held = new Item[28];
		java.util.Arrays.fill(held, new Item(EMPTY_ID, 0));
		held[SWORD_SLOT] = new Item(SWORD, 1);
		held[PIE_SLOT] = new Item(PIE, 1);
		final ItemContainer inventoryContainer = mock(ItemContainer.class);
		when(inventoryContainer.getItems()).thenReturn(held);
		when(client.getItemContainer(InventoryID.INV)).thenReturn(inventoryContainer);
		final Item[] worn = new Item[14];
		java.util.Arrays.fill(worn, new Item(EMPTY_ID, 0));
		final ItemContainer wornContainer = mock(ItemContainer.class);
		when(wornContainer.getItems()).thenReturn(worn);
		when(client.getItemContainer(InventoryID.WORN)).thenReturn(wornContainer);

		plugin.shutDown();
		plugin.startUp();
		inventoryChanges(SWORD, EMPTY_ID);
		wornChanges(SWORD);

		assertNotEquals("the pie that was held has been eaten away, which is a removal", 0, pixel(frame(30), PIE_SLOT_BOUNDS));
		frame(20);
		assertEquals("the sword was equipped after start-up, which animates", 255, weapon.opacity.get());
	}

	@Test
	public void aWornContainerWithMoreSlotsThanTheClientHasTodayDoesNotBreakTheFrames() throws Exception
	{
		// A later client could report more worn slots than there are interfaces for; those have no icon to animate
		final Item[] before = new Item[16];
		java.util.Arrays.fill(before, new Item(EMPTY_ID, 0));
		change(InventoryID.WORN, before);
		final Item[] after = before.clone();
		after[14] = new Item(SWORD, 1);
		after[15] = new Item(OTHER_SWORD, 1);
		change(InventoryID.WORN, after);

		// None of this throws, and the slots that do exist are untouched
		frame(20);
		frame(60);
		assertEquals(0, frame(1000).getRGB(WEAPON_BOUNDS.x + 18, WEAPON_BOUNDS.y + 16));
		assertEquals(0, weapon.opacity.get());
		assertEquals(0, sword.opacity.get());
		assertEquals(0, pie.opacity.get());
	}
}
