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
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Constants;
import net.runelite.api.SpritePixels;
import net.runelite.api.widgets.ItemQuantityMode;

/**
 * Builds the sprite of an item exactly as the inventory draws it: with its outline, its quantity and the drop shadow of the native slot.
 * That shadow is grey, not the dark brown that {@code ItemManager} uses for its own images, so the two are not interchangeable here.
 * Every call builds a new image, so a caller keeps the one it needs for as long as it needs it. Must be used from the client thread.
 */
class ItemSprites
{
	/** The colour of the drop shadow the client draws under the items of its inventory slots. */
	static final int NATIVE_SHADOW_COLOR = 0x333333;

	private final Client client;

	@Inject
	ItemSprites(Client client)
	{
		this.client = client;
	}

	/** Returns the sprite, or null if the client cannot build one. The stack number is part of the image when there is more than one. */
	BufferedImage create(int itemId, int quantity)
	{
		final SpritePixels pixels = client.createItemSprite(itemId, quantity, 1, NATIVE_SHADOW_COLOR,
			quantity > 1 ? ItemQuantityMode.ALWAYS : ItemQuantityMode.NEVER, false, Constants.CLIENT_DEFAULT_ZOOM);
		if (pixels == null)
		{
			return null;
		}

		final BufferedImage image = new BufferedImage(Constants.ITEM_SPRITE_WIDTH, Constants.ITEM_SPRITE_HEIGHT, BufferedImage.TYPE_INT_ARGB);
		pixels.toBufferedImage(image);
		return image;
	}
}
