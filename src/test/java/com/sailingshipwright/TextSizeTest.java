package com.sailingshipwright;

import java.awt.Component;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JMenu;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import org.junit.Test;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

/** The text size is a choice of three: which one an old number becomes, and what the settings menu offers. */
public class TextSizeTest
{
	@Test
	public void anyPercentBecomesTheNearestOfTheThree()
	{
		final int[] percents = {75, 150, 162, 163, 175, 187, 188, 200, 300};
		final int[] nearest = {150, 150, 150, 175, 175, 175, 200, 200, 200};
		for (int i = 0; i < percents.length; i++)
		{
			assertEquals(percents[i] + " %", nearest[i], SailingShipwrightConfig.TextSize.nearest(percents[i]).percent);
		}
	}

	private static JMenu submenu(JPopupMenu menu)
	{
		for (Component c : menu.getComponents())
		{
			if (c instanceof JMenu && ((JMenu) c).getText().startsWith("Text size"))
			{
				return (JMenu) c;
			}
		}
		throw new AssertionError("no Text size submenu");
	}

	@Test
	public void theMenuOffersTheThreeSizesAndAPickWritesItUnderTheNewKey()
	{
		final List<Object[]> written = new ArrayList<>();
		final SailingShipwrightPanel panel = new SailingShipwrightPanel(() ->
		{
		}, new SailingShipwrightConfig()
		{
		}, (key, value) -> written.add(new Object[]{key, value}), key ->
		{
		});
		final JMenu menu = submenu(panel.settingsMenu());
		assertEquals("Text size: 175 %", menu.getText());
		final List<String> offered = new ArrayList<>();
		final List<Boolean> selected = new ArrayList<>();
		for (Component c : menu.getMenuComponents())
		{
			offered.add(((JRadioButtonMenuItem) c).getText());
			selected.add(((JRadioButtonMenuItem) c).isSelected());
		}
		assertArrayEquals(new String[]{"150 %", "175 %", "200 %"}, offered.toArray());
		assertArrayEquals(new Boolean[]{false, true, false}, selected.toArray());

		((JRadioButtonMenuItem) menu.getMenuComponent(2)).doClick();
		assertEquals(1, written.size());
		assertEquals("textSizeChoice", written.get(0)[0]);
		assertEquals(SailingShipwrightConfig.TextSize.P200, written.get(0)[1]);
		assertEquals("Text size: 200 %", menu.getText());
	}
}
