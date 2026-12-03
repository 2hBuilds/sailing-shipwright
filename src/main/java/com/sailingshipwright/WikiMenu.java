package com.sailingshipwright;

import java.awt.Color;
import java.awt.Component;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import net.runelite.client.ui.FontManager;

/**
 * The right-click menu on a name: "Open in wiki", and on a material inside a part's card a second line, "Open
 * &lt;part&gt; in wiki" (picture 3). RuneLite's dark popup colours.
 */
final class WikiMenu
{
	private static final Color BOX = new Color(0x28, 0x28, 0x28);
	private static final Color EDGE = new Color(0x4d, 0x4d, 0x4d);

	private WikiMenu()
	{
	}

	/** Shows the menu for {@code names} (first: the thing itself, second: its part) at (x, y) on {@code owner}. */
	static void show(Component owner, List<String> names, Consumer<String> open, int x, int y)
	{
		if (!names.isEmpty())
		{
			build(names, open).show(owner, x, y);
		}
	}

	/** The menu itself. */
	static JPopupMenu build(List<String> names, Consumer<String> open)
	{
		final JPopupMenu menu = new JPopupMenu();
		menu.setBackground(BOX);
		menu.setBorder(BorderFactory.createLineBorder(EDGE));
		for (int i = 0; i < names.size(); i++)
		{
			final String name = names.get(i);
			final JMenuItem item = new JMenuItem(i == 0 ? "Open in wiki" : "Open " + name + " in wiki");
			item.setFont(FontManager.getDefaultFont().deriveFont(12f));
			item.setBackground(BOX);
			item.setForeground(Color.WHITE);
			item.addActionListener(e -> open.accept(WikiLinks.searchUrl(name)));
			menu.add(item);
		}
		return menu;
	}
}
