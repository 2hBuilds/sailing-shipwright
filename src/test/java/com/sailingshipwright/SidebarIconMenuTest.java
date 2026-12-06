package com.sailingshipwright;

import java.awt.Component;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPopupMenu;
import javax.swing.JMenu;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The settings menu's two sidebar icon choices: shown from the setting, and writing it. */
public class SidebarIconMenuTest
{
	private static JMenu submenu(JPopupMenu menu)
	{
		for (Component c : menu.getComponents())
		{
			if (c instanceof JMenu && "Sidebar icon".equals(((JMenu) c).getText()))
			{
				return (JMenu) c;
			}
		}
		throw new AssertionError("no Sidebar icon submenu");
	}

	private static List<SailingShipwrightPanel.IconChoice> choices(JPopupMenu menu)
	{
		final List<SailingShipwrightPanel.IconChoice> out = new ArrayList<>();
		for (Component c : submenu(menu).getMenuComponents())
		{
			out.add((SailingShipwrightPanel.IconChoice) c);
		}
		return out;
	}

	private static void samePixels(BufferedImage a, BufferedImage b)
	{
		assertEquals(a.getWidth(), b.getWidth());
		assertEquals(a.getHeight(), b.getHeight());
		for (int y = 0; y < a.getHeight(); y++)
		{
			for (int x = 0; x < a.getWidth(); x++)
			{
				assertEquals(a.getRGB(x, y), b.getRGB(x, y));
			}
		}
	}

	@Test
	public void eachChoiceCarriesItsOwnPictureOnARowWideEnoughForBoth()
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
		final List<SailingShipwrightPanel.IconChoice> items = choices(panel.settingsMenu());
		final SailingShipwrightConfig.SidebarIcon[] values = SailingShipwrightConfig.SidebarIcon.values();
		for (int i = 0; i < values.length; i++)
		{
			samePixels(NavIcon.create(values[i]), items.get(i).picture);
			final int textWidth = items.get(i).getFontMetrics(items.get(i).getFont()).stringWidth(items.get(i).getText());
			assertTrue(items.get(i).getPreferredSize().width >= textWidth + NavIcon.SIZE);
		}
	}

	@Test
	public void theMenuShowsBothChoicesWithTheDefaultSelectedAndWritesTheOtherOne()
	{
		final List<Object[]> written = new ArrayList<>();
		final SailingShipwrightPanel panel = new SailingShipwrightPanel(() ->
		{
		}, new SailingShipwrightConfig()
		{
		}, (key, value) -> written.add(new Object[]{key, value}), key ->
		{
		});
		final List<SailingShipwrightPanel.IconChoice> items = choices(panel.settingsMenu());
		assertEquals(2, items.size());
		assertEquals("Boat with 2h coin", items.get(0).getText());
		assertEquals("Boat only", items.get(1).getText());
		assertTrue(items.get(0).isSelected());
		assertFalse(items.get(1).isSelected());

		items.get(1).doClick();
		assertEquals(1, written.size());
		assertEquals("sidebarIcon", written.get(0)[0]);
		assertEquals(SailingShipwrightConfig.SidebarIcon.BOAT, written.get(0)[1]);
	}

	@Test
	public void theSelectionFollowsTheSettingWhenTheMenuOpens()
	{
		final SailingShipwrightPanel panel = new SailingShipwrightPanel(() ->
		{
		}, new SailingShipwrightConfig()
		{
			@Override
			public SidebarIcon sidebarIcon()
			{
				return SidebarIcon.BOAT;
			}
		}, (key, value) ->
		{
		}, key ->
		{
		});
		final List<SailingShipwrightPanel.IconChoice> items = choices(panel.settingsMenu());
		assertFalse(items.get(0).isSelected());
		assertTrue(items.get(1).isSelected());
	}
}
