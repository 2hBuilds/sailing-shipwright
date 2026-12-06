package com.sailingshipwright;

import java.awt.Color;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The boat's numbers in one small box (the user's pick, 2026-12-05): nine cells in three columns, and the four waters
 * on a line under them. The values are the boat as it is (the game's own numbers while aboard). A green arrow after a
 * label says something that can be built now raises that stat; a click on a cell fills the build list's box with what raises it. Sizes are the
 * picture's pixels at 150 % text divided by 1.5.
 */
final class StatsBox
{
	/** A row of cells is 30 px at 150 % text (the first, 24 px, was hard to read); the box's height follows. */
	static final int ROW = 20;
	/** Type: labels and waters 9.6 px, values bold mono 12 px (at 150 %, in layout units). */
	private static final float LABEL = Ink.SMALL;
	private static final float VALUE = 12f / 1.5f;
	private static final Color FILL = new Color(11, 38, 72);
	private static final Color RULE = new Color(30, 74, 120);

	/** One cell: its label, the stat it shows, the stat that rides with it in "what raises it", its name and value. */
	static final class Cell
	{
		final String label;
		final Stats.Kind kind;
		final Stats.Kind also;
		final String name;
		final String value;

		Cell(String label, Stats.Kind kind, Stats.Kind also, String name, String value)
		{
			this.label = label;
			this.kind = kind;
			this.also = also;
			this.name = name;
			this.value = value;
		}
	}

	private StatsBox()
	{
	}

	/** The nine cells in reading order (three to a row) for the boat's current numbers. */
	static List<Cell> cells(PanelModel.BoatView view)
	{
		final Stats now = view.totals;
		final List<Cell> out = new ArrayList<>();
		out.add(new Cell("HITPOINTS", Stats.Kind.HP, null, "Hitpoints", String.valueOf(now.get(Stats.Kind.HP))));
		out.add(new Cell("SPEED", Stats.Kind.BASE_SPEED, Stats.Kind.SPEED_CAP, "Base speed",
			StatDelta.speed(now.get(Stats.Kind.BASE_SPEED))));
		out.add(new Cell("SPEED CAP", Stats.Kind.SPEED_CAP, null, "Speed cap", StatDelta.speed(now.get(Stats.Kind.SPEED_CAP))));
		out.add(new Cell("ACCEL.", Stats.Kind.ACCELERATION, null, "Acceleration",
			StatDelta.acceleration(now.get(Stats.Kind.ACCELERATION))));
		out.add(new Cell("WIND BOOST", Stats.Kind.BOOST, null, "Wind boost", now.get(Stats.Kind.BOOST) + "t"));
		out.add(new Cell("ARMOUR", Stats.Kind.ARMOUR, null, "Armour", StatDelta.armour(now.get(Stats.Kind.ARMOUR))));
		out.add(new Cell("CARGO", Stats.Kind.CARGO, null, "Cargo", String.valueOf(now.get(Stats.Kind.CARGO))));
		out.add(new Cell("RAPIDS", Stats.Kind.RAPIDS, null, "Rapids", StatDelta.rapids(now.get(Stats.Kind.RAPIDS))));
		out.add(new Cell("STORMS", Stats.Kind.STORM, null, "Storms", StatDelta.storm(now.get(Stats.Kind.STORM))));
		return out;
	}

	/** The cell that shows {@code kind}, or null. */
	static Cell cell(PanelModel.BoatView view, Stats.Kind kind)
	{
		for (Cell c : cells(view))
		{
			if (c.kind == kind)
			{
				return c;
			}
		}
		return null;
	}

	/** The four waters, in the order the line shows them: the stat and the word. */
	static final Object[][] WATERS = {{Stats.Kind.FETID, "fetid"}, {Stats.Kind.CRYSTAL_FLECKED, "crystal"},
		{Stats.Kind.TANGLED_KELP, "kelp"}, {Stats.Kind.ICY_SEAS, "icy"}};

	/** What raises a cell's stat: the steps the build list's box shows when the cell is clicked. */
	static List<StatPaths.Step> steps(PanelModel model, PanelModel.BoatView view, Cell c)
	{
		return StatPaths.steps(view, c.kind, c.also, model.levels);
	}

	/** Whether every cell's label (with room for its arrow) and value fit a third of {@code w} at their smallest sizes. */
	private static boolean threeFit(Ink ink, List<Cell> cells, int w)
	{
		final int cw = (w - 2) / 3;
		final Font label = Ink.ui(Ink.SMALL_FLOOR, false, 0f);
		final Font value = Ink.mono(Ink.SMALL_FLOOR, true);
		for (Cell c : cells)
		{
			if (ink.textWidth(label, c.label) > cw - 3 - ARROW || ink.textWidth(value, c.value) > cw - 4)
			{
				return false;
			}
		}
		return true;
	}

	/** The room an arrow takes after a label. */
	private static final int ARROW = 8;

	/** Where the waters' words sit: x of each item's start, and the line it is on; the number of lines is the last + 1. */
	private static int[][] watersFlow(Ink ink, PanelModel.BoatView view, Font f, int w, int gap, int markGap)
	{
		final int[][] at = new int[WATERS.length + 1][2];
		int x = 2 + ink.textWidth(f, "WATERS") + gap - 1;
		int line = 0;
		at[0] = new int[]{2, 0};
		for (int i = 0; i < WATERS.length; i++)
		{
			final String mark = view.totals.has((Stats.Kind) WATERS[i][0]) ? "✓" : "✗";
			final int need = ink.textWidth(f, mark) + markGap + ink.textWidth(f, (String) WATERS[i][1]);
			if (x + need > w - 3 && x > 2)
			{
				x = 2;
				line++;
			}
			at[i + 1] = new int[]{x, line};
			x += need + gap;
		}
		return at;
	}

	/**
	 * Paints the box at (0, top), {@code w} wide; returns the y under it. The cells take three columns, or two when
	 * three would cut a word (from about 175 % text), and the waters take a second line when the four do not fit one.
	 */
	static int paint(Ink ink, PanelModel model, PanelModel.BoatView view, int top, int w)
	{
		final List<Cell> cells = cells(view);
		final int cols = threeFit(ink, cells, w) ? 3 : 2;
		final int rows = (cells.size() + cols - 1) / cols;
		final Font small = Ink.ui(LABEL, false, 0f);
		// The waters: all four on one line with the gaps closing up a little, else as many lines as they take.
		int fixed = ink.textWidth(small, "WATERS");
		for (Object[] water : WATERS)
		{
			fixed += ink.textWidth(small, "✓") + ink.textWidth(small, (String) water[1]);
		}
		final int room = w - 6 - fixed;
		final boolean oneLine = room / 9 >= 1;
		final int gap = oneLine ? Math.max(1, Math.min(7, room / 9)) : 4;
		final int markGap = gap >= 7 ? 2 : 1;
		final int[][] flow = watersFlow(ink, view, small, w, gap, markGap);
		final int lines = flow[WATERS.length][1] + 1;
		final int height = 2 + rows * ROW + 4 + 9 * lines;
		ink.fill(FILL, 0, top, w, height);
		ink.box(Ink.RULE, Ink.THIN, 0, top, w - 1, height - 1);
		final int cw = (w - 2) / cols;
		final Font label = Ink.ui(LABEL, false, 0f);
		final Font value = Ink.mono(VALUE, true);
		for (int i = 0; i < cells.size(); i++)
		{
			final Cell c = cells.get(i);
			final int cx = 2 + (i % cols) * cw;
			final int ry = top + 2 + (i / cols) * ROW;
			final boolean rises = StatPaths.readyNow(steps(model, view, c));
			final Rectangle cell = new Rectangle(cx - 2, ry, cw, ROW);
			if (c.kind == ink.pinnedStat)
			{
				ink.box(Ink.AMBER, Ink.THIN, cell.x, cell.y, cell.width - 1, cell.height - 1);
			}
			else
			{
				ink.rowHighlight(cell);
			}
			final int arrow = rises ? ARROW : 0;
			final Font named = ink.shrinkTo(c.label, label, cw - 3 - arrow, Ink.SMALL_FLOOR);
			final int lx = ink.text(c.label, named, Ink.LABEL, cx, ry + 7);
			if (rises && ink.paint)
			{
				ink.g.setColor(Ink.GREEN);
				final Path2D tri = new Path2D.Float();
				tri.moveTo(lx + 2f, ry + 7f);
				tri.lineTo(lx + 6.5f, ry + 7f);
				tri.lineTo(lx + 4.25f, ry + 2.6f);
				tri.closePath();
				ink.g.fill(tri);
			}
			final Font fitted = ink.shrinkTo(c.value, value, cw - 4, Ink.SMALL_FLOOR);
			ink.text(c.value, fitted, Ink.WHITE, cx, ry + 17);
			final Stats.Kind kind = c.kind;
			ink.region(cell, () -> ink.pickStat.accept(kind), Collections.emptyList());
		}
		// The waters.
		final int ly = top + 2 + rows * ROW;
		ink.line(RULE, Ink.THIN, 2, ly + 1, w - 3, ly + 1);
		ink.text("WATERS", small, Ink.LABEL, 2, ly + 9);
		for (int i = 0; i < WATERS.length; i++)
		{
			final boolean has = view.totals.has((Stats.Kind) WATERS[i][0]);
			final int[] at = flow[i + 1];
			final int y = ly + 9 + 9 * at[1];
			int x = at[0];
			x = ink.text(has ? "✓" : "✗", small, has ? Ink.GREEN : Ink.RED, x, y) + markGap;
			ink.text((String) WATERS[i][1], small, Ink.MUTED, x, y);
		}
		return top + height;
	}
}
