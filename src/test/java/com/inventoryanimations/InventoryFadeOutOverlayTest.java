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

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.util.AsyncBufferedImage;
import org.junit.Before;
import org.mockito.ArgumentCaptor;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class InventoryFadeOutOverlayTest
{
	private static final long MS = 1_000_000L;
	private static final long T0 = 10 * MS;
	/** The defaults of the fade-out settings, which the tests below rely on unless they override them. */
	private static final long DURATION_NANOS = 150 * MS;
	private static final float START_ALPHA = 1f;
	private static final int SLOT = 5;
	private static final Item SHARK = new Item(385, 1);

	private final Client client = mock(Client.class);
	private final ItemManager itemManager = mock(ItemManager.class);
	private final Widget items = mock(Widget.class);
	private final Widget slot = mock(Widget.class);
	private final Graphics2D graphics = mock(Graphics2D.class);
	private final AsyncBufferedImage image = mock(AsyncBufferedImage.class);
	private final InventoryAnimationsConfig config = mock(InventoryAnimationsConfig.class, CALLS_REAL_METHODS);
	private final InventoryFadeOutOverlay overlay = new InventoryFadeOutOverlay(client, itemManager, config);

	@Before
	public void setUp()
	{
		doReturn(Easing.LINEAR).when(config).easing();
		when(graphics.create()).thenReturn(graphics);
		when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(items);
		when(items.getId()).thenReturn(InterfaceID.Inventory.ITEMS);
		when(items.getChild(SLOT)).thenReturn(slot);
		when(slot.getBounds()).thenReturn(new Rectangle(40, 60, 36, 32));
		when(slot.isHidden()).thenReturn(true);
		when(image.getWidth()).thenReturn(36);
		when(image.getHeight()).thenReturn(32);
		when(itemManager.getImage(anyInt(), anyInt(), anyBoolean())).thenReturn(image);
	}

	private void verifyDrawn(int times)
	{
		verify(graphics, times(times)).drawImage(eq(image), anyInt(), anyInt(), anyInt(), anyInt(), isNull());
	}

	@Test
	public void appliesConfiguredEasingToAlpha()
	{
		doReturn(Easing.EASE_IN_CUBIC).when(config).easing();
		overlay.add(SLOT, SHARK, T0);

		overlay.render(graphics, T0);
		overlay.render(graphics, T0 + DURATION_NANOS / 2);

		final ArgumentCaptor<Composite> alpha = ArgumentCaptor.forClass(Composite.class);
		verify(graphics, atLeastOnce()).setComposite(alpha.capture());
		final float middle = ((AlphaComposite) alpha.getAllValues().get(1)).getAlpha();
		// Linear would give half the starting alpha; cubic ease-in has only faded by 1/8
		assertEquals(START_ALPHA * 7 / 8, middle, 0.001f);
	}

	private float alphaAt(int draw)
	{
		final ArgumentCaptor<Composite> alpha = ArgumentCaptor.forClass(Composite.class);
		verify(graphics, atLeastOnce()).setComposite(alpha.capture());
		return ((AlphaComposite) alpha.getAllValues().get(draw)).getAlpha();
	}

	private static AsyncBufferedImage solid(int argb)
	{
		final AsyncBufferedImage solid = new AsyncBufferedImage(mock(ClientThread.class), 36, 32, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < solid.getHeight(); y++)
		{
			for (int x = 0; x < solid.getWidth(); x++)
			{
				solid.setRGB(x, y, argb);
			}
		}
		return solid;
	}

	/** Removes two items at once and draws both ghosts on a real canvas, the way several items leave in one update. */
	private void assertBothGhostsAreDrawn(int firstSlot, int firstItem, int secondSlot, int secondItem)
	{
		final int red = 0xFFFF0000;
		final int blue = 0xFF0000FF;
		final Widget other = mock(Widget.class);
		when(items.getChild(9)).thenReturn(other);
		when(other.getBounds()).thenReturn(new Rectangle(140, 60, 36, 32));
		when(other.isHidden()).thenReturn(true);
		when(itemManager.getImage(eq(firstItem), anyInt(), anyBoolean())).thenReturn(solid(red));
		when(itemManager.getImage(eq(secondItem), anyInt(), anyBoolean())).thenReturn(solid(blue));
		final BufferedImage canvas = new BufferedImage(300, 120, BufferedImage.TYPE_INT_ARGB);

		overlay.add(firstSlot, new Item(firstItem, 1), T0);
		overlay.add(secondSlot, new Item(secondItem, 1), T0);
		overlay.render(canvas.createGraphics(), T0);

		assertEquals(red, canvas.getRGB(firstSlot == SLOT ? 58 : 158, 76));
		assertEquals(blue, canvas.getRGB(secondSlot == SLOT ? 58 : 158, 76));
	}

	@Test
	public void drawsEveryGhostWhenSeveralItemsLeaveAtOnce()
	{
		assertBothGhostsAreDrawn(SLOT, SHARK.getId(), 9, 379);
	}

	@Test
	public void drawsEveryGhostWhateverTheirOrder()
	{
		assertBothGhostsAreDrawn(9, SHARK.getId(), SLOT, 379);
	}

	/** Registers a half transparent ghost, and returns a real canvas to draw it on. */
	private BufferedImage halfTransparentGhostCanvas()
	{
		doReturn(50).when(config).fadeOutVisibility();
		doReturn(false).when(config).scaleOut();
		when(itemManager.getImage(anyInt(), anyInt(), anyBoolean())).thenReturn(solid(0xFFFF0000));
		overlay.add(SLOT, SHARK, System.nanoTime());
		return new BufferedImage(300, 120, BufferedImage.TYPE_INT_ARGB);
	}

	/** Opens the bank, whose neighbouring slots show the empty slot item rather than being hidden. */
	private Widget openBank(int shownItemId)
	{
		final Widget bankside = mock(Widget.class);
		final Widget side = mock(Widget.class);
		when(client.getWidget(InterfaceID.Bankside.ITEMS)).thenReturn(bankside);
		when(bankside.getId()).thenReturn(InterfaceID.Bankside.ITEMS);
		when(bankside.getChild(SLOT)).thenReturn(side);
		when(side.getBounds()).thenReturn(new Rectangle(40, 60, 36, 32));
		when(side.isHidden()).thenReturn(false);
		when(side.getItemId()).thenReturn(shownItemId);
		return side;
	}

	@Test
	public void drawsGhostBesideTheBankOnceTheSlotShowsTheEmptySlotItem()
	{
		final Widget side = openBank(SHARK.getId());
		overlay.add(SLOT, SHARK, T0);

		overlay.render(graphics, T0);
		verifyDrawn(0);

		when(side.getItemId()).thenReturn(6512);
		overlay.render(graphics, T0 + MS);
		overlay.render(graphics, T0 + DURATION_NANOS / 2);

		verifyDrawn(2);
	}

	@Test
	public void stopsDrawingGhostBesideTheBankWhenTheSlotReceivesAnItem()
	{
		final Widget side = openBank(6512);
		overlay.add(SLOT, SHARK, T0);
		overlay.render(graphics, T0);

		when(side.getItemId()).thenReturn(379);
		overlay.render(graphics, T0 + MS);
		overlay.render(graphics, T0 + 2 * MS);

		verifyDrawn(1);
	}

	@Test
	public void ignoresTheInventoryWhileTheBankIsOpen()
	{
		openBank(6512);
		overlay.add(SLOT, SHARK, T0);

		overlay.render(graphics, T0);

		// Only the slot beside the bank is drawn on; the hidden inventory slot is never consulted
		verify(slot, never()).getBounds();
	}

	@Test
	public void drawsInTheLayerAboveAllWidgetsForBothInterfaces()
	{
		// Drawn after everything native, so that nothing native paints over it, whichever inventory is on screen
		assertEquals(OverlayLayer.ABOVE_WIDGETS, overlay.getLayer());
		assertTrue(overlay.getDrawHooks().isEmpty());
	}

	private static int alphaAt(BufferedImage canvas, int x)
	{
		return canvas.getRGB(x, 76) >>> 24;
	}

		@Test
	public void drawsOverTheSlotBesideTheBankOnceItIsOpen()
	{
		final BufferedImage canvas = halfTransparentGhostCanvas();
		final Graphics2D real = canvas.createGraphics();

		// Beside no bank, the ghost is drawn over the inventory's own hidden empty slot
		overlay.render(real);
		assertEquals(128, alphaAt(canvas, 58), 3);

		// The bank opens, and the ghost is drawn over the slot beside it, which shows the empty slot item
		overlay.clear();
		final Widget side = openBank(6512);
		when(side.getBounds()).thenReturn(new Rectangle(140, 60, 36, 32));
		final BufferedImage bankCanvas = halfTransparentGhostCanvas();
		overlay.render(bankCanvas.createGraphics());
		assertEquals(0, alphaAt(bankCanvas, 58));
		assertEquals(128, alphaAt(bankCanvas, 158), 3);
	}

	@Test
	public void shrinksTowardsEndScaleAroundTheSlotCentre()
	{
		overlay.add(SLOT, SHARK, T0);

		overlay.render(graphics, T0);
		overlay.render(graphics, T0 + DURATION_NANOS / 2);

		verify(graphics).drawImage(image, 40, 60, 36, 32, null);
		// 36x32 at 82.5% is 30x26, which sits 3 and 3 pixels in from the slot's 36x32 bounds
		verify(graphics).drawImage(image, 43, 63, 30, 26, null);
	}

	@Test
	public void fadesWithoutShrinkingWhenScaleOutIsDisabled()
	{
		doReturn(false).when(config).scaleOut();
		overlay.add(SLOT, SHARK, T0);

		overlay.render(graphics, T0);
		overlay.render(graphics, T0 + DURATION_NANOS / 2);

		verify(graphics, times(2)).drawImage(image, 40, 60, 36, 32, null);
		assertEquals(START_ALPHA / 2, alphaAt(1), 0.001f);
	}

	@Test
	public void shrinksWithoutFadingWhenFadeOutIsDisabled()
	{
		doReturn(false).when(config).fadeOut();
		overlay.add(SLOT, SHARK, T0);

		overlay.render(graphics, T0);
		overlay.render(graphics, T0 + DURATION_NANOS / 2);
		overlay.render(graphics, T0 + DURATION_NANOS + MS);

		verifyDrawn(2);
		verify(graphics).drawImage(image, 43, 63, 30, 26, null);
		assertEquals(1f, alphaAt(0), 0.001f);
		assertEquals(1f, alphaAt(1), 0.001f);
	}

	@Test
	public void usesConfiguredScaleDurationAndEndingScale()
	{
		doReturn(false).when(config).fadeOut();
		doReturn(100).when(config).scaleOutDuration();
		doReturn(50).when(config).scaleOutEnd();
		overlay.add(SLOT, SHARK, T0);

		overlay.render(graphics, T0);
		overlay.render(graphics, T0 + 50 * MS);
		overlay.render(graphics, T0 + 100 * MS);

		verifyDrawn(2);
		// 36x32 at 75% is 27x24
		verify(graphics).drawImage(image, 44, 64, 27, 24, null);
	}

	@Test
	public void lastsAsLongAsTheLongestEffect()
	{
		doReturn(100).when(config).fadeOutDuration();
		doReturn(200).when(config).scaleOutDuration();
		overlay.add(SLOT, SHARK, T0);

		overlay.render(graphics, T0);
		overlay.render(graphics, T0 + 150 * MS);
		overlay.render(graphics, T0 + 200 * MS);

		verifyDrawn(2);
		assertEquals(0f, alphaAt(1), 0.001f);
	}

	@Test
	public void drawsNothingWhenFadeOutAndScaleOutAreBothDisabled()
	{
		doReturn(false).when(config).fadeOut();
		doReturn(false).when(config).scaleOut();

		overlay.add(SLOT, SHARK, T0);
		overlay.render(graphics, T0);

		verifyDrawn(0);
	}

	@Test
	public void usesConfiguredDurationAndStartingVisibility()
	{
		doReturn(false).when(config).scaleOut();
		doReturn(100).when(config).fadeOutDuration();
		doReturn(80).when(config).fadeOutVisibility();
		overlay.add(SLOT, SHARK, T0);

		overlay.render(graphics, T0);
		overlay.render(graphics, T0 + 50 * MS);
		overlay.render(graphics, T0 + 100 * MS);

		verifyDrawn(2);
		assertEquals(0.8f, alphaAt(0), 0.001f);
		assertEquals(0.4f, alphaAt(1), 0.001f);
	}

	@Test
	public void changingSettingsDoesNotAffectAFadeInProgress()
	{
		overlay.add(SLOT, SHARK, T0);
		overlay.render(graphics, T0);

		doReturn(false).when(config).fadeOut();
		doReturn(600).when(config).fadeOutDuration();
		doReturn(100).when(config).fadeOutVisibility();
		overlay.render(graphics, T0 + DURATION_NANOS / 2);
		overlay.render(graphics, T0 + DURATION_NANOS + MS);

		verifyDrawn(2);
		assertEquals(START_ALPHA / 2, alphaAt(1), 0.001f);
	}

	@Test
	public void drawsGhostOverTheEmptySlotWithDecreasingAlpha()
	{
		overlay.add(SLOT, SHARK, T0);

		overlay.render(graphics, T0);
		overlay.render(graphics, T0 + DURATION_NANOS / 2);

		verifyDrawn(2);
		final ArgumentCaptor<Composite> alpha = ArgumentCaptor.forClass(Composite.class);
		verify(graphics, atLeastOnce()).setComposite(alpha.capture());
		final float first = ((AlphaComposite) alpha.getAllValues().get(0)).getAlpha();
		final float middle = ((AlphaComposite) alpha.getAllValues().get(1)).getAlpha();
		assertEquals(START_ALPHA, first, 0.001f);
		assertTrue(middle > 0 && middle < first);
	}

	@Test
	public void stopsDrawingOnceFinished()
	{
		overlay.add(SLOT, SHARK, T0);
		overlay.render(graphics, T0);

		overlay.render(graphics, T0 + DURATION_NANOS);
		overlay.render(graphics, T0 + DURATION_NANOS + MS);

		verifyDrawn(1);
	}

	@Test
	public void doesNotDrawWhileTheSlotStillShowsTheItemNatively()
	{
		when(slot.isHidden()).thenReturn(false);
		overlay.add(SLOT, SHARK, T0);

		overlay.render(graphics, T0 + MS);
		verify(graphics, never()).drawImage(any(BufferedImage.class), anyInt(), anyInt(), any());

		// The slot is then redrawn empty, and the ghost starts from that moment
		when(slot.isHidden()).thenReturn(true);
		overlay.render(graphics, T0 + 100 * MS);
		verifyDrawn(1);
	}

	@Test
	public void neverDrawsOverASlotThatReceivedANewItem()
	{
		overlay.add(SLOT, SHARK, T0);
		overlay.render(graphics, T0);

		when(slot.isHidden()).thenReturn(false);
		overlay.render(graphics, T0 + MS);
		when(slot.isHidden()).thenReturn(true);
		overlay.render(graphics, T0 + 2 * MS);

		verifyDrawn(1);
	}

	@Test
	public void cancelledGhostIsNotDrawn()
	{
		overlay.add(SLOT, SHARK, T0);
		overlay.cancel(SLOT);

		overlay.render(graphics, T0);

		verifyDrawn(0);
	}

	@Test
	public void clearedGhostsAreNotDrawn()
	{
		overlay.add(SLOT, SHARK, T0);
		overlay.clear();

		overlay.render(graphics, T0);

		verifyDrawn(0);
	}

	@Test
	public void pendingGhostExpiresIfTheSlotIsNeverRedrawnEmpty()
	{
		when(slot.isHidden()).thenReturn(false);
		overlay.add(SLOT, SHARK, T0);
		overlay.render(graphics, T0 + InventorySlots.REDRAW_TIMEOUT_NANOS + MS);

		when(slot.isHidden()).thenReturn(true);
		overlay.render(graphics, T0 + InventorySlots.REDRAW_TIMEOUT_NANOS + 2 * MS);

		verifyDrawn(0);
	}

	@Test
	public void missingInventoryWidgetDiscardsGhosts()
	{
		overlay.add(SLOT, SHARK, T0);
		when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(null);
		overlay.render(graphics, T0);

		when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(items);
		overlay.render(graphics, T0 + MS);

		verifyDrawn(0);
	}

	@Test
	public void drawsStackQuantityForStackedItems()
	{
		overlay.add(SLOT, new Item(995, 250), T0);

		overlay.render(graphics, T0);

		verify(itemManager).getImage(995, 250, true);
	}

	private static final int RED = 0xFFFF0000;
	private static final int HALF_PIE = 2333;

	/** Draws the ghost onto a fresh canvas at the given time. */
	private BufferedImage canvasAt(long now)
	{
		final BufferedImage canvas = new BufferedImage(300, 120, BufferedImage.TYPE_INT_ARGB);
		overlay.render(canvas.createGraphics(), now);
		return canvas;
	}

	@Test
	public void crossfadeGhostWaitsForTheSuccessorToBeShown()
	{
		when(itemManager.getImage(anyInt(), anyInt(), anyBoolean())).thenReturn(solid(RED));
		when(slot.isHidden()).thenReturn(false);
		when(slot.getItemId()).thenReturn(SHARK.getId());
		overlay.addConsumed(SLOT, SHARK, HALF_PIE, T0);

		// The slot still shows the item that was consumed, which is drawn natively
		assertEquals(0, canvasAt(T0).getRGB(58, 76));

		when(slot.getItemId()).thenReturn(HALF_PIE);
		assertEquals(RED, canvasAt(T0 + MS).getRGB(58, 76));
		assertEquals(0, canvasAt(T0 + MS + DURATION_NANOS).getRGB(58, 76));
	}

	@Test
	public void crossfadeGhostIsDroppedWhenSomethingElseTakesTheSlot()
	{
		when(itemManager.getImage(anyInt(), anyInt(), anyBoolean())).thenReturn(solid(RED));
		when(slot.isHidden()).thenReturn(false);
		when(slot.getItemId()).thenReturn(HALF_PIE);
		overlay.addConsumed(SLOT, SHARK, HALF_PIE, T0);
		assertEquals(RED, canvasAt(T0).getRGB(58, 76));

		when(slot.getItemId()).thenReturn(379);

		assertEquals(0, canvasAt(T0 + MS).getRGB(58, 76));
		assertEquals(0, canvasAt(T0 + 2 * MS).getRGB(58, 76));
	}

	/** A small diamond with a transparent border, offset within the usual sprite size, as many food sprites are. */
	private static AsyncBufferedImage diamond()
	{
		final AsyncBufferedImage image = new AsyncBufferedImage(mock(ClientThread.class), 36, 32, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 32; y++)
		{
			for (int x = 0; x < 36; x++)
			{
				if (Math.abs(x - 12) + Math.abs(y - 18) <= 8)
				{
					image.setRGB(x, y, RED);
				}
			}
		}
		return image;
	}

	private static int opaquePixels(BufferedImage canvas)
	{
		int count = 0;
		for (int y = 0; y < canvas.getHeight(); y++)
		{
			for (int x = 0; x < canvas.getWidth(); x++)
			{
				count += canvas.getRGB(x, y) >>> 24 != 0 ? 1 : 0;
			}
		}
		return count;
	}

	@Test
	public void eachBiteTakesVisiblePixelsOutOfAnIrregularSmallSprite()
	{
		doReturn(Easing.LINEAR).when(config).easing();
		when(itemManager.getImage(anyInt(), anyInt(), anyBoolean())).thenReturn(diamond());
		overlay.addEaten(SLOT, SHARK, T0);
		final long duration = 2 * DURATION_NANOS;

		final int whole = opaquePixels(canvasAt(T0));
		final int one = opaquePixels(canvasAt(T0 + duration / 4 + MS));
		final int two = opaquePixels(canvasAt(T0 + duration / 2 + MS));
		final int three = opaquePixels(canvasAt(T0 + duration * 3 / 4 + MS));

		assertTrue("whole sprite is drawn", whole > 100);
		assertTrue("first bite " + one + " of " + whole, one < whole);
		assertTrue("second bite", two < one);
		assertTrue("third bite", three < two);
		assertTrue("most of it is left to fade", three > whole / 4);
	}

	@Test
	public void bitesNeverDrawOutsideTheSprite()
	{
		doReturn(Easing.LINEAR).when(config).easing();
		when(itemManager.getImage(anyInt(), anyInt(), anyBoolean())).thenReturn(diamond());
		overlay.addEaten(SLOT, SHARK, T0);

		final BufferedImage canvas = canvasAt(T0 + 3 * DURATION_NANOS / 2 - MS);

		for (int y = 0; y < canvas.getHeight(); y++)
		{
			for (int x = 0; x < canvas.getWidth(); x++)
			{
				if (canvas.getRGB(x, y) != 0)
				{
					// The diamond is centred on (12, 18) of the slot at (40, 60)
					assertTrue("(" + x + "," + y + ")", Math.abs(x - 40 - 12) + Math.abs(y - 60 - 18) <= 8);
				}
			}
		}
	}

	@Test
	public void biteWaitsForASpriteThatIsStillLoading()
	{
		doReturn(Easing.LINEAR).when(config).easing();
		final AsyncBufferedImage loading = new AsyncBufferedImage(mock(ClientThread.class), 36, 32, BufferedImage.TYPE_INT_ARGB);
		when(itemManager.getImage(anyInt(), anyInt(), anyBoolean())).thenReturn(loading);
		overlay.addEaten(SLOT, SHARK, T0);
		final long duration = 2 * DURATION_NANOS;
		assertEquals(0, opaquePixels(canvasAt(T0)));

		// Once it arrives, the bites are taken from what was drawn
		when(itemManager.getImage(anyInt(), anyInt(), anyBoolean())).thenReturn(diamond());
		final int whole = opaquePixels(canvasAt(T0 + MS));
		assertTrue(opaquePixels(canvasAt(T0 + duration / 2 + MS)) < whole);
	}

	@Test
	public void eatenGhostStaysWholeWhileBitingAndEndsInvisible()
	{
		doReturn(Easing.LINEAR).when(config).easing();
		when(itemManager.getImage(anyInt(), anyInt(), anyBoolean())).thenReturn(solid(RED));
		overlay.addEaten(SLOT, SHARK, T0);
		final long duration = 2 * DURATION_NANOS;

		canvasAt(T0);
		// Fully opaque until half way, as the bites are being taken
		assertEquals(0xFF, canvasAt(T0 + duration / 2 - MS).getRGB(40 + 18, 60 + 16) >>> 24);
		assertTrue((canvasAt(T0 + duration * 3 / 4).getRGB(40 + 18, 60 + 16) >>> 24) < 0xFF);
		canvasAt(T0 + duration);
		// The ghost has expired, so it draws nothing more
		assertEquals(0, canvasAt(T0 + duration + MS).getRGB(40 + 18, 60 + 16));
	}

	@Test
	public void ghostIsNotDrawnWhileTheInventoryTabIsHidden()
	{
		when(itemManager.getImage(anyInt(), anyInt(), anyBoolean())).thenReturn(solid(RED));
		overlay.add(SLOT, SHARK, T0);
		when(items.isHidden()).thenReturn(true);

		assertEquals(0, canvasAt(T0).getRGB(58, 76));

		// Showing the tab again later must not replay it
		when(items.isHidden()).thenReturn(false);
		assertEquals(0, canvasAt(T0 + MS).getRGB(58, 76));
	}
}
