package com.sailingshipwright;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

/**
 * The plugin's settings. Flat on purpose: every item is declared here and this interface extends {@link Config}
 * alone, because RuneLite stores defaults only for the methods declared on the interface it is given. The group and
 * the keys are frozen at first release; renaming one silently discards every player's setting.
 */
@ConfigGroup(SailingShipwrightConfig.GROUP)
public interface SailingShipwrightConfig extends Config
{
	String GROUP = "sailing-shipwright";

	String SHOW_LOCKED = "showLocked";
	String HIDE_DRAWINGS = "hideDrawings";
	String COUNT_INVENTORY = "countInventory";
	String HIDE_QUEST_BOATS = "hideQuestBoats";
	String WIKI_ON_RIGHT_CLICK = "wikiOnRightClick";
	/**
	 * The text size's key since it became a choice of three. Up to 1.4.0 it was "textSize", a number the choice cannot
	 * read, so it has a key of its own and the plugin moves a saved number across once, at start-up.
	 */
	String TEXT_SIZE = "textSizeChoice";
	String FILTER_BANK = "filterBank";
	String SIDEBAR_ICON = "sidebarIcon";
	String LIST_ALL = "listAll";
	/** Whether the "N built" line was last left open, one for each side of the Suggested | All switch. */
	String BUILT_OPEN_SUGGESTED = "builtOpenSuggested";
	String BUILT_OPEN_ALL = "builtOpenAll";

	@ConfigItem(
		keyName = SHOW_LOCKED,
		name = "Show locked upgrades",
		description = "Upgrades you do not have the level for are shown, with the level you need.",
		position = 1
	)
	default boolean showLocked()
	{
		return true;
	}

	@ConfigItem(
		keyName = HIDE_DRAWINGS,
		name = "Hide boat drawings",
		description = "Hides the boat's two drawings so the list below gets their room.",
		position = 2
	)
	default boolean hideDrawings()
	{
		return false;
	}

	@ConfigItem(
		keyName = COUNT_INVENTORY,
		name = "Count inventory",
		description = "Materials you carry count as owned, as well as your bank.",
		position = 3
	)
	default boolean countInventory()
	{
		return true;
	}

	@ConfigItem(
		keyName = HIDE_QUEST_BOATS,
		name = "Hide quest boats",
		description = "Boats lent to you by a quest are not shown.",
		position = 4
	)
	default boolean hideQuestBoats()
	{
		return true;
	}

	@ConfigItem(
		keyName = WIKI_ON_RIGHT_CLICK,
		name = "Right-click: Open in wiki",
		description = "Right-click a name to open its page on the OSRS Wiki.",
		position = 5
	)
	default boolean wikiOnRightClick()
	{
		return true;
	}

	@ConfigItem(
		keyName = TEXT_SIZE,
		name = "Text size",
		description = "Makes all of the panel's text bigger or smaller together; the layout follows.",
		position = 6
	)
	default TextSize textSize()
	{
		return TextSize.P175;
	}

	@ConfigItem(
		keyName = FILTER_BANK,
		name = "Show only the materials in the bank",
		description = "While an upgrade's inventory check is on, your bank shows only its materials. Needs RuneLite's Bank Tags plugin on.",
		position = 7
	)
	default boolean filterBank()
	{
		return true;
	}

	@ConfigItem(
		keyName = LIST_ALL,
		name = "Show every build",
		description = "The build list shows everything that fits the boat, not only the suggestions.",
		position = 9
	)
	default boolean listAll()
	{
		return false;
	}

	@ConfigItem(
		keyName = SIDEBAR_ICON,
		name = "Sidebar icon",
		description = "The picture on the sidebar button.",
		position = 8
	)
	default SidebarIcon sidebarIcon()
	{
		return SidebarIcon.BOAT_AND_COIN;
	}

	/** Not a setting of its own: the panel remembers how the player left the "N built" line in Suggested. */
	@ConfigItem(
		keyName = BUILT_OPEN_SUGGESTED,
		name = "Built parts open in Suggested",
		description = "Remembers whether the built parts were left open in Suggested.",
		position = 10,
		hidden = true
	)
	default boolean builtOpenSuggested()
	{
		return false;
	}

	/** The same for All, which starts with the built parts open. */
	@ConfigItem(
		keyName = BUILT_OPEN_ALL,
		name = "Built parts open in All",
		description = "Remembers whether the built parts were left open in All.",
		position = 11,
		hidden = true
	)
	default boolean builtOpenAll()
	{
		return true;
	}

	/** The sizes the panel's text can be, smallest first; each is shown as its percent. */
	enum TextSize
	{
		P150(150),
		P175(175),
		P200(200);

		/** The size in percent. */
		final int percent;

		TextSize(int percent)
		{
			this.percent = percent;
		}

		/** The size closest to {@code percent}: what a number saved by an earlier version becomes. */
		static TextSize nearest(int percent)
		{
			TextSize best = P150;
			for (TextSize size : values())
			{
				if (Math.abs((long) percent - size.percent) < Math.abs((long) percent - best.percent))
				{
					best = size;
				}
			}
			return best;
		}

		@Override
		public String toString()
		{
			return percent + "%";
		}
	}

	/** The pictures the sidebar button can show; each is shown as its words. */
	enum SidebarIcon
	{
		BOAT_AND_COIN("Boat with 2h coin"),
		BOAT("Boat only");

		private final String words;

		SidebarIcon(String words)
		{
			this.words = words;
		}

		@Override
		public String toString()
		{
			return words;
		}
	}
}
