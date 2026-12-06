package com.sailingshipwright;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/**
 * The sidebar button's icon, 16 x 16 px: the 2hBuilds coin top-left ({@link CoinGlyph}) and the plugin's own
 * picture clear of the coin, bottom-right: a sloop. Drawn in code, so it needs no image file.
 */
public final class NavIcon
{
	/** The sidebar icon size. */
	public static final int SIZE = 16;

	/**
	 * The picture, 16 x 16 pixel art: a sloop, white mainsail and sky-blue jib on a wooden mast, its amber hull along
	 * the bottom, sitting in the water (design 1d with water W4, the user's pick of 2026-12-03). '.' is clear; the coin sits under the top-left, and no
	 * pixel comes within 6 px of its centre. I = sail, S = jib, w = mast, A = hull, a = hull's lower strake, s = sea.
	 */
	static final String[] PICTURE = {
		"...........I....",
		"...........II...",
		"...........III..",
		"...........IIII.",
		"..........SIIII.",
		"..........SIIIII",
		"..........SIIIII",
		"..........SIIIII",
		".........SSIIIII",
		"........SSSIIIII",
		"...........w....",
		"AAAAAAAAAAAAAAAA",
		"AAAAAAAAAAAAAAAA",
		".aaaaaaaaaaaaaa.",
		"ssaaaaaaaaaaaass",
		"ssssssssssssssss",
	};

	private static java.awt.Color colour(char c)
	{
		switch (c)
		{
			case 'I':
				return new java.awt.Color(225, 240, 255);
			case 'S':
				return new java.awt.Color(143, 200, 239);
			case 'w':
				return new java.awt.Color(110, 72, 38);
			case 'A':
				return new java.awt.Color(255, 201, 74);
			case 's':
				return new java.awt.Color(79, 134, 184);
			default:
				return new java.awt.Color(196, 140, 34);
		}
	}

	private NavIcon()
	{
	}


	/**
	 * A new 16 x 16 ARGB image of the chosen icon: the boat with the 2h coin, or the same boat alone, in the same
	 * place (the sloop already fills the bottom-right, so it keeps its pixels and the coin's corner is left clear).
	 */
	public static BufferedImage create(SailingShipwrightConfig.SidebarIcon choice)
	{
		final BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		try
		{
			if (choice != SailingShipwrightConfig.SidebarIcon.BOAT)
			{
				CoinGlyph.paint(g);
			}
			for (int y = 0; y < PICTURE.length; y++)
			{
				for (int x = 0; x < PICTURE[y].length(); x++)
				{
					final char c = PICTURE[y].charAt(x);
					if (c != '.')
					{
						g.setColor(colour(c));
						g.fillRect(x, y, 1, 1);
					}
				}
			}
		}
		finally
		{
			g.dispose();
		}
		return img;
	}
}
