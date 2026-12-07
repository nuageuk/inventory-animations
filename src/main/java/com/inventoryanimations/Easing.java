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

/** Shapes normalised animation progress, where 0 is the start and 1 is the end. */
public enum Easing
{
	LINEAR("Linear")
	{
		@Override
		float shape(float t)
		{
			return t;
		}
	},
	EASE_IN_CUBIC("Ease-in cubic")
	{
		@Override
		float shape(float t)
		{
			return t * t * t;
		}
	},
	EASE_OUT_CUBIC("Ease-out cubic")
	{
		@Override
		float shape(float t)
		{
			final float inverse = 1f - t;
			return 1f - inverse * inverse * inverse;
		}
	},
	EASE_IN_OUT_CUBIC("Ease-in-out cubic")
	{
		@Override
		float shape(float t)
		{
			if (t < 0.5f)
			{
				return 4f * t * t * t;
			}

			final float inverse = 2f - 2f * t;
			return 1f - inverse * inverse * inverse / 2f;
		}
	};

	private final String name;

	Easing(String name)
	{
		this.name = name;
	}

	/** Returns the eased value for the given progress, which is clamped to the range 0 to 1. */
	float apply(float progress)
	{
		return shape(Math.max(0f, Math.min(1f, progress)));
	}

	abstract float shape(float t);

	@Override
	public String toString()
	{
		return name;
	}
}
