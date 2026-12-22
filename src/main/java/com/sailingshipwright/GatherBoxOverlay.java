package com.sailingshipwright;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * The Missing box of the lit box button, in the look of 2h Inventory Setups Quick Check: what the part still needs in
 * the inventory, each with its picture and how many, and where it is (the bank, a note, nowhere). It shows for as
 * long as the button is lit and shrinks as things are taken out; a facility's saw and hammer are listed while there
 * is none. Nothing missing reads "All good".
 *
 * <p>It stays in one place, bank open or closed: left of the inventory, its bottom level with the inventory's (as
 * the inventory sits with the bank closed), until
 * the player drags it somewhere else the way every RuneLite overlay is moved (hold the drag key, Alt by default);
 * RuneLite remembers that place, and a right-click with the drag key held puts it back.
 */
final class GatherBoxOverlay extends Overlay
{
	private static final Color GROUND = new Color(70, 61, 50);
	private static final Color[] EDGES = {new Color(39, 39, 36), new Color(59, 52, 41), new Color(99, 87, 70)};
	private static final Color TITLE = new Color(255, 152, 31);
	private static final Color BODY = new Color(240, 239, 238);
	private static final Color HINT = new Color(163, 163, 163);
	private static final Color GREEN = new Color(110, 220, 110);
	private static final Color RED = new Color(240, 110, 95);
	private static final Color AMBER = new Color(255, 201, 74);

	/** The box is this wide, and wider, up to {@link #WIDEST}, when a line's words need it. */
	static final int WIDTH = 160;
	static final int WIDEST = 210;
	private static final int PAD = 6;
	/** A line with a picture: the game's own item picture, 36 x 32, never scaled (shrunk, it lost whole rows of pixels). */
	private static final int ROW = 34;
	/** A line of words alone. */
	private static final int WORDS_ROW = 16;
	/** How far in a line's words start: past its picture. */
	private static final int TEXT_X = PAD + 42;

	private final Client client;
	private final Supplier<GatherState> state;
	private final BooleanSupplier bankOpen;
	private final IntFunction<? extends Image> pictures;
	/** The default place's right edge and bottom, taken from the inventory with the bank closed; null before that. */
	private Point anchor;

	GatherBoxOverlay(Client client, Supplier<GatherState> state, BooleanSupplier bankOpen,
		IntFunction<? extends Image> pictures)
	{
		this.client = client;
		this.state = state;
		this.bankOpen = bankOpen;
		this.pictures = pictures;
		// It places itself, and the player can drag it (as RuneLite's own screen markers do: a dynamic overlay made
		// movable). A dynamic overlay never snaps into a corner's stack.
		setPosition(OverlayPosition.DYNAMIC);
		setMovable(true);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	/** One line of the box: a picture (or none), the words, a small note and its colour. */
	static final class Line
	{
		final int itemId;
		final String text;
		final String note;
		final Color noteColour;

		Line(int itemId, String text, String note, Color noteColour)
		{
			this.itemId = itemId;
			this.text = text;
			this.note = note;
			this.noteColour = noteColour;
		}
	}

	/** The box's lines for a state: one per material still missing, then the tools and the slots. */
	static List<Line> lines(GatherState s)
	{
		final List<Line> out = new ArrayList<>();
		for (Gather.Row r : s.gather.rows)
		{
			if (r.ok())
			{
				continue;
			}
			out.add(new Line(r.itemId, "x" + Materials.amount(r.missing()), where(r), r.lacking() > 0 ? RED
				: r.unnote() > 0 ? AMBER : HINT));
		}
		for (Gather.Tool t : s.gather.missingTools())
		{
			out.add(new Line(t.itemId, t.name(), t.words(), t.banked ? HINT : AMBER));
		}
		if (s.gather.slotsShort() > 0)
		{
			out.add(new Line(-1, "Free up " + s.gather.slotsShort() + (s.gather.slotsShort() == 1 ? " slot" : " slots"), "", RED));
		}
		return out;
	}

	/**
	 * Where a row's missing ones are, every one of them accounted for: notes in the inventory to un-note (which a
	 * bank does), the bank, and what is nowhere.
	 */
	static String where(Gather.Row r)
	{
		final int unnote = r.unnote();
		final int take = r.take();
		final int lacking = r.lacking();
		if (unnote > 0)
		{
			if (take == 0 && lacking == 0)
			{
				return "un-note " + Materials.amount(unnote) + " at a bank";
			}
			return "un-note " + Materials.amount(unnote) + (take > 0 ? ", take " + Materials.amount(take) : "")
				+ (lacking > 0 ? ", " + Materials.amount(lacking) + " short" : "");
		}
		if (lacking > 0)
		{
			return take > 0 ? "bank has " + Materials.amount(take) + ", " + Materials.amount(lacking) + " short" : "not in bank";
		}
		return "in bank";
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		// The default place is kept up to date on every frame, lit or not, so it is known before the first check.
		final int canvasW = client.getCanvasWidth();
		final int canvasH = client.getCanvasHeight();
		final Widget inventory = client.getWidget(InterfaceID.Inventory.ITEMS);
		anchor = anchor(inventory == null || inventory.isHidden() ? null : onCanvas(inventory.getBounds(), canvasW, canvasH),
			bankOpen.getAsBoolean(), anchor);
		final GatherState s = state.get();
		if (s == null)
		{
			return null;
		}
		final List<Line> lines = lines(s);
		final int width = width(graphics, lines);
		final int height = height(lines);
		if (getPreferredLocation() == null)
		{
			// Not dragged: the default place. RuneLite has moved the drawing to where the box was last frame; move it
			// on to where the box belongs now, and say so, so that a hover or a drag finds the box where it is drawn.
			final Point corner = anchor != null ? anchor : new Point(Math.max(0, canvasW - 260), Math.max(0, canvasH - 60));
			final Point home = new Point(Math.max(0, corner.x - width), Math.max(0, corner.y - height));
			final Rectangle bounds = getBounds();
			graphics.translate(home.x - bounds.x, home.y - bounds.y);
			bounds.setLocation(home);
		}
		paint(graphics, s, lines, 0, 0, width, height);
		return new Dimension(width, height);
	}

	/** How wide the box is for these lines: {@link #WIDTH}, or as wide as its longest words need, up to {@link #WIDEST}. */
	static int width(Graphics2D graphics, List<Line> lines)
	{
		int widest = 0;
		for (Line line : lines)
		{
			widest = Math.max(widest, graphics.getFontMetrics(FontManager.getRunescapeSmallFont()).stringWidth(line.note));
			widest = Math.max(widest, graphics.getFontMetrics(FontManager.getRunescapeFont()).stringWidth(line.text));
		}
		return Math.max(WIDTH, Math.min(WIDEST, TEXT_X + widest + PAD + 2));
	}

	/**
	 * The default place's right edge and bottom: just left of the inventory and level with its bottom, as the
	 * inventory sits with the bank closed. While the bank is open the place it had is kept, whatever the game says of
	 * the inventory then (it reports it a little further right, and the box used to follow); so is it while the
	 * inventory is hidden behind another side tab. A reading with the bank open is taken only when there is none yet.
	 * Null until the inventory has been seen: the box then sits near the bottom-right corner, where the inventory
	 * usually is.
	 *
	 * @param inventory the inventory's place while it shows, else null
	 * @param last      the place this returned last time, or null
	 */
	static Point anchor(Rectangle inventory, boolean bankOpen, Point last)
	{
		if (inventory != null && (!bankOpen || last == null))
		{
			return new Point(Math.max(0, inventory.x - 10), inventory.y + inventory.height);
		}
		return last;
	}

	static int height(List<Line> lines)
	{
		return PAD + 16 + 13 + (lines.isEmpty() ? 4 : lines.stream().mapToInt(GatherBoxOverlay::row).sum() + 2) + PAD;
	}

	private static int row(Line line)
	{
		return line.itemId >= 0 ? ROW : WORDS_ROW;
	}

	/** Paints the box at (x, y). Package-visible so its look can be rendered off-client. */
	void paint(Graphics2D graphics, GatherState s, List<Line> lines, int x, int y, int width, int height)
	{
		graphics.setColor(GROUND);
		graphics.fillRect(x, y, width, height);
		for (int i = 0; i < EDGES.length; i++)
		{
			graphics.setColor(EDGES[i]);
			graphics.drawRect(x + i, y + i, width - 1 - 2 * i, height - 1 - 2 * i);
		}
		final Font bold = FontManager.getRunescapeBoldFont();
		final Font plain = FontManager.getRunescapeFont();
		final Font small = FontManager.getRunescapeSmallFont();
		int yy = y + PAD + 12;
		if (lines.isEmpty())
		{
			centred(graphics, "All good", bold, GREEN, x, width, yy);
			centred(graphics, fit(graphics, "build " + s.partName, small, width - 2 * PAD), small, BODY, x, width, yy + 14);
		}
		else
		{
			centred(graphics, "Missing", bold, TITLE, x, width, yy);
			centred(graphics, fit(graphics, s.partName, small, width - 2 * PAD), small, HINT, x, width, yy + 13);
		}
		yy += 13 + 6;
		for (Line line : lines)
		{
			int tx = x + PAD + 2;
			int base = yy + 12;
			if (line.itemId >= 0)
			{
				final Image picture = pictures.apply(line.itemId);
				if (picture != null)
				{
					graphics.drawImage(picture, x + PAD, yy, null);
				}
				tx = x + TEXT_X;
				base = yy + 15;
			}
			shadow(graphics, line.text, plain, line.itemId >= 0 ? BODY : line.noteColour, tx, base);
			if (!line.note.isEmpty())
			{
				shadow(graphics, fit(graphics, line.note, small, width - TEXT_X - PAD), small, line.noteColour, tx, base + 11);
			}
			yy += row(line);
		}
	}

	/** {@code r} when it is a real place wholly on the canvas, else null. */
	static Rectangle onCanvas(Rectangle r, int canvasW, int canvasH)
	{
		return r != null && r.x >= 0 && r.y >= 0 && r.width > 0 && r.height > 0 && r.x + r.width <= canvasW
			&& r.y + r.height <= canvasH ? r : null;
	}

	/** {@code s}, cut short with an ellipsis when it is wider than {@code max}. */
	private static String fit(Graphics2D graphics, String s, Font font, int max)
	{
		String t = s;
		while (t.length() > 4 && graphics.getFontMetrics(font).stringWidth(t) > max)
		{
			t = t.substring(0, t.length() - 2) + "…";
		}
		return t;
	}

	private static void centred(Graphics2D graphics, String s, Font font, Color colour, int x, int width, int baseline)
	{
		shadow(graphics, s, font, colour, x + (width - graphics.getFontMetrics(font).stringWidth(s)) / 2, baseline);
	}

	private static void shadow(Graphics2D graphics, String s, Font font, Color colour, int x, int y)
	{
		graphics.setFont(font);
		graphics.setColor(Color.BLACK);
		graphics.drawString(s, x + 1, y + 1);
		graphics.setColor(colour);
		graphics.drawString(s, x, y);
	}
}
