package com.sailingshipwright;

import java.awt.Font;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A part's materials as the pictures draw them (CSS .mh, .mr, .bar, .msum): name, NEED, HAVE and the shortfall in
 * the status colour, a thin bar under a partial row, then the n/m pill and the one-line verdict.
 */
final class MaterialsTable
{
	private static final float ROW = 12.5f;

	private MaterialsTable()
	{
	}

	/**
	 * A material row opened in place: the item's picture, the bank and the inventory apart, and what is still short.
	 * Returns the y under it.
	 */
	private static int opened(Ink ink, PanelModel model, Materials.Line l, String partName, int x, int top, int w)
	{
		final Holdings h = model.materials.holdings();
		final java.awt.Image picture = model.picture(l.itemId);
		final int height = 26;
		ink.fill(Ink.BAR_GROUND, x, top + 1, w, height);
		ink.fill(Ink.LABEL, x, top + 1, 2, height);
		int tx = x + 6;
		if (picture != null && ink.paint)
		{
			ink.g.drawImage(picture, x + 5, top + 3, 25, 22, null);
		}
		if (picture != null)
		{
			tx = x + 34;
			ink.region(new java.awt.Rectangle(x + 3, top + 1, 29, height), PartCard.wiki(model, l.name),
				HoverCard.Content.material(l, picture, partName, h.bankSeen, model.wikiOnRightClick));
		}
		final Font label = Ink.ui(7f, false, 0.5f);
		final Font num = Ink.mono(8.5f, true);
		final int b1 = top + 11;
		int cx = ink.text("BANK ", label, Ink.LABEL, tx, b1);
		cx = ink.text(h.bankSeen ? Materials.amount(l.bank) : "not seen", num, h.bankSeen ? Ink.WHITE : Ink.ORANGE, cx, b1) + 6;
		if (h.countInventory)
		{
			cx = ink.text("INV ", label, Ink.LABEL, cx, b1);
			ink.text(Materials.amount(l.inventory), num, Ink.WHITE, cx, b1);
		}
		final int b2 = top + 23;
		if (l.shortBy() > 0)
		{
			cx = ink.text("SHORT ", label, Ink.LABEL, tx, b2);
			ink.text(Materials.amount(l.shortBy()), num, Ink.statusColour(l.status()), cx, b2);
		}
		else
		{
			ink.text("ENOUGH FOR THIS UPGRADE", label, Ink.GREEN, tx, b2);
		}
		return top + height + 3;
	}

	/**
	 * The table while the part's box button is lit: what you CARRY against what the part needs (unnoted inventory
	 * only), where the rest is (a note, the bank, nowhere), the inventory slots the build takes, and one line saying
	 * what to do. Returns the y under it.
	 */
	static int paintCarry(Ink ink, PanelModel model, Gather g, Part part, int x, int top, int w)
	{
		final int tagRight = x + w;
		final int carryRight = tagRight - 40;
		final int needRight = carryRight - 27;
		int y = top + 3;
		ink.line(Ink.RULE, Ink.THIN, x, y, x + w, y);
		y += 2;
		if (!model.materials.holdings().bankSeen)
		{
			y = ink.paragraph("bank not seen yet - open your bank once", Ink.ui(7.5f, false, 0.3f), Ink.ORANGE, x, y, w, 10);
		}
		final Font head = Ink.ui(7f, false, 0.7f);
		final int hb = ink.baseline(head, y, 9);
		// The full heading where it fits; the short one on a narrow card.
		final int headRoom = needRight - 24 - x;
		ink.text(Ink.width(ink.g, head, "INVENTORY CHECK") <= headRoom ? "INVENTORY CHECK" : "CHECK", head, Ink.AMBER, x, hb);
		ink.textRight("NEED", head, Ink.LABEL, needRight, hb);
		ink.textRight("CARRY", head, Ink.AMBER, carryRight + 2, hb);
		y += 10;
		final Font name = Ink.ui(8.8f, false, 0f);
		final Font q = Ink.mono(9.5f, false);
		final Font h = Ink.mono(9.5f, true);
		final Font tagFont = Ink.ui(7f, false, 0f);
		for (Gather.Row row : g.rows)
		{
			final Rectangle r = new Rectangle(x - 3, y, w + 6, Math.round(ROW));
			ink.rowHighlight(r);
			final int b = ink.baseline(name, y, ROW);
			final boolean noted = !row.ok() && row.unnote() > 0;
			if (noted)
			{
				ink.text("N", Ink.mono(8f, true), Ink.AMBER, x, b);
			}
			else
			{
				ink.status(row.status(), x, b);
			}
			ink.fitText(row.name.toLowerCase(Locale.ROOT), name, row.ok() ? Ink.ROW_TEXT : Ink.SUMMARY, x + 9, b, needRight - x - 9 - 26);
			ink.textRight(Materials.amount(row.need), q, Ink.SOFT, needRight, b);
			ink.textRight(Materials.amount(row.carried), h, noted ? Ink.AMBER : Ink.statusColour(row.status()), carryRight, b);
			final String tag = row.tag();
			if (!tag.isEmpty())
			{
				final Font sized = ink.shrink(tag, tagFont, 37);
				ink.textRight(tag, sized, tag.startsWith("-") ? Ink.RED_DEEP : noted ? Ink.AMBER : Ink.LABEL, tagRight, b);
			}
			y += Math.round(ROW);
			// A click opens the row in place, as in the plain table: the picture (with its hover card), bank and inventory.
			final String rowKey = part.name + ":" + row.itemId;
			if (rowKey.equals(ink.expanded))
			{
				y = opened(ink, model, model.materials.line(row.itemId, row.need), part.name, x + 9, y, tagRight - x - 9);
			}
			final List<String> wiki = new ArrayList<>();
			if (model.wikiOnRightClick)
			{
				wiki.add(row.name);
				wiki.add(part.name);
			}
			ink.region(r, () -> ink.toggle.accept(rowKey), wiki);
		}
		// The inventory slots the build takes: filled, still to fill, free.
		y += 3;
		final int needed = g.slotsNeeded();
		final int filled = g.slotsFilled();
		final Font slotFont = Ink.ui(7f, false, 0.5f);
		final int sb = ink.baseline(slotFont, y, 9);
		final int sx = ink.text("SLOTS ", slotFont, Ink.LABEL, x, sb);
		ink.text(needed + " of " + Holdings.INVENTORY_SLOTS, Ink.mono(8f, true), g.slotsShort() > 0 ? Ink.RED_DEEP : Ink.SOFT, sx, sb);
		if (g.slotsShort() > 0)
		{
			ink.textRight("free " + g.slotsShort() + " more", Ink.ui(7f, false, 0.2f), Ink.RED_DEEP, tagRight, sb);
		}
		y += 10;
		final int cell = Math.max(3, w / Holdings.INVENTORY_SLOTS);
		for (int i = 0; i < Holdings.INVENTORY_SLOTS; i++)
		{
			final int cx = x + i * cell;
			if (i < filled)
			{
				ink.fill(Ink.GREEN, cx, y, cell - 1, 5);
			}
			else if (i < needed)
			{
				ink.box(Ink.ORANGE, Ink.THIN, cx, y, cell - 2, 4);
			}
			else
			{
				ink.fill(Ink.BAR_GROUND, cx, y, cell - 1, 5);
			}
		}
		y += 8;
		if (part.table == PartTable.FACILITY)
		{
			y = ink.paragraph("a facility also needs a saw and a hammer", Ink.ui(7.5f, false, 0.2f), Ink.MUTED, x, y, w, 10);
		}
		final int carried = g.carriedCount();
		final Materials.Status s = g.ready() ? Materials.Status.ALL : carried > 0 ? Materials.Status.SOME : Materials.Status.NONE;
		final Font pill = Ink.mono(8f, true);
		final int pb = ink.baseline(pill, y, 11);
		final int pw = ink.chip(carried + "/" + g.rows.size(), pill, Ink.statusColour(s), Ink.AMBER_INK, x, pb, 3, 11);
		final int after = ink.paragraph(g.errand(), Ink.ui(8f, false, 0f), g.ready() ? Ink.GREEN : Ink.SUMMARY, x + pw + 4, y,
			w - pw - 4, 11);
		return Math.max(after, y + 11) + 1;
	}

	/** Draws the table from {@code top}; returns the y under it. {@code partName} is the part the materials are for. */
	static int paint(Ink ink, PanelModel model, List<Part.Need> needs, int times, boolean schematic, String partName,
		int x, int top, int w)
	{
		final Materials m = model.materials;
		final List<Materials.Line> lines = m.lines(needs, times);
		if (lines.isEmpty())
		{
			return top;
		}
		final int shortRight = x + w;
		// The shortfall column goes when the text is set large and the names need the room (the hover card has it).
		final boolean shortColumn = w >= 150;
		final int haveRight = shortRight - (shortColumn ? 34 : 2);
		final int needRight = haveRight - 30;
		int y = top + 3;
		ink.line(Ink.RULE, Ink.THIN, x, y, x + w, y);
		y += 2;
		if (!m.holdings().bankSeen)
		{
			y = ink.paragraph("bank not seen yet - open your bank once", Ink.ui(7.5f, false, 0.3f), Ink.ORANGE, x, y, w, 10);
		}
		final Font head = Ink.ui(7f, false, 0.7f);
		final int hb = ink.baseline(head, y, 9);
		final String where = m.holdings().bankSeen ? (m.holdings().countInventory ? "bank + inv" : "bank") : "inv";
		final int hx = ink.text("MATERIALS", head, Ink.LABEL, x, hb);
		ink.fitText(" · " + where, Ink.ui(7f, false, 0.3f), Ink.LABEL, hx, hb, needRight - 24 - hx);
		ink.textRight("NEED", head, Ink.LABEL, needRight, hb);
		ink.textRight("HAVE", head, Ink.LABEL, haveRight + 4, hb);
		y += 10;
		final Font name = Ink.ui(8.8f, false, 0f);
		final Font q = Ink.mono(9.5f, false);
		final Font h = Ink.mono(9.5f, true);
		final Font sh = Ink.mono(8f, true);
		for (Materials.Line l : lines)
		{
			final boolean partial = l.status() == Materials.Status.SOME;
			final Rectangle r = new Rectangle(x - 3, y, w + 6, Math.round(ROW) + (partial ? 3 : 0));
			final String rowKey = partName + ":" + l.itemId;
			ink.rowHighlight(r);
			final int b = ink.baseline(name, y, ROW);
			ink.status(l.status(), x, b);
			ink.fitText(l.name.toLowerCase(Locale.ROOT), name, partial ? Ink.SUMMARY : Ink.ROW_TEXT, x + 9, b, needRight - x - 9 - 30);
			ink.textRight(Materials.amount(l.need), q, Ink.SOFT, needRight, b);
			ink.textRight(Materials.amount(l.have), h, Ink.statusColour(l.status()), haveRight, b);
			if (shortColumn && l.shortBy() > 0 && l.have > 0)
			{
				ink.textRight("-" + Materials.amount(l.shortBy()), sh, Ink.statusColour(l.status()), shortRight, b);
			}
			y += Math.round(ROW);
			if (partial)
			{
				final int bw = shortRight - (x + 9);
				ink.fill(Ink.BAR_GROUND, x + 9, y, bw, 2);
				ink.fill(Ink.ORANGE, x + 9, y, (int) Math.round(bw * (l.have / (double) l.need)), 2);
				y += 3;
			}
			final String key = partName + ":" + l.itemId;
			if (key.equals(ink.expanded))
			{
				y = opened(ink, model, l, partName, x + 9, y, shortRight - x - 9);
			}
			final List<String> wiki = new ArrayList<>();
			if (model.wikiOnRightClick)
			{
				wiki.add(l.name);
				if (partName != null)
				{
					wiki.add(partName);
				}
			}
			ink.region(r, () -> ink.toggle.accept(rowKey), wiki);
		}
		y += 3;
		final int owned = Materials.owned(lines);
		final Materials.Status s = owned == lines.size() ? Materials.Status.ALL
			: owned > 0 ? Materials.Status.SOME : Materials.Status.NONE;
		final Font pill = Ink.mono(8f, true);
		final Font verdict = Ink.ui(8f, false, 0f);
		final String count = owned + "/" + lines.size();
		final int pb = ink.baseline(pill, y, 11);
		final int pw = ink.chip(count, pill, Ink.statusColour(s), Ink.AMBER_INK, x, pb, 3, 11);
		final int after = ink.paragraph(m.verdict(lines, schematic), verdict, Ink.SUMMARY, x + pw + 4, y, w - pw - 4, 11);
		return Math.max(after, y + 11) + 1;
	}
}
