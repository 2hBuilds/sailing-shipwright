package com.sailingshipwright;

import com.google.inject.Guice;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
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
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.DBTableID.SailingBoat;
import net.runelite.api.gameval.DBTableID.SailingBoatHotspot;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.banktags.BankTag;
import net.runelite.client.plugins.banktags.BankTagsService;
import net.runelite.client.plugins.banktags.TagManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;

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
	private ShipwrightView view;
	/** The bank's window; null while the bank is closed. */
	private Widget bankWindow;
	private boolean filterBank = true;
	private BankTagsService bankTags;
	private TagManager tagManager;
	private OverlayManager overlays;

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
		Mockito.when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenAnswer(c -> bankWindow);
		bankTags = Mockito.mock(BankTagsService.class);
		tagManager = Mockito.mock(TagManager.class);
		overlays = Mockito.mock(OverlayManager.class);

		final ItemManager items = Mockito.mock(ItemManager.class);
		Mockito.when(items.getItemComposition(anyInt())).thenAnswer(c ->
		{
			final ItemComposition ic = Mockito.mock(ItemComposition.class);
			Mockito.when(ic.getName()).thenReturn(game.itemName(c.getArgument(0)));
			Mockito.when(ic.getNote()).thenReturn(game.noted(c.getArgument(0)) ? 799 : -1);
			Mockito.when(ic.isStackable()).thenReturn(game.stackable(c.getArgument(0)));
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
		Mockito.doAnswer(c ->
		{
			((Runnable) c.getArgument(0)).run();
			return null;
		}).when(clientThread).invokeLater(any(Runnable.class));

		final ClientToolbar toolbar = Mockito.mock(ClientToolbar.class);
		plugin = new SailingShipwrightPlugin();
		Guice.createInjector(binder ->
		{
			binder.bind(ClientToolbar.class).toInstance(toolbar);
			binder.bind(ConfigManager.class).toInstance(config);
			binder.bind(Client.class).toInstance(client);
			binder.bind(ClientThread.class).toInstance(clientThread);
			binder.bind(ItemManager.class).toInstance(items);
			binder.bind(OverlayManager.class).toInstance(overlays);
			binder.bind(BankTagsService.class).toInstance(bankTags);
			binder.bind(TagManager.class).toInstance(tagManager);
			binder.bind(SailingShipwrightConfig.class).toInstance(new SailingShipwrightConfig()
			{
				@Override
				public boolean filterBank()
				{
					return filterBank;
				}
			});
		}).injectMembers(plugin);
		plugin.startUp();
		// The panel the plugin made, as the sidebar holds it: the tests select cards in it as the mouse does.
		final ArgumentCaptor<NavigationButton> button = ArgumentCaptor.forClass(NavigationButton.class);
		Mockito.verify(toolbar).addNavigation(button.capture());
		view = ((SailingShipwrightPanel) button.getValue().getPanel()).view();
	}

	/**
	 * Lets the panel catch up: the plugin hands it each model on the Swing thread, and the panel may answer (it puts
	 * the inventory check out when its card is no longer the one shown). Nothing runs beside the test after this.
	 */
	private void settle()
	{
		onPanel(() ->
		{
		});
	}

	/** Runs {@code task} on the Swing thread, after everything already waiting there, and waits for it. */
	private static void onPanel(Runnable task)
	{
		final CountDownLatch done = new CountDownLatch(1);
		final AtomicReference<Throwable> failure = new AtomicReference<>();
		SwingUtilities.invokeLater(() ->
		{
			try
			{
				task.run();
			}
			catch (RuntimeException | Error e)
			{
				failure.set(e);
			}
			finally
			{
				done.countDown();
			}
		});
		try
		{
			assertTrue("the Swing thread answered", done.await(20, TimeUnit.SECONDS));
		}
		catch (InterruptedException e)
		{
			throw new AssertionError(e);
		}
		if (failure.get() != null)
		{
			throw new AssertionError(failure.get());
		}
	}

	/** Opens a part's row in the panel ("U:A"), as a click on its callout does. */
	private void show(String selection)
	{
		settle();
		onPanel(() -> view.select(selection));
	}

	/** A click on a card's box button. */
	private void toggle(String key)
	{
		plugin.toggleGather(key);
		settle();
	}

	private void state(GameState s)
	{
		Mockito.when(client.getGameState()).thenReturn(s);
		final GameStateChanged e = new GameStateChanged();
		e.setGameState(s);
		plugin.onGameStateChanged(e);
		settle();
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
		settle();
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
		// What can be built now: the road's "n ready", which the tabs count too (a wanted facility a free spot takes counts).
		assertEquals(7, m.boats.get(0).readyCount());
		assertEquals(3, m.boats.get(1).readyCount());
		assertEquals(4, m.boats.get(2).readyCount());
		for (PanelModel.BoatView v : m.boats)
		{
			assertEquals(v.road.now.size(), v.readyCount());
		}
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

	// ---- The inventory check (the box button): frozen 2026-12-04.

	/** The sloop's row for the adamant cannon over its steel one at spot 9: 4 camphor planks, 16 adamantite nails, 8 bars. */
	private Recommend.Row cannonRow(PanelModel m)
	{
		for (Recommend.Row r : boat(m, Boat.SLOOP).road.now)
		{
			if (r.part.name.equals("Adamant cannon"))
			{
				return r;
			}
		}
		throw new AssertionError("no adamant cannon row");
	}

	private Part cannon(PanelModel m)
	{
		return cannonRow(m).part;
	}

	/** The key of that cannon's check, its row opened in the panel as it is when the button is clicked. */
	private String cannonKey(PanelModel m)
	{
		final Recommend.Row row = cannonRow(m);
		show("U:" + row.tag);
		return row.gatherKey;
	}

	private void openBank(int... idQty)
	{
		bankWindow = Mockito.mock(Widget.class);
		plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.BANK, container(idQty)));
	}

	private void carry(int... idQty)
	{
		inventory = container(idQty);
		plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.INV, inventory));
	}

	@Test
	public void theBoxButtonLightsForOnePartAndGoesOutOnASecondClick()
	{
		state(GameState.LOGGED_IN);
		final String key = cannonKey(tick());
		toggle(key);
		assertEquals(key, plugin.lastModel().gather.key);
		assertEquals("Adamant cannon", plugin.gatherState().partName);
		assertTrue("a cannon is a facility: a saw and a hammer too", plugin.gatherState().facility);
		assertEquals(3, plugin.gatherState().gather.rows.size());

		toggle(key);
		assertNull(plugin.lastModel().gather);
		assertNull(plugin.gatherState());
	}

	@Test
	public void aNullKeyPutsOutWhateverIsLitAndDoesNothingWhenNothingIs()
	{
		// The panel sends it when another part, spot or boat is selected (the user's rule, 2026-12-04).
		state(GameState.LOGGED_IN);
		final PanelModel unlit = tick();
		toggle(null);
		assertTrue("nothing lit: nothing rebuilt", unlit == plugin.lastModel());

		toggle(cannonKey(unlit));
		assertNotNull(plugin.gatherState());
		openBank(FakeGameData.ADAMANTITE_NAILS, 420);
		tick();
		Mockito.when(bankTags.getActiveTag()).thenReturn(SailingShipwrightPlugin.BANK_TAG);
		toggle(null);
		assertNull(plugin.gatherState());
		assertNull(plugin.lastModel().gather);
		Mockito.verify(bankTags, Mockito.atLeastOnce()).closeBankTag();
	}

	@Test
	public void selectingAnotherPartPutsTheCheckOutAndItsOwnButtonLightsIt()
	{
		// The user's rule, 2026-12-04: the check is only ever for the part in front of the player.
		state(GameState.LOGGED_IN);
		final PanelModel m = tick();
		final PanelModel.BoatView sloop = boat(m, Boat.SLOOP);
		Upgrade hull = null;
		for (Upgrade u : sloop.upgrades)
		{
			if (u.target != null && !u.target.materials.isEmpty())
			{
				hull = u;
				break;
			}
		}
		assertNotNull(hull);
		toggle(cannonKey(m));
		assertEquals("Adamant cannon", plugin.gatherState().partName);

		show("U:" + hull.tag);
		settle();
		assertNull("another part selected: the cannon's check is out", plugin.gatherState());
		assertNull(plugin.lastModel().gather);

		toggle(PanelModel.key(sloop.boat, hull));
		assertEquals(hull.target.name, plugin.gatherState().partName);
		assertEquals(PanelModel.key(sloop.boat, hull), plugin.lastModel().gather.key);
	}

	@Test
	public void selectingAnotherBoatPutsTheCheckOut()
	{
		state(GameState.LOGGED_IN);
		toggle(cannonKey(tick()));
		assertNotNull(plugin.gatherState());
		settle();
		onPanel(() -> view.selectBoat(1));
		settle();
		assertNull(plugin.gatherState());
	}

	@Test
	public void theCheckFollowsTheInventoryAndTheBank()
	{
		state(GameState.LOGGED_IN);
		toggle(cannonKey(tick()));
		openBank(FakeGameData.ADAMANTITE_NAILS, 420, FakeGameData.ADAMANTITE_BAR, 12);
		carry(FakeGameData.ADAMANTITE_NAILS, 6, FakeGameData.CAMPHOR_PLANK_NOTED, 4);
		tick();
		Gather g = plugin.gatherState().gather;
		assertEquals("ten more nails to take out", 10, g.row(FakeGameData.ADAMANTITE_NAILS).take());
		assertEquals(8, g.row(FakeGameData.ADAMANTITE_BAR).take());
		assertEquals("noted planks are flagged, not counted", 4, g.row(FakeGameData.CAMPHOR_PLANK).unnote());
		assertFalse(g.row(FakeGameData.CAMPHOR_PLANK).ok());
		assertEquals(0, g.row(FakeGameData.CAMPHOR_PLANK).take());
		assertEquals("2 slots used, 26 free", 26, g.freeSlots);
		assertFalse(g.ready());

		carry(FakeGameData.CAMPHOR_PLANK, 1, FakeGameData.CAMPHOR_PLANK, 1, FakeGameData.CAMPHOR_PLANK, 1,
			FakeGameData.CAMPHOR_PLANK, 1, FakeGameData.ADAMANTITE_NAILS, 16);
		tick();
		g = plugin.gatherState().gather;
		assertEquals("the nails are out: nothing left to take", 0, g.row(FakeGameData.ADAMANTITE_NAILS).take());
		assertTrue(g.row(FakeGameData.ADAMANTITE_NAILS).ok());
		assertTrue("four planks carried", g.row(FakeGameData.CAMPHOR_PLANK).ok());
		assertEquals("the bars are still in the bank", 8, g.row(FakeGameData.ADAMANTITE_BAR).take());
	}

	@Test
	public void theCheckEndsByItselfWhenThePartIsBuilt()
	{
		state(GameState.LOGGED_IN);
		final PanelModel m = tick();
		final Part cannon = cannon(m);
		toggle(cannonKey(m));
		assertNotNull(plugin.gatherState());

		final int spotRow = Rows.ints(game.field(SailingBoat.Row.SAILING_BOAT_SLOOP, SailingBoat.COL_HOTSPOT, 3))[8];
		varbit(BoatVarbits.HOTSPOT[0][8], indexOf(Rows.ints(game.field(spotRow, SailingBoatHotspot.COL_OPTION, 0)), cannon.row) + 1);
		assertNull("built: the button goes out", tick().gather);
		assertNull(plugin.gatherState());
	}

	/** Reads a value on the Swing thread, after everything already waiting there. */
	private <T> T onPanelValue(java.util.function.Supplier<T> read)
	{
		final AtomicReference<T> value = new AtomicReference<>();
		onPanel(() -> value.set(read.get()));
		return value.get();
	}

	/** A click on the list's row for a part, as the mouse does it (the view is laid out first; every row is on the page). */
	private void clickBoxRow(String partName)
	{
		onPanel(() ->
		{
			view.setSize(225, 2400);
			view.getPreferredSize();
			for (Ink.Region r : view.regions())
			{
				if (r.click != null && r.tip == null && r.card == null && !r.wiki.isEmpty() && r.wiki.get(0).equals(partName)
					&& r.bounds.height >= Math.round(BuildList.STOP) - 2)
				{
					r.click.run();
					return;
				}
			}
			throw new AssertionError("no row for " + partName);
		});
	}

	@Test
	public void aRoadRowOpenedAndLitFiltersTheBankAndBuildingThePartClosesTheRowAndItsCheck()
	{
		// t31, the road's way: the row of the sloop's adamant cannon, opened as a click on it opens it.
		state(GameState.LOGGED_IN);
		final PanelModel m = tick();
		final Recommend.Row row = cannonRow(m);
		settle();
		clickBoxRow(row.part.name);
		assertEquals(row.id(), onPanelValue(view::openRowId));
		toggle(row.gatherKey);
		assertEquals(row.gatherKey, plugin.lastModel().gather.key);
		openBank(FakeGameData.ADAMANTITE_NAILS, 420);
		tick();
		final ArgumentCaptor<BankTag> tag = ArgumentCaptor.forClass(BankTag.class);
		Mockito.verify(tagManager).registerTag(eq(SailingShipwrightPlugin.BANK_TAG), tag.capture());
		Mockito.verify(bankTags).openBankTag(SailingShipwrightPlugin.BANK_TAG, BankTagsService.OPTION_NO_LAYOUT);
		assertTrue("the part's materials show in the bank", tag.getValue().contains(FakeGameData.ADAMANTITE_NAILS));
		assertFalse(tag.getValue().contains(FakeGameData.SWAMP_TAR));

		final int spotRow = Rows.ints(game.field(SailingBoat.Row.SAILING_BOAT_SLOOP, SailingBoat.COL_HOTSPOT, 3))[8];
		varbit(BoatVarbits.HOTSPOT[0][8], indexOf(Rows.ints(game.field(spotRow, SailingBoatHotspot.COL_OPTION, 0)), row.part.row) + 1);
		assertNull("built: the check goes out", tick().gather);
		assertNull(plugin.gatherState());
		assertNull("and its row is no longer open", onPanelValue(view::openRowId));
	}

	@Test
	public void aFreeSpotsOptionOpenedAndLitFiltersTheBankAndBuildingItClosesTheAnswerAndItsCheck()
	{
		// t31, the free spot's way: a facility that is not built yet, opened from the list of what fits the spot.
		state(GameState.LOGGED_IN);
		final PanelModel m = tick();
		final PanelModel.BoatView skiff = boat(m, Boat.SKIFF);
		int spot = -1;
		Recommend.Row option = null;
		for (Map.Entry<Integer, java.util.List<Recommend.Row>> e : skiff.spotRows.entrySet())
		{
			for (Recommend.Row r : e.getValue())
			{
				if (option == null && r.ready && !r.part.materials.isEmpty())
				{
					option = r;
					spot = e.getKey();
				}
			}
		}
		assertNotNull("a free spot takes something that can be built", option);
		final int index = m.boats.indexOf(skiff);
		final int tapped = spot;
		settle();
		onPanel(() ->
		{
			view.setSize(225, 2400);
			view.selectBoat(index);
			view.select("S:" + tapped);
		});
		clickBoxRow(option.part.name);
		assertEquals(option.id(), onPanelValue(view::openRowId));
		toggle(option.gatherKey);
		assertEquals(option.gatherKey, plugin.lastModel().gather.key);
		assertEquals(option.part.name, plugin.gatherState().partName);

		final int material = option.part.materials.get(0).itemId;
		openBank(material, 500);
		tick();
		final ArgumentCaptor<BankTag> tag = ArgumentCaptor.forClass(BankTag.class);
		Mockito.verify(tagManager).registerTag(eq(SailingShipwrightPlugin.BANK_TAG), tag.capture());
		Mockito.verify(bankTags).openBankTag(SailingShipwrightPlugin.BANK_TAG, BankTagsService.OPTION_NO_LAYOUT);
		assertTrue(tag.getValue().contains(material));

		final int spotRow = Rows.ints(game.field(SailingBoat.Row.SAILING_BOAT_SKIFF, SailingBoat.COL_HOTSPOT, 3))[spot];
		varbit(BoatVarbits.HOTSPOT[skiff.boat.slot - 1][spot],
			indexOf(Rows.ints(game.field(spotRow, SailingBoatHotspot.COL_OPTION, 0)), option.part.row) + 1);
		assertNull("built: the check goes out", tick().gather);
		assertNull(plugin.gatherState());
		assertNull("and the answer is closed", onPanelValue(view::openRowId));
	}

	@Test
	public void anUpgradesKeyNamesThePartSoTheNextTierIsNotLitByItself()
	{
		state(GameState.LOGGED_IN);
		final PanelModel.BoatView sloop = boat(tick(), Boat.SLOOP);
		for (Upgrade u : sloop.upgrades)
		{
			if (u.target != null)
			{
				assertTrue(PanelModel.key(sloop.boat, u).endsWith(":" + u.target.row));
			}
		}
	}

	@Test
	public void theBankShowsOnlyTheMaterialsOncePerOpening()
	{
		state(GameState.LOGGED_IN);
		toggle(cannonKey(tick()));
		tick();
		Mockito.verify(bankTags, Mockito.never()).openBankTag(anyString(), anyInt());

		openBank(FakeGameData.ADAMANTITE_NAILS, 420);
		tick();
		final ArgumentCaptor<BankTag> tag = ArgumentCaptor.forClass(BankTag.class);
		Mockito.verify(tagManager).registerTag(eq(SailingShipwrightPlugin.BANK_TAG), tag.capture());
		Mockito.verify(bankTags).openBankTag(SailingShipwrightPlugin.BANK_TAG, BankTagsService.OPTION_NO_LAYOUT);
		assertTrue(tag.getValue().contains(FakeGameData.ADAMANTITE_NAILS));
		assertTrue("a noted plank is the plank", tag.getValue().contains(FakeGameData.CAMPHOR_PLANK_NOTED));
		assertFalse(tag.getValue().contains(FakeGameData.SWAMP_TAR));

		tick();
		tick();
		Mockito.verify(bankTags, Mockito.times(1)).openBankTag(anyString(), anyInt());

		bankWindow = null;
		tick();
		bankWindow = Mockito.mock(Widget.class);
		tick();
		Mockito.verify(bankTags, Mockito.times(2)).openBankTag(anyString(), anyInt());
	}

	// ---- The tab Bank Tags remembers (seen in game 2026-12-04: an empty bank titled with our tab on a fresh login).

	@Test
	public void aTabOfOursLeftFromAnotherSessionIsClosedWhenTheBankOpens()
	{
		// The client was closed with a check on: Bank Tags remembers our tab and reopens it with the bank.
		Mockito.when(bankTags.getActiveTag()).thenReturn(SailingShipwrightPlugin.BANK_TAG);
		state(GameState.LOGGED_IN);
		tick();
		tick();
		Mockito.verify(bankTags, Mockito.never()).closeBankTag();

		openBank(FakeGameData.ADAMANTITE_NAILS, 420);
		tick();
		Mockito.verify(bankTags, Mockito.atLeastOnce()).closeBankTag();
		Mockito.verify(bankTags, Mockito.never()).openBankTag(anyString(), anyInt());
		assertNull("nothing was lit by it", plugin.gatherState());
	}

	@Test
	public void theLeftoverTabGoesAsTheBankOpensWithoutWaitingForATick()
	{
		Mockito.when(bankTags.getActiveTag()).thenReturn(SailingShipwrightPlugin.BANK_TAG);
		state(GameState.LOGGED_IN);
		tick();
		final WidgetLoaded opened = new WidgetLoaded();
		opened.setGroupId(InterfaceID.BANKMAIN);
		plugin.onWidgetLoaded(opened);
		Mockito.verify(bankTags).closeBankTag();
	}

	@Test
	public void anotherPluginsOrThePlayersTabIsNeverClosed()
	{
		Mockito.when(bankTags.getActiveTag()).thenReturn("a tab that is not ours");
		state(GameState.LOGGED_IN);
		openBank(FakeGameData.ADAMANTITE_NAILS, 420);
		tick();
		final String key = cannonKey(plugin.lastModel());
		toggle(key);
		toggle(key);
		tick();
		bankWindow = null;
		tick();
		state(GameState.LOGIN_SCREEN);
		plugin.shutDown();
		Mockito.verify(bankTags, Mockito.never()).closeBankTag();
	}

	@Test
	public void oneTabNameForEveryPartRegisteredOnce()
	{
		assertEquals("sailing shipwright materials", SailingShipwrightPlugin.BANK_TAG);
		state(GameState.LOGGED_IN);
		final PanelModel m = tick();
		final String key = cannonKey(m);
		toggle(key);
		openBank(FakeGameData.ADAMANTITE_NAILS, 420);
		tick();
		toggle(key);
		toggle(key);
		tick();
		Mockito.verify(tagManager, Mockito.times(1)).registerTag(eq(SailingShipwrightPlugin.BANK_TAG), any());
		Mockito.verify(tagManager, Mockito.never()).unregisterTag(anyString());
		Mockito.verify(bankTags, Mockito.atLeastOnce()).openBankTag(SailingShipwrightPlugin.BANK_TAG, BankTagsService.OPTION_NO_LAYOUT);
	}

	@Test
	public void puttingTheButtonOutGivesTheBankBack()
	{
		state(GameState.LOGGED_IN);
		final String key = cannonKey(tick());
		toggle(key);
		openBank(FakeGameData.ADAMANTITE_NAILS, 420);
		tick();
		Mockito.when(bankTags.getActiveTag()).thenReturn(SailingShipwrightPlugin.BANK_TAG);
		toggle(key);
		Mockito.verify(bankTags, Mockito.atLeastOnce()).closeBankTag();
	}

	@Test
	public void aBankTabThePlayerOpenedIsLeftAlone()
	{
		state(GameState.LOGGED_IN);
		final String key = cannonKey(tick());
		toggle(key);
		openBank(FakeGameData.ADAMANTITE_NAILS, 420);
		tick();
		Mockito.when(bankTags.getActiveTag()).thenReturn("the player's own tab");
		toggle(key);
		Mockito.verify(bankTags, Mockito.never()).closeBankTag();
	}

	@Test
	public void withTheSettingOffTheBankIsNotFiltered()
	{
		filterBank = false;
		state(GameState.LOGGED_IN);
		toggle(cannonKey(tick()));
		openBank(FakeGameData.ADAMANTITE_NAILS, 420);
		tick();
		Mockito.verify(bankTags, Mockito.never()).openBankTag(anyString(), anyInt());
		assertEquals("the numbers still work", 16, plugin.gatherState().gather.row(FakeGameData.ADAMANTITE_NAILS).take());
	}

	@Test
	public void theCheckStaysOnForAsLongAsTheButtonIsLit()
	{
		// Changed 2026-12-04 at the user's request: nothing flashes or fades; lit means live, bank open or closed.
		state(GameState.LOGGED_IN);
		final String key = cannonKey(tick());
		toggle(key);
		for (int i = 0; i < 20; i++)
		{
			tick();
		}
		assertNotNull("bank closed, twelve seconds on: still live", plugin.gatherState());
		openBank(FakeGameData.ADAMANTITE_NAILS, 420);
		tick();
		assertNotNull(plugin.gatherState());
		assertEquals(key, plugin.lastModel().gather.key);
	}

	private void closeBankWindow(int groupId)
	{
		bankWindow = null;
		plugin.onWidgetClosed(new WidgetClosed(groupId, 0, true));
	}

	@Test
	public void closingTheBankTurnsTheCheckOffAndTheNextOpeningIsNotFiltered()
	{
		// Changed 2026-12-06 at the user's request: closing the bank ends the check (it replaces "live whenever lit"
		// for the bank's closing only).
		state(GameState.LOGGED_IN);
		toggle(cannonKey(tick()));
		openBank(FakeGameData.ADAMANTITE_NAILS, 420);
		final WidgetLoaded opened = new WidgetLoaded();
		opened.setGroupId(InterfaceID.BANKMAIN);
		plugin.onWidgetLoaded(opened);
		tick();
		Mockito.verify(bankTags, Mockito.times(1)).openBankTag(anyString(), anyInt());
		assertNotNull(plugin.gatherState());

		Mockito.when(bankTags.getActiveTag()).thenReturn(SailingShipwrightPlugin.BANK_TAG);
		closeBankWindow(InterfaceID.BANKMAIN);
		assertNull("the overlays read this: nothing to draw", plugin.gatherState());
		assertNull("the panel's button shows unlit", plugin.lastModel().gather);
		tick();
		assertNull(plugin.gatherState());

		// Bank Tags reopens the tab it remembers: ours is closed at once, and nothing is filtered again.
		openBank(FakeGameData.ADAMANTITE_NAILS, 420);
		plugin.onWidgetLoaded(opened);
		tick();
		Mockito.verify(bankTags, Mockito.atLeastOnce()).closeBankTag();
		Mockito.verify(bankTags, Mockito.times(1)).openBankTag(anyString(), anyInt());
		assertNull(plugin.gatherState());
	}

	@Test
	public void aCheckLitAwayFromTheBankStaysOnUntilTheNextBankCloses()
	{
		state(GameState.LOGGED_IN);
		toggle(cannonKey(tick()));
		tick();
		assertNotNull(plugin.gatherState());
		openBank(FakeGameData.ADAMANTITE_NAILS, 420);
		tick();
		assertNotNull("opening the bank does not end it", plugin.gatherState());
		closeBankWindow(InterfaceID.BANKMAIN);
		assertNull(plugin.gatherState());
	}

	@Test
	public void theGroupStorageClosingDoesNotTurnTheCheckOff()
	{
		state(GameState.LOGGED_IN);
		toggle(cannonKey(tick()));
		tick();
		closeBankWindow(InterfaceID.SHARED_BANK);
		assertNotNull(plugin.gatherState());
		assertNotNull(plugin.lastModel().gather);
	}

	@Test
	public void theBankIsKnownOpenFromItsWindowOpeningAndClosing()
	{
		state(GameState.LOGGED_IN);
		toggle(cannonKey(tick()));
		assertFalse(plugin.bankOpen());
		final WidgetLoaded opened = new WidgetLoaded();
		opened.setGroupId(InterfaceID.BANKMAIN);
		plugin.onWidgetLoaded(opened);
		assertTrue("the window's own state is not asked", plugin.bankOpen());
		tick();
		Mockito.verify(bankTags).openBankTag(SailingShipwrightPlugin.BANK_TAG, BankTagsService.OPTION_NO_LAYOUT);

		plugin.onWidgetClosed(new WidgetClosed(InterfaceID.BANKMAIN, 0, true));
		assertFalse(plugin.bankOpen());

		final WidgetLoaded other = new WidgetLoaded();
		other.setGroupId(InterfaceID.INVENTORY);
		plugin.onWidgetLoaded(other);
		assertFalse("another window is not the bank", plugin.bankOpen());
	}

	@Test
	public void loggingOutPutsTheButtonOutAndGivesTheBankBack()
	{
		state(GameState.LOGGED_IN);
		toggle(cannonKey(tick()));
		openBank(FakeGameData.ADAMANTITE_NAILS, 420);
		tick();
		Mockito.when(bankTags.getActiveTag()).thenReturn(SailingShipwrightPlugin.BANK_TAG);
		state(GameState.LOGIN_SCREEN);
		assertNull(plugin.gatherState());
		Mockito.verify(bankTags, Mockito.atLeastOnce()).closeBankTag();
		state(GameState.LOGGED_IN);
		assertNull("not lit after logging back in", tick().gather);
	}

	@Test
	public void aClickWhileLoggedOutDoesNothing()
	{
		state(GameState.LOGGED_IN);
		final String key = cannonKey(tick());
		state(GameState.LOGIN_SCREEN);
		toggle(key);
		assertNull(plugin.gatherState());
	}

	@Test
	public void shuttingDownTakesTheOverlaysAndTheTagAway()
	{
		state(GameState.LOGGED_IN);
		toggle(cannonKey(tick()));
		openBank(FakeGameData.ADAMANTITE_NAILS, 420);
		tick();
		Mockito.verify(overlays, Mockito.times(2)).add(any(Overlay.class));
		plugin.shutDown();
		Mockito.verify(overlays, Mockito.times(2)).remove(any(Overlay.class));
		Mockito.verify(tagManager).unregisterTag(SailingShipwrightPlugin.BANK_TAG);
		assertNull(plugin.gatherState());
	}
}
