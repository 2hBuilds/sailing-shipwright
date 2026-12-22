package com.sailingshipwright;

import com.google.inject.Provides;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Skill;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.RuneLiteProperties;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDependency;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.banktags.BankTagsPlugin;
import net.runelite.client.plugins.banktags.BankTagsService;
import net.runelite.client.plugins.banktags.TagManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2h Sailing Shipwright: reads every boat you own from the game's varbits and tables, and shows in the sidebar what
 * each upgrade would do and what it needs. The model is rebuilt at most once a tick on the client thread and handed
 * to the panel on the Swing thread.
 */
@PluginDependency(BankTagsPlugin.class)
@PluginDescriptor(
	name = "2h Sailing Shipwright",
	internalName = "sailing-shipwright",
	description = "See what every Sailing upgrade does before you build it - speed, hitpoints, armour, cargo and the waters it opens - for every boat you own, with the materials you still need. (v" + Version.CURRENT + ")",
	tags = {"sailing", "boat", "ship", "upgrade", "shipyard", "hull", "keel", "sails", "helm", "facility", "shipwright"}
)
public class SailingShipwrightPlugin extends Plugin
{
	private static final Logger log = LoggerFactory.getLogger(SailingShipwrightPlugin.class);

	/** The sidebar button's place. */
	private static final int NAV_PRIORITY = 7;

	/** The keys versions up to 1.4.0 stored the text size under: its number, and the mark 1.3.1's move to 175 % left. */
	private static final String OLD_TEXT_SIZE = "textSize";
	private static final String OLD_TEXT_SIZE_MARK = "textSizeSetTo175";

	/** The varbits whose change means the fleet may look different. */
	private static final Set<Integer> WATCHED = watched();

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ItemManager itemManager;

	@Inject
	private SailingShipwrightConfig config;

	@Inject
	private OverlayManager overlayManager;

	/** RuneLite's own Bank Tags: the public way for a plugin to show the bank filtered to a set of items. */
	@Inject
	private BankTagsService bankTagsService;

	@Inject
	private TagManager tagManager;

	private NavigationButton navButton;
	/** The picture the sidebar button shows now; null before start-up and after shut-down. */
	private SailingShipwrightConfig.SidebarIcon shownIcon;
	private SailingShipwrightPanel panel;
	private GatherItemsOverlay itemsOverlay;
	private GatherBoxOverlay boxOverlay;

	/** Live state, client thread only. */
	private PartCatalog catalog;
	private Map<Integer, Integer> inventory = Collections.emptyMap();
	private Map<Integer, Integer> inventoryNoted = Collections.emptyMap();
	private int freeSlots = Holdings.INVENTORY_SLOTS;
	/** What is worn: a saw or a hammer there serves as one carried. */
	private Map<Integer, Integer> worn = Collections.emptyMap();
	private Map<Integer, Integer> bank = Collections.emptyMap();
	/**
	 * The one name of the bank tab that shows a lit part's materials (lower case, as Bank Tags keeps its names). One
	 * name for every part, so the plugin always knows its own tab and never takes another for it.
	 */
	static final String BANK_TAG = "sailing shipwright materials";

	/** The lit box button's key ({@link PanelModel#key}); null when none is lit. */
	private String gatherKey;
	/** The bank's window is up, as its opening and closing said. */
	private boolean bankWindowOpen;
	/** The key the bank was last filtered for while it has been open; null once it closes. */
	private String filteredFor;
	/** What the overlays draw from; null when no button is lit. */
	private volatile GatherState gatherState;
	private boolean bankSeen;
	private long bankSeenAt;
	/** The RS profile the bank copy was loaded for; null when none loaded. */
	private String bankProfile;
	/** The last model handed to the panel (read by the flow tests). */
	private PanelModel lastModel = PanelModel.LOGGED_OUT;
	/** false until the inventory has been read once since start-up or the last login (events alone miss it then). */
	private boolean inventoryRead;
	private volatile boolean dirty;

	@Provides
	SailingShipwrightConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(SailingShipwrightConfig.class);
	}

	@Override
	protected void startUp()
	{
		panel = new SailingShipwrightPanel(this::resetSettings, config,
			(key, value) -> configManager.setConfiguration(SailingShipwrightConfig.GROUP, key, value),
			key -> clientThread.invoke(() -> toggleGather(key)));
		itemsOverlay = new GatherItemsOverlay(() -> gatherState, itemManager);
		boxOverlay = new GatherBoxOverlay(client, () -> gatherState, this::bankOpen, itemManager::getImage);
		overlayManager.add(itemsOverlay);
		overlayManager.add(boxOverlay);
		tagManager.registerTag(BANK_TAG, this::isMaterial);
		shownIcon = config.sidebarIcon();
		navButton = navigationButton(shownIcon);
		clientToolbar.addNavigation(navButton);
		moveOldTextSize();
		applyTextSize();
		applyHideDrawings();
		applyListAll();
		dirty = true;
		log.info("2h Sailing Shipwright {} started on RuneLite {}", Version.CURRENT, RuneLiteProperties.getVersion());
	}

	@Override
	protected void shutDown()
	{
		if (navButton != null)
		{
			clientToolbar.removeNavigation(navButton);
			navButton = null;
		}
		shownIcon = null;
		panel = null;
		overlayManager.remove(itemsOverlay);
		overlayManager.remove(boxOverlay);
		clientThread.invoke(this::clearLiveState);
		tagManager.unregisterTag(BANK_TAG);
	}

	/** The sidebar button, with the picture {@code icon} asks for. */
	private NavigationButton navigationButton(SailingShipwrightConfig.SidebarIcon icon)
	{
		return NavigationButton.builder()
			.tooltip("2h Sailing Shipwright")
			.icon(NavIcon.create(icon))
			.priority(NAV_PRIORITY)
			.panel(panel)
			.build();
	}

	/**
	 * Shows the picture the "Sidebar icon" setting asks for (Swing thread). A button's icon cannot change, so a
	 * different picture swaps the button; the settings menu is closed first. {@link IconSwap} queues the open after
	 * the add, when the panel was showing, so our tab stays selected. Nothing is swapped when the picture would not
	 * change, and nothing happens after {@code shutDown}, which has dropped the button.
	 */
	private void applyIcon()
	{
		if (navButton == null || panel == null)
		{
			return;
		}
		final SailingShipwrightConfig.SidebarIcon wanted = config.sidebarIcon();
		if (wanted == shownIcon)
		{
			return;
		}
		final boolean wasShowing = panel.isShowing();
		panel.closeMenu();
		final NavigationButton old = navButton;
		navButton = navigationButton(wanted);
		shownIcon = wanted;
		new IconSwap<NavigationButton>(clientToolbar::removeNavigation, clientToolbar::addNavigation,
			clientToolbar::openPanel, () -> navButton, SwingUtilities::invokeLater)
			.swap(old, navButton, wasShowing);
	}

	/** "Reset to default": every setting back to its default. */
	private void resetSettings()
	{
		for (String key : new String[]{SailingShipwrightConfig.SHOW_LOCKED, SailingShipwrightConfig.HIDE_DRAWINGS,
			SailingShipwrightConfig.COUNT_INVENTORY, SailingShipwrightConfig.HIDE_QUEST_BOATS, SailingShipwrightConfig.WIKI_ON_RIGHT_CLICK,
			SailingShipwrightConfig.TEXT_SIZE, SailingShipwrightConfig.FILTER_BANK, SailingShipwrightConfig.SIDEBAR_ICON,
				SailingShipwrightConfig.LIST_ALL})
		{
			configManager.unsetConfiguration(SailingShipwrightConfig.GROUP, key);
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (WATCHED.contains(event.getVarbitId()))
		{
			dirty = true;
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		if (event.getSkill() == Skill.SAILING || event.getSkill() == Skill.CONSTRUCTION)
		{
			dirty = true;
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		final int id = event.getContainerId();
		if (id == InventoryID.INV)
		{
			readInventory(event.getItemContainer());
			dirty = true;
		}
		else if (id == InventoryID.WORN)
		{
			worn = count(event.getItemContainer());
			dirty = true;
		}
		else if (id == InventoryID.BANK)
		{
			bank = count(event.getItemContainer());
			bankSeen = true;
			bankSeenAt = System.currentTimeMillis();
			bankProfile = configManager.getRSProfileKey();
			if (bankProfile != null)
			{
				configManager.setRSProfileConfiguration(SailingShipwrightConfig.GROUP, BankMemory.KEY,
					BankMemory.encode(bankSeenAt, bank));
			}
			dirty = true;
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		final GameState state = event.getGameState();
		if (state == GameState.LOGIN_SCREEN || state == GameState.HOPPING || state == GameState.CONNECTION_LOST)
		{
			clearLiveState();
			lastModel = PanelModel.LOGGED_OUT;
			publish(PanelModel.LOGGED_OUT);
		}
		else if (state == GameState.LOGGED_IN)
		{
			dirty = true;
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (SailingShipwrightConfig.GROUP.equals(event.getGroup()))
		{
			if (SailingShipwrightConfig.TEXT_SIZE.equals(event.getKey()))
			{
				applyTextSize();
			}
			else if (SailingShipwrightConfig.HIDE_DRAWINGS.equals(event.getKey()))
			{
				applyHideDrawings();
			}
			else if (SailingShipwrightConfig.LIST_ALL.equals(event.getKey()))
			{
				applyListAll();
			}
			else if (SailingShipwrightConfig.BUILT_OPEN_SUGGESTED.equals(event.getKey())
				|| SailingShipwrightConfig.BUILT_OPEN_ALL.equals(event.getKey()))
			{
				applyBuiltKept();
			}
			else if (SailingShipwrightConfig.SIDEBAR_ICON.equals(event.getKey()))
			{
				onSwing(this::applyIcon);
			}
			dirty = true;
		}
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		loadBankCopy();
		if (!inventoryRead)
		{
			readInventory(client.getItemContainer(InventoryID.INV));
			worn = count(client.getItemContainer(InventoryID.WORN));
			dirty = true;
		}
		if (dirty)
		{
			dirty = false;
			rebuild();
		}
		syncBankFilter();
	}

	/** Builds the model and what the overlays draw from, and hands the model to the panel. Client thread. */
	private void rebuild()
	{
		if (catalog == null)
		{
			catalog = new PartCatalog(new ClientGameData(client, itemManager));
		}
		final GameData game = new ClientGameData(client, itemManager);
		final Levels levels = new Levels(client.getRealSkillLevel(Skill.SAILING), client.getRealSkillLevel(Skill.CONSTRUCTION));
		final Holdings holdings = new Holdings(bank, inventory, inventoryNoted, worn, freeSlots, bankSeen,
			bankSeenAt, config.countInventory());
		try
		{
			final PanelModel model = PanelModel.build(game, catalog, levels, holdings, config, gatherKey);
			lastModel = model;
			if (model.gather == null)
			{
				// Nothing lit, or what was lit is gone (the part was built): the check ends by itself.
				gatherKey = null;
				gatherState = null;
			}
			else
			{
				gatherState = new GatherState(model.gather.key, model.gather.part.name,
					model.materials.gather(model.gather.part, model.gather.times));
			}
			publish(model);
		}
		catch (RuntimeException e)
		{
			log.warn("could not read the boats", e);
		}
	}

	/**
	 * A click on a card's box button: lights it for that upgrade, or puts it out when it is the lit one. While it is
	 * lit the Missing box and the marks on items stay up until the main bank closes. A null key puts out whatever is lit
	 * (the panel sends it when another part, spot or boat is selected). Client thread.
	 */
	void toggleGather(String key)
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		if (key == null && gatherKey == null)
		{
			return;
		}
		if (key == null || key.equals(gatherKey))
		{
			gatherKey = null;
		}
		else
		{
			gatherKey = key;
			filteredFor = null;
		}
		rebuild();
		syncBankFilter();
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		if (event.getGroupId() == InterfaceID.BANKMAIN)
		{
			bankWindowOpen = true;
			// Once Bank Tags has set the bank up: a tab of ours left over from another session goes at once.
			clientThread.invokeLater(() ->
			{
				if (gatherState == null)
				{
					closeOurTab();
				}
			});
		}
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed event)
	{
		if (event.getGroupId() == InterfaceID.BANKMAIN)
		{
			bankWindowOpen = false;
			// Closing the bank turns the check off, so it never takes over the next opening unexpectedly.
			clientThread.invokeLater(() ->
			{
				if (gatherKey != null)
				{
					toggleGather(null);
				}
			});
		}
	}

	/**
	 * Whether the bank's window is up: its opening and closing say so, and so does the window itself (its window, not
	 * its item grid, which the worn-items view hides), which covers a bank that was open before the plugin started.
	 */
	boolean bankOpen()
	{
		if (bankWindowOpen)
		{
			return true;
		}
		final Widget window = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
		return window != null && !window.isHidden();
	}

	/**
	 * Keeps the bank in step with the lit button: when the bank opens with a button lit (or one is lit while it is
	 * open), the bank shows only that part's materials, through Bank Tags' own service; with no button lit our tab
	 * is closed if it is the one showing. It filters once per opening, so a bank tab the player clicks afterwards
	 * stays theirs.
	 */
	private void syncBankFilter()
	{
		final GatherState s = gatherState;
		if (s == null || !config.filterBank())
		{
			filteredFor = null;
			closeOurTab();
			return;
		}
		if (!bankOpen())
		{
			filteredFor = null;
			return;
		}
		if (s.key.equals(filteredFor))
		{
			return;
		}
		filteredFor = s.key;
		try
		{
			bankTagsService.openBankTag(BANK_TAG, BankTagsService.OPTION_NO_LAYOUT);
		}
		catch (RuntimeException e)
		{
			// Bank Tags is not ready: the numbers and the Missing box still work without the filter.
			log.debug("bank filter not applied", e);
		}
	}

	/**
	 * Closes our tab when it is the one the bank shows; any other tab (the player's, another plugin's) is never
	 * touched. Bank Tags remembers the last tab and reopens it with the bank, so ours can come back with no button
	 * lit - after the client was closed with a check on, say - and would show an empty bank: this runs whenever no
	 * button is lit, on every bank opening and every tick, and puts that right. Bank Tags is asked first, and the
	 * game only when the tab is ours; it closes only while the bank is open, which is what the call is for.
	 */
	private void closeOurTab()
	{
		try
		{
			if (BANK_TAG.equals(bankTagsService.getActiveTag()) && bankOpen())
			{
				bankTagsService.closeBankTag();
			}
		}
		catch (RuntimeException e)
		{
			log.debug("bank filter not removed", e);
		}
	}

	/**
	 * Whether an item is one of the lit part's materials, or a saw or hammer when the part is built with them (the
	 * bank tag's test).
	 */
	private boolean isMaterial(int itemId)
	{
		final GatherState s = gatherState;
		if (s == null)
		{
			return false;
		}
		final int item = itemManager.canonicalize(itemId);
		return s.gather.row(item) != null || !s.gather.tools.isEmpty() && Tools.is(item);
	}

	/** What the overlays draw from (read by the flow tests). */
	GatherState gatherState()
	{
		return gatherState;
	}

	/** The bank copy for this account, once its RS profile is known. */
	private void loadBankCopy()
	{
		final String profile = configManager.getRSProfileKey();
		if (profile == null || profile.equals(bankProfile))
		{
			return;
		}
		bankProfile = profile;
		final BankMemory.Copy copy = BankMemory.decode(
			configManager.getRSProfileConfiguration(SailingShipwrightConfig.GROUP, BankMemory.KEY));
		if (copy != null && !bankSeen)
		{
			bank = copy.items;
			bankSeen = true;
			bankSeenAt = copy.seenAt;
			dirty = true;
		}
	}

	private void clearLiveState()
	{
		catalog = null;
		inventory = Collections.emptyMap();
		worn = Collections.emptyMap();
		bank = Collections.emptyMap();
		bankSeen = false;
		bankSeenAt = 0;
		bankProfile = null;
		inventoryRead = false;
		inventoryNoted = Collections.emptyMap();
		freeSlots = Holdings.INVENTORY_SLOTS;
		gatherKey = null;
		gatherState = null;
		filteredFor = null;
		closeOurTab();
		bankWindowOpen = false;
		dirty = true;
	}

	/** The last model built. */
	PanelModel lastModel()
	{
		return lastModel;
	}

	/** Runs {@code task} on the Swing thread: now when already there, else queued. */
	private static void onSwing(Runnable task)
	{
		if (SwingUtilities.isEventDispatchThread())
		{
			task.run();
		}
		else
		{
			SwingUtilities.invokeLater(task);
		}
	}

	/**
	 * Moves the text size an earlier version saved, a number under the old key, to the choice of three, then drops
	 * both old keys so this happens once. A size saved after 1.3.1's move to 175 % (marked by
	 * "textSizeSetTo175") is the player's own and goes to the nearest of the three; without the mark it is only the
	 * old default RuneLite had saved for them, so they get 175 %.
	 */
	private void moveOldTextSize()
	{
		final String old = configManager.getConfiguration(SailingShipwrightConfig.GROUP, OLD_TEXT_SIZE);
		if (old == null)
		{
			return;
		}
		SailingShipwrightConfig.TextSize size = SailingShipwrightConfig.TextSize.P175;
		if ("true".equals(configManager.getConfiguration(SailingShipwrightConfig.GROUP, OLD_TEXT_SIZE_MARK)))
		{
			try
			{
				size = SailingShipwrightConfig.TextSize.nearest(Integer.parseInt(old));
			}
			catch (NumberFormatException e)
			{
				log.debug("the saved text size {} is not a number", old);
			}
		}
		configManager.setConfiguration(SailingShipwrightConfig.GROUP, SailingShipwrightConfig.TEXT_SIZE, size);
		configManager.unsetConfiguration(SailingShipwrightConfig.GROUP, OLD_TEXT_SIZE);
		configManager.unsetConfiguration(SailingShipwrightConfig.GROUP, OLD_TEXT_SIZE_MARK);
	}

	/** The "Text size" setting, handed to the panel on the Swing thread. */
	private void applyTextSize()
	{
		final SailingShipwrightPanel p = panel;
		final int percent = config.textSize().percent;
		if (p != null)
		{
			SwingUtilities.invokeLater(() -> p.setTextSize(percent));
		}
	}

	/** The "Hide boat drawings" setting, handed to the panel on the Swing thread. */
	private void applyHideDrawings()
	{
		final SailingShipwrightPanel p = panel;
		final boolean hidden = config.hideDrawings();
		if (p != null)
		{
			SwingUtilities.invokeLater(() -> p.setDrawingsHidden(hidden));
		}
	}

	/** The "Show every build" setting, handed to the panel on the Swing thread. */
	private void applyListAll()
	{
		final SailingShipwrightPanel p = panel;
		final boolean all = config.listAll();
		if (p != null)
		{
			SwingUtilities.invokeLater(() -> p.setListAll(all));
		}
	}

	/** How the "N built" line was last left, handed to the panel on the Swing thread ("Reset to default" changes it too). */
	private void applyBuiltKept()
	{
		final SailingShipwrightPanel p = panel;
		final boolean suggested = config.builtOpenSuggested();
		final boolean all = config.builtOpenAll();
		if (p != null)
		{
			SwingUtilities.invokeLater(() -> p.setBuiltKept(suggested, all));
		}
	}

	private void publish(PanelModel model)
	{
		final SailingShipwrightPanel p = panel;
		if (p != null)
		{
			SwingUtilities.invokeLater(() -> p.setModel(model));
		}
	}

	private Map<Integer, Integer> count(ItemContainer container)
	{
		if (container == null)
		{
			return Collections.emptyMap();
		}
		final int[][] idsAndQuantities = contents(container);
		return new HashMap<>(Holdings.count(new ClientGameData(client, itemManager), idsAndQuantities[0], idsAndQuantities[1]));
	}

	private static int[][] contents(ItemContainer container)
	{
		final Item[] items = container.getItems();
		final int[] ids = new int[items.length];
		final int[] quantities = new int[items.length];
		for (int i = 0; i < items.length; i++)
		{
			ids[i] = items[i].getId();
			quantities[i] = items[i].getQuantity();
		}
		return new int[][]{ids, quantities};
	}

	/** Reads the inventory: what is carried, which of it is noted, and how many slots are free. */
	private void readInventory(ItemContainer container)
	{
		inventoryRead = true;
		inventory = count(container);
		if (container == null)
		{
			inventoryNoted = Collections.emptyMap();
			freeSlots = Holdings.INVENTORY_SLOTS;
			return;
		}
		final int[][] idsAndQuantities = contents(container);
		inventoryNoted = new HashMap<>(Holdings.countNoted(new ClientGameData(client, itemManager), idsAndQuantities[0],
			idsAndQuantities[1]));
		int used = 0;
		for (int i = 0; i < idsAndQuantities[0].length; i++)
		{
			if (idsAndQuantities[0][i] >= 0 && idsAndQuantities[1][i] > 0)
			{
				used++;
			}
		}
		freeSlots = Math.max(0, Holdings.INVENTORY_SLOTS - used);
	}

	private static Set<Integer> watched()
	{
		final Set<Integer> ids = new HashSet<>();
		for (int[] list : new int[][]{BoatVarbits.OWNED, BoatVarbits.TYPE, BoatVarbits.PORT, BoatVarbits.NAME_1,
			BoatVarbits.NAME_2, BoatVarbits.NAME_3, BoatVarbits.KEEL, BoatVarbits.HULL, BoatVarbits.SAIL,
			BoatVarbits.STEERING, BoatVarbits.FLAG, BoatVarbits.BRAZIER})
		{
			for (int id : list)
			{
				ids.add(id);
			}
		}
		for (int[] slot : BoatVarbits.HOTSPOT)
		{
			for (int id : slot)
			{
				ids.add(id);
			}
		}
		ids.addAll(Arrays.asList(VarbitID.SAILING_BOARDED_BOAT, VarbitID.SAILING_LAST_PERSONAL_BOAT_BOARDED,
			VarbitID.SAILING_SIDEPANEL_SHIPYARD_MODE, VarbitID.SAILING_SIDEPANEL_BOAT_HP_MAX,
			VarbitID.SAILING_SIDEPANEL_BOAT_BASESPEED, VarbitID.SAILING_SIDEPANEL_BOAT_SPEEDCAP,
			VarbitID.SAILING_SIDEPANEL_BOAT_ACCELERATION, VarbitID.SAILING_SIDEPANEL_BOAT_SPEEDBOOST_DURATION,
			VarbitID.SAILING_SIDEPANEL_BOAT_STORMRESISTANCE, VarbitID.SAILING_SIDEPANEL_BOAT_RAPIDRESISTANCE));
		return ids;
	}
}
