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
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.RuneLiteProperties;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2h Sailing Shipwright: reads every boat you own from the game's varbits and tables, and shows in the sidebar what
 * each upgrade would do and what it needs. The model is rebuilt at most once a tick on the client thread and handed
 * to the panel on the Swing thread.
 */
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

	private NavigationButton navButton;
	private SailingShipwrightPanel panel;

	/** Live state, client thread only. */
	private PartCatalog catalog;
	private Map<Integer, Integer> inventory = Collections.emptyMap();
	private Map<Integer, Integer> bank = Collections.emptyMap();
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
			(key, value) -> configManager.setConfiguration(SailingShipwrightConfig.GROUP, key, value));
		navButton = NavigationButton.builder()
			.tooltip("2h Sailing Shipwright")
			.icon(NavIcon.create())
			.priority(NAV_PRIORITY)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);
		applyTextSize();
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
		panel = null;
		clientThread.invoke(this::clearLiveState);
	}

	/** "Reset to default": every setting back to its default. */
	private void resetSettings()
	{
		for (String key : new String[]{SailingShipwrightConfig.SHOW_LOCKED, SailingShipwrightConfig.MATERIALS_IN_ROWS,
			SailingShipwrightConfig.COUNT_INVENTORY, SailingShipwrightConfig.HIDE_QUEST_BOATS, SailingShipwrightConfig.WIKI_ON_RIGHT_CLICK,
			SailingShipwrightConfig.TEXT_SIZE})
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
			inventoryRead = true;
			inventory = count(event.getItemContainer());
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
			inventoryRead = true;
			inventory = count(client.getItemContainer(InventoryID.INV));
			dirty = true;
		}
		if (!dirty)
		{
			return;
		}
		dirty = false;
		if (catalog == null)
		{
			catalog = new PartCatalog(new ClientGameData(client, itemManager));
		}
		final GameData game = new ClientGameData(client, itemManager);
		final Levels levels = new Levels(client.getRealSkillLevel(Skill.SAILING), client.getRealSkillLevel(Skill.CONSTRUCTION));
		final Holdings holdings = new Holdings(bank, inventory, bankSeen, bankSeenAt, config.countInventory());
		try
		{
			final PanelModel model = PanelModel.build(game, catalog, levels, holdings, config);
			lastModel = model;
			publish(model);
		}
		catch (RuntimeException e)
		{
			log.warn("could not read the boats", e);
		}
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
		bank = Collections.emptyMap();
		bankSeen = false;
		bankSeenAt = 0;
		bankProfile = null;
		inventoryRead = false;
		dirty = true;
	}

	/** The last model built. */
	PanelModel lastModel()
	{
		return lastModel;
	}

	/** The "Text size" setting, handed to the panel on the Swing thread. */
	private void applyTextSize()
	{
		final SailingShipwrightPanel p = panel;
		final int percent = config.textSize();
		if (p != null)
		{
			SwingUtilities.invokeLater(() -> p.setTextSize(percent));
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
		final Item[] items = container.getItems();
		final int[] ids = new int[items.length];
		final int[] quantities = new int[items.length];
		for (int i = 0; i < items.length; i++)
		{
			ids[i] = items[i].getId();
			quantities[i] = items[i].getQuantity();
		}
		return new HashMap<>(Holdings.count(new ClientGameData(client, itemManager), ids, quantities));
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
