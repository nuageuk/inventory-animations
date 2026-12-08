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
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.ScriptID;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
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
	description = "Smooth, optional fade animations when items appear in or leave your inventory.",
	tags = {"inventory", "animation", "fade", "visual", "cosmetic"}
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

	private final InventoryTracker tracker = new InventoryTracker();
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
		fadeOut.overlays().forEach(overlayManager::add);
		scaleIn.overlays().forEach(overlayManager::add);
		// Seed the baseline so enabling the plugin mid-session does not animate the whole inventory
		clientThread.invoke(() ->
		{
			final ItemContainer inventory = client.getItemContainer(InventoryID.INV);
			if (inventory != null)
			{
				tracker.update(inventory.getItems());
			}
		});
	}

	@Override
	protected void shutDown()
	{
		fadeOut.overlays().forEach(overlayManager::remove);
		scaleIn.overlays().forEach(overlayManager::remove);
		clientThread.invoke(() ->
		{
			tracker.reset();
			clearAnimations();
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
			clearAnimations();
		}
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		// The slots on screen are about to move between the inventory and the bank, so nothing under way can be kept
		if (event.getGroupId() == InterfaceID.BANKSIDE)
		{
			clearAnimations();
		}
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed event)
	{
		if (event.getGroupId() == InterfaceID.BANKSIDE)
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
		if (event.getContainerId() != InventoryID.INV)
		{
			return;
		}

		final Item[] items = event.getItemContainer().getItems();
		final InventoryTracker.Changes changes = tracker.update(items);
		if (!config.animateWhileBanking() && InventorySlots.isBanking(client))
		{
			return;
		}

		final long now = System.nanoTime();
		for (int slot : changes.changed)
		{
			fadeOut.cancel(slot);
			if (!changes.appeared.contains(slot))
			{
				fadeIn.cancel(slot);
			}
		}
		changes.removed.forEach((slot, item) -> fadeOut.add(slot, item, now));
		for (int slot : changes.appeared)
		{
			fadeIn.expect(slot, items[slot].getId(), now);
		}
		changes.increased.forEach(slot -> fadeIn.pulse(slot, items[slot], true, now));
		changes.decreased.forEach(slot -> fadeIn.pulse(slot, items[slot], false, now));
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
		else if (fadeIn.isAnimating())
		{
			// The bank's slots are drawn by scripts that have no known id, so recognise them by the slot they draw
			fadeIn.onBanksideSlotDrawn(client.getScriptActiveWidget(), System.nanoTime());
		}
	}
}
