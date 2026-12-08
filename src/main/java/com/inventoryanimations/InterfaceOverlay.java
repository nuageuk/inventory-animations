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

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.Arrays;
import java.util.List;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Draws after one inventory interface, and so only what belongs to the slots of that interface.
 * The main inventory and the one beside the bank each have their own, so that a frame in which the client
 * draws both can neither draw something twice nor draw it before the interface that owns it is painted.
 */
final class InterfaceOverlay extends Overlay
{
	/** Draws what belongs to the slots held by the container. */
	interface Painter
	{
		void paint(Graphics2D graphics, int container);
	}

	private final String name;
	private final int container;
	private final Painter painter;

	private InterfaceOverlay(String name, int interfaceId, int container, Painter painter)
	{
		this.name = name;
		this.container = container;
		this.painter = painter;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.MANUAL);
		drawAfterInterface(interfaceId);
	}

	/** Returns an overlay for the main inventory and one for the inventory beside the bank. */
	static List<Overlay> forInventories(String name, Painter painter)
	{
		return Arrays.asList(
			new InterfaceOverlay(name + "Inventory", InterfaceID.INVENTORY, InterfaceID.Inventory.ITEMS, painter),
			new InterfaceOverlay(name + "Bankside", InterfaceID.BANKSIDE, InterfaceID.Bankside.ITEMS, painter));
	}

	@Override
	public String getName()
	{
		return name;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		painter.paint(graphics, container);
		return null;
	}
}
