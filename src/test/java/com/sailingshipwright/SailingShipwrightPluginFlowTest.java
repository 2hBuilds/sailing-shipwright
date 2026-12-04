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
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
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

	@Before
	public void setUp()
	{
		clientToolbar = Mockito.mock(ClientToolbar.class);
		client = Mockito.mock(Client.class);
		itemManager = Mockito.mock(ItemManager.class);
		final ConfigManager configManager = Mockito.mock(ConfigManager.class);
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
			});
		}).injectMembers(plugin);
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
}
