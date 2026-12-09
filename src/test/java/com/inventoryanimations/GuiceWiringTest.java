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

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import net.runelite.api.Client;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;
import static org.junit.Assert.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Builds the plugin the way RuneLite does, with only what RuneLite provides. Unit tests construct everything by hand,
 * so this is the only test that shows the constructors can be satisfied by injection.
 * No {@code ItemManager} is provided: nothing here may need it.
 */
public class GuiceWiringTest
{
	@Test
	public void thePluginAndBothOverlaysAreBuiltFromTheClientAlone()
	{
		final OverlayManager overlayManager = mock(OverlayManager.class);
		final Injector injector = Guice.createInjector(new AbstractModule()
		{
			@Override
			protected void configure()
			{
				bind(Client.class).toInstance(mock(Client.class));
				bind(ClientThread.class).toInstance(mock(ClientThread.class));
				bind(OverlayManager.class).toInstance(overlayManager);
				bind(InventoryAnimationsConfig.class).toInstance(mock(InventoryAnimationsConfig.class));
			}
		});

		assertNotNull(injector.getInstance(ItemSprites.class));
		assertNotNull(injector.getInstance(InventoryScaleInOverlay.class));
		assertNotNull(injector.getInstance(InventoryFadeOutOverlay.class));

		final InventoryAnimationsPlugin plugin = injector.getInstance(InventoryAnimationsPlugin.class);
		assertNotNull(plugin);
		plugin.startUp();
		verify(overlayManager, times(2)).add(any(Overlay.class));
	}
}
