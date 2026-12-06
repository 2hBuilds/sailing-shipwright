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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * "What to build next" (the user's pick "#1 yours tightened", 2026-12-05): a title line and under it the road, lying on
 * the page (the sidebar's own scroll bar scrolls it, the user, 2026-12-05) from level 1 to 99 - what is built (one
 * dim line that folds the built rows away), what can be built now, the dashed "you are here" line, then every later
 * tier at its level. A click on a row opens its details in place ({@link RowDetails}). Every size is the picture's
 * pixel size at 150 % text divided by 1.5, the layout unit.
 *
 * <p>The same place answers a tap on a free spot of the drawing (what fits it) and a click on a stat (what raises it):
 * its title line says which of the three it shows, and the two answers carry a "× back" that puts the road back.
 *
 * <p>What the pass laid out (where each row sits on the page) is left in {@link Ink#layout} for the view, which owns the
 * open row and the fold.
 */
final class BuildList
{
	/** What the dots' rings are filled with: the panel's own ground. */
	static final Color GROUND = Ink.PANEL;

	/** The "× back" button's height. */
	static final int BACK_H = 11;
	/** Row heights (the user could hardly read the first sizes, 2026-12-05): 44, 30, 18 and 22 px at 150 %. */
	private static final float BOUGHT = 18f / 1.5f;
	private static final float BUILT = 30f / 1.5f;
	static final float STOP = 44f / 1.5f;
	/**
	 * The short line under a row's name: 10.5 px at 150 % (the user, 2026-12-06: "at 150% its small"), the size of the
	 * words in an opened row, in the label blue (a brighter blue was tried; the user: "i like the old color better").
	 */
	static final float SHORT = 10.5f / 1.5f;
	static final Color SHORT_INK = Ink.LABEL;
	private static final float LINE = 15f;
	private static final float NOTE = 18f / 1.5f;
	/** Type: the smallest words (9.6 px at 150 %), a row's name (11.4 px, down to 10), a level and the title (10.2). */
	static final float SMALL = Ink.SMALL;
	static final float NAME = 11.4f / 1.5f;
	static final float NAME_MIN = 10f / 1.5f;
	static final float LEVEL = 10.2f / 1.5f;
	static final float TITLE = 10.2f / 1.5f;
	/** The pictures: a road row's (34 x 30 px at 150 %), a built row's (26 x 23). The sprite is 36 x 32. */
	static final float PIC_W = 34f / 1.5f;
	static final float PIC_H = 30f / 1.5f;
	private static final float BUILT_W = 26f / 1.5f;
	private static final float BUILT_H = 23f / 1.5f;
	/** In an answer: the picture's left edge and the words beside it, from the box's left edge. */
	private static final float A_PICTURE = 3f;
	/** The road's line, the level beside it, the picture and the words, from the box's left edge. */
	private static final float LX = 31f / 1.5f;
	private static final float LEVEL_RIGHT = 22f / 1.5f;
	private static final float PICTURE = 39.5f / 1.5f;
	static final float WORDS = PICTURE + PIC_W + 3.5f;

	/**
	 * The road's gutter at the ink's text size: the sizes above are those of 150 % text; past that the same pixels, so the
	 * bigger words keep the room they need ({@link Ink#gutter}).
	 */
	private static final class Gutter
	{
		final float lx;
		final float levelRight;
		final float picture;
		final float words;
		final float picW;
		final float picH;
		final float builtW;
		final float builtH;
		final float aWords;

		Gutter(Ink ink)
		{
			final float g = ink.gutter();
			lx = LX * g;
			// The level keeps its distance from the dot: the same 6 units at every size.
			levelRight = lx - (LX - LEVEL_RIGHT);
			picture = PICTURE * g;
			picW = PIC_W * g;
			picH = PIC_H * g;
			builtW = BUILT_W * g;
			builtH = BUILT_H * g;
			words = picture + picW + 3.5f;
			aWords = A_PICTURE + picW + 3.5f;
		}
	}
	/** Where a dot sits down a stop row and a built row, and its size (about a quarter bigger than before). */
	private static final float STOP_Y = 9f;
	private static final float BUILT_Y = 10f;
	private static final float DOT = 7.5f;
	private static final float PAD = 4f / 1.5f;

	/** What a pass of the list laid out, in layout units on the page, for the view to scroll to. */
	static final class Layout
	{
		/** Where the title line starts, and where the list ends. */
		float titleTop;
		float bottom;
		/** Each row's id: {top, height} on the page, the height counting its opened details. */
		final Map<String, float[]> tops = new HashMap<>();
		/** Where the first row to build now starts, and the "you are here" line, on the page; -1: none. */
		float nowTop = -1;
		float lineTop = -1;
		/** The "N built" line that folds the built rows; null when the boat has none. */
		Rectangle builtLine;
		/** How many built rows the line stands for. */
		int builtCount;
		/** Whether the built rows are laid out (the line is open). */
		boolean builtShown;
	}

	private BuildList()
	{
	}

	/** One thing on the road, laid out before it is drawn. */
	private static final class Item
	{
		final int type;
		final Recommend.Row row;
		/** A way up in a stat's answer, or the words of a note. */
		StatPaths.Step step;
		String note;
		float top;
		float height;
		/** The details under an opened row. */
		float block;

		Item(int type, Recommend.Row row, float height)
		{
			this.type = type;
			this.row = row;
			this.height = height;
		}
	}

	private static final int T_BOUGHT = 0;
	private static final int T_BUILT = 1;
	private static final int T_NOW = 2;
	private static final int T_LINE = 3;
	private static final int T_LEVEL = 4;
	private static final int T_END = 5;
	private static final int T_OPTION = 6;
	private static final int T_STEP = 7;
	private static final int T_NOTE = 8;
	private static final int T_FOLD = 9;

	/** A line of words set to fit with no ellipsis: the font steps down, then trailing clauses go. */
	static final class Fitted
	{
		final String text;
		final Font font;

		Fitted(String text, Font font)
		{
			this.text = text;
			this.font = font;
		}
	}

	/**
	 * How far a short line's font may step down before words go instead: 0.4 layout unit, which is 0.6 px at 150 % text
	 * (a line set at 9.6 px stays at 9 px or more).
	 */
	static final float STEP_DOWN = 0.4f;

	/**
	 * {@code s} set to fit {@code max}: the font steps down by at most {@link #STEP_DOWN}, then trailing clauses go
	 * (at " · " and ", "), and only as a last resort trailing words. Never an ellipsis.
	 */
	static Fitted fit(Ink ink, String s, Font f, int max)
	{
		final float floor = f.getSize2D() - STEP_DOWN;
		Font sized = ink.shrinkTo(s, f, max, floor);
		String t = s;
		while (ink.textWidth(sized, t) > max)
		{
			int cut = Math.max(t.lastIndexOf(" · "), t.lastIndexOf(", "));
			if (cut <= 0)
			{
				cut = t.lastIndexOf(' ');
			}
			if (cut <= 0)
			{
				break;
			}
			// A word cut off after an arrow leaves the arrow dangling: it goes too.
			t = t.substring(0, cut).replaceAll("\\s*→$", "");
			sized = ink.shrinkTo(t, f, max, floor);
		}
		return new Fitted(t, sized);
	}

	/** "3 upgrades available": how many rows can be built now; nothing at none. */
	static String readyWords(Recommend.Road road)
	{
		final int n = road.now.size();
		return n == 0 ? "" : n + (n == 1 ? " upgrade available" : " upgrades available");
	}

	/** The dim line that opens the road. */
	static String boughtWords(Recommend.Road road)
	{
		return "level " + road.bought + ": the boat as bought";
	}

	/** The fold line over the built rows: "7 built ›" folded, "7 built ▾" open. */
	static String builtWords(int count, boolean open)
	{
		return count + " built " + (open ? "▾" : "›");
	}

	/** The room left under the last line of the road, in layout units. */
	static final int FOOT = 6;

	/** The words in the middle of the dashed line. */
	static String hereWords(PanelModel model)
	{
		return "Sailing lvl " + model.levels.sailing + ", you are here";
	}

	/** The dim line that ends the road. */
	static String endWords(Recommend.Road road)
	{
		return road.lockedHidden ? "locked upgrades are hidden (settings)" : "level 99: nothing left to build";
	}

	/** The room a row's name and short line have to the right of the picture, in layout units. */
	static int wordsRoom(Ink ink, int w)
	{
		return Math.round(w - 8f - new Gutter(ink).words);
	}

	/** A row's short line, set to fit its room with no ellipsis. */
	static Fitted lineFor(Ink ink, Recommend.Row r, int w)
	{
		return fit(ink, r.line, Ink.ui(SHORT, false, 0f), wordsRoom(ink, w));
	}

	/** A row's name set to fit: its size, stepping down to {@link #NAME_MIN}, then wrapped to a second line. */
	static final class Named
	{
		final List<String> lines;
		final Font font;

		Named(List<String> lines, Font font)
		{
			this.lines = lines;
			this.font = font;
		}
	}

	/** {@code name} at {@code size} stepped down to {@link #NAME_MIN} to fit {@code room}; wrapped when it still does not. */
	static Named named(Ink ink, String name, float size, int room)
	{
		final Font sized = ink.shrinkTo(name, Ink.ui(size, false, 0f), room, NAME_MIN);
		return new Named(ink.wrap(name, sized, room), sized);
	}

	/**
	 * Draws a name from {@code x}: one line with its baseline at {@code one}, or two lines at {@code two}, {@code two + step};
	 * returns the baseline a short line under it takes ({@code short1}, or {@code short2} after two lines).
	 */
	private static float drawName(Ink ink, Named n, Color colour, float x, float sy, float one, float two, float short1,
		float short2)
	{
		if (n.lines.size() < 2)
		{
			ink.textAt(n.lines.isEmpty() ? "" : n.lines.get(0), n.font, colour, x, sy + one);
			return sy + short1;
		}
		ink.textAt(n.lines.get(0), n.font, colour, x, sy + two);
		final StringBuilder rest = new StringBuilder(n.lines.get(1));
		for (int i = 2; i < n.lines.size(); i++)
		{
			rest.append(' ').append(n.lines.get(i));
		}
		ink.textAt(rest.toString(), n.font, colour, x, sy + two + 7.2f);
		return sy + short2;
	}

	/** A dim line of words: at the words' column when it fits there, the font stepping down to 9 px, else further left. */
	private static void dimLine(Ink ink, String text, float x, float base, int w)
	{
		final Font f = Ink.ui(SMALL, false, 0f);
		Font sized = ink.shrinkTo(text, f, Math.round(w - 8f - x), Ink.SMALL_FLOOR);
		float at = x;
		if (ink.textWidth(sized, text) > w - 8f - x)
		{
			at = A_PICTURE + 1f;
			sized = ink.shrinkTo(text, f, Math.round(w - 8f - at), Ink.SMALL_FLOOR);
		}
		ink.textAt(text, sized, Ink.LINE_DIM, at, base);
	}

	/** The title an answer carries: "SPOT 5: WHAT FITS HERE", "HITPOINTS: WHAT RAISES IT". */
	static String answerTitle(PanelModel.BoatView view, int spot, Stats.Kind stat)
	{
		if (spot >= 0)
		{
			for (Boat.Hotspot h : view.boat.hotspots)
			{
				if (h.index == spot)
				{
					return "SPOT " + h.number() + ": WHAT FITS HERE";
				}
			}
			return "WHAT FITS THIS SPOT";
		}
		final StatsBox.Cell cell = StatsBox.cell(view, stat);
		return (cell == null ? "STAT" : cell.name.toUpperCase(java.util.Locale.ROOT)) + ": WHAT RAISES IT";
	}

	/** Paints the title and the box from {@code top}; returns the y under the box (and its foot margin). */
	static int paint(Ink ink, PanelModel model, PanelModel.BoatView view, int top, int w)
	{
		final Recommend.Road road = view.road;
		final boolean spotAnswer = ink.answerSpot >= 0;
		final boolean statAnswer = !spotAnswer && ink.pinnedStat != null;
		final Font head = Ink.ui(TITLE, false, 0.3f);
		final int titleBase = top + 7;
		// A title that does not fit beside its words at the right goes on the line under them (the box starts lower).
		int extra = 0;
		if (spotAnswer || statAnswer)
		{
			final String back = "× back";
			final float bw = Ink.width(ink.g, head, back);
			ink.textAt(back, head, Ink.LABEL, w - 5 - bw, titleBase);
			ink.region(new Rectangle(Math.round(w - 8 - bw), top - 1, Math.round(bw + 6), BACK_H), () -> ink.back.run(),
				Collections.emptyList());
			final String title = answerTitle(view, ink.answerSpot, ink.pinnedStat);
			final int room = Math.round(w - 16 - bw);
			final Font sized = ink.shrinkTo(title, head, room, Ink.SMALL_FLOOR);
			if (ink.textWidth(sized, title) <= room)
			{
				ink.text(title, sized, Ink.AMBER, 2, titleBase);
			}
			else
			{
				final Font small = ink.shrinkTo(title, head, w - 6, Ink.SMALL_FLOOR);
				int line = 1;
				for (String part : ink.wrap(title, small, w - 6))
				{
					ink.text(part, small, Ink.AMBER, 2, titleBase + 9 * line++);
				}
				extra = 9 * (line - 1) + 2;
			}
		}
		else
		{
			ink.text("WHAT TO BUILD NEXT", head, Ink.AMBER, 2, titleBase);
			if (!readyWords(road).isEmpty())
			{
				final String ready = readyWords(road);
				final int room = Math.round(w - 5 - 2 - Ink.width(ink.g, head, "WHAT TO BUILD NEXT") - 6);
				final Font sized = ink.shrinkTo(ready, head, room, Ink.SMALL_FLOOR);
				if (ink.textWidth(sized, ready) <= room)
				{
					ink.textRight(ready, sized, Ink.GREEN, w - 5, titleBase);
				}
				else
				{
					ink.text(ready, ink.shrinkTo(ready, head, w - 6, Ink.SMALL_FLOOR), Ink.GREEN, 2, titleBase + 9);
					extra = 9;
				}
			}
		}
		final int listTop = top + 11 + extra;
		final Layout layout = new Layout();
		layout.titleTop = top - 1;
		ink.layout = layout;

		// Phase 1: where everything sits in the box.
		final List<Item> items = new ArrayList<>();
		if (spotAnswer)
		{
			final List<Recommend.Row> options = view.spotRows.getOrDefault(ink.answerSpot, Collections.emptyList());
			for (Recommend.Row r : options)
			{
				items.add(new Item(T_OPTION, r, STOP));
			}
			if (options.isEmpty())
			{
				final Item it = new Item(T_NOTE, null, NOTE);
				it.note = "nothing fits this spot yet";
				items.add(it);
			}
		}
		else if (statAnswer)
		{
			final StatsBox.Cell cell = StatsBox.cell(view, ink.pinnedStat);
			final List<StatPaths.Step> steps = cell == null ? Collections.emptyList() : StatsBox.steps(model, view, cell);
			for (StatPaths.Step st : steps)
			{
				final Item it = new Item(T_STEP, null, STOP);
				it.step = st;
				items.add(it);
			}
			if (steps.isEmpty())
			{
				final Item it = new Item(T_NOTE, null, NOTE);
				it.note = "nothing raises it further";
				items.add(it);
			}
		}
		else
		{
			layout.builtCount = road.built.size();
			layout.builtShown = ink.builtOpen || road.built.isEmpty();
			if (!road.built.isEmpty())
			{
				items.add(new Item(T_FOLD, null, BOUGHT));
			}
			if (layout.builtShown)
			{
				items.add(new Item(T_BOUGHT, null, BOUGHT));
				for (Recommend.Row r : road.built)
				{
					items.add(new Item(T_BUILT, r, BUILT));
				}
			}
			for (Recommend.Row r : road.now)
			{
				items.add(new Item(T_NOW, r, STOP));
			}
			items.add(new Item(T_LINE, null, hereHeight(ink, model, w)));
			if (road.lockedHidden)
			{
				items.add(new Item(T_END, null, NOTE));
			}
			else
			{
				for (Recommend.Row r : road.levels)
				{
					items.add(new Item(T_LEVEL, r, STOP));
				}
				items.add(new Item(T_END, null, NOTE));
			}
		}
		float cy = PAD * 0.7f;
		for (Item it : items)
		{
			it.top = cy;
			cy += it.height;
			final boolean opens = it.type == T_NOW || it.type == T_LEVEL || it.type == T_OPTION;
			if (it.row != null && opens)
			{
				if (it.row.id().equals(ink.openId))
				{
					it.block = RowDetails.height(ink, model, view, it.row, w) + 2f / 1.5f;
					cy += it.block;
				}
				layout.tops.put(it.row.id(), new float[]{listTop + it.top, it.height + it.block});
			}
			else if (it.row != null && it.type == T_BUILT)
			{
				layout.tops.put(it.row.id(), new float[]{listTop + it.top, it.height});
			}
			if (it.type == T_NOW && layout.nowTop < 0)
			{
				layout.nowTop = listTop + it.top;
			}
			if (it.type == T_LINE)
			{
				layout.lineTop = listTop + it.top;
			}
		}
		final float content = cy + PAD;
		layout.bottom = listTop + content;

		// Phase 2: everything on the panel's own ground.
		final float origin = listTop;
		roadLines(ink, items, origin);
		for (Item it : items)
		{
			final float sy = origin + it.top;
			switch (it.type)
			{
				case T_FOLD:
					fold(ink, layout, w, sy);
					break;
				case T_BOUGHT:
					dimLine(ink, boughtWords(road), new Gutter(ink).words, sy + 8.6f, w);
					break;
				case T_BUILT:
					built(ink, model, it.row, w, sy, it.row.id().equals(ink.outlineId));
					break;
				case T_NOW:
				case T_LEVEL:
				case T_OPTION:
					if (it.type == T_OPTION)
					{
						option(ink, model, it.row, w, sy, it.row.id().equals(ink.openId));
					}
					else
					{
						stop(ink, model, it.row, it.type == T_NOW, w, sy, it.row.id().equals(ink.openId));
					}
					if (it.block > 0)
					{
						RowDetails.paint(ink, model, view, it.row, 1f, sy, w - 6f);
					}
					break;
				case T_STEP:
					step(ink, model, it.step, w, sy);
					break;
				case T_LINE:
					hereLine(ink, model, w, sy);
					break;
				case T_NOTE:
					dimLine(ink, it.note, A_PICTURE + 2f, sy + 8.6f, w);
					break;
				default:
					dimLine(ink, endWords(road), new Gutter(ink).words, sy + 8.6f, w);
					break;
			}
		}
		return Math.round(layout.bottom) + FOOT;
	}

	/** The dim "7 built ›" line that folds the built rows away; open it reads "7 built ▾". The whole row is the button. */
	private static void fold(Ink ink, Layout layout, int w, float sy)
	{
		final Rectangle rr = new Rectangle(1, Math.round(sy), w - 2, Math.round(BOUGHT));
		layout.builtLine = rr;
		ink.rowHighlight(rr);
		dimLine(ink, builtWords(layout.builtCount, ink.builtOpen), new Gutter(ink).words, sy + 8.6f, w);
		ink.region(rr, () -> ink.toggleBuilt.run(), Collections.emptyList());
	}

	/** The road's vertical line behind the dots, broken at the dashed line. */
	private static void roadLines(Ink ink, List<Item> items, float origin)
	{
		if (!ink.paint)
		{
			return;
		}
		float aFirst = -1;
		float aLast = -1;
		float bFirst = -1;
		float bLast = -1;
		for (Item it : items)
		{
			if (it.type == T_BUILT)
			{
				aFirst = aFirst < 0 ? it.top + BUILT_Y : aFirst;
				aLast = it.top + BUILT_Y;
			}
			else if (it.type == T_NOW)
			{
				aFirst = aFirst < 0 ? it.top + STOP_Y : aFirst;
				aLast = it.top + STOP_Y;
			}
			else if (it.type == T_LEVEL)
			{
				bFirst = bFirst < 0 ? it.top + STOP_Y : bFirst;
				bLast = it.top + STOP_Y;
			}
		}
		final float lx = new Gutter(ink).lx;
		ink.g.setColor(Ink.RULE);
		ink.g.setStroke(new BasicStroke(2f / 1.5f));
		if (aFirst >= 0 && aLast > aFirst)
		{
			ink.g.draw(new Line2D.Float(lx, origin + aFirst, lx, origin + aLast));
		}
		if (bFirst >= 0 && bLast > bFirst)
		{
			ink.g.draw(new Line2D.Float(lx, origin + bFirst, lx, origin + bLast));
		}
		ink.g.setStroke(Ink.THIN);
	}

	private static void picture(Ink ink, PanelModel model, Recommend.Row r, float x, float y, float w, float h, boolean dim)
	{
		final Image image = model.picture(r.picture);
		if (!ink.paint || image == null || !PartPictures.drawn(image))
		{
			return;
		}
		drawImage(ink, image, x, y, w, h);
		if (dim)
		{
			ink.g.setColor(new Color(10, 34, 66, 110));
			ink.g.fill(new Rectangle2D.Float(x, y, w, h));
		}
	}

	/** {@code image} drawn into the box at (x, y), {@code w} by {@code h} layout units, with no rounding of the box. */
	static void drawImage(Ink ink, Image image, float x, float y, float w, float h)
	{
		final int iw = image.getWidth(null);
		final int ih = image.getHeight(null);
		if (iw <= 0 || ih <= 0)
		{
			ink.g.drawImage(image, Math.round(x), Math.round(y), Math.round(w), Math.round(h), null);
			return;
		}
		final java.awt.geom.AffineTransform at = new java.awt.geom.AffineTransform();
		at.translate(x, y);
		at.scale(w / iw, h / ih);
		final Object old = ink.g.getRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION);
		ink.g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		ink.g.drawImage(image, at, null);
		if (old != null)
		{
			ink.g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, old);
		}
	}

	/** Something already on the boat: small and dim, with a tick. */
	private static void built(Ink ink, PanelModel model, Recommend.Row r, int w, float sy, boolean outlined)
	{
		final Gutter gut = new Gutter(ink);
		if (ink.paint && outlined)
		{
			ink.g.setColor(Ink.AMBER);
			ink.g.setStroke(new BasicStroke(1f / ink.zoom));
			ink.g.draw(new Rectangle2D.Float(2.5f, sy + 0.5f, w - 7f, BUILT - 1f));
			ink.g.setStroke(Ink.THIN);
		}
		if (ink.paint)
		{
			ink.g.setColor(Ink.RULE);
			ink.g.fill(new Ellipse2D.Float(gut.lx - 2.1f, sy + BUILT_Y - 2.1f, 4.2f, 4.2f));
		}
		final Font small = Ink.ui(SMALL, false, 0f);
		final float base = sy + BUILT_Y + 2.4f;
		ink.textAt(r.level, small, Ink.LINE_DIM, gut.levelRight - Ink.width(ink.g, small, r.level), base);
		picture(ink, model, r, gut.picture + (gut.picW - gut.builtW) / 2f, sy + (BUILT - gut.builtH) / 2f, gut.builtW, gut.builtH, true);
		final float right = w - 6f;
		final float built = Ink.width(ink.g, small, "built");
		ink.textAt("built", small, Ink.LINE_DIM, right - built, base);
		final float tick = Ink.width(ink.g, small, "✓");
		ink.textAt("✓", small, Ink.LINE_DIM, right - built - 3f - tick, base);
		final int room = Math.round(right - built - 3f - tick - 3f - gut.words);
		final Named named = named(ink, r.name, LEVEL, room);
		if (named.lines.size() < 2)
		{
			ink.textAt(r.name, named.font, Ink.MUTED, gut.words, base);
		}
		else
		{
			ink.textAt(named.lines.get(0), named.font, Ink.MUTED, gut.words, sy + 8f);
			ink.textAt(named.lines.get(1), named.font, Ink.MUTED, gut.words, sy + 15.4f);
		}
		final Rectangle rr = new Rectangle(1, Math.round(sy), w - 2, Math.round(BUILT));
		ink.region(rr, null, PartCard.wiki(model, r.part.name));
	}

	/** A row to build now (a green dot) or at a level (an amber ring): the picture, the name, what it does. */
	private static void stop(Ink ink, PanelModel model, Recommend.Row r, boolean now, int w, float sy, boolean open)
	{
		final Gutter gut = new Gutter(ink);
		final Rectangle rr = new Rectangle(1, Math.round(sy), w - 2, Math.round(STOP));
		if (!open)
		{
			ink.rowHighlight(rr);
		}
		if (ink.paint)
		{
			final Ellipse2D.Float dot = new Ellipse2D.Float(gut.lx - DOT / 2f, sy + STOP_Y - DOT / 2f, DOT, DOT);
			if (now)
			{
				ink.g.setColor(Ink.GREEN);
				ink.g.fill(dot);
			}
			else
			{
				ink.g.setColor(GROUND);
				ink.g.fill(dot);
				ink.g.setColor(Ink.AMBER);
				ink.g.setStroke(new BasicStroke(1f));
				ink.g.draw(dot);
				ink.g.setStroke(Ink.THIN);
			}
		}
		if (!now)
		{
			final Font levelFont = Ink.ui(LEVEL, true, 0f);
			ink.textAt(r.level, levelFont, Ink.AMBER, gut.levelRight - Ink.width(ink.g, levelFont, r.level), sy + STOP_Y + 2.6f);
		}
		picture(ink, model, r, gut.picture, sy + (STOP - gut.picH) / 2f, gut.picW, gut.picH, false);
		final Named named = named(ink, r.name, NAME, wordsRoom(ink, w));
		final float lineBase = drawName(ink, named, Ink.WHITE, gut.words, sy, 11f, 8.2f, 23.4f, 24.6f);
		final Fitted line = lineFor(ink, r, w);
		ink.textAt(line.text, line.font, SHORT_INK, gut.words, lineBase);
		final String id = r.id();
		ink.region(rr, () -> ink.openRow.accept(id), PartCard.wiki(model, r.part.name));
	}

	/** A small pill at the right: green "build" or "upgrade", or the level in an amber outline. Returns its left edge. */
	private static float pill(Ink ink, String words, boolean ready, float right, float y)
	{
		final Font f = Ink.ui(SMALL, false, 0f);
		final float w = Ink.width(ink.g, f, words) + 5.4f;
		final float x = right - w;
		if (ink.paint)
		{
			final Rectangle2D.Float box = new Rectangle2D.Float(x, y, w, 10f);
			if (ready)
			{
				ink.g.setColor(Ink.GREEN);
				ink.g.fill(box);
			}
			else
			{
				ink.g.setColor(GROUND);
				ink.g.fill(box);
				ink.g.setColor(Ink.AMBER);
				ink.g.setStroke(new BasicStroke(1f));
				ink.g.draw(box);
				ink.g.setStroke(Ink.THIN);
			}
		}
		ink.textAt(words, f, ready ? Ink.AMBER_INK : Ink.AMBER, x + 2.7f, y + 7.4f);
		return x;
	}

	/** One thing that fits a free spot: the picture, the name, what it does, and "build" or its level at the right. */
	private static void option(Ink ink, PanelModel model, Recommend.Row r, int w, float sy, boolean open)
	{
		final Rectangle rr = new Rectangle(1, Math.round(sy), w - 2, Math.round(STOP));
		if (!open)
		{
			ink.rowHighlight(rr);
		}
		final Gutter gut = new Gutter(ink);
		picture(ink, model, r, A_PICTURE, sy + (STOP - gut.picH) / 2f, gut.picW, gut.picH, false);
		final float right = w - 8f;
		final float left = pill(ink, r.ready ? "build" : r.level, r.ready, right, sy + 3.8f);
		final Named named = named(ink, r.name, NAME, Math.round(left - 3f - gut.aWords));
		final float lineBase = drawName(ink, named, Ink.WHITE, gut.aWords, sy, 11f, 8.2f, 23.4f, 24.6f);
		final Fitted line = fit(ink, r.line, Ink.ui(SHORT, false, 0f), Math.round(right - gut.aWords));
		ink.textAt(line.text, line.font, SHORT_INK, gut.aWords, lineBase);
		final String id = r.id();
		ink.region(rr, () -> ink.openRow.accept(id), PartCard.wiki(model, r.part.name));
	}

	/** One way up for a stat: the picture, "Hull › mahogany", the amount in amber, "upgrade" or the level at the right. */
	private static void step(Ink ink, PanelModel model, StatPaths.Step st, int w, float sy)
	{
		final Gutter gut = new Gutter(ink);
		final Rectangle rr = new Rectangle(1, Math.round(sy), w - 2, Math.round(STOP));
		ink.rowHighlight(rr);
		final Image image = model.picture(PartPictures.item(st.tier));
		if (ink.paint && image != null && PartPictures.drawn(image))
		{
			drawImage(ink, image, A_PICTURE, sy + (STOP - gut.picH) / 2f, gut.picW, gut.picH);
		}
		final float right = w - 8f;
		final String name = Recommend.display(st.upgrade, st.tier);
		// "upgrade available" sits at the right of the name when the name still fits on one line beside it; else it goes
		// on the second line after the amount.
		final String when = st.ready ? "upgrade available" : st.when;
		final Font pillFont = Ink.ui(SMALL, false, 0f);
		final float pillRoom = right - (Ink.width(ink.g, pillFont, when) + 5.4f) - 3f - gut.aWords;
		final boolean beside = !st.ready
			|| ink.textWidth(ink.shrinkTo(name, Ink.ui(NAME, false, 0f), Math.round(pillRoom), NAME_MIN), name) <= pillRoom;
		final float left = beside ? pill(ink, when, st.ready, right, sy + 3.8f) : right;
		final Named named = named(ink, name, NAME, Math.round(left - 3f - gut.aWords));
		final float lineBase = drawName(ink, named, Ink.WHITE, gut.aWords, sy, 11f, 8.2f, 22.6f, 23.6f);
		if (beside)
		{
			final Fitted amount = fit(ink, st.amount, Ink.mono(SMALL, true), Math.round(right - gut.aWords));
			ink.textAt(amount.text, amount.font, Ink.AMBER, gut.aWords, lineBase);
		}
		else
		{
			// The amount keeps its first clause; when "upgrade available" would take that room the shorter "build" stands in.
			final String firstClause = st.amount.contains(" · ") ? st.amount.substring(0, st.amount.indexOf(" · ")) : st.amount;
			final float needed = Ink.width(ink.g, Ink.mono(SMALL, true), firstClause);
			final String longer = " · " + when;
			final String suffix = gut.aWords + needed + Ink.width(ink.g, pillFont, longer) > right ? " · build" : longer;
			final float suffixW = Ink.width(ink.g, pillFont, suffix);
			final Fitted amount = fit(ink, st.amount, Ink.mono(SMALL, true), Math.round(right - gut.aWords - suffixW));
			final float after = ink.textAt(amount.text, amount.font, Ink.AMBER, gut.aWords, lineBase);
			ink.textAt(suffix, pillFont, Ink.GREEN, after, lineBase);
		}
		final String tag = st.upgrade.tag;
		final int row = st.tier.row;
		ink.region(rr, () -> ink.openTier.accept(tag, row), PartCard.wiki(model, st.tier.name));
	}

	/** The dashes a "you are here" line keeps each side of its words at the least, with the gap, in layout units. */
	private static final float HERE_DASH = 9.3f;

	/** The "you are here" words, stepped down to the smallest size when the dashes need the room. */
	private static Font hereFont(Ink ink, PanelModel model, int w)
	{
		return ink.shrinkTo(hereWords(model), Ink.ui(SMALL, false, 0f), Math.round(w - 7f - 2 * HERE_DASH), Ink.SMALL_FLOOR);
	}

	/** Whether the words are too wide for a dashed line to run each side of them even at the smallest size. */
	static boolean hereWraps(Ink ink, PanelModel model, int w)
	{
		return ink.textWidth(hereFont(ink, model, w), hereWords(model)) > w - 7f - 2 * HERE_DASH;
	}

	/** The height of the "you are here" line: one line of words in the dashes, or the dashes and two lines of words. */
	static float hereHeight(Ink ink, PanelModel model, int w)
	{
		return hereWraps(ink, model, w) ? LINE + 8f : LINE;
	}

	/** The dashed amber line the box's whole width, with where the player is in its middle. */
	private static void hereLine(Ink ink, PanelModel model, int w, float sy)
	{
		final String words = hereWords(model);
		final Font f = hereFont(ink, model, w);
		final float tw = Ink.width(ink.g, f, words);
		final float cx = w / 2f;
		final float y = sy + 7.3f;
		if (hereWraps(ink, model, w))
		{
			// Too wide for the dashes to run either side of it: the dashed line whole, the words in two lines under it.
			final String[] two = {"Sailing lvl " + model.levels.sailing + ",", "you are here"};
			if (ink.paint)
			{
				ink.g.setColor(Ink.AMBER);
				ink.g.setStroke(new BasicStroke(1f / ink.zoom));
				dashes(ink, 2f, w - 5f, sy + 3f);
				ink.g.setStroke(Ink.THIN);
			}
			for (int i = 0; i < two.length; i++)
			{
				final Font small = ink.shrinkTo(two[i], Ink.ui(SMALL, false, 0f), w - 8, Ink.SMALL_FLOOR);
				ink.textAt(two[i], small, Ink.AMBER, (w - Ink.width(ink.g, small, two[i])) / 2f, sy + 11.6f + 8f * i);
			}
			return;
		}
		if (ink.paint)
		{
			ink.g.setColor(Ink.AMBER);
			ink.g.setStroke(new BasicStroke(1f / ink.zoom));
			dashes(ink, 2f, cx - tw / 2f - 3.3f, y);
			dashes(ink, cx + tw / 2f + 3.3f, w - 5f, y);
			ink.g.setStroke(Ink.THIN);
		}
		ink.textAt(words, f, Ink.AMBER, cx - tw / 2f, sy + 9.6f);
	}

	private static void dashes(Ink ink, float x0, float x1, float y)
	{
		float x = x0;
		while (x < x1)
		{
			ink.g.draw(new Line2D.Float(x, y, Math.min(x + 2.67f, x1), y));
			x += 4.67f;
		}
	}
}
