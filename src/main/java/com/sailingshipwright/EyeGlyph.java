package com.sailingshipwright;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;

/**
 * The eye that hides and shows the boat's drawings: a pixel icon on a 12 x 12 grid, the same eye as the one on the
 * bank plugin's "hide amounts" button. An almond round a pupil in rows 2 to 9; while the drawings are hidden the eye
 * carries a slash from the bottom-left to the top-right, with the pixels either side of the slash cleared.
 *
 * <p>No smoothing: every grid pixel is a whole block of screen pixels (one below a zoom of 2, two at 2 and up), so
 * the eye stays crisp at every text size.
 */
final class EyeGlyph
{
	/** The grid's side, in grid pixels. */
	static final int SIZE = 12;

	/** Shown while the drawings are on: quiet blue; hidden: the label blue; white under the mouse. */
	static final Color SHOWN = new Color(74, 118, 168);
	static final Color HIDDEN = Ink.LABEL;

	/** The almond and the pupil, rows 2 to 9 of the grid. */
	private static final String[] EYE = {"....XXXX....", "..XX....XX..", ".X...XX...X.", "X...XXXX...X", "X...XXXX...X",
		".X...XX...X.", "..XX....XX..", "....XXXX...."};

	private EyeGlyph()
	{
	}

	/** The pixels that are on, as {@code [row][column]}: the open eye, or the slashed one. */
	static boolean[][] grid(boolean hidden)
	{
		final boolean[][] on = new boolean[SIZE][SIZE];
		for (int row = 0; row < EYE.length; row++)
		{
			for (int col = 0; col < SIZE; col++)
			{
				on[2 + row][col] = EYE[row].charAt(col) == 'X';
			}
		}
		if (hidden)
		{
			for (int i = 0; i < SIZE; i++)
			{
				final int row = SIZE - 1 - i;
				if (i > 0)
				{
					on[row][i - 1] = false;
				}
				if (i < SIZE - 1)
				{
					on[row][i + 1] = false;
				}
				on[row][i] = true;
			}
		}
		return on;
	}

	/** The side of one grid pixel in screen pixels at {@code zoom}. */
	static int cell(float zoom)
	{
		return zoom >= 2f ? 2 : 1;
	}

	/** The eye's side in layout units at {@code zoom}, rounded up so its box never clips it. */
	static int units(float zoom)
	{
		return (int) Math.ceil(SIZE * cell(zoom) / zoom);
	}

	/**
	 * Paints the eye with its top-left at (x, y) in {@code g}'s own units: each grid pixel a whole block of screen
	 * pixels, the position rounded to a whole screen pixel.
	 */
	static void paint(Graphics2D g, float zoom, int x, int y, boolean hidden, boolean hot)
	{
		final AffineTransform t = g.getTransform();
		final Point2D at = t.transform(new Point2D.Double(x, y), null);
		final int sx = (int) Math.round(at.getX());
		final int sy = (int) Math.round(at.getY());
		final int cell = cell(zoom);
		final Graphics2D screen = (Graphics2D) g.create();
		try
		{
			screen.setTransform(new AffineTransform());
			screen.setColor(hot ? Ink.WHITE : hidden ? HIDDEN : SHOWN);
			final boolean[][] on = grid(hidden);
			for (int row = 0; row < SIZE; row++)
			{
				for (int col = 0; col < SIZE; col++)
				{
					if (on[row][col])
					{
						screen.fillRect(sx + col * cell, sy + row * cell, cell, cell);
					}
				}
			}
		}
		finally
		{
			screen.dispose();
		}
	}
}
