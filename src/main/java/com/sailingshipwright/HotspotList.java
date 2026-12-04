package com.sailingshipwright;

import java.awt.Font;
import java.awt.Rectangle;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** The free hotspots (CSS .grp, .o), grouped by what fits there; each option "name = effect" with its materials count. */
final class HotspotList
{
	private HotspotList()
	{
	}

	static int paint(Ink ink, PanelModel model, PanelModel.BoatView view, String selected, Consumer<String> select,
		int x, int top, int w)
	{
		final List<HotspotAdvisor.Group> groups = view.freeGroups;
		int free = 0;
		for (HotspotAdvisor.Group g : groups)
		{
			free += g.spots.size();
		}
		int y = PartRow.heading(ink, String.valueOf(free), true, "FREE HOTSPOTS", free > 0 ? "click a dashed spot" : "",
			false, x, top, w);
		if (groups.isEmpty())
		{
			final List<Object[]> runs = new ArrayList<>();
			for (Boat.Hotspot h : view.boat.hotspots)
			{
				if (h.built != null)
				{
					runs.add(new Object[]{h.number() + " holds the " + h.built.name.toLowerCase(Locale.ROOT) + ". ",
						Ink.ui(9f, true, 0f), Ink.WHITE});
				}
			}
			if (runs.isEmpty())
			{
				runs.add(new Object[]{"none on this boat", Ink.ui(9f, false, 0f), Ink.MUTED});
			}
			return PartRow.runs(ink, runs, x, y, w, 11.5f) + 2;
		}
		final Font label = Ink.ui(8f, true, 0.8f);
		for (HotspotAdvisor.Group g : groups)
		{
			y += 3;
			final int gb = ink.baseline(label, y, 12);
			final String numbers = PartCard.spots(g.spots);
			final Font tf = Ink.mono(7.5f, true);
			final int tw = ink.textWidth(tf, numbers) + 6;
			if (ink.paint)
			{
				ink.g.setColor(Ink.LABEL);
				ink.g.setStroke(Ink.DASHED);
				ink.g.draw(new RoundRectangle2D.Float(x, y + 1, tw, 10, 10, 10));
				ink.g.setStroke(Ink.THIN);
			}
			ink.text(numbers, tf, Ink.LABEL, x + 3, gb);
			final boolean open = selected != null && g.spots.stream().anyMatch(i -> ("S:" + i).equals(selected));
			final int lx = ink.text(g.label + (g.spots.size() > 1 ? " ×" + g.spots.size() : ""), label, Ink.LINE, x + tw + 4, gb) + 4;
			int end = x + w;
			if (open)
			{
				end = ink.textRight("▴ open above", Ink.ui(7.5f, false, 0.2f), Ink.AMBER, x + w, gb) - 4;
			}
			if (end > lx)
			{
				ink.line(Ink.RULE, Ink.RULE_DASHED, lx, y + 7, end, y + 7);
			}
			ink.region(new Rectangle(x, y, w, 12), () -> select.accept("S:" + g.spots.get(0)), Collections.emptyList());
			y += 12;
			for (HotspotAdvisor.Option o : g.options)
			{
				y = option(ink, model, o, () -> select.accept("S:" + g.spots.get(0)), x, y, w);
			}
			if (g.alsoAbove)
			{
				y = ink.paragraph("also fits the options above", Ink.ui(7.5f, false, 0.2f), Ink.MUTED, x + 12, y, w - 12, 10);
			}
		}
		return y + 2;
	}

	private static int option(Ink ink, PanelModel model, HotspotAdvisor.Option o, Runnable click, int x, int top, int w)
	{
		final Font body = Ink.ui(9f, false, 0f);
		final Font bold = Ink.ui(9f, true, 0f);
		final List<Materials.Line> lines = model.materials.lines(o.part.materials, 1);
		final int owned = Materials.owned(lines);
		final String count = owned + "/" + lines.size();
		final int chipW = ink.textWidth(Ink.mono(7.5f, true), count) + 8;
		final String name = o.ordinal.isEmpty() ? o.part.name : o.ordinal + " " + o.part.name.toLowerCase(Locale.ROOT);
		final List<Object[]> runs = new ArrayList<>();
		runs.add(new Object[]{name, bold, o.buildable ? Ink.WHITE : Ink.LABEL});
		if (!o.lock.isEmpty())
		{
			runs.add(new Object[]{" " + o.lock.replace(", ", " · "), Ink.ui(7f, false, 0.2f), Ink.LABEL});
		}
		runs.add(new Object[]{" = ", Ink.mono(8.5f, true), o.buildable ? Ink.AMBER : Ink.LABEL});
		runs.add(new Object[]{o.summary(), body, o.buildable ? Ink.EFFECT : Ink.MUTED});
		if (o.schematic)
		{
			runs.add(new Object[]{" +schem.", Ink.ui(7f, false, 0.2f), Ink.MUTED});
		}
		// Measure first, so the hover wash is under the words.
		final int textX = x + 11;
		final int h = measure(ink, runs, textX, top + 1, w - 11 - chipW) - top + 1;
		final Rectangle r = new Rectangle(x, top, w, h);
		ink.rowHighlight(r);
		final int b = ink.baseline(body, top + 1, 11.5f);
		if (o.buildable)
		{
			ink.text("✓", Ink.ui(8.5f, false, 0f), Ink.GREEN, x + 1, b);
		}
		else if (ink.paint)
		{
			// Not yet: a small blue lock, as on the drawing's callouts.
			ink.g.setColor(Ink.LABEL);
			ink.g.fillRect(x + 1, b - 5, 6, 5);
			ink.g.drawArc(x + 2, b - 9, 4, 6, 0, 180);
			ink.g.drawLine(x + 2, b - 6, x + 2, b - 5);
			ink.g.drawLine(x + 6, b - 6, x + 6, b - 5);
		}
		final int y = PartRow.runs(ink, runs, textX, top + 1, w - 11 - chipW, 11.5f);
		ink.countChipRight(count, owned == lines.size() ? Materials.Status.ALL : owned > 0 ? Materials.Status.SOME
			: Materials.Status.NONE, x + w, b);
		ink.region(r, click, PartCard.wiki(model, o.part.name));
		return Math.max(y, top + h);
	}

	private static int measure(Ink ink, List<Object[]> runs, int x, int top, int w)
	{
		final Ink m = new Ink(ink.g, ink.width, false, null);
		return PartRow.runs(m, runs, x, top, w, 11.5f);
	}
}
