package com.sailingshipwright;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A row of the build list opened in place (the user's pick "B", 2026-12-05): ONE amber frame round the row itself and
 * its details (the user, 2026-12-05: "Hook > mithril within the gold border too"), and in the details what the tier
 * needs (when a level is short), what it changes against what is built, who wants it, the tiers of the part with a key
 * to their dots, the materials as one row of cells and what is missing, then "check inventory" and "wiki". Sizes are
 * the picture's pixels at 150 % text divided by 1.5, the layout unit: words 10.5 px, figures 11 px bold.
 */
final class RowDetails
{
	private static final Color FILL = new Color(11, 38, 72);
	private static final Color SOFT_RULE = new Color(30, 74, 120);
	/** Sizes at 150 % text, in layout units: a change line is 18.75 px high, a material cell 31.5 px; the words 10.5 px. */
	private static final float CHANGE = 12.5f;
	private static final float CELL = 21f;
	static final float WORDS = 10.5f / 1.5f;
	/** The figures of a change and the level it needs, 11 px bold; a line of words is 15 px high. */
	static final float FIGURE = 11f / 1.5f;
	static final float LINE_H = 10f;
	/** A material's picture: 30 x 27 px. */
	private static final float CELL_W = 20f;
	private static final float CELL_H = 18f;
	/** A button's height: 19 px. */
	static final float BUTTON = 19f / 1.5f;

	private RowDetails()
	{
	}

	/** The height the details of {@code r} take in a box {@code w} wide, frame and all. */
	static float height(Ink ink, PanelModel model, PanelModel.BoatView view, Recommend.Row r, int w)
	{
		return run(ink.measuringCopy(), model, view, r, BuildList.FRAME_X, 0f, BuildList.frameWidth(ink, w));
	}

	/**
	 * Paints the row's frame and the details in it: the frame starts at the row's top ({@code rowTop}; the row itself is
	 * drawn by the list, on the panel's ground) and ends under the details, which lie on a darker block of their own.
	 * {@code rowHeight} is the row's own height (a short line on two lines makes it taller). Returns the details' height.
	 */
	static float paint(Ink ink, PanelModel model, PanelModel.BoatView view, Recommend.Row r, float x, float rowTop, float w,
		float rowHeight)
	{
		final float top = rowTop + rowHeight + 1f / 1.5f;
		if (!ink.paint)
		{
			return run(ink, model, view, r, x, top, w);
		}
		final float h = run(ink.measuringCopy(), model, view, r, x, top, w);
		ink.g.setColor(FILL);
		ink.g.fill(new Rectangle2D.Float(x, top, w, h));
		run(ink, model, view, r, x, top, w);
		ink.g.setColor(Ink.AMBER);
		ink.g.setStroke(new BasicStroke(1f / ink.zoom));
		ink.g.draw(new Rectangle2D.Float(x, rowTop, w, top + h - rowTop));
		ink.g.setStroke(Ink.THIN);
		return h;
	}

	private static float run(Ink ink, PanelModel model, PanelModel.BoatView view, Recommend.Row r, float x, float top, float w)
	{
		final float ix = x + 2f;
		final float ir = x + w - 2f;
		final float iw = ir - ix;
		final Part part = r.part;
		final Upgrade u = r.upgrade;
		final Part built = u == null ? null : u.current;
		final Font words = Ink.ui(WORDS, false, 0f);
		final boolean isBuilt = r.kind == Recommend.Kind.BUILT;
		float y = top + 2f;

		// 1. The level it still needs (a built part needs none).
		final String lock = isBuilt ? "" : Upgrade.lockText(part, model.levels);
		if (!lock.isEmpty())
		{
			final String text = "needs " + lock;
			final Font f = ink.shrinkTo(text, Ink.ui(FIGURE, true, 0f), Math.round(iw), WORDS);
			for (String line : ink.wrap(text, f, Math.round(iw)))
			{
				ink.textAt(line, f, Ink.AMBER, ix, y + 8.3f);
				y += LINE_H + 1f;
			}
			y += 1.5f;
		}

		// 2. A facility's own description.
		if ((u == null || u.slot == null) && part.description != null && !part.description.trim().isEmpty())
		{
			final List<String> text = ink.wrap(part.description.trim(), words, Math.round(iw));
			for (String line : isBuilt && text.size() > BUILT_DESCRIPTION ? text.subList(0, BUILT_DESCRIPTION) : text)
			{
				ink.textAt(line, words, Ink.MUTED, ix, y + 7.2f);
				y += LINE_H;
			}
			y += 1.5f;
		}

		// 3. What it changes, against what is built; for a built part, what it gives the boat as it stands.
		y = isBuilt ? gives(ink, part, ix, ir, y) : changes(ink, StatDelta.between(built, part), part, ix, ir, y);

		// 4. Who wants it, and what must be had first.
		if (!isBuilt)
		{
			y = paragraph(ink, r.why, Ink.AMBER, ix, y, iw);
			y = paragraph(ink, r.needs, Ink.LABEL, ix, y, iw);
		}

		// 5. The tiers, and the key to their dots.
		final boolean keyed = u != null && u.tiers.size() >= 2;
		if (keyed)
		{
			final List<Ladder.Rung> rungs = Ladder.rungs(u, model.levels);
			y = tiers(ink, model, view, r, rungs, ix, ir, y);
			y = key(ink, keyKinds(rungs), ix, ir, y);
		}
		if (isBuilt)
		{
			y = nextLine(ink, view, r, model.levels, ix, ir, y);
		}

		// 6. and 7. The materials: one row of cells, or the carry view while the check is on (a built part has none).
		final boolean lit = r.gatherKey != null && r.gatherKey.equals(ink.gatherKey);
		if (!isBuilt && !part.materials.isEmpty())
		{
			if (lit)
			{
				final Gather check = model.materials.gather(part, r.times);
				y = MaterialsTable.paintCarry(ink, model, check, part, ix, y, iw) + 1f;
			}
			else
			{
				ink.fillLine(keyed ? Ink.RULE : SOFT_RULE, ix, y + 1f, ir - 1f);
				y += 3f;
				y = cells(ink, model, r, ix, ir, y);
				final List<Materials.Line> lines = model.materials.lines(part.materials, r.times);
				final boolean missing = lines.stream().anyMatch(l -> l.shortBy() > 0);
				if (missing || Schematics.needed(part))
				{
					y = paragraph(ink, model.materials.verdict(lines, Schematics.needed(part)), Ink.AMBER, ix, y + 1f, iw);
				}
			}
		}

		// 8. The two controls.
		y += 2f;
		y += controls(ink, model, r, lit, ix, ir, y) + 3f;
		return y - top;
	}

	/** A change in words as a sentence, the same in every opened row: "Opens fetid waters." */
	static String asSentence(String s)
	{
		if (s.isEmpty())
		{
			return s;
		}
		final String t = s.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + s.substring(1);
		return t.endsWith(".") ? t : t + ".";
	}

	/** The most lines of a facility's own description a built row's details show. */
	static final int BUILT_DESCRIPTION = 3;

	/**
	 * What a built part gives the boat as it stands: one line a stat it sets, its name at the left and its value at the
	 * right of it (against nothing, so "HULL HP 100" and "BASE SPEED 2.0", not "0 → 100"); a change in words as a sentence.
	 */
	private static float gives(Ink ink, Part part, float ix, float ir, float top)
	{
		float y = top;
		final Font label = Ink.ui(WORDS, false, 0f);
		final Font value = Ink.mono(FIGURE, true);
		final List<StatDelta.Change> changes = StatDelta.between(null, part);
		float labelW = 0f;
		for (StatDelta.Change c : changes)
		{
			if (c.isNumber())
			{
				labelW = Math.max(labelW, Ink.width(ink.g, label, c.label));
			}
		}
		final float valueX = ix + Math.min(labelW + 4f, (ir - ix) * 0.5f);
		boolean any = false;
		for (StatDelta.Change c : changes)
		{
			if (c.isNumber())
			{
				any = true;
				final float base = y + 9f;
				final Font named = ink.shrinkTo(c.label, label, Math.round(valueX - ix - 2f), Ink.SMALL_FLOOR);
				ink.textAt(c.label, named, Ink.LABEL, ix, base);
				final Font f = ink.shrinkTo(c.after, value, Math.round(ir - valueX), Ink.SMALL_FLOOR);
				ink.textAt(c.after, f, Ink.WHITE, valueX, base);
				y += CHANGE;
			}
		}
		for (StatDelta.Change c : changes)
		{
			if (!c.isNumber())
			{
				any = true;
				y = paragraph(ink, asSentence(c.words), Ink.PLAIN, ix, y, ir - ix);
			}
		}
		return any ? y + 1.5f : y;
	}

	/**
	 * The line under a built part's tiers: "upgrade available: adamant" in green when a tier can be built now, else "Next:
	 * adamant at 72" (the level, "C75" when Construction is the one short), or "top tier" when nothing is above. A click
	 * opens that tier's row, as a tier dot does.
	 */
	private static float nextLine(Ink ink, PanelModel.BoatView view, Recommend.Row r, Levels levels, float ix, float ir, float top)
	{
		final Upgrade u = r.upgrade;
		final Font f = Ink.ui(WORDS, false, 0f);
		String text = "Top tier";
		Color colour = Ink.TOP;
		Part target = null;
		if (u != null)
		{
			final List<Ladder.Rung> rungs = Ladder.rungs(u, levels);
			final int best = bestIndex(rungs);
			final int at = u.tiers.indexOf(u.current);
			if (best >= 0)
			{
				target = rungs.get(best).part;
				text = "Upgrade available: " + target.tier();
				colour = Ink.GREEN;
			}
			else if (at >= 0 && at + 1 < u.tiers.size())
			{
				target = u.tiers.get(at + 1);
				text = "Next: " + target.tier() + " at " + Ladder.roadLevelWords(target, levels);
				colour = Ink.AMBER;
			}
		}
		final float base = top + 8.2f;
		final Font sized = ink.shrinkTo(text, f, Math.round(ir - ix), Ink.SMALL_FLOOR);
		ink.textAt(text, sized, colour, ix, base);
		if (target != null)
		{
			Recommend.Row to = view.roadFor(ink.listAll).ofTier(u.tag, target.row);
			if (to == null)
			{
				to = view.roadFor(ink.listAll).firstOf(u.tag);
			}
			if (to != null)
			{
				final String id = to.id();
				ink.region(new Rectangle(Math.round(ix), Math.round(top), Math.round(ir - ix), Math.round(LINE_H)),
					() -> ink.openRow.accept(id), Collections.emptyList());
			}
		}
		return top + LINE_H + 2f;
	}

	private static float paragraph(Ink ink, String text, Color colour, float x, float y, float w)
	{
		if (text.isEmpty())
		{
			return y;
		}
		final Font f = Ink.ui(WORDS, false, 0f);
		float yy = y;
		for (String line : ink.wrap(text, f, Math.round(w)))
		{
			ink.textAt(line, f, colour, x, yy + 7.2f);
			yy += LINE_H;
		}
		return yy + 1f;
	}

	/** One line a stat that changes: its name, before and after (the after in amber), the chip at the right. */
	private static float changes(Ink ink, List<StatDelta.Change> changes, Part part, float ix, float ir, float top)
	{
		float y = top;
		final Font label = Ink.ui(WORDS, false, 0f);
		final Font chipFont = Ink.mono(FIGURE, true);
		// The figures start where the widest label ends (a label may not take more than half the line).
		float labelW = 0f;
		for (StatDelta.Change c : changes)
		{
			if (c.isNumber())
			{
				labelW = Math.max(labelW, Ink.width(ink.g, label, c.label));
			}
		}
		final float valueX = ix + Math.min(labelW + 4f, (ir - ix) * 0.5f);
		boolean any = false;
		for (StatDelta.Change c : changes)
		{
			if (!c.isNumber())
			{
				continue;
			}
			any = true;
			final float base = y + 9f;
			final Color colour = c.worse ? Ink.RED : Ink.AMBER;
			final Font named = ink.shrinkTo(c.label, label, Math.round(valueX - ix - 2f), Ink.SMALL_FLOOR);
			ink.textAt(c.label, named, Ink.LABEL, ix, base);
			float chip = 0f;
			if (!c.chip.isEmpty())
			{
				chip = ink.chipRight(c.chip, chipFont, colour, Ink.AMBER_INK, Math.round(ir), Math.round(base), 2, 11) + 3f;
			}
			final String pair = c.before + " → " + c.after;
			final Font f = ink.shrinkTo(pair, Ink.mono(FIGURE, true), Math.round(ir - chip - valueX), Ink.SMALL_FLOOR);
			final float afterX = ink.textAt(c.before, f, Ink.WHITE, valueX, base);
			ink.textAt(" → " + c.after, f, colour, afterX, base);
			y += CHANGE;
		}
		for (StatDelta.Change c : changes)
		{
			if (!c.isNumber())
			{
				any = true;
				y = paragraph(ink, asSentence(c.words), Ink.PLAIN, ix, y, ir - ix);
			}
		}
		if (!any)
		{
			final String s = Wording.sentence(part);
			y = paragraph(ink, asSentence(s.isEmpty() ? Wording.NO_CHANGE : s), Ink.PLAIN, ix, y, ir - ix);
		}
		return y + 1.5f;
	}

	/** The index of the best tier you can build now (the one the green dot is on), or -1. */
	private static int bestIndex(List<Ladder.Rung> rungs)
	{
		int best = -1;
		for (int i = 0; i < rungs.size(); i++)
		{
			if (rungs.get(i).kind == Ladder.Kind.READY)
			{
				best = i;
			}
		}
		return best;
	}

	/**
	 * The part's tiers on one line: a small blue dot for each tier behind you, a white dot with "✓ name" for the built
	 * tier, a green dot with its name for the best tier you can build, a small hollow green dot for a buildable tier
	 * you would skip, a grey ring with its level in amber for a locked one. A click on a tier above the built one opens it:
	 * its row on the road, or for a tier you would skip, this row on that tier (its dot then has an amber ring and its
	 * name). Resting the mouse on any tier shows its card.
	 */
	private static float tiers(Ink ink, PanelModel model, PanelModel.BoatView view, Recommend.Row r, List<Ladder.Rung> rungs,
		float ix, float ir, float top)
	{
		final Upgrade u = r.upgrade;
		final float first = ix + 5f;
		final float last = ir - 5f;
		final float step = (last - first) / (rungs.size() - 1);
		final float cy = top + 5.5f;
		if (ink.paint)
		{
			ink.g.setColor(Ink.RULE);
			ink.g.setStroke(new BasicStroke(0.67f));
			ink.g.draw(new Line2D.Float(first, cy, last, cy));
		}
		final int best = bestIndex(rungs);
		final Font name = Ink.ui(WORDS, false, 0f);
		final List<Label> labels = new ArrayList<>();
		for (int i = 0; i < rungs.size(); i++)
		{
			final Ladder.Rung rung = rungs.get(i);
			final float cx = first + i * step;
			if (ink.paint)
			{
				ink.g.setStroke(new BasicStroke(0.8f));
				switch (rung.kind)
				{
					case PAST:
						ink.g.setColor(Ink.BEST);
						ink.g.fill(new Ellipse2D.Float(cx - 1.67f, cy - 1.67f, 3.33f, 3.33f));
						break;
					case BUILT:
						ink.g.setColor(Ink.WHITE);
						ink.g.fill(new Ellipse2D.Float(cx - 3.75f, cy - 3.75f, 7.5f, 7.5f));
						break;
					case READY:
						if (i == best)
						{
							ink.g.setColor(Ink.GREEN);
							ink.g.fill(new Ellipse2D.Float(cx - 4.4f, cy - 4.4f, 8.8f, 8.8f));
						}
						else
						{
							ink.g.setColor(FILL);
							ink.g.fill(new Ellipse2D.Float(cx - 2.9f, cy - 2.9f, 5.8f, 5.8f));
							ink.g.setColor(Ink.GREEN);
							ink.g.setStroke(new BasicStroke(1.2f));
							ink.g.draw(new Ellipse2D.Float(cx - 2.9f, cy - 2.9f, 5.8f, 5.8f));
							if (rung.part == r.part)
							{
								ink.g.setColor(Ink.AMBER);
								ink.g.draw(new Ellipse2D.Float(cx - 4.9f, cy - 4.9f, 9.8f, 9.8f));
							}
						}
						break;
					default:
						ink.g.setColor(FILL);
						ink.g.fill(new Ellipse2D.Float(cx - 3.3f, cy - 3.3f, 6.6f, 6.6f));
						ink.g.setColor(Ink.LINE_DIM);
						ink.g.setStroke(new BasicStroke(1.1f));
						ink.g.draw(new Ellipse2D.Float(cx - 3.3f, cy - 3.3f, 6.6f, 6.6f));
						break;
				}
				ink.g.setStroke(Ink.THIN);
			}
			final String under = rung.kind == Ladder.Kind.BUILT ? "✓ " + rung.part.tier()
				: i == best || rung.kind == Ladder.Kind.READY && rung.part == r.part ? rung.part.tier() : rung.kind == Ladder.Kind.LOCKED ? rung.under : "";
			if (!under.isEmpty())
			{
				final Color colour = rung.kind == Ladder.Kind.BUILT ? Ink.WHITE : rung.kind == Ladder.Kind.READY ? Ink.GREEN
					: Ink.AMBER;
				final int room = rung.kind == Ladder.Kind.BUILT ? Math.round(step * 1.7f) : Math.round(step) - 1;
				// The one place type steps down below 10.5 px: seven tiers leave a name about 20 units, so a long one gives way (to 9 px).
				final Font sized = ink.shrinkTo(under, name, room, Ink.SMALL_FLOOR);
				labels.add(new Label(under, sized, colour, Ink.width(ink.g, sized, under), cx));
			}
			if (rung.kind == Ladder.Kind.READY || rung.kind == Ladder.Kind.LOCKED)
			{
				final Recommend.Row target = view.roadFor(ink.listAll).pick(u.tag, rung.part.row);
				final String id = target == null ? null : target.id();
				final String hint = target == null ? "" : target == r ? ""
					: rung.kind == Ladder.Kind.READY ? "Click to pick this tier." : "Click to open it in the list.";
				ink.button(new Rectangle(Math.round(cx - step / 2f), Math.round(top), Math.round(step), 20),
					id == null || target == r ? null : () -> ink.openRow.accept(id), PartCard.wiki(model, rung.part.name),
					PartCard.tierCard(model, u, rung, hint));
			}
		}
		// The words under the dots, kept inside the frame and clear of each other: a label that meets its neighbour is
		// pushed along, and from the right edge back.
		// When two words would meet on a row the next goes on the row under it (up to three rows), never over its neighbour.
		// First on one row: a word that meets its neighbour is pushed along, and from the right edge back.
		float pushed = ix - 3f;
		for (Label l : labels)
		{
			l.x = Math.max(Math.max(ix, l.centre - l.width / 2f), pushed + 3f);
			pushed = l.x + l.width;
		}
		float limit = ir;
		for (int i = labels.size() - 1; i >= 0; i--)
		{
			final Label l = labels.get(i);
			l.x = Math.min(l.x, limit - l.width);
			limit = l.x - 3f;
		}
		boolean oneRow = !labels.isEmpty() && labels.get(0).x >= ix - 0.01f;
		for (int i = 0; i + 1 < labels.size(); i++)
		{
			oneRow &= labels.get(i).x + labels.get(i).width + 2.9f <= labels.get(i + 1).x;
		}
		int deepest = 0;
		if (!oneRow)
		{
			final float[] edge = {ix - 3f, ix - 3f, ix - 3f};
			for (Label l : labels)
			{
				final float want = Math.max(ix, Math.min(ir - l.width, l.centre - l.width / 2f));
				int row = 0;
				while (row < edge.length - 1 && want < edge[row] + 3f)
				{
					row++;
				}
				l.row = row;
				l.x = Math.max(want, edge[row] + 3f);
				edge[row] = l.x + l.width;
				deepest = Math.max(deepest, row);
			}
		}
		for (Label l : labels)
		{
			ink.textAt(l.text, l.font, l.colour, l.x, cy + 13f + LABEL_ROW * l.row);
		}
		return top + 21f + LABEL_ROW * deepest;
	}

	/** The distance between two rows of tier names under the dots. */
	private static final float LABEL_ROW = 8f;

	/** What a dot of the ladder can mean, in the order the key lists them. */
	enum KeyKind
	{
		BUILT("built now"),
		BEST("upgrade available"),
		ALSO("also available"),
		LEVEL("needs level"),
		OLDER("older");

		final String words;

		KeyKind(String words)
		{
			this.words = words;
		}
	}

	/** The kinds of dot that appear in {@code rungs}, in the key's fixed order. */
	static List<KeyKind> keyKinds(List<Ladder.Rung> rungs)
	{
		final int best = bestIndex(rungs);
		final boolean[] has = new boolean[KeyKind.values().length];
		for (int i = 0; i < rungs.size(); i++)
		{
			switch (rungs.get(i).kind)
			{
				case PAST:
					has[KeyKind.OLDER.ordinal()] = true;
					break;
				case BUILT:
					has[KeyKind.BUILT.ordinal()] = true;
					break;
				case READY:
					has[(i == best ? KeyKind.BEST : KeyKind.ALSO).ordinal()] = true;
					break;
				default:
					has[KeyKind.LEVEL.ordinal()] = true;
					break;
			}
		}
		final List<KeyKind> out = new ArrayList<>();
		for (KeyKind k : KeyKind.values())
		{
			if (has[k.ordinal()])
			{
				out.add(k);
			}
		}
		return out;
	}

	/**
	 * What each dot of the ladder means: a thin rule, then the kinds that appear above, two to a line, each a small copy of
	 * its dot and its words in the muted colour. Nothing when there are none. Returns the y under it.
	 */
	private static float key(Ink ink, List<KeyKind> kinds, float ix, float ir, float top)
	{
		if (kinds.isEmpty())
		{
			return top;
		}
		ink.fillLine(Ink.RULE, ix, top + 0.5f, ir - 1f);
		final Font words = Ink.ui(WORDS, false, 0f);
		final float column = (ir - ix) * 0.47f;
		// Two to a line unless a kind's words would run into the next column: then one to a line.
		boolean single = false;
		for (int n = 0; n < kinds.size(); n++)
		{
			final float room = n % 2 == 0 ? column - 1f : ir - ix - column - 1f;
			single |= 2f + 9.5f + Ink.width(ink.g, words, kinds.get(n).words) > room;
		}
		final int perLine = single ? 1 : 2;
		float y = top + 2.5f;
		for (int n = 0; n < kinds.size(); n++)
		{
			final int col = n % perLine;
			if (col == 0 && n > 0)
			{
				y += LINE_H;
			}
			final float x = ix + 2f + col * column;
			final float cy = y + 3.9f;
			if (ink.paint)
			{
				keyDot(ink, kinds.get(n), x + 3.5f, cy);
			}
			ink.textAt(kinds.get(n).words, words, Ink.MUTED, x + 9.5f, y + 7.2f);
		}
		return y + LINE_H + 1f;
	}

	/** A small copy of a ladder dot, centred on (cx, cy). */
	private static void keyDot(Ink ink, KeyKind kind, float cx, float cy)
	{
		ink.g.setStroke(new BasicStroke(0.8f));
		switch (kind)
		{
			case BUILT:
				ink.g.setColor(Ink.WHITE);
				ink.g.fill(new Ellipse2D.Float(cx - 2.8f, cy - 2.8f, 5.6f, 5.6f));
				break;
			case BEST:
				ink.g.setColor(Ink.GREEN);
				ink.g.fill(new Ellipse2D.Float(cx - 3f, cy - 3f, 6f, 6f));
				break;
			case ALSO:
				ink.g.setColor(FILL);
				ink.g.fill(new Ellipse2D.Float(cx - 2f, cy - 2f, 4f, 4f));
				ink.g.setColor(Ink.GREEN);
				ink.g.setStroke(new BasicStroke(1f));
				ink.g.draw(new Ellipse2D.Float(cx - 2f, cy - 2f, 4f, 4f));
				break;
			case LEVEL:
				ink.g.setColor(FILL);
				ink.g.fill(new Ellipse2D.Float(cx - 2.7f, cy - 2.7f, 5.4f, 5.4f));
				ink.g.setColor(Ink.LINE_DIM);
				ink.g.setStroke(new BasicStroke(1f));
				ink.g.draw(new Ellipse2D.Float(cx - 2.7f, cy - 2.7f, 5.4f, 5.4f));
				break;
			default:
				ink.g.setColor(Ink.BEST);
				ink.g.fill(new Ellipse2D.Float(cx - 1.5f, cy - 1.5f, 3f, 3f));
				break;
		}
		ink.g.setStroke(Ink.THIN);
	}

	/** A word under a tier's dot: where it is centred, and where it ends up after it is kept clear of the others. */
	private static final class Label
	{
		final String text;
		final Font font;
		final Color colour;
		final float width;
		final float centre;
		float x;
		int row;

		Label(String text, Font font, Color colour, float width, float centre)
		{
			this.text = text;
			this.font = font;
			this.colour = colour;
			this.width = width;
			this.centre = centre;
		}
	}

	/** The materials as one row of cells (the picture, then have/need), wrapped when they do not fit. */
	private static float cells(Ink ink, PanelModel model, Recommend.Row r, float ix, float ir, float top)
	{
		final Font count = Ink.mono(FIGURE, true);
		final Holdings h = model.materials.holdings();
		final List<Materials.Line> lines = model.materials.lines(r.part.materials, r.times);
		final float textX = CELL_W + 2f;
		float mx = ix;
		float y = top;
		for (Materials.Line l : lines)
		{
			final String text = Materials.amount(l.have) + "/" + Materials.amount(l.need);
			final float tw = Ink.width(ink.g, count, text);
			final float cellW = textX + tw + 6f;
			if (mx > ix && mx + cellW - 6f > ir)
			{
				mx = ix;
				y += CELL;
			}
			final Image picture = model.picture(l.itemId);
			if (picture != null && ink.paint)
			{
				BuildList.drawImage(ink, picture, mx, y + (CELL - CELL_H) / 2f, CELL_W, CELL_H);
			}
			ink.textAt(text, count, Ink.statusColour(l.status()), mx + textX, y + CELL / 2f + 2.6f);
			final List<String> wiki = new ArrayList<>();
			if (model.wikiOnRightClick)
			{
				wiki.add(l.name);
				wiki.add(r.part.name);
			}
			ink.region(new Rectangle(Math.round(mx), Math.round(y), Math.round(textX + tw + 2f), Math.round(CELL)), wiki,
				HoverCard.Content.material(l, picture, r.part.name, h.bankSeen, model.wikiOnRightClick));
			mx += cellW;
		}
		return y + CELL;
	}

	/** "check inventory" at the left, "wiki ›" at the right. */
	private static float controls(Ink ink, PanelModel model, Recommend.Row r, boolean lit, float ix, float ir, float y)
	{
		final Font f = Ink.ui(WORDS, false, 0f);
		float used = BUTTON;
		float wikiY = y;
		if (!r.part.materials.isEmpty() && r.gatherKey != null)
		{
			final String text = lit ? "checking inventory" : "check inventory";
			final float bw = 12.5f + Ink.width(ink.g, f, text) + 4f;
			if (bw + 4f + Ink.width(ink.g, f, "wiki ›") + 4f > ir - ix)
			{
				// Side by side they would meet: "wiki ›" goes on a line of its own under the button.
				wikiY = y + BUTTON + 1f;
				used = BUTTON + 1f + BUTTON;
			}
			final Rectangle rect = new Rectangle(Math.round(ix), Math.round(y), Math.round(bw), Math.round(BUTTON));
			final Gather check = model.materials.gather(r.part, r.times);
			if (ink.paint)
			{
				final Rectangle2D.Float box = new Rectangle2D.Float(ix, y, bw, BUTTON);
				if (lit)
				{
					ink.g.setColor(Ink.AMBER);
					ink.g.fill(box);
				}
				ink.g.setColor(Ink.AMBER);
				ink.g.setStroke(new BasicStroke(0.67f));
				ink.g.draw(box);
				ink.g.setColor(lit ? Ink.AMBER_INK : Ink.AMBER);
				if (lit)
				{
					// A tick drawn as lines, so no font has to carry the glyph.
					ink.g.setStroke(new BasicStroke(1.1f));
					ink.g.draw(new java.awt.geom.Line2D.Float(ix + 3.3f, y + 6.6f, ix + 5.2f, y + 8.7f));
					ink.g.draw(new java.awt.geom.Line2D.Float(ix + 5.2f, y + 8.7f, ix + 9.2f, y + 3.6f));
				}
				else
				{
					ink.g.draw(new Rectangle2D.Float(ix + 3.5f, y + 3.5f, 5.67f, 5.67f));
				}
				ink.g.setStroke(Ink.THIN);
			}
			ink.textAt(text, f, lit ? Ink.AMBER_INK : Ink.AMBER, ix + 12.5f, y + 9f);
			final String key = r.gatherKey;
			final boolean ready = check.ready();
			ink.button(rect, () -> ink.gatherClick.accept(key), HoverCard.Content.tip(lit ? "Inventory check: on" : "Inventory check",
				lit ? "Click to turn it off. Closing this row or the bank turns it off too."
					: ready ? "You carry everything this part needs. Click to mark it in your inventory."
					: "Click to mark this part's materials in your inventory and bank."));
		}
		final String wiki = "wiki ›";
		final Font wf = Ink.ui(WORDS, false, 0f);
		final float ww = Ink.width(ink.g, wf, wiki);
		ink.textAt(wiki, wf, Ink.AMBER, ir - 1f - ww, wikiY + 9f);
		final String name = r.part.name;
		ink.region(new Rectangle(Math.round(ir - 1f - ww - 2f), Math.round(wikiY), Math.round(ww + 4f), Math.round(BUTTON)),
			() -> ink.browse.accept(WikiLinks.searchUrl(name)), Collections.emptyList());
		return used;
	}
}
