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
import net.runelite.api.Client;
import net.runelite.api.Constants;
import net.runelite.api.SpritePixels;
import net.runelite.api.widgets.ItemQuantityMode;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/** The sprite source: what it asks the client for, and what it returns when the client has nothing. */
public class ItemSpritesTest
{
	private final Client client = mock(Client.class);
	private final ItemSprites sprites = new ItemSprites(client);

	private static SpritePixels pixels(int argb)
	{
		final SpritePixels pixels = mock(SpritePixels.class);
		doAnswer(invocation ->
		{
			final BufferedImage image = invocation.getArgument(0);
			for (int y = 0; y < image.getHeight(); y++)
			{
				for (int x = 0; x < image.getWidth(); x++)
				{
					image.setRGB(x, y, argb);
				}
			}
			return null;
		}).when(pixels).toBufferedImage(any(BufferedImage.class));
		return pixels;
	}

	private void clientBuilds(SpritePixels built)
	{
		when(client.createItemSprite(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyBoolean(), anyInt())).thenReturn(built);
	}

	@Test
	public void theShadowIsTheGreyThatTheNativeSlotDraws()
	{
		// Measured from the pixels of native slots. ItemManager's own dark brown, 0x302020, differs from it in every shadow pixel.
		assertEquals(0x333333, ItemSprites.NATIVE_SHADOW_COLOR);
	}

	@Test
	public void asksTheClientForTheInventoryStyleSpriteOfTheItem()
	{
		clientBuilds(pixels(0xFF123456));

		final BufferedImage image = sprites.create(4151, 1);

		// Border 1, the native shadow, no number, not noted, the default zoom; the id is the item's own, as a noted item has one of its own
		verify(client).createItemSprite(4151, 1, 1, 0x333333, ItemQuantityMode.NEVER, false, Constants.CLIENT_DEFAULT_ZOOM);
		verifyNoMoreInteractions(client);
		assertEquals(Constants.ITEM_SPRITE_WIDTH, image.getWidth());
		assertEquals(Constants.ITEM_SPRITE_HEIGHT, image.getHeight());
		assertEquals(BufferedImage.TYPE_INT_ARGB, image.getType());
		assertEquals(0xFF123456, image.getRGB(3, 3));
	}

	@Test
	public void theStackNumberIsRequestedOnlyForMoreThanOne()
	{
		clientBuilds(pixels(0xFFFFFFFF));

		sprites.create(995, 2);
		sprites.create(995, 1);
		sprites.create(995, 0);
		sprites.create(995, Integer.MAX_VALUE);

		verify(client).createItemSprite(995, 2, 1, 0x333333, ItemQuantityMode.ALWAYS, false, Constants.CLIENT_DEFAULT_ZOOM);
		verify(client).createItemSprite(995, 1, 1, 0x333333, ItemQuantityMode.NEVER, false, Constants.CLIENT_DEFAULT_ZOOM);
		verify(client).createItemSprite(995, 0, 1, 0x333333, ItemQuantityMode.NEVER, false, Constants.CLIENT_DEFAULT_ZOOM);
		verify(client).createItemSprite(995, Integer.MAX_VALUE, 1, 0x333333, ItemQuantityMode.ALWAYS, false, Constants.CLIENT_DEFAULT_ZOOM);
	}

	@Test
	public void aSpriteTheClientCannotBuildIsNull()
	{
		clientBuilds(null);

		assertNull(sprites.create(1, 1));
	}

	@Test
	public void everyCallBuildsAnImageOfItsOwn()
	{
		clientBuilds(pixels(0xFF00FF00));

		final BufferedImage first = sprites.create(1, 1);
		final BufferedImage second = sprites.create(1, 1);

		assertNotNull(first);
		assertNotSame("an animation owns its image, so nothing it holds is shared with another", first, second);
	}

	@Test
	public void aFailureOfTheClientIsNotHidden()
	{
		final IllegalStateException failure = new IllegalStateException("no sprite");
		when(client.createItemSprite(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyBoolean(), anyInt())).thenThrow(failure);

		try
		{
			sprites.create(1, 1);
			fail("the failure is the caller's to see");
		}
		catch (IllegalStateException e)
		{
			assertSame(failure, e);
		}
	}
}
