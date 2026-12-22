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
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Everything under the header, painted to the design pictures: the boat tabs, the drawing on one sheet with its
 * legend line, the stats box and the build list, all on one long page that the sidebar's own scroll bar scrolls (the
 * view has no scroll bar and takes no mouse wheel). One pass lays out and paints and collects the mouse regions; the
 * view never touches the client. The view keeps what the player has done to the page: the row opened in the list and
 * whether the built rows are unfolded (per boat slot, the row by its id), and what the list answers - the road, what
 * fits a spot that was tapped, or what raises a stat that was clicked - with the answer's own open row. A click that
 * opens something scrolls the sidebar to it, and closing an answer scrolls it back to where it was.
 */
final class ShipwrightView extends JComponent
{
	private final Consumer<String> browse;
	private final Consumer<String> gatherClick;
	private PanelModel model = PanelModel.LOGGED_OUT;
	private int boatIndex = -1;
	/** The stat whose "what raises it" answer fills the list, or null. */
	private Stats.Kind pinnedStat;
	/** The free spot (its hotspot index) whose "what fits here" answer fills the list, or -1. */
	private int answerSpot = -1;
	/** The option opened in the spot's answer (a row's id). */
	private String answerOpen;
	/** The built row outlined because its callout was clicked and the part has nothing left to build, or null. */
	private String outlined;
	/** Whether the boat's drawings are hidden (the eye on the open tab is slashed). */
	private boolean drawingsHidden;
	/** Told when the eye is pressed, with the new state, so the panel can store it as a setting. */
	private Consumer<Boolean> onDrawingsToggle = hidden ->
	{
	};
	/** Whether the list shows everything that fits the boat ("All") and not only the suggestions. */
	private boolean listAll;
	/** Told when the switch is pressed, with the new state, so the panel can store it as a setting. */
	private Consumer<Boolean> onListAllToggle = all ->
	{
	};
	/** The id of the row opened in the build list, per boat slot, and the slots whose built rows are unfolded. */
	private final Map<Integer, String> open = new HashMap<>();
	private final Set<Integer> builtOpen = new HashSet<>();
	/** How the player last left the "N built" line, for every boat: in Suggested, and in All. */
	private boolean keptSuggested;
	private boolean keptAll = true;
	/** Told when the "N built" line is clicked, with the mode (true for All) and the new state, so the panel can store it. */
	private BiConsumer<Boolean, Boolean> onBuiltToggle = (all, unfolded) ->
	{
	};
	/** What the sidebar is to be scrolled to once the page is laid out again (see {@link #settle}). */
	private static final int NO_REVEAL = 0;
	private static final int REVEAL_TOP = 1;
	private static final int REVEAL_NEAR = 2;
	private static final int REVEAL_ANSWER = 3;
	private int revealMode = NO_REVEAL;
	private String revealId;
	/** Where the sidebar was (pixels) when an answer opened, and where it goes back to when the answer closes; -1: none. */
	private int returnTo = -1;
	private int restoreTo = -1;
	/** What the last pass laid out of the build list (where its rows sit; the tests read it). */
	private BuildList.Layout layout;
	private final Map<String, Integer> heights = new HashMap<>();
	private List<Ink.Region> regions = Collections.emptyList();
	private Rectangle hovered;
	private Point mouse;
	/**
	 * Everything is laid out at 1/zoom of the panel's width and drawn zoom times bigger, so one number (the "Text
	 * size" setting) makes all of the type bigger or smaller together and keeps every proportion of the design.
	 */
	static final float DEFAULT_ZOOM = 1.75f;

	private float zoom = DEFAULT_ZOOM;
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
	public void addNotify()
	{
		super.addNotify();
		relayout();
	}

	@Override
	public void removeNotify()
	{
		tipTimer.stop();
		super.removeNotify();
	}

	/** The viewport that shows the panel (RuneLite's sidebar scroll pane), or null when the view is not in one. */
	private JViewport viewport()
	{
		return (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, this);
	}

	/** The boat shown, or null with no boats. */
	private PanelModel.BoatView current()
	{
		return model.boats.isEmpty() ? null : model.boats.get(Math.max(0, Math.min(boatIndex, model.boats.size() - 1)));
	}

	private int slot()
	{
		final PanelModel.BoatView view = current();
		return view == null ? -1 : view.boat.slot;
	}

	void setModel(PanelModel next)
	{
		final boolean firstBoats = model.boats.isEmpty() && !next.boats.isEmpty();
		final List<PanelModel.BoatView> before = model.boats;
		model = next;
		if (firstBoats || boatIndex < 0 || boatIndex >= next.boats.size())
		{
			boatIndex = next.boats.isEmpty() ? -1 : next.defaultIndex;
		}
		if (firstBoats)
		{
			open.clear();
			foldDefault();
			resetAnswer();
		}
		for (PanelModel.BoatView v : next.boats)
		{
			// A row that is gone (it was built, or the boat went) is no longer open; a built row the player opened stays.
			final String id = open.get(v.boat.slot);
			if (id == null)
			{
				continue;
			}
			final boolean wasBuilt = before.stream().anyMatch(b -> b.boat.slot == v.boat.slot
				&& b.roadFor(listAll).builtRow(id) != null);
			if (v.roadFor(listAll).find(id) == null || (!wasBuilt && v.roadFor(listAll).builtRow(id) != null))
			{
				open.remove(v.boat.slot);
			}
		}
		final PanelModel.BoatView shown = current();
		if (shown != null)
		{
			// A spot that was built over, or an option that is gone, no longer answers.
			if (answerSpot >= 0 && !shown.spotRows.containsKey(answerSpot))
			{
				resetAnswer();
			}
			if (answerOpen != null && shown.spotRow(answerSpot, answerOpen) == null)
			{
				answerOpen = null;
			}
			if (outlined != null && shown.roadFor(listAll).builtRow(outlined) == null)
			{
				outlined = null;
			}
		}
		dropStrayCheck();
		relayout();
	}

	/** Selects a boat tab by index. */
	void selectBoat(int index)
	{
		if (index == boatIndex)
		{
			return;
		}
		boatIndex = index;
		resetAnswer();
		open.clear();
		foldDefault();
		dropStrayCheck();
		relayout();
	}

	/** The built rows' fold as the player last left it in this mode (at first: folded in Suggested, open in All). */
	private void foldDefault()
	{
		builtOpen.clear();
		if ((listAll ? keptAll : keptSuggested) && slot() >= 0)
		{
			builtOpen.add(slot());
		}
	}

	/** Sets how the "N built" line was last left in each mode, from the stored settings (Swing thread). */
	void setBuiltKept(boolean suggested, boolean all)
	{
		if (suggested == keptSuggested && all == keptAll)
		{
			return;
		}
		keptSuggested = suggested;
		keptAll = all;
		foldDefault();
		relayout();
	}

	/** What to do when the "N built" line is clicked: the panel stores how it was left, for the mode it was in. */
	void onBuiltToggle(BiConsumer<Boolean, Boolean> next)
	{
		onBuiltToggle = next;
	}

	/** Sets the list's mode from the stored setting (Swing thread); a change starts the list over in the new mode, in place. */
	void setListAll(boolean all)
	{
		if (all == listAll)
		{
			return;
		}
		listAll = all;
		resetAnswer();
		open.clear();
		foldDefault();
		dropStrayCheck();
		relayout();
	}

	/** What to do when the switch is pressed: the panel stores the new state as the "Show every build" setting. */
	void onListAllToggle(Consumer<Boolean> next)
	{
		onListAllToggle = next;
	}

	/** The switch was pressed: the list changes at once, and the new state is handed on to be stored. */
	private void pressListAll(boolean all)
	{
		if (all != listAll)
		{
			setListAll(all);
			onListAllToggle.accept(all);
		}
	}


	/**
	 * Puts the inventory check out when it is not for the row opened in the list (another row, a closed row, another
	 * boat, or a part that has been built): the check, in the panel and in game, is always for the part in front of
	 * the player.
	 */
	private void dropStrayCheck()
	{
		if (model.gather == null)
		{
			return;
		}
		final Recommend.Row row = frontRow();
		if (row == null || !model.gather.key.equals(row.gatherKey))
		{
			gatherClick.accept(null);
		}
	}

	/** The row whose details are open in the list, or null (a stat's answer shows, or nothing is open). */
	private Recommend.Row frontRow()
	{
		final PanelModel.BoatView view = current();
		if (view == null || pinnedStat != null)
		{
			return null;
		}
		return answerSpot >= 0 ? view.spotRow(answerSpot, answerOpen) : view.roadFor(listAll).find(open.get(view.boat.slot));
	}

	/** Whether the list shows an answer (a spot's or a stat's) in place of the road. */
	private boolean answering()
	{
		return answerSpot >= 0 || pinnedStat != null;
	}

	/** Forgets what was answered: the road's open row and fold were never touched, so it comes back as it was. */
	private void resetAnswer()
	{
		pinnedStat = null;
		answerSpot = -1;
		answerOpen = null;
		outlined = null;
		returnTo = -1;
	}

	/** Puts the road back, and the sidebar where it was before the answer opened. */
	private void closeAnswer()
	{
		final int back = returnTo;
		resetAnswer();
		restoreTo = back;
		dropStrayCheck();
		relayout();
	}

	/** An answer is about to replace the road: where the sidebar is now is where "back" returns to. */
	private void openAnswer()
	{
		if (!answering())
		{
			final JViewport v = viewport();
			returnTo = v == null ? -1 : v.getViewPosition().y;
		}
		revealMode = REVEAL_ANSWER;
	}

	/** A click on a stat: what raises it fills the list, or the road comes back when it is the stat shown. */
	private void pinStat(Stats.Kind kind)
	{
		if (kind == pinnedStat)
		{
			closeAnswer();
			return;
		}
		openAnswer();
		pinnedStat = kind;
		answerSpot = -1;
		answerOpen = null;
		outlined = null;
		dropStrayCheck();
		relayout();
	}

	/** A tap on a free spot: what fits it fills the list, or the road comes back when it is the spot shown. */
	private void selectSpot(int index)
	{
		final PanelModel.BoatView view = current();
		if (view == null || !view.spotRows.containsKey(index))
		{
			return;
		}
		if (index == answerSpot)
		{
			closeAnswer();
			return;
		}
		openAnswer();
		pinnedStat = null;
		answerSpot = index;
		answerOpen = null;
		outlined = null;
		dropStrayCheck();
		relayout();
	}

	/** The eye was pressed: the drawings hide or show at once, and the new state is handed on to be stored. */
	private void toggleDrawings()
	{
		drawingsHidden = !drawingsHidden;
		relayout();
		onDrawingsToggle.accept(drawingsHidden);
	}

	/** Sets whether the drawings are hidden, from the stored setting (Swing thread). */
	void setDrawingsHidden(boolean hidden)
	{
		if (hidden != drawingsHidden)
		{
			drawingsHidden = hidden;
			relayout();
		}
	}

	/** What to do when the eye is pressed: the panel stores the new state as the "Hide boat drawings" setting. */
	void onDrawingsToggle(Consumer<Boolean> next)
	{
		onDrawingsToggle = next;
	}

	/** A click on a row of the list: it opens, or closes when it is the open one. One row is open at a time. */
	private void toggleRow(String id)
	{
		final int slot = slot();
		if (slot < 0)
		{
			return;
		}
		outlined = null;
		if (answerSpot >= 0)
		{
			answerOpen = id.equals(answerOpen) ? null : id;
			reveal(REVEAL_NEAR, answerOpen);
		}
		else if (id.equals(open.get(slot)))
		{
			open.remove(slot);
		}
		else
		{
			open.put(slot, id);
			reveal(REVEAL_NEAR, id);
		}
		dropStrayCheck();
		relayout();
	}

	/** Opens a row of the road (and brings it into view), whether or not it is open already; an answer is closed. */
	private void showRow(String id)
	{
		final int slot = slot();
		if (slot < 0)
		{
			return;
		}
		resetAnswer();
		open.put(slot, id);
		reveal(REVEAL_TOP, id);
		dropStrayCheck();
		relayout();
	}

	/**
	 * A click on a row of a stat's answer, or on a tier dot: the road comes back with that part's row on that tier open
	 * and in view; when the road has no row for the tier, the part's first row opens.
	 */
	private void openTier(String tag, int row)
	{
		final PanelModel.BoatView view = current();
		if (view == null)
		{
			return;
		}
		Recommend.Row r = view.roadFor(listAll).ofTier(tag, row);
		if (r == null)
		{
			r = view.roadFor(listAll).firstOf(tag);
		}
		if (r != null)
		{
			showRow(r.id());
		}
		else
		{
			closeAnswer();
		}
	}

	/**
	 * Selects a callout or a built spot ("U:A") or a free spot ("S:4") of the shown boat. A part: the sidebar scrolls to its
	 * first row to build, or at a level, and opens it; with nothing left to build, to its built row, which is outlined.
	 * A free spot: the list shows what fits it.
	 */
	void select(String key)
	{
		final PanelModel.BoatView view = current();
		if (view == null)
		{
			return;
		}
		if (key.startsWith("S:"))
		{
			selectSpot(Integer.parseInt(key.substring(2)));
			return;
		}
		if (!key.startsWith("U:"))
		{
			return;
		}
		final String tag = key.substring(2);
		final Recommend.Row next = view.roadFor(listAll).firstOf(tag);
		if (next != null)
		{
			showRow(next.id());
			return;
		}
		final Recommend.Row built = view.roadFor(listAll).builtOf(tag);
		if (built != null)
		{
			resetAnswer();
			outlined = built.id();
			open.remove(slot());
			builtOpen.add(slot());
			reveal(REVEAL_TOP, built.id());
			dropStrayCheck();
			relayout();
		}
	}

	/** The id of the row opened in the list (the road's, or the spot answer's), or null (the flow tests). */
	String openRowId()
	{
		return pinnedStat != null ? null : answerSpot >= 0 ? answerOpen : open.get(slot());
	}

	/** What the last pass laid out of the build list: where each row sits on the page (the tests read it). */
	BuildList.Layout listLayout()
	{
		return layout;
	}

	/** A click on the "N built" line: the built rows unfold, or fold away again, and the choice is kept for every boat. */
	private void toggleBuilt()
	{
		final int slot = slot();
		if (slot < 0 || !builtOpen.add(slot))
		{
			builtOpen.remove(slot);
			// Folding the built rows away closes a built row that was open in them.
			final PanelModel.BoatView shown = current();
			if (shown != null && shown.roadFor(listAll).builtRow(open.get(slot)) != null)
			{
				open.remove(slot);
			}
		}
		if (slot >= 0)
		{
			final boolean unfolded = builtOpen.contains(slot);
			if (listAll)
			{
				keptAll = unfolded;
			}
			else
			{
				keptSuggested = unfolded;
			}
			onBuiltToggle.accept(listAll, unfolded);
		}
		dropStrayCheck();
		relayout();
	}

	/** Whether the shown boat's built rows are unfolded (the tests read it). */
	boolean builtUnfolded()
	{
		return builtOpen.contains(slot());
	}

	/** Asks for the sidebar to be scrolled, once the page is laid out again, to a row (by its id) or to the answer. */
	private void reveal(int mode, String id)
	{
		revealMode = id == null && mode != REVEAL_ANSWER ? NO_REVEAL : mode;
		revealId = id;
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
		return new Point(Math.round(p.x / zoom - inset(getWidth())), Math.round(p.y / zoom));
	}

	/**
	 * The page's width in layout units. Every box (the tabs, the drawings, the stats, an opened row's gold frame) has its
	 * sides on x = 0 and x = width - 1; the page is laid out about one unit narrower than the view and moved right by
	 * {@link #inset}, so both sides sit the same distance from the view's edges at any width and text size.
	 */
	private int layoutWidth(int w)
	{
		return Math.max(1, Math.round(w / zoom - 1f));
	}

	/** How far right the page is moved, in layout units: half of what the boxes leave of the view's exact width. */
	private float inset(int w)
	{
		return (w / zoom - (layoutWidth(w) - 1)) / 2f;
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
			final Ink ink = configure(new Ink(g, layoutWidth(w), false, null, heights));
			final int h = render(ink);
			regions = ink.regions;
			layout = ink.layout;
			settle(ink);
			return Math.round(h * zoom);
		}
		finally
		{
			g.dispose();
		}
	}

	/**
	 * After a measuring pass: scrolls the sidebar to what was asked for (a row opened, an answer, "back"), now that the
	 * page is laid out. The scroll happens after the page has been laid out in the scroll pane; with no scroll pane
	 * nothing moves.
	 */
	private void settle(Ink ink)
	{
		final BuildList.Layout l = ink.layout;
		final JViewport port = viewport();
		final int mode = revealMode;
		final int restore = restoreTo;
		final String id = revealId;
		revealMode = NO_REVEAL;
		revealId = null;
		restoreTo = -1;
		if (l == null || port == null)
		{
			return;
		}
		if (mode == NO_REVEAL && restore < 0)
		{
			return;
		}
		final int offset = SwingUtilities.convertPoint(this, 0, 0, port.getView()).y;
		final int top;
		final int bottom;
		final boolean snap;
		if (restore >= 0)
		{
			SwingUtilities.invokeLater(() -> moveTo(port, restore));
			return;
		}
		if (mode == REVEAL_ANSWER)
		{
			top = Math.round(l.titleTop * zoom);
			bottom = Math.round(l.bottom * zoom);
			snap = true;
		}
		else
		{
			final float[] t = l.tops.get(id);
			if (t == null)
			{
				return;
			}
			top = Math.round(t[0] * zoom);
			bottom = Math.round((t[0] + t[1]) * zoom);
			snap = mode == REVEAL_TOP;
		}
		SwingUtilities.invokeLater(() -> reveal(port, offset + top, offset + bottom, snap));
	}

	/** The sidebar's view position set to {@code y} pixels, kept inside the page. */
	private void moveTo(JViewport port, int y)
	{
		// The page's own preferred height, not the viewport's size, which may still be the last page's.
		final int max = Math.max(0, port.getView().getPreferredSize().height - port.getExtentSize().height);
		port.setViewPosition(new Point(port.getViewPosition().x, Math.max(0, Math.min(y, max))));
	}

	/**
	 * Scrolls so that the span {@code top}..{@code bottom} (pixels on the page) shows: with {@code snap} its top goes near
	 * the top of the window; otherwise the page moves only when the span is not in view, and then as little as it takes
	 * (never past the span's own top).
	 */
	private void reveal(JViewport port, int top, int bottom, boolean snap)
	{
		final int margin = Math.round(4f * zoom);
		final int pos = port.getViewPosition().y;
		final int extent = port.getExtentSize().height;
		final int want;
		if (snap)
		{
			want = top - margin;
		}
		else if (top - margin < pos)
		{
			want = top - margin;
		}
		else if (bottom + margin > pos + extent)
		{
			want = Math.min(top - margin, bottom + margin - extent);
		}
		else
		{
			return;
		}
		moveTo(port, want);
	}

	/** Hands the view's state and callbacks to a pass's ink. */
	private Ink configure(Ink ink)
	{
		ink.zoom = zoom;
		ink.gridTop = getY();
		ink.gatherKey = model.gather == null ? null : model.gather.key;
		ink.gatherClick = gatherClick;
		ink.openRow = this::toggleRow;
		ink.openId = pinnedStat != null ? null : answerSpot >= 0 ? answerOpen : open.get(slot());
		ink.builtOpen = builtOpen.contains(slot());
		ink.listAll = listAll;
		ink.setListAll = this::pressListAll;
		ink.toggleBuilt = this::toggleBuilt;
		ink.pickStat = this::pinStat;
		ink.openTier = this::openTier;
		ink.selectBoat = this::selectBoat;
		ink.toggleDrawings = this::toggleDrawings;
		ink.drawingsHidden = drawingsHidden;
		ink.pinnedStat = pinnedStat;
		ink.answerSpot = answerSpot;
		ink.back = this::closeAnswer;
		ink.outlineId = outlined;
		ink.browse = browse;
		return ink;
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
		zoomed.translate(inset(getWidth()), 0);
		try
		{
			final Ink ink = configure(new Ink(zoomed, layoutWidth(getWidth()), true, hovered, heights));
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
			return emptyScreen(ink, model, w);
		}
		final PanelModel.BoatView view = current();
		final Consumer<String> select = this::select;

		int y = BoatTabs.paint(ink, model, view, drawingsHidden, 2, w);
		final Rectangle tab = ink.selectedTab;
		if (!drawingsHidden)
		{
			// The sheet: the two drawings in one frame, the legend line under it on the panel's ground.
			final int sheetTop = y;
			ink.ground("sheet", Ink.SHEET, 0, sheetTop, w - 1);
			dots(ink, sheetTop, w);
			y = BoatDrawing.paint(ink, model, view, selectedKey(view), select, 1, y + 1, w - 2) + 2;
			ink.measured("sheet", y - sheetTop);
			if (ink.paint)
			{
				ink.g.setColor(Ink.LINE);
				ink.g.setStroke(new BasicStroke(1.4f));
				ink.g.drawRect(0, sheetTop, w - 1, y - sheetTop);
				ink.g.setStroke(Ink.THIN);
			}
			y = BoatDrawing.legend(ink, 0, y + 2, w) + 3;
		}
		final int statsTop = y;
		y = StatsBox.paint(ink, model, view, statsTop, w);
		if (ink.paint && tab != null)
		{
			// The open tab joins what is under it: no line across its foot.
			ink.g.setColor(drawingsHidden ? new Color(11, 38, 72) : Ink.SHEET);
			ink.g.fillRect(tab.x + 1, tab.y + tab.height - 1, tab.width - 2, 3);
		}
		y += 2;
		// What to build next: the title and the road, on the page under the stats.
		return BuildList.paint(ink, model, view, y, w);
	}

	/** The logged-out screen's words, and the words of a logged-in account with no boat. */
	static final String LOGGED_OUT_HEAD = "Log in to see your boats";
	static final String LOGGED_OUT_BODY = "Every boat you own, what each upgrade does, and what it needs.";
	static final String NO_BOATS_HEAD = "No boats yet.";
	static final String NO_BOATS_BODY = "Buy a boat from a shipwright and it shows here with its upgrades.";

	/**
	 * The screen with no boat to show: a faint skiff with nothing built (no states, no clicks, no tips), then a bold
	 * line and a grey one, both centred. The sizes are real pixels (15 and 12) at any text size, set in layout units.
	 */
	static int emptyScreen(Ink ink, PanelModel model, int w)
	{
		final float z = ink.zoom;
		final String head = model.loggedIn ? NO_BOATS_HEAD : LOGGED_OUT_HEAD;
		final String body = model.loggedIn ? NO_BOATS_BODY : LOGGED_OUT_BODY;
		final int drawW = Math.round(w * 0.8f);
		int y = BoatDrawing.paintBlank(ink, Boat.SKIFF, (w - drawW) / 2, Math.round(10 / z), drawW);
		final Font headFont = ink.shrink(head, Ink.ui(15f / z, true, 0f), w - Math.round(16 / z));
		final int headTop = y + Math.round(12 / z);
		ink.text(head, headFont, Ink.WHITE, (w - ink.textWidth(headFont, head)) / 2, ink.baseline(headFont, headTop, 20f / z));
		final Font bodyFont = Ink.ui(12f / z, false, 0f);
		float lineTop = headTop + 22f / z;
		for (String line : ink.wrap(body, bodyFont, w - Math.round(32 / z)))
		{
			ink.text(line, bodyFont, Ink.LABEL, (w - ink.textWidth(bodyFont, line)) / 2, ink.baseline(bodyFont, Math.round(lineTop), 16f / z));
			lineTop += 16f / z;
		}
		return Math.round(lineTop + 12f / z);
	}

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

	/**
	 * What the drawing outlines: the free spot whose answer shows, the part of the row opened in the list (or of the
	 * built row outlined), "" for none.
	 */
	private String selectedKey(PanelModel.BoatView view)
	{
		if (pinnedStat != null)
		{
			return "";
		}
		if (answerSpot >= 0)
		{
			return "S:" + answerSpot;
		}
		final Recommend.Row row = view.roadFor(listAll).find(open.get(view.boat.slot));
		if (row != null && row.tag != null)
		{
			return "U:" + row.tag;
		}
		final Recommend.Row built = view.roadFor(listAll).builtRow(outlined);
		return built == null ? "" : "U:" + built.tag;
	}
}
