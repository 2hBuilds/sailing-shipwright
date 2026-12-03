package com.sailingshipwright;

import com.google.inject.Guice;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Skill;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.DBTableID.SailingBoat;
import net.runelite.api.gameval.DBTableID.SailingBoatHotspot;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ClientToolbar;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;

/**
 * The real plugin class driven through its event handlers, the game's answers coming from the example account
 * (FakeGameData): what a player's session does - log in, tick, open the bank, log out and back in, change a
 * facility, lose a boat - and what the panel is then given.
 */
public class GameFlowTest
{
	private FakeGameData game;
	private Client client;
	private SailingShipwrightPlugin plugin;
	private final Map<String, String> profile = new HashMap<>();
	private ItemContainer inventory;

	@Before
	public void setUp()
	{
		game = FakeGameData.exampleAccount();
		client = Mockito.mock(Client.class);
		Mockito.when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		Mockito.when(client.getVarbitValue(anyInt())).thenAnswer(c -> game.varbit(c.getArgument(0)));
		Mockito.when(client.getDBRowsByValue(anyInt(), anyInt(), anyInt(), any()))
			.thenAnswer(c -> game.rowsByValue(c.getArgument(0), c.getArgument(1), c.getArgument(2), c.getArgument(3)));
		Mockito.when(client.getDBTableField(anyInt(), anyInt(), anyInt()))
			.thenAnswer(c -> game.field(c.getArgument(0), c.getArgument(1), c.getArgument(2)));
		Mockito.when(client.getRealSkillLevel(Skill.SAILING)).thenReturn(70);
		Mockito.when(client.getRealSkillLevel(Skill.CONSTRUCTION)).thenReturn(65);
		Mockito.when(client.getItemContainer(InventoryID.INV)).thenAnswer(c -> inventory);

		final ItemManager items = Mockito.mock(ItemManager.class);
		Mockito.when(items.getItemComposition(anyInt())).thenAnswer(c ->
		{
			final ItemComposition ic = Mockito.mock(ItemComposition.class);
			Mockito.when(ic.getName()).thenReturn(game.itemName(c.getArgument(0)));
			return ic;
		});
		Mockito.when(items.canonicalize(anyInt())).thenAnswer(c -> game.canonical(c.getArgument(0)));

		final ConfigManager config = Mockito.mock(ConfigManager.class);
		Mockito.when(config.getRSProfileKey()).thenReturn("rsprofile.test");
		Mockito.doAnswer(c ->
		{
			profile.put(c.getArgument(1), String.valueOf((Object) c.getArgument(2)));
			return null;
		}).when(config).setRSProfileConfiguration(anyString(), anyString(), any());
		Mockito.when(config.getRSProfileConfiguration(anyString(), anyString())).thenAnswer(c -> profile.get(c.getArgument(1)));

		final ClientThread clientThread = Mockito.mock(ClientThread.class);
		Mockito.doAnswer(c ->
		{
			((Runnable) c.getArgument(0)).run();
			return null;
		}).when(clientThread).invoke(any(Runnable.class));

		plugin = new SailingShipwrightPlugin();
		Guice.createInjector(binder ->
		{
			binder.bind(ClientToolbar.class).toInstance(Mockito.mock(ClientToolbar.class));
			binder.bind(ConfigManager.class).toInstance(config);
			binder.bind(Client.class).toInstance(client);
			binder.bind(ClientThread.class).toInstance(clientThread);
			binder.bind(ItemManager.class).toInstance(items);
			binder.bind(SailingShipwrightConfig.class).toInstance(new SailingShipwrightConfig()
			{
			});
		}).injectMembers(plugin);
		plugin.startUp();
	}

	private void state(GameState s)
	{
		Mockito.when(client.getGameState()).thenReturn(s);
		final GameStateChanged e = new GameStateChanged();
		e.setGameState(s);
		plugin.onGameStateChanged(e);
	}

	private void varbit(int id, int value)
	{
		game.varbits.put(id, value);
		final VarbitChanged e = new VarbitChanged();
		e.setVarbitId(id);
		e.setValue(value);
		plugin.onVarbitChanged(e);
	}

	private PanelModel tick()
	{
		plugin.onGameTick(new GameTick());
		return plugin.lastModel();
	}

	private static ItemContainer container(int... idQty)
	{
		final Item[] items = new Item[idQty.length / 2];
		for (int i = 0; i < items.length; i++)
		{
			items[i] = new Item(idQty[2 * i], idQty[2 * i + 1]);
		}
		final ItemContainer c = Mockito.mock(ItemContainer.class);
		Mockito.when(c.getItems()).thenReturn(items);
		return c;
	}

	private static PanelModel.BoatView boat(PanelModel m, int type)
	{
		return m.boats.stream().filter(v -> v.boat.type == type).findFirst().orElseThrow(AssertionError::new);
	}

	@Test
	public void loginAndOneTickShowEveryBoatWithNoBoarding()
	{
		state(GameState.LOGGED_IN);
		final PanelModel m = tick();
		assertTrue(m.loggedIn);
		assertEquals(3, m.boats.size());
		assertEquals("Salty Sea Dog", m.boats.get(0).boat.name);
		assertEquals("Swift Tern", m.boats.get(1).boat.name);
		assertEquals("Driftwood", m.boats.get(2).boat.name);
		assertEquals("aboard now", m.boats.get(0).boat.location);
		assertEquals("The Pandemonium", m.boats.get(1).boat.location);
		assertEquals(0, m.defaultIndex);
		assertEquals(6, m.boats.get(0).readyCount());
		assertEquals(2, m.boats.get(1).readyCount());
		assertEquals(4, m.boats.get(2).readyCount());
	}

	@Test
	public void theBankIsKeptAcrossLogoutAndLogin()
	{
		state(GameState.LOGGED_IN);
		tick();
		assertFalse("before the bank is opened", tick().materials.holdings().bankSeen);
		plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.BANK,
			container(FakeGameData.ADAMANTITE_NAILS, 420, FakeGameData.CAMPHOR_PLANK_NOTED, 30)));
		PanelModel m = tick();
		assertTrue(m.materials.holdings().bankSeen);
		assertEquals(420, m.materials.holdings().have(FakeGameData.ADAMANTITE_NAILS));
		assertEquals("a noted plank counts as the plank", 30, m.materials.holdings().have(FakeGameData.CAMPHOR_PLANK));

		state(GameState.LOGIN_SCREEN);
		assertFalse(plugin.lastModel().loggedIn);
		state(GameState.LOGGED_IN);
		m = tick();
		assertTrue("the bank copy comes back from the profile", m.materials.holdings().bankSeen);
		assertEquals(420, m.materials.holdings().have(FakeGameData.ADAMANTITE_NAILS));
	}

	@Test
	public void theInventoryCountsWithoutWaitingForAChange()
	{
		inventory = container(FakeGameData.ADAMANTITE_NAILS, 30);
		state(GameState.LOGGED_IN);
		final PanelModel m = tick();
		assertEquals(30, m.materials.holdings().have(FakeGameData.ADAMANTITE_NAILS));
	}

	@Test
	public void buildingAFacilityChangesItsSpot()
	{
		state(GameState.LOGGED_IN);
		assertTrue(boat(tick(), Boat.SLOOP).boat.hotspots.get(9).free());
		final int spotRow = Rows.ints(game.field(SailingBoat.Row.SAILING_BOAT_SLOOP, SailingBoat.COL_HOTSPOT, 3))[9];
		final int value = indexOf(Rows.ints(game.field(spotRow, SailingBoatHotspot.COL_OPTION, 0)), game.cannon(4)) + 1;
		varbit(BoatVarbits.HOTSPOT[0][9], value);
		final Boat.Hotspot spot = boat(tick(), Boat.SLOOP).boat.hotspots.get(9);
		assertEquals("Adamant cannon", spot.built.name);
		varbit(BoatVarbits.HOTSPOT[0][9], 0);
		assertTrue("removed again", boat(tick(), Boat.SLOOP).boat.hotspots.get(9).free());
	}

	private static int indexOf(int[] a, int v)
	{
		for (int i = 0; i < a.length; i++)
		{
			if (a[i] == v)
			{
				return i;
			}
		}
		return -1;
	}

	@Test
	public void aCapsizedOrBottledBoatSaysSo()
	{
		state(GameState.LOGGED_IN);
		tick();
		varbit(BoatVarbits.PORT[1], FleetReader.PORT_CAPSIZED);
		assertEquals("Capsized", boat(tick(), Boat.SKIFF).boat.location);
		varbit(BoatVarbits.PORT[1], FleetReader.PORT_BOTTLED);
		assertEquals("Bottled", boat(tick(), Boat.SKIFF).boat.location);
	}

	@Test
	public void aQuestBoatIsHidden()
	{
		state(GameState.LOGGED_IN);
		varbit(BoatVarbits.OWNED[4], 1);
		varbit(BoatVarbits.TYPE[4], 3);
		final PanelModel m = tick();
		assertEquals(3, m.boats.size());
		assertEquals(3, m.owned);
	}

	@Test
	public void nothingIsRebuiltWithoutAChange()
	{
		state(GameState.LOGGED_IN);
		final PanelModel first = tick();
		assertTrue("no change, the same model", first == tick());
	}

	@Test
	public void theBankCopyIsWrittenToThisAccountsProfileOnly()
	{
		state(GameState.LOGGED_IN);
		plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.BANK, container(FakeGameData.LEAD_BAR, 9)));
		assertTrue(profile.get(BankMemory.KEY).endsWith("|" + FakeGameData.LEAD_BAR + ":9"));
	}
}
