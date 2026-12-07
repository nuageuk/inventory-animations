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

import java.util.concurrent.atomic.AtomicInteger;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class InventoryFadeInTest
{
	private static final long MS = 1_000_000L;
	private static final int SLOT = 3;

	private final Client client = mock(Client.class);
	private final Widget items = mock(Widget.class);
	private final InventoryFadeIn fadeIn = new InventoryFadeIn(client);

	private Widget slot;
	private AtomicInteger opacity;

	/** A slot widget whose opacity behaves like the real thing. */
	private Widget newSlot(int initialOpacity)
	{
		final AtomicInteger value = new AtomicInteger(initialOpacity);
		final Widget widget = mock(Widget.class);
		when(widget.getOpacity()).thenAnswer(invocation -> value.get());
		when(widget.setOpacity(anyInt())).thenAnswer(invocation ->
		{
			value.set(invocation.getArgument(0));
			return widget;
		});
		opacity = value;
		return widget;
	}

	private void showSlot(Widget widget)
	{
		slot = widget;
		when(items.getChild(SLOT)).thenReturn(widget);
	}

	@Before
	public void setUp()
	{
		when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(items);
		showSlot(newSlot(0));
	}

	@Test
	public void fadesFromPartlyVisibleBackToOriginalOpacity()
	{
		fadeIn.start(SLOT, 0);

		fadeIn.update(0);
		final int first = opacity.get();
		assertTrue("starts partly visible, not invisible", first > 0 && first < 255);

		fadeIn.update(125 * MS);
		final int middle = opacity.get();
		assertTrue("moves towards opaque", middle > 0 && middle < first);

		fadeIn.update(250 * MS);
		assertEquals(0, opacity.get());
	}

	@Test
	public void finishedFadeIsNotTouchedAgain()
	{
		fadeIn.start(SLOT, 0);
		fadeIn.update(0);
		fadeIn.update(300 * MS);
		opacity.set(77);

		fadeIn.update(400 * MS);

		assertEquals(77, opacity.get());
	}

	@Test
	public void returnsToNonZeroOriginalOpacity()
	{
		showSlot(newSlot(100));
		fadeIn.start(SLOT, 0);

		fadeIn.update(0);
		fadeIn.update(300 * MS);

		assertEquals(100, opacity.get());
	}

	@Test
	public void leavesSlotsThatAreAlreadyMoreTransparentThanTheFadeStart()
	{
		showSlot(newSlot(255));
		fadeIn.start(SLOT, 0);

		fadeIn.update(0);
		fadeIn.update(100 * MS);

		verify(slot, never()).setOpacity(anyInt());
	}

	@Test
	public void cancelRestoresOriginalOpacity()
	{
		fadeIn.start(SLOT, 0);
		fadeIn.update(0);

		fadeIn.cancel(SLOT);

		assertEquals(0, opacity.get());
	}

	@Test
	public void cancelDoesNotOverwriteAnotherPluginsChange()
	{
		fadeIn.start(SLOT, 0);
		fadeIn.update(0);
		opacity.set(255);

		fadeIn.cancel(SLOT);

		assertEquals(255, opacity.get());
	}

	@Test
	public void restoreAllRestoresEveryActiveFade()
	{
		fadeIn.start(SLOT, 0);
		fadeIn.update(0);

		fadeIn.restoreAll();
		assertEquals(0, opacity.get());

		opacity.set(77);
		fadeIn.update(10 * MS);
		assertEquals("no fade should remain active", 77, opacity.get());
	}

	@Test
	public void restartingAFadeKeepsTheOriginalOpacity()
	{
		fadeIn.start(SLOT, 0);
		fadeIn.update(0);

		fadeIn.start(SLOT, 100 * MS);
		assertEquals(0, opacity.get());

		fadeIn.update(100 * MS);
		fadeIn.update(400 * MS);
		assertEquals(0, opacity.get());
	}

	@Test
	public void redrawThatResetsOpacityIsReappliedAndRestored()
	{
		fadeIn.start(SLOT, 0);
		fadeIn.update(0);
		opacity.set(0);

		fadeIn.update(10 * MS);
		assertTrue("fade resumes after the redraw", opacity.get() > 0);

		fadeIn.update(300 * MS);
		assertEquals(0, opacity.get());
	}

	@Test
	public void hiddenInventoryRestoresAndDiscardsFades()
	{
		fadeIn.start(SLOT, 0);
		fadeIn.update(0);
		when(items.isHidden()).thenReturn(true);

		fadeIn.update(10 * MS);
		assertEquals(0, opacity.get());

		when(items.isHidden()).thenReturn(false);
		opacity.set(77);
		fadeIn.update(20 * MS);
		assertEquals("fade must not resume when the inventory is shown again", 77, opacity.get());
	}

	@Test
	public void rebuiltWidgetIsFadedWithoutTouchingTheOldOne()
	{
		fadeIn.start(SLOT, 0);
		fadeIn.update(0);
		final Widget old = slot;
		final AtomicInteger oldOpacity = opacity;

		showSlot(newSlot(0));
		fadeIn.update(10 * MS);

		assertTrue(opacity.get() > 0);
		assertEquals(170, oldOpacity.get());
		verify(old, never()).setOpacity(0);
	}

	@Test
	public void missingInventoryWidgetDiscardsFades()
	{
		fadeIn.start(SLOT, 0);
		fadeIn.update(0);
		when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(null);

		fadeIn.update(10 * MS);
		fadeIn.restoreAll();

		verify(slot, never()).setOpacity(0);
	}
}
