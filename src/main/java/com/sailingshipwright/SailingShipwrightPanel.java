package com.sailingshipwright;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.Box;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.SwingUtilities;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.border.EmptyBorder;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.LinkBrowser;

/**
 * The sidebar panel: one message card (a bold line and a grey line, centred) whose top row ends with the support
 * pair, and the settings menu the settings icon opens (STANDARD A4 and A5). The plugin replaces the card with its own
 * views; the pair, the menu and the type sizes stay.
 */
public class SailingShipwrightPanel extends PluginPanel
{
	/** The plugin's GitHub page, what the menu header's fourth mark opens. */
	static final String GITHUB_URL = "https://github.com/2hBuilds/sailing-shipwright";

	/** The menu's rows. */
	static final String RESET_TEXT = "Reset to default";
	static final String OK_TEXT = "OK";

	/** The panel's side padding, in px: 225 - 2 x 6 = 213, the standard content width. */
	private static final int PADDING = 6;
	/** The settings icon's size, in px. */
	private static final int ICON_SIZE = 12;
	/** A press on the settings icon this soon after the menu closed is the press that closed it, not a new open. */
	private static final long REOPEN_GUARD_NANOS = 250_000_000L;

	private final Runnable resetToDefault;
	private final SailingShipwrightConfig config;
	/** Writes one setting: its key and new value. */
	private final BiConsumer<String, Object> write;
	private final SupportLinks support;
	/** The menu's switches, by key, refreshed from the settings each time the menu opens. */
	private final Map<String, JCheckBoxMenuItem> switches = new LinkedHashMap<>();
	private final List<JRadioButtonMenuItem> sizes = new ArrayList<>();
	private JMenu sizeMenu;
	private final List<IconChoice> iconChoices = new ArrayList<>();
	private final JPopupMenu menu;
	private final Header header = new Header();
	/** The strip the support pair sits in, moved so the icons stay level with the title's first line. */
	private final JPanel pairRow = new JPanel(new BorderLayout());
	private final ShipwrightView view;
	private long closedAtNanos = System.nanoTime() - 2 * REOPEN_GUARD_NANOS;

	/**
	 * @param resetToDefault what "Reset to default" does: puts the plugin's settings back to their defaults
	 * @param config the settings, read when the menu opens
	 * @param write writes one setting (key, value) through the config manager
	 */
	/**
	 * @param gatherClick what a click on a card's box button does, given the button's key; the view also sends null,
	 *                    "put out whatever is lit", when another part, spot or boat is selected
	 */
	SailingShipwrightPanel(Runnable resetToDefault, SailingShipwrightConfig config, BiConsumer<String, Object> write,
		Consumer<String> gatherClick)
	{
		super();
		this.config = config;
		this.write = write;
		this.resetToDefault = resetToDefault;
		this.support = new SupportLinks("2h Sailing Shipwright", Version.CURRENT, GITHUB_URL, LinkBrowser::browse, this::closeMenu);
		this.menu = buildMenu();
		this.view = new ShipwrightView(LinkBrowser::browse, gatherClick);
		view.setDrawingsHidden(config.hideDrawings());
		view.onDrawingsToggle(hidden -> write.accept(SailingShipwrightConfig.HIDE_DRAWINGS, hidden));
		view.setBuiltKept(config.builtOpenSuggested(), config.builtOpenAll());
		view.onBuiltToggle((all, unfolded) -> write.accept(
			all ? SailingShipwrightConfig.BUILT_OPEN_ALL : SailingShipwrightConfig.BUILT_OPEN_SUGGESTED, unfolded));
		view.setListAll(config.listAll());
		view.onListAllToggle(all -> write.accept(SailingShipwrightConfig.LIST_ALL, all));

		setLayout(new BorderLayout(0, 6));
		setBackground(Ink.PANEL);
		setBorder(new EmptyBorder(PADDING, PADDING, PADDING, PADDING));
		header.setLayout(new BorderLayout());
		header.setOpaque(false);
		pairRow.setOpaque(false);
		pairRow.add(support.supportPair(settingsIcon()), BorderLayout.NORTH);
		header.add(pairRow, BorderLayout.EAST);
		add(header, BorderLayout.NORTH);
		add(view, BorderLayout.CENTER);
		placePair();
	}

	/** Puts the support pair where the header's design has it: its top level with the title, its right edge on the header's inset. */
	private void placePair()
	{
		pairRow.setBorder(new EmptyBorder(header.pairTop(), 0, 0, header.inset()));
	}

	/** Sets the text size, in percent (Swing thread). */
	void setTextSize(int percent)
	{
		final float z = percent / 100f;
		header.zoom = z;
		placePair();
		header.revalidate();
		header.repaint();
		view.setZoom(z);
	}

	/** Hides or shows the boat's drawings, from the stored setting (Swing thread). */
	void setDrawingsHidden(boolean hidden)
	{
		view.setDrawingsHidden(hidden);
	}

	/** Shows the whole list or only the suggestions, from the stored setting (Swing thread). */
	void setListAll(boolean all)
	{
		view.setListAll(all);
	}

	/** Folds or opens the built rows as they were last left in each mode, from the stored settings (Swing thread). */
	void setBuiltKept(boolean suggested, boolean all)
	{
		view.setBuiltKept(suggested, all);
	}

	/** Shows a new model (Swing thread). */
	void setModel(PanelModel model)
	{
		header.model = model;
		header.repaint();
		view.setModel(model);
	}

	/** The view, for the off-client renders. */
	ShipwrightView view()
	{
		return view;
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		super.paintComponent(graphics);
		final Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			g.setColor(Ink.PANEL);
			g.fillRect(0, 0, getWidth(), getHeight());
			for (int x = 0; x < getWidth(); x += 8)
			{
				g.setColor(x % Ink.GRID_SQUARE == 0 ? Ink.GRID_MAJOR : Ink.GRID_MINOR);
				g.drawLine(x, 0, x, getHeight());
			}
			for (int y = 0; y < getHeight(); y += 8)
			{
				g.setColor(y % Ink.GRID_SQUARE == 0 ? Ink.GRID_MAJOR : Ink.GRID_MINOR);
				g.drawLine(0, y, getWidth(), y);
			}
		}
		finally
		{
			g.dispose();
		}
	}

	/** The header (CSS .hdr): the ship's-wheel mark, the name, your levels, the boats you own of your limit. */
	static final class Header extends JPanel
	{
		/** When set, the next paint keeps what it wrote in {@link #lastInk} (the tests read the header's texts there). */
		boolean record;
		Ink lastInk;

		private PanelModel model = PanelModel.LOGGED_OUT;
		/** The text size as a zoom (1.75 = 175 %); the header is drawn in real pixels, its sizes following it. */
		private float zoom = ShipwrightView.DEFAULT_ZOOM;

		/** The title's two lines. */
		static final String TITLE_TOP = "2h SAILING";
		static final String TITLE_BOTTOM = "SHIPWRIGHT";
		/** The family's "2h" colour (the kit's STANDARD.md: the title's "2h" in RuneLite's brand orange, the rest white). */
		static final java.awt.Color BRAND = net.runelite.client.ui.ColorScheme.BRAND_ORANGE;

		/** Draws a line of the title: its "2h" in {@link #BRAND}, the rest white. */
		private static void title(Ink ink, String line, java.awt.Font f, int x, int y)
		{
			if (line.startsWith("2h"))
			{
				final int after = ink.text("2h", f, BRAND, x, y);
				ink.text(line.substring(2), f, Ink.WHITE, after, y);
			}
			else
			{
				ink.text(line, f, Ink.WHITE, x, y);
			}
		}

		/**
		 * The header is laid out in pixels as they are at 175 % text ({@link #REF_ZOOM}, measured from the panel's edge)
		 * and every size and step follows the text size from there.
		 */
		private static final float REF_ZOOM = 1.75f;
		/** The panel's own padding the header sits inside, in px. */
		private static final int PAD = 6;
		/** The type, in px at 175 %: the title, the stats' words and their numbers; nothing is drawn under {@link #MIN_PX}. */
		private static final float TITLE_SIZE = 15f;
		private static final float TITLE_TRACK = 1.2f;
		private static final float LABEL_SIZE = 10.5f;
		private static final float NUMBER_SIZE = 12f;
		private static final float MIN_PX = 7f;
		/** Where things sit, in px from the panel's top edge at 175 %: the title's two baselines, the wheel, the rule, the stats. */
		private static final float TITLE_BASE_1 = 22f;
		private static final float TITLE_BASE_2 = 39f;
		private static final float WHEEL_CENTRE_Y = 26f;
		private static final float WHEEL_RADIUS = 14f;
		private static final float ICON_TOP = 11f;
		private static final float RULE_Y = 50f;
		private static final float STATS_BASE = 66f;
		private static final float STATS_BOTTOM = 72f;
		private static final float OUT_BOTTOM = 52f;
		/** The gap between the two levels, and the step to a line of its own for the boats, in px at 175 %. */
		private static final float LEVELS_GAP = 10f;
		private static final float OWN_LINE = 16f;

		private float f()
		{
			return zoom / REF_ZOOM;
		}

		/** The distance of the content from the header's own edges: 8 px from the panel's edge at 175 %, never under 2. */
		int inset()
		{
			return Math.max(2, Math.round(8 * f()) - PAD);
		}

		/** A y measured from the panel's top edge at 175 %, as a y in the header at this text size. */
		private float y(float mock)
		{
			return (mock - PAD) * f();
		}

		/** What the icons' strip needs above them so their top is level with the title's first line, in px. */
		int pairTop()
		{
			return Math.max(0, Math.round(y(ICON_TOP)) - 2);
		}

		private Ink measuring()
		{
			final java.awt.image.BufferedImage scratch = new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB);
			return new Ink(scratch.createGraphics(), 1, false, null);
		}

		private java.awt.Font labelFont()
		{
			return Ink.ui(Math.max(MIN_PX, LABEL_SIZE * f()), false, 0.4f * f());
		}

		private java.awt.Font numberFont()
		{
			return Ink.ui(Math.max(MIN_PX, NUMBER_SIZE * f()), true, 0f);
		}

		private String boatsText()
		{
			return model.owned + "/" + model.levels.boatLimit();
		}

		/** The two levels' width on the stats row, with the gap between them. */
		private int levelsWidth(Ink ink)
		{
			final java.awt.Font label = labelFont();
			final java.awt.Font number = numberFont();
			return ink.textWidth(label, "SAILING ") + ink.textWidth(number, String.valueOf(model.levels.sailing))
				+ Math.round(LEVELS_GAP * f()) + ink.textWidth(label, "CONSTR. ")
				+ ink.textWidth(number, String.valueOf(model.levels.construction));
		}

		private int boatsWidth(Ink ink)
		{
			return ink.textWidth(labelFont(), "BOATS ") + ink.textWidth(numberFont(), boatsText());
		}

		/** Whether the boats go on a line of their own at a header {@code px} wide: the levels and the boats do not fit one row. */
		boolean boatsOnOwnLine(int px)
		{
			if (!model.loggedIn)
			{
				return false;
			}
			final Ink ink = measuring();
			try
			{
				return levelsWidth(ink) + LEVELS_GAP * f() + boatsWidth(ink) > px - 2 * inset();
			}
			finally
			{
				ink.g.dispose();
			}
		}

		@Override
		public Dimension getPreferredSize()
		{
			final int px = getWidth() > 0 ? getWidth() : 213;
			final Dimension base = super.getPreferredSize();
			if (!model.loggedIn)
			{
				return new Dimension(base.width, Math.round(y(OUT_BOTTOM)));
			}
			return new Dimension(base.width, Math.round(y(STATS_BOTTOM)) + (boatsOnOwnLine(px) ? Math.round(OWN_LINE * f()) : 0));
		}

		/** What the support pair at the right takes of the title's line, in px. */
		private int pairWidth()
		{
			final java.awt.Component pair = getComponentCount() > 0 ? getComponent(0) : null;
			return pair == null ? 42 : pair.getPreferredSize().width;
		}

		/** The ship's wheel, as the design draws it: two rings, eight spokes with a handle at each end. */
		private static void wheel(Graphics2D g, double cx, double cy, double r)
		{
			g.setColor(Ink.LINE);
			g.setStroke(new java.awt.BasicStroke(Math.max(1f, (float) (r * 0.13))));
			g.draw(new java.awt.geom.Ellipse2D.Double(cx - r * 0.72, cy - r * 0.72, r * 1.44, r * 1.44));
			g.draw(new java.awt.geom.Ellipse2D.Double(cx - r * 0.22, cy - r * 0.22, r * 0.44, r * 0.44));
			for (int i = 0; i < 8; i++)
			{
				final double a = Math.PI / 4 * i;
				g.draw(new java.awt.geom.Line2D.Double(cx + Math.cos(a) * r * 0.22, cy + Math.sin(a) * r * 0.22,
					cx + Math.cos(a) * r, cy + Math.sin(a) * r));
				final double hx = cx + Math.cos(a) * r;
				final double hy = cy + Math.sin(a) * r;
				g.fill(new java.awt.geom.Ellipse2D.Double(hx - r * 0.09, hy - r * 0.09, r * 0.18, r * 0.18));
			}
			g.setStroke(Ink.THIN);
		}

		@Override
		protected void paintComponent(Graphics graphics)
		{
			final Graphics2D g = (Graphics2D) graphics.create();
			try
			{
				final float f = f();
				final int width = getWidth();
				final Ink ink = new Ink(g, width, true, null);
				if (record)
				{
					ink.spoken = new java.util.ArrayList<>();
					ink.fonts = new java.util.ArrayList<>();
					ink.starts = new java.util.ArrayList<>();
					ink.baselines = new java.util.ArrayList<>();
					ink.inks = new java.util.ArrayList<>();
					lastInk = ink;
				}
				final int inset = inset();
				// The wheel, centred on the two title lines; the title beside it on two lines.
				final double radius = WHEEL_RADIUS * f;
				wheel(g, inset + radius, y(WHEEL_CENTRE_Y), radius);
				final int titleX = inset + Math.round(36 * f);
				final java.awt.Font titleFont = Ink.ui(Math.max(MIN_PX, TITLE_SIZE * f), true, TITLE_TRACK * f);
				final java.awt.Font top = ink.shrink(TITLE_TOP, titleFont, width - pairWidth() - 4 - titleX);
				final java.awt.Font bottom = ink.shrink(TITLE_BOTTOM, titleFont, width - inset - titleX);
				final java.awt.Font both = top.getSize2D() < bottom.getSize2D() ? top : bottom;
				title(ink, TITLE_TOP, both, titleX, Math.round(y(TITLE_BASE_1)));
				ink.text(TITLE_BOTTOM, both, Ink.WHITE, titleX, Math.round(y(TITLE_BASE_2)));
				// The rule under the title, from one inset to the other.
				final int rule = Math.round(y(RULE_Y));
				g.setColor(Ink.RULE);
				g.fillRect(inset, rule, width - 2 * inset, 1);
				if (model.loggedIn)
				{
					// One row: the levels from the left, the boats right-aligned; the boats take a line of their own when they do not fit.
					final java.awt.Font label = labelFont();
					final java.awt.Font number = numberFont();
					final int base = Math.round(y(STATS_BASE));
					final int boatsBase = boatsOnOwnLine(width) ? base + Math.round(OWN_LINE * f) : base;
					int x = ink.text("SAILING ", label, Ink.LABEL, inset, base);
					x = ink.text(String.valueOf(model.levels.sailing), number, Ink.WHITE, x, base) + Math.round(LEVELS_GAP * f);
					x = ink.text("CONSTR. ", label, Ink.LABEL, x, base);
					ink.text(String.valueOf(model.levels.construction), number, Ink.WHITE, x, base);
					final int bx = ink.textRight(boatsText(), number, Ink.WHITE, width - inset, boatsBase);
					ink.textRight("BOATS ", label, Ink.LABEL, bx, boatsBase);
				}
			}
			finally
			{
				g.dispose();
			}
		}
	}

	/** The settings icon: grey at rest, orange under the mouse; a press opens the menu under it. */
	private JLabel settingsIcon()
	{
		final JLabel[] self = new JLabel[1];
		self[0] = SupportLinks.namedIconButton(GearGlyph.icon(ICON_SIZE, ColorScheme.LIGHT_GRAY_COLOR),
			GearGlyph.icon(ICON_SIZE, ColorScheme.BRAND_ORANGE), SupportLinks.SETTINGS_TIP, () -> openMenu(self[0]));
		self[0].setBorder(SupportLinks.iconBorder());
		return self[0];
	}

	/** Opens the menu under {@code anchor}; the press that closed it a moment ago opens nothing, so the icon toggles. */
	private void openMenu(JLabel anchor)
	{
		if (!anchor.isShowing() || System.nanoTime() - closedAtNanos < REOPEN_GUARD_NANOS)
		{
			return;
		}
		menu.show(anchor, 0, anchor.getHeight());
	}

	/** The settings menu as it opens (the off-client renders). */
	JPopupMenu settingsMenu()
	{
		refreshMenu();
		return menu;
	}

	/** Takes the menu down: OK, a link press, or the reset. */
	void closeMenu()
	{
		menu.setVisible(false);
	}

	/** The settings menu: the header, a rule, then the OK row. */
	private JPopupMenu buildMenu()
	{
		final JPopupMenu popup = new JPopupMenu();
		popup.setBorder(new EmptyBorder(5, 5, 5, 5));
		popup.add(support.header());
		popup.addSeparator();
		addSwitch(popup, SailingShipwrightConfig.SHOW_LOCKED, "Show locked upgrades");
		addSwitch(popup, SailingShipwrightConfig.HIDE_DRAWINGS, "Hide boat drawings");
		addSwitch(popup, SailingShipwrightConfig.LIST_ALL, "Show every build");
		addSwitch(popup, SailingShipwrightConfig.COUNT_INVENTORY, "Count inventory");
		addSwitch(popup, SailingShipwrightConfig.HIDE_QUEST_BOATS, "Hide quest boats");
		addSwitch(popup, SailingShipwrightConfig.WIKI_ON_RIGHT_CLICK, "Right-click: Open in wiki");
		addSwitch(popup, SailingShipwrightConfig.FILTER_BANK, "Show only the materials in the bank");
		popup.addSeparator();
		popup.add(sizeMenu());
		popup.add(iconMenu());
		popup.addSeparator();
		popup.add(okRow());
		popup.addPopupMenuListener(new PopupMenuListener()
		{
			@Override
			public void popupMenuWillBecomeVisible(PopupMenuEvent e)
			{
				refreshMenu();
			}

			@Override
			public void popupMenuWillBecomeInvisible(PopupMenuEvent e)
			{
				closedAtNanos = System.nanoTime();
			}

			@Override
			public void popupMenuCanceled(PopupMenuEvent e)
			{
				closedAtNanos = System.nanoTime();
			}
		});
		return popup;
	}

	private boolean read(String key)
	{
		switch (key)
		{
			case SailingShipwrightConfig.SHOW_LOCKED:
				return config.showLocked();
			case SailingShipwrightConfig.HIDE_DRAWINGS:
				return config.hideDrawings();
			case SailingShipwrightConfig.LIST_ALL:
				return config.listAll();
			case SailingShipwrightConfig.COUNT_INVENTORY:
				return config.countInventory();
			case SailingShipwrightConfig.HIDE_QUEST_BOATS:
				return config.hideQuestBoats();
			case SailingShipwrightConfig.FILTER_BANK:
				return config.filterBank();
			default:
				return config.wikiOnRightClick();
		}
	}

	/** A switch: a check item that takes the mouse release itself, so a click flips it and the menu stays open. */
	private void addSwitch(JPopupMenu popup, String key, String name)
	{
		final JCheckBoxMenuItem item = new JCheckBoxMenuItem(name)
		{
			@Override
			protected void processMouseEvent(MouseEvent e)
			{
				if (!takeRelease(this, e))
				{
					super.processMouseEvent(e);
				}
			}
		};
		item.setFont(FontManager.getDefaultFont().deriveFont(12f));
		item.addActionListener(e -> write.accept(key, item.isSelected()));
		switches.put(key, item);
		popup.add(item);
	}

	/** "Text size: 175 %", a submenu with one choice per size. */
	private JMenu sizeMenu()
	{
		sizeMenu = new JMenu();
		sizeMenu.setFont(FontManager.getDefaultFont().deriveFont(12f));
		final ButtonGroup group = new ButtonGroup();
		for (SailingShipwrightConfig.TextSize size : SailingShipwrightConfig.TextSize.values())
		{
			final JRadioButtonMenuItem item = new JRadioButtonMenuItem(size.percent + " %")
			{
				@Override
				protected void processMouseEvent(MouseEvent e)
				{
					if (!takeRelease(this, e))
					{
						super.processMouseEvent(e);
					}
				}
			};
			item.setFont(FontManager.getDefaultFont().deriveFont(12f));
			item.addActionListener(e ->
			{
				write.accept(SailingShipwrightConfig.TEXT_SIZE, size);
				sizeMenu.setText(sizeTitle(size.percent));
			});
			group.add(item);
			sizes.add(item);
			sizeMenu.add(item);
		}
		return sizeMenu;
	}

	/**
	 * The "Sidebar icon" submenu, in the face of the text size one: a radio item per picture, each showing its own icon
	 * at the right end of the row, writing the same setting the plugin's page does.
	 */
	private JMenu iconMenu()
	{
		final JMenu menu = new JMenu("Sidebar icon");
		menu.setFont(FontManager.getDefaultFont().deriveFont(12f));
		final ButtonGroup group = new ButtonGroup();
		for (SailingShipwrightConfig.SidebarIcon icon : SailingShipwrightConfig.SidebarIcon.values())
		{
			final IconChoice item = new IconChoice(icon.toString(), NavIcon.create(icon));
			item.setFont(FontManager.getDefaultFont().deriveFont(12f));
			item.addActionListener(e -> write.accept(SailingShipwrightConfig.SIDEBAR_ICON, icon));
			group.add(item);
			iconChoices.add(item);
			menu.add(item);
		}
		return menu;
	}

	/** A radio item with its picture at the right end of the row; a pick keeps the menu and submenu open. */
	static final class IconChoice extends JRadioButtonMenuItem
	{
		/** The picture at the row's right end. */
		final BufferedImage picture;

		IconChoice(String text, BufferedImage picture)
		{
			super(text);
			this.picture = picture;
		}

		@Override
		public Dimension getPreferredSize()
		{
			final Dimension size = super.getPreferredSize();
			return new Dimension(size.width + 8 + NavIcon.SIZE, size.height);
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			super.paintComponent(g);
			g.drawImage(picture, getWidth() - getInsets().right - NavIcon.SIZE, (getHeight() - NavIcon.SIZE) / 2, null);
		}

		@Override
		protected void processMouseEvent(MouseEvent e)
		{
			if (!takeRelease(this, e))
			{
				super.processMouseEvent(e);
			}
		}
	}

	private static String sizeTitle(int percent)
	{
		return "Text size: " + percent + " %";
	}

	/** Every switch and the size submenu shown as the settings stand now. */
	private void refreshMenu()
	{
		for (Map.Entry<String, JCheckBoxMenuItem> e : switches.entrySet())
		{
			e.getValue().setSelected(read(e.getKey()));
		}
		final SailingShipwrightConfig.TextSize size = config.textSize();
		sizeMenu.setText(sizeTitle(size.percent));
		for (int i = 0; i < sizes.size(); i++)
		{
			sizes.get(i).setSelected(SailingShipwrightConfig.TextSize.values()[i] == size);
		}
		final SailingShipwrightConfig.SidebarIcon icon = config.sidebarIcon();
		for (int i = 0; i < iconChoices.size(); i++)
		{
			iconChoices.get(i).setSelected(SailingShipwrightConfig.SidebarIcon.values()[i] == icon);
		}
	}

	/** Takes a left release inside {@code item} over: clicks it and keeps Swing from closing the menu. */
	private static boolean takeRelease(JMenuItem item, MouseEvent e)
	{
		if (e.getID() != MouseEvent.MOUSE_RELEASED || !SwingUtilities.isLeftMouseButton(e) || !item.contains(e.getPoint()))
		{
			return false;
		}
		item.doClick(0);
		// The click leaves the item un-armed; arming it again keeps its hover highlight while the mouse stays on it.
		item.getModel().setArmed(true);
		e.consume();
		return true;
	}

	/** The menu's last row: "Reset to default" at its left, "OK" at its right. */
	private JPanel okRow()
	{
		final JPanel row = new JPanel();
		row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
		row.setOpaque(false);
		row.setBorder(new EmptyBorder(2, 6, 2, 6));
		final JButton reset = button(RESET_TEXT);
		reset.addActionListener(e ->
		{
			resetToDefault.run();
			refreshMenu();
		});
		final JButton ok = button(OK_TEXT);
		ok.addActionListener(e -> closeMenu());
		row.add(reset);
		row.add(Box.createHorizontalGlue());
		row.add(ok);
		return row;
	}

	/** A small button in the menu's 12 px type, no wider than its word. */
	private static JButton button(String text)
	{
		final JButton button = new JButton(text);
		button.setFont(FontManager.getDefaultFont().deriveFont(12f));
		button.setFocusable(false);
		button.setMaximumSize(button.getPreferredSize());
		return button;
	}
}
