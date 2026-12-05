package com.sailingshipwright;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Everything under the header, painted to the design pictures: the boat tabs, the particulars and the drawing on one
 * sheet, the selected card, the other parts, the free hotspots and the note. One pass lays out and paints and
 * collects the mouse regions; the view never touches the client.
 */
final class ShipwrightView extends JComponent
{
	private final Consumer<String> browse;
	private final Consumer<String> gatherClick;
	private PanelModel model = PanelModel.LOGGED_OUT;
	private int boatIndex = -1;
	/** The selection per boat slot: "U:&lt;tag&gt;" for an upgrade, "S:&lt;index&gt;" for a hotspot. */
	private final Map<Integer, String> selection = new HashMap<>();
	private final Map<String, Integer> heights = new HashMap<>();
	/** The stat whose "what raises it next" list is pinned open under the stats block; null: none. */
	private Stats.Kind pinnedStat;
	/** The tier picked on a card's ladder, by boat slot and card tag ("1|A" -> the tier's row); none: the proposed tier. */
	private final Map<String, Integer> picked = new HashMap<>();
	private List<Ink.Region> regions = Collections.emptyList();
	private Rectangle hovered;
	private Point mouse;
	/**
	 * Everything is laid out at 1/zoom of the panel's width and drawn zoom times bigger, so one number (the "Text
	 * size" setting) makes all of the type bigger or smaller together and keeps every proportion of the design.
	 */
	static final float DEFAULT_ZOOM = 1.25f;

	private float zoom = DEFAULT_ZOOM;
	/** The material row opened in place, or null. */
	private String expanded;

	private int laidOutHeight = 200;
	private int laidOutWidth = -1;

	/** How long the mouse rests on a button before its tip shows. */
	static final int TIP_DELAY_MS = 694;
	/** The button the mouse rests on (its region, layout units), or null; and whether its wait has passed. */
	private Rectangle tipRegion;
	private boolean tipShown;
	private final Timer tipTimer = new Timer(TIP_DELAY_MS, e ->
	{
		tipShown = true;
		repaint();
	});

	ShipwrightView(Consumer<String> browse, Consumer<String> gatherClick)
	{
		this.browse = browse;
		this.gatherClick = gatherClick;
		tipTimer.setRepeats(false);
		setOpaque(false);
		final MouseAdapter mouseAdapter = new MouseAdapter()
		{
			@Override
			public void mouseMoved(MouseEvent e)
			{
				mouse = e.getPoint();
				final Ink.Region r = at(logical(e.getPoint()));
				final Rectangle next = r == null ? null : r.bounds;
				final Rectangle tip = r == null || r.tip == null ? null : r.bounds;
				if (tip == null ? tipRegion != null : !tip.equals(tipRegion))
				{
					restOn(tip);
				}
				if (next == null ? hovered != null : !next.equals(hovered) || r.card != null || tipShown)
				{
					hovered = next;
					repaint();
				}
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				hovered = null;
				mouse = null;
				restOn(null);
				repaint();
			}

			@Override
			public void mousePressed(MouseEvent e)
			{
				restOn(null);
				final Ink.Region r = at(logical(e.getPoint()));
				if (r == null)
				{
					return;
				}
				if (SwingUtilities.isRightMouseButton(e) || e.isPopupTrigger())
				{
					if (model.wikiOnRightClick)
					{
						WikiMenu.show(ShipwrightView.this, r.wiki, browse, e.getX(), e.getY());
					}
				}
				else if (SwingUtilities.isLeftMouseButton(e) && r.click != null)
				{
					r.click.run();
				}
			}
		};
		addMouseListener(mouseAdapter);
		addMouseMotionListener(mouseAdapter);
	}

	/**
	 * The mouse came onto a button with a tip (its region), or left one (null): the tip shows once the mouse has been
	 * on the button for {@link #TIP_DELAY_MS}, and goes when the mouse leaves it or clicks.
	 */
	private void restOn(Rectangle region)
	{
		final boolean wasShown = tipShown;
		tipRegion = region;
		tipShown = false;
		if (region == null)
		{
			tipTimer.stop();
		}
		else
		{
			tipTimer.restart();
		}
		if (wasShown)
		{
			repaint();
		}
	}

	@Override
	public void removeNotify()
	{
		tipTimer.stop();
		super.removeNotify();
	}

	void setModel(PanelModel next)
	{
		final boolean firstBoats = model.boats.isEmpty() && !next.boats.isEmpty();
		model = next;
		if (firstBoats || boatIndex < 0 || boatIndex >= next.boats.size())
		{
			boatIndex = next.boats.isEmpty() ? -1 : next.defaultIndex;
		}
		dropStrayCheck();
		relayout();
	}

	/** Selects a boat tab by index. */
	void selectBoat(int index)
	{
		boatIndex = index;
		picked.clear();
		pinnedStat = null;
		dropStrayCheck();
		relayout();
	}

	/**
	 * Puts the inventory check out when the card it was lit on is no longer the one shown (another part, spot or boat
	 * was selected): the check, in the panel and in game, is always for the part in front of the player.
	 */
	private void dropStrayCheck()
	{
		if (model.gather == null || model.boats.isEmpty())
		{
			return;
		}
		final PanelModel.BoatView view = model.boats.get(Math.max(0, Math.min(boatIndex, model.boats.size() - 1)));
		final String selected = selectedKey(view);
		final Upgrade shown = selected.startsWith("U:") ? shown(view, selected.substring(2)) : null;
		// On another card, or on this card for another tier than the one it shows now.
		if (!PanelModel.onCard(model.gather.key, view.boat, selected)
			|| (shown != null && !model.gather.key.equals(PanelModel.key(view.boat, shown))))
		{
			gatherClick.accept(null);
		}
	}

	/** The upgrade of a card as it is shown: the proposed one, or looked at for the tier picked on its ladder. */
	private Upgrade shown(PanelModel.BoatView view, String tag)
	{
		final Upgrade u = BoatDrawing.find(view, tag);
		final Integer row = picked.get(view.boat.slot + "|" + tag);
		return u == null || row == null ? u : Ladder.ahead(u, row, model.levels);
	}

	/** A click on a stat: its list is pinned open under the stats, or closed when it is the open one. */
	private void pinStat(Stats.Kind kind)
	{
		pinnedStat = kind == pinnedStat ? null : kind;
		relayout();
	}

	/** A click on a row of a stat's list: that part's card opens, showing that tier. */
	private void openTier(String tag, int row)
	{
		select("U:" + tag);
		pickTier(tag, row);
	}

	/** A click on a tier of the shown boat's card: that tier is shown; the proposed tier puts the card back. */
	private void pickTier(String tag, int row)
	{
		if (model.boats.isEmpty())
		{
			return;
		}
		final PanelModel.BoatView view = model.boats.get(Math.max(0, Math.min(boatIndex, model.boats.size() - 1)));
		final Upgrade u = BoatDrawing.find(view, tag);
		if (u == null)
		{
			return;
		}
		final String key = view.boat.slot + "|" + tag;
		if (u.target != null && u.target.row == row)
		{
			picked.remove(key);
		}
		else
		{
			picked.put(key, row);
		}
		dropStrayCheck();
		relayout();
	}

	/** Selects a callout, part row or hotspot of the shown boat ("U:A", "S:6"). */
	void select(String key)
	{
		if (boatIndex >= 0)
		{
			if (!key.equals(selection.get(model.boats.get(boatIndex).boat.slot)))
			{
				picked.clear();
			}
			selection.put(model.boats.get(boatIndex).boat.slot, key);
			dropStrayCheck();
			relayout();
		}
	}

	/** Puts the mouse over {@code p} (the off-client renders). */
	void hoverAt(Point p)
	{
		mouse = p;
		final Ink.Region r = at(logical(p));
		hovered = r == null ? null : r.bounds;
		repaint();
	}

	/** The regions of the last pass (the off-client renders). */
	List<Ink.Region> regions()
	{
		return regions;
	}

	/** Opens a material row in place, or closes it when it is the open one. */
	private void toggleMaterial(String key)
	{
		expanded = key.equals(expanded) ? null : key;
		relayout();
	}

	/** Sets the zoom (Swing thread): 1.25 draws everything 25 % bigger. */
	void setZoom(float z)
	{
		if (z != zoom)
		{
			zoom = z;
			heights.clear();
			relayout();
		}
	}

	/** A point on the panel in layout units. */
	private Point logical(Point p)
	{
		return new Point(Math.round(p.x / zoom), Math.round(p.y / zoom));
	}

	private int layoutWidth(int w)
	{
		return Math.round(w / zoom);
	}

	private Ink.Region at(Point p)
	{
		for (int i = regions.size() - 1; i >= 0; i--)
		{
			if (regions.get(i).bounds.contains(p))
			{
				return regions.get(i);
			}
		}
		return null;
	}

	private void relayout()
	{
		laidOutWidth = -1;
		revalidate();
		repaint();
	}

	private int measure(int w)
	{
		final BufferedImage scratch = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = scratch.createGraphics();
		try
		{
			final Ink ink = new Ink(g, layoutWidth(w), false, null, heights);
			ink.expanded = expanded;
			ink.toggle = this::toggleMaterial;
			ink.gatherKey = model.gather == null ? null : model.gather.key;
			ink.gatherClick = gatherClick;
			ink.pickTier = this::pickTier;
			ink.pickStat = this::pinStat;
			ink.openTier = this::openTier;
			final int h = render(ink);
			regions = ink.regions;
			return Math.round(h * zoom);
		}
		finally
		{
			g.dispose();
		}
	}

	@Override
	public Dimension getPreferredSize()
	{
		final int w = getWidth() > 0 ? getWidth() : 213;
		if (w != laidOutWidth)
		{
			laidOutHeight = measure(w);
			laidOutWidth = w;
		}
		return new Dimension(w, laidOutHeight);
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		// The measuring pass first, so framed blocks know their height before their ground is laid.
		measure(getWidth());
		final Graphics2D g = (Graphics2D) graphics.create();
		final Graphics2D zoomed = (Graphics2D) graphics.create();
		zoomed.scale(zoom, zoom);
		try
		{
			final Ink ink = new Ink(zoomed, layoutWidth(getWidth()), true, hovered, heights);
			ink.expanded = expanded;
			ink.toggle = this::toggleMaterial;
			ink.gatherKey = model.gather == null ? null : model.gather.key;
			ink.gatherClick = gatherClick;
			ink.pickTier = this::pickTier;
			ink.pickStat = this::pinStat;
			ink.openTier = this::openTier;
			final int h = Math.round(render(ink) * zoom);
			regions = ink.regions;
			final Ink.Region r = hovered == null ? null : at(new Point(hovered.x + 1, hovered.y + 1));
			if (r != null && r.card != null && mouse != null)
			{
				HoverCard.paint(g, r.card, mouse.x, mouse.y, getWidth(), Math.max(h, getHeight()));
			}
			final Ink.Region rested = tipShown && tipRegion != null && mouse != null
				? at(new Point(tipRegion.x + 1, tipRegion.y + 1)) : null;
			if (rested != null && rested.tip != null)
			{
				HoverCard.paint(g, rested.tip, mouse.x, mouse.y, getWidth(), Math.max(h, getHeight()));
			}
			if (h != laidOutHeight)
			{
				laidOutHeight = h;
				SwingUtilities.invokeLater(this::revalidate);
			}
		}
		finally
		{
			zoomed.dispose();
			g.dispose();
		}
	}

	/** One pass over everything; returns the height used. */
	private int render(Ink ink)
	{
		final int w = ink.width;
		if (!model.loggedIn || model.boats.isEmpty())
		{
			final String head = !model.loggedIn ? "Log in to see your boats." : "No boats yet.";
			final String line = !model.loggedIn ? "Every boat you own, what each upgrade does and what it needs."
				: "Buy a boat from a shipwright and it shows here with its upgrades.";
			final int y = ink.paragraph(head, Ink.ui(12f, true, 0.6f), Ink.WHITE, 4, 10, w - 8, 15);
			return ink.paragraph(line, Ink.ui(9f, false, 0f), Ink.MUTED, 4, y + 4, w - 8, 11.5f) + 8;
		}
		final PanelModel.BoatView view = model.boats.get(Math.max(0, Math.min(boatIndex, model.boats.size() - 1)));
		final String selected = selectedKey(view);
		final Consumer<String> select = this::select;

		int y = tabs(ink, view, w, 2);
		// The sheet: the particulars as its title block, then the drawing, one frame.
		final int sheetTop = y;
		ink.ground("sheet", Ink.SHEET, 0, sheetTop, w);
		dots(ink, sheetTop, w);
		y = particulars(ink, view, selected, w, y);
		y = BoatDrawing.paint(ink, model, view, selected, select, 1, y + 2, w - 2) + 2;
		ink.measured("sheet", y - sheetTop);
		if (ink.paint)
		{
			ink.g.setColor(Ink.LINE);
			ink.g.setStroke(new BasicStroke(1.4f));
			ink.g.drawRect(0, sheetTop, w - 1, y - sheetTop);
			ink.g.setStroke(Ink.THIN);
			// The selected tab joins the sheet: no line under it.
			final Rectangle tab = selectedTab;
			if (tab != null)
			{
				ink.g.setColor(Ink.SHEET);
				ink.g.fillRect(tab.x + 1, sheetTop - 1, tab.width - 2, 3);
			}
		}
		y += 11;

		// The selected card.
		final Upgrade selectedUpgrade = selected.startsWith("U:") ? shown(view, selected.substring(2)) : null;
		if (selectedUpgrade != null)
		{
			y = PartCard.paint(ink, model, view.boat, selectedUpgrade, 0, y, w);
		}
		else if (selected.startsWith("S:"))
		{
			y = PartCard.paintSpot(ink, model, view, Integer.parseInt(selected.substring(2)), 0, y, w);
		}

		// Other parts: every other ready or locked upgrade; then MAX parts and idle facilities.
		final List<Upgrade> others = new ArrayList<>();
		final List<Upgrade> maxed = new ArrayList<>();
		final List<Upgrade> idle = new ArrayList<>();
		for (Upgrade u : view.upgrades)
		{
			if (selectedUpgrade != null && u.tag.equals(selectedUpgrade.tag))
			{
				continue;
			}
			if (u.state == Upgrade.State.READY)
			{
				others.add(u);
			}
			else if (u.slot != null || u.isCargo() || u.state == Upgrade.State.LOCKED)
			{
				// Nothing to build now: maxed for your levels, its next tier close (LOCKED) or further off.
				maxed.add(u);
			}
			else
			{
				idle.add(u);
			}
		}
		if (!others.isEmpty())
		{
			y = PartRow.heading(ink, "Δ" + others.size(), false,
				selectedUpgrade == null ? "PARTS" : "OTHER PARTS", model.materialsInRows ? "mats have/need · click ›" : "click ›",
				false, 0, y, w);
			for (Upgrade u : others)
			{
				y = PartRow.paint(ink, model, u, select, 0, y, w);
			}
		}
		if (view.readyCount() > 0)
		{
			y = PartRow.shortForAll(ink, model, view, 0, y, w);
		}
		if (!maxed.isEmpty())
		{
			y = PartRow.heading(ink, "MAX", true, "FOR SAILING " + model.levels.sailing, "next tier @ Sailing level", true, 0, y, w);
			for (Upgrade u : maxed)
			{
				y = PartRow.max(ink, model, u, select, 0, y, w);
			}
		}
		if (!idle.isEmpty())
		{
			y = PartRow.heading(ink, "", false, "BUILT · NOTHING TO DO", "", true, 0, y, w);
			y = PartRow.idle(ink, model, idle, 0, y, w);
		}
		y = HotspotList.paint(ink, model, view, selected, select, 0, y, w);

		// The note.
		y += 6;
		ink.line(Ink.RULE_DARK, Ink.THIN, 0, y, w, y);
		y += 3;
		final String bank = !model.materials.holdings().bankSeen ? "not seen yet - open your bank once"
			: "last seen " + ago(model.materials.holdings().bankSeenAt);
		final List<Object[]> note = new ArrayList<>();
		note.add(new Object[]{"NOTE  ", Ink.ui(7.3f, true, 1f), Ink.SOFT});
		note.add(new Object[]{"Boats update live. Materials = bank (" + bank + ")"
			+ (model.materials.holdings().countInventory ? " + inventory." : "."), Ink.ui(7.8f, false, 0f), Ink.MUTED});
		y = PartRow.runs(ink, note, 0, y, w, 10.5f);
		return y + 8;
	}

	/** The selected tab's bounds in the last pass (the sheet opens under it). */
	private Rectangle selectedTab;

	/** The dot grid of the drawing sheet. */
	private void dots(Ink ink, int top, int w)
	{
		final Integer h = heights.get("sheet");
		if (!ink.paint || h == null)
		{
			return;
		}
		ink.g.setColor(Ink.SHEET_DOT);
		for (float y = top + 3; y < top + h; y += 8)
		{
			for (float x = 3; x < w; x += 8)
			{
				ink.g.fill(new Ellipse2D.Float(x - 0.7f, y - 0.7f, 1.4f, 1.4f));
			}
		}
	}

	/** The selection for this boat: the stored one if it still exists, else the first ready upgrade. */
	private String selectedKey(PanelModel.BoatView view)
	{
		final String stored = selection.get(view.boat.slot);
		if (stored != null)
		{
			if (stored.startsWith("U:") && BoatDrawing.find(view, stored.substring(2)) != null)
			{
				return stored;
			}
			if (stored.startsWith("S:"))
			{
				final int i = Integer.parseInt(stored.substring(2));
				if (i < view.boat.hotspots.size() && view.boat.hotspots.get(i).free())
				{
					return stored;
				}
			}
		}
		for (Upgrade u : view.upgrades)
		{
			if (u.state == Upgrade.State.READY)
			{
				return "U:" + u.tag;
			}
		}
		return view.upgrades.isEmpty() ? "" : "U:" + view.upgrades.get(0).tag;
	}

	/** One sheet tab per boat (CSS .sh): number and type, name, where it is, Δ ready upgrades. */
	private int tabs(Ink ink, PanelModel.BoatView selectedView, int w, int top)
	{
		final int n = model.boats.size();
		final int gap = 3;
		final double units = n - 1 + 1.3;
		final double unit = (w - gap * (n - 1)) / units;
		final int h = 38;
		int x = 0;
		selectedTab = null;
		for (int i = 0; i < n; i++)
		{
			final PanelModel.BoatView v = model.boats.get(i);
			final boolean sel = v == selectedView;
			final int tw = i == n - 1 ? w - x : (int) Math.round(unit * (sel ? 1.3 : 1));
			final int y = top + (sel ? 0 : 2);
			final int th = sel ? h + 2 : h - 1;
			final Rectangle r = new Rectangle(x, y, tw, th);
			if (sel)
			{
				selectedTab = r;
				ink.fill(Ink.SHEET, x, y, tw, th);
				if (ink.paint)
				{
					ink.g.setColor(Ink.LINE);
					ink.g.setStroke(new BasicStroke(1.4f));
					ink.g.drawLine(x, y + th, x, y);
					ink.g.drawLine(x, y, x + tw - 1, y);
					ink.g.drawLine(x + tw - 1, y, x + tw - 1, y + th);
					ink.g.setStroke(Ink.THIN);
				}
			}
			else
			{
				ink.fill(Ink.TITLE_BLOCK, x, y, tw, th);
				ink.box(Ink.RULE, Ink.THIN, x, y, tw - 1, th - 1);
				ink.rowHighlight(r);
			}
			final int px = x + 4;
			final Font bno = Ink.mono(8.5f, true);
			final int b1 = ink.baseline(bno, y + 2, 11);
			final int nw = ink.chip(String.format(Locale.ROOT, "%02d", v.boat.slot), bno, sel ? Ink.TEXT : Ink.LABEL,
				Ink.NAVY_INK, px, b1, 2, 10);
			ink.text(sel ? "▾" : "▸", Ink.ui(7f, false, 0f), sel ? Ink.TEXT : Ink.MUTED, x + tw - 9, b1);
			// The type only when it fits whole: a cut type reads worse than none.
			final String type = v.boat.typeName.toUpperCase(Locale.ROOT);
			final Font typeFont = ink.shrink(type, Ink.ui(7.5f, false, 0.6f), tw - nw - 18);
			if (ink.textWidth(typeFont, type) <= tw - nw - 18)
			{
				ink.text(type, typeFont, Ink.LABEL, px + nw + 3, b1);
			}
			final Font nm = Ink.ui(9f, true, 0.2f);
			ink.fitText(v.boat.name.toUpperCase(Locale.ROOT), nm, Ink.WHITE, px, ink.baseline(nm, y + 13, 11), tw - 7);
			final Font r3 = Ink.ui(7.5f, false, 0f);
			final int b3 = ink.baseline(r3, y + 24, 11);
			final int pw = ink.chipRight("Δ" + v.readyCount(), Ink.mono(8f, true), v.readyCount() > 0 ? Ink.AMBER : Ink.LABEL,
				Ink.AMBER_INK, x + tw - 4, b3, 2, 10);
			final boolean warn = v.boat.location.equals("Capsized") || v.boat.location.equals("Lost");
			ink.fitText((v.boat.aboard ? "● " : "") + v.boat.location, r3, v.boat.aboard ? Ink.GREEN : warn ? Ink.RED : Ink.MUTED,
				px, b3, tw - pw - 11);
			final int index = i;
			ink.region(r, () -> selectBoat(index), PartCard.wiki(model, v.boat.typeName));
			x += tw + gap;
		}
		return top + h + 2;
	}

	/** The title block (CSS .tb): the boat's stats now; amber "now→after" for what the selected part changes. */
	/**
	 * A stat's list pinned under the stats: one row per way up - the part and tier, how much, and "ready" or the
	 * level. A click on a row opens that part's card on that tier. Returns the y under it.
	 */
	private int statList(Ink ink, String name, List<StatPaths.Step> steps, int x, int top, int w)
	{
		int y = top + 1;
		final Font head = Ink.ui(7f, false, 0.5f);
		final int hb = ink.baseline(head, y, 10);
		final int hx = ink.text(name.toUpperCase(Locale.ROOT), head, Ink.AMBER, x, hb);
		ink.fitText(steps.isEmpty() ? "  nothing raises it further" : "  what raises it next", Ink.ui(7f, false, 0.2f), Ink.LABEL,
			hx, hb, x + w - hx);
		y += 11;
		final Font what = Ink.ui(8f, false, 0f);
		final Font amount = Ink.mono(8f, true);
		final Font when = Ink.ui(7f, false, 0f);
		for (StatPaths.Step s : steps)
		{
			final Rectangle r = new Rectangle(x - 2, y, w + 4, 11);
			ink.rowHighlight(r);
			final int b = ink.baseline(what, y, 11);
			final int whenLeft = x + w - ink.textWidth(when, s.when);
			ink.text(s.when, when, s.ready ? Ink.GREEN : Ink.RED_DEEP, whenLeft, b);
			final int amountLeft = whenLeft - 5 - ink.textWidth(amount, s.amount);
			ink.text(s.amount, ink.shrink(s.amount, amount, 70), Ink.AMBER, Math.max(x + 40, amountLeft), b);
			ink.fitText(s.what(), what, Ink.ROW_TEXT, x, b, Math.max(30, amountLeft - x - 4));
			final String tag = s.upgrade.tag;
			final int row = s.tier.row;
			ink.region(r, () -> ink.openTier.accept(tag, row), PartCard.wiki(model, s.tier.name));
			y += 11;
		}
		return y + 2;
	}

	private int particulars(Ink ink, PanelModel.BoatView view, String selected, int w, int top)
	{
		final Stats now = view.totals;
		Stats after = now;
		boolean freeSpot = false;
		boolean nextTier = false;
		if (selected.startsWith("U:"))
		{
			final Upgrade u = shown(view, selected.substring(2));
			nextTier = u != null && u.state == Upgrade.State.LOCKED;
			if (u != null && u.target != null)
			{
				after = view.boat.totalsWith(u.current, u.target);
				final Stats sum = view.boat.totals();
				for (Stats.Kind k : Stats.Kind.values())
				{
					// The game's live numbers stand for anything the swap does not touch.
					if (after.get(k) == sum.get(k))
					{
						after = after.with(k, now.get(k));
					}
				}
			}
		}
		else if (selected.startsWith("S:"))
		{
			freeSpot = true;
		}
		final int start = top;
		ink.ground("tb", Ink.TITLE_BLOCK, 1, start, w - 2);
		final int x = 5;
		int y = top + 2;
		final Font head = Ink.ui(7f, false, 0.8f);
		final int hb = ink.baseline(head, y, 9);
		final int hx = ink.text(view.boat.aboard ? "PARTICULARS NOW" : "PARTICULARS", head, Ink.LABEL, x, hb) + 6;
		final String legend = freeSpot ? "a free spot changes none" : nextTier ? "blue = after the next tier" : "amber = after this part";
		final Color tone = nextTier ? Ink.LABEL : Ink.AMBER;
		ink.textRight(ink.fit(legend, Ink.ui(7f, false, 0.3f), w - 5 - hx), Ink.ui(7f, false, 0.3f), tone, w - 5, hb);
		y += 10;
		// Four columns as the pictures have them; two when the text is set large and the room is short.
		final int n = w >= 165 ? 4 : 2;
		final int[] cols = n == 4 ? new int[]{0, Math.round(w * 0.235f), Math.round(w * 0.55f), Math.round(w * 0.765f)}
			: new int[]{0, Math.round(w * 0.5f)};
		final String[][] cells = {
			{"HITPOINTS", String.valueOf(now.get(Stats.Kind.HP)), String.valueOf(after.get(Stats.Kind.HP)), "n"},
			{"SPEED·CAP " + StatDelta.speed(after.get(Stats.Kind.SPEED_CAP)), StatDelta.speed(now.get(Stats.Kind.BASE_SPEED)),
				StatDelta.speed(after.get(Stats.Kind.BASE_SPEED)), "n"},
			{"ACCEL.", StatDelta.acceleration(now.get(Stats.Kind.ACCELERATION)), StatDelta.acceleration(after.get(Stats.Kind.ACCELERATION)), "n"},
			{"WIND", now.get(Stats.Kind.BOOST) + "t", after.get(Stats.Kind.BOOST) + "t", "n"},
			{"ARMOUR", StatDelta.armour(now.get(Stats.Kind.ARMOUR)), StatDelta.armour(after.get(Stats.Kind.ARMOUR)), "n"},
			{"CARGO", String.valueOf(now.get(Stats.Kind.CARGO)), String.valueOf(after.get(Stats.Kind.CARGO)), "n"},
			{"RAPIDS", StatDelta.rapids(now.get(Stats.Kind.RAPIDS)), StatDelta.rapids(after.get(Stats.Kind.RAPIDS)), "w"},
			{"STORMS", StatDelta.storm(now.get(Stats.Kind.STORM)), StatDelta.storm(after.get(Stats.Kind.STORM)), "w"},
		};
		// The stat of each cell (and the second one the speed cell names), for "what raises it next".
		final Stats.Kind[] kinds = {Stats.Kind.HP, Stats.Kind.BASE_SPEED, Stats.Kind.ACCELERATION, Stats.Kind.BOOST,
			Stats.Kind.ARMOUR, Stats.Kind.CARGO, Stats.Kind.RAPIDS, Stats.Kind.STORM};
		final String[] names = {"Hitpoints", "Base speed", "Acceleration", "Wind boost", "Armour", "Cargo", "Rapids", "Storms"};
		List<StatPaths.Step> pinned = null;
		String pinnedName = "";
		final Font label = Ink.ui(6.5f, false, 0f);
		for (int i = 0; i < cells.length; i++)
		{
			final int c = i % n;
			final int cx = x + cols[c];
			final int cw = (c == n - 1 ? w - 5 - x : cols[c + 1]) - cols[c] - 3;
			final int ry = y + (i / n) * 21;
			final Stats.Kind kind = kinds[i];
			final List<StatPaths.Step> steps = StatPaths.steps(view, kind, kind == Stats.Kind.BASE_SPEED ? Stats.Kind.SPEED_CAP : null,
				model.levels);
			final boolean canRise = StatPaths.readyNow(steps);
			final Rectangle cell = new Rectangle(cx - 2, ry, cw + 3, 21);
			if (kind == pinnedStat)
			{
				pinned = steps;
				pinnedName = names[i];
				ink.box(Ink.AMBER, Ink.THIN, cell.x, cell.y, cell.width - 1, cell.height - 1);
			}
			else
			{
				ink.rowHighlight(cell);
			}
			// A green arrow after the name: something you can build now raises this stat.
			// The name is set a little smaller, not cut short, where the arrow needs its room.
			Font named = label;
			for (float size = 6f; canRise && size >= 5f && ink.textWidth(named, cells[i][0]) > cw - 7; size -= 0.5f)
			{
				named = Ink.ui(size, false, 0f);
			}
			final int lx = ink.fitText(cells[i][0], named, Ink.MUTED, cx, ink.baseline(label, ry, 10), cw - (canRise ? 7 : 0));
			if (canRise && ink.paint)
			{
				ink.g.setColor(Ink.GREEN);
				ink.g.fillPolygon(new int[]{lx + 1, lx + 4, lx + 7}, new int[]{ry + 8, ry + 3, ry + 8}, 3);
			}
			// A click pins the list; no hover card here (the user's word, 2026-12-05: the click does the job).
			ink.region(cell, () -> ink.pickStat.accept(kind), Collections.emptyList());
			final Font value = cells[i][3].equals("w") ? Ink.ui(8.5f, true, 0f) : Ink.mono(9.5f, true);
			final Font up = cells[i][3].equals("w") ? Ink.ui(8.5f, true, 0f) : Ink.mono(8.5f, true);
			final int vb = ink.baseline(value, ry + 10, 10);
			final boolean changed = !cells[i][1].equals(cells[i][2]);
			final int vx = ink.text(cells[i][1], value, Ink.WHITE, cx, vb);
			if (changed)
			{
				ink.fitText("→" + cells[i][2], up, tone, vx, vb, Math.max(10, cx + cw - vx));
			}
		}
		y += 21 * ((cells.length + n - 1) / n);
		if (pinned != null)
		{
			y = statList(ink, pinnedName, pinned, x, y, w - 2 * x);
		}
		final Font im = Ink.ui(7.5f, false, 0f);
		final List<Object[]> runs = new ArrayList<>();
		final Object[][] immunities = {
			{Stats.Kind.FETID, "fetid"}, {Stats.Kind.CRYSTAL_FLECKED, "crystal-flecked"},
			{Stats.Kind.TANGLED_KELP, "tangled kelp"}, {Stats.Kind.ICY_SEAS, "icy seas"}};
		for (Object[] i : immunities)
		{
			final Stats.Kind k = (Stats.Kind) i[0];
			final boolean has = now.has(k);
			final boolean gains = !has && after.has(k);
			runs.add(new Object[]{has ? "✓ " : gains ? "→✓ " : "✗ ", im, has ? Ink.GREEN : gains ? tone : Ink.RED_DEEP});
			runs.add(new Object[]{i[1] + "  ", im, Ink.SOFT});
		}
		y = PartRow.runs(ink, runs, x, y, w - 2 * x, 10) + 1;
		ink.measured("tb", y - start);
		ink.line(new Color(0x5b, 0x8b, 0xbd), Ink.THIN, 1, y, w - 2, y);
		return y + 1;
	}

	/** "3 min ago", "2 d ago". */
	static String ago(long at)
	{
		if (at <= 0)
		{
			return "unknown";
		}
		final long minutes = Math.max(0, (System.currentTimeMillis() - at) / 60_000);
		if (minutes < 1)
		{
			return "just now";
		}
		if (minutes < 60)
		{
			return minutes + " min ago";
		}
		if (minutes < 48 * 60)
		{
			return minutes / 60 + " h ago";
		}
		return minutes / (24 * 60) + " d ago";
	}
}
