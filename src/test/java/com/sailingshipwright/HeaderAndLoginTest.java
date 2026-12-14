package com.sailingshipwright;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The header of the design the user picked (header A: the wheel, the title on two lines, the icons, a rule, one stats
 * row) and the screen with no boat to show (logged out, or logged in with none): a faint skiff and two centred lines.
 */
public class HeaderAndLoginTest
{
	private static PanelModel model(Levels levels)
	{
		final FakeGameData game = FakeGameData.exampleAccount();
		game.clearSlot(2);
		return PanelModel.build(game, new PartCatalog(game), levels, FakeGameData.exampleHoldings(), new SailingShipwrightConfig()
		{
		}, null);
	}

	private static PanelModel noBoats()
	{
		final FakeGameData game = FakeGameData.exampleAccount();
		for (int i = 0; i < 5; i++)
		{
			game.clearSlot(i);
		}
		return PanelModel.build(game, new PartCatalog(game), new Levels(62, 92), FakeGameData.exampleHoldings(), new SailingShipwrightConfig()
		{
		}, null);
	}

	/** A header painted at a text size and a width, with what it said and the picture it made. */
	private static final class Painted
	{
		Ink ink;
		BufferedImage image;
		SailingShipwrightPanel.Header header;
		SailingShipwrightPanel panel;
	}

	private static Painted paint(PanelModel model, int percent, int px)
	{
		final Painted out = new Painted();
		out.panel = new SailingShipwrightPanel(() ->
		{
		}, new SailingShipwrightConfig()
		{
		}, (key, value) ->
		{
		}, key ->
		{
		});
		out.panel.setModel(model);
		out.panel.setTextSize(percent);
		for (java.awt.Component c : out.panel.getComponents())
		{
			if (c instanceof SailingShipwrightPanel.Header)
			{
				out.header = (SailingShipwrightPanel.Header) c;
			}
		}
		assertNotNull(out.header);
		out.header.setSize(px, out.header.getPreferredSize().height);
		out.header.setSize(px, out.header.getPreferredSize().height);
		out.header.record = true;
		out.image = new BufferedImage(px, out.header.getHeight(), BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = out.image.createGraphics();
		out.header.paint(g);
		g.dispose();
		out.ink = out.header.lastInk;
		return out;
	}

	private static float end(Ink ink, int i)
	{
		return ink.starts.get(i) + Ink.width(ink.g, ink.fonts.get(i), ink.spoken.get(i).stripTrailing());
	}

	@Test
	public void h1TheHeaderIsTheTwoLineTitleAndOneStatsRowAt175()
	{
		final PanelModel m = model(new Levels(62, 92));
		final Painted p = paint(m, 175, 213);
		final Ink ink = p.ink;
		final int two = ink.spoken.indexOf("2h");
		assertTrue(two >= 0);
		assertEquals(SailingShipwrightPanel.Header.BRAND, ink.inks.get(two));
		assertEquals(" SAILING", ink.spoken.get(two + 1));
		assertEquals(Ink.WHITE, ink.inks.get(two + 1));
		final int ship = ink.spoken.indexOf("SHIPWRIGHT");
		assertTrue(ship >= 0);
		assertEquals(Ink.WHITE, ink.inks.get(ship));
		assertTrue("SHIPWRIGHT is the second line", ink.baselines.get(ship) > ink.baselines.get(two) + 10f);
		// The panel pads the header by 6 px, so 44 px from the panel's edge is 38 in the header.
		assertEquals("the title starts at 44 px of the panel", 38f, ink.starts.get(two), 1f);
		assertEquals(ink.starts.get(two), ink.starts.get(ship), 0.5f);
		final String boats = m.owned + "/" + m.levels.boatLimit();
		// The boats are drawn right to left (the number, then its word), so only the levels are checked in order.
		final String[] words = {"SAILING ", "62", "CONSTR. ", "92", boats, "BOATS "};
		float base = Float.NaN;
		int last = -1;
		for (String w : words)
		{
			final int at = ink.spoken.indexOf(w);
			assertTrue("the stats row says " + w, at > last);
			last = w.equals(boats) ? at - 1 : at;
			if (Float.isNaN(base))
			{
				base = ink.baselines.get(at);
			}
			assertEquals("\"" + w + "\" is on the row's baseline", base, ink.baselines.get(at), 0.01f);
		}
		assertTrue("the row is under the title", base > ink.baselines.get(ship));
		final int b = ink.spoken.indexOf(boats);
		assertEquals("the boats end 8 px from the panel's edge", 213 - 2, end(ink, b), 1f);
		assertEquals(Ink.LABEL, ink.inks.get(ink.spoken.indexOf("SAILING ")));
		assertEquals(Ink.WHITE, ink.inks.get(ink.spoken.indexOf("62")));
		// The icons strip: its top level with the title's first line, its right edge 8 px from the panel's edge.
		final java.awt.Container pair = (java.awt.Container) p.header.getComponent(0);
		assertEquals(5, ((javax.swing.border.EmptyBorder) ((javax.swing.JComponent) pair).getBorder()).getBorderInsets().top
			+ 2, 0);
	}

	@Test
	public void h2LoggedOutHasNoStatsButTheRule()
	{
		final Painted p = paint(PanelModel.LOGGED_OUT, 175, 213);
		for (String w : new String[]{"SAILING ", "CONSTR. ", "BOATS "})
		{
			assertFalse(w, p.ink.spoken.contains(w));
		}
		assertTrue(p.ink.spoken.contains("SHIPWRIGHT"));
		final int rule = Math.round((50 - 6) * 1f);
		assertEquals("the rule is painted under the title", Ink.RULE.getRGB(), p.image.getRGB(100, rule));
		assertEquals("from one inset to the other", Ink.RULE.getRGB(), p.image.getRGB(2, rule));
		assertEquals(Ink.RULE.getRGB(), p.image.getRGB(210, rule));
		assertTrue("and not beyond", (p.image.getRGB(212, rule) >>> 24) == 0);
		assertTrue("the header ends under the rule", p.header.getHeight() > rule + 1);
	}

	@Test
	public void h3NothingIsCutOrOverlapsAtAnyTextSizeOrWidth()
	{
		for (int percent : new int[]{75, 100, 125, 150, 175, 200})
		{
			for (int px : new int[]{213, 225})
			{
				for (boolean in : new boolean[]{true, false})
				{
					final String what = percent + " %, " + px + " px, logged " + (in ? "in" : "out");
					final Painted p = paint(in ? model(new Levels(62, 92)) : PanelModel.LOGGED_OUT, percent, px);
					final Ink ink = p.ink;
					assertEquals(what, Collections.emptyList(), ink.cut);
					PanelFrameTest.assertInsideAndClear(what, ink);
					final int pair = ((java.awt.Container) p.header.getComponent(0)).getPreferredSize().width;
					final float f = percent / 175f;
					final float firstBase = Math.round((22 - 6) * f);
					int rows = 0;
					float rowBase = Float.NaN;
					for (int i = 0; i < ink.spoken.size(); i++)
					{
						assertTrue(what + ": inside the header's height", ink.baselines.get(i) <= p.header.getHeight() - 1f);
						if (ink.baselines.get(i) <= firstBase + 0.5f)
						{
							assertTrue(what + ": clear of the icons", end(ink, i) <= px - pair + 0.5f);
						}
						if (ink.baselines.get(i) > Math.round((39 - 6) * f) + 2f && Float.isNaN(rowBase))
						{
							rowBase = ink.baselines.get(i);
						}
					}
					if (in)
					{
						assertTrue(what, ink.spoken.contains("SAILING ") && ink.spoken.contains("CONSTR. "));
						final int boats = ink.spoken.indexOf("BOATS ");
						assertTrue(what, boats >= 0);
						if (!p.header.boatsOnOwnLine(px))
						{
							assertEquals(what + ": one baseline", ink.baselines.get(ink.spoken.indexOf("SAILING ")),
								ink.baselines.get(boats), 0.01f);
						}
						else
						{
							assertTrue(what + ": the boats on a line of their own", ink.baselines.get(boats)
								> ink.baselines.get(ink.spoken.indexOf("SAILING ")));
							assertTrue(what + ": and still right-aligned", end(ink, ink.spoken.size() - 1) <= px - 1);
						}
					}
				}
			}
		}
	}

	/** The screen with no boat, painted as the view paints it at {@code percent}, with what it said and where. */
	private static Ink emptyScreen(PanelModel m, int percent, BufferedImage[] image)
	{
		final float z = percent / 100f;
		final int px = 213;
		final int units = Math.round(px / z);
		image[0] = new BufferedImage(px, 700, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image[0].createGraphics();
		g.scale(z, z);
		final Ink ink = new Ink(g, units, true, null);
		ink.zoom = z;
		ink.spoken = new ArrayList<>();
		ink.fonts = new ArrayList<>();
		ink.starts = new ArrayList<>();
		ink.baselines = new ArrayList<>();
		ink.inks = new ArrayList<>();
		ShipwrightView.emptyScreen(ink, m, units);
		g.dispose();
		return ink;
	}

	private static void assertCentred(String what, Ink ink, int from, int units)
	{
		for (int i = from; i < ink.spoken.size(); i++)
		{
			final float middle = ink.starts.get(i) + Ink.width(ink.g, ink.fonts.get(i), ink.spoken.get(i)) / 2f;
			assertEquals(what + ": \"" + ink.spoken.get(i) + "\" is centred", units / 2f, middle, 1f);
		}
	}

	@Test
	public void h4TheLoggedOutScreenIsAFaintSkiffAndTwoCentredLines()
	{
		for (int percent : new int[]{100, 150, 175, 200})
		{
			final BufferedImage[] image = new BufferedImage[1];
			final Ink ink = emptyScreen(PanelModel.LOGGED_OUT, percent, image);
			final int units = Math.round(213 / (percent / 100f));
			final String what = percent + " %";
			// The drawing's own words (SIDE, PLAN, the parts) come first; the two lines are the last ones.
			final int head = ink.spoken.indexOf("Log in to see your boats");
			assertTrue(what, head >= 0);
			final StringBuilder body = new StringBuilder();
			for (int i = head + 1; i < ink.spoken.size(); i++)
			{
				body.append(body.length() == 0 ? "" : " ").append(ink.spoken.get(i));
			}
			assertEquals(what, "Every boat you own, what each upgrade does, and what it needs.", body.toString());
			assertCentred(what, ink, head, units);
			assertEquals(what, Ink.WHITE, ink.inks.get(head));
			assertEquals(what, Ink.LABEL, ink.inks.get(head + 1));
			assertTrue(what + ": the lines are real-pixel sizes (15 and 12)", Math.abs(ink.fonts.get(head).getSize2D() * percent / 100f - 15f) < 0.6f
				&& Math.abs(ink.fonts.get(head + 1).getSize2D() * percent / 100f - 12f) < 0.6f);
			assertTrue(what + ": no click region, tip or card", ink.regions.isEmpty());
			// The drawing is painted above the lines, faint and with no state colour.
			final int headTop = Math.round(ink.baselines.get(head) * percent / 100f) - 15;
			int drawn = 0;
			long alphaSum = 0;
			for (int y = 0; y < headTop; y++)
			{
				for (int x = 0; x < image[0].getWidth(); x++)
				{
					final int argb = image[0].getRGB(x, y);
					final int alpha = argb >>> 24;
					if (alpha > 0)
					{
						drawn++;
						alphaSum += alpha;
						final int rgb = argb & 0xffffff;
						for (java.awt.Color state : new java.awt.Color[]{Ink.GREEN, Ink.AMBER, Ink.BEST})
						{
							assertTrue(what + ": no state colour in the drawing", rgb != state.getRGB() || alpha < 8);
						}
					}
				}
			}
			assertTrue(what + ": the drawing is there (" + drawn + " pixels)", drawn > 800);
			assertTrue(what + ": and faint (mean alpha " + alphaSum / Math.max(1, drawn) + ")", alphaSum / Math.max(1, drawn) < 150);
		}
	}

	@Test
	public void h5NoBoatsYetIsCentredTheSameWay()
	{
		final PanelModel m = noBoats();
		assertTrue(m.loggedIn);
		assertTrue(m.boats.isEmpty());
		for (int percent : new int[]{100, 175, 200})
		{
			final BufferedImage[] image = new BufferedImage[1];
			final Ink ink = emptyScreen(m, percent, image);
			final int head = ink.spoken.indexOf("No boats yet.");
			assertTrue(head >= 0);
			assertEquals(Ink.WHITE, ink.inks.get(head));
			assertCentred(percent + " %", ink, head, Math.round(213 / (percent / 100f)));
			final List<String> rest = ink.spoken.subList(head + 1, ink.spoken.size());
			assertEquals("Buy a boat from a shipwright and it shows here with its upgrades.", String.join(" ", rest));
		}
	}
}
