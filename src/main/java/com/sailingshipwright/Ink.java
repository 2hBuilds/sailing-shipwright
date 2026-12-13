package com.sailingshipwright;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GraphicsEnvironment;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.font.TextAttribute;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.client.ui.FontManager;

/**
 * The blueprint look of the design pictures: their colours and type (docs/design/html, CSS read 2026-12-03), and one
 * painting pass of the panel. A pass draws (or, measuring, only lays out) and collects the regions the mouse can
 * hover, click and right-click.
 *
 * <p>Type: the pictures set words in Bahnschrift and figures in Consolas. Both come with Windows; where a machine
 * lacks one, RuneLite's own font stands in (its default face, or the plain monospaced face for figures).
 */
final class Ink
{
	// ---- colours, by their CSS names
	static final Color PANEL = new Color(0x12, 0x38, 0x65);
	static final Color GRID_MAJOR = new Color(150, 205, 255, 36);
	static final Color GRID_MINOR = new Color(150, 205, 255, 14);
	static final Color SHEET = new Color(0x16, 0x40, 0x6f);
	static final Color SHEET_DOT = new Color(143, 200, 239, 72);
	static final Color LINE = new Color(0xcf, 0xe9, 0xff);
	static final Color LINE_DIM = new Color(0x6f, 0xa6, 0xd6);
	static final Color WATER = new Color(0x4f, 0x86, 0xb8);
	static final Color TEXT = new Color(0xee, 0xf5, 0xfb);
	static final Color WHITE = Color.WHITE;
	static final Color LABEL = new Color(0x8f, 0xc8, 0xef);
	static final Color MUTED = new Color(0xa9, 0xc7, 0xe6);
	static final Color SOFT = new Color(0xcf, 0xe0, 0xee);
	static final Color ROW_TEXT = new Color(0xdf, 0xe8, 0xf0);
	static final Color AMBER = new Color(0xff, 0xc9, 0x4a);
	static final Color AMBER_INK = new Color(0x1a, 0x13, 0x00);
	static final Color PLAIN = new Color(0xff, 0xe7, 0xa8);
	static final Color SUMMARY = new Color(0xff, 0xd2, 0xa3);
	static final Color GREEN = new Color(0x66, 0xdc, 0x8f);
	/** Blue: what you have is the best you can build at your levels (and the tiers behind it). */
	static final Color BEST = new Color(0x7f, 0xc4, 0xff);
	/** Grey-blue: the top tier is built, nothing is left to build. */
	static final Color TOP = new Color(150, 165, 185);
	static final Color ORANGE = new Color(0xff, 0x9f, 0x43);
	static final Color RED = new Color(0xff, 0x8f, 0x80);
	static final Color RED_DEEP = new Color(0xff, 0x7b, 0x6b);
	static final Color NAVY_INK = new Color(0x10, 0x32, 0x5a);
	static final Color RULE = new Color(0x3d, 0x6d, 0x9f);
	static final Color RULE_DARK = new Color(0x2f, 0x5f, 0x92);
	static final Color HOVER = new Color(36, 92, 158, 158);
	static final Color BAR_GROUND = new Color(0x0c, 0x2a, 0x4c);
	static final Stroke THIN = new BasicStroke(1f);

	// ---- type
	/** The smallest type of the one-page panel: 9.6 px at 150 % text, in layout units; it never goes under 9 px. */
	static final float SMALL = 9.6f / 1.5f;
	/** The floor a small line may step down to: 9 px at 150 %. */
	static final float SMALL_FLOOR = 9f / 1.5f;
	private static final Set<String> FAMILIES = new HashSet<>(Arrays.asList(
		GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
	private static final boolean HAS_UI = FAMILIES.contains("Bahnschrift");
	private static final boolean HAS_MONO = FAMILIES.contains("Consolas");
	private static final Map<String, Font> FONTS = new HashMap<>();

	/** A words font: the pictures' Bahnschrift at {@code size} px, {@code tracking} px between letters. */
	static Font ui(float size, boolean bold, float tracking)
	{
		return font("u", size, bold, tracking);
	}

	/** A figures font: the pictures' Consolas. */
	static Font mono(float size, boolean bold)
	{
		return font("m", size, bold, 0f);
	}

	private static synchronized Font font(String kind, float size, boolean bold, float tracking)
	{
		final String key = kind + size + bold + tracking;
		return FONTS.computeIfAbsent(key, k ->
		{
			final Font base;
			if (kind.equals("u"))
			{
				base = HAS_UI ? new Font("Bahnschrift", bold ? Font.BOLD : Font.PLAIN, 10)
					: bold ? FontManager.getDefaultBoldFont() : FontManager.getDefaultFont();
			}
			else
			{
				base = HAS_MONO ? new Font("Consolas", bold ? Font.BOLD : Font.PLAIN, 10)
					: new Font(Font.MONOSPACED, bold ? Font.BOLD : Font.PLAIN, 10);
			}
			Font f = base.deriveFont(size);
			if (tracking != 0f)
			{
				final Map<TextAttribute, Object> attributes = new HashMap<>();
				attributes.put(TextAttribute.TRACKING, tracking / size);
				f = f.deriveFont(attributes);
			}
			return f;
		});
	}

	/**
	 * Something under the mouse: a highlight, a click, and the names a right-click can open in the wiki. A row has no
	 * floating card (it covered what the player was reading, the user, 2026-12-03); a material cell in an opened row
	 * shows its card, and a button with no words says what it does once the mouse has rested on it.
	 */
	static final class Region
	{
		final Rectangle bounds;
		final Runnable click;
		/** The wiki pages a right-click offers, first is "Open in wiki"; empty for none. */
		final List<String> wiki;
		/** The hover card, only on an item's picture; null elsewhere. */
		final HoverCard.Content card;
		/** What the region says once the mouse has rested on it a moment (a button with no words); else null. */
		final HoverCard.Content tip;

		Region(Rectangle bounds, Runnable click, List<String> wiki, HoverCard.Content card, HoverCard.Content tip)
		{
			this.bounds = bounds;
			this.click = click;
			this.wiki = wiki;
			this.card = card;
			this.tip = tip;
		}
	}

	/**
	 * The lit box button's key, or null; and how a click on a box button reaches the plugin (the key to light, or to
	 * put out when it is the lit one; null puts out whatever is lit).
	 */
	String gatherKey;
	java.util.function.Consumer<String> gatherClick = k ->
	{
	};

	/** How a click on a stat reaches the view (its list is pinned or closed). */
	java.util.function.Consumer<Stats.Kind> pickStat = k ->
	{
	};
	/** How a click on a row of a stat's list reaches the view: the part's tag and the tier's row to open. */
	java.util.function.BiConsumer<String, Integer> openTier = (tag, row) ->
	{
	};

	/** How a click on a row of the build list (its id), or on a tier dot of an opened row, reaches the view. */
	java.util.function.Consumer<String> openRow = id ->
	{
	};
	/** The id of the opened row of the build list, or null. */
	String openId;
	/** Whether the built rows of the road are laid out, and how a click on the "N built" line opens or folds them. */
	boolean builtOpen;
	Runnable toggleBuilt = () ->
	{
	};
	/** Whether the list shows everything that fits the boat (its "All" switch), and how a click on the switch reaches the view. */
	boolean listAll;
	java.util.function.Consumer<Boolean> setListAll = all ->
	{
	};
	/** What the last pass of the build list laid out (where the rows sit on the page); read by the view. */
	BuildList.Layout layout;

	/** How a click on a boat's tab reaches the view (the boat's index), and the eye's click (hide or show the drawings). */
	java.util.function.IntConsumer selectBoat = i ->
	{
	};
	Runnable toggleDrawings = () ->
	{
	};
	/** Whether the drawings are hidden (the eye is slashed), the stat pinned open (amber outline), and the open tab. */
	boolean drawingsHidden;
	Stats.Kind pinnedStat;
	Rectangle selectedTab;
	/**
	 * The text size as a zoom (1.5 = 150 %): everything is laid out at 1/zoom of the panel's width, and a pixel icon
	 * needs to know how big a screen pixel is in layout units.
	 */
	float zoom = ShipwrightView.DEFAULT_ZOOM;
	/** The view's top inside the panel, in real pixels: the build list lays its rows on the panel's grid from it. */
	float gridTop;
	/**
	 * The view's exact width in layout units ({@link #width} is it rounded): an opened row's frame keeps the same gap
	 * on its right as on its left from it. 0 when not known (a bare ink in a test), and {@link #width} stands in.
	 */
	float exactWidth;
	/** The panel's big grid square, in real pixels: the panel draws a heavier line every this many pixels. */
	static final int GRID_SQUARE = 40;

	/**
	 * How much of the road's left gutter (the line, the level, the picture) a row keeps: all of it up to 150 % text, and
	 * past that the same pixels, so the words beside it get the room the bigger type needs.
	 */
	float gutter()
	{
		return Math.min(1f, 1.5f / zoom);
	}
	/** The strings {@link #fit} had to cut with an ellipsis in this pass: at 100 % and up there should be none. */
	final List<String> cut = new ArrayList<>();
	java.util.function.Consumer<String> browse = u ->
	{
	};
	/**
	 * What the build list's box answers: the index of the free spot that was tapped (-1: none), and, for a stat clicked,
	 * {@link #pinnedStat}. {@link #back} puts the road back; {@link #outlineId} is the built row to outline.
	 */
	int answerSpot = -1;
	Runnable back = () ->
	{
	};
	String outlineId;

	final Graphics2D g;
	final int width;
	/** false: measure only, draw nothing. */
	final boolean paint;
	final List<Region> regions = new ArrayList<>();
	/** The hovered region's bounds from the last pass, highlighted when drawn again. */
	final Rectangle hover;
	/** Heights of framed blocks, measured by the measuring pass, so the drawing pass can lay their ground first. */
	final Map<String, Integer> heights;

	Ink(Graphics2D g, int width, boolean paint, Rectangle hover)
	{
		this(g, width, paint, hover, new HashMap<>());
	}

	Ink(Graphics2D g, int width, boolean paint, Rectangle hover, Map<String, Integer> heights)
	{
		this.g = g;
		this.width = width;
		this.paint = paint;
		this.hover = hover;
		this.heights = heights;
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
	}

	FontMetrics metrics(Font f)
	{
		return g.getFontMetrics(f);
	}

	int textWidth(Font f, String s)
	{
		return (int) Math.ceil(width(g, f, s));
	}

	/** Draws {@code s} with its baseline at y; returns the x after it. */
	int text(String s, Font f, Color c, int x, int y)
	{
		if (paint && !s.isEmpty())
		{
			g.setColor(c);
			draw(g, f, s, x, y);
			said(s, f, c, x, y);
		}
		return x + textWidth(f, s);
	}

	/**
	 * Every string a drawing pass wrote, in order, when this list is set (the painters' tests read what a pass said);
	 * the view never sets it.
	 */
	List<String> spoken;
	/** The font of each string in {@link #spoken}, in the same order, when this list is set (the tests read the type sizes). */
	List<Font> fonts;

	/** Where each string in {@link #spoken} starts, when this list is set (the tests check that labels keep clear of each other). */
	List<Float> starts;

	/** The baseline of each string in {@link #spoken}, when this list is set (two words on different rows may share an x). */
	List<Float> baselines;

	/**
	 * The callouts of the drawing, in the sheet's units, when this list is set (the drawing's tests check that none meets
	 * another); the view never sets it.
	 */
	List<java.awt.geom.Rectangle2D> marked;

	/** The colour of each string in {@link #spoken}, in the same order, when this list is set. */
	List<Color> inks;

	private void said(String s, Font f, Color c, float x, float y)
	{
		if (spoken != null)
		{
			spoken.add(s);
			if (inks != null)
			{
				inks.add(c);
			}
			if (baselines != null)
			{
				baselines.add(y);
			}
			if (starts != null)
			{
				starts.add(x);
			}
			if (fonts != null)
			{
				fonts.add(f);
			}
		}
	}

	/** The font a symbol falls back to when the face lacks it (✓ ✗ ▸ ▾ ●): RuneLite's default face, same size. */
	private static Font fallback(Font f)
	{
		return FontManager.getDefaultFont().deriveFont(f.getStyle(), f.getSize2D());
	}

	/** The width of {@code s}, symbols the face lacks measured in the fallback face. */
	static float width(Graphics2D g, Font f, String s)
	{
		if (f.canDisplayUpTo(s) == -1)
		{
			return (float) f.getStringBounds(s, g.getFontRenderContext()).getWidth();
		}
		float w = 0;
		for (String part : split(f, s))
		{
			final Font use = f.canDisplayUpTo(part) == -1 ? f : fallback(f);
			w += (float) use.getStringBounds(part, g.getFontRenderContext()).getWidth();
		}
		return w;
	}

	/** Draws {@code s} at (x, y) in {@code f}, symbols the face lacks in the fallback face. */
	static void draw(Graphics2D g, Font f, String s, float x, float y)
	{
		if (f.canDisplayUpTo(s) == -1)
		{
			g.setFont(f);
			g.drawString(s, x, y);
			return;
		}
		float cx = x;
		for (String part : split(f, s))
		{
			final Font use = f.canDisplayUpTo(part) == -1 ? f : fallback(f);
			g.setFont(use);
			g.drawString(part, cx, y);
			cx += (float) use.getStringBounds(part, g.getFontRenderContext()).getWidth();
		}
	}

	/** {@code s} cut into runs the face can and cannot show. */
	private static List<String> split(Font f, String s)
	{
		final List<String> parts = new ArrayList<>();
		final StringBuilder run = new StringBuilder();
		Boolean shows = null;
		for (int i = 0; i < s.length(); i++)
		{
			final char ch = s.charAt(i);
			final boolean can = f.canDisplay(ch);
			if (shows != null && can != shows)
			{
				parts.add(run.toString());
				run.setLength(0);
			}
			run.append(ch);
			shows = can;
		}
		if (run.length() > 0)
		{
			parts.add(run.toString());
		}
		return parts;
	}

	/** Right-aligned text ending at {@code right}; returns its left x. */
	int textRight(String s, Font f, Color c, int right, int y)
	{
		final int x = right - textWidth(f, s);
		text(s, f, c, x, y);
		return x;
	}

	/** The largest size of {@code f}, down to 6.5, at which {@code s} fits {@code max} px. */
	Font shrink(String s, Font f, int max)
	{
		Font out = f;
		while (out.getSize2D() > 6.5f && textWidth(out, s) > max)
		{
			out = out.deriveFont(out.getSize2D() - 0.5f);
		}
		return out;
	}

	/** The font stepped down from {@code f} (by 0.2 at a time) until {@code s} fits {@code max}, but not below {@code floor}. */
	Font shrinkTo(String s, Font f, int max, float floor)
	{
		Font out = f;
		while (out.getSize2D() - 0.2f >= floor - 0.001f && textWidth(out, s) > max)
		{
			out = out.deriveFont(out.getSize2D() - 0.2f);
		}
		return out;
	}

	/** Text shrunk (then cut) to fit {@code max} px; returns the x after it. */
	int fitText(String s, Font f, Color c, int x, int y, int max)
	{
		final Font sized = shrink(s, f, max);
		return text(fit(s, sized, max), sized, c, x, y);
	}

	/** {@code s} cut with an ellipsis to fit {@code max} px. */
	String fit(String s, Font f, int max)
	{
		if (textWidth(f, s) <= max)
		{
			return s;
		}
		String t = s;
		while (t.length() > 1 && textWidth(f, t + "…") > max)
		{
			t = t.substring(0, t.length() - 1);
		}
		cut.add(s);
		return t + "…";
	}

	/** Word-wraps {@code s} into lines no wider than {@code max}; the first line may be {@code firstMax} wide. */
	List<String> wrap(String s, Font f, int firstMax, int max)
	{
		final List<String> lines = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : s.split(" "))
		{
			final String next = line.length() == 0 ? word : line + " " + word;
			final int limit = lines.isEmpty() ? firstMax : max;
			if (line.length() > 0 && textWidth(f, next) > limit)
			{
				lines.add(line.toString());
				line = new StringBuilder(word);
			}
			else
			{
				line = new StringBuilder(next);
			}
		}
		if (line.length() > 0)
		{
			lines.add(line.toString());
		}
		return lines;
	}

	List<String> wrap(String s, Font f, int max)
	{
		return wrap(s, f, max, max);
	}

	/** The baseline inside a line box of height {@code lh} whose top is {@code top}. */
	int baseline(Font f, int top, float lh)
	{
		final FontMetrics m = metrics(f);
		return Math.round(top + (lh + m.getAscent() - m.getDescent()) / 2f);
	}

	/**
	 * Draws wrapped text with line height {@code lh}, its first line's top at {@code top}; returns the y under the
	 * last line.
	 */
	int paragraph(String s, Font f, Color c, int x, int top, int max, float lh)
	{
		float y = top;
		for (String line : wrap(s, f, max))
		{
			text(line, f, c, x, baseline(f, Math.round(y), lh));
			y += lh;
		}
		return Math.round(y);
	}

	void fill(Color c, int x, int y, int w, int h)
	{
		if (paint)
		{
			g.setColor(c);
			g.fillRect(x, y, w, h);
		}
	}

	void box(Color c, Stroke s, int x, int y, int w, int h)
	{
		if (paint)
		{
			g.setColor(c);
			g.setStroke(s);
			g.drawRect(x, y, w, h);
			g.setStroke(THIN);
		}
	}

	void line(Color c, Stroke s, int x1, int y1, int x2, int y2)
	{
		if (paint)
		{
			g.setColor(c);
			g.setStroke(s);
			g.drawLine(x1, y1, x2, y2);
			g.setStroke(THIN);
		}
	}

	/** A filled chip of height {@code h} centred on the line of {@code baseline}; drawn at {@code x}; returns its width. */
	int chip(String s, Font f, Color ground, Color ink, int x, int baseline, int padX, int h)
	{
		final int w = textWidth(f, s) + 2 * padX;
		final FontMetrics m = metrics(f);
		final int mid = baseline - (m.getAscent() - m.getDescent()) / 2;
		fill(ground, x, mid - h / 2, w, h);
		text(s, f, ink, x + padX, baseline);
		return w;
	}

	/** The same chip, right-aligned at {@code right}. */
	int chipRight(String s, Font f, Color ground, Color ink, int right, int baseline, int padX, int h)
	{
		final int w = textWidth(f, s) + 2 * padX;
		return chip(s, f, ground, ink, right - w, baseline, padX, h);
	}

	static Color statusColour(Materials.Status s)
	{
		return s == Materials.Status.ALL ? GREEN : s == Materials.Status.SOME ? ORANGE : RED_DEEP;
	}

	/** Lays the ground of a framed block, using its height from the measuring pass. */
	void ground(String key, Color c, int x, int y, int w)
	{
		final Integer h = heights.get(key);
		if (h != null)
		{
			fill(c, x, y, w, h);
		}
	}

	/** Records a framed block's height (measuring pass). */
	void measured(String key, int h)
	{
		if (!paint)
		{
			heights.put(key, h);
		}
	}

	/** Paints the row highlight of the pictures (a blue wash and a 2 px left edge) when {@code r} is hovered. */
	void rowHighlight(Rectangle r)
	{
		if (paint && hover != null && hover.equals(r))
		{
			fill(HOVER, r.x, r.y, r.width, r.height);
			fill(LABEL, r.x, r.y, 2, r.height);
		}
	}

	/** Adds a region. */
	void region(Rectangle r, Runnable click, List<String> wiki)
	{
		regions.add(new Region(r, click, wiki, null, null));
	}

	/** Adds a clickable region that says {@code tip} once the mouse has rested on it. */
	void button(Rectangle r, Runnable click, HoverCard.Content tip)
	{
		button(r, click, java.util.Collections.emptyList(), tip);
	}

	/** The same, with the wiki pages a right-click offers. */
	void button(Rectangle r, Runnable click, List<String> wiki, HoverCard.Content tip)
	{
		regions.add(new Region(r, click, wiki, null, tip));
	}

	/** Adds a region that shows {@code card} while the mouse is on it. */
	void region(Rectangle r, List<String> wiki, HoverCard.Content card)
	{
		regions.add(new Region(r, null, wiki, card, null));
	}

	/** Text with its baseline at (x, y) in fractions of a layout unit; returns the x after it. */
	float textAt(String s, Font f, Color c, float x, float y)
	{
		if (paint && !s.isEmpty())
		{
			g.setColor(c);
			draw(g, f, s, x, y);
			said(s, f, c, x, y);
		}
		return x + width(g, f, s);
	}

	/** A thin horizontal line from x1 to x2 at y, in fractions of a layout unit. */
	void fillLine(Color c, float x1, float y, float x2)
	{
		if (paint)
		{
			g.setColor(c);
			g.setStroke(new BasicStroke(0.67f));
			g.draw(new java.awt.geom.Line2D.Float(x1, y, x2, y));
			g.setStroke(THIN);
		}
	}

	/** A measuring copy of this ink: the same state and callbacks, nothing drawn, its own regions. */
	Ink measuringCopy()
	{
		final Ink m = new Ink(g, width, false, null, heights);
		m.zoom = zoom;
		m.gridTop = gridTop;
		m.exactWidth = exactWidth;
		m.gatherKey = gatherKey;
		m.gatherClick = gatherClick;
		m.openRow = openRow;
		m.openId = openId;
		m.builtOpen = builtOpen;
		m.listAll = listAll;
		m.setListAll = setListAll;
		m.toggleBuilt = toggleBuilt;
		m.answerSpot = answerSpot;
		m.back = back;
		m.outlineId = outlineId;
		m.openTier = openTier;
		m.browse = browse;
		m.pinnedStat = pinnedStat;
		m.drawingsHidden = drawingsHidden;
		return m;
	}
}
