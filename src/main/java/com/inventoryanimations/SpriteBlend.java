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

/**
 * Interpolates between two item sprites, each centred in the same area, as one image.
 * The blend is made on premultiplied colour, so a pixel that is transparent in one sprite fades in or out
 * with its colour intact, and a pixel that is opaque in both stays opaque throughout.
 * The result image is reused between calls, so nothing is allocated per frame.
 */
final class SpriteBlend
{
	private final int width;
	private final int height;
	private final int[] from;
	private final int[] to;
	private final BufferedImage result;
	private final int[] pixels;

	SpriteBlend(BufferedImage from, BufferedImage to)
	{
		this.width = Math.max(from.getWidth(), to.getWidth());
		this.height = Math.max(from.getHeight(), to.getHeight());
		this.from = centred(from);
		this.to = centred(to);
		this.result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		this.pixels = new int[width * height];
	}

	private int[] centred(BufferedImage image)
	{
		final int[] centred = new int[width * height];
		final int left = (width - image.getWidth()) / 2;
		final int top = (height - image.getHeight()) / 2;
		for (int y = 0; y < image.getHeight(); y++)
		{
			image.getRGB(0, y, image.getWidth(), 1, centred, (top + y) * width + left, width);
		}
		return centred;
	}

	/** Returns the image a fraction t of the way from the first sprite to the second, which is shared between calls. */
	BufferedImage at(float t)
	{
		for (int i = 0; i < pixels.length; i++)
		{
			final int a = from[i] >>> 24;
			final int b = to[i] >>> 24;
			final float alpha = a + (b - a) * t;
			if (alpha <= 0f)
			{
				pixels[i] = 0;
				continue;
			}

			pixels[i] = Math.round(alpha) << 24 | channel(from[i], a, to[i], b, t, alpha, 16) << 16
				| channel(from[i], a, to[i], b, t, alpha, 8) << 8 | channel(from[i], a, to[i], b, t, alpha, 0);
		}
		result.setRGB(0, 0, width, height, pixels, 0, width);
		return result;
	}

	private static int channel(int from, int a, int to, int b, float t, float alpha, int shift)
	{
		final float weighted = (from >> shift & 0xFF) * a + ((to >> shift & 0xFF) * b - (from >> shift & 0xFF) * a) * t;
		return Math.min(255, Math.round(weighted / alpha));
	}
}
