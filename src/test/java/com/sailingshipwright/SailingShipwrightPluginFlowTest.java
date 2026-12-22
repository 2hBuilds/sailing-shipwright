package com.sailingshipwright;

import com.google.inject.Guice;
import net.runelite.api.Client;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.banktags.BankTagsService;
import net.runelite.client.plugins.banktags.TagManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.NavigationButton;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import net.runelite.client.events.ConfigChanged;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * The real plugin class, started and stopped with mocked RuneLite services: the flow a player's client runs, without
 * a client. Every field the plugin injects gets a mock through Guice, the way RuneLite injects it. Add a mock here
 * for each field the plugin gains, and a test beside these for what its start-up does.
 */
public class SailingShipwrightPluginFlowTest
{
	private ClientToolbar clientToolbar;
	private Client client;
	private ItemManager itemManager;
	private SailingShipwrightPlugin plugin;
	private SailingShipwrightConfig.SidebarIcon chosen = SailingShipwrightConfig.SidebarIcon.BOAT_AND_COIN;
	private ConfigManager configManager;

	@Before
	public void setUp()
	{
		clientToolbar = Mockito.mock(ClientToolbar.class);
		client = Mockito.mock(Client.class);
		itemManager = Mockito.mock(ItemManager.class);
		configManager = Mockito.mock(ConfigManager.class);
		// The client thread runs a task at once, in the caller's thread, so a start-up that hands work to it is seen.
		final ClientThread clientThread = Mockito.mock(ClientThread.class);
		Mockito.doAnswer(call ->
		{
			final Runnable task = call.getArgument(0);
			task.run();
			return null;
		}).when(clientThread).invoke(any(Runnable.class));
		Mockito.doAnswer(call ->
		{
			final Runnable task = call.getArgument(0);
			task.run();
			return null;
		}).when(clientThread).invokeLater(any(Runnable.class));

		plugin = new SailingShipwrightPlugin();
		Guice.createInjector(binder ->
		{
			binder.bind(ClientToolbar.class).toInstance(clientToolbar);
			binder.bind(ConfigManager.class).toInstance(configManager);
			binder.bind(Client.class).toInstance(client);
			binder.bind(ClientThread.class).toInstance(clientThread);
			binder.bind(ItemManager.class).toInstance(itemManager);
			binder.bind(OverlayManager.class).toInstance(Mockito.mock(OverlayManager.class));
			binder.bind(BankTagsService.class).toInstance(Mockito.mock(BankTagsService.class));
			binder.bind(TagManager.class).toInstance(Mockito.mock(TagManager.class));
			binder.bind(SailingShipwrightConfig.class).toInstance(new SailingShipwrightConfig()
			{
				@Override
				public SidebarIcon sidebarIcon()
				{
					return chosen;
				}
			});
		}).injectMembers(plugin);
	}

	/** What an earlier version left: its number under "textSize" and, from 1.3.1 on, the mark "textSizeSetTo175". */
	private void saved(String size, String mark)
	{
		Mockito.when(configManager.getConfiguration(SailingShipwrightConfig.GROUP, "textSize")).thenReturn(size);
		Mockito.when(configManager.getConfiguration(SailingShipwrightConfig.GROUP, "textSizeSetTo175")).thenReturn(mark);
	}

	/** Starts the plugin and checks the old size became {@code expected} and both old keys are gone. */
	private void assertMovedTo(SailingShipwrightConfig.TextSize expected)
	{
		plugin.startUp();
		verify(configManager).setConfiguration(SailingShipwrightConfig.GROUP, SailingShipwrightConfig.TEXT_SIZE,
			(Object) expected);
		verify(configManager).unsetConfiguration(SailingShipwrightConfig.GROUP, "textSize");
		verify(configManager).unsetConfiguration(SailingShipwrightConfig.GROUP, "textSizeSetTo175");
		plugin.shutDown();
	}

	@Test
	public void aSmallSizeThePlayerChoseMovesToTheSmallestOfTheThree()
	{
		saved("125", "true");
		assertMovedTo(SailingShipwrightConfig.TextSize.P150);
	}

	@Test
	public void aSizeThePlayerChoseMovesToTheNearestOfTheThree()
	{
		saved("180", "true");
		assertMovedTo(SailingShipwrightConfig.TextSize.P175);
	}

	@Test
	public void anUnmarkedSizeIsTheOldDefaultAndMovesTo175()
	{
		saved("150", null);
		assertMovedTo(SailingShipwrightConfig.TextSize.P175);
	}

	@Test
	public void aSavedSizeThatIsNoNumberMovesTo175()
	{
		saved("abc", "true");
		assertMovedTo(SailingShipwrightConfig.TextSize.P175);
	}

	@Test
	public void withNoOldSizeNothingIsWrittenOrDropped()
	{
		saved(null, null);
		plugin.startUp();
		verify(configManager, Mockito.never()).setConfiguration(Mockito.eq(SailingShipwrightConfig.GROUP),
			Mockito.eq(SailingShipwrightConfig.TEXT_SIZE), Mockito.<Object>any());
		verify(configManager, Mockito.never()).unsetConfiguration(Mockito.eq(SailingShipwrightConfig.GROUP),
			Mockito.anyString());
		plugin.shutDown();
	}

	@Test
	public void startUpAddsTheSidebarButtonAndShutDownTakesItAway()
	{
		plugin.startUp();
		final ArgumentCaptor<NavigationButton> added = ArgumentCaptor.forClass(NavigationButton.class);
		verify(clientToolbar).addNavigation(added.capture());
		assertNotNull("the button carries the panel", added.getValue().getPanel());

		plugin.shutDown();
		final ArgumentCaptor<NavigationButton> removed = ArgumentCaptor.forClass(NavigationButton.class);
		verify(clientToolbar).removeNavigation(removed.capture());
		assertSame(added.getValue(), removed.getValue());
	}

	@Test
	public void thePluginStartsAgainAfterItWasShutDown()
	{
		plugin.startUp();
		plugin.shutDown();
		plugin.startUp();
		verify(clientToolbar, times(2)).addNavigation(any(NavigationButton.class));
	}

	@Test
	public void buildingThePanelAndStartingUpCallNothingOnTheClientOrTheItemManager()
	{
		final SailingShipwrightPanel panel = new SailingShipwrightPanel(() ->
		{
		}, new SailingShipwrightConfig()
		{
		}, (key, value) ->
		{
		}, key ->
		{
		});
		assertNotNull(panel);
		plugin.startUp();
		plugin.shutDown();
		verifyNoInteractions(client, itemManager);
	}

	/** Delivers a ConfigChanged for the sidebar icon on the Swing thread and waits until it has been handled. */
	private void changeIcon(SailingShipwrightConfig.SidebarIcon value) throws InterruptedException
	{
		chosen = value;
		final ConfigChanged event = new ConfigChanged();
		event.setGroup(SailingShipwrightConfig.GROUP);
		event.setKey(SailingShipwrightConfig.SIDEBAR_ICON);
		final CountDownLatch done = new CountDownLatch(1);
		SwingUtilities.invokeLater(() ->
		{
			plugin.onConfigChanged(event);
			done.countDown();
		});
		assertTrue(done.await(10, TimeUnit.SECONDS));
		// A task queued behind the handler on the Swing thread runs after anything the handler queued.
		final CountDownLatch after = new CountDownLatch(1);
		SwingUtilities.invokeLater(after::countDown);
		assertTrue(after.await(10, TimeUnit.SECONDS));
	}

	@Test
	public void changingTheSidebarIconSwapsTheButton() throws InterruptedException
	{
		plugin.startUp();
		final ArgumentCaptor<NavigationButton> added = ArgumentCaptor.forClass(NavigationButton.class);
		verify(clientToolbar).addNavigation(added.capture());
		final NavigationButton first = added.getValue();

		changeIcon(SailingShipwrightConfig.SidebarIcon.BOAT);
		verify(clientToolbar).removeNavigation(first);
		final ArgumentCaptor<NavigationButton> again = ArgumentCaptor.forClass(NavigationButton.class);
		verify(clientToolbar, times(2)).addNavigation(again.capture());
		final NavigationButton second = again.getAllValues().get(1);
		assertNotSame(first, second);
		assertNotNull(second.getPanel());
		assertSame(first.getPanel(), second.getPanel());
		// The panel was not showing, so nothing is opened.
		verify(clientToolbar, never()).openPanel(any(NavigationButton.class));

		plugin.shutDown();
		verify(clientToolbar).removeNavigation(second);
	}

	@Test
	public void writingTheSameIconAgainChangesNothing() throws InterruptedException
	{
		plugin.startUp();
		changeIcon(SailingShipwrightConfig.SidebarIcon.BOAT_AND_COIN);
		verify(clientToolbar, times(1)).addNavigation(any(NavigationButton.class));
		verify(clientToolbar, never()).removeNavigation(any(NavigationButton.class));
	}

	@Test
	public void nothingIsSwappedAfterShutDown() throws InterruptedException
	{
		plugin.startUp();
		plugin.shutDown();
		changeIcon(SailingShipwrightConfig.SidebarIcon.BOAT);
		verify(clientToolbar, times(1)).addNavigation(any(NavigationButton.class));
		verify(clientToolbar, times(1)).removeNavigation(any(NavigationButton.class));
	}

	@Test
	public void startingUpWithBoatOnlyAddsTheBoatOnlyButton()
	{
		chosen = SailingShipwrightConfig.SidebarIcon.BOAT;
		plugin.startUp();
		final ArgumentCaptor<NavigationButton> added = ArgumentCaptor.forClass(NavigationButton.class);
		verify(clientToolbar).addNavigation(added.capture());
		assertEquals(NavIcon.create(SailingShipwrightConfig.SidebarIcon.BOAT).getRGB(4, 4), added.getValue().getIcon().getRGB(4, 4));
	}
}
