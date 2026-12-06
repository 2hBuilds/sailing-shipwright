package com.sailingshipwright;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** {@link NavIcon}, in memory: the size, the coin exactly as {@link CoinGlyph} draws it, the picture clear of it. */
public class NavIconTest
{
	/** The coin's centre and the farthest its jittered rim reaches from it, with a pixel of margin. */
	private static final double COIN_CENTRE = 4.5;
	private static final double CLEAR_DISTANCE = 6.0;
	/** The picture's checksum, from the first green run of the chosen design. */
	private static final long PINNED = 88776496213887L;

	private static BufferedImage coinAlone()
	{
		final BufferedImage img = new BufferedImage(NavIcon.SIZE, NavIcon.SIZE, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		try
		{
			CoinGlyph.paint(g);
		}
		finally
		{
			g.dispose();
		}
		return img;
	}

	@Test
	public void theIconIsSixteenBySixteenArgb()
	{
		final BufferedImage icon = NavIcon.create(SailingShipwrightConfig.SidebarIcon.BOAT_AND_COIN);
		assertEquals(16, icon.getWidth());
		assertEquals(16, icon.getHeight());
		assertEquals(BufferedImage.TYPE_INT_ARGB, icon.getType());
	}

	@Test
	public void theCoinIsDrawnPixelForPixelAsTheCoinGlyphDrawsIt()
	{
		final BufferedImage icon = NavIcon.create(SailingShipwrightConfig.SidebarIcon.BOAT_AND_COIN);
		final BufferedImage coin = coinAlone();
		int coinPixels = 0;
		for (int y = 0; y < NavIcon.SIZE; y++)
		{
			for (int x = 0; x < NavIcon.SIZE; x++)
			{
				if ((coin.getRGB(x, y) >>> 24) != 0)
				{
					coinPixels++;
					assertEquals("coin pixel " + x + "," + y, coin.getRGB(x, y), icon.getRGB(x, y));
				}
			}
		}
		assertTrue("the coin drew something", coinPixels > 0);
	}

	@Test
	public void thePictureLiesClearOfTheCoinsCircle()
	{
		final BufferedImage icon = NavIcon.create(SailingShipwrightConfig.SidebarIcon.BOAT_AND_COIN);
		final BufferedImage coin = coinAlone();
		int pictureOnly = 0;
		for (int y = 0; y < NavIcon.SIZE; y++)
		{
			for (int x = 0; x < NavIcon.SIZE; x++)
			{
				if (icon.getRGB(x, y) != coin.getRGB(x, y))
				{
					pictureOnly++;
					final double dx = x + 0.5 - COIN_CENTRE;
					final double dy = y + 0.5 - COIN_CENTRE;
					assertTrue("picture pixel " + x + "," + y + " is too near the coin",
						Math.sqrt(dx * dx + dy * dy) >= CLEAR_DISTANCE);
				}
			}
		}
		assertTrue("the picture drew something", pictureOnly > 0);
	}

	@Test
	public void thePictureIsTheChosenSloop()
	{
		// Pinned 2026-12-03: design 1d, the sloop, with water W4. A change to the picture changes this sum on purpose.
		final BufferedImage icon = NavIcon.create(SailingShipwrightConfig.SidebarIcon.BOAT_AND_COIN);
		final BufferedImage coin = coinAlone();
		long sum = 0;
		for (int y = 0; y < NavIcon.SIZE; y++)
		{
			for (int x = 0; x < NavIcon.SIZE; x++)
			{
				if (icon.getRGB(x, y) != coin.getRGB(x, y))
				{
					sum = sum * 31 + (icon.getRGB(x, y) & 0xffffffffL) + x * 17 + y;
					sum &= 0xffffffffffffL;
				}
			}
		}
		assertEquals(PINNED, sum);
	}

	@Test
	public void theBoatOnlyIconHasNoCoinAndDiffersFromTheCoinOne()
	{
		final BufferedImage withCoin = NavIcon.create(SailingShipwrightConfig.SidebarIcon.BOAT_AND_COIN);
		final BufferedImage boat = NavIcon.create(SailingShipwrightConfig.SidebarIcon.BOAT);
		assertEquals(16, boat.getWidth());
		assertEquals(16, boat.getHeight());
		final BufferedImage coin = coinAlone();
		boolean differs = false;
		for (int y = 0; y < NavIcon.SIZE; y++)
		{
			for (int x = 0; x < NavIcon.SIZE; x++)
			{
				if ((coin.getRGB(x, y) >>> 24) != 0)
				{
					assertEquals("boat-only pixel " + x + "," + y + " is clear where the coin was", 0, boat.getRGB(x, y) >>> 24);
				}
				// Where the picture is not the coin's, both icons agree.
				if (withCoin.getRGB(x, y) != boat.getRGB(x, y))
				{
					differs = true;
					assertEquals(coin.getRGB(x, y), withCoin.getRGB(x, y));
				}
			}
		}
		assertTrue("the two pictures differ", differs);
		assertEquals(withCoin.getRGB(15, 15), boat.getRGB(15, 15));
	}
}
