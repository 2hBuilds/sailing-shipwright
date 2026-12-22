package com.sailingshipwright;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The inventory check as it sits inside an opened row of the build list: what you CARRY against what the part needs
 * (unnoted inventory only), where the rest is (a note, the bank, nowhere), the inventory slots the build takes, and
 * one line saying what to do. Set in the row's own sizes (10.5 px at 150 % text for words and figures): nothing is cut,
 * a long name wraps.
 */
final class MaterialsTable
{
	/** From a material's last baseline to the next row (7.5 px at 150 % text); its dim line sits 13 px under it. */
	private static final float BELOW = 5f;
	private static final float WHERE = 10.2f;
	/** The type: 10.5 px at 150 % text. */
	private static final float TYPE = RowDetails.WORDS;
	/** Between two lines of words. */
	private static final float STEP = 9.4f;

	private MaterialsTable()
	{
	}

	/**
	 * Paints the check at (x, top), {@code w} wide, in layout units; returns the y under it.
	 */
	static float paintCarry(Ink ink, PanelModel model, Gather g, Part part, float x, float top, float w)
	{
		final Font words = Ink.ui(TYPE, false, 0f);
		final Font small = words;
		final Font label = Ink.ui(TYPE, false, 0.3f);
		final Font bold = Ink.mono(TYPE, true);
		final float right = x + w;
		final float carryRight = right - 1f;
		final float needRight = carryRight - 31f;
		final Holdings holdings = model.materials.holdings();
		float y = top;
		ink.fillLine(Ink.RULE, x, y + 0.5f, right - 1f);
		y += 2f;
		if (!holdings.bankSeen)
		{
			for (String line : ink.wrap("bank not seen yet - open your bank once", small, Math.round(w)))
			{
				ink.textAt(line, small, Ink.ORANGE, x, y + 7.2f);
				y += STEP;
			}
			y += 0.5f;
		}

		// The heading and the columns.
		final String full = "INVENTORY CHECK";
		final boolean fits = Ink.width(ink.g, label, full) <= needRight - 30f - x;
		ink.textAt(fits ? full : "CHECK", label, Ink.AMBER, x, y + 7.2f);
		ink.textAt("NEED", label, Ink.LABEL, needRight - Ink.width(ink.g, label, "NEED"), y + 7.2f);
		ink.textAt("CARRY", label, Ink.AMBER, carryRight - Ink.width(ink.g, label, "CARRY"), y + 7.2f);
		y += 10.5f;

		for (Gather.Row row : g.rows)
		{
			final boolean noted = !row.ok() && row.unnote() > 0;
			final String where = where(row);
			y = materialRow(ink, model, part, x, y, w, new Entry(row.name, row.name.toLowerCase(Locale.ROOT), row.status(),
				noted, Ink.RED_DEEP, row.need, row.carried, noted ? Ink.AMBER : Ink.statusColour(row.status()), where,
				where.startsWith("-") || where.endsWith("short") ? Ink.RED_DEEP : noted ? Ink.AMBER : Ink.LABEL));
		}
		// A facility's saw and hammer, while there is none: amber, never red, for the shipyard has free ones.
		for (Gather.Tool tool : g.missingTools())
		{
			y = materialRow(ink, model, part, x, y, w, new Entry(tool.name(), tool.kind.word, Materials.Status.NONE, false,
				Ink.AMBER, 1, 0, Ink.AMBER, tool.words(), tool.banked ? Ink.LABEL : Ink.AMBER));
		}

		// The inventory slots the build takes: filled, still to fill, free.
		y += 1.5f;
		final int needed = g.slotsNeeded();
		final int filled = g.slotsFilled();
		final float sx = ink.textAt("SLOTS ", label, Ink.LABEL, x, y + 7.2f);
		ink.textAt(needed + " of " + Holdings.INVENTORY_SLOTS, bold, g.slotsShort() > 0 ? Ink.RED_DEEP : Ink.SOFT, sx, y + 7.2f);
		if (g.slotsShort() > 0)
		{
			final String free = "free up " + g.slotsShort();
			ink.textAt(free, small, Ink.RED_DEEP, right - 1f - Ink.width(ink.g, small, free), y + 7.2f);
		}
		y += 10f;
		final float cell = Math.max(2f, (w - 1f) / Holdings.INVENTORY_SLOTS);
		if (ink.paint)
		{
			for (int i = 0; i < Holdings.INVENTORY_SLOTS; i++)
			{
				final Rectangle2D.Float box = new Rectangle2D.Float(x + i * cell, y, cell - 0.8f, 4.4f);
				if (i < filled)
				{
					ink.g.setColor(Ink.GREEN);
					ink.g.fill(box);
				}
				else if (i < needed)
				{
					ink.g.setColor(Ink.ORANGE);
					ink.g.setStroke(new BasicStroke(0.6f));
					ink.g.draw(box);
					ink.g.setStroke(Ink.THIN);
				}
				else
				{
					ink.g.setColor(Ink.BAR_GROUND);
					ink.g.fill(box);
				}
			}
		}
		y += 7f;

		// The pill and the one line of what to do.
		final int carried = g.carriedCount();
		final Materials.Status status = g.ready() ? Materials.Status.ALL : carried > 0 ? Materials.Status.SOME : Materials.Status.NONE;
		final String count = carried + "/" + (g.rows.size() + g.missingTools().size());
		final float pw = Ink.width(ink.g, bold, count) + 5f;
		if (ink.paint)
		{
			ink.g.setColor(Ink.statusColour(status));
			ink.g.fill(new Rectangle2D.Float(x, y + 0.5f, pw, 11.4f));
		}
		ink.textAt(count, bold, Ink.AMBER_INK, x + 2.5f, y + 8.8f);
		float ey = y;
		final Font errandFont = words;
		for (String line : ink.wrap(g.errand(), errandFont, Math.round(w - pw - 3f)))
		{
			ink.textAt(line, errandFont, g.ready() ? Ink.GREEN : Ink.SUMMARY, x + pw + 3f, ey + 8.8f);
			ey += STEP + 0.4f;
		}
		return Math.max(ey, y + 12.4f);
	}

	/** What one row of the table says: a material, or a tool that is missing. */
	private static final class Entry
	{
		/** The wiki page a right-click offers, and the words in the row. */
		final String page;
		final String name;
		final Materials.Status status;
		final boolean noted;
		/** The colour of the cross when none is carried. */
		final Color cross;
		final int need;
		final int carried;
		final Color carriedColour;
		/** Where the rest is, on the dim line; "" for no line. */
		final String where;
		final Color whereColour;

		Entry(String page, String name, Materials.Status status, boolean noted, Color cross, int need, int carried,
			Color carriedColour, String where, Color whereColour)
		{
			this.page = page;
			this.name = name;
			this.status = status;
			this.noted = noted;
			this.cross = cross;
			this.need = need;
			this.carried = carried;
			this.carriedColour = carriedColour;
			this.where = where;
			this.whereColour = whereColour;
		}
	}

	/** Paints one row of the table at (x, top), {@code w} wide; returns the y under it. */
	private static float materialRow(Ink ink, PanelModel model, Part part, float x, float top, float w, Entry e)
	{
		final Font words = Ink.ui(TYPE, false, 0f);
		final Font plain = Ink.mono(TYPE, false);
		final Font bold = Ink.mono(TYPE, true);
		final float carryRight = x + w - 1f;
		final float needRight = carryRight - 31f;
		final float nameX = x + 10f;
		final List<String> lines = ink.wrap(e.name, words, Math.round(needRight - 24f - nameX));
		final float base = top + 7.2f;
		glyph(ink, e, x, base);
		float ny = base;
		for (String line : lines)
		{
			ink.textAt(line, words, e.status == Materials.Status.ALL ? Ink.ROW_TEXT : Ink.SUMMARY, nameX, ny);
			ny += STEP;
		}
		final String need = Materials.amount(e.need);
		final String carried = Materials.amount(e.carried);
		ink.textAt(need, plain, Ink.SOFT, needRight - Ink.width(ink.g, plain, need), base);
		ink.textAt(carried, bold, e.carriedColour, carryRight - Ink.width(ink.g, bold, carried), base);
		final float last = ny - STEP;
		float y = last + BELOW;
		if (!e.where.isEmpty())
		{
			ink.textAt(e.where, words, e.whereColour, nameX, last + WHERE);
			y = last + WHERE + BELOW;
		}
		final List<String> wiki = new ArrayList<>();
		if (model.wikiOnRightClick)
		{
			wiki.add(e.page);
			wiki.add(part.name);
		}
		ink.region(new Rectangle(Math.round(x), Math.round(top), Math.round(w), Math.round(y - top)), (Runnable) null, wiki);
		return y;
	}

	/** Where the rest of a material is, in words: "noted", "bank 400", "10 short"; "" when it is carried. */
	private static String where(Gather.Row row)
	{
		final String tag = row.tag();
		return tag.startsWith("-") ? tag.substring(1) + " short" : tag;
	}

	/** The mark at a row's left: a tick, a half circle, a cross, or "N" for a noted stack. */
	private static void glyph(Ink ink, Entry e, float x, float base)
	{
		final Font f = Ink.ui(TYPE, false, 0f);
		if (e.noted)
		{
			ink.textAt("N", Ink.mono(TYPE, true), Ink.AMBER, x, base);
		}
		else if (e.status == Materials.Status.ALL)
		{
			ink.textAt("✓", f, Ink.GREEN, x, base);
		}
		else if (e.status == Materials.Status.SOME)
		{
			if (ink.paint)
			{
				ink.g.setColor(Ink.ORANGE);
				ink.g.setStroke(new BasicStroke(0.8f));
				ink.g.draw(new Ellipse2D.Float(x, base - 5.4f, 5.4f, 5.4f));
				ink.g.fill(new Arc2D.Float(x, base - 5.4f, 5.4f, 5.4f, 90, 180, Arc2D.PIE));
				ink.g.setStroke(Ink.THIN);
			}
		}
		else
		{
			ink.textAt("✗", f, e.cross, x, base);
		}
	}
}
