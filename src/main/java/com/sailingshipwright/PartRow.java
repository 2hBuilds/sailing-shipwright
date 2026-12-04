package com.sailingshipwright;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The compact rows under the card (CSS .sec, .row, .short): section headings, one row per other upgrade, the "short
 * for all" box, the MAX rows and the facilities with nothing to do.
 */
final class PartRow
{
	private PartRow()
	{
	}

	/** A section heading: a count pill, the title, a rule to the hint at the right. */
	static int heading(Ink ink, String count, boolean bluePill, String title, String hint, boolean dashedRule, int x, int top, int w)
	{
		final int y = top + 7;
		final Font f = Ink.ui(8.5f, true, 1.1f);
		final int b = ink.baseline(f, y, 11);
		int tx = x;
		if (!count.isEmpty())
		{
			tx += ink.chip(count, Ink.mono(8.5f, true), bluePill ? Ink.LABEL : Ink.AMBER, Ink.AMBER_INK, x, b, 2, 11) + 5;
		}
		tx = ink.text(title, f, Ink.LINE, tx, b) + 5;
		int end = x + w;
		if (!hint.isEmpty())
		{
			final Font hf = Ink.ui(7f, false, 0.3f);
			end = ink.textRight(ink.fit(hint, hf, x + w - tx - 10), hf, Ink.MUTED, x + w, b) - 5;
		}
		if (end > tx)
		{
			ink.line(Ink.RULE, dashedRule ? Ink.RULE_DASHED : Ink.THIN, tx, y + 6, end, y + 6);
		}
		return y + 11 + 2;
	}

	/** A tag box: square for a part, round and filled for hotspot numbers. */
	static int tag(Ink ink, String s, boolean hotspot, Color c, int x, int y)
	{
		final Font f = Ink.mono(hotspot ? 7.5f : 8.5f, true);
		final int w = Math.max(13, ink.textWidth(f, s) + 4);
		if (ink.paint)
		{
			if (hotspot)
			{
				ink.g.setColor(Ink.TEXT);
				ink.g.fill(new RoundRectangle2D.Float(x, y, w, 13, 13, 13));
				ink.g.setColor(c);
				ink.g.setStroke(new BasicStroke(1.3f));
				ink.g.draw(new RoundRectangle2D.Float(x, y, w, 13, 13, 13));
			}
			else
			{
				ink.g.setColor(c);
				ink.g.setStroke(new BasicStroke(1.3f));
				ink.g.drawRect(x, y, w, 13);
			}
			ink.g.setStroke(Ink.THIN);
		}
		ink.textCentre(s, f, hotspot ? Ink.NAVY_INK : c, x + w / 2 + 1, y + 10);
		return w;
	}

	/** One upgrade row; click selects it. */
	static int paint(Ink ink, PanelModel model, Upgrade u, Consumer<String> select, int x, int top, int w)
	{
		final boolean locked = u.state == Upgrade.State.LOCKED;
		final Font ef = Ink.ui(8.8f, false, 0f);
		final int textX = x + 2 + 17 + 3;
		final int caretW = 10;
		final String effect = u.summary();
		final List<String> lines = ink.wrap(effect, ef, x + w - caretW - textX - 12, x + w - caretW - textX);
		final int h = 2 + 12 + lines.size() * 11 + 3;
		final Rectangle r = new Rectangle(x, top, w, h);
		ink.rowHighlight(r);
		final int y = top + 2;
		tag(ink, u.tag, !u.hotspots.isEmpty() && !u.isCargo(), locked ? Ink.LABEL : Ink.AMBER, x + 2, y + 1);
		final Font nm = Ink.ui(9.5f, true, 0.6f);
		final int b = ink.baseline(nm, y, 12);
		int chipW = 0;
		if (model.materialsInRows && u.target != null)
		{
			final List<Materials.Line> m = model.materials.lines(u.target.materials, u.count());
			final int owned = Materials.owned(m);
			chipW = ink.countChipRight(model.materials.count(u.target.materials, u.count()), owned == m.size() ? Materials.Status.ALL
				: owned > 0 ? Materials.Status.SOME : Materials.Status.NONE, x + w - caretW, b) + 4;
		}
		int tx = ink.text(u.title, nm, locked ? Ink.LABEL : Ink.WHITE, textX, b) + 4;
		final Part shown = u.target != null ? u.target : u.next;
		if (shown != null)
		{
			final Font small = Ink.ui(8f, false, 0.2f);
			tx = ink.text("▸ ", small, Ink.MUTED, tx, b);
			final String tier = shown.tier() + (locked ? " · " + u.lockText(model.levels) : "");
			ink.fitText(tier, small, locked ? Ink.LABEL : Ink.AMBER, tx, b, x + w - caretW - chipW - tx);
		}
		int ly = y + 12;
		final Font eq = Ink.mono(8.5f, true);
		for (int i = 0; i < lines.size(); i++)
		{
			final int lb = ink.baseline(ef, ly, 11);
			int lx = textX;
			if (i == 0)
			{
				lx = ink.text("= ", eq, locked ? Ink.LABEL : Ink.AMBER, textX, lb);
			}
			ink.text(lines.get(i), ef, locked ? Ink.MUTED : Ink.EFFECT, i == 0 ? lx : textX + 12, lb);
			ly += 11;
		}
		ink.textRight("›", Ink.ui(11f, false, 0f), Ink.CARET, x + w - 1, top + h / 2 + 4);
		ink.line(Ink.ROW_RULE, Ink.THIN, x, top + h, x + w, top + h);
		final Part named = u.target != null ? u.target : u.current;
		ink.region(r, () -> select.accept("U:" + u.tag),
			PartCard.wiki(model, named.name));
		return top + h + 1;
	}

	/** Coloured runs of words, wrapped to {@code w}: each run is {text, font, colour}. Returns the y under them. */
	static int runs(Ink ink, List<Object[]> runs, int x, int top, int w, float lh)
	{
		int cx = x;
		int y = top;
		for (Object[] run : runs)
		{
			final Font f = (Font) run[1];
			final String[] words = ((String) run[0]).split(" ", -1);
			for (int i = 0; i < words.length; i++)
			{
				final String word = words[i] + (i < words.length - 1 ? " " : "");
				if (word.isEmpty())
				{
					continue;
				}
				final int ww = ink.textWidth(f, word);
				if (cx + ww > x + w && cx > x)
				{
					cx = x;
					y += Math.round(lh);
				}
				cx = ink.text(word, f, (Color) run[2], cx, ink.baseline(f, y, lh));
			}
		}
		return y + Math.round(lh);
	}

	/** "SHORT FOR ALL Δn" box: what the ready upgrades still need together. */
	static int shortForAll(Ink ink, PanelModel model, PanelModel.BoatView view, int x, int top, int w)
	{
		final List<Materials.Line> lines = model.materials.shortForAll(view.upgrades);
		final List<Object[]> runs = new ArrayList<>();
		runs.add(new Object[]{"SHORT FOR ALL Δ" + view.readyCount() + "  ", Ink.ui(7.5f, true, 0.8f), Ink.SHORT_TITLE});
		final Font text = Ink.ui(8f, false, 0f);
		boolean first = true;
		for (Materials.Line l : lines)
		{
			if (l.shortBy() <= 0)
			{
				continue;
			}
			if (!first)
			{
				runs.add(new Object[]{" · ", text, Ink.SHORT_TEXT});
			}
			runs.add(new Object[]{Materials.amount(l.shortBy()) + " " + l.name.toLowerCase(Locale.ROOT), text,
				l.have > 0 ? Ink.ORANGE : Ink.RED_DEEP});
			first = false;
		}
		if (first)
		{
			runs.add(new Object[]{"nothing - all in the bank", text, Ink.GREEN});
		}
		final int start = top + 4;
		ink.ground("short" + view.boat.slot, Ink.SHORT_GROUND, x, start, w);
		final int y = runs(ink, runs, x + 5, start + 2, w - 10, 11) + 3;
		ink.measured("short" + view.boat.slot, y - start);
		ink.box(Ink.SHORT_EDGE, Ink.THIN, x, start, w - 1, y - start);
		return y;
	}

	/** One MAX row: tag, TITLE ▸ tier, "MAX", then the next tier and level. */
	static int max(Ink ink, PanelModel model, Upgrade u, Consumer<String> select, int x, int top, int w)
	{
		final Font small = Ink.ui(8f, false, 0.2f);
		// MAX, TOP, and LOCKED (the best for your levels is built and the next tier is a few levels away).
		final Part next = u.state == Upgrade.State.LOCKED ? u.target : u.next;
		final String line = next == null ? "the top tier"
			: "next " + next.tier() + " @ " + next.sailing + (u.state == Upgrade.State.LOCKED
			? ", " + u.lockText(model.levels).replaceFirst("^\\S+ \\d+, ", "") : "") + " · "
			+ Wording.summary(StatDelta.between(u.current, next), next);
		final int textX = x + 22;
		final List<String> lines = ink.wrap(line, small, x + w - 10 - textX);
		final int h = 2 + 12 + lines.size() * 10 + 3;
		final Rectangle r = new Rectangle(x, top, w, h);
		ink.rowHighlight(r);
		final int y = top + 2;
		tag(ink, u.tag, false, Ink.LABEL, x + 2, y + 1);
		final Font nm = Ink.ui(9.5f, true, 0.6f);
		final int b = ink.baseline(nm, y, 12);
		int tx = ink.text(u.title, nm, Ink.WHITE, textX, b) + 4;
		tx = ink.text("▸ ", small, Ink.MUTED, tx, b);
		ink.fitText(u.current == null ? "none" : u.current.tier(), small, Ink.SOFT, tx, b, x + w - 34 - tx);
		ink.chipRight(u.state == Upgrade.State.TOP ? "TOP" : "MAX", Ink.ui(7f, true, 0.4f), Ink.LABEL, Ink.NAVY_INK, x + w - 10, b, 3, 10);
		int ly = y + 12;
		for (String l : lines)
		{
			ink.text(l, small, u.state == Upgrade.State.LOCKED ? Ink.LABEL : Ink.MUTED, textX, ink.baseline(small, ly, 10));
			ly += 10;
		}
		ink.textRight("›", Ink.ui(11f, false, 0f), Ink.CARET, x + w - 1, top + h / 2 + 4);
		ink.line(Ink.ROW_RULE, Ink.THIN, x, top + h, x + w, top + h);
		ink.region(r, () -> select.accept("U:" + u.tag),
			PartCard.wiki(model, (u.current != null ? u.current : next).name));
		return top + h + 1;
	}

	/** Built facilities with nothing to do: their spot numbers and names, flowing. */
	static int idle(Ink ink, PanelModel model, List<Upgrade> idle, int x, int top, int w)
	{
		int cx = x;
		int y = top + 2;
		final Font nm = Ink.ui(9f, false, 0f);
		final Font tier = Ink.ui(7.5f, false, 0.2f);
		for (Upgrade u : idle)
		{
			final String n = u.current.name.toLowerCase(Locale.ROOT);
			final int need = 17 + ink.textWidth(nm, n) + 8;
			if (cx + need > x + w && cx > x)
			{
				cx = x;
				y += 14;
			}
			final int start = cx;
			cx += tag(ink, u.tag, true, Ink.LABEL, cx, y) + 4;
			cx = ink.text(n, nm, Ink.SOFT, cx, ink.baseline(nm, y, 13)) + 8;
			ink.region(new Rectangle(start, y, cx - start - 4, 13), null, PartCard.wiki(model, u.current.name));
		}
		return y + 16;
	}
}
