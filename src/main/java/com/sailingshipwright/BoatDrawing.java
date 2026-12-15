package com.sailingshipwright;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * The drawing: a side elevation over a top-down plan, callouts A-E, and the numbered hotspots (solid = built, dashed =
 * free, green ring = an upgrade can be built). Ported from the design pictures' SVG drawings (docs/design/html: sloop in
 * 1-base, skiff in 5-skiff, raft in 6-raft), drawn in their 210 px wide coordinates and scaled to the panel. A part
 * is drawn amber when selected, red when its next tier is locked. Hotspots are placed from their tiles in the game's
 * boat template (SailingBoat COL_HOTSPOT element 0), the bow at the end of the cargo-hold-only spot.
 */
final class BoatDrawing
{
	private static final float VIEW = 210f;

	/** One boat type's drawing in SVG coordinates. */
	private static final class Sheet
	{
		float sideTitleY;
		float planTitleY;
		float bowY;
		float water;
		Shape[] sails;
		Line2D mast;
		Line2D boom;
		float mastWidth;
		float[] helmSide;
		Shape hull;
		Shape hullInner;
		Rectangle2D cargoSide;
		Shape keel;
		Shape plan;
		Shape planInner;
		Line2D centre;
		float[] helmPlan;
		float[] mastPlan;
		Line2D planBoom;
		/** Where hotspots go: stern x, bow x, port y, starboard y. */
		float[] spots;
		float topRow;
		float midRow;
		/** Leaders for A, B, C, D, E: from x, y to x, y (null: none). */
		float[][] leaders;
		float legend;
		String length;
		String beam;
		/** Length line x0, x1, y; beam line y0, y1, x. */
		float[] dims;
		Line2D[] tiles;
		Shape lashings;
	}

	private static final Sheet SLOOP = sloop();
	private static final Sheet SKIFF = skiff();
	private static final Sheet RAFT = raft();

	private BoatDrawing()
	{
	}

	private static Path2D path()
	{
		return new Path2D.Float();
	}

	private static Sheet sloop()
	{
		final Sheet s = new Sheet();
		s.sideTitleY = 31;
		s.planTitleY = 214;
		s.bowY = 31;
		s.water = 86;
		final Path2D a = path();
		a.moveTo(114, 22);
		a.quadTo(92, 44, 62, 60);
		a.lineTo(114, 57);
		a.closePath();
		final Path2D b = path();
		b.moveTo(115, 25);
		b.lineTo(186, 58);
		b.lineTo(119, 60);
		b.closePath();
		s.sails = new Shape[]{a, b};
		s.mast = new Line2D.Float(114, 19, 114, 68);
		s.mastWidth = 1.6f;
		s.boom = new Line2D.Float(114, 58, 60, 61);
		s.helmSide = new float[]{30, 55, 5.6f, 62, 68};
		final Path2D hull = path();
		hull.moveTo(14, 66);
		hull.quadTo(110, 73, 200, 58);
		hull.quadTo(195, 84, 176, 94);
		hull.lineTo(46, 96);
		hull.quadTo(24, 94, 14, 66);
		hull.closePath();
		s.hull = hull;
		final Path2D inner = path();
		inner.moveTo(17, 71);
		inner.quadTo(110, 78, 195, 64);
		s.hullInner = inner;
		s.cargoSide = new Rectangle2D.Float(70, 74, 28, 15);
		final Path2D keel = path();
		keel.moveTo(58, 96);
		keel.lineTo(66, 103);
		keel.lineTo(154, 103);
		keel.lineTo(163, 95);
		s.keel = keel;
		final float d = 96;
		final Path2D plan = path();
		plan.moveTo(12, d + 32);
		plan.lineTo(126, d + 29);
		plan.curveTo(166, d + 30, 191, d + 46, 205, d + 69);
		plan.curveTo(191, d + 92, 166, d + 108, 126, d + 109);
		plan.lineTo(12, d + 106);
		plan.curveTo(8, d + 86, 8, d + 52, 12, d + 32);
		plan.closePath();
		s.plan = plan;
		final Path2D pi = path();
		pi.moveTo(17, d + 37);
		pi.lineTo(126, d + 34);
		pi.curveTo(161, d + 35, 183, d + 49, 196, d + 69);
		pi.curveTo(183, d + 89, 161, d + 103, 126, d + 104);
		pi.lineTo(17, d + 101);
		pi.curveTo(14, d + 84, 14, d + 54, 17, d + 37);
		pi.closePath();
		s.planInner = pi;
		s.centre = new Line2D.Float(13, d + 69, 203, d + 69);
		s.helmPlan = new float[]{25, d + 69, 5.5f};
		s.mastPlan = new float[]{118, d + 69, 4.2f};
		s.planBoom = new Line2D.Float(118, d + 69, 95, d + 81);
		s.spots = new float[]{42, 184, d + 47, d + 91};
		s.topRow = 2;
		s.midRow = 110;
		s.leaders = new float[][]{{22, 15, 19, 64.5f}, {131, 15, 115.5f, 30.5f}, {178, 110, 149.5f, 103.5f},
			{14, 110, 28.3f, 61.5f}, {84, 110, 84, 89.5f}};
		s.legend = 221;
		return s;
	}

	private static Sheet skiff()
	{
		final Sheet s = new Sheet();
		s.sideTitleY = 40;
		s.planTitleY = 196;
		s.bowY = 28;
		s.water = 76;
		final Path2D a = path();
		a.moveTo(112, 20);
		a.quadTo(98, 38, 76, 55);
		a.lineTo(112, 53);
		a.closePath();
		final Path2D b = path();
		b.moveTo(113, 23);
		b.lineTo(166, 52);
		b.lineTo(116, 55);
		b.closePath();
		s.sails = new Shape[]{a, b};
		s.mast = new Line2D.Float(112, 17, 112, 63);
		s.mastWidth = 1.5f;
		s.boom = new Line2D.Float(112, 54, 74, 57);
		s.helmSide = new float[]{40, 46, 5, 52, 61};
		final Path2D hull = path();
		hull.moveTo(30, 60);
		hull.quadTo(110, 66, 190, 52);
		hull.quadTo(184, 74, 168, 82);
		hull.lineTo(52, 84);
		hull.quadTo(36, 82, 30, 60);
		hull.closePath();
		s.hull = hull;
		final Path2D inner = path();
		inner.moveTo(33, 65);
		inner.quadTo(110, 71, 185, 58);
		s.hullInner = inner;
		s.cargoSide = new Rectangle2D.Float(54, 67, 24, 12);
		final Path2D keel = path();
		keel.moveTo(66, 84);
		keel.lineTo(72, 91);
		keel.lineTo(146, 91);
		keel.lineTo(152, 83);
		s.keel = keel;
		final Path2D plan = path();
		plan.moveTo(32, 123);
		plan.lineTo(150, 122);
		plan.curveTo(168, 123, 182, 136, 190, 152);
		plan.curveTo(182, 168, 168, 181, 150, 182);
		plan.lineTo(32, 181);
		plan.curveTo(28, 168, 28, 136, 32, 123);
		plan.closePath();
		s.plan = plan;
		final Path2D pi = path();
		pi.moveTo(36, 127);
		pi.lineTo(150, 126);
		pi.curveTo(165, 127, 177, 139, 184, 152);
		pi.curveTo(177, 165, 165, 177, 150, 178);
		pi.lineTo(36, 177);
		pi.curveTo(33, 166, 33, 138, 36, 127);
		pi.closePath();
		s.planInner = pi;
		s.centre = new Line2D.Float(31, 152, 188, 152);
		s.helmPlan = new float[]{42, 152, 5.2f};
		s.mastPlan = new float[]{110, 152, 4.2f};
		s.spots = new float[]{62, 170, 135, 169};
		s.topRow = 3;
		s.midRow = 98;
		s.leaders = new float[][]{{26, 15, 33.3f, 62.5f}, {120, 15, 104.5f, 31.5f}, {162, 98, 141.5f, 90.8f},
			{48, 98, 40.8f, 61.5f}, {76, 98, 67.8f, 79.6f}};
		s.legend = 202;
		s.length = "5 TILES";
		s.beam = "2";
		s.dims = new float[]{30, 180, 191, 122, 182, 199};
		s.tiles = new Line2D[]{new Line2D.Float(60, 123, 60, 181), new Line2D.Float(90, 122, 90, 182),
			new Line2D.Float(120, 122, 120, 182), new Line2D.Float(150, 122, 150, 182)};
		return s;
	}

	private static Sheet raft()
	{
		final Sheet s = new Sheet();
		s.sideTitleY = 31;
		s.planTitleY = 113;
		s.bowY = 31;
		s.water = 68;
		final Path2D sail = path();
		sail.moveTo(92, 27.5);
		sail.lineTo(118, 27.5);
		sail.quadTo(121.5, 41, 118, 54);
		sail.lineTo(92, 54);
		sail.quadTo(95.5, 41, 92, 27.5);
		sail.closePath();
		s.sails = new Shape[]{sail};
		s.mast = new Line2D.Float(105, 21, 105, 62);
		s.mastWidth = 1.6f;
		s.boom = new Line2D.Float(89, 27, 121, 27);
		s.helmSide = new float[]{68, 50, 5, 56, 62};
		s.hull = new RoundRectangle2D.Float(60, 62, 90, 9, 9, 9);
		s.hullInner = new Line2D.Float(64, 66.5f, 146, 66.5f);
		s.cargoSide = new Rectangle2D.Float(122, 50, 16, 12);
		final float d = 104;
		s.plan = new Rectangle2D.Float(60, d + 8, 90, 30);
		final Path2D planks = path();
		for (float y : new float[]{14, 20, 26, 32})
		{
			planks.moveTo(61, d + y);
			planks.lineTo(149, d + y);
		}
		s.planInner = planks;
		final Path2D lashings = path();
		for (float x : new float[]{74, 89, 121, 136})
		{
			lashings.moveTo(x, 62);
			lashings.lineTo(x, 71);
		}
		s.lashings = lashings;
		s.helmPlan = new float[]{69, d + 23, 5.2f};
		s.mastPlan = new float[]{105, d + 23, 4.2f};
		s.spots = new float[]{130, 130, d + 23, d + 23};
		s.topRow = 2;
		s.midRow = 82;
		s.leaders = new float[][]{{22, 15, 58.4f, 63.5f}, {131, 15, 118.5f, 30.5f}, null, {63, 15, 66.6f, 44.6f},
			{108, 82, 126.4f, 60.6f}};
		s.legend = 163;
		s.length = "3 TILES";
		s.beam = "1";
		s.dims = new float[]{60, 150, d + 48, d + 8, d + 38, 50};
		s.tiles = new Line2D[]{new Line2D.Float(90, d + 9, 90, d + 37), new Line2D.Float(120, d + 9, 120, d + 37)};
		return s;
	}

	/**
	 * Where a hotspot sits: {length 0 = stern .. 1 = bow, side 0 = port .. 1 = starboard}, from its tile in the
	 * boat's template. The bow is the end nearest the cargo-hold-only spot (the wiki puts the hold at the front; the
	 * live skiff's hold is at its low-y end, 2026-12-03). Facing the bow, starboard is on the right.
	 */
	static double[] place(Boat boat, Boat.Hotspot h)
	{
		int minX = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE;
		int minY = Integer.MAX_VALUE;
		int maxY = Integer.MIN_VALUE;
		for (Boat.Hotspot o : boat.hotspots)
		{
			if (o.coord < 0)
			{
				continue;
			}
			minX = Math.min(minX, o.tileX());
			maxX = Math.max(maxX, o.tileX());
			minY = Math.min(minY, o.tileY());
			maxY = Math.max(maxY, o.tileY());
		}
		if (h.coord < 0 || minY == Integer.MAX_VALUE)
		{
			// No tiles: front to back in index order, alternating sides.
			final int n = Math.max(1, boat.hotspots.size() - 1);
			return new double[]{1 - h.index / (double) n, h.index % 2 == 0 ? 0.25 : 0.75};
		}
		final Boat.Hotspot cargo = cargoOnly(boat);
		final boolean bowAtLowY = cargo == null || cargo.coord < 0 || cargo.tileY() <= (minY + maxY) / 2.0;
		final double length = maxY == minY ? 0.5 : (h.tileY() - minY) / (double) (maxY - minY);
		final double along = bowAtLowY ? 1 - length : length;
		final double side = maxX == minX ? 0.5 : (h.tileX() - minX) / (double) (maxX - minX);
		// Facing south (bow at low y) starboard is west, the low x; facing north it is east, the high x.
		return new double[]{along, bowAtLowY ? 1 - side : side};
	}

	private static Boat.Hotspot cargoOnly(Boat boat)
	{
		for (Boat.Hotspot h : boat.hotspots)
		{
			if (!h.options.isEmpty() && h.options.stream().allMatch(p -> Families.CARGO.equals(p.family())))
			{
				return h;
			}
		}
		return null;
	}

	/** Draws the drawing from {@code top}; returns the y under it. */
	static int paint(Ink ink, PanelModel model, PanelModel.BoatView view, String selected, Consumer<String> select, int x0,
		int top, int w)
	{
		return draw(ink, model, view, view.boat.type, selected, select, x0, top, w);
	}

	/** How much of its ink the blank drawing keeps (it is a backdrop, not something to read states from). */
	private static final float BLANK_ALPHA = 0.58f;

	/**
	 * Draws a boat of {@code boatType} with nothing built and nothing lit, faint: the parts' outlines and labels only. It
	 * has no states, no hotspot numbers (those come from the game's template for a boat you own), and no click, tip or
	 * card. Returns the y under it.
	 */
	static int paintBlank(Ink ink, int boatType, int x0, int top, int w)
	{
		return draw(ink, null, null, boatType, "", null, x0, top, w);
	}

	/** The drawing itself; with no view it is the blank, faint one. */
	private static int draw(Ink ink, PanelModel model, PanelModel.BoatView view, int boatType, String selected,
		Consumer<String> select, int x0, int top, int w)
	{
		final boolean blank = view == null;
		final Boat boat = blank ? null : view.boat;
		final boolean raft = boatType == Boat.RAFT;
		final Sheet s = raft ? RAFT : boatType == Boat.SKIFF ? SKIFF : SLOOP;
		final float k = w / VIEW;
		final Graphics2D g = ink.paint ? (Graphics2D) ink.g.create() : null;
		if (g != null)
		{
			g.translate(x0, top);
			g.scale(k, k);
			if (blank)
			{
				g.setComposite(java.awt.AlphaComposite.SrcOver.derive(BLANK_ALPHA));
			}
		}
		final Pen p = new Pen(g, ink, x0, top, k);
		final Boat.Hotspot cargoSpot = blank ? null : boat.cargoHotspot();
		// View titles and the water line.
		final Font title = Ink.ui(7.5f, false, 1f);
		p.text("SIDE", title, Ink.LINE_DIM, 4, s.sideTitleY);
		p.text("PLAN", title, Ink.LINE_DIM, 4, s.planTitleY);
		p.text("BOW▸", title, Ink.LINE_DIM, 186, s.bowY);
		p.stroke(new Line2D.Float(4, s.water, 206, s.water), Ink.WATER, dashed(0.8f, 6, 2, 1.5f, 2));
		p.text("WL", Ink.ui(6f, false, 0.5f), Ink.WATER, 196, s.water + 8);

		final Look hullLook = look(view, Slot.HULL.letter, selected);
		final Look sailLook = look(view, Slot.SAILS.letter, selected);
		final Look keelLook = look(view, Slot.KEEL.letter, selected);
		final Look helmLook = look(view, Slot.HELM.letter, selected);
		final Look cargoLook = look(view, "E", selected);

		// Sails, mast, boom.
		for (int i = 0; i < s.sails.length; i++)
		{
			p.fill(s.sails[i], sailLook.selected ? new Color(255, 201, 74, 30) : new Color(207, 233, 255, i == 0 ? 26 : 15));
			p.stroke(s.sails[i], i == 0 || sailLook.selected ? sailLook.colour : Ink.LINE_DIM,
				new BasicStroke(sailLook.selected ? 1.6f : i == 0 ? 1f : 0.9f));
		}
		p.stroke(s.mast, sailLook.colour, new BasicStroke(s.mastWidth));
		p.stroke(s.boom, sailLook.colour, new BasicStroke(1.2f));

		// Helm at the stern.
		p.stroke(new Line2D.Float(s.helmSide[0], s.helmSide[3], s.helmSide[0], s.helmSide[4]), helmLook.colour, new BasicStroke(1.2f));
		wheel(p, s.helmSide[0], s.helmSide[1], s.helmSide[2], helmLook.colour);

		// Hull.
		p.fill(s.hull, hullLook.selected ? new Color(255, 201, 74, 28) : new Color(207, 233, 255, 18));
		p.stroke(s.hull, hullLook.colour, new BasicStroke(hullLook.selected ? 1.9f : 1.4f));
		p.stroke(s.hullInner, hullLook.selected ? Ink.AMBER : Ink.LINE_DIM, dashed(0.7f, 3, 2));
		if (s.lashings != null)
		{
			p.stroke(s.lashings, hullLook.colour, new BasicStroke(0.8f));
		}
		if (hullLook.selected)
		{
			grips(p, s.hull.getBounds2D());
		}

		// Cargo hold in the hull, keel below it.
		if (cargoSpot != null || blank)
		{
			hatch(p, s.cargoSide, cargoLook);
		}
		if (!raft)
		{
			p.fill(s.keel, keelLook.selected ? new Color(255, 201, 74, 30) : new Color(207, 233, 255, 20));
			p.stroke(s.keel, keelLook.colour, new BasicStroke(keelLook.selected ? 1.6f : 1.2f));
		}

		// Plan.
		if (s.tiles != null)
		{
			for (Line2D t : s.tiles)
			{
				p.stroke(t, raft ? Ink.WATER : new Color(0x6f, 0xa6, 0xd6, 190), raft ? dashed(0.8f, 2, 1.6f) : dashed(0.6f, 1.2f, 2));
			}
		}
		p.fill(s.plan, hullLook.selected ? new Color(255, 201, 74, 18) : new Color(207, 233, 255, 13));
		p.stroke(s.plan, hullLook.colour, new BasicStroke(hullLook.selected ? 1.9f : 1.4f));
		p.stroke(s.planInner, Ink.LINE_DIM, new BasicStroke(0.7f));
		if (s.centre != null)
		{
			p.stroke(s.centre, Ink.LINE_DIM, dashed(1f, 5, 3));
		}
		if (hullLook.selected)
		{
			grips(p, s.plan.getBounds2D());
		}
		if (s.dims != null)
		{
			dimensions(p, s, raft);
		}
		wheel(p, s.helmPlan[0], s.helmPlan[1], s.helmPlan[2], helmLook.colour);
		if (s.planBoom != null)
		{
			p.stroke(s.planBoom, sailLook.colour, new BasicStroke(1.1f));
		}
		final float mr = s.mastPlan[2];
		final Ellipse2D mast = new Ellipse2D.Float(s.mastPlan[0] - mr, s.mastPlan[1] - mr, 2 * mr, 2 * mr);
		p.fill(mast, Ink.SHEET);
		p.stroke(mast, sailLook.colour, new BasicStroke(1.3f));
		p.stroke(new Line2D.Float(s.mastPlan[0] - 3, s.mastPlan[1] - 3, s.mastPlan[0] + 3, s.mastPlan[1] + 3), sailLook.colour, new BasicStroke(0.8f));
		p.stroke(new Line2D.Float(s.mastPlan[0] + 3, s.mastPlan[1] - 3, s.mastPlan[0] - 3, s.mastPlan[1] + 3), sailLook.colour, new BasicStroke(0.8f));

		// The parts themselves can be clicked too (added first, so callouts and spots win where they overlap).
		final List<Object[]> parts = new ArrayList<>();
		parts.add(new Object[]{s.hull.getBounds2D(), Slot.HULL.letter});
		parts.add(new Object[]{union(s.sails), Slot.SAILS.letter});
		if (!raft)
		{
			parts.add(new Object[]{s.keel.getBounds2D(), Slot.KEEL.letter});
		}
		parts.add(new Object[]{new Rectangle2D.Float(s.helmSide[0] - 7, s.helmSide[1] - 7, 14, 16), Slot.HELM.letter});
		parts.add(new Object[]{s.cargoSide, "E"});
		for (Object[] c : blank ? Collections.<Object[]>emptyList() : parts)
		{
			final Upgrade u = find(view, (String) c[1]);
			if (u != null)
			{
				final Part part = u.current != null ? u.current : u.target;
				ink.region(p.screen((Rectangle2D) c[0]), () -> select.accept("U:" + c[1]), PartCard.wiki(model, part.name));
			}
		}

		// Hotspots.
		for (Boat.Hotspot h : blank ? Collections.<Boat.Hotspot>emptyList() : boat.hotspots)
		{
			final double[] at = place(boat, h);
			final float cx = (float) (s.spots[0] + (s.spots[1] - s.spots[0]) * at[0]);
			final float cy = (float) (s.spots[2] + (s.spots[3] - s.spots[2]) * at[1]);
			if (h == cargoSpot)
			{
				hatch(p, new Rectangle2D.Float(cx - 13, cy - 11, 26, 22), cargoLook);
			}
			spot(p, ink, model, view, h, cx, cy, selected, select);
		}

		// Leaders first (each starts under its callout), then the callouts.
		final Arrangement a = arrange(p, view, selected, s, raft, blank ? !raft : boat.has(Slot.KEEL), blank || cargoSpot != null);
		final String[] letters = {Slot.HULL.letter, Slot.SAILS.letter, Slot.KEEL.letter, Slot.HELM.letter, "E"};
		for (int i = 0; i < letters.length; i++)
		{
			if (s.leaders[i] == null || (i == 4 && cargoSpot == null && !blank) || (!blank && find(view, letters[i]) == null))
			{
				continue;
			}
			final Look l = look(view, letters[i], selected);
			final float[] q = s.leaders[i];
			final Color c = l.selected ? Ink.AMBER : Ink.LINE;
			p.stroke(new Line2D.Float(q[0], q[1], q[2], q[3]), c, new BasicStroke(l.selected ? 1.1f : 0.8f));
			final float r = l.selected ? 1.9f : 1.6f;
			p.fill(new Ellipse2D.Float(q[2] - r, q[3] - r, 2 * r, 2 * r), c);
		}
		callout(p, ink, model, select, a.hull);
		callout(p, ink, model, select, a.mast);
		callout(p, ink, model, select, a.helm);
		if (a.cargo != null)
		{
			callout(p, ink, model, select, a.cargo);
		}
		if (raft)
		{
			p.stroke(new Rectangle2D.Float(152, s.midRow, 52, 12), Ink.WATER, dashed(0.9f, 2.5f, 1.8f));
			p.textCentre("C", Ink.mono(8.5f, true), Ink.WATER, 158, s.midRow + 9);
			p.text("NO KEEL", Ink.ui(8.2f, false, 0.5f), Ink.LINE_DIM, 166, s.midRow + 9);
		}
		else if (a.keel != null)
		{
			callout(p, ink, model, select, a.keel);
		}
		if (g != null)
		{
			g.dispose();
		}
		return top + Math.round(s.legend * k);
	}

	private static BasicStroke dashed(float width, float... dash)
	{
		return new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, dash, 0f);
	}

	/** The colour and state a part is drawn in. */
	private static final class Look
	{
		final Color colour;
		final boolean selected;
		final boolean locked;

		Look(Color colour, boolean selected, boolean locked)
		{
			this.colour = colour;
			this.selected = selected;
			this.locked = locked;
		}
	}

	private static Look look(PanelModel.BoatView view, String tag, String selected)
	{
		final Upgrade u = find(view, tag);
		final boolean sel = ("U:" + tag).equals(selected);
		final boolean locked = u != null && u.state == Upgrade.State.LOCKED;
		return new Look(sel ? Ink.AMBER : Ink.LINE, sel, locked);
	}

	private static Rectangle2D union(Shape[] shapes)
	{
		Rectangle2D r = shapes[0].getBounds2D();
		for (Shape s : shapes)
		{
			r = r.createUnion(s.getBounds2D());
		}
		return r;
	}

	/** One callout in the sheet's units: what it says, and where its one-line box sits (it is 14 high, 12 drawn unless selected). */
	private static final class Callout
	{
		final String letter;
		final String label;
		final Upgrade upgrade;
		final boolean sel;
		float x;
		final float y;
		float w;

		Callout(PanelModel.BoatView view, String selected, String letter, String label, float y)
		{
			this.letter = letter;
			this.label = label;
			this.upgrade = find(view, letter);
			this.sel = ("U:" + letter).equals(selected);
			this.y = y;
		}

		/** Sizes it: the selected one's label is set larger, in a wider box. */
		void size(Pen p)
		{
			w = sel ? 15 + p.width(Ink.ui(9.2f, true, 0.6f), label) + 6 : 14 + p.width(Ink.ui(8.2f, true, 0.5f), label) + 4;
		}

		float right()
		{
			return x + w;
		}
	}

	/** Every callout, once the rows have been laid out; null for a part the boat has not got. */
	private static final class Arrangement
	{
		Callout hull;
		Callout mast;
		Callout helm;
		Callout cargo;
		Callout keel;
	}

	/**
	 * The colour of a callout with a state, which fills its letter cell and draws its outline: green when something can be
	 * built, blue when what is built is the best your levels allow, grey at the top tier, amber for an empty slot that
	 * needs a level; null when the part has no upgrade at all.
	 */
	static Color stateColour(Upgrade u)
	{
		if (u == null)
		{
			return null;
		}
		switch (u.state)
		{
			case READY:
				return Ink.GREEN;
			case TOP:
				return Ink.TOP;
			default:
				return u.current == null ? Ink.AMBER : Ink.BEST;
		}
	}

	/** The dark of the letter on a state's colour. */
	static Color stateInk(Upgrade u)
	{
		final Color c = stateColour(u);
		return c == Ink.GREEN || c == Ink.AMBER ? Ink.AMBER_INK : Ink.NAVY_INK;
	}

	/** "Mast & sails" from "MAST & SAILS". */
	private static String sentence(String label)
	{
		return label.substring(0, 1) + label.substring(1).toLowerCase(java.util.Locale.ROOT);
	}

	/**
	 * What the mouse resting on a callout says: the state in a title and the part's tiers in one sentence, then, where the
	 * click opens something to look at, "Click to open it in the list."; null when the part has no upgrade. The card's
	 * hint line carries the click line.
	 */
	static HoverCard.Content tip(Upgrade u, String label, Levels levels)
	{
		if (u == null)
		{
			return null;
		}
		final String part = sentence(label);
		final String click = "Click to open it in the list.";
		final Part ahead = u.target != null ? u.target : u.next;
		final String built = u.current == null ? null : u.current.tier();
		switch (u.state)
		{
			case READY:
				return new HoverCard.Content("Upgrade available", null, "", Collections.emptyList(),
					part + ": " + (built == null ? "build " + u.target.tier() : built + " → " + u.target.tier()), click);
			case TOP:
				return new HoverCard.Content("Top tier built", null, "", Collections.emptyList(), part + ": " + built + ".",
					"Click to see it in the list.");
			default:
				if (built == null)
				{
					return new HoverCard.Content("Needs a level", null, "", Collections.emptyList(),
						part + ": " + ahead.tier() + " at " + Ladder.roadLevelWords(ahead, levels) + ".", "");
				}
				return new HoverCard.Content("Best for your level", null, "", Collections.emptyList(),
					part + ": " + built + ". Next: " + ahead.tier() + " at " + Ladder.roadLevelWords(ahead, levels) + ".", click);
		}
	}

	/**
	 * Lays out every callout on one line each: the top row has the hull at the left and the mast and sails at the right
	 * (the raft's helm after the hull), the lower row the helm at the left, the cargo hold after it and the keel at the
	 * right (the raft's cargo hold stands from 62, clear of its "no keel" mark).
	 */
	private static Arrangement arrange(Pen p, PanelModel.BoatView view, String selected, Sheet s, boolean raft, boolean keel,
		boolean cargo)
	{
		final Arrangement a = new Arrangement();
		a.hull = new Callout(view, selected, Slot.HULL.letter, "HULL", s.topRow);
		a.mast = new Callout(view, selected, Slot.SAILS.letter, "MAST & SAILS", s.topRow);
		a.helm = new Callout(view, selected, Slot.HELM.letter, "HELM", raft ? s.topRow : s.midRow);
		a.hull.size(p);
		a.mast.size(p);
		a.helm.size(p);
		a.hull.x = 2;
		a.mast.x = 207 - a.mast.w;
		float end = 62;
		if (raft)
		{
			a.helm.x = a.hull.right() + 6;
		}
		else
		{
			a.helm.x = 2;
			end = a.helm.right() + 4;
		}
		if (cargo)
		{
			a.cargo = new Callout(view, selected, "E", "CARGO HOLD", s.midRow);
			a.cargo.size(p);
			a.cargo.x = end;
			end = a.cargo.right() + 4;
		}
		if (keel && !raft)
		{
			a.keel = new Callout(view, selected, Slot.KEEL.letter, "KEEL", s.midRow);
			a.keel.size(p);
			a.keel.x = Math.max(end, 207 - a.keel.w);
		}
		return a;
	}

	/**
	 * Draws one callout: the letter and the label in one box. The box's outline and the letter's cell are filled in the
	 * state's colour (see {@link #stateColour}); the selected one is an amber band. The whole box is the click, the
	 * right-click wiki and, with a state, the tip's target.
	 */
	private static void callout(Pen p, Ink ink, PanelModel model, Consumer<String> select, Callout c)
	{
		final Upgrade u = c.upgrade;
		final float x = c.x;
		final float w = c.w;
		final float y = c.y;
		final Rectangle2D region = new Rectangle2D.Float(x, y, w, 14);
		if (ink.marked != null)
		{
			ink.marked.add(region);
		}
		if (c.sel)
		{
			p.fill(region, Ink.AMBER);
			p.fill(new Rectangle2D.Float(x + 2, y + 2, 10, 10), Ink.AMBER_INK);
			p.textCentre(c.letter, Ink.mono(8.5f, true), Ink.AMBER, x + 7, y + 10.3f);
			p.text(c.label, Ink.ui(9.2f, true, 0.6f), Ink.AMBER_INK, x + 15, y + 10.4f);
		}
		else
		{
			final float yy = y + 1;
			final Color state = stateColour(u);
			final Color edge = state != null ? state : u == null ? Ink.LINE : Ink.LABEL;
			final Rectangle2D box = new Rectangle2D.Float(x, yy, w, 12);
			p.fill(box, Ink.SHEET);
			if (state != null)
			{
				p.fill(new Rectangle2D.Float(x + 0.5f, yy + 0.5f, 10.5f, 11), state);
			}
			p.stroke(box, edge, new BasicStroke(1f));
			p.textCentre(c.letter, Ink.mono(8.5f, true), state != null ? stateInk(u) : edge, x + 6, yy + 9);
			p.stroke(new Line2D.Float(x + 11, yy, x + 11, yy + 12), edge, new BasicStroke(0.8f));
			p.text(c.label, Ink.ui(8.2f, true, 0.5f), Ink.WHITE, x + 14, yy + 9);
		}
		if (u != null)
		{
			final Part part = u.current != null ? u.current : u.target;
			ink.button(p.screen(region), () -> select.accept("U:" + c.letter),
				PartCard.wiki(model, part == null ? u.next.name : part.name), tip(u, c.label, model.levels));
		}
	}

	private static void spot(Pen p, Ink ink, PanelModel model, PanelModel.BoatView view, Boat.Hotspot h, float cx, float cy,
		String selected, Consumer<String> select)
	{
		final Upgrade u = forSpot(view, h.index);
		final String key = h.free() || u == null ? "S:" + h.index : "U:" + u.tag;
		final boolean sel = key.equals(selected) || ("S:" + h.index).equals(selected);
		final float r = 6.3f;
		final Ellipse2D circle = new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r);
		final String n = String.valueOf(h.number());
		final Font f = Ink.mono(n.length() > 1 ? 7.3f : 8f, true);
		if (h.free())
		{
			p.fill(circle, sel ? Ink.AMBER : Ink.SHEET);
			p.stroke(circle, sel ? Ink.AMBER_INK : Ink.LABEL, dashed(1f, 2, 1.4f));
			p.textCentre(n, f, sel ? Ink.AMBER_INK : Ink.LABEL, cx, cy + 2.8f);
		}
		else if (sel)
		{
			p.fill(circle, Ink.AMBER);
			p.stroke(circle, Ink.AMBER_INK, new BasicStroke(1f));
			p.textCentre(n, Ink.mono(8.5f, true), Ink.AMBER_INK, cx, cy + 2.9f);
		}
		else
		{
			p.fill(circle, Ink.TEXT);
			if (u != null && u.state == Upgrade.State.READY)
			{
				p.stroke(circle, Ink.GREEN, new BasicStroke(1.8f));
			}
			p.textCentre(n, f, Ink.SHEET, cx, cy + 2.8f);
		}
		final List<String> wiki = h.free() ? Collections.emptyList() : PartCard.wiki(model, h.built.name);
		ink.region(p.screen(new Rectangle2D.Float(cx - r - 1, cy - r - 1, 2 * r + 2, 2 * r + 2)), () -> select.accept(key), wiki);
	}

	private static void hatch(Pen p, Rectangle2D r, Look look)
	{
		p.hatchLines(r, look.selected ? Ink.AMBER : Ink.LINE_DIM, look.selected ? 0.9f : 0.8f);
		p.stroke(r, look.selected ? Ink.AMBER : Ink.LINE, new BasicStroke(look.selected ? 1.4f : 1f));
		if (look.selected)
		{
			grips(p, r);
		}
	}

	private static void grips(Pen p, Rectangle2D r)
	{
		final double[][] at = {{r.getMinX(), r.getMinY()}, {r.getMaxX(), r.getMinY()}, {r.getMinX(), r.getMaxY()},
			{r.getMaxX(), r.getMaxY()}};
		for (double[] a : at)
		{
			final Rectangle2D g = new Rectangle2D.Double(a[0] - 2, a[1] - 2, 4, 4);
			p.fill(g, Ink.AMBER);
			p.stroke(g, Ink.SHEET, new BasicStroke(0.6f));
		}
	}

	private static void wheel(Pen p, float cx, float cy, float r, Color c)
	{
		final Ellipse2D rim = new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r);
		p.fill(rim, Ink.SHEET);
		p.stroke(rim, c, new BasicStroke(1.1f));
		p.stroke(new Ellipse2D.Float(cx - 1.25f, cy - 1.25f, 2.5f, 2.5f), c, new BasicStroke(1f));
		final float e = r + 1.5f;
		final float d = e * 0.72f;
		final BasicStroke spoke = new BasicStroke(0.7f);
		p.stroke(new Line2D.Float(cx, cy - e, cx, cy + e), c, spoke);
		p.stroke(new Line2D.Float(cx - e, cy, cx + e, cy), c, spoke);
		p.stroke(new Line2D.Float(cx - d, cy - d, cx + d, cy + d), c, spoke);
		p.stroke(new Line2D.Float(cx + d, cy - d, cx - d, cy + d), c, spoke);
	}

	private static void dimensions(Pen p, Sheet s, boolean raft)
	{
		final float[] d = s.dims;
		final Color c = raft ? Ink.LINE_DIM : Ink.LABEL;
		final BasicStroke st = new BasicStroke(raft ? 0.6f : 0.7f);
		final Font f = Ink.ui(raft ? 6f : 6.5f, false, 0.6f);
		p.stroke(new Line2D.Float(d[0], d[2] - 4, d[0], d[2] + 4), c, st);
		p.stroke(new Line2D.Float(d[1], d[2] - 4, d[1], d[2] + 4), c, st);
		final float tw = p.width(f, s.length) + 8;
		final float mid = (d[0] + d[1]) / 2;
		p.stroke(new Line2D.Float(d[0], d[2], mid - tw / 2, d[2]), c, st);
		p.stroke(new Line2D.Float(mid + tw / 2, d[2], d[1], d[2]), c, st);
		arrow(p, d[0], d[2], 1, 0, c);
		arrow(p, d[1], d[2], -1, 0, c);
		p.textCentre(s.length, f, Ink.LABEL, mid, d[2] + 2.4f);
		final float bx = d[5];
		p.stroke(new Line2D.Float(bx - 4, d[3], bx + 4, d[3]), c, st);
		p.stroke(new Line2D.Float(bx - 4, d[4], bx + 4, d[4]), c, st);
		final float bm = (d[3] + d[4]) / 2;
		p.stroke(new Line2D.Float(bx, d[3], bx, bm - 6), c, st);
		p.stroke(new Line2D.Float(bx, bm + 6, bx, d[4]), c, st);
		arrow(p, bx, d[3], 0, 1, c);
		arrow(p, bx, d[4], 0, -1, c);
		p.textCentre(s.beam, f, Ink.LABEL, bx, bm + 2.4f);
	}

	private static void arrow(Pen p, float x, float y, float dx, float dy, Color c)
	{
		final Path2D a = path();
		a.moveTo(x, y);
		a.lineTo(x + 3 * dx - 2 * dy, y + 3 * dy - 2 * dx);
		a.lineTo(x + 3 * dx + 2 * dy, y + 3 * dy + 2 * dx);
		a.closePath();
		p.fill(a, c);
	}

	/**
	 * The one legend line under the drawings: what the two colours of the callouts mean, and "click a part or a spot" at the
	 * right when it fits. Returns the y under it.
	 */
	static int legend(Ink ink, int x, int top, int w)
	{
		final Font f = Ink.ui(Ink.SMALL, false, 0f);
		final int base = top + 7;
		int at = x;
		final String green = "upgrade available";
		final String blue = "best for your level";
		if (ink.textWidth(f, green) + ink.textWidth(f, blue) + 9 + 8 + 9 + 4 > w)
		{
			// Two squares and their words do not fit side by side: one to a line, the hint left out.
			ink.fill(Ink.GREEN, at, base - 6, 6, 6);
			ink.text(green, ink.shrinkTo(green, f, w - 9 - 2, Ink.SMALL_FLOOR), Ink.MUTED, at + 9, base);
			ink.fill(Ink.BEST, at, base + 4, 6, 6);
			ink.text(blue, ink.shrinkTo(blue, f, w - 9 - 2, Ink.SMALL_FLOOR), Ink.MUTED, at + 9, base + 10);
			return top + 20;
		}
		ink.fill(Ink.GREEN, at, base - 6, 6, 6);
		at = ink.text("upgrade available", f, Ink.MUTED, at + 9, base) + 8;
		ink.fill(Ink.BEST, at, base - 6, 6, 6);
		at = ink.text("best for your level", f, Ink.MUTED, at + 9, base);
		// The hint at the right when it fits whole at 9 px or more; the shorter one, or none, when it does not.
		final int max = x + w - at - 6;
		for (String tap : new String[]{"click a part or a spot", "click a part"})
		{
			final Font sized = ink.shrinkTo(tap, f, max, Ink.SMALL_FLOOR);
			if (ink.textWidth(sized, tap) <= max)
			{
				ink.text(tap, sized, DIM, x + w - 2 - ink.textWidth(sized, tap), base);
				break;
			}
		}
		return top + 10;
	}

	/** The dim blue of "click a part or a spot". */
	private static final Color DIM = new Color(110, 145, 185);

	static Upgrade find(PanelModel.BoatView view, String tag)
	{
		if (view == null)
		{
			return null;
		}
		for (Upgrade u : view.upgrades)
		{
			if (u.tag.equals(tag))
			{
				return u;
			}
		}
		return null;
	}

	static Upgrade forSpot(PanelModel.BoatView view, int index)
	{
		for (Upgrade u : view.upgrades)
		{
			if (u.hotspots.contains(index))
			{
				return u;
			}
		}
		return null;
	}

	/** Drawing in the sheet's coordinates (nothing while measuring), and the mapping to the panel's pixels. */
	private static final class Pen
	{
		private final Graphics2D g;
		private final Ink ink;
		private final int x0;
		private final int top;
		private final float k;

		Pen(Graphics2D g, Ink ink, int x0, int top, float k)
		{
			this.g = g;
			this.ink = ink;
			this.x0 = x0;
			this.top = top;
			this.k = k;
		}

		void fill(Shape s, Color c)
		{
			if (g != null)
			{
				g.setColor(c);
				g.fill(s);
			}
		}

		void stroke(Shape s, Color c, BasicStroke st)
		{
			if (g != null)
			{
				g.setColor(c);
				g.setStroke(st);
				g.draw(s);
			}
		}

		float width(Font f, String s)
		{
			return Ink.width(ink.g, f, s);
		}

		float text(String s, Font f, Color c, float x, float y)
		{
			if (g != null)
			{
				g.setColor(c);
				Ink.draw(g, f, s, x, y);
			}
			return x + width(f, s);
		}

		void textCentre(String s, Font f, Color c, float cx, float y)
		{
			text(s, f, c, cx - width(f, s) / 2, y);
		}

		/** Diagonal hatching inside {@code r}. */
		void hatchLines(Rectangle2D r, Color c, float w)
		{
			if (g == null)
			{
				return;
			}
			final Shape clip = g.getClip();
			g.clip(r);
			g.setColor(c);
			g.setStroke(new BasicStroke(w));
			for (double x = r.getMinX() - r.getHeight(); x < r.getMaxX(); x += 4)
			{
				g.draw(new Line2D.Double(x, r.getMaxY(), x + r.getHeight(), r.getMinY()));
			}
			g.setClip(clip);
		}

		Rectangle screen(Rectangle2D r)
		{
			return new Rectangle(x0 + Math.round((float) r.getX() * k), top + Math.round((float) r.getY() * k),
				Math.round((float) r.getWidth() * k), Math.round((float) r.getHeight() * k));
		}
	}
}
