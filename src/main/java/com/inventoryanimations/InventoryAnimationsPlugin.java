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

import com.google.inject.Provides;
import java.util.HashMap;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.MenuAction;
import net.runelite.api.ItemContainer;
import net.runelite.api.ScriptID;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetUtil;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;

@PluginDescriptor(
	name = "Inventory Animations",
	description = "Smooth, cosmetic animations for your inventory and equipment, including eating and drinking.",
	tags = {"inventory", "equipment", "animation", "fade", "visual", "cosmetic"}
)
public class InventoryAnimationsPlugin extends Plugin
{
	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private InventoryAnimationsConfig config;

	@Inject
	private InventoryFadeOutOverlay fadeOut;

	@Inject
	private InventoryScaleInOverlay scaleIn;

	/** How many game ticks an eat or drink click may take to show in the inventory, which is normally the next one. */
	private static final int CONSUMPTION_TICKS = 2;

	private static class Consumption
	{
		private final int itemId;
		private final int tick;
		private final boolean food;

		private Consumption(int itemId, int tick, boolean food)
		{
			this.itemId = itemId;
			this.tick = tick;
			this.food = food;
		}
	}

	private final InventoryTracker tracker = new InventoryTracker();
	/** Eat and drink clicks by inventory slot, which are only taken as consumption once that slot changes. */
	private final Map<Integer, Consumption> consumptions = new HashMap<>();
	/** The slot, item and tick of the last click on an inventory item, which shows where an item was when it was acted on. */
	private int clickedSlot = -1;
	private int clickedItem = -1;
	private int clickedTick;
	private final InventoryTracker equipmentTracker = new InventoryTracker();
	private InventoryFadeIn fadeIn;

	@Provides
	InventoryAnimationsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(InventoryAnimationsConfig.class);
	}

	@Override
	protected void startUp()
	{
		fadeIn = new InventoryFadeIn(client, config, scaleIn);
		overlayManager.add(fadeOut);
		overlayManager.add(scaleIn);
		// Seed the baselines so enabling the plugin mid-session does not animate everything already held
		clientThread.invoke(() ->
		{
			seed(tracker, InventoryID.INV);
			seed(equipmentTracker, InventoryID.WORN);
		});
	}

	private void seed(InventoryTracker toSeed, int containerId)
	{
		final ItemContainer container = client.getItemContainer(containerId);
		if (container != null)
		{
			toSeed.update(container.getItems());
		}
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(fadeOut);
		overlayManager.remove(scaleIn);
		// The plugin may start again before the client thread runs this, so it must undo the animations being shut down, not the next ones
		final InventoryFadeIn stopping = fadeIn;
		clientThread.invoke(() ->
		{
			tracker.reset();
			equipmentTracker.reset();
			consumptions.clear();
			stopping.restoreAll();
			fadeOut.clear();
		});
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		// The server resends the inventory when logging in or hopping, which becomes the new baseline
		final GameState state = event.getGameState();
		if (state != GameState.LOGGED_IN && state != GameState.LOADING)
		{
			tracker.reset();
			equipmentTracker.reset();
			consumptions.clear();
			clearAnimations();
		}
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		// A click is only a request, which the server may refuse, so it is not acted on until the slot changes.
		// Anything else done to that slot since, or anywhere in the bank or deposit box, means a later change may not be the click's doing
		final int widget = event.getParam1();
		final int group = WidgetUtil.componentToInterface(widget);
		if (widget == InterfaceID.Inventory.ITEMS || InventorySlots.isSideInventory(widget))
		{
			clickedSlot = event.getParam0();
			clickedItem = event.getItemId();
			clickedTick = client.getTickCount();
		}
		if (group == InterfaceID.BANKMAIN || group == InterfaceID.BANKSIDE && widget != InterfaceID.Bankside.ITEMS
			|| group == InterfaceID.BANK_DEPOSITBOX && widget != InterfaceID.BankDepositbox.INVENTORY)
		{
			consumptions.clear();
		}
		else if (InventorySlots.isSideInventory(widget))
		{
			consumptions.remove(event.getParam0());
		}
		else if (widget == InterfaceID.Inventory.ITEMS)
		{
			final String option = event.getMenuOption();
			final boolean eat = "Eat".equals(option);
			if (event.getMenuAction() == MenuAction.CC_OP && (eat || "Drink".equals(option)))
			{
				consumptions.put(event.getParam0(), new Consumption(event.getItemId(), client.getTickCount(), eat));
			}
			else
			{
				consumptions.remove(event.getParam0());
			}
		}
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		clearIfInventoryReplaced(event.getGroupId());
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed event)
	{
		clearIfInventoryReplaced(event.getGroupId());
	}

	private void clearIfInventoryReplaced(int groupId)
	{
		// The slots on screen are about to move between the inventory and a panel beside it, or a trade is starting or ending,
		// so nothing under way can be kept
		if (InventorySlots.isSideInventoryGroup(groupId) || InventorySlots.isTradingGroup(groupId))
		{
			clearAnimations();
		}
	}

	private void clearAnimations()
	{
		fadeIn.restoreAll();
		fadeOut.clear();
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		final boolean equipment = event.getContainerId() == InventoryID.WORN;
		if (!equipment && event.getContainerId() != InventoryID.INV)
		{
			return;
		}

		// Equipment is always tracked, so that switching animations on later does not animate what is already worn
		final Item[] items = event.getItemContainer().getItems();
		final InventoryTracker.Changes changes = equipment ? equipmentTracker.update(items) : tracker.update(items, pendingConsumptions());
		if (equipment && !config.animateEquipment() || !config.animateWhileBanking() && InventorySlots.isBanking(client))
		{
			return;
		}

		// Equipment slots are keyed above the inventory's, so that the two never share an animation
		final int base = equipment ? InventorySlots.EQUIPMENT_KEY : 0;
		final long now = System.nanoTime();
		for (int slot : changes.changed)
		{
			final int key = base + slot;
			final Item before = changes.before.get(slot);
			final boolean appeared = changes.appeared.contains(slot);
			final Consumption consumption = equipment ? null : consumptions.remove(slot);
			final boolean consumed = consumption != null && before != null && before.getId() == consumption.itemId
				&& client.getTickCount() - consumption.tick <= CONSUMPTION_TICKS
				&& (consumption.food ? config.animateFood() : config.animatePotions());

			// Whatever was running on the slot belongs to what it held before, and is replaced by whatever starts below
			fadeOut.cancel(key);
			fadeIn.cancel(key);

			// An item that is replaced by another, as food or a potion consumed in part or a worn item that is swapped or changes charge,
			// turns into it as one transition instead of leaving and appearing separately
			final InventoryFadeIn.Kind kind = !appeared || before == null ? null
				: equipment ? InventoryFadeIn.Kind.EQUIPMENT
				: !consumed ? null
				: consumption.food ? InventoryFadeIn.Kind.EATING : InventoryFadeIn.Kind.DRINKING;
			if (kind != null)
			{
				fadeIn.transition(key, before, items[slot], kind, now);
			}
			else if (changes.removed.containsKey(slot))
			{
				final int seenAt = equipment ? slot : seenAt(slot, changes.removed.get(slot), items, changes);
				if (seenAt != slot && seenAt != -1)
				{
					fadeOut.cancel(seenAt);
					fadeIn.cancel(seenAt);
				}
				if (seenAt != -1)
				{
					fadeOut.add(base + seenAt, changes.removed.get(slot), now);
				}
			}

			if (appeared && kind == null)
			{
				fadeIn.expect(key, items[slot].getId(), now);
			}
		}
		changes.increased.forEach(slot -> fadeIn.pulse(base + slot, items[slot], true, now));
		changes.decreased.forEach(slot -> fadeIn.pulse(base + slot, items[slot], false, now));
	}

	/**
	 * The slot an item that the container has removed from the given slot was last seen in, or -1 if that cannot be told or the item
	 * was replaced where it was seen. The client may already have moved the item on screen, so that the container's move and removal
	 * reach the plugin as one removal, and a ghost drawn at the container's slot would leave a copy where the item was not. Equipping
	 * over a worn item puts the worn one into the slot the item was moved to, which then holds an item that has arrived, and the item
	 * is replaced there as in any other swap, so it leaves no ghost.
	 * Where the item was seen comes from a click on it in a slot the container never held it in, or from the slots as the player last saw them.
	 * The container is still what decides that the item has gone.
	 */
	private int seenAt(int slot, Item removed, Item[] items, InventoryTracker.Changes changes)
	{
		if (clickedItem == removed.getId() && clickedSlot != slot && clickedSlot >= 0 && clickedSlot < items.length
			&& client.getTickCount() - clickedTick <= CONSUMPTION_TICKS
			&& (changes.changed.contains(clickedSlot) ? !changes.before.containsKey(clickedSlot) : items[clickedSlot].getId() == -1))
		{
			return items[clickedSlot].getId() == -1 ? clickedSlot : -1;
		}

		final Widget widgets = InventorySlots.active(client);
		final Widget shown = widgets == null ? null : InventorySlots.widget(client, widgets, slot);
		if (shown == null || shown.getItemId() == removed.getId())
		{
			return slot;
		}

		int found = -1;
		for (int other = 0; other < items.length; other++)
		{
			final Widget candidate = other == slot ? null : InventorySlots.widget(client, widgets, other);
			if (candidate == null || candidate.getItemId() != removed.getId() || candidate.getItemQuantity() != removed.getQuantity()
				|| items[other].getId() == removed.getId())
			{
				continue;
			}
			if (items[other].getId() != -1 || found != -1)
			{
				return -1;
			}
			found = other;
		}
		return found == -1 ? slot : found;
	}

	/** The item each slot with an eat or drink click still waiting is expected to have held, so that its replacement is not taken for a move. */
	private Map<Integer, Integer> pendingConsumptions()
	{
		final Map<Integer, Integer> pending = new HashMap<>();
		consumptions.forEach((slot, consumption) ->
		{
			if (client.getTickCount() - consumption.tick <= CONSUMPTION_TICKS)
			{
				pending.put(slot, consumption.itemId);
			}
		});
		return pending;
	}

	@Subscribe
	public void onBeforeRender(BeforeRender event)
	{
		fadeIn.update(System.nanoTime());
	}

	@Subscribe
	public void onScriptPostFired(ScriptPostFired event)
	{
		if (event.getScriptId() == ScriptID.INVENTORY_DRAWITEM)
		{
			fadeIn.onSlotDrawn(client.getScriptActiveWidget(), System.nanoTime());
		}
	}
}
