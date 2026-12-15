package com.sailingshipwright;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The boat's numbers as a two-column ledger (design C, 2026-12-15; first a box of cells, 2026-12-05, then tiles), and the
 * four waters on a line under them. The values are the boat as it is (the game's own numbers while aboard). A green arrow after a
 * label says something that can be built now raises that stat; a click on a cell fills the build list's box with what raises it. Sizes are the
 * picture's pixels at 150 % text divided by 1.5.
 */
final class StatsBox
{
	/** The box's ground: the navy at half strength, so the panel's grid shows faintly through (the user's pick 2, 2026-12-15). */
	private static final Color FILL = new Color(11, 38, 72, 128);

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

	/** What resting on the waters line says: what each water needs (docs/research: the hazards table). */
	static final HoverCard.Content WATERS_TIP = HoverCard.Content.tip("Waters", "A tick means the boat can sail there. Fetid"
		+ " waters need an inoculation station, crystal-flecked an adamant keel or better, tangled kelp an adamant helm or"
		+ " better, and icy seas an eternal brazier.");

	/** The line at the foot of every stat's tip. */
	static final String TIP_CLICK = "Click to see what raises it.";

	/**
	 * What the mouse resting on a stat says (the user, 2026-12-15: "a hover text for each stat"): its name and value, one
	 * sentence on what it does, and what a click shows. The sentences say only what the wiki research holds
	 * (docs/research/): the helm sets the rapids, the mast and sails the storms and the wind boost's length, the keel the
	 * armour.
	 */
	static HoverCard.Content tip(Cell c, boolean raft)
	{
		final String sentence;
		switch (c.kind)
		{
			case HP:
				sentence = "How much damage the boat can take. The hull and keel set it.";
				break;
			case BASE_SPEED:
				sentence = "The fastest the boat goes without any boosts. The hull sets it.";
				break;
			case SPEED_CAP:
				sentence = "The top speed that bursts of speed (rapids, crystal motes and the like, 0.5 each) can reach. The hull"
					+ " sets it. A wind boost can add 0.5 more.";
				break;
			case ACCELERATION:
				sentence = "The speed gained each tick while speeding up, up to the base speed.";
				break;
			case BOOST:
				sentence = "How long a wind boost lasts, in game ticks. The mast and sails set it.";
				break;
			case ARMOUR:
				sentence = c.value.equals("None") ? raft ? "A raft cannot have a keel, so every hit on it lands in full."
					: "Nothing is taken off a hit on the boat. A keel adds armour."
					: "Every hit on the boat does " + c.value + " less damage. Hits of " + c.value + " or less do nothing.";
				break;
			case CARGO:
				sentence = "How many slots the cargo hold has.";
				break;
			case RAPIDS:
				sentence = "The strongest rapids the boat sails through unharmed. The helm sets it.";
				break;
			case STORM:
				sentence = "How well the boat stands up to stormy seas. The mast and sails set it.";
				break;
			default:
				sentence = "";
				break;
		}
		return new HoverCard.Content(c.name + " " + c.value, null, "", Collections.emptyList(), sentence, TIP_CLICK);
	}

	/** What raises a cell's stat: the steps the build list's box shows when the cell is clicked. */
	static List<StatPaths.Step> steps(PanelModel model, PanelModel.BoatView view, Cell c)
	{
		return StatPaths.steps(view, c.kind, c.also, model.levels);
	}

	/**
	 * Design C (the user's pick of `docs/pictures/upcoming/stats-box-options.png`, 2026-12-15, after trying D's tiles): a
	 * two-column ledger in one bordered box - each stat on a line of its own half, its label at the left and its value at
	 * the right, a rule between the halves and a fainter one between the lines; storms takes the whole last line, and the
	 * waters sit on a centred line at the foot under a rule. A stat that something buildable now raises has the green arrow
	 * after its label; the stat whose answer shows is outlined amber. When two halves cannot hold a line's words (about
	 * 200 % text) the ledger is one column.
	 */
	static final int ROW = 14;
	/** The room between the box's border and the lines, in layout units. */
	static final int PAD = 2;
	private static final Color LINE_RULE = new Color(30, 74, 120);
	private static final float VALUE = 13f / 1.75f;
	/** The room an arrow takes after a label. */
	private static final float ARROW = 5.5f;
	/** Each side of a line keeps this clear of the line's edge, and a label this clear of its value. */
	private static final float INSIDE = 2f;
	private static final float BETWEEN = 2.5f;
	private static final float BASE = 9.8f;
	private static final float WATERS_GAP = 3f;
	private static final float WATERS_LINE = 9f;

	/** The width of one column with {@code cols} to the box, inside its border. */
	private static float columnWidth(int w, int cols)
	{
		return (w - 1f - 2f * PAD) / cols;
	}

	/**
	 * Two columns when every line's label, arrow and value fit half the box at their smallest sizes, else one. The arrow is
	 * counted on every line, so the count does not change as parts are built.
	 */
	static int columns(Ink ink, List<Cell> cells, int w)
	{
		final float room = columnWidth(w, 2) - 2 * INSIDE;
		final Font label = Ink.ui(Ink.SMALL_FLOOR, false, 0f);
		final Font value = Ink.mono(Ink.SMALL_FLOOR, true);
		for (Cell c : cells)
		{
			if (Ink.width(ink.g, label, c.label) + ARROW + BETWEEN + Ink.width(ink.g, value, c.value) > room)
			{
				return 1;
			}
		}
		return 2;
	}

	/** The waters' words broken into lines that fit: each line a list of item indexes, -1 for the "WATERS" label. */
	private static List<List<Integer>> watersLines(Ink ink, PanelModel.BoatView view, Font f, int w)
	{
		final List<List<Integer>> lines = new ArrayList<>();
		List<Integer> line = new ArrayList<>();
		line.add(-1);
		float x = Ink.width(ink.g, f, "WATERS");
		for (int i = 0; i < WATERS.length; i++)
		{
			final float need = WATERS_GAP + itemWidth(ink, view, f, i);
			if (x + need > w - 1f - 2f * PAD - 2f && line.size() > 0)
			{
				lines.add(line);
				line = new ArrayList<>();
				x = -WATERS_GAP;
			}
			line.add(i);
			x += need;
		}
		lines.add(line);
		return lines;
	}

	private static String mark(PanelModel.BoatView view, int i)
	{
		return view.totals.has((Stats.Kind) WATERS[i][0]) ? "✓" : "✗";
	}

	private static float itemWidth(Ink ink, PanelModel.BoatView view, Font f, int i)
	{
		return Ink.width(ink.g, f, mark(view, i)) + 1f + Ink.width(ink.g, f, (String) WATERS[i][1]);
	}

	private static float lineWidth(Ink ink, PanelModel.BoatView view, Font f, List<Integer> line)
	{
		float x = 0;
		for (int k = 0; k < line.size(); k++)
		{
			x += (k > 0 ? WATERS_GAP : 0f) + (line.get(k) < 0 ? Ink.width(ink.g, f, "WATERS") : itemWidth(ink, view, f, line.get(k)));
		}
		return x;
	}

	private static void hairline(Ink ink, Color c, float x1, float y1, float x2, float y2)
	{
		if (ink.paint)
		{
			ink.g.setColor(c);
			ink.g.setStroke(new BasicStroke(1f / ink.zoom));
			ink.g.draw(new Line2D.Float(x1, y1, x2, y2));
			ink.g.setStroke(Ink.THIN);
		}
	}

	/** Paints the ledger and the waters at (0, top), {@code w} wide; returns the y under them. */
	static int paint(Ink ink, PanelModel model, PanelModel.BoatView view, int top, int w)
	{
		final List<Cell> cells = cells(view);
		final int cols = columns(ink, cells, w);
		final int rows = (cells.size() + cols - 1) / cols;
		final float cw = columnWidth(w, cols);
		final Font labelFont = Ink.ui(Ink.SMALL, false, 0f);
		final Font valueFont = Ink.mono(VALUE, true);
		final Font small = Ink.ui(Ink.SMALL, false, 0f);
		final List<List<Integer>> lines = watersLines(ink, view, small, w);
		final int ruleY = top + PAD + rows * ROW + 1;
		final int height = ruleY - top + Math.round(3f + WATERS_LINE * lines.size());
		ink.fill(FILL, 0, top, w - 1, height);
		ink.box(Ink.RULE, Ink.THIN, 0, top, w - 1, height - 1);
		// The faint rules between the lines, and the rule between the halves (down the lines that have two).
		for (int r = 1; r < rows; r++)
		{
			hairline(ink, LINE_RULE, PAD + 2f, top + PAD + r * ROW, w - 1f - PAD - 2f, top + PAD + r * ROW);
		}
		if (cols == 2)
		{
			final int full = cells.size() / 2;
			hairline(ink, Ink.RULE, PAD + cw, top + PAD + 2f, PAD + cw, top + PAD + full * ROW - 2f);
		}
		for (int i = 0; i < cells.size(); i++)
		{
			final Cell c = cells.get(i);
			final boolean last = i == cells.size() - 1 && cells.size() % cols != 0;
			final float x0 = PAD + (last ? 0f : (i % cols) * cw);
			final float width = last ? w - 1f - 2f * PAD : cw;
			final int y0 = top + PAD + (i / cols) * ROW;
			final boolean rises = StatPaths.readyNow(steps(model, view, c));
			final Rectangle cell = new Rectangle(Math.round(x0), y0, Math.round(width), ROW);
			if (ink.paint && ink.hover != null && ink.hover.equals(cell))
			{
				ink.fill(Ink.HOVER, cell.x, cell.y, cell.width, cell.height);
			}
			if (c.kind == ink.pinnedStat && ink.paint)
			{
				ink.g.setColor(Ink.AMBER);
				ink.g.setStroke(new BasicStroke(1f / ink.zoom));
				ink.g.draw(new Rectangle2D.Float(x0 + 0.5f, y0 + 0.5f, width - 1f, ROW - 1f));
				ink.g.setStroke(Ink.THIN);
			}
			// The label and the value share the line: the label steps down first, then the value.
			final float room = width - 2 * INSIDE - (rises ? ARROW : 0f) - BETWEEN;
			Font value = valueFont;
			final Font label = ink.shrinkTo(c.label, labelFont, Math.round(room - Ink.width(ink.g, value, c.value)), Ink.SMALL_FLOOR);
			final float lw = Ink.width(ink.g, label, c.label);
			if (lw + Ink.width(ink.g, value, c.value) > room)
			{
				value = ink.shrinkTo(c.value, valueFont, Math.round(room - lw), Ink.SMALL_FLOOR);
			}
			final float lx = ink.textAt(c.label, label, Ink.LABEL, x0 + INSIDE, y0 + BASE);
			if (rises && ink.paint)
			{
				ink.g.setColor(Ink.GREEN);
				final Path2D tri = new Path2D.Float();
				tri.moveTo(lx + 1.5f, y0 + BASE);
				tri.lineTo(lx + 5.5f, y0 + BASE);
				tri.lineTo(lx + 3.5f, y0 + BASE - 4f);
				tri.closePath();
				ink.g.fill(tri);
			}
			ink.textAt(c.value, value, Ink.WHITE, x0 + width - INSIDE - Ink.width(ink.g, value, c.value), y0 + BASE + 0.4f);
			final Stats.Kind kind = c.kind;
			ink.button(cell, () -> ink.pickStat.accept(kind), Collections.emptyList(), tip(c, view.boat.type == Boat.RAFT));
		}
		// The waters, under a rule, each line centred; resting on them says what each needs.
		ink.button(new Rectangle(PAD, ruleY, w - 1 - 2 * PAD, top + height - 1 - ruleY), null, Collections.emptyList(), WATERS_TIP);
		hairline(ink, Ink.RULE, PAD, ruleY, w - 1f - PAD, ruleY);
		for (int n = 0; n < lines.size(); n++)
		{
			final List<Integer> line = lines.get(n);
			final float base = ruleY + 8.5f + WATERS_LINE * n;
			float x = (w - 1f) / 2f - lineWidth(ink, view, small, line) / 2f;
			for (int k = 0; k < line.size(); k++)
			{
				x += k > 0 ? WATERS_GAP : 0f;
				final int i = line.get(k);
				if (i < 0)
				{
					x = ink.textAt("WATERS", small, Ink.LABEL, x, base);
					continue;
				}
				final boolean has = view.totals.has((Stats.Kind) WATERS[i][0]);
				x = ink.textAt(mark(view, i), small, has ? Ink.GREEN : Ink.RED, x, base) + 1f;
				x = ink.textAt((String) WATERS[i][1], small, has ? Ink.WHITE : Ink.MUTED, x, base);
			}
		}
		return top + height;
	}
}
