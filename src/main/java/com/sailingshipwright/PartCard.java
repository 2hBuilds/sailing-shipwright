package com.sailingshipwright;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The selected card (CSS .card, .ch1, .fx, .nx): what the selected part or free hotspot is, what the upgrade does
 * (before -> after, the effect in big amber), its levels, the tier after it and its materials.
 */
final class PartCard
{
	private static final int PAD_X = 5;
	private static final float FX = 15f;

	private PartCard()
	{
	}

	/** The card for an upgrade; returns the y under it. */
	static int paint(Ink ink, PanelModel model, Boat boat, Upgrade u, int x0, int top, int w)
	{
		final int x = x0 + PAD_X;
		final int iw = w - 2 * PAD_X;
		ink.ground("card", Ink.CARD, x0, top, w);
		int y = top + 3;

		// Header: tag, name, current ▸ target, levels.
		final Font name = Ink.ui(11.5f, true, 0.9f);
		final int b = ink.baseline(name, y, 15);
		final Font tagFont = Ink.mono(u.tag.length() > 1 ? 8.5f : 10f, true);
		final int tagW = Math.max(14, ink.textWidth(tagFont, u.tag) + 4);
		ink.fill(Ink.AMBER, x, y, tagW, 14);
		ink.textCentre(u.tag, tagFont, Ink.AMBER_INK, x + tagW / 2, y + 11);
		final Part shown = u.current != null ? u.current : u.target;
		String right = "";
		Color rightColour = Ink.GREEN;
		if (u.state == Upgrade.State.READY)
		{
			right = u.target.sailing + "/" + u.target.construction + " ✓";
		}
		else if (u.state == Upgrade.State.LOCKED)
		{
			right = u.target.sailing + "/" + u.target.construction + (u.ahead ? " ✗" : "");
			rightColour = u.ahead ? Ink.RED : Ink.LABEL;
		}
		// The box button takes the top-right corner; the levels sit one step left of it.
		final String key = u.target == null || u.target.materials.isEmpty() ? null : PanelModel.key(boat, u);
		final Gather check = key == null ? null : model.materials.gather(u.target.materials, u.count());
		final int levelsRight = key == null ? x + iw : x + iw - 17;
		if (key != null)
		{
			boxButton(ink, key, check, x + iw - 12, y + 1);
		}
		final int rx = right.isEmpty() ? levelsRight : ink.textRight(right, Ink.mono(8f, false), rightColour, levelsRight, b);
		int hx = ink.fitText(u.title, name, Ink.WHITE, x + tagW + 4, b, rx - x - tagW - 8) + 5;
		ink.region(new Rectangle(x, y, hx - x, 15), null,
			wiki(model, shown.name));
		final Font tierFont = Ink.ui(8.5f, false, 0f);
		final String now = u.current == null ? "none" : u.current.tier();
		final String target = u.target != null ? u.target.tier().toUpperCase(Locale.ROOT) : "";
		final int tierW = ink.textWidth(tierFont, now + (target.isEmpty() ? "" : " ▸ ")) + ink.textWidth(Ink.ui(8.5f, true, 0.4f), target);
		if (hx + tierW > rx - 4)
		{
			y += 15;
			hx = x + tagW + 4;
		}
		final int tb = ink.baseline(tierFont, y, 15);
		int tx = ink.text(now, tierFont, Ink.MUTED, hx, tb);
		if (!target.isEmpty())
		{
			tx = ink.text(" ▸ ", tierFont, Ink.MUTED, tx, tb);
			final int ts = tx;
			tx = ink.text(target, Ink.ui(8.5f, true, 0.4f), u.state == Upgrade.State.LOCKED && !u.ahead ? Ink.LABEL : Ink.AMBER, tx, tb);
			ink.region(new Rectangle(ts, y, tx - ts, 15), null, wiki(model, u.target.name));
		}
		y += 16;
		// The game's own description of the part, where a hover card used to show it.
		final Part described = u.target != null ? u.target : u.current;
		if (described != null && !described.description.isEmpty())
		{
			y = ink.paragraph(described.description, Ink.ui(7.5f, false, 0.2f), Ink.MUTED, x, y, iw, 10);
		}
		if (!u.hotspots.isEmpty())
		{
			y = ink.paragraph("on hotspot " + spots(u.hotspots) + (u.isCargo() ? ", inside the hull" : ""),
				Ink.ui(7.5f, false, 0.3f), Ink.MUTED, x, y, iw, 10);
		}
		if (u.state == Upgrade.State.LOCKED && u.ahead)
		{
			// A tier picked on the ladder that the levels do not allow yet.
			y = ink.paragraph("needs " + u.lockText(model.levels), Ink.ui(8.5f, true, 0.3f), Ink.LABEL, x, y, iw, 12);
		}
		else if (u.state == Upgrade.State.LOCKED)
		{
			// Nothing to build yet: the best for your levels is built; the next tier is close. Blue, as MAX is.
			y = ink.paragraph("the best you can build at Sailing " + model.levels.sailing + " · next "
				+ u.target.tier() + ": " + u.lockText(model.levels), Ink.ui(8.5f, true, 0.3f), Ink.LABEL, x, y, iw, 12);
		}

		if (u.state == Upgrade.State.READY || u.state == Upgrade.State.LOCKED)
		{
			y = changes(ink, u.changes, u.target, x, y, iw, u.state == Upgrade.State.LOCKED && !u.ahead ? Ink.LABEL : Ink.AMBER);
			// The step over the tier in between, when the shown tier is two or more above the built one.
			final String step = stepLine(u);
			if (!step.isEmpty())
			{
				y = ink.paragraph(step, Ink.ui(7.5f, false, 0.3f), Ink.MUTED, x, y + 1, iw, 11);
			}
			y = ladder(ink, model, u, x, y, iw);
			y = key != null && key.equals(ink.gatherKey)
				? MaterialsTable.paintCarry(ink, model, check, u.target, x, y, iw)
				: MaterialsTable.paint(ink, model, u.target.materials, u.count(), Schematics.needed(u.target),
				u.target.name, x, y, iw);
		}
		else if (u.state == Upgrade.State.MAX)
		{
			y = ink.paragraph("the best you can build at Sailing " + model.levels.sailing, Ink.ui(9f, false, 0f), Ink.PLAIN, x, y, iw, 11.5f);
			y = ink.paragraph("next " + u.next.tier() + " @ Sailing " + u.next.sailing + ": "
				+ Wording.summary(StatDelta.between(u.current, u.next), u.next), Ink.ui(7.5f, false, 0.3f), Ink.MUTED, x, y + 1, iw, 11);
			y = ladder(ink, model, u, x, y, iw);
		}
		else
		{
			y = ink.paragraph("the top tier - nothing above it", Ink.ui(9f, false, 0f), Ink.PLAIN, x, y, iw, 11.5f);
			y = ladder(ink, model, u, x, y, iw);
		}
		y += 4;
		frame(ink, x0, top, w, y - top, "card", u.ahead && u.state == Upgrade.State.LOCKED);
		return y;
	}

	/** The card for a free hotspot: every option with its effect and materials, the best pick tagged. */
	static int paintSpot(Ink ink, PanelModel model, PanelModel.BoatView view, int index, int x0, int top, int w)
	{
		final Boat.Hotspot h = view.boat.hotspots.get(index);
		final List<HotspotAdvisor.Option> options = view.freeOptions.getOrDefault(index, Collections.emptyList());
		final HotspotAdvisor.Option best = HotspotAdvisor.bestPick(options, model.materials);
		final int x = x0 + PAD_X;
		final int iw = w - 2 * PAD_X;
		ink.ground("card", Ink.CARD, x0, top, w);
		int y = top + 4;
		final Font name = Ink.ui(11.5f, true, 0.9f);
		final int b = ink.baseline(name, y, 15);
		if (ink.paint)
		{
			ink.g.setColor(Ink.AMBER);
			ink.g.fillOval(x, y, 15, 15);
		}
		ink.textCentre(String.valueOf(h.number()), Ink.mono(h.number() > 9 ? 7.5f : 9f, true), Ink.AMBER_INK, x + 7, y + 11);
		final int nx = ink.fitText(HotspotAdvisor.kind(h.options), name, Ink.WHITE, x + 20, b, iw - 20);
		y += 16;
		final String fits = "free · " + options.size() + (options.size() == 1 ? " thing fits" : " things fit");
		if (nx + ink.textWidth(Ink.ui(8.5f, false, 0f), fits) + 6 <= x + iw)
		{
			ink.text(fits, Ink.ui(8.5f, false, 0f), Ink.AMBER, nx + 6, b);
		}
		else
		{
			y = ink.paragraph(fits, Ink.ui(8.5f, false, 0f), Ink.AMBER, x, y, iw, 11);
		}
		if (options.isEmpty())
		{
			y = ink.paragraph("nothing you can build fits here yet", Ink.ui(9f, false, 0f), Ink.MUTED, x, y + 2, iw, 11.5f);
		}
		for (HotspotAdvisor.Option o : options)
		{
			y += 5;
			final int oTop = y;
			final int ox = x + 5;
			final int ow = iw - 10;
			ink.ground("opt" + o.part.row, new Color(9, 33, 62, 120), x, oTop, iw);
			if (o == best)
			{
				final Font tag = Ink.ui(7f, true, 0.6f);
				final int tw = ink.textWidth(tag, "★ BEST PICK · ready to build now") + 8;
				ink.fill(Ink.AMBER, x, y, tw, 10);
				ink.text("★ BEST PICK · ready to build now", tag, Ink.AMBER_INK, x + 4, y + 8);
				y += 10;
			}
			y += 2;
			final Font on = Ink.ui(9.5f, true, 0.6f);
			final int ob = ink.baseline(on, y, 14);
			final String req = o.part.sailing + "/" + o.part.construction + (o.buildable ? " ✓" : "");
			final String key = o.part.materials.isEmpty() ? null : PanelModel.key(view.boat, index, o.part);
			final Gather check = key == null ? null : model.materials.gather(o.part.materials, 1);
			if (key != null)
			{
				boxButton(ink, key, check, ox + ow - 14, y + 2);
			}
			final int rx = ink.textRight(req, Ink.mono(8f, false), o.buildable ? Ink.GREEN : Ink.LABEL,
				key == null ? ox + ow : ox + ow - 19, ob);
			final String title = (o.ordinal.isEmpty() ? o.part.name : o.ordinal + " " + o.part.name).toUpperCase(Locale.ROOT);
			final int ex = ink.fitText(title, on, o.buildable ? Ink.WHITE : Ink.LABEL, ox, ob, rx - ox - 6);
			ink.region(new Rectangle(ox, y, ex - ox, 14), null, wiki(model, o.part.name));
			y += 14;
			final String sub = !o.lock.isEmpty() ? o.lock
				: o.schematic ? "needs a schematic"
				: Families.CANNON.equals(o.part.family()) ? "the best you can build · a boat holds at most 2"
				: "the best you can build";
			y = ink.paragraph(sub, Ink.ui(7.5f, false, 0.3f), o.lock.isEmpty() ? Ink.MUTED : Ink.LABEL, ox, y, ow, 10);
			if (!o.part.description.isEmpty())
			{
				y = ink.paragraph(o.part.description, Ink.ui(7.5f, false, 0.2f), Ink.MUTED, ox, y, ow, 10);
			}
			y = changes(ink, o.changes, o.part, ox, y, ow, o.buildable ? Ink.AMBER : Ink.LABEL);
			y = key != null && key.equals(ink.gatherKey)
				? MaterialsTable.paintCarry(ink, model, check, o.part, ox, y, ow)
				: MaterialsTable.paint(ink, model, o.part.materials, 1, o.schematic, o.part.name, ox, y, ow);
			y += 4;
			ink.measured("opt" + o.part.row, y - oTop);
			ink.box(o == best ? Ink.AMBER : Ink.LABEL, Ink.THIN, x, oTop, iw - 1, y - oTop);
		}
		y += 5;
		frame(ink, x0, top, w, y - top, "card");
		return y;
	}

	/** Number rows (label, before → after, chip) in the .fx grid, then plain-words lines; returns the y under them. */
	private static int changes(Ink ink, List<StatDelta.Change> changes, Part target, int x, int top, int w, Color tone)
	{
		int y = top;
		final Font label = Ink.ui(8.5f, false, 0.35f);
		final Font before = Ink.mono(12f, false);
		final Font arrow = Ink.mono(11f, true);
		final Font after = Ink.mono(13f, true);
		final Font chip = Ink.mono(9f, true);
		final int labelW = Math.min(62, w / 3);
		final int beforeRight = x + labelW + 30;
		boolean words = false;
		for (StatDelta.Change c : changes)
		{
			if (!c.isNumber())
			{
				continue;
			}
			final int b = ink.baseline(after, y, FX);
			final Color colour = c.worse ? Ink.RED : tone;
			ink.fitText(c.label, label, Ink.LABEL, x, b, labelW);
			ink.textRight(c.before, ink.shrink(c.before, before, 30), Ink.SOFT, beforeRight, b);
			ink.textCentre("→", arrow, colour, beforeRight + 7, b);
			final int chipW = c.chip.isEmpty() ? 0 : ink.textWidth(chip, c.chip) + 6;
			ink.text(c.after, ink.shrink(c.after, after, x + w - chipW - beforeRight - 16), colour, beforeRight + 14, b);
			if (!c.chip.isEmpty())
			{
				ink.chipRight(c.chip, chip, colour, Ink.AMBER_INK, x + w, b, 3, 12);
			}
			y += Math.round(FX);
		}
		final Font plain = Ink.ui(9f, false, 0f);
		for (StatDelta.Change c : changes)
		{
			if (!c.isNumber())
			{
				y = ink.paragraph("= " + c.words, plain, Ink.PLAIN, x, y, w, 11.5f);
				words = true;
			}
		}
		if (y == top || (!words && changes.stream().noneMatch(StatDelta.Change::isNumber)))
		{
			final String s = Wording.sentence(target);
			y = ink.paragraph("= " + (s.isEmpty() ? Wording.NO_CHANGE : s), plain, Ink.PLAIN, x, y, w, 11.5f);
		}
		return y;
	}

	/**
	 * The inventory-check button: a small crate, 12 px. At rest it is light blue, or green when the inventory already
	 * holds everything; lit (the check is on for this part) it sits on a filled square, amber or green. A click
	 * lights it or puts it out. It has no words, so it says what it is once the mouse has rested on it.
	 */
	static void boxButton(Ink ink, String key, Gather check, int x, int y)
	{
		final boolean lit = key.equals(ink.gatherKey);
		final boolean ready = check.ready();
		final Rectangle r = new Rectangle(x - 2, y - 2, 16, 16);
		final Color tone = ready ? Ink.GREEN : lit ? Ink.AMBER : Ink.LABEL;
		if (lit)
		{
			ink.fill(tone, r.x, r.y, r.width, r.height);
		}
		else
		{
			ink.rowHighlight(r);
		}
		if (ink.paint)
		{
			ink.g.setColor(lit ? Ink.AMBER_INK : tone);
			ink.g.setStroke(new BasicStroke(1f));
			ink.g.drawRect(x + 1, y + 4, 10, 7);
			ink.g.drawPolyline(new int[]{x + 1, x + 3, x + 9, x + 11}, new int[]{y + 4, y + 1, y + 1, y + 4}, 4);
			ink.g.drawLine(x + 4, y + 7, x + 8, y + 7);
		}
		ink.button(r, () -> ink.gatherClick.accept(key), HoverCard.Content.tip(lit ? "Inventory check: on" : "Inventory check",
			lit ? "Click to turn it off. Selecting another part turns it off too."
				: ready ? "You carry everything this part needs. Click to check it in game."
				: "Click to check your inventory and bank for what this part needs."));
	}

	/** The amber frame, the pointer up to the drawing and the SELECTED tag. */
	/**
	 * What the shown tier adds over the tier just under it, in one line - "over mahogany: HP +30" - when that tier is
	 * itself above the built one; "" when the shown tier is the very next one. The rows above compare with what is
	 * built; this answers "build the tier in between now, or wait?".
	 */
	static String stepLine(Upgrade u)
	{
		final Part before = Ladder.before(u);
		return before == null ? "" : "over " + before.tier() + ": " + Wording.summary(StatDelta.between(before, u.target), u.target);
	}

	/**
	 * The tier ladder (the user's pick, 2026-12-05): a dot for every tier of the part - small for the ones behind
	 * you, big for the built one, a green ring for one you can build, a grey ring with its level for a locked one -
	 * and an amber ring round the tier the card is showing. A click on a tier above the built one shows that tier in
	 * the card; resting the mouse on it shows its card. Nothing is drawn for a part with one tier.
	 */
	static int ladder(Ink ink, PanelModel model, Upgrade u, int x, int top, int w)
	{
		final List<Ladder.Rung> rungs = Ladder.rungs(u, model.levels);
		if (rungs.isEmpty())
		{
			return top;
		}
		final int y = top + 8;
		final int first = x + 12;
		final int last = x + w - 12;
		final float step = (last - first) / (float) (rungs.size() - 1);
		ink.line(Ink.RULE, Ink.THIN, first, y, last, y);
		final Font nameFont = Ink.ui(6.5f, false, 0f);
		final Font underFont = Ink.mono(6.5f, true);
		for (int i = 0; i < rungs.size(); i++)
		{
			final Ladder.Rung r = rungs.get(i);
			final int cx = Math.round(first + i * step);
			final Color colour = r.shown ? Ink.AMBER : r.kind == Ladder.Kind.BUILT ? Ink.LABEL
				: r.kind == Ladder.Kind.READY ? Ink.GREEN : Ink.LINE_DIM;
			if (ink.paint)
			{
				ink.g.setStroke(new BasicStroke(1f));
				if (r.kind == Ladder.Kind.BUILT)
				{
					ink.g.setColor(Ink.LABEL);
					ink.g.fillOval(cx - 4, y - 4, 9, 9);
				}
				else if (r.kind == Ladder.Kind.PAST)
				{
					ink.g.setColor(Ink.LINE_DIM);
					ink.g.fillOval(cx - 2, y - 2, 5, 5);
				}
				else
				{
					ink.g.setColor(Ink.CARD);
					ink.g.fillOval(cx - 3, y - 3, 7, 7);
					ink.g.setColor(r.kind == Ladder.Kind.READY ? Ink.GREEN : Ink.LINE_DIM);
					ink.g.drawOval(cx - 3, y - 3, 6, 6);
				}
				if (r.shown)
				{
					ink.g.setColor(Ink.AMBER);
					ink.g.setStroke(new BasicStroke(1.5f));
					ink.g.drawOval(cx - 6, y - 6, 12, 12);
				}
			}
			final String tier = r.shown ? r.part.tier().toUpperCase(Locale.ROOT) : r.part.tier();
			ink.textCentre(shorten(ink, tier, nameFont, Math.round(step) - 2), nameFont, colour, cx, y + 15);
			if (!r.under.isEmpty())
			{
				ink.textCentre(r.under, r.kind == Ladder.Kind.LOCKED ? underFont : nameFont,
					r.kind == Ladder.Kind.LOCKED ? Ink.RED_DEEP : colour, cx, y + 23);
			}
			if (r.kind == Ladder.Kind.READY || r.kind == Ladder.Kind.LOCKED)
			{
				final int row = r.part.row;
				ink.button(new Rectangle(Math.round(cx - step / 2), top, Math.round(step), 32),
					() -> ink.pickTier.accept(u.tag, row), wiki(model, r.part.name), tierCard(model, u, r));
			}
		}
		return top + 34;
	}

	/** {@code s}, cut to its first letters and a full stop when it is wider than {@code max}. */
	private static String shorten(Ink ink, String s, Font f, int max)
	{
		String t = s;
		while (t.length() > 3 && ink.textWidth(f, t) > max)
		{
			t = s.substring(0, t.length() - 2) + ".";
		}
		return t;
	}

	/** What a tier of the ladder says when the mouse rests on it: its level, what it changes, its materials. */
	static HoverCard.Content tierCard(PanelModel model, Upgrade u, Ladder.Rung r)
	{
		final List<Object[]> rows = new java.util.ArrayList<>();
		final StringBuilder words = new StringBuilder();
		for (StatDelta.Change c : StatDelta.between(u.current, r.part))
		{
			if (c.isNumber())
			{
				rows.add(new Object[]{sentenceCase(c.label), c.before + " > " + c.after, c.worse ? HoverCard.RED : HoverCard.GREEN});
			}
			else
			{
				words.append(words.length() == 0 ? "" : "; ").append(c.words);
			}
		}
		for (Materials.Line l : model.materials.lines(r.part.materials, u.count()))
		{
			rows.add(new Object[]{l.name, Materials.amount(l.have) + " / " + Materials.amount(l.need),
				l.status() == Materials.Status.ALL ? HoverCard.GREEN : l.status() == Materials.Status.SOME ? HoverCard.ORANGE
					: HoverCard.RED});
		}
		final String lock = Upgrade.lockText(r.part, model.levels);
		return new HoverCard.Content(r.part.name, null, lock.isEmpty() ? "Ready to build" : "Needs " + lock, rows,
			words.toString(), r.shown ? "" : "Click to compare");
	}

	private static String sentenceCase(String label)
	{
		return label.isEmpty() ? label : label.substring(0, 1) + label.substring(1).toLowerCase(Locale.ROOT);
	}

	private static void frame(Ink ink, int x, int y, int w, int h, String key)
	{
		frame(ink, x, y, w, h, key, false);
	}

	/** The frame; {@code ahead} swaps the SELECTED tag for LOOKING AHEAD, in blue. */
	private static void frame(Ink ink, int x, int y, int w, int h, String key, boolean ahead)
	{
		ink.measured(key, h);
		if (ink.paint)
		{
			ink.g.setColor(Ink.AMBER);
			ink.g.setStroke(new BasicStroke(1.5f));
			ink.g.drawRect(x, y, w - 1, h);
			ink.g.setStroke(Ink.THIN);
			ink.g.fillPolygon(new Polygon(new int[]{x + 14, x + 20, x + 26}, new int[]{y, y - 6, y}, 3));
			ink.g.setColor(Ink.CARD);
			ink.g.fillPolygon(new Polygon(new int[]{x + 16, x + 20, x + 24}, new int[]{y + 1, y - 3, y + 1}, 3));
		}
		final Font f = Ink.ui(6.5f, false, 0.8f);
		final String word = ahead ? "LOOKING AHEAD" : "SELECTED";
		final int sw = ink.textWidth(f, word) + 4;
		ink.fill(ahead ? Ink.LABEL : Ink.AMBER, x + w - sw, y - 10, sw, 9);
		ink.text(word, f, Ink.AMBER_INK, x + w - sw + 2, y - 3);
	}

	static String spots(List<Integer> indexes)
	{
		final StringBuilder sb = new StringBuilder();
		for (int i : indexes)
		{
			if (sb.length() > 0)
			{
				sb.append('·');
			}
			sb.append(i + 1);
		}
		return sb.toString();
	}

	static List<String> wiki(PanelModel model, String name)
	{
		return model.wikiOnRightClick ? Collections.singletonList(name) : Collections.emptyList();
	}
}
