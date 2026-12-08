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
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Draws item sprites over inventory slots for the overlays. */
final class SlotSprite
{
	private SlotSprite()
	{
	}

	/**
	 * Draws the image centred within the bounds at the given scale and opacity.
	 * It draws with a copy of the graphics, so that the caller's settings are never changed.
	 */
	static void draw(Graphics2D graphics, BufferedImage image, Rectangle bounds, float scale, float alpha)
	{
		draw(graphics, image, bounds, scale, alpha, null);
	}

	/** As above, but only inside the mask, which is in coordinates relative to the top left of the bounds. */
	static void draw(Graphics2D graphics, BufferedImage image, Rectangle bounds, float scale, float alpha, Shape mask)
	{
		final int width = Math.round(image.getWidth() * scale);
		final int height = Math.round(image.getHeight() * scale);
		final Graphics2D copy = (Graphics2D) graphics.create();
		try
		{
			copy.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			copy.setComposite(AlphaComposite.SrcOver.derive(alpha));
			if (mask != null)
			{
				copy.translate(bounds.x, bounds.y);
				copy.clip(mask);
				copy.translate(-bounds.x, -bounds.y);
			}
			copy.drawImage(image, bounds.x + (bounds.width - width) / 2, bounds.y + (bounds.height - height) / 2, width, height, null);
		}
		finally
		{
			copy.dispose();
		}
	}
}
