package com.sailingshipwright;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.runelite.client.ui.FontManager;

/**
 * The hover card over an item's picture in an opened material row, in the look of 2h Item Hover Info's cards: the game's brown ground with its three-step edge, the
 * RuneScape fonts with a black shadow one pixel right and down, the item's picture top-left, grey labels and white
 * figures, a rule, and a grey hint line.
 */
final class HoverCard
{
	static final Color GROUND = new Color(70, 61, 50);
	static final Color[] EDGES = {new Color(39, 39, 36), new Color(59, 52, 41), new Color(99, 87, 70)};
	static final Color RULE = new Color(110, 97, 77);
	static final Color LABEL = new Color(163, 163, 163);
	static final Color BODY = new Color(240, 239, 238);
	static final Color HINT = new Color(132, 125, 115);
	static final Color GREEN = new Color(110, 220, 110);
	static final Color RED = new Color(240, 110, 95);
	static final Color ORANGE = new Color(255, 152, 31);

	private static final int PAD = 7;
	private static final int LINE = 15;
	private static final int PICTURE_W = 36;
	private static final int PICTURE_H = 32;

	/** What a card says. */
	static final class Content
	{
		final String title;
		/** The item's picture, or null (a part has none). */
		final Image picture;
		/** A grey line under the title, or "". */
		final String subtitle;
		/** Label, value, value colour. */
		final List<Object[]> rows;
		/** A wrapped sentence under the rows, or "". */
		final String description;
		/** The grey hint at the foot, or "". */
		final String hint;

		Content(String title, Image picture, String subtitle, List<Object[]> rows, String description, String hint)
		{
			this.title = title;
			this.picture = picture;
			this.subtitle = subtitle;
			this.rows = rows;
			this.description = description;
			this.hint = hint;
		}

		/** A button's tip: its name and one sentence. */
		static Content tip(String title, String sentence)
		{
			return new Content(title, null, "", Collections.emptyList(), sentence, "");
		}

		/** A material: need, have (bank and inventory apart), short. */
		static Content material(Materials.Line l, Image picture, String forPart, boolean bankSeen, boolean wiki)
		{
			final List<Object[]> rows = new ArrayList<>();
			rows.add(new Object[]{"Need", Materials.amount(l.need), BODY});
			rows.add(new Object[]{"Have", Materials.amount(l.have), l.status() == Materials.Status.ALL ? GREEN
				: l.status() == Materials.Status.SOME ? ORANGE : RED});
			rows.add(new Object[]{"  Bank", bankSeen ? Materials.amount(l.bank) : "not seen yet", bankSeen ? BODY : ORANGE});
			rows.add(new Object[]{"  Inventory", Materials.amount(l.inventory), BODY});
			if (l.shortBy() > 0)
			{
				rows.add(new Object[]{"Short", Materials.amount(l.shortBy()), ORANGE});
			}
			return new Content(l.name, picture, forPart == null ? "" : "Material for " + forPart, rows,
				bankSeen ? "" : "Open your bank once to count it.", wiki ? "Right-click: Open in wiki" : "");
		}
	}

	private HoverCard()
	{
	}

	/** Paints the card near (mx, my), kept inside {@code width} x {@code height}. */
	static void paint(Graphics2D g, Content c, int mx, int my, int width, int height)
	{
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
		final Font bold = FontManager.getRunescapeBoldFont();
		final Font plain = FontManager.getRunescapeFont();
		final Font small = FontManager.getRunescapeSmallFont();
		final int w = Math.min(width - 4, 205);
		final int inner = w - 2 * PAD;
		final boolean picture = c.picture != null;
		final int textX = picture ? PAD + PICTURE_W + 6 : PAD;
		final List<String> title = wrap(g, c.title, bold, w - textX - PAD);
		final List<String> description = c.description.isEmpty() ? Collections.emptyList() : wrap(g, c.description, small, inner);

		int h = PAD + Math.max(picture ? PICTURE_H : 0, title.size() * LINE + (c.subtitle.isEmpty() ? 0 : 13)) + 4;
		if (!c.rows.isEmpty())
		{
			h += 4 + c.rows.size() * LINE;
		}
		if (!description.isEmpty())
		{
			h += 4 + description.size() * 12;
		}
		if (!c.hint.isEmpty())
		{
			h += 7 + 13;
		}
		h += PAD - 2;

		int x = Math.max(2, Math.min(mx + 14, width - w - 2));
		int y = my + 18;
		if (y + h > height)
		{
			y = Math.max(0, my - h - 6);
		}
		g.setColor(GROUND);
		g.fillRect(x, y, w, h);
		for (int i = 0; i < EDGES.length; i++)
		{
			g.setColor(EDGES[i]);
			g.drawRect(x + i, y + i, w - 1 - 2 * i, h - 1 - 2 * i);
		}
		int yy = y + PAD;
		if (picture)
		{
			g.drawImage(c.picture, x + PAD, yy, PICTURE_W, PICTURE_H, null);
		}
		int ty = yy;
		for (String line : title)
		{
			shadow(g, line, bold, Color.WHITE, x + textX, ty + 12);
			ty += LINE;
		}
		if (!c.subtitle.isEmpty())
		{
			shadow(g, c.subtitle, small, LABEL, x + textX, ty + 9);
			ty += 13;
		}
		yy = Math.max(yy + (picture ? PICTURE_H : 0), ty) + 4;
		if (!c.rows.isEmpty())
		{
			rule(g, x, yy, w);
			yy += 4;
			for (Object[] r : c.rows)
			{
				shadow(g, (String) r[0], plain, LABEL, x + PAD, yy + 12);
				final String v = (String) r[1];
				shadow(g, v, plain, (Color) r[2], x + w - PAD - g.getFontMetrics(plain).stringWidth(v), yy + 12);
				yy += LINE;
			}
		}
		if (!description.isEmpty())
		{
			yy += 4;
			for (String line : description)
			{
				shadow(g, line, small, BODY, x + PAD, yy + 10);
				yy += 12;
			}
		}
		if (!c.hint.isEmpty())
		{
			yy += 3;
			rule(g, x, yy, w);
			yy += 4;
			shadow(g, c.hint, small, HINT, x + PAD, yy + 10);
		}
	}

	private static void rule(Graphics2D g, int x, int y, int w)
	{
		g.setColor(RULE);
		g.drawLine(x + PAD, y, x + w - PAD, y);
	}

	private static void shadow(Graphics2D g, String s, Font f, Color c, int x, int y)
	{
		g.setFont(f);
		g.setColor(Color.BLACK);
		g.drawString(s, x + 1, y + 1);
		g.setColor(c);
		g.drawString(s, x, y);
	}

	private static List<String> wrap(Graphics2D g, String s, Font f, int max)
	{
		final FontMetrics m = g.getFontMetrics(f);
		final List<String> lines = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : s.split(" "))
		{
			final String next = line.length() == 0 ? word : line + " " + word;
			if (line.length() > 0 && m.stringWidth(next) > max)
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
}
