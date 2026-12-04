package com.sailingshipwright;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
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
	private final JPopupMenu menu;
	private final Header header = new Header();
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

		setLayout(new BorderLayout(0, 6));
		setBackground(Ink.PANEL);
		setBorder(new EmptyBorder(PADDING, PADDING, PADDING, PADDING));
		header.setLayout(new BorderLayout());
		header.setOpaque(false);
		final JPanel pairRow = new JPanel(new BorderLayout());
		pairRow.setOpaque(false);
		pairRow.add(support.supportPair(settingsIcon()), BorderLayout.NORTH);
		header.add(pairRow, BorderLayout.EAST);
		add(header, BorderLayout.NORTH);
		add(view, BorderLayout.CENTER);
	}

	/** Shows a new model (Swing thread). */
	/** Sets the text size, in percent (Swing thread). */
	void setTextSize(int percent)
	{
		final float z = Math.max(75, Math.min(150, percent)) / 100f;
		header.scale = z / ShipwrightView.DEFAULT_ZOOM;
		header.revalidate();
		header.repaint();
		view.setZoom(z);
	}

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
				g.setColor(x % 40 == 0 ? Ink.GRID_MAJOR : Ink.GRID_MINOR);
				g.drawLine(x, 0, x, getHeight());
			}
			for (int y = 0; y < getHeight(); y += 8)
			{
				g.setColor(y % 40 == 0 ? Ink.GRID_MAJOR : Ink.GRID_MINOR);
				g.drawLine(0, y, getWidth(), y);
			}
		}
		finally
		{
			g.dispose();
		}
	}

	/** The header (CSS .hdr): the ship's-wheel mark, the name, your levels, the boats you own of your limit. */
	private static final class Header extends JPanel
	{
		private PanelModel model = PanelModel.LOGGED_OUT;
		/** The header's size against the default text size. */
		private float scale = 1f;

		@Override
		public Dimension getPreferredSize()
		{
			return new Dimension(super.getPreferredSize().width, Math.round(40 * scale));
		}

		private int levelsWidth(Ink ink, float size)
		{
			final java.awt.Font sub = Ink.ui(size, false, 0.4f);
			final java.awt.Font num = Ink.mono(size + 1, true);
			return ink.textWidth(sub, "SAILING CONSTR. ") + ink.textWidth(num, model.levels.sailing + "" + model.levels.construction) + 5;
		}

		@Override
		protected void paintComponent(Graphics graphics)
		{
			final Graphics2D g = (Graphics2D) graphics.create();
			try
			{
				g.scale(scale, scale);
				final int width = Math.round(getWidth() / scale);
				final Ink ink = new Ink(g, width, true, null);
				g.setColor(Ink.LINE);
				g.setStroke(new java.awt.BasicStroke(1.2f));
				final int cx = 12;
				final int cy = 15;
				g.drawOval(cx - 8, cy - 8, 16, 16);
				g.drawOval(cx - 3, cy - 3, 6, 6);
				for (int i = 0; i < 8; i++)
				{
					final double a = Math.PI / 4 * i;
					g.drawLine(cx + (int) Math.round(Math.cos(a) * 3), cy + (int) Math.round(Math.sin(a) * 3),
						cx + (int) Math.round(Math.cos(a) * 11), cy + (int) Math.round(Math.sin(a) * 11));
				}
				g.setStroke(Ink.THIN);
				final int right = width - 42;
				ink.fitText("2h SAILING SHIPWRIGHT", Ink.ui(15f, true, 1.2f), Ink.WHITE, 28, 16, right - 28);
				if (model.loggedIn)
				{
					final int bx = ink.textRight(model.owned + "/" + model.levels.boatLimit(), Ink.mono(14f, true), Ink.WHITE,
						width - 1, 34);
					// The levels take what is left of the line, a size smaller if they must; "BOATS" goes when it is short.
					final java.awt.Font boatsFont = Ink.ui(8.5f, false, 0.6f);
					final boolean room = levelsWidth(ink, 9f) <= bx - 1 - ink.textWidth(boatsFont, "BOATS ") - 8 - 28;
					final int boatsX = room ? ink.textRight("BOATS ", boatsFont, Ink.LABEL, bx - 1, 33) : bx;
					float size = 10.5f;
					while (size > 7f && levelsWidth(ink, size) > boatsX - 8 - 28)
					{
						size -= 0.5f;
					}
					final java.awt.Font sub = Ink.ui(size, false, 0.4f);
					final java.awt.Font num = Ink.mono(size + 1, true);
					int x = ink.text("SAILING ", sub, Ink.LABEL, 28, 33);
					x = ink.text(String.valueOf(model.levels.sailing), num, Ink.WHITE, x, 33) + 5;
					x = ink.text("CONSTR. ", sub, Ink.LABEL, x, 33);
					ink.text(String.valueOf(model.levels.construction), num, Ink.WHITE, x, 33);
				}
				g.setColor(Ink.RULE_DARK);
				g.drawLine(0, Math.round(getHeight() / scale) - 1, width, Math.round(getHeight() / scale) - 1);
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
	private void closeMenu()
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
		addSwitch(popup, SailingShipwrightConfig.MATERIALS_IN_ROWS, "Materials in every row");
		addSwitch(popup, SailingShipwrightConfig.COUNT_INVENTORY, "Count inventory");
		addSwitch(popup, SailingShipwrightConfig.HIDE_QUEST_BOATS, "Hide quest boats");
		addSwitch(popup, SailingShipwrightConfig.WIKI_ON_RIGHT_CLICK, "Right-click: Open in wiki");
		addSwitch(popup, SailingShipwrightConfig.FILTER_BANK, "Show only the materials in the bank");
		popup.addSeparator();
		popup.add(sizeMenu());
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

	/** The text sizes the menu offers, in percent; the setting itself takes any value from 75 to 150. */
	private static final int[] SIZES = {75, 90, 100, 110, 125, 140, 150};

	private boolean read(String key)
	{
		switch (key)
		{
			case SailingShipwrightConfig.SHOW_LOCKED:
				return config.showLocked();
			case SailingShipwrightConfig.MATERIALS_IN_ROWS:
				return config.materialsInRows();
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

	/** "Text size: 125 %", a submenu with one choice per size. */
	private JMenu sizeMenu()
	{
		sizeMenu = new JMenu();
		sizeMenu.setFont(FontManager.getDefaultFont().deriveFont(12f));
		final ButtonGroup group = new ButtonGroup();
		for (int size : SIZES)
		{
			final JRadioButtonMenuItem item = new JRadioButtonMenuItem(size + " %")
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
				sizeMenu.setText(sizeTitle(size));
			});
			group.add(item);
			sizes.add(item);
			sizeMenu.add(item);
		}
		return sizeMenu;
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
		final int size = config.textSize();
		sizeMenu.setText(sizeTitle(size));
		for (int i = 0; i < SIZES.length; i++)
		{
			sizes.get(i).setSelected(SIZES[i] == size);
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
