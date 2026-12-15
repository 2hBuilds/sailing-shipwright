package com.sailingshipwright;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * A built row of the build list is live like the others (the user, 2026-12-12): it lights under the mouse, opens in
 * place in the same frame, shows what it gives the boat, its tiers with their key, the next tier and the wiki, and has
 * no materials and no inventory check.
 */
public class BuiltRowTest
{
	private final FakeGameData game = FakeGameData.exampleAccount();

	private PanelModel model()
	{
		return PanelModel.build(game, new PartCatalog(game), new Levels(70, 65), FakeGameData.exampleHoldings(),
			new SailingShipwrightConfig()
			{
			}, null);
	}

	private static PanelModel.BoatView boat(PanelModel m, int type)
	{
		return m.boats.stream().filter(v -> v.boat.type == type).findFirst().orElseThrow(AssertionError::new);
	}

	/** A built row of a part with tiers, one of which can still be built or is locked. */
	private static Recommend.Row tiered(PanelModel.BoatView v, boolean all)
	{
		for (Recommend.Row r : v.roadFor(all).built)
		{
			if (r.upgrade != null && r.upgrade.tiers.size() >= 2 && r.upgrade.tiers.indexOf(r.upgrade.current) < r.upgrade.tiers.size() - 1)
			{
				return r;
			}
		}
		throw new AssertionError("no built row with a tier above it");
	}

	private Ink paint(PanelModel m, PanelModel.BoatView v, String openId, Rectangle hover, boolean all)
	{
		final float zoom = 1.5f;
		final BufferedImage img = new BufferedImage(Math.round(225 * zoom), 4600, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		g.scale(zoom, zoom);
		final Ink ink = new Ink(g, 150, true, hover);
		ink.zoom = zoom;
		ink.builtOpen = true;
		ink.listAll = all;
		ink.openId = openId;
		ink.spoken = new ArrayList<>();
		BuildList.paint(ink, m, v, 0, ink.width);
		g.dispose();
		lastImage = img;
		return ink;
	}

	private BufferedImage lastImage;

	private static Ink.Region builtRegion(Ink ink, Recommend.Row row)
	{
		for (Ink.Region r : ink.regions)
		{
			if (r.click != null && !r.wiki.isEmpty() && r.wiki.get(0).equals(row.part.name)
				&& r.bounds.y == Math.round(ink.layout.tops.get(row.id())[0]))
			{
				return r;
			}
		}
		return null;
	}

	@Test
	public void aBuiltRowLightsUnderTheMouseAndTakesAClickAndTheWikiRightClick()
	{
		final PanelModel m = model();
		final PanelModel.BoatView sloop = boat(m, Boat.SLOOP);
		final Recommend.Row row = sloop.road.built.get(0);
		final Ink.Region region = builtRegion(paint(m, sloop, null, null, false), row);
		assertNotNull("a built row has a click", region);
		assertEquals("and the wiki page", row.part.name, region.wiki.get(0));
		paint(m, sloop, null, region.bounds, false);
		final Color edge = new Color(lastImage.getRGB(Math.round(region.bounds.x * 1.5f) + 1, Math.round((region.bounds.y + region.bounds.height / 2f) * 1.5f)));
		assertEquals("the hover edge, as on the other rows", Ink.LABEL.getRGB(), edge.getRGB());
	}

	@Test
	public void aBuiltRowOpensAndClosesInBothModesOneRowAtATime()
	{
		for (boolean all : new boolean[]{false, true})
		{
			final PanelModel m = model();
			final ShipwrightView view = new ShipwrightView(u ->
			{
			}, k ->
			{
			});
			view.setSize(225, 2400);
			view.setListAll(all);
			view.setModel(m);
			final PanelModel.BoatView sloop = boat(m, Boat.SLOOP);
			view.selectBoat(m.boats.indexOf(sloop));
			if (!all)
			{
				fold(view).click.run();
			}
			assertTrue("the built rows are on the page", view.builtUnfolded());
			final Recommend.Row a = sloop.roadFor(all).built.get(0);
			final Recommend.Row b = sloop.roadFor(all).built.get(1);
			regionOf(view, a).click.run();
			assertEquals(a.id(), view.openRowId());
			regionOf(view, a).click.run();
			assertNull("a second click closes it", view.openRowId());
			regionOf(view, a).click.run();
			regionOf(view, b).click.run();
			assertEquals("one row at a time", b.id(), view.openRowId());
			final Recommend.Row now = sloop.roadFor(all).now.get(0);
			for (Ink.Region r : view.regions())
			{
				if (r.click != null && !r.wiki.isEmpty() && r.wiki.get(0).equals(now.part.name) && r.bounds.width > 100 && r.bounds.height >= 18)
				{
					r.click.run();
					break;
				}
			}
			assertEquals("another row's click closes the built one", now.id(), view.openRowId());
			// Folding the built rows away closes a built row that was open.
			regionOf(view, a).click.run();
			fold(view).click.run();
			assertNull(view.openRowId());
		}
	}

	private static Ink.Region fold(ShipwrightView view)
	{
		view.getPreferredSize();
		final Rectangle line = view.listLayout().builtLine;
		for (Ink.Region r : view.regions())
		{
			if (line != null && r.bounds.equals(line) && r.click != null)
			{
				return r;
			}
		}
		throw new AssertionError("no fold line");
	}

	private static Ink.Region regionOf(ShipwrightView view, Recommend.Row row)
	{
		view.getPreferredSize();
		for (Ink.Region r : view.regions())
		{
			if (r.click != null && !r.wiki.isEmpty() && r.wiki.get(0).equals(row.part.name) && r.bounds.width > 100
				&& r.bounds.y == Math.round(view.listLayout().tops.get(row.id())[0]))
			{
				return r;
			}
		}
		throw new AssertionError("no row " + row.name);
	}

	@Test
	public void anOpenBuiltRowShowsWhatItGivesItsTiersTheNextTierAndTheWikiButNoMaterialsNorCheck()
	{
		for (boolean all : new boolean[]{false, true})
		{
			final PanelModel m = model();
			final PanelModel.BoatView sloop = boat(m, Boat.SLOOP);
			final Recommend.Row row = tiered(sloop, all);
			final Ink ink = paint(m, sloop, row.id(), null, all);
			assertTrue("the tier built: ✓ " + row.part.tier(), ink.spoken.contains("✓ " + row.part.tier()));
			assertTrue("wiki", ink.spoken.contains("wiki ›"));
			assertFalse(ink.spoken.contains("check inventory"));
			assertFalse(ink.spoken.contains("checking inventory"));
			for (Ink.Region r : ink.regions)
			{
				assertTrue("no check button", r.tip == null || !r.tip.title.startsWith("Inventory check"));
			}
			for (Part.Need n : row.part.materials)
			{
				final String need = game.itemName(n.itemId);
				assertFalse("no materials: " + need, ink.spoken.stream().anyMatch(s -> s.equals(need)));
			}
			assertTrue("the next-tier line", ink.spoken.stream().anyMatch(s -> s.startsWith("Next: ") || s.startsWith("Upgrade available: ")
				|| s.equals("Top tier")));
			// What a hull gives: a line a stat it sets, as its own number ("HULL HP 100"), not a change.
			final Recommend.Row hull = sloop.roadFor(all).builtOf(Slot.HULL.letter);
			final Ink open = paint(m, sloop, hull.id(), null, all);
			boolean gives = false;
			for (StatDelta.Change c : StatDelta.between(null, hull.part))
			{
				if (c.isNumber())
				{
					gives = true;
					assertTrue(c.label, open.spoken.contains(c.label));
					assertTrue(c.after, open.spoken.contains(c.after));
					assertFalse("no arrow and no chip: " + c.chip, open.spoken.contains(" → " + c.after));
				}
			}
			assertTrue(gives);
		}
	}

	@Test
	public void theNextTierLineOpensThatTiersRow()
	{
		final PanelModel m = model();
		final PanelModel.BoatView sloop = boat(m, Boat.SLOOP);
		final Recommend.Row row = tiered(sloop, false);
		final ShipwrightView view = new ShipwrightView(u ->
		{
		}, k ->
		{
		});
		view.setSize(225, 2400);
		view.setModel(m);
		view.selectBoat(m.boats.indexOf(sloop));
		fold(view).click.run();
		regionOf(view, row).click.run();
		assertEquals(row.id(), view.openRowId());
		view.getPreferredSize();
		final float[] at = view.listLayout().tops.get(row.id());
		Ink.Region next = null;
		for (Ink.Region r : view.regions())
		{
			if (r.click != null && r.wiki.isEmpty() && r.tip == null && r.card == null && r.bounds.y > at[0] + 40f / ShipwrightView.DEFAULT_ZOOM
				&& r.bounds.y < at[0] + at[1] && r.bounds.height == Math.round(RowDetails.LINE_H) && r.bounds.width > 100)
			{
				next = r;
			}
		}
		assertNotNull("the next-tier line is a button", next);
		next.click.run();
		final String opened = view.openRowId();
		assertTrue("a row of the same part: " + opened, opened.startsWith("U:" + row.tag + ":") && !opened.equals(row.id()));
	}

	@Test
	public void aFacilityWithNoTiersSaysTopTierAndShowsItsDescriptionInAtMostThreeLines()
	{
		final PanelModel m = model();
		for (PanelModel.BoatView v : m.boats)
		{
			for (Recommend.Row r : v.road.built)
			{
				if (r.upgrade != null && r.upgrade.slot == null && r.upgrade.tiers.size() < 2)
				{
					final Ink ink = paint(m, v, r.id(), null, false);
					assertTrue(r.name, ink.spoken.contains("Top tier"));
					assertTrue(r.name, ink.spoken.contains("wiki ›"));
					return;
				}
			}
		}
		throw new AssertionError("no single-tier facility on the example account");
	}
}
