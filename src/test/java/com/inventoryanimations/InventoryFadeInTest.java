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
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import org.junit.Before;
import org.mockito.ArgumentCaptor;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.floatThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class InventoryFadeInTest
{
	private static final long MS = 1_000_000L;
	/** The defaults of the fade-in settings, which the tests below rely on unless they override them. */
	private static final long DURATION_NANOS = 150 * MS;
	private static final int START_OPACITY = 255;
	private static final int SLOT = 3;
	private static final int ITEM = 385;
	private static final int OTHER_ITEM = 379;
	private static final int EMPTY_SLOT_PLACEHOLDER = 6512;

	private final Client client = mock(Client.class);
	private final Widget items = mock(Widget.class);
	private final Widget bankside = mock(Widget.class);
	private final InventoryAnimationsConfig config = mock(InventoryAnimationsConfig.class, CALLS_REAL_METHODS);
	private final InventoryScaleInOverlay scaleIn = mock(InventoryScaleInOverlay.class);
	/** Its overlay has no sprite to draw, so this only fades. */
	private final InventoryFadeIn fadeIn = new InventoryFadeIn(client, config, scaleIn);
	private long clockNanos;
	private final InventoryFadeIn scalingFadeIn = new InventoryFadeIn(client, config, scaleIn, () -> clockNanos);
	private final BufferedImage sprite = new BufferedImage(36, 32, BufferedImage.TYPE_INT_ARGB);

	private final Map<Widget, AtomicInteger> opacities = new HashMap<>();
	private Widget slot;
	private AtomicInteger opacity;

	/** A slot widget whose opacity behaves like the real thing. */
	private Widget newSlot(int index, int itemId, int initialOpacity)
	{
		final AtomicInteger value = new AtomicInteger(initialOpacity);
		final Widget widget = mock(Widget.class);
		when(widget.getParentId()).thenReturn(InterfaceID.Inventory.ITEMS);
		when(widget.getIndex()).thenReturn(index);
		when(widget.getItemId()).thenReturn(itemId);
		when(widget.getOpacity()).thenAnswer(invocation -> value.get());
		when(widget.setOpacity(anyInt())).thenAnswer(invocation ->
		{
			value.set(invocation.getArgument(0));
			return widget;
		});
		opacities.put(widget, value);
		return widget;
	}

	private void showSlot(Widget widget)
	{
		slot = widget;
		opacity = opacities.get(widget);
		when(items.getChild(widget.getIndex())).thenReturn(widget);
	}

	/** Registers the fade and draws the slot as the client does after the inventory event. */
	private void appearAndDraw(long now)
	{
		fadeIn.expect(SLOT, ITEM, now);
		fadeIn.onSlotDrawn(slot, now);
	}

	@Before
	public void setUp()
	{
		PluginHarness.pinDurations(config);
		doReturn(Easing.LINEAR).when(config).easing();
		doReturn(Easing.LINEAR).when(config).drinkingEasing();
		when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(items);
		showSlot(newSlot(SLOT, ITEM, 0));
	}

	@Test
	public void fadesFromStartOpacityBackToOriginalOpacity()
	{
		appearAndDraw(0);
		assertEquals(START_OPACITY, opacity.get());

		fadeIn.update(DURATION_NANOS / 2);
		final int middle = opacity.get();
		assertTrue("moves towards opaque", middle > 0 && middle < START_OPACITY);

		fadeIn.update(DURATION_NANOS);
		assertEquals(0, opacity.get());
	}

	@Test
	public void changingTheEasingMidFadeLeavesTheRunningFadeAlone()
	{
		appearAndDraw(0);

		doReturn(Easing.EASE_IN_CUBIC).when(config).easing();
		fadeIn.update(DURATION_NANOS / 2);

		assertEquals("still the linear curve it began with", START_OPACITY / 2, opacity.get(), 1);
	}

	@Test
	public void appliesConfiguredEasingToOpacity()
	{
		doReturn(Easing.EASE_IN_CUBIC).when(config).easing();
		appearAndDraw(0);

		fadeIn.update(DURATION_NANOS / 2);

		// Linear would give 85; cubic ease-in is only 1/8 of the way there
		assertEquals(START_OPACITY - START_OPACITY / 8, opacity.get());
	}

	private void appearAndDrawScaled(long now)
	{
		when(scaleIn.sprite(slot)).thenReturn(sprite);
		scalingFadeIn.expect(SLOT, ITEM, now);
		scalingFadeIn.onSlotDrawn(slot, now);
	}

	private void verifyShown(float scale, float alpha)
	{
		verifyShown(1, scale, alpha);
	}

	private void verifyShown(int times, float scale, float alpha)
	{
		verify(scaleIn, times(times)).show(eq(SLOT), eq(slot), eq(sprite), floatThat(value -> Math.abs(value - scale) < 0.001f),
			floatThat(value -> Math.abs(value - alpha) < 0.001f), anyLong());
	}

	@Test
	public void scalesFromStartScaleWhileTheNativeSpriteIsHeldInvisible()
	{
		doReturn(false).when(config).fadeIn();

		appearAndDrawScaled(0);
		assertEquals(255, opacity.get());
		verifyShown(0.65f, 1f);

		scalingFadeIn.update(DURATION_NANOS / 2);

		assertEquals(255, opacity.get());
		verifyShown(0.825f, 1f);
	}

	@Test
	public void combinesScaleWithFadeWhenBothAreEnabled()
	{
		appearAndDrawScaled(0);
		verifyShown(0.65f, 0f);

		scalingFadeIn.update(DURATION_NANOS / 2);

		assertEquals(255, opacity.get());
		verifyShown(0.825f, 0.5f);
	}

	@Test
	public void lastsAsLongAsTheLongestEffect()
	{
		doReturn(100).when(config).fadeInDuration();
		doReturn(200).when(config).scaleInDuration();
		appearAndDrawScaled(0);

		scalingFadeIn.update(150 * MS);

		assertEquals(255, opacity.get());
		verifyShown(0.65f + 0.35f * 0.75f, 1f);

		scalingFadeIn.update(200 * MS);

		assertEquals(0, opacity.get());
		verify(scaleIn).remove(SLOT);
	}

	@Test
	public void disabledScaleLeavesOnlyTheOpacityFade()
	{
		doReturn(false).when(config).scaleIn();
		when(scaleIn.sprite(slot)).thenReturn(sprite);

		scalingFadeIn.expect(SLOT, ITEM, 0);
		scalingFadeIn.onSlotDrawn(slot, 0);
		scalingFadeIn.update(DURATION_NANOS / 2);

		assertEquals(START_OPACITY - START_OPACITY / 2, opacity.get());
		verify(scaleIn, never()).sprite(slot);
		verify(scaleIn, never()).show(eq(SLOT), eq(slot), eq(sprite), anyFloat(), anyFloat(), anyLong());
	}

	@Test
	public void usesConfiguredStartingScaleAndDuration()
	{
		doReturn(false).when(config).fadeIn();
		doReturn(300).when(config).scaleInDuration();
		doReturn(20).when(config).scaleInStart();

		appearAndDrawScaled(0);
		verifyShown(0.2f, 1f);

		scalingFadeIn.update(150 * MS);
		verifyShown(0.6f, 1f);
	}

	@Test
	public void spriteNotReadyAndFadeDisabledDoesNotAnimate()
	{
		doReturn(false).when(config).fadeIn();
		when(scaleIn.sprite(slot)).thenReturn(null);

		scalingFadeIn.expect(SLOT, ITEM, 0);
		scalingFadeIn.onSlotDrawn(slot, 0);

		verify(slot, never()).setOpacity(anyInt());
		verify(scaleIn, never()).show(eq(SLOT), eq(slot), eq(sprite), anyFloat(), anyFloat(), anyLong());
	}

	@Test
	public void changingScaleSettingsDoesNotAffectAnAnimationInProgress()
	{
		doReturn(false).when(config).fadeIn();
		appearAndDrawScaled(0);

		doReturn(false).when(config).scaleIn();
		doReturn(600).when(config).scaleInDuration();
		doReturn(100).when(config).scaleInStart();
		scalingFadeIn.update(DURATION_NANOS / 2);

		verifyShown(0.825f, 1f);
	}

	@Test
	public void finishedScaleRestoresTheNativeSpriteAndStopsDrawing()
	{
		appearAndDrawScaled(0);

		scalingFadeIn.update(DURATION_NANOS);

		assertEquals(0, opacity.get());
		verify(scaleIn).remove(SLOT);
	}

	@Test
	public void cancelledScaleRestoresTheNativeSpriteAndStopsDrawing()
	{
		appearAndDrawScaled(0);

		scalingFadeIn.cancel(SLOT);

		assertEquals(0, opacity.get());
		verify(scaleIn).remove(SLOT);
	}

	@Test
	public void restoreAllRestoresScaledSlots()
	{
		appearAndDrawScaled(0);

		scalingFadeIn.restoreAll();

		assertEquals(0, opacity.get());
		verify(scaleIn).remove(SLOT);
	}

	@Test
	public void draggedSlotIsRestoredInsteadOfHidden()
	{
		appearAndDrawScaled(0);
		when(client.isDraggingWidget()).thenReturn(true);
		when(client.getDraggedWidget()).thenReturn(slot);

		scalingFadeIn.update(DURATION_NANOS / 2);

		assertEquals(0, opacity.get());
		verify(scaleIn).remove(SLOT);
	}

	@Test
	public void tornDownWidgetsStopDrawing()
	{
		appearAndDrawScaled(0);
		when(items.getChild(SLOT)).thenReturn(null);

		scalingFadeIn.update(DURATION_NANOS / 2);

		verify(scaleIn).remove(SLOT);
	}

	@Test
	public void fadesInsteadWhenTheSpriteIsNotReady()
	{
		when(scaleIn.sprite(slot)).thenReturn(null);
		scalingFadeIn.expect(SLOT, ITEM, 0);
		scalingFadeIn.onSlotDrawn(slot, 0);

		scalingFadeIn.update(DURATION_NANOS / 2);

		assertEquals(START_OPACITY - START_OPACITY / 2, opacity.get());
		verify(scaleIn, never()).show(eq(SLOT), eq(slot), eq(sprite), anyFloat(), anyFloat(), anyLong());
	}

	@Test
	public void slotHiddenByAnotherPluginIsNotScaled()
	{
		opacity.set(255);

		appearAndDrawScaled(0);

		assertEquals(255, opacity.get());
		verify(scaleIn, never()).show(eq(SLOT), eq(slot), eq(sprite), anyFloat(), anyFloat(), anyLong());
	}

	/** Registers a pulse and draws the slot as the client does once it shows the new quantity. */
	private void pulseAndDraw(boolean increase, int quantity, long now)
	{
		when(slot.getItemQuantity()).thenReturn(quantity);
		when(scaleIn.sprite(slot)).thenReturn(sprite);
		scalingFadeIn.pulse(SLOT, new Item(ITEM, quantity), increase, now);
		scalingFadeIn.onSlotDrawn(slot, now);
	}

	@Test
	public void growingStackPulsesOutToPeakScaleAndBackToFullSize()
	{
		pulseAndDraw(true, 100, 0);
		assertEquals(255, opacity.get());
		verifyShown(1f, 1f);

		scalingFadeIn.update(DURATION_NANOS / 4);
		scalingFadeIn.update(DURATION_NANOS / 2);
		scalingFadeIn.update(DURATION_NANOS * 3 / 4);

		verifyShown(2, 1.075f, 1f);
		verifyShown(1.15f, 1f);

		scalingFadeIn.update(DURATION_NANOS);
		assertEquals(0, opacity.get());
		verify(scaleIn).remove(SLOT);
	}

	@Test
	public void shrinkingStackPulsesInToLowestScaleAndBackToFullSize()
	{
		pulseAndDraw(false, 40, 0);

		scalingFadeIn.update(DURATION_NANOS / 2);
		verifyShown(0.85f, 1f);

		scalingFadeIn.update(DURATION_NANOS);
		assertEquals(0, opacity.get());
		verify(scaleIn).remove(SLOT);
	}

	@Test
	public void simultaneousPulsesOnSeveralSlotsEachAnimateWhateverTheRedrawOrder()
	{
		final Widget first = slot;
		final Widget second = newSlot(5, OTHER_ITEM, 0);
		when(items.getChild(5)).thenReturn(second);
		when(first.getItemQuantity()).thenReturn(100);
		when(second.getItemQuantity()).thenReturn(40);
		when(scaleIn.sprite(first)).thenReturn(sprite);
		when(scaleIn.sprite(second)).thenReturn(sprite);

		scalingFadeIn.pulse(SLOT, new Item(ITEM, 100), false, 0);
		scalingFadeIn.pulse(5, new Item(OTHER_ITEM, 40), false, 0);
		// The client does not redraw slots in order, and the later slot can be drawn first
		scalingFadeIn.onSlotDrawn(second, 0);
		scalingFadeIn.onSlotDrawn(first, 0);
		scalingFadeIn.update(DURATION_NANOS / 2);

		assertEquals(255, opacities.get(first).get());
		assertEquals(255, opacities.get(second).get());
		verify(scaleIn).show(eq(first.getIndex()), eq(first), eq(sprite), floatThat(value -> Math.abs(value - 0.85f) < 0.001f), eq(1f), anyLong());
		verify(scaleIn).show(eq(second.getIndex()), eq(second), eq(sprite), floatThat(value -> Math.abs(value - 0.85f) < 0.001f), eq(1f), anyLong());

		scalingFadeIn.update(DURATION_NANOS);

		assertEquals(0, opacities.get(first).get());
		assertEquals(0, opacities.get(second).get());
		verify(scaleIn).remove(SLOT);
		verify(scaleIn).remove(5);
	}

	@Test
	public void pulseStaysPendingUntilTheSlotShowsTheNewQuantity()
	{
		when(slot.getItemQuantity()).thenReturn(50);
		when(scaleIn.sprite(slot)).thenReturn(sprite);
		scalingFadeIn.pulse(SLOT, new Item(ITEM, 100), true, 0);

		scalingFadeIn.onSlotDrawn(slot, 0);
		scalingFadeIn.update(DURATION_NANOS / 2);

		assertEquals(0, opacity.get());
		verify(scaleIn, never()).sprite(slot);

		when(slot.getItemQuantity()).thenReturn(100);
		scalingFadeIn.onSlotDrawn(slot, DURATION_NANOS);

		assertEquals(255, opacity.get());
		verify(scaleIn).sprite(slot);
	}

	@Test
	public void pulseUsesConfiguredDurationAndPeakScale()
	{
		doReturn(300).when(config).pulseUpDuration();
		doReturn(120).when(config).pulseUpScale();
		pulseAndDraw(true, 100, 0);

		scalingFadeIn.update(150 * MS);
		verifyShown(1.2f, 1f);

		scalingFadeIn.update(300 * MS);
		assertEquals(0, opacity.get());
	}

	@Test
	public void pulseAppliesTheConfiguredEasing()
	{
		doReturn(Easing.EASE_IN_CUBIC).when(config).easing();
		pulseAndDraw(true, 100, 0);

		// A quarter of the way through is halfway to the peak, which cubic ease-in has only reached 1/8 of
		scalingFadeIn.update(DURATION_NANOS / 4);

		verifyShown(1.01875f, 1f);
	}

	@Test
	public void disabledPulsesDoNotAnimate()
	{
		doReturn(false).when(config).pulseUp();
		doReturn(false).when(config).pulseDown();

		pulseAndDraw(true, 100, 0);
		pulseAndDraw(false, 40, 0);

		assertEquals(0, opacity.get());
		verify(scaleIn, never()).sprite(slot);
	}

	@Test
	public void eachPulseDirectionCanBeDisabledIndependently()
	{
		doReturn(false).when(config).pulseUp();

		pulseAndDraw(false, 40, 0);

		assertEquals(255, opacity.get());
	}

	@Test
	public void pulseDoesNotHideTheSlotWhenTheSpriteIsNotReady()
	{
		when(slot.getItemQuantity()).thenReturn(100);
		when(scaleIn.sprite(slot)).thenReturn(null);

		scalingFadeIn.pulse(SLOT, new Item(ITEM, 100), true, 0);
		scalingFadeIn.onSlotDrawn(slot, 0);
		scalingFadeIn.update(DURATION_NANOS / 2);

		verify(slot, never()).setOpacity(anyInt());
		verify(scaleIn, never()).show(eq(SLOT), eq(slot), eq(sprite), anyFloat(), anyFloat(), anyLong());
	}

	@Test
	public void laterPulseReplacesTheOneInProgress()
	{
		pulseAndDraw(true, 100, 0);
		scalingFadeIn.update(DURATION_NANOS / 4);

		when(slot.getItemQuantity()).thenReturn(90);
		scalingFadeIn.pulse(SLOT, new Item(ITEM, 90), false, DURATION_NANOS / 4);

		assertEquals(0, opacity.get());
		verify(scaleIn).remove(SLOT);

		scalingFadeIn.onSlotDrawn(slot, DURATION_NANOS / 4);
		assertEquals(255, opacity.get());
		verify(scaleIn, times(2)).sprite(slot);

		scalingFadeIn.update(DURATION_NANOS / 4 + DURATION_NANOS / 2);
		verifyShown(0.85f, 1f);
	}

	@Test
	public void changingPulseSettingsDoesNotAffectAPulseInProgress()
	{
		pulseAndDraw(true, 100, 0);

		doReturn(false).when(config).pulseUp();
		doReturn(600).when(config).pulseUpDuration();
		doReturn(100).when(config).pulseUpScale();
		scalingFadeIn.update(DURATION_NANOS / 2);

		verifyShown(1.15f, 1f);
	}

	@Test
	public void draggedPulsingSlotIsRestoredInsteadOfHidden()
	{
		pulseAndDraw(true, 100, 0);
		when(client.isDraggingWidget()).thenReturn(true);
		when(client.getDraggedWidget()).thenReturn(slot);

		scalingFadeIn.update(DURATION_NANOS / 2);

		assertEquals(0, opacity.get());
		verify(scaleIn).remove(SLOT);
	}

	/** Opens the bank, which hides the inventory's slots and shows the ones beside the bank in their place. */
	private Widget openBank(int shownItemId)
	{
		final Widget widget = newSlot(SLOT, shownItemId, 0);
		when(widget.getParentId()).thenReturn(InterfaceID.Bankside.ITEMS);
		when(bankside.getChild(SLOT)).thenReturn(widget);
		when(client.getWidget(InterfaceID.Bankside.ITEMS)).thenReturn(bankside);
		when(bankside.isHidden()).thenReturn(false);
		when(items.isHidden()).thenReturn(true);
		return widget;
	}

	private void closeBank()
	{
		when(bankside.isHidden()).thenReturn(true);
		when(items.isHidden()).thenReturn(false);
	}

	@Test
	public void banksideFadeBeginsOnceTheSlotShowsItsItem()
	{
		final Widget side = openBank(OTHER_ITEM);
		fadeIn.expect(SLOT, ITEM, 0);

		fadeIn.update(MS);
		verify(side, never()).setOpacity(anyInt());

		// The inventory script does not announce redraws beside the bank, so the update must notice this
		when(side.getItemId()).thenReturn(ITEM);
		fadeIn.update(2 * MS);
		assertEquals(START_OPACITY, opacities.get(side).get());

		fadeIn.update(2 * MS + DURATION_NANOS);
		assertEquals(0, opacities.get(side).get());
	}

	@Test
	public void banksidePulseBeginsOnceTheSlotShowsTheNewQuantity()
	{
		final Widget side = openBank(ITEM);
		when(side.getItemQuantity()).thenReturn(50);
		when(scaleIn.sprite(side)).thenReturn(sprite);
		scalingFadeIn.pulse(SLOT, new Item(ITEM, 100), true, 0);

		scalingFadeIn.update(MS);
		verify(scaleIn, never()).sprite(side);

		when(side.getItemQuantity()).thenReturn(100);
		scalingFadeIn.update(2 * MS);

		assertEquals(255, opacities.get(side).get());
		verify(scaleIn).sprite(side);
		verify(scaleIn).show(eq(side.getIndex()), eq(side), eq(sprite), floatThat(value -> Math.abs(value - 1f) < 0.001f), eq(1f), anyLong());

		scalingFadeIn.update(2 * MS + DURATION_NANOS);
		assertEquals(0, opacities.get(side).get());
		verify(scaleIn).remove(SLOT);
	}

	/** A slot beside the bank, which is drawn showing the empty slot item until the client redraws it. */
	private Widget banksideSlot(int index, int shownItemId)
	{
		final Widget widget = newSlot(index, shownItemId, 255);
		when(widget.getParentId()).thenReturn(InterfaceID.Bankside.ITEMS);
		when(bankside.getChild(index)).thenReturn(widget);
		return widget;
	}

	/** A slot of the inventory hidden behind the bank, which the client still redraws. */
	private Widget hiddenMainSlot(int index, int itemId)
	{
		final Widget widget = newSlot(index, itemId, 0);
		when(widget.isHidden()).thenReturn(true);
		when(items.getChild(index)).thenReturn(widget);
		return widget;
	}

	private void bankOpen()
	{
		when(client.getWidget(InterfaceID.Bankside.ITEMS)).thenReturn(bankside);
		when(items.isHidden()).thenReturn(true);
	}

	/** The bank redraws the slot some frames after the inventory event, and the update then binds the fade to it. */
	private void redrawBanksideSlot(Widget side, int itemId)
	{
		when(side.getItemId()).thenReturn(itemId);
		opacities.get(side).set(0);
	}

	@Test
	public void hiddenInventoryRedrawWhileBankingDoesNotConsumeThePendingFade()
	{
		bankOpen();
		final Widget side = banksideSlot(SLOT, EMPTY_SLOT_PLACEHOLDER);
		final Widget main = hiddenMainSlot(SLOT, ITEM);
		fadeIn.expect(SLOT, ITEM, 0);

		fadeIn.onSlotDrawn(main, MS);
		fadeIn.update(2 * MS);
		verify(main, never()).setOpacity(anyInt());

		redrawBanksideSlot(side, ITEM);
		fadeIn.update(3 * MS);
		assertEquals(START_OPACITY, opacities.get(side).get());

		fadeIn.update(3 * MS + DURATION_NANOS);
		assertEquals(0, opacities.get(side).get());
	}

	@Test
	public void inventoryRedrawWhileBothInterfacesAreVisibleDoesNotTakeThePendingFade()
	{
		bankOpen();
		when(items.isHidden()).thenReturn(false);
		final Widget side = banksideSlot(SLOT, EMPTY_SLOT_PLACEHOLDER);
		fadeIn.expect(SLOT, ITEM, 0);

		// The slot is visible and shows the item, but the bank's copy is the one the player sees
		fadeIn.onSlotDrawn(slot, MS);
		verify(slot, never()).setOpacity(anyInt());

		redrawBanksideSlot(side, ITEM);
		fadeIn.update(2 * MS);
		assertEquals(START_OPACITY, opacities.get(side).get());
	}

	/** Makes fetching the widget's sprite take the given time, as when it has to be rendered afresh. */
	private void spriteTakes(Widget widget, long nanos)
	{
		when(scaleIn.sprite(widget)).thenAnswer(invocation ->
		{
			clockNanos += nanos;
			return sprite;
		});
	}

	private void verifyShownOnce(Widget widget, float scale)
	{
		verify(scaleIn).show(eq(widget.getIndex()), eq(widget), eq(sprite), floatThat(value -> Math.abs(value - scale) < 0.001f), eq(1f), anyLong());
	}

	@Test
	public void banksideAnimationStartsOnceItsSpriteHasBeenFetched()
	{
		doReturn(false).when(config).fadeIn();
		bankOpen();
		final Widget side = banksideSlot(SLOT, EMPTY_SLOT_PLACEHOLDER);
		spriteTakes(side, 40 * MS);
		scalingFadeIn.expect(SLOT, ITEM, 0);
		redrawBanksideSlot(side, ITEM);

		clockNanos = 2 * MS;
		scalingFadeIn.update(2 * MS);
		scalingFadeIn.update(42 * MS + DURATION_NANOS / 2);

		// Half way through from the moment the sprite was ready, not from when the update began
		verifyShownOnce(side, 0.825f);

		scalingFadeIn.update(42 * MS + DURATION_NANOS);
		assertEquals(0, opacities.get(side).get());
	}

	@Test
	public void withdrawalsBoundTogetherStartTogetherWhateverTheirSpritesCost()
	{
		doReturn(false).when(config).fadeIn();
		bankOpen();
		final Widget first = banksideSlot(2, EMPTY_SLOT_PLACEHOLDER);
		final Widget second = banksideSlot(3, EMPTY_SLOT_PLACEHOLDER);
		spriteTakes(first, 20 * MS);
		spriteTakes(second, 20 * MS);
		scalingFadeIn.expect(2, ITEM, 0);
		scalingFadeIn.expect(3, ITEM, 0);
		redrawBanksideSlot(first, ITEM);
		redrawBanksideSlot(second, ITEM);

		clockNanos = 2 * MS;
		scalingFadeIn.update(2 * MS);
		scalingFadeIn.update(42 * MS + DURATION_NANOS / 2);

		// Neither is further on than the other, and neither has spent the time taken to fetch the sprites
		verifyShownOnce(first, 0.825f);
		verifyShownOnce(second, 0.825f);

		scalingFadeIn.update(42 * MS + DURATION_NANOS);
		assertEquals(0, opacities.get(first).get());
		assertEquals(0, opacities.get(second).get());
	}

	@Test
	public void inventoryAnimationStartsOnceItsSpriteHasBeenFetched()
	{
		doReturn(false).when(config).fadeIn();
		spriteTakes(slot, 30 * MS);
		scalingFadeIn.expect(SLOT, ITEM, 0);

		scalingFadeIn.onSlotDrawn(slot, 0);
		scalingFadeIn.update(30 * MS + DURATION_NANOS / 2);

		verifyShown(0.825f, 1f);
	}

	/** Registers a withdrawal into a slot beside the bank, which still shows the empty slot item. */
	private Widget banksideWithdrawal(int index)
	{
		final Widget side = banksideSlot(index, EMPTY_SLOT_PLACEHOLDER);
		when(scaleIn.sprite(side)).thenReturn(sprite);
		scalingFadeIn.expect(index, ITEM, 0);
		return side;
	}

	@Test
	public void banksideRedrawsDuringTheAnimationReapplyTheFadeWithoutRestartingIt()
	{
		doReturn(false).when(config).fadeIn();
		bankOpen();
		final Widget side = banksideWithdrawal(SLOT);
		redrawBanksideSlot(side, ITEM);
		scalingFadeIn.update(2 * MS);
		scalingFadeIn.update(2 * MS + DURATION_NANOS / 2);

		// A later rebuild resets the opacity, and the same slot is drawn again
		redrawBanksideSlot(side, ITEM);
		assertEquals(0, opacities.get(side).get());
		scalingFadeIn.update(2 * MS + DURATION_NANOS / 2 + MS);

		assertEquals(255, opacities.get(side).get());
		verify(scaleIn).sprite(side);
		scalingFadeIn.update(2 * MS + DURATION_NANOS);
		assertEquals(0, opacities.get(side).get());
		verify(scaleIn).remove(SLOT);
	}

	@Test
	public void banksideSlotsRedrawnInTheSameFrameStartTogether()
	{
		doReturn(false).when(config).fadeIn();
		bankOpen();
		final Widget first = banksideWithdrawal(2);
		final Widget second = banksideWithdrawal(3);
		redrawBanksideSlot(first, ITEM);
		redrawBanksideSlot(second, ITEM);

		scalingFadeIn.update(40 * MS);
		scalingFadeIn.update(40 * MS + DURATION_NANOS / 2);

		verifyShownOnce(first, 0.825f);
		verifyShownOnce(second, 0.825f);
	}

	@Test
	public void banksidePulseIsNotBoundUntilTheNewQuantityIsDrawn()
	{
		bankOpen();
		final Widget side = banksideSlot(SLOT, ITEM);
		when(side.getItemQuantity()).thenReturn(50);
		when(scaleIn.sprite(side)).thenReturn(sprite);
		scalingFadeIn.pulse(SLOT, new Item(ITEM, 100), true, 0);

		scalingFadeIn.update(MS);
		verify(side, never()).setOpacity(anyInt());

		when(side.getItemQuantity()).thenReturn(100);
		scalingFadeIn.update(2 * MS);
		assertEquals(255, opacities.get(side).get());
	}

	@Test
	public void updateBindsBanksideSlotOnceItIsRedrawn()
	{
		doReturn(false).when(config).fadeIn();
		bankOpen();
		final Widget side = banksideWithdrawal(SLOT);
		redrawBanksideSlot(side, ITEM);

		scalingFadeIn.update(2 * MS);
		assertEquals(255, opacities.get(side).get());
		scalingFadeIn.update(2 * MS + DURATION_NANOS / 2);
		verifyShownOnce(side, 0.825f);

		scalingFadeIn.update(2 * MS + DURATION_NANOS);
		assertEquals(0, opacities.get(side).get());
	}

	@Test
	public void banksideSlotTornDownOnItsFirstFrameIsDiscarded()
	{
		bankOpen();
		final Widget side = banksideWithdrawal(SLOT);
		redrawBanksideSlot(side, ITEM);
		when(bankside.getChild(SLOT)).thenReturn(null);

		scalingFadeIn.update(MS);
		scalingFadeIn.update(2 * MS);

		verify(side, never()).setOpacity(anyInt());
		verify(scaleIn, never()).sprite(any());
	}

	@Test
	public void banksideSlotTornDownAfterItIsBoundIsDiscardedWithoutTouchingIt()
	{
		bankOpen();
		final Widget side = banksideWithdrawal(SLOT);
		redrawBanksideSlot(side, ITEM);
		scalingFadeIn.update(MS);
		when(bankside.getChild(SLOT)).thenReturn(null);

		scalingFadeIn.update(2 * MS);
		scalingFadeIn.update(3 * MS);

		verify(scaleIn).remove(SLOT);
		verify(side, times(1)).setOpacity(anyInt());
	}

	@Test
	public void banksideSpriteTheOverlayIsNotDrawingIsReturnedToTheNativeSprite()
	{
		doReturn(false).when(config).fadeIn();
		bankOpen();
		final Widget side = banksideWithdrawal(SLOT);
		redrawBanksideSlot(side, ITEM);
		scalingFadeIn.update(MS);
		scalingFadeIn.update(2 * MS);
		assertEquals(255, opacities.get(side).get());

		// The overlay's layer is not drawn by this interface layout, so the item must not stay invisible
		when(scaleIn.isStalled(eq(SLOT), anyLong())).thenReturn(true);
		scalingFadeIn.update(3 * MS);

		assertEquals(0, opacities.get(side).get());
		verify(scaleIn).remove(SLOT);
	}

	@Test
	public void overlayIsToldWhenEachFrameWasShown()
	{
		appearAndDrawScaled(0);

		scalingFadeIn.update(MS);
		scalingFadeIn.update(2 * MS);

		verify(scaleIn).show(eq(SLOT), eq(slot), eq(sprite), anyFloat(), anyFloat(), eq(MS));
		verify(scaleIn).show(eq(SLOT), eq(slot), eq(sprite), anyFloat(), anyFloat(), eq(2 * MS));
	}

	@Test
	public void hiddenSlotIsNotBegunEvenWithoutABank()
	{
		when(slot.isHidden()).thenReturn(true);
		fadeIn.expect(SLOT, ITEM, 0);

		fadeIn.onSlotDrawn(slot, MS);

		verify(slot, never()).setOpacity(anyInt());
	}

	@Test
	public void severalWithdrawalsInOneUpdateEachAnimateBesideTheBank()
	{
		bankOpen();
		final int[] slots = {2, 3, 4};
		final Widget[] sides = new Widget[slots.length];
		for (int i = 0; i < slots.length; i++)
		{
			sides[i] = banksideSlot(slots[i], EMPTY_SLOT_PLACEHOLDER);
			fadeIn.expect(slots[i], ITEM + i, 0);
		}

		// The hidden inventory is redrawn first and in the same frame, as observed
		for (int i = slots.length - 1; i >= 0; i--)
		{
			fadeIn.onSlotDrawn(hiddenMainSlot(slots[i], ITEM + i), MS);
		}
		for (int i = 0; i < slots.length; i++)
		{
			redrawBanksideSlot(sides[i], ITEM + i);
		}
		fadeIn.update(2 * MS);

		for (Widget side : sides)
		{
			assertEquals(START_OPACITY, opacities.get(side).get());
		}
	}

	@Test
	public void withdrawalsThatFillTheLastSlotsEachAnimateBesideTheBank()
	{
		bankOpen();
		final Widget[] sides = {banksideSlot(26, EMPTY_SLOT_PLACEHOLDER), banksideSlot(27, EMPTY_SLOT_PLACEHOLDER)};
		fadeIn.expect(26, ITEM, 0);
		fadeIn.expect(27, ITEM, 0);

		// Only the slots that received an item are registered, but the hidden inventory is redrawn whole
		for (int index = 0; index < 28; index++)
		{
			fadeIn.onSlotDrawn(hiddenMainSlot(index, ITEM), MS);
		}
		redrawBanksideSlot(sides[0], ITEM);
		redrawBanksideSlot(sides[1], ITEM);
		fadeIn.update(2 * MS);

		assertEquals(START_OPACITY, opacities.get(sides[0]).get());
		assertEquals(START_OPACITY, opacities.get(sides[1]).get());
	}

	@Test
	public void equipmentSwapReplacingAnItemInASlotAnimatesBesideTheBank()
	{
		bankOpen();
		// The slot still holds the item that was worn into the bank's equipment, until it shows the replacement
		final Widget side = banksideSlot(SLOT, OTHER_ITEM);
		fadeIn.expect(SLOT, ITEM, 0);

		fadeIn.onSlotDrawn(hiddenMainSlot(SLOT, ITEM), MS);
		fadeIn.update(2 * MS);
		verify(side, never()).setOpacity(anyInt());

		redrawBanksideSlot(side, ITEM);
		fadeIn.update(3 * MS);
		assertEquals(START_OPACITY, opacities.get(side).get());
	}

	@Test
	public void inventoryFadeIsNotBoundByTheUpdateAlone()
	{
		fadeIn.expect(SLOT, ITEM, 0);

		fadeIn.update(MS);

		verify(slot, never()).setOpacity(anyInt());
	}

	@Test
	public void openingTheBankRestoresAnAnimationUnderWayInTheInventory()
	{
		appearAndDrawScaled(0);
		assertEquals(255, opacity.get());
		final Widget side = openBank(ITEM);

		scalingFadeIn.update(MS);

		assertEquals(0, opacity.get());
		verify(scaleIn).remove(SLOT);
		verify(side, never()).setOpacity(anyInt());
	}

	@Test
	public void closingTheBankRestoresAnAnimationUnderWayBesideIt()
	{
		final Widget side = openBank(ITEM);
		when(scaleIn.sprite(side)).thenReturn(sprite);
		scalingFadeIn.expect(SLOT, ITEM, 0);
		scalingFadeIn.update(MS);
		assertEquals(255, opacities.get(side).get());

		closeBank();
		scalingFadeIn.update(2 * MS);

		assertEquals(0, opacities.get(side).get());
		verify(scaleIn).remove(SLOT);
	}

	@Test
	public void disabledFadeInLeavesTheSlotUntouched()
	{
		doReturn(false).when(config).fadeIn();

		appearAndDraw(0);
		fadeIn.update(DURATION_NANOS / 2);

		verify(slot, never()).setOpacity(anyInt());
	}

	@Test
	public void usesConfiguredDurationAndStartingVisibility()
	{
		doReturn(100).when(config).fadeInDuration();
		doReturn(0).when(config).fadeInVisibility();

		appearAndDraw(0);
		assertEquals(255, opacity.get());

		fadeIn.update(50 * MS);
		assertEquals(128, opacity.get());

		fadeIn.update(100 * MS);
		assertEquals(0, opacity.get());
	}

	@Test
	public void changingSettingsDoesNotAffectAFadeInProgress()
	{
		appearAndDraw(0);

		doReturn(false).when(config).fadeIn();
		doReturn(600).when(config).fadeInDuration();
		doReturn(100).when(config).fadeInVisibility();
		fadeIn.update(DURATION_NANOS / 2);
		assertEquals(START_OPACITY - START_OPACITY / 2, opacity.get());

		fadeIn.update(DURATION_NANOS);
		assertEquals(0, opacity.get());
	}

	@Test
	public void finishedFadeIsNotTouchedAgain()
	{
		appearAndDraw(0);
		fadeIn.update(DURATION_NANOS + MS);
		opacity.set(77);

		fadeIn.update(DURATION_NANOS + 2 * MS);

		assertEquals(77, opacity.get());
	}

	@Test
	public void returnsToNonZeroOriginalOpacity()
	{
		showSlot(newSlot(SLOT, ITEM, 100));
		appearAndDraw(0);

		fadeIn.update(DURATION_NANOS + MS);

		assertEquals(100, opacity.get());
	}

	@Test
	public void leavesSlotsThatAreAlreadyMoreTransparentThanTheFadeStart()
	{
		showSlot(newSlot(SLOT, ITEM, 255));
		appearAndDraw(0);

		fadeIn.update(DURATION_NANOS / 2);

		verify(slot, never()).setOpacity(anyInt());
	}

	/** The observed sequence: the event fires while the slot widget still holds an empty, hidden slot. */
	@Test
	public void staleHiddenWidgetBeforeRedrawDoesNotCancelFade()
	{
		final Widget stale = newSlot(SLOT, EMPTY_SLOT_PLACEHOLDER, 255);
		when(stale.isHidden()).thenReturn(true);
		showSlot(stale);

		fadeIn.expect(SLOT, ITEM, 0);
		fadeIn.update(MS);
		verify(stale, never()).setOpacity(anyInt());

		// The client now redraws the slot with the new item
		final Widget redrawn = newSlot(SLOT, ITEM, 0);
		showSlot(redrawn);
		fadeIn.onSlotDrawn(redrawn, 2 * MS);

		assertEquals(START_OPACITY, opacity.get());
	}

	@Test
	public void unrelatedSlotRedrawsDoNotCancelOrStartPendingFade()
	{
		fadeIn.expect(SLOT, ITEM, 0);

		for (int index = 0; index < 28; index++)
		{
			if (index != SLOT)
			{
				final Widget other = newSlot(index, ITEM, 0);
				fadeIn.onSlotDrawn(other, MS);
				verify(other, never()).setOpacity(anyInt());
			}
		}

		fadeIn.onSlotDrawn(slot, 2 * MS);
		assertEquals(START_OPACITY, opacity.get());
	}

	@Test
	public void redrawWithADifferentItemIsIgnored()
	{
		fadeIn.expect(SLOT, ITEM, 0);
		final Widget stale = newSlot(SLOT, OTHER_ITEM, 0);

		fadeIn.onSlotDrawn(stale, MS);
		verify(stale, never()).setOpacity(anyInt());

		fadeIn.onSlotDrawn(slot, 2 * MS);
		assertEquals(START_OPACITY, opacity.get());
	}

	@Test
	public void redrawOfTheBanksOwnItemsIsIgnored()
	{
		fadeIn.expect(SLOT, ITEM, 0);
		final Widget bank = newSlot(SLOT, ITEM, 0);
		when(bank.getParentId()).thenReturn(InterfaceID.Bankmain.ITEMS);

		fadeIn.onSlotDrawn(bank, MS);

		verify(bank, never()).setOpacity(anyInt());
	}

	@Test
	public void differentItemSupersedesPendingFade()
	{
		fadeIn.expect(SLOT, OTHER_ITEM, 0);
		fadeIn.expect(SLOT, ITEM, MS);

		fadeIn.onSlotDrawn(newSlot(SLOT, OTHER_ITEM, 0), 2 * MS);
		fadeIn.onSlotDrawn(slot, 3 * MS);

		assertEquals(START_OPACITY, opacity.get());
	}

	@Test
	public void supersedingARunningFadeRestoresTheSlotFirst()
	{
		appearAndDraw(0);

		fadeIn.expect(SLOT, OTHER_ITEM, MS);

		assertEquals(0, opacity.get());
	}

	@Test
	public void pendingFadeExpiresIfTheSlotIsNeverRedrawn()
	{
		fadeIn.expect(SLOT, ITEM, 0);
		fadeIn.update(InventorySlots.REDRAW_TIMEOUT_NANOS + MS);

		fadeIn.onSlotDrawn(slot, InventorySlots.REDRAW_TIMEOUT_NANOS + 2 * MS);

		verify(slot, never()).setOpacity(anyInt());
	}

	@Test
	public void pendingFadeIsDiscardedWhileInventoryIsHidden()
	{
		fadeIn.expect(SLOT, ITEM, 0);
		when(items.isHidden()).thenReturn(true);
		fadeIn.update(MS);
		when(items.isHidden()).thenReturn(false);

		fadeIn.onSlotDrawn(slot, 2 * MS);

		verify(slot, never()).setOpacity(anyInt());
	}

	@Test
	public void cancelDiscardsPendingFade()
	{
		fadeIn.expect(SLOT, ITEM, 0);
		fadeIn.cancel(SLOT);

		fadeIn.onSlotDrawn(slot, MS);

		verify(slot, never()).setOpacity(anyInt());
	}

	@Test
	public void restoreAllDiscardsPendingFades()
	{
		fadeIn.expect(SLOT, ITEM, 0);
		fadeIn.restoreAll();

		fadeIn.onSlotDrawn(slot, MS);

		verify(slot, never()).setOpacity(anyInt());
	}

	@Test
	public void cancelRestoresOriginalOpacity()
	{
		appearAndDraw(0);

		fadeIn.cancel(SLOT);

		assertEquals(0, opacity.get());
	}

	@Test
	public void cancelDoesNotOverwriteAnotherPluginsChange()
	{
		appearAndDraw(0);
		opacity.set(90);

		fadeIn.cancel(SLOT);

		assertEquals(90, opacity.get());
	}

	@Test
	public void restoreAllRestoresEveryRunningFade()
	{
		appearAndDraw(0);

		fadeIn.restoreAll();
		assertEquals(0, opacity.get());

		opacity.set(77);
		fadeIn.update(MS);
		assertEquals("no fade should remain active", 77, opacity.get());
	}

	@Test
	public void redrawThatResetsOpacityIsReappliedAndRestored()
	{
		appearAndDraw(0);
		opacity.set(0);

		fadeIn.onSlotDrawn(slot, MS);
		assertTrue("fade resumes after the redraw", opacity.get() > 0);

		fadeIn.update(DURATION_NANOS + MS);
		assertEquals(0, opacity.get());
	}

	@Test
	public void hiddenInventoryRestoresAndDiscardsRunningFade()
	{
		appearAndDraw(0);
		when(items.isHidden()).thenReturn(true);

		fadeIn.update(MS);
		assertEquals(0, opacity.get());

		when(items.isHidden()).thenReturn(false);
		opacity.set(77);
		fadeIn.update(2 * MS);
		assertEquals("fade must not resume when the inventory is shown again", 77, opacity.get());
	}

	@Test
	public void rebuiltWidgetIsFadedWithoutTouchingTheOldOne()
	{
		appearAndDraw(0);
		final Widget old = slot;
		final AtomicInteger oldOpacity = opacity;

		showSlot(newSlot(SLOT, ITEM, 0));
		fadeIn.update(MS);

		assertTrue(opacity.get() > 0);
		assertEquals(START_OPACITY, oldOpacity.get());
		verify(old, never()).setOpacity(0);
	}

	@Test
	public void missingInventoryWidgetDiscardsFades()
	{
		appearAndDraw(0);
		when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(null);

		fadeIn.update(MS);
		fadeIn.restoreAll();

		verify(slot, never()).setOpacity(0);
	}

	private static final int WEAPON_KEY = InventorySlots.EQUIPMENT_KEY + 3;

	/** The icon of the weapon slot in the worn equipment tab, which is shown or hidden as a whole with its layer. */
	private Widget wornWeapon(int shownItemId, boolean layerHidden)
	{
		final Widget layer = mock(Widget.class);
		final Widget icon = newSlot(1, shownItemId, 0);
		when(icon.getParentId()).thenReturn(InterfaceID.Wornitems.SLOT3);
		when(layer.isHidden()).thenReturn(layerHidden);
		when(layer.getChild(1)).thenReturn(icon);
		when(client.getWidget(InterfaceID.Wornitems.SLOT3)).thenReturn(layer);
		return icon;
	}

	@Test
	public void equipmentFadeBeginsOnceTheSlotShowsItsItem()
	{
		final Widget icon = wornWeapon(OTHER_ITEM, false);
		fadeIn.expect(WEAPON_KEY, ITEM, 0);

		fadeIn.update(MS);
		verify(icon, never()).setOpacity(anyInt());

		when(icon.getItemId()).thenReturn(ITEM);
		fadeIn.update(2 * MS);
		assertEquals(START_OPACITY, opacities.get(icon).get());

		fadeIn.update(2 * MS + DURATION_NANOS);
		assertEquals(0, opacities.get(icon).get());
	}

	@Test
	public void equipmentFadeIsDroppedWhenItsInterfaceIsNotOnScreen()
	{
		final Widget icon = wornWeapon(ITEM, true);
		fadeIn.expect(WEAPON_KEY, ITEM, 0);

		fadeIn.update(MS);
		// Showing the tab later must not replay a fade whose moment has passed
		when(client.getWidget(InterfaceID.Wornitems.SLOT3).isHidden()).thenReturn(false);
		fadeIn.update(2 * MS);

		verify(icon, never()).setOpacity(anyInt());
	}

	@Test
	public void equipmentFadeIsRestoredWhenItsInterfaceCloses()
	{
		final Widget icon = wornWeapon(ITEM, false);
		fadeIn.expect(WEAPON_KEY, ITEM, 0);
		fadeIn.update(MS);
		assertEquals(START_OPACITY, opacities.get(icon).get());

		when(client.getWidget(InterfaceID.Wornitems.SLOT3).isHidden()).thenReturn(true);
		fadeIn.update(2 * MS);
		fadeIn.update(3 * MS);

		// Nothing is left holding the sprite invisible
		fadeIn.restoreAll();
		assertEquals(0, opacities.get(icon).get());
	}

	@Test
	public void equipmentAndInventorySlotsOfTheSameIndexFadeIndependently()
	{
		final Widget icon = wornWeapon(ITEM, false);
		appearAndDraw(0);
		fadeIn.expect(WEAPON_KEY, ITEM, 0);
		fadeIn.update(MS);

		assertTrue(opacities.get(icon).get() > 250);
		assertTrue(opacity.get() > 250);
	}

	@Test
	public void fadeBesideTheEquipmentStatsScreenBeginsOnceTheSlotShowsItsItem()
	{
		final Widget equipmentSide = mock(Widget.class);
		final Widget side = newSlot(SLOT, OTHER_ITEM, 0);
		when(side.getParentId()).thenReturn(InterfaceID.EquipmentSide.ITEMS);
		when(equipmentSide.getChild(SLOT)).thenReturn(side);
		when(client.getWidget(InterfaceID.EquipmentSide.ITEMS)).thenReturn(equipmentSide);
		when(items.isHidden()).thenReturn(true);
		fadeIn.expect(SLOT, ITEM, 0);

		fadeIn.update(MS);
		verify(side, never()).setOpacity(anyInt());

		// Redraws of these slots are not announced by the inventory script either
		when(side.getItemId()).thenReturn(ITEM);
		fadeIn.update(2 * MS);
		assertEquals(START_OPACITY, opacities.get(side).get());
	}

	private BufferedImage solid(int argb)
	{
		final BufferedImage image = new BufferedImage(36, 32, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 32; y++)
		{
			for (int x = 0; x < 36; x++)
			{
				image.setRGB(x, y, argb);
			}
		}
		return image;
	}

	private static final int RED = 0xFFFF0000;
	private static final int BLUE = 0xFF0000FF;

	/** Registers a transition from OTHER_ITEM, drawn blue, into ITEM, drawn red, and draws the slot as the client does. */
	private void transitionAndDraw(long now)
	{
		when(scaleIn.sprite(slot)).thenReturn(solid(RED));
		when(scaleIn.sprite(eq(OTHER_ITEM), anyInt())).thenReturn(solid(BLUE));
		scalingFadeIn.transition(SLOT, new Item(OTHER_ITEM, 1), new Item(ITEM, 1), InventoryFadeIn.Kind.DRINKING, now);
		scalingFadeIn.onSlotDrawn(slot, now);
	}

	/** The pixel in the middle of whatever the overlay was last told to draw for the slot, with the scale and opacity it was given. */
	private int[] lastShown()
	{
		final ArgumentCaptor<BufferedImage> image = ArgumentCaptor.forClass(BufferedImage.class);
		final ArgumentCaptor<Float> scale = ArgumentCaptor.forClass(Float.class);
		final ArgumentCaptor<Float> alpha = ArgumentCaptor.forClass(Float.class);
		verify(scaleIn, org.mockito.Mockito.atLeastOnce()).show(eq(SLOT), eq(slot), image.capture(), scale.capture(), alpha.capture(), anyLong());
		return new int[]{image.getValue().getRGB(18, 16), Math.round(scale.getValue() * 100), Math.round(alpha.getValue() * 100)};
	}

	@Test
	public void aTransitionBlendsTheTwoSpritesAtNormalSizeAndOpacity()
	{
		transitionAndDraw(0);
		assertEquals("the native replacement is held invisible", 255, opacity.get());
		assertEquals(BLUE, lastShown()[0]);
		assertEquals(100, lastShown()[1]);
		assertEquals(100, lastShown()[2]);

		scalingFadeIn.update(DURATION_NANOS / 2);
		assertEquals(0xFF800080, lastShown()[0]);
		assertEquals("normal size", 100, lastShown()[1]);
		assertEquals("fully opaque", 100, lastShown()[2]);
		assertEquals(255, opacity.get());

		scalingFadeIn.update(DURATION_NANOS);
		assertEquals("the native item is back", 0, opacity.get());
		verify(scaleIn).remove(SLOT);
	}

	@Test
	public void aTransitionNeedsNeitherTheFadeNorTheScaleToBeOn()
	{
		doReturn(false).when(config).fadeIn();
		doReturn(false).when(config).scaleIn();
		doReturn(false).when(config).fadeOut();
		doReturn(false).when(config).scaleOut();
		transitionAndDraw(0);

		assertEquals(255, opacity.get());
		assertEquals(BLUE, lastShown()[0]);
	}

	@Test
	public void drinkingTransitionsUseTheDrinkingEasingNotTheGlobalOne()
	{
		doReturn(Easing.EASE_IN_CUBIC).when(config).easing();
		doReturn(Easing.EASE_IN_CUBIC).when(config).drinkingEasing();
		transitionAndDraw(0);

		scalingFadeIn.update(DURATION_NANOS / 2);

		// An eighth of the way, where linear would be half way
		assertEquals("an eighth of the way to red", 32, lastShown()[0] >> 16 & 0xFF);

		doReturn(Easing.LINEAR).when(config).easing();
		scalingFadeIn.update(DURATION_NANOS * 3 / 4);
		assertEquals("a global change does not reach it", 108, lastShown()[0] >> 16 & 0xFF);
	}

	@Test
	public void theGlobalEasingDoesNotChangeATransition()
	{
		doReturn(Easing.EASE_IN_CUBIC).when(config).easing();
		doReturn(Easing.LINEAR).when(config).drinkingEasing();
		transitionAndDraw(0);

		scalingFadeIn.update(DURATION_NANOS / 2);

		assertEquals(0xFF800080, lastShown()[0]);
	}

	@Test
	public void eatingAndDrinkingEachUseTheirOwnEasingAndDuration()
	{
		doReturn(Easing.LINEAR).when(config).drinkingEasing();
		doReturn(Easing.EASE_IN_CUBIC).when(config).eatingEasing();
		doReturn(100).when(config).eatingDuration();
		doReturn(400).when(config).drinkingDuration();
		when(scaleIn.sprite(slot)).thenReturn(solid(RED));
		when(scaleIn.sprite(eq(OTHER_ITEM), anyInt())).thenReturn(solid(BLUE));

		scalingFadeIn.transition(SLOT, new Item(OTHER_ITEM, 1), new Item(ITEM, 1), InventoryFadeIn.Kind.EATING, 0);
		scalingFadeIn.onSlotDrawn(slot, 0);
		scalingFadeIn.update(50 * MS);
		assertEquals("half of the eating duration, eased in", 32, lastShown()[0] >> 16 & 0xFF);
		scalingFadeIn.update(100 * MS);
		assertEquals("eating is over after its own duration", 0, opacity.get());

		scalingFadeIn.transition(SLOT, new Item(OTHER_ITEM, 1), new Item(ITEM, 1), InventoryFadeIn.Kind.DRINKING, 200 * MS);
		scalingFadeIn.onSlotDrawn(slot, 200 * MS);
		scalingFadeIn.update(300 * MS);
		assertEquals("a quarter of the drinking duration, linear", 64, lastShown()[0] >> 16 & 0xFF, 1);
		assertEquals(255, opacity.get());
		scalingFadeIn.update(600 * MS);
		assertEquals(0, opacity.get());
	}

	@Test
	public void changingTheSettingsDuringATransitionDoesNotDisturbIt()
	{
		doReturn(Easing.LINEAR).when(config).drinkingEasing();
		doReturn(400).when(config).drinkingDuration();
		transitionAndDraw(0);

		doReturn(Easing.EASE_IN_CUBIC).when(config).drinkingEasing();
		doReturn(50).when(config).drinkingDuration();
		doReturn(false).when(config).animatePotions();
		scalingFadeIn.update(200 * MS);

		assertEquals(255, opacity.get());
		assertEquals("still linear, half way", 0xFF800080, lastShown()[0]);
		scalingFadeIn.update(400 * MS);
		assertEquals(0, opacity.get());
	}

	@Test
	public void aTransitionLastsAsLongAsTheDrinkingDuration()
	{
		doReturn(300).when(config).drinkingDuration();
		doReturn(50).when(config).fadeOutDuration();
		transitionAndDraw(0);

		scalingFadeIn.update(200 * MS);

		assertEquals(255, opacity.get());
		scalingFadeIn.update(300 * MS);
		assertEquals(0, opacity.get());
	}

	@Test
	public void aTransitionWithoutBothSpritesLeavesTheNativeItemAlone()
	{
		when(scaleIn.sprite(slot)).thenReturn(solid(RED));
		when(scaleIn.sprite(eq(OTHER_ITEM), anyInt())).thenReturn(null);
		scalingFadeIn.transition(SLOT, new Item(OTHER_ITEM, 1), new Item(ITEM, 1), InventoryFadeIn.Kind.DRINKING, 0);
		scalingFadeIn.onSlotDrawn(slot, 0);
		scalingFadeIn.update(MS);

		assertEquals(0, opacity.get());
		verify(scaleIn, never()).show(anyInt(), any(), any(), anyFloat(), anyFloat(), anyLong());

		when(scaleIn.sprite(slot)).thenReturn(null);
		when(scaleIn.sprite(eq(OTHER_ITEM), anyInt())).thenReturn(solid(BLUE));
		scalingFadeIn.transition(SLOT, new Item(OTHER_ITEM, 1), new Item(ITEM, 1), InventoryFadeIn.Kind.DRINKING, 2 * MS);
		scalingFadeIn.onSlotDrawn(slot, 2 * MS);
		scalingFadeIn.update(3 * MS);

		assertEquals(0, opacity.get());
		verify(scaleIn, never()).show(anyInt(), any(), any(), anyFloat(), anyFloat(), anyLong());
	}

	@Test
	public void aTransitionDoesNothingWithoutAnOverlay()
	{
		fadeIn.transition(SLOT, new Item(OTHER_ITEM, 1), new Item(ITEM, 1), InventoryFadeIn.Kind.DRINKING, 0);
		fadeIn.onSlotDrawn(slot, 0);
		fadeIn.update(MS);

		assertEquals(0, opacity.get());
	}

	@Test
	public void aStalledOverlayRestoresTheNativeItemDuringATransition()
	{
		transitionAndDraw(0);
		when(scaleIn.isStalled(eq(SLOT), anyLong())).thenReturn(true);

		scalingFadeIn.update(DURATION_NANOS / 4);

		assertEquals(0, opacity.get());
		verify(scaleIn).remove(SLOT);
	}

	@Test
	public void draggingTheItemRestoresTheNativeItemDuringATransition()
	{
		transitionAndDraw(0);
		when(client.isDraggingWidget()).thenReturn(true);
		when(client.getDraggedWidget()).thenReturn(slot);

		scalingFadeIn.update(DURATION_NANOS / 4);

		assertEquals(0, opacity.get());
	}

	@Test
	public void aHiddenInventoryRestoresTheNativeItemDuringATransition()
	{
		transitionAndDraw(0);
		when(items.isHidden()).thenReturn(true);

		scalingFadeIn.update(DURATION_NANOS / 4);

		assertEquals(0, opacity.get());
		verify(scaleIn).remove(SLOT);
	}

	@Test
	public void aSecondTransitionReplacesTheFirstAndEndsNative()
	{
		transitionAndDraw(0);
		scalingFadeIn.update(DURATION_NANOS / 2);

		// The slot is drunk from again before the first has finished
		scalingFadeIn.transition(SLOT, new Item(ITEM, 1), new Item(OTHER_ITEM, 1), InventoryFadeIn.Kind.DRINKING, DURATION_NANOS / 2);
		assertEquals("the first is undone straight away", 0, opacity.get());
		verify(scaleIn).remove(SLOT);
		when(slot.getItemId()).thenReturn(OTHER_ITEM);
		when(scaleIn.sprite(slot)).thenReturn(solid(BLUE));
		when(scaleIn.sprite(eq(ITEM), anyInt())).thenReturn(solid(RED));
		scalingFadeIn.onSlotDrawn(slot, DURATION_NANOS / 2);
		assertEquals(255, opacity.get());
		assertEquals(RED, lastShown()[0]);

		scalingFadeIn.update(DURATION_NANOS * 2);
		assertEquals(0, opacity.get());
	}

	@Test
	public void aTransitionIsNotStartedFromStaleContents()
	{
		when(scaleIn.sprite(slot)).thenReturn(solid(RED));
		when(scaleIn.sprite(eq(OTHER_ITEM), anyInt())).thenReturn(solid(BLUE));
		scalingFadeIn.transition(SLOT, new Item(ITEM, 1), new Item(OTHER_ITEM, 1), InventoryFadeIn.Kind.DRINKING, 0);

		// The slot is redrawn, but still with the item from before
		scalingFadeIn.onSlotDrawn(slot, 0);

		assertEquals(0, opacity.get());
		verify(scaleIn, never()).show(anyInt(), any(), any(), anyFloat(), anyFloat(), anyLong());
	}

	/** A sprite whose liquid fills the rows from the given one down. */
	private BufferedImage bottle(int liquidTop)
	{
		final BufferedImage image = new BufferedImage(36, 32, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 32; y++)
		{
			for (int x = 0; x < 36; x++)
			{
				image.setRGB(x, y, y >= liquidTop ? BLUE : 0xFFCCCCCC);
			}
		}
		return image;
	}

	private BufferedImage transitionBetweenBottles(InventoryFadeIn.Kind kind)
	{
		when(scaleIn.sprite(slot)).thenReturn(bottle(24));
		when(scaleIn.sprite(eq(OTHER_ITEM), anyInt())).thenReturn(bottle(8));
		scalingFadeIn.transition(SLOT, new Item(OTHER_ITEM, 1), new Item(ITEM, 1), kind, 0);
		scalingFadeIn.onSlotDrawn(slot, 0);
		scalingFadeIn.update(DURATION_NANOS / 2);
		final ArgumentCaptor<BufferedImage> image = ArgumentCaptor.forClass(BufferedImage.class);
		verify(scaleIn, org.mockito.Mockito.atLeastOnce()).show(eq(SLOT), eq(slot), image.capture(), anyFloat(), anyFloat(), anyLong());
		return image.getValue();
	}

	@Test
	public void aDrunkPotionDrainsWhileFoodIsCrossfaded()
	{
		final BufferedImage drained = transitionBetweenBottles(InventoryFadeIn.Kind.DRINKING);
		assertTrue("the top of the changing liquid has gone further than the bottom", (drained.getRGB(5, 9) & 0xFF) != (drained.getRGB(5, 22) & 0xFF));

		final BufferedImage crossfaded = transitionBetweenBottles(InventoryFadeIn.Kind.EATING);
		assertEquals("all of it is at the same stage", crossfaded.getRGB(5, 9), crossfaded.getRGB(5, 22));
	}

	@Test
	public void theCrossfadeStyleCrossfadesAPotionToo()
	{
		doReturn(DrinkingStyle.CROSSFADE).when(config).drinkingStyle();

		final BufferedImage frame = transitionBetweenBottles(InventoryFadeIn.Kind.DRINKING);

		assertEquals(frame.getRGB(5, 9), frame.getRGB(5, 22));
	}

	@Test
	public void changingTheStyleDuringATransitionDoesNotDisturbIt()
	{
		when(scaleIn.sprite(slot)).thenReturn(bottle(24));
		when(scaleIn.sprite(eq(OTHER_ITEM), anyInt())).thenReturn(bottle(8));
		scalingFadeIn.transition(SLOT, new Item(OTHER_ITEM, 1), new Item(ITEM, 1), InventoryFadeIn.Kind.DRINKING, 0);
		scalingFadeIn.onSlotDrawn(slot, 0);

		doReturn(DrinkingStyle.CROSSFADE).when(config).drinkingStyle();
		scalingFadeIn.update(DURATION_NANOS / 2);

		final ArgumentCaptor<BufferedImage> image = ArgumentCaptor.forClass(BufferedImage.class);
		verify(scaleIn, org.mockito.Mockito.atLeastOnce()).show(eq(SLOT), eq(slot), image.capture(), anyFloat(), anyFloat(), anyLong());
		assertTrue("still draining", (image.getValue().getRGB(5, 9) & 0xFF) != (image.getValue().getRGB(5, 22) & 0xFF));
	}

	@Test
	public void aWornReplacementUsesTheEquipmentSettingsAndAlwaysCrossfades()
	{
		doReturn(200).when(config).equipmentDuration();
		doReturn(Easing.EASE_IN_CUBIC).when(config).equipmentEasing();
		doReturn(Easing.LINEAR).when(config).drinkingEasing();
		doReturn(50).when(config).drinkingDuration();

		final BufferedImage frame = transitionBetweenBottles(InventoryFadeIn.Kind.EQUIPMENT);

		assertEquals("a whole sprite at once, not drained", frame.getRGB(5, 9), frame.getRGB(5, 22));
		// Half way through the equipment duration, where the shorter drinking duration would have finished
		assertEquals(255, opacity.get());
		assertEquals(0xFF, frame.getRGB(5, 9) >>> 24);
		scalingFadeIn.update(199 * MS);
		assertEquals(255, opacity.get());
		scalingFadeIn.update(200 * MS);
		assertEquals(0, opacity.get());
	}

	// A profile that was edited by hand or imported can hold a visibility the settings panel would not allow

	/** The opacity the slot has just after the fade begins, and as it is stepped through, for a fade that only fades. */
	private List<Integer> opacitiesWithVisibility(int visibility)
	{
		doReturn(visibility).when(config).fadeInVisibility();
		opacity.set(0);
		final InventoryFadeIn own = new InventoryFadeIn(client, config, scaleIn);
		final List<Integer> seen = new ArrayList<>();
		own.expect(SLOT, ITEM, 0);
		own.onSlotDrawn(slot, 0);
		seen.add(opacity.get());
		for (int step = 1; step <= 4; step++)
		{
			own.update(step * DURATION_NANOS / 4);
			seen.add(opacity.get());
		}
		return seen;
	}

	@Test
	public void aStartingVisibilityAbove100FadesLikeOneOf100()
	{
		final List<Integer> expected = opacitiesWithVisibility(100);

		assertEquals(expected, opacitiesWithVisibility(101));
		assertEquals(expected, opacitiesWithVisibility(150));
		assertEquals(expected, opacitiesWithVisibility(Integer.MAX_VALUE));
	}

	@Test
	public void aNegativeStartingVisibilityFadesLikeOneOfZero()
	{
		final List<Integer> expected = opacitiesWithVisibility(0);
		assertEquals("a visibility of zero starts fully transparent", START_OPACITY, (int) expected.get(0));

		assertEquals(expected, opacitiesWithVisibility(-1));
		assertEquals(expected, opacitiesWithVisibility(-50));
		assertEquals(expected, opacitiesWithVisibility(Integer.MIN_VALUE));
	}

	@Test
	public void aStartingVisibilityInRangeIsNotChanged()
	{
		final int quarter = opacitiesWithVisibility(25).get(0);
		final int half = opacitiesWithVisibility(50).get(0);

		// 255 * (100 - visibility) / 100, as before
		assertEquals(255 * 75 / 100, quarter);
		assertEquals(255 * 50 / 100, half);
		assertNotEquals(quarter, half);
	}

	@Test
	public void nativeOpacityStaysWithinItsRangeWhateverTheStartingVisibility()
	{
		for (int visibility : new int[]{Integer.MIN_VALUE, -1000, -1, 0, 50, 100, 101, 1000, Integer.MAX_VALUE})
		{
			for (int opacityValue : opacitiesWithVisibility(visibility))
			{
				assertTrue("visibility " + visibility + " wrote opacity " + opacityValue, opacityValue >= 0 && opacityValue <= 255);
			}
		}
	}

	/** The alphas the overlay is asked to draw while the fade runs with a sprite, as the first of them and as the lowest and highest. */
	private List<Float> alphasWithVisibility(int visibility)
	{
		doReturn(visibility).when(config).fadeInVisibility();
		clearInvocations(scaleIn);
		when(scaleIn.sprite(slot)).thenReturn(sprite);
		clockNanos = 0;
		final InventoryFadeIn own = new InventoryFadeIn(client, config, scaleIn, () -> clockNanos);
		own.expect(SLOT, ITEM, 0);
		own.onSlotDrawn(slot, 0);
		for (int step = 1; step <= 4; step++)
		{
			own.update(step * DURATION_NANOS / 4);
		}
		final ArgumentCaptor<Float> alphas = ArgumentCaptor.forClass(Float.class);
		verify(scaleIn, org.mockito.Mockito.atLeastOnce()).show(eq(SLOT), eq(slot), eq(sprite), anyFloat(), alphas.capture(), anyLong());
		return new ArrayList<>(alphas.getAllValues());
	}

	@Test
	public void theOverlayIsNeverAskedForAnAlphaOutsideZeroToOne()
	{
		for (int visibility : new int[]{Integer.MIN_VALUE, -1000, -1, 0, 50, 100, 101, 1000, Integer.MAX_VALUE})
		{
			for (float alpha : alphasWithVisibility(visibility))
			{
				assertTrue("visibility " + visibility + " asked for alpha " + alpha, alpha >= 0f && alpha <= 1f);
			}
		}
	}

	@Test
	public void theOverlayStartsAtTheAlphaOfTheNearestValidVisibility()
	{
		assertEquals(1f, alphasWithVisibility(150).get(0), 0.001f);
		assertEquals(0f, alphasWithVisibility(-50).get(0), 0.001f);
		// Unchanged inside the range
		assertEquals(0.25f, alphasWithVisibility(25).get(0), 0.01f);
	}
}
