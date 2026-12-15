package com.sailingshipwright;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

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
	String TEXT_SIZE = "textSize";
	String FILTER_BANK = "filterBank";
	String SIDEBAR_ICON = "sidebarIcon";
	String LIST_ALL = "listAll";
	String TEXT_SIZE_SET = "textSizeSetTo175";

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

	@Range(min = 75, max = 200)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = TEXT_SIZE,
		name = "Text size",
		description = "Makes all of the panel's text bigger or smaller together; the layout follows.",
		position = 6
	)
	default int textSize()
	{
		return 175;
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

	/**
	 * Hidden: set once the text size has been moved to 175 %. 1.3.0 made 175 % the default, but RuneLite had saved
	 * the old default for everyone who ran an earlier version, so 1.3.1 sets every player to 175 % once
	 * (the user's word, 2026-12-13: "i want all to get set to 175%"); from then on the player's own choice sticks.
	 */
	@ConfigItem(
		keyName = TEXT_SIZE_SET,
		name = "",
		description = "",
		hidden = true,
		position = 10
	)
	default boolean textSizeSetTo175()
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
