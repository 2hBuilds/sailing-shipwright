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
 * pixel size at 150 % text divided by 1.5, the layout unit - except a row's height: every row (and the dashed line)
 * is one of the panel's grid squares, 40 real pixels, and starts on a major grid line ({@link #cell}).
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
	/**
	 * The dim lines' height (18 px at 150 %). A row of the list is one grid square tall instead ({@link #cell}): the
	 * user drew the panel's big grid lines round each row (2026-12-12, "make sure each option fits into what i drew as
	 * a cell").
	 */
	private static final float BOUGHT = 18f / 1.5f;
	/**
	 * The short line under a row's name: 10.5 px at 150 % (the user, 2026-12-06: "at 150% its small"), the size of the
	 * words in an opened row, in the label blue (a brighter blue was tried; the user: "i like the old color better").
	 */
	static final float SHORT = 10.5f / 1.5f;
	static final Color SHORT_INK = Ink.LABEL;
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
			// The line sits halfway between the level and the picture (the user's pick "C", 2026-12-13: the dot looked
			// pushed towards its number, 4 px from it and 12 px from the picture).
			lx = LX * g + LINE_SHIFT * g;
			levelRight = lx - DOT / 2f - LEVEL_GAP;
			picture = PICTURE * g;
			picW = PIC_W * g;
			picH = PIC_H * g;
			builtW = BUILT_W * g;
			builtH = BUILT_H * g;
			words = picture + picW + 3.5f;
			aWords = A_PICTURE + picW + 3.5f;
		}
	}
	/** A dot's size: 8 px at 175 % (the user's pick from 4 to 13 px, 2026-12-13). */
	static final float DOT = 8f / 1.75f;
	/** How far the road's line sits right of where it was, so the dot has the same room on both sides. */
	private static final float LINE_SHIFT = 3.5f / 1.5f;
	/**
	 * How far a row's part picture sits right of its box, 4 px at 175 % (the user's pick over their own screenshot,
	 * 2026-12-13: the game's pictures fill their box to its left edge, so they sat against the dot). Its left edge then
	 * lines up with a built row's smaller picture; the words do not move.
	 */
	static final float PICTURE_NUDGE = 4f / 1.75f;
	/**
	 * A level row's hollow ring: the line blue of the drawing (the user, 2026-12-13, after trying it, then the label blue:
	 * "the dots we should make line blue"); the level beside it stays amber, so a locked row still reads as locked.
	 */
	static final Color LEVEL_RING = Ink.LINE_DIM;
	/** The gap from a level's last digit to its dot: 7.5 px at 175 %. */
	private static final float LEVEL_GAP = 7.5f / 1.75f;

	/** The baseline that puts the drawn glyphs of {@code s} (not the font's line) on {@code mid}, as a dot beside it is. */
	static float centred(Ink ink, Font f, String s, float mid)
	{
		if (s == null || s.isEmpty())
		{
			return mid;
		}
		final Rectangle2D b = f.createGlyphVector(ink.g.getFontRenderContext(), s).getVisualBounds();
		return mid - (float) (b.getY() + b.getHeight() / 2);
	}

	/**
	 * An opened row's frame: on the same two sides as every other box on the page, x = 0 and x = w - 1 (the view moves
	 * the page so those sit the same distance from both of its edges).
	 */
	static float frameWidth(Ink ink, int w)
	{
		return w - 1f;
	}

	/** Where an opened row's frame starts. */
	static final float FRAME_X = 0f;
	private static final float PAD = 4f / 1.5f;
	/**
	 * Inside a row's square the name and its short line stand as one tight block, centred on the row's middle: from the
	 * name's baseline to the short line's, between a name's own lines, and between a short line's lines.
	 */
	private static final float NAME_TO_LINE = 8.6f;
	private static final float NAME_STEP = 7.2f;
	private static final float LINE_STEP = 7.6f;
	/** The block's depth under the last baseline (descenders). */
	private static final float BLOCK_FOOT = 1.6f;
	/** How far past a grid line the fold line may end and still let the first row start on that line, in layout units. */
	static final float TUCK = 6f;
	/** How far below its tightest place under the switch the tucked fold line sits (2.6 px at 175 %; the user's "B"). */
	static final float FOLD_DROP = 1.5f;
	/** The fold line's click area starts this far below its top, so a tucked fold line stays clear of the switch. */
	static final float FOLD_CLICK_TOP = 2f;

	/** One of the panel's big grid squares, in layout units: every row of the list is one (or, to wrap, two). */
	static float cell(Ink ink)
	{
		return Ink.GRID_SQUARE / ink.zoom;
	}

	/**
	 * How far down the page, in layout units, the next major grid line lies from {@code y} (on the page, in the list's
	 * own units); nothing when {@code y} is on one. The view's top inside the panel is {@link Ink#gridTop}.
	 */
	private static float toGrid(Ink ink, float y)
	{
		final float abs = ink.gridTop + y * ink.zoom;
		final float snapped = (float) Math.ceil((abs - 0.01f) / Ink.GRID_SQUARE) * Ink.GRID_SQUARE;
		return (snapped - abs) / ink.zoom;
	}

	/** A row's height: one square, or two when its name or its short line takes more than one line. */
	private static float rowHeight(Ink ink, int nameLines, int shortLines)
	{
		return cell(ink) * (nameLines > 1 || shortLines > 1 ? 2 : 1);
	}

	/**
	 * Whether a thing of the list starts on a major grid line: every row, the dashed line and the end line. The dim
	 * lines (the fold, "the boat as bought", the notes) go wherever they fall.
	 */
	private static boolean onGrid(int type)
	{
		return type == T_BUILT || type == T_NOW || type == T_LINE || type == T_LEVEL || type == T_END || type == T_OPTION
			|| type == T_STEP;
	}

	/** The height of a row to build now or at a level. */
	private static float stopHeight(Ink ink, Recommend.Row r, int w)
	{
		return rowHeight(ink, nameLines(rowNamed(ink, r.name, NAME, wordsRoom(ink, w))), lineFor(ink, r, w).lines.size());
	}

	/** A built row's name: the whole width right of its picture, on one line. */
	private static Named builtNamed(Ink ink, Recommend.Row r, int w)
	{
		return rowNamed(ink, r.name, LEVEL, Math.round(w - 6f - new Gutter(ink).words));
	}

	/** The width of a pill holding {@code words}. */
	private static float pillWidth(Ink ink, String words)
	{
		return Ink.width(ink.g, Ink.ui(SMALL, false, 0f), words) + 5.4f;
	}

	/** A spot option's name, set in the room its pill (the word "build" or its level) leaves. */
	private static Named optionNamed(Ink ink, Recommend.Row r, int w)
	{
		final float left = w - 8f - pillWidth(ink, r.ready ? "build" : r.level);
		return rowNamed(ink, r.name, NAME, Math.round(left - 3f - new Gutter(ink).aWords));
	}

	/** How a stat's step is set: its name, and whether "upgrade available" (or the level) sits beside the name. */
	private static final class StepFace
	{
		final String when;
		final boolean beside;
		final Named named;

		StepFace(String when, boolean beside, Named named)
		{
			this.when = when;
			this.beside = beside;
			this.named = named;
		}
	}

	private static StepFace stepFace(Ink ink, StatPaths.Step st, int w)
	{
		final Gutter gut = new Gutter(ink);
		final float right = w - 8f;
		final String name = Recommend.display(st.upgrade, st.tier);
		// "upgrade available" (or the level) sits at the right of the name when the name still fits on one line beside it;
		// else it goes on the second line after the amount, so the row stays one square.
		final String when = st.ready ? "upgrade available" : st.when;
		final int pillRoom = Math.round(right - pillWidth(ink, when) - 3f - gut.aWords);
		final boolean beside = ink.textWidth(ink.shrinkTo(name, Ink.ui(NAME, false, 0f), pillRoom, NAME_MIN), name) <= pillRoom;
		final float left = beside ? right - pillWidth(ink, when) : right;
		return new StepFace(when, beside, rowNamed(ink, name, NAME, Math.round(left - 3f - gut.aWords)));
	}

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
		/** The first (or only) line. */
		final String text;
		/** Every line: one, or two when a short line wraps. */
		final List<String> lines;
		final Font font;

		Fitted(String text, Font font)
		{
			this(Collections.singletonList(text), font);
		}

		Fitted(List<String> lines, Font font)
		{
			this.text = lines.isEmpty() ? "" : lines.get(0);
			this.lines = lines;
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
	static String endWords(Recommend.Road road, boolean all)
	{
		return road.lockedHidden ? "locked upgrades are hidden (settings)"
			: all ? "level 99: nothing left to build" : "level 99: end of suggestions";
	}

	/** The room a row's name and short line have to the right of the picture, in layout units. */
	static int wordsRoom(Ink ink, int w)
	{
		return Math.round(w - 8f - new Gutter(ink).words);
	}

	/** The room a spot option's short line has, left of the panel's right margin, in layout units. */
	static int optionRoom(Ink ink, int w)
	{
		return Math.round(w - 8f - new Gutter(ink).aWords);
	}

	/** The grey a facility's name is set in when nothing suggests it (only the list of everything has one). */
	static final Color OPTIONAL_INK = new Color(150, 165, 185);
	/** The dim line under the fold that says what the grey names are. */
	static final String OPTIONAL_KEY = "grey names: optional extras";

	/** The words a short line never ends on: a line that would is given the word less. */
	private static final java.util.Set<String> DANGLING = new java.util.HashSet<>(java.util.Arrays.asList(
		"the", "of", "a", "an", "to", "with", "from", "for", "and", "or", "in", "on", "at", "by", "as"));
	/** The most lines a short line takes: two, and a third only where the panel is too narrow for two at the smallest size. */
	static final int MOST_LINES = 3;

	/** Whether {@code s} ends on a word that cannot end a line ("the", "of", "to", ...). */
	static boolean dangles(String s)
	{
		final String t = s.trim();
		final int space = t.lastIndexOf(' ');
		return DANGLING.contains((space < 0 ? t : t.substring(space + 1)).toLowerCase(java.util.Locale.ROOT));
	}

	/** {@code s} without the words that cannot end a line. */
	private static String undangled(String s)
	{
		String t = s.trim();
		while (dangles(t) && t.indexOf(' ') > 0)
		{
			t = t.substring(0, t.lastIndexOf(' ')).trim();
		}
		return t;
	}

	/** A row's short line, set to fit the room right of its picture. */
	static Fitted lineFor(Ink ink, Recommend.Row r, int w)
	{
		return shortFor(ink, r, wordsRoom(ink, w));
	}

	/**
	 * A short line and its shorter forms, the longest first: the whole line; without a trailing " (...)" bracket; the
	 * list's own briefer wording ({@link Wording#brief}) of what is left; then with trailing clauses dropped (at " · "
	 * and ", "), the briefer wording of each tried too; last "word A → B" as "word → B".
	 */
	static List<String> forms(String line)
	{
		final List<String> out = new ArrayList<>();
		String t = line;
		out.add(t);
		final int bracket = t.lastIndexOf(" (");
		if (bracket > 0 && t.endsWith(")"))
		{
			t = t.substring(0, bracket);
			out.add(t);
		}
		addBrief(out, t);
		while (true)
		{
			final int cut = Math.max(t.lastIndexOf(" · "), t.lastIndexOf(", "));
			if (cut <= 0)
			{
				break;
			}
			t = t.substring(0, cut).replaceAll("\\s*→$", "");
			out.add(t);
			addBrief(out, t);
		}
		final String arrow = t.replaceAll("^(\\S+) \\S+ → (\\S+)$", "$1 → $2");
		if (!arrow.equals(t))
		{
			out.add(arrow);
		}
		return out;
	}

	private static void addBrief(List<String> out, String line)
	{
		final String brief = Wording.brief(line);
		if (brief != null)
		{
			out.add(brief);
		}
	}

	/**
	 * A short line set in {@code room} units, never stopped in the middle of a phrase: ONE line, the first of its
	 * {@link #forms} that fits (the type may step down by {@link #STEP_DOWN}). Only when none fits (past 175 % text) does
	 * it go on a second line at a word boundary, at the same size; when two lines are not enough the type steps down to
	 * the floor, and as the very last resort whole trailing words go (never leaving "the", "of", ... at the end).
	 */
	static Fitted shortFor(Ink ink, Recommend.Row r, int room)
	{
		final Font base = Ink.ui(SHORT, false, 0f);
		final float floor = base.getSize2D() - STEP_DOWN;
		for (String form : forms(r.line))
		{
			final Font sized = ink.shrinkTo(form, base, room, floor);
			if (ink.textWidth(sized, form) <= room)
			{
				return new Fitted(form, sized);
			}
		}
		// Nothing fits on one line: the line's first clause goes on two lines at the same size, then smaller, down to the
		// floor (9 px at 150 %); only when two are not enough at the floor does it take a third, at the largest size that
		// holds it.
		String body = r.line;
		while (true)
		{
			final int cut = Math.max(body.lastIndexOf(" · "), body.lastIndexOf(", "));
			if (cut <= 0)
			{
				break;
			}
			body = body.substring(0, cut).replaceAll("\\s*→$", "");
		}
		final String text = body;
		for (int most = 2; most <= MOST_LINES; most++)
		{
			for (float size = base.getSize2D(); size >= Ink.SMALL_FLOOR - 0.001f; size -= 0.2f)
			{
				final Font f = base.deriveFont(size);
				final List<String> lines = ink.wrap(text, f, room);
				if (lines.size() <= most && lines.stream().allMatch(l -> ink.textWidth(f, l) <= room))
				{
					return new Fitted(lines, f);
				}
			}
		}
		// The last resort: whole words go from the end until two lines hold it.
		final Font f = base.deriveFont(Ink.SMALL_FLOOR);
		String t = text;
		while (t.indexOf(' ') > 0)
		{
			t = t.substring(0, t.lastIndexOf(' '));
			final String kept = undangled(t);
			final List<String> lines = ink.wrap(kept, f, room);
			if (lines.size() <= MOST_LINES && lines.stream().allMatch(l -> ink.textWidth(f, l) <= room))
			{
				return new Fitted(lines, f);
			}
		}
		return new Fitted(text, f);
	}

	/** Draws a row's short line from {@code x}, its first line on {@code base}, in the label blue. */
	private static void shortLine(Ink ink, Fitted line, float x, float base)
	{
		for (int i = 0; i < line.lines.size(); i++)
		{
			ink.textAt(line.lines.get(i), line.font, SHORT_INK, x, base + i * LINE_STEP);
		}
	}

	/**
	 * The baseline of a name's first line when the name and what stands under it ({@code under} lines) are one tight
	 * block, centred on {@code mid}.
	 */
	private static float nameBase(int nameLines, int under, float mid)
	{
		final float block = NAME * 0.72f + (nameLines - 1) * NAME_STEP + NAME_TO_LINE + (under - 1) * LINE_STEP + BLOCK_FOOT;
		return mid - block / 2f + NAME * 0.72f;
	}

	/** The words of the switch's two cells. */
	static final String SUGGESTED = "Suggested";
	static final String ALL = "All";
	static final String TIP_SUGGESTED = "Show only the suggestions";
	static final String TIP_ALL = "Show everything that fits this boat";
	private static final float CELL_PAD = 3.2f;
	private static final float CELL_H = 9f;

	/** The width of the switch's two cells together, in layout units. */
	private static float switchWidth(Ink ink)
	{
		final Font f = Ink.ui(SMALL, false, 0f);
		return Ink.width(ink.g, f, SUGGESTED) + Ink.width(ink.g, f, ALL) + 4 * CELL_PAD;
	}

	/**
	 * The "Suggested | All" switch, its right edge at {@code right}, the words on {@code base}: the cell in force filled
	 * amber with dark words, the other outlined in amber. Each cell is a button with a tip.
	 */
	/**
	 * The switch's colours, deep blue (the user's pick "C", 2026-12-13: "i do not love this yellow"): the chosen half
	 * filled with the rule blue and its word white, the other word in the label blue, both halves outlined in the rule.
	 */
	static final Color SWITCH_ON = Ink.RULE;
	static final Color SWITCH_ON_WORDS = Ink.WHITE;
	static final Color SWITCH_OFF_WORDS = Ink.LABEL;

	private static void paintSwitch(Ink ink, float right, float base)
	{
		final Font f = Ink.ui(SMALL, false, 0f);
		final float sw = Ink.width(ink.g, f, SUGGESTED) + 2 * CELL_PAD;
		final float aw = Ink.width(ink.g, f, ALL) + 2 * CELL_PAD;
		final float x0 = right - sw - aw;
		final float y = base - 6.6f;
		final boolean all = ink.listAll;
		if (ink.paint)
		{
			final Rectangle2D.Float left = new Rectangle2D.Float(x0, y, sw, CELL_H);
			final Rectangle2D.Float rightCell = new Rectangle2D.Float(x0 + sw, y, aw, CELL_H);
			ink.g.setColor(SWITCH_ON);
			ink.g.fill(all ? rightCell : left);
			ink.g.setStroke(new BasicStroke(1f / ink.zoom));
			ink.g.draw(left);
			ink.g.draw(rightCell);
			ink.g.setStroke(Ink.THIN);
		}
		ink.textAt(SUGGESTED, f, all ? SWITCH_OFF_WORDS : SWITCH_ON_WORDS, x0 + CELL_PAD, base);
		ink.textAt(ALL, f, all ? SWITCH_ON_WORDS : SWITCH_OFF_WORDS, x0 + sw + CELL_PAD, base);
		ink.button(new Rectangle(Math.round(x0), Math.round(y), Math.round(sw), Math.round(CELL_H) + 1),
			() -> ink.setListAll.accept(false), HoverCard.Content.tip(TIP_SUGGESTED, ""));
		ink.button(new Rectangle(Math.round(x0 + sw), Math.round(y), Math.round(aw), Math.round(CELL_H) + 1),
			() -> ink.setListAll.accept(true), HoverCard.Content.tip(TIP_ALL, ""));
	}

	/** Whether the "N built" line's words and the count fit one line, and where the built words start when they do. */
	private static float foldBuiltX(Ink ink, Recommend.Road road, int w)
	{
		final Font f = Ink.ui(SMALL, false, 0f);
		final String count = readyWords(road);
		final float countW = count.isEmpty() ? 0 : Ink.width(ink.g, f, count);
		final float builtW = road.built.isEmpty() ? 0 : Ink.width(ink.g, f, builtWords(road.built.size(), true));
		final float words = new Gutter(ink).words;
		for (float x : new float[]{words, A_PICTURE + 1f})
		{
			if (x + builtW + (countW > 0 && builtW > 0 ? 6f : 0f) + countW <= w - 3f)
			{
				return x;
			}
		}
		return -1;
	}

	/** The height of the "N built" line: one line, or two when the count has to go under the words. */
	private static float foldHeight(Ink ink, Recommend.Road road, int w)
	{
		return foldBuiltX(ink, road, w) >= 0 ? BOUGHT : BOUGHT + 8f;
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

	/** The part whose name runs long in the list, and what the list calls it (the user, 2026-12-13: "Use Sails"). */
	private static final String MAST = "Mast & sails";
	private static final String MAST_SHORT = "Sails";

	/** The level beside a row's dot: the Sailing level the tier needs on a row to build now, else the row's own level. */
	static String nowLevel(Recommend.Row r, boolean now)
	{
		if (!now)
		{
			return r.level;
		}
		return r.part == null || r.part.sailing <= 0 ? "" : String.valueOf(r.part.sailing);
	}

	/**
	 * A part's name as the list writes it: "Sails › mahogany" for "Mast & sails › mahogany", which at 175 % ran to two
	 * lines. The drawing's label and the game's own description keep "mast & sails".
	 */
	static String listName(String name)
	{
		return name.startsWith(MAST) ? MAST_SHORT + name.substring(MAST.length()) : name;
	}

	/** A row's name ({@link #listName}) at {@code size}, stepped down and wrapped as {@link #named} does. */
	static Named rowNamed(Ink ink, String name, float size, int room)
	{
		return named(ink, listName(name), size, room);
	}

	/** {@code name} at {@code size} stepped down to {@link #NAME_MIN} to fit {@code room}; wrapped when it still does not. */
	static Named named(Ink ink, String name, float size, int room)
	{
		final Font sized = ink.shrinkTo(name, Ink.ui(size, false, 0f), room, NAME_MIN);
		return new Named(ink.wrap(name, sized, room), sized);
	}

	/** How many lines a name is drawn on: one, or two (a third wraps on to the second). */
	private static int nameLines(Named n)
	{
		return Math.min(2, Math.max(1, n.lines.size()));
	}

	/**
	 * Draws a name from {@code x}: one line with its baseline at {@code base}, or two lines at {@code base} and a step
	 * under; returns the baseline the short line under it takes.
	 */
	private static float drawName(Ink ink, Named n, Color colour, float x, float base)
	{
		if (n.lines.size() < 2)
		{
			ink.textAt(n.lines.isEmpty() ? "" : n.lines.get(0), n.font, colour, x, base);
			return base + NAME_TO_LINE;
		}
		ink.textAt(n.lines.get(0), n.font, colour, x, base);
		final StringBuilder rest = new StringBuilder(n.lines.get(1));
		for (int i = 2; i < n.lines.size(); i++)
		{
			rest.append(' ').append(n.lines.get(i));
		}
		ink.textAt(rest.toString(), n.font, colour, x, base + NAME_STEP);
		return base + NAME_STEP + NAME_TO_LINE;
	}

	/** A name's colour in the list: white, or the dim grey of an extra nothing suggests. */
	private static Color nameInk(Recommend.Row r)
	{
		return r.optional ? OPTIONAL_INK : Ink.WHITE;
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
		final Recommend.Road road = view.roadFor(ink.listAll);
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
			ink.textAt(back, head, Ink.LABEL, w - 3 - bw, titleBase);
			ink.region(new Rectangle(Math.round(w - 6 - bw), top - 1, Math.round(bw + 6), BACK_H), () -> ink.back.run(),
				Collections.emptyList());
			final String title = answerTitle(view, ink.answerSpot, ink.pinnedStat);
			final int room = Math.round(w - 14 - bw);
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
			final int titleEnd = ink.text("WHAT TO BUILD NEXT", head, Ink.AMBER, 2, titleBase);
			// The switch sits at the right of the title; when it does not fit there it goes on the line under it.
			if (titleEnd + 6 + switchWidth(ink) <= w - 3)
			{
				paintSwitch(ink, w - 3, titleBase);
			}
			else
			{
				paintSwitch(ink, w - 3, titleBase + 11);
				extra = 11;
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
				items.add(new Item(T_OPTION, r,
					rowHeight(ink, nameLines(optionNamed(ink, r, w)), shortFor(ink, r, optionRoom(ink, w)).lines.size())));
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
				final Item it = new Item(T_STEP, null, rowHeight(ink, nameLines(stepFace(ink, st, w).named), 1));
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
			if (!road.built.isEmpty() || !road.now.isEmpty())
			{
				items.add(new Item(T_FOLD, null, foldHeight(ink, road, w)));
			}
			if (ink.listAll)
			{
				final Item key = new Item(T_NOTE, null, NOTE);
				key.note = OPTIONAL_KEY;
				items.add(key);
			}
			if (layout.builtShown)
			{
				items.add(new Item(T_BOUGHT, null, BOUGHT));
				for (Recommend.Row r : road.built)
				{
					items.add(new Item(T_BUILT, r, rowHeight(ink, nameLines(builtNamed(ink, r, w)), 1)));
				}
			}
			for (Recommend.Row best : road.now)
			{
				final Recommend.Row r = road.inPlaceOf(best, ink.openId);
				items.add(new Item(T_NOW, r, stopHeight(ink, r, w)));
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
					items.add(new Item(T_LEVEL, r, stopHeight(ink, r, w)));
				}
				items.add(new Item(T_END, null, NOTE));
			}
		}
		float cy = PAD * 0.7f;
		Item fold = null;
		for (Item it : items)
		{
			if (onGrid(it.type))
			{
				// The first row after the fold line starts on the grid line just above where the fold line ends when that
				// is only a little way back: the fold line moves up into the room under the switch (the user, 2026-12-15,
				// "the Hull can start on one square above ... and not have that awkward gap"; height B of fold-drop.png).
				final float down = toGrid(ink, listTop + cy);
				final float over = down > 0.01f ? cell(ink) - down : 0f;
				if (fold != null && over > 0f && over <= TUCK)
				{
					fold.top -= Math.max(0f, over - FOLD_DROP);
					cy -= over;
				}
				else
				{
					cy += down;
				}
				fold = null;
			}
			else if (it.type == T_FOLD)
			{
				fold = it;
			}
			it.top = cy;
			cy += it.height;
			final boolean opens = it.type == T_NOW || it.type == T_LEVEL || it.type == T_OPTION || it.type == T_BUILT;
			if (it.row != null && opens)
			{
				if (it.row.id().equals(ink.openId))
				{
					it.block = RowDetails.height(ink, model, view, it.row, w) + 2f / 1.5f;
					cy += it.block;
				}
				layout.tops.put(it.row.id(), new float[]{listTop + it.top, it.height + it.block});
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
					fold(ink, layout, road, w, sy);
					break;
				case T_BOUGHT:
					dimLine(ink, boughtWords(road), new Gutter(ink).words, sy + 8.6f, w);
					break;
				case T_BUILT:
					built(ink, model, it.row, w, sy, it.row.id().equals(ink.outlineId), it.row.id().equals(ink.openId));
					if (it.block > 0)
					{
						RowDetails.paint(ink, model, view, it.row, FRAME_X, sy, frameWidth(ink, w), it.height);
					}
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
						RowDetails.paint(ink, model, view, it.row, FRAME_X, sy, frameWidth(ink, w), it.height);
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
					dimLine(ink, endWords(road, ink.listAll), new Gutter(ink).words, sy + 8.6f, w);
					break;
			}
		}
		return Math.round(layout.bottom) + FOOT;
	}

	/** The dim "7 built ›" line that folds the built rows away; open it reads "7 built ▾". The whole row is the button. */
	private static void fold(Ink ink, Layout layout, Recommend.Road road, int w, float sy)
	{
		final Font f = Ink.ui(SMALL, false, 0f);
		final String count = readyWords(road);
		final float x = foldBuiltX(ink, road, w);
		if (!road.built.isEmpty())
		{
			final Rectangle rr = new Rectangle(1, Math.round(sy + FOLD_CLICK_TOP), w - 2, Math.round(BOUGHT - FOLD_CLICK_TOP));
			layout.builtLine = rr;
			ink.rowHighlight(rr);
			ink.textAt(builtWords(layout.builtCount, ink.builtOpen), f, Ink.LINE_DIM, x >= 0 ? x : A_PICTURE + 1f, sy + 8.6f);
			ink.region(rr, () -> ink.toggleBuilt.run(), Collections.emptyList());
		}
		if (!count.isEmpty())
		{
			// At the right end of the line; under the built words when the two do not fit one line.
			ink.textAt(count, f, Ink.GREEN, w - 3f - Ink.width(ink.g, f, count), x >= 0 ? sy + 8.6f : sy + 16.6f);
		}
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
				aFirst = aFirst < 0 ? it.top + it.height / 2f : aFirst;
				aLast = it.top + it.height / 2f;
			}
			else if (it.type == T_NOW)
			{
				aFirst = aFirst < 0 ? it.top + it.height / 2f : aFirst;
				aLast = it.top + it.height / 2f;
			}
			else if (it.type == T_LEVEL)
			{
				bFirst = bFirst < 0 ? it.top + it.height / 2f : bFirst;
				bLast = it.top + it.height / 2f;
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

	/**
	 * Something already on the boat, one square tall: dim, with a tick on the road line in place of a dot (on a disc of
	 * the ground, so the line does not run through it), the level beside it and the name over the whole width.
	 */
	private static void built(Ink ink, PanelModel model, Recommend.Row r, int w, float sy, boolean outlined, boolean open)
	{
		final Gutter gut = new Gutter(ink);
		final Named named = builtNamed(ink, r, w);
		final float h = rowHeight(ink, nameLines(named), 1);
		final float mid = sy + h / 2f;
		final Rectangle rr = new Rectangle(1, Math.round(sy), w - 2, Math.round(h));
		if (!open)
		{
			ink.rowHighlight(rr);
		}
		if (ink.paint && outlined)
		{
			ink.g.setColor(Ink.AMBER);
			ink.g.setStroke(new BasicStroke(1f / ink.zoom));
			ink.g.draw(new Rectangle2D.Float(2.5f, sy + 0.5f, w - 7f, h - 1f));
			ink.g.setStroke(Ink.THIN);
		}
		if (ink.paint)
		{
			ink.g.setColor(GROUND);
			ink.g.fill(new Ellipse2D.Float(gut.lx - DOT / 2f, mid - DOT / 2f, DOT, DOT));
		}
		final Font tickFont = Ink.ui(LEVEL, true, 0f);
		ink.textAt("✓", tickFont, Ink.LINE_DIM, gut.lx - Ink.width(ink.g, tickFont, "✓") / 2f, centred(ink, tickFont, "✓", mid));
		final Font small = Ink.ui(SMALL, false, 0f);
		ink.textAt(r.level, small, Ink.LINE_DIM, gut.levelRight - Ink.width(ink.g, small, r.level), centred(ink, small, r.level, mid));
		final float ph = Math.min(gut.builtH, cell(ink) - 4f);
		final float pw = gut.builtW * ph / gut.builtH;
		picture(ink, model, r, gut.picture + (gut.picW - pw) / 2f, mid - ph / 2f, pw, ph, true);
		if (named.lines.size() < 2)
		{
			ink.textAt(named.lines.isEmpty() ? "" : named.lines.get(0), named.font, Ink.MUTED, gut.words, mid + 2.4f);
		}
		else
		{
			ink.textAt(named.lines.get(0), named.font, Ink.MUTED, gut.words, mid - 0.8f);
			ink.textAt(named.lines.get(1), named.font, Ink.MUTED, gut.words, mid + 6.4f);
		}
		final String id = r.id();
		ink.region(rr, () -> ink.openRow.accept(id), PartCard.wiki(model, r.part.name));
	}

	/** A row to build now (a green dot) or at a level (an amber ring): the picture, the name, what it does. */
	private static void stop(Ink ink, PanelModel model, Recommend.Row r, boolean now, int w, float sy, boolean open)
	{
		final Gutter gut = new Gutter(ink);
		final Fitted line = lineFor(ink, r, w);
		final Named named = rowNamed(ink, r.name, NAME, wordsRoom(ink, w));
		final float h = rowHeight(ink, nameLines(named), line.lines.size());
		final float mid = sy + h / 2f;
		final Rectangle rr = new Rectangle(1, Math.round(sy), w - 2, Math.round(h));
		if (!open)
		{
			ink.rowHighlight(rr);
		}
		if (ink.paint)
		{
			final Ellipse2D.Float dot = new Ellipse2D.Float(gut.lx - DOT / 2f, mid - DOT / 2f, DOT, DOT);
			if (now)
			{
				ink.g.setColor(Ink.GREEN);
				ink.g.fill(dot);
			}
			else
			{
				ink.g.setColor(GROUND);
				ink.g.fill(dot);
				ink.g.setColor(LEVEL_RING);
				ink.g.setStroke(new BasicStroke(1f));
				ink.g.draw(dot);
				ink.g.setStroke(Ink.THIN);
			}
		}
		// The level the tier needs, beside its dot: amber on a level row; green on a row you can build now (the user,
		// 2026-12-13: "show the levels for the recommended upgrade ... like we do in the rest").
		final String level = nowLevel(r, now);
		final Font levelFont = Ink.ui(LEVEL, true, 0f);
		ink.textAt(level, levelFont, now ? Ink.GREEN : Ink.AMBER, gut.levelRight - Ink.width(ink.g, levelFont, level),
			centred(ink, levelFont, level, mid));
		final float ph = Math.min(gut.picH, cell(ink) - 4f);
		final float pw = gut.picW * ph / gut.picH;
		picture(ink, model, r, gut.picture + PICTURE_NUDGE + (gut.picW - pw) / 2f, mid - ph / 2f, pw, ph, false);
		final float nameAt = nameBase(nameLines(named), line.lines.size(), mid);
		shortLine(ink, line, gut.words, drawName(ink, named, nameInk(r), gut.words, nameAt));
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
		final Gutter gut = new Gutter(ink);
		final Fitted line = shortFor(ink, r, optionRoom(ink, w));
		final Named named = optionNamed(ink, r, w);
		final float h = rowHeight(ink, nameLines(named), line.lines.size());
		final float mid = sy + h / 2f;
		final Rectangle rr = new Rectangle(1, Math.round(sy), w - 2, Math.round(h));
		if (!open)
		{
			ink.rowHighlight(rr);
		}
		final float ph = Math.min(gut.picH, cell(ink) - 4f);
		final float pw = gut.picW * ph / gut.picH;
		picture(ink, model, r, A_PICTURE + (gut.picW - pw) / 2f, mid - ph / 2f, pw, ph, false);
		final float nameAt = nameBase(nameLines(named), line.lines.size(), mid);
		pill(ink, r.ready ? "build" : r.level, r.ready, w - 8f, nameAt - 7.4f);
		shortLine(ink, line, gut.aWords, drawName(ink, named, nameInk(r), gut.aWords, nameAt));
		final String id = r.id();
		ink.region(rr, () -> ink.openRow.accept(id), PartCard.wiki(model, r.part.name));
	}

	/** One way up for a stat: the picture, "Hull › mahogany", the amount in amber, "upgrade" or the level at the right. */
	private static void step(Ink ink, PanelModel model, StatPaths.Step st, int w, float sy)
	{
		final Gutter gut = new Gutter(ink);
		final StepFace face = stepFace(ink, st, w);
		final Named named = face.named;
		final String when = face.when;
		final boolean beside = face.beside;
		final float h = rowHeight(ink, nameLines(named), 1);
		final float mid = sy + h / 2f;
		final Rectangle rr = new Rectangle(1, Math.round(sy), w - 2, Math.round(h));
		ink.rowHighlight(rr);
		final Image image = model.picture(PartPictures.item(st.tier));
		if (ink.paint && image != null && PartPictures.drawn(image))
		{
			final float ph = Math.min(gut.picH, cell(ink) - 4f);
			final float pw = gut.picW * ph / gut.picH;
			drawImage(ink, image, A_PICTURE + (gut.picW - pw) / 2f, mid - ph / 2f, pw, ph);
		}
		final float right = w - 8f;
		final Font pillFont = Ink.ui(SMALL, false, 0f);
		final float nameAt = nameBase(nameLines(named), 1, mid);
		if (beside)
		{
			pill(ink, when, st.ready, right, nameAt - 7.4f);
		}
		final float lineBase = drawName(ink, named, Ink.WHITE, gut.aWords, nameAt);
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
			final String suffix = st.ready && gut.aWords + needed + Ink.width(ink.g, pillFont, longer) > right ? " · build" : longer;
			final float suffixW = Ink.width(ink.g, pillFont, suffix);
			final Fitted amount = fit(ink, st.amount, Ink.mono(SMALL, true), Math.round(right - gut.aWords - suffixW));
			final float after = ink.textAt(amount.text, amount.font, Ink.AMBER, gut.aWords, lineBase);
			ink.textAt(suffix, pillFont, st.ready ? Ink.GREEN : Ink.AMBER, after, lineBase);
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

	/** The height of the "you are here" line: one square (words in the dashes), or two (the dashes, two lines of words). */
	static float hereHeight(Ink ink, PanelModel model, int w)
	{
		return hereWraps(ink, model, w) ? 2 * cell(ink) : cell(ink);
	}

	/** The dashed amber line the box's whole width, with where the player is in its middle. */
	private static void hereLine(Ink ink, PanelModel model, int w, float sy)
	{
		final String words = hereWords(model);
		final Font f = hereFont(ink, model, w);
		final float tw = Ink.width(ink.g, f, words);
		final float cx = w / 2f;
		final float y = sy + hereHeight(ink, model, w) / 2f;
		if (hereWraps(ink, model, w))
		{
			// Too wide for the dashes to run either side of it: the dashed line whole, the words in two lines under it.
			final String[] two = {"Sailing lvl " + model.levels.sailing + ",", "you are here"};
			if (ink.paint)
			{
				ink.g.setColor(Ink.AMBER);
				ink.g.setStroke(new BasicStroke(1f / ink.zoom));
				dashes(ink, 2f, w - 5f, y - 5f);
				ink.g.setStroke(Ink.THIN);
			}
			for (int i = 0; i < two.length; i++)
			{
				final Font small = ink.shrinkTo(two[i], Ink.ui(SMALL, false, 0f), w - 8, Ink.SMALL_FLOOR);
				ink.textAt(two[i], small, Ink.AMBER, (w - Ink.width(ink.g, small, two[i])) / 2f, y + 3.6f + 8f * i);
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
		ink.textAt(words, f, Ink.AMBER, cx - tw / 2f, y + 2.3f);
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
