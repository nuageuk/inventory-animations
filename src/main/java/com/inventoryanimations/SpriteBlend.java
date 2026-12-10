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
	/** The rows the pixels that differ are found in, and whether only part of the sprite differs, as a drained liquid does. */
	private final int firstRow;
	private final int lastRow;
	private final boolean drain;
	private final float[] progress;
	/** For a drain, where each row stands as the front sweeps down, and otherwise nothing. */
	private final float[] position;

	/** Where drainable is set, a sprite that only changes in part is drained rather than crossfaded. */
	SpriteBlend(BufferedImage from, BufferedImage to, boolean drainable)
	{
		this.width = Math.max(from.getWidth(), to.getWidth());
		this.height = Math.max(from.getHeight(), to.getHeight());
		this.from = centred(from);
		this.to = centred(to);
		this.result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		this.pixels = new int[width * height];
		this.progress = new float[height];

		int visible = 0;
		int changed = 0;
		int first = height;
		int last = -1;
		for (int i = 0; i < pixels.length; i++)
		{
			visible += (this.from[i] | this.to[i]) >>> 24 != 0 ? 1 : 0;
			if (this.from[i] != this.to[i])
			{
				changed++;
				first = Math.min(first, i / width);
				last = Math.max(last, i / width);
			}
		}
		this.firstRow = first;
		this.lastRow = last;
		// Only a sprite that mostly stays put is a liquid draining, and anything else is crossfaded as a whole
		this.drain = drainable && changed > 0 && changed <= visible / 2;
		this.position = drain ? rowPositions() : null;
	}

	/**
	 * Spaces the rows from the first that differs to the last by how much each differs between the two sprites,
	 * keeping their order, so that a drain spends its time where there is something to see.
	 */
	private float[] rowPositions()
	{
		final float[] difference = new float[height];
		float total = 0;
		for (int i = 0; i < pixels.length; i++)
		{
			final int a = from[i] >>> 24;
			final int b = to[i] >>> 24;
			float pixel = Math.abs(a - b);
			// Colour counts as it is seen, so that of a transparent pixel counts for nothing
			for (int shift = 0; shift <= 16; shift += 8)
			{
				pixel += Math.abs((from[i] >> shift & 0xFF) * a - (to[i] >> shift & 0xFF) * b) / 255f;
			}
			difference[i / width] += pixel;
			total += pixel;
		}

		final float[] positions = new float[height];
		float above = 0;
		// There is nothing to space out if the sprites only differ where both are transparent
		for (int y = 0; y < height && total > 0; y++)
		{
			positions[y] = firstRow + (above + difference[y] / 2) / total * (lastRow + 1 - firstRow);
			above += difference[y];
		}
		return positions;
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

	/**
	 * Returns the image a fraction t of the way from the first sprite to the second, which is shared between calls.
	 * Pixels that are the same in both stay as they are. Of those that differ, a drain changes the top rows first,
	 * with a soft edge and longest over the rows that differ most, and otherwise they all change together.
	 */
	BufferedImage at(float t)
	{
		final float soft = Math.max(3f, (lastRow - firstRow + 1) / 3f);
		final float front = firstRow + t * (lastRow + 1 - firstRow + soft);
		for (int y = 0; y < height; y++)
		{
			progress[y] = drain ? Math.max(0f, Math.min(1f, (front - position[y]) / soft)) : t;
		}

		for (int i = 0; i < pixels.length; i++)
		{
			final int a = from[i] >>> 24;
			final int b = to[i] >>> 24;
			final float p = progress[i / width];
			final float alpha = a + (b - a) * p;
			if (from[i] == to[i])
			{
				pixels[i] = from[i];
			}
			else if (alpha <= 0f)
			{
				pixels[i] = 0;
			}
			else
			{
				pixels[i] = Math.round(alpha) << 24 | channel(from[i], a, to[i], b, p, alpha, 16) << 16
					| channel(from[i], a, to[i], b, p, alpha, 8) << 8 | channel(from[i], a, to[i], b, p, alpha, 0);
			}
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
