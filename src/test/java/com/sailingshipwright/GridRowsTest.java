package com.sailingshipwright;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The build list's rows on the panel's grid (the user, 2026-12-12: "make sure each option fits into what i drew as a
 * cell"): at 175 % text, the default, every row is one 40 px square starting on a major grid line, its short line is one
 * line, a built row has a tick on the road line in place of the word, and an optional row is told by the grey of its
 * name. Past 175 % a row that cannot hold one line takes two squares and still starts on a line.
 */
public class GridRowsTest
{
	private static final float ZOOM = 1.75f;

	private static PanelModel model(int boats)
	{
		final FakeGameData game = FakeGameData.exampleAccount();
		if (boats >= 4)
		{
			game.boat(3, Boat.SLOOP, 3, 1, 1, 1, 3, 3, 3, 3);
		}
		if (boats == 5)
		{
			game.boat(4, Boat.SKIFF, 7, 2, 0, 2, 4, 4, 4, 3);
		}
		return PanelModel.build(game, new PartCatalog(game), new Levels(70, 65), FakeGameData.exampleHoldings(),
			new SailingShipwrightConfig()
			{
			}, null);
	}

	/** A panel in its scroll pane, as the client holds it, laid out and painted once so the rows know where they are. */
	private static final class Window
	{
		final JScrollPane scroll;
		final SailingShipwrightPanel panel;

		Window(PanelModel model)
		{
			panel = new SailingShipwrightPanel(() ->
			{
			}, new SailingShipwrightConfig()
			{
			}, (key, value) ->
			{
			}, key ->
			{
			});
			scroll = new JScrollPane(panel, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
			scroll.setBorder(null);
			scroll.getVerticalScrollBar().setPreferredSize(new java.awt.Dimension(0, 0));
			panel.setModel(model);
			layout();
		}

		/** Lays the window out and paints the panel, until the view's place and its rows' places agree. */
		void layout()
		{
			for (int i = 0; i < 3; i++)
			{
				scroll.setSize(237, 300);
				scroll.doLayout();
				scroll.getViewport().doLayout();
				panel.doLayout();
				panel.view().getPreferredSize();
				final BufferedImage img = new BufferedImage(Math.max(1, panel.getWidth()), Math.max(1, panel.getHeight()),
					BufferedImage.TYPE_INT_ARGB);
				final Graphics2D g = img.createGraphics();
				panel.paint(g);
				g.dispose();
				panel.view().getPreferredSize();
				panel.revalidate();
			}
		}

		ShipwrightView view()
		{
			return panel.view();
		}

		/** Shows boat {@code index} in the mode, its built rows unfolded. */
		void show(int index, boolean all)
		{
			panel.setListAll(all);
			view().selectBoat(index);
			view().getPreferredSize();
			final java.awt.Rectangle line = view().listLayout().builtLine;
			if (!view().builtUnfolded() && line != null)
			{
				for (Ink.Region r : view().regions())
				{
					if (r.click != null && r.bounds.equals(line))
					{
						r.click.run();
						break;
					}
				}
			}
			layout();
		}
	}

	private static List<Recommend.Row> rows(PanelModel.BoatView v, boolean all)
	{
		final Recommend.Road road = v.roadFor(all);
		final List<Recommend.Row> out = new ArrayList<>(road.built);
		out.addAll(road.now);
		out.addAll(road.levels);
		return out;
	}

	/** The row's own click region: the one that starts where the list laid the row. */
	private static Ink.Region regionOf(ShipwrightView view, Recommend.Row r)
	{
		final float[] t = view.listLayout().tops.get(r.id());
		assertNotNull(r.id(), t);
		for (Ink.Region g : view.regions())
		{
			if (g.click != null && g.bounds.x == 1 && g.bounds.width > 100 && g.bounds.y == Math.round(t[0]))
			{
				return g;
			}
		}
		throw new AssertionError("no region for " + r.id());
	}

	/** How far {@code y} real pixels is from the nearest major grid line. */
	private static double offGrid(double y)
	{
		final double m = ((y % Ink.GRID_SQUARE) + Ink.GRID_SQUARE) % Ink.GRID_SQUARE;
		return Math.min(m, Ink.GRID_SQUARE - m);
	}

	private static Ink ink(int widthPx, float zoom)
	{
		final Graphics2D g = new BufferedImage(widthPx, 6000, BufferedImage.TYPE_INT_ARGB).createGraphics();
		final Ink ink = new Ink(g, Math.round(widthPx / zoom), true, null);
		ink.zoom = zoom;
		ink.spoken = new ArrayList<>();
		ink.starts = new ArrayList<>();
		ink.fonts = new ArrayList<>();
		ink.inks = new ArrayList<>();
		return ink;
	}

	private static Recommend.Row row(String name, String line)
	{
		return new Recommend.Row("k", null, null, "", "", false, "", 1, "", "", "", -1, Recommend.Kind.NOW, "", null, -1, null, name,
			line);
	}

	// ---- g1

	@Test
	public void g1TheDefaultIs175PercentInTheSettingAndInThePanel()
	{
		assertEquals(SailingShipwrightConfig.TextSize.P175, new SailingShipwrightConfig()
		{
		}.textSize());
		assertEquals(1.75f, ShipwrightView.DEFAULT_ZOOM, 0f);
		final Window fresh = new Window(model(3));
		final int atDefault = fresh.view().getPreferredSize().height;
		final Window set = new Window(model(3));
		set.panel.setTextSize(175);
		set.layout();
		assertEquals("a fresh panel lays out at 175 %", set.view().getPreferredSize().height, atDefault);
		set.panel.setTextSize(150);
		set.layout();
		assertTrue("and 150 % is another layout", set.view().getPreferredSize().height != atDefault);
	}

	// ---- g2

	@Test
	public void g2EveryRowAndTheHereLineIsOneSquareOnAMajorGridLineAt175()
	{
		for (int boats : new int[]{3, 5})
		{
			final PanelModel m = model(boats);
			final Window w = new Window(m);
			for (boolean all : new boolean[]{false, true})
			{
				for (int b = 0; b < m.boats.size(); b++)
				{
					w.show(b, all);
					final ShipwrightView view = w.view();
					final String what = boats + " boats, boat " + b + (all ? ", All" : ", Suggested");
					assertTrue(what + " has rows", !rows(m.boats.get(b), all).isEmpty());
					for (Recommend.Row r : rows(m.boats.get(b), all))
					{
						final float[] t = view.listLayout().tops.get(r.id());
						assertNotNull(what + " " + r.id(), t);
						final Ink.Region reg = regionOf(view, r);
						assertEquals(what + " " + r.name + " is 40 px tall", Ink.GRID_SQUARE, reg.bounds.height * ZOOM, 1.0);
						assertEquals(what + " " + r.name + " starts on a grid line", 0, offGrid(view.getY() + t[0] * ZOOM), 1.0);
					}
					assertEquals(what + " the here line", 0, offGrid(view.getY() + view.listLayout().lineTop * ZOOM), 1.0);
				}
			}
		}
	}

	// ---- g3

	@Test
	public void g3EveryShortLineAndEveryNameIsOneLineAt175()
	{
		for (int boats : new int[]{3, 5})
		{
			final PanelModel m = model(boats);
			final Ink ink = ink(225, ZOOM);
			for (boolean all : new boolean[]{false, true})
			{
				for (PanelModel.BoatView v : m.boats)
				{
					for (Recommend.Row r : rows(v, all))
					{
						final BuildList.Fitted line = BuildList.lineFor(ink, r, ink.width);
						assertEquals(v.boat.name + " " + r.name + ": " + line.lines, 1, line.lines.size());
						assertEquals(r.name, 1, BuildList.named(ink, r.name, BuildList.NAME, BuildList.wordsRoom(ink, ink.width)).lines.size());
					}
				}
			}
		}
	}

	// ---- g4

	/** The room, in layout units, that exactly holds {@code text} at the smallest type a short line steps down to. */
	private static int roomFor(Ink ink, String text)
	{
		final Font base = Ink.ui(BuildList.SHORT, false, 0f);
		return ink.textWidth(base.deriveFont(base.getSize2D() - BuildList.STEP_DOWN), text);
	}

	@Test
	public void g4ASentenceTakesTheFirstOfItsShorterFormsThatFits()
	{
		final Ink ink = ink(225, ZOOM);
		final String cargo = "90 → 120 cargo slots (+30)";
		assertEquals("a line that fits is left whole", cargo, BuildList.shortFor(ink, row("a", cargo), 400).text);
		final BuildList.Fitted noBracket = BuildList.shortFor(ink, row("a", cargo), roomFor(ink, "90 → 120 cargo slots"));
		assertEquals("90 → 120 cargo slots", noBracket.text);
		assertEquals(1, noBracket.lines.size());

		final String hook = "higher salvage success chance (rate not published)";
		assertEquals(hook, BuildList.shortFor(ink, row("a", hook), 400).text);
		final BuildList.Fitted brief = BuildList.shortFor(ink, row("a", hook), roomFor(ink, "better salvage odds"));
		assertEquals("better salvage odds", brief.text);
		assertEquals(1, brief.lines.size());

		final String rapids = "rapids Strong → Powerful · crystallised helm takes 66% damage · immune to tangled kelp";
		assertEquals(rapids, BuildList.shortFor(ink, row("a", rapids), 600).text);
		final BuildList.Fitted arrow = BuildList.shortFor(ink, row("a", rapids), roomFor(ink, "rapids → Powerful"));
		assertEquals("rapids → Powerful", arrow.text);
		assertEquals(1, arrow.lines.size());
		assertEquals("clauses go before the arrow is shortened", "rapids Strong → Powerful",
			BuildList.shortFor(ink, row("a", rapids), roomFor(ink, "rapids Strong → Powerful")).text);
	}

	@Test
	public void g4bTheBriefWordingsAreTheListsOwnAndTheOpenedRowKeepsTheSentence()
	{
		assertEquals("better salvage odds", Wording.brief("higher salvage success chance"));
		assertEquals("more offcuts per tick", Wording.brief("cuts more offcuts per tick"));
		assertEquals("crew repairs at sea", Wording.brief("crew repair the boat with repair kits from the cargo hold"));
		assertEquals("finds trawling shoals", Wording.brief("locate trawling shoals"));
		assertEquals("passive ale effect", Wording.brief("passive boat effect from its ale"));
		assertEquals("holds position", Wording.brief("stop and hold position"));
		assertEquals("Teleport to Boat", Wording.brief("also Teleport to Boat"));
		assertEquals("saves 60% of shots", Wording.brief("60% of fired cannonballs come back"));
		assertEquals("no stat change", Wording.brief(Wording.NO_CHANGE));
		assertEquals("only a whole sentence has a brief form", null, Wording.brief("higher salvage success chance (rate not published)"));
	}

	// ---- g5

	@Test
	public void g5AnOptionalRowsNameIsGreyAndNothingSaysOptionalInTheShortLine()
	{
		final PanelModel m = model(3);
		final PanelModel.BoatView skiff = m.boats.stream().filter(v -> v.boat.type == Boat.SKIFF).findFirst().orElseThrow(AssertionError::new);
		final Recommend.Row optional = skiff.allRoad.openable().stream().filter(r -> r.optional).findFirst().orElseThrow(AssertionError::new);
		final Recommend.Row plain = skiff.allRoad.now.stream().filter(r -> !r.optional).findFirst().orElseThrow(AssertionError::new);
		for (boolean all : new boolean[]{false, true})
		{
			final Ink ink = ink(225, ZOOM);
			ink.listAll = all;
			ink.builtOpen = true;
			BuildList.paint(ink, m, skiff, 0, ink.width);
			assertEquals("the key line is in All only", all, ink.spoken.contains("grey names: optional extras"));
			for (String s : ink.spoken)
			{
				assertFalse(s, s.startsWith("optional"));
			}
			if (all)
			{
				final int at = ink.spoken.indexOf(optional.name);
				assertTrue(optional.name + " is drawn", at >= 0);
				assertEquals(BuildList.OPTIONAL_INK, ink.inks.get(at));
				assertEquals("a row that is suggested keeps its white", Ink.WHITE, ink.inks.get(ink.spoken.indexOf(plain.name)));
			}
		}
	}

	// ---- g6

	@Test
	public void g6ABuiltRowHasATickOnTheRoadLineAndNoWordBuilt()
	{
		final PanelModel m = model(3);
		for (PanelModel.BoatView v : m.boats)
		{
			final Ink ink = ink(225, ZOOM);
			ink.builtOpen = true;
			BuildList.paint(ink, m, v, 0, ink.width);
			assertFalse("no \"built\" at the right", ink.spoken.contains("built"));
			final float lx = (31f + 3.5f) / 1.5f * ink.gutter();
			int ticks = 0;
			for (int i = 0; i < ink.spoken.size(); i++)
			{
				if (ink.spoken.get(i).equals("✓"))
				{
					ticks++;
					final float centre = ink.starts.get(i) + Ink.width(ink.g, ink.fonts.get(i), "✓") / 2f;
					assertEquals("the tick is on the road line", lx, centre, 0.6f);
					assertEquals(Ink.LINE_DIM, ink.inks.get(i));
				}
			}
			assertEquals(v.boat.name, v.road.built.size(), ticks);
		}
	}

	// ---- g7

	@Test
	public void g7At200NothingIsCutAndARowThatWrapsIsTwoSquaresStillOnAGridLine()
	{
		final PanelModel m = model(3);
		final Window w = new Window(m);
		w.panel.setTextSize(200);
		w.layout();
		int two = 0;
		for (boolean all : new boolean[]{false, true})
		{
			for (int b = 0; b < m.boats.size(); b++)
			{
				w.show(b, all);
				final ShipwrightView view = w.view();
				for (Recommend.Row r : rows(m.boats.get(b), all))
				{
					final float[] t = view.listLayout().tops.get(r.id());
					final Ink.Region reg = regionOf(view, r);
					final double squares = reg.bounds.height * 2.0 / Ink.GRID_SQUARE;
					assertTrue(r.name + " is one or two squares: " + squares, Math.abs(squares - 1) < 0.06 || Math.abs(squares - 2) < 0.06);
					two += squares > 1.5 ? 1 : 0;
					assertEquals(r.name + " starts on a grid line", 0, offGrid(view.getY() + t[0] * 2.0), 1.0);
				}
			}
		}
		assertTrue("some row needs two squares at 200 %", two > 0);
	}

	// ---- g8

	@Test
	public void g8ASpotOptionAndAStatStepAreOneSquareOnAGridLine()
	{
		final PanelModel m = model(3);
		int options = 0;
		int steps = 0;
		for (PanelModel.BoatView v : m.boats)
		{
			final List<Object[]> asks = new ArrayList<>();
			for (Map.Entry<Integer, List<Recommend.Row>> e : v.spotRows.entrySet())
			{
				asks.add(new Object[]{e.getKey(), null});
			}
			for (StatsBox.Cell c : StatsBox.cells(v))
			{
				asks.add(new Object[]{-1, c.kind});
			}
			for (Object[] ask : asks)
			{
				final Ink ink = ink(225, ZOOM);
				ink.gridTop = 137;
				ink.answerSpot = (Integer) ask[0];
				ink.pinnedStat = (Stats.Kind) ask[1];
				BuildList.paint(ink, m, v, 9, ink.width);
				for (Ink.Region g : ink.regions)
				{
					if (g.click != null && g.bounds.x == 1 && g.bounds.width > 100 && !g.wiki.isEmpty())
					{
						assertEquals(v.boat.name + " " + g.wiki, Ink.GRID_SQUARE, g.bounds.height * ZOOM, 1.0);
						assertEquals(v.boat.name + " " + g.wiki + " starts on a grid line", 0,
							offGrid(137 + g.bounds.y * ZOOM), 1.0);
						options += (Integer) ask[0] >= 0 ? 1 : 0;
						steps += (Integer) ask[0] >= 0 ? 0 : 1;
					}
				}
			}
		}
		assertTrue("options were checked", options > 0);
		assertTrue("steps were checked", steps > 0);
	}
}
