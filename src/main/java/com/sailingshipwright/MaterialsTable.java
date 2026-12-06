package com.sailingshipwright;

import java.awt.BasicStroke;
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
		final Font plain = Ink.mono(TYPE, false);
		final Font bold = Ink.mono(TYPE, true);
		final float right = x + w;
		final float carryRight = right - 1f;
		final float needRight = carryRight - 31f;
		final float nameX = x + 10f;
		final float nameRoom = needRight - 24f - nameX;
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
			final float rowTop = y;
			final boolean noted = !row.ok() && row.unnote() > 0;
			final String name = row.name.toLowerCase(Locale.ROOT);
			final Font sized = words;
			final List<String> lines = ink.wrap(name, sized, Math.round(nameRoom));
			final float base = y + 7.2f;
			glyph(ink, row, noted, x, base);
			float ny = base;
			for (String line : lines)
			{
				ink.textAt(line, sized, row.ok() ? Ink.ROW_TEXT : Ink.SUMMARY, nameX, ny);
				ny += STEP;
			}
			final String need = Materials.amount(row.need);
			final String carried = Materials.amount(row.carried);
			ink.textAt(need, plain, Ink.SOFT, needRight - Ink.width(ink.g, plain, need), base);
			ink.textAt(carried, bold, noted ? Ink.AMBER : Ink.statusColour(row.status()),
				carryRight - Ink.width(ink.g, bold, carried), base);
			final float last = ny - STEP;
			y = last + BELOW;
			final String where = where(row);
			if (!where.isEmpty())
			{
				ink.textAt(where, small, where.startsWith("-") || where.endsWith("short") ? Ink.RED_DEEP : noted ? Ink.AMBER : Ink.LABEL,
					nameX, last + WHERE);
				y = last + WHERE + BELOW;
			}
			final List<String> wiki = new ArrayList<>();
			if (model.wikiOnRightClick)
			{
				wiki.add(row.name);
				wiki.add(part.name);
			}
			ink.region(new Rectangle(Math.round(x), Math.round(rowTop), Math.round(w), Math.round(y - rowTop)), (Runnable) null, wiki);
		}

		// The inventory slots the build takes: filled, still to fill, free.
		y += 1.5f;
		final int needed = g.slotsNeeded();
		final int filled = g.slotsFilled();
		final float sx = ink.textAt("SLOTS ", label, Ink.LABEL, x, y + 7.2f);
		ink.textAt(needed + " of " + Holdings.INVENTORY_SLOTS, bold, g.slotsShort() > 0 ? Ink.RED_DEEP : Ink.SOFT, sx, y + 7.2f);
		if (g.slotsShort() > 0)
		{
			final String free = "free " + g.slotsShort() + " more";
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
		if (part.table == PartTable.FACILITY)
		{
			for (String line : ink.wrap("a facility also needs a saw and a hammer", small, Math.round(w)))
			{
				ink.textAt(line, small, Ink.MUTED, x, y + 7.2f);
				y += STEP;
			}
		}

		// The pill and the one line of what to do.
		final int carried = g.carriedCount();
		final Materials.Status status = g.ready() ? Materials.Status.ALL : carried > 0 ? Materials.Status.SOME : Materials.Status.NONE;
		final String count = carried + "/" + g.rows.size();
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

	/** Where the rest of a material is, in words: "noted", "bank 400", "10 short"; "" when it is carried. */
	private static String where(Gather.Row row)
	{
		final String tag = row.tag();
		return tag.startsWith("-") ? tag.substring(1) + " short" : tag;
	}

	/** The mark at a row's left: a tick, a half circle, a cross, or "N" for a noted stack. */
	private static void glyph(Ink ink, Gather.Row row, boolean noted, float x, float base)
	{
		final Font f = Ink.ui(TYPE, false, 0f);
		if (noted)
		{
			ink.textAt("N", Ink.mono(TYPE, true), Ink.AMBER, x, base);
		}
		else if (row.status() == Materials.Status.ALL)
		{
			ink.textAt("✓", f, Ink.GREEN, x, base);
		}
		else if (row.status() == Materials.Status.SOME)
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
			ink.textAt("✗", f, Ink.RED_DEEP, x, base);
		}
	}
}
