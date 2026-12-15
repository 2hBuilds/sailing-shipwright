package com.sailingshipwright;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.geom.Ellipse2D;
import java.util.Locale;

/**
 * The boat tabs of the one-page panel (the user's pick "T1", 2026-12-05): the open boat's tab is wide, with its
 * number, kind, place, the count of what can be built, its name and the eye that hides the drawings; every other boat
 * is a narrow tab that opens it. With two boats the narrow tab shows its number, kind and count; with three or more
 * it shows the number, the kind under it and an amber dot when something is ready.
 *
 * <p>Every size below is the picture's pixel size at 150 % text divided by 1.5, the layout unit. Nothing is cut with
 * an ellipsis: a name steps its font down until it fits, and a place that does not fit beside the kind is left out.
 */
final class BoatTabs
{
	/** The wide tab's height, and how far down its sides run so that it joins what is under it. */
	static final int WIDE = 28;
	static final int JOIN = 30;
	/** A narrow tab's width with two boats in all, and with three or more; and its height (it sits 3 below the top). */
	static final int NARROW_TWO = 46;
	static final int NARROW_MANY = 20;
	static final int NARROW_H = 23;
	/** The least the open tab may be when it shares its row with the narrow ones, in layout units. */
	static final int WIDE_MIN = 56;
	/** Type at 150 % text, in layout units: the number 10 px, the kind and the place and the count 9.6 px, the name 11.4. */
	private static final float NUMBER = 10f / 1.5f;
	private static final float WORDS = Ink.SMALL;
	/** The smallest a five-boat narrow tab's kind may be set (8 px at 150 %): it has to fit whole in 27 px. */
	static final float KIND_MIN = 8f / 1.5f;

	private static final Color TAB_FILL = new Color(11, 38, 72);
	private static final Color NARROW_FILL = new Color(13, 44, 82);

	private BoatTabs()
	{
	}

	/**
	 * Paints the tabs from {@code top}, {@code w} wide; returns the y where the next block starts (the open tab's
	 * sides run down to it). The open tab's bounds are left in {@link Ink#selectedTab}.
	 */
	static int paint(Ink ink, PanelModel model, PanelModel.BoatView open, boolean drawingsHidden, int top, int w)
	{
		final int n = model.boats.size();
		final int narrow = n == 2 ? NARROW_TWO : NARROW_MANY;
		final int gap = n == 2 ? 2 : 1;
		ink.selectedTab = null;
		if (stacked(n, w))
		{
			return paintStacked(ink, model, open, drawingsHidden, top, w);
		}
		int x = 0;
		for (int i = 0; i < n; i++)
		{
			final PanelModel.BoatView v = model.boats.get(i);
			final boolean sel = v == open;
			final int tw = sel ? w - (n - 1) * (narrow + gap) : narrow;
			if (sel)
			{
				wide(ink, model, v, i, drawingsHidden, x, top, tw);
				ink.selectedTab = new Rectangle(x, top, tw, JOIN);
			}
			else
			{
				narrowTab(ink, model, v, i, n, x, top + 3, tw);
			}
			x += tw + gap;
		}
		return top + JOIN;
	}

	/**
	 * Whether the tabs go on two rows: with four or more boats at a big text size the open tab, left what the narrow ones
	 * do not take, would be under {@link #WIDE_MIN} units, too little for its number, kind, name and eye. The narrow tabs
	 * then share a row of their own above it and the open tab takes the whole width under them.
	 */
	static boolean stacked(int boats, int w)
	{
		return boats > 2 && w - (boats - 1) * (NARROW_MANY + 1) < WIDE_MIN;
	}

	/** The two-row tabs: the other boats' narrow tabs in order across the top, the open boat's wide tab under them. */
	private static int paintStacked(Ink ink, PanelModel model, PanelModel.BoatView open, boolean drawingsHidden, int top, int w)
	{
		final int n = model.boats.size();
		final int others = n - 1;
		final int gap = 1;
		final int each = (w - (others - 1) * gap) / others;
		int x = 0;
		int slack = w - (others * each + (others - 1) * gap);
		for (int i = 0; i < n; i++)
		{
			final PanelModel.BoatView v = model.boats.get(i);
			if (v == open)
			{
				continue;
			}
			final int tw = each + (slack-- > 0 ? 1 : 0);
			narrowTab(ink, model, v, i, n, x, top + 3, tw);
			x += tw + gap;
		}
		final int wideTop = top + 3 + NARROW_H + 1;
		final int index = model.boats.indexOf(open);
		wide(ink, model, open, index, drawingsHidden, 0, wideTop, w);
		ink.selectedTab = new Rectangle(0, wideTop, w, JOIN);
		return wideTop + JOIN;
	}

	/** One narrow tab at (x, y), {@code tw} wide, that opens its boat. */
	private static void narrowTab(Ink ink, PanelModel model, PanelModel.BoatView v, int index, int boats, int x, int y, int tw)
	{
		final Rectangle r = new Rectangle(x, y, tw, NARROW_H);
		ink.fill(NARROW_FILL, r.x, r.y, r.width - 1, r.height);
		ink.box(Ink.RULE, Ink.THIN, r.x, r.y, r.width - 1, r.height - 1);
		ink.rowHighlight(r);
		if (boats == 2)
		{
			narrowTwo(ink, v, r);
		}
		else
		{
			narrowMany(ink, v, r);
		}
		ink.region(r, () -> ink.selectBoat.accept(index), PartCard.wiki(model, v.boat.typeName));
	}

	private static String number(PanelModel.BoatView v)
	{
		return String.format(Locale.ROOT, "%02d", v.boat.slot);
	}

	/** The open boat's tab. */
	private static void wide(Ink ink, PanelModel model, PanelModel.BoatView v, int index, boolean hidden, int x, int top, int tw)
	{
		final Rectangle r = new Rectangle(x, top, tw, WIDE);
		ink.fill(TAB_FILL, x, top, tw - 1, JOIN);
		if (ink.paint)
		{
			ink.g.setColor(Ink.LINE);
			ink.g.setStroke(new BasicStroke(1f));
			ink.g.drawLine(x, top, x + tw - 1, top);
			ink.g.drawLine(x, top, x, top + JOIN);
			ink.g.drawLine(x + tw - 1, top, x + tw - 1, top + JOIN);
			ink.g.setStroke(Ink.THIN);
		}
		final Font numberFont = Ink.mono(NUMBER, true);
		final Font kindFont = Ink.ui(WORDS, false, 0f);
		final Font placeFont = Ink.ui(WORDS, false, 0f);
		final int base = top + 9;
		final int px = x + 3;
		final int nw = ink.chip(number(v), numberFont, Ink.WHITE, Ink.NAVY_INK, px, base, 2, 10);
		final String kind = v.boat.typeName.toUpperCase(Locale.ROOT);
		final int kindRight = ink.text(kind, kindFont, Ink.LABEL, px + nw + 3, base);

		// The count chip at the right, the place just left of it when it fits beside the kind.
		final int ready = v.readyCount();
		int left = x + tw - 2;
		if (ready > 0)
		{
			left -= ink.chipRight("Δ" + ready, Ink.mono(WORDS, true), Ink.AMBER, Ink.AMBER_INK, left, base, 2, 9) + 3;
		}
		final boolean warn = v.boat.location.equals("Capsized") || v.boat.location.equals("Lost");
		final String place = (v.boat.aboard ? "● " : "") + v.boat.location;
		final Color placeColour = v.boat.aboard ? Ink.GREEN : warn ? Ink.RED : Ink.LABEL;
		final int room = left - 3 - (kindRight + 4);
		final Font placeSmall = ink.shrinkTo(place, placeFont, room, Ink.SMALL_FLOOR);
		boolean placed = false;
		if (ink.textWidth(placeSmall, place) <= room)
		{
			ink.textRight(place, placeSmall, placeColour, left - 3, base);
			placed = true;
		}

		// The name: 11.4 px, down to 10 to fit clear of the eye, then on two lines.
		final int eye = EyeGlyph.units(ink.zoom);
		final int eyeX = x + tw - 8 - eye;
		final int eyeY = top + WIDE - eye - 3;
		final int nameRoom = eyeX - 3 - px;
		final BuildList.Named name = BuildList.named(ink, v.boat.name.toUpperCase(Locale.ROOT), BuildList.NAME, nameRoom);
		final float nameBase = name.lines.size() < 2 ? top + 22.5f : top + 19.3f;
		ink.textAt(name.lines.get(0), name.font, Ink.WHITE, px, nameBase);
		if (name.lines.size() > 1)
		{
			final StringBuilder rest = new StringBuilder(name.lines.get(1));
			for (int i = 2; i < name.lines.size(); i++)
			{
				rest.append(' ').append(name.lines.get(i));
			}
			ink.textAt(rest.toString(), name.font, Ink.WHITE, px, nameBase + 7f);
		}
		else if (!placed)
		{
			// The place did not fit beside the kind: it goes on the name's line when there is room left of the eye.
			final int after = px + ink.textWidth(name.font, name.lines.get(0)) + 6;
			final Font small = ink.shrinkTo(place, placeFont, eyeX - 3 - after, Ink.SMALL_FLOOR);
			if (ink.textWidth(small, place) <= eyeX - 3 - after)
			{
				ink.textAt(place, small, placeColour, eyeX - 3 - ink.textWidth(small, place), nameBase);
			}
		}

		// The tab's own click and right-click, then the eye over it.
		ink.region(r, () -> ink.selectBoat.accept(index), PartCard.wiki(model, v.boat.typeName));
		final Rectangle eyeBox = new Rectangle(eyeX - 2, eyeY - 2, eye + 4, eye + 4);
		final boolean hot = ink.hover != null && ink.hover.equals(eyeBox);
		if (ink.paint)
		{
			EyeGlyph.paint(ink.g, ink.zoom, eyeX, eyeY, hidden, hot);
		}
		ink.button(eyeBox, () -> ink.toggleDrawings.run(),
			HoverCard.Content.tip(hidden ? "Show drawings" : "Hide drawings", ""));
	}

	/** A narrow tab with two boats in all: number and kind, the amber count under them. */
	private static void narrowTwo(Ink ink, PanelModel.BoatView v, Rectangle r)
	{
		final Font numberFont = Ink.mono(NUMBER, true);
		final int base = r.y + 9;
		final int nw = ink.chip(number(v), numberFont, Ink.LABEL, Ink.NAVY_INK, r.x + 3, base, 2, 10);
		final String kind = v.boat.typeName.toUpperCase(Locale.ROOT);
		final int kx = r.x + 3 + nw + 3;
		final Font kindFont = ink.shrinkTo(kind, Ink.ui(WORDS, false, 0f), r.x + r.width - 2 - kx, Ink.SMALL_FLOOR);
		ink.text(kind, kindFont, Ink.LABEL, kx, base);
		final int ready = v.readyCount();
		if (ready > 0)
		{
			ink.chip("Δ" + ready, Ink.mono(WORDS, true), Ink.AMBER, Ink.AMBER_INK, r.x + 3, r.y + 20, 2, 9);
		}
	}

	/** A narrow tab with three or more boats: the number, the kind under it, an amber dot when something is ready. */
	private static void narrowMany(Ink ink, PanelModel.BoatView v, Rectangle r)
	{
		final Font numberFont = Ink.mono(NUMBER, true);
		final Font kindFont = Ink.ui(WORDS, false, 0f);
		final int chipW = ink.textWidth(numberFont, number(v)) + 4;
		ink.chip(number(v), numberFont, Ink.LABEL, Ink.NAVY_INK, r.x + (r.width - chipW) / 2, r.y + 9, 2, 10);
		final String kind = v.boat.typeName.toUpperCase(Locale.ROOT);
		// Whole or not at all: the kind steps down (to 8 px at 150 %) until it fits the tab's width.
		final Font sized = ink.shrinkTo(kind, kindFont, r.width - 3, KIND_MIN);
		ink.text(kind, sized, Ink.LABEL, r.x + (r.width - ink.textWidth(sized, kind)) / 2, r.y + 19);
		if (v.readyCount() > 0 && ink.paint)
		{
			ink.g.setColor(Ink.AMBER);
			ink.g.fill(new Ellipse2D.Float(r.x + r.width - 4.2f, r.y + 1.0f, 3.0f, 3.0f));
		}
	}
}
