package com.sailingshipwright;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.runelite.api.gameval.ItemID;

/**
 * The game's own picture of a part: the item its Sailing skill guide shows for it. A boat part is not an item, so
 * it has no picture of its own; the guide's items are the game's drawings of every hull, helm, mast, keel and
 * facility (read from the client's item list, RuneLite 1.13.9, 2026-12-05).
 */
final class PartPictures
{
	/**
	 * Wooden .. rosewood. The guide has an item per boat size too (..._SKIFF, ..._SLOOP), but the game draws nothing
	 * for those (asked at the login screen, 400 frames running, 2026-12-05): the plain one is the picture.
	 */
	private static final int[] HULLS = {ItemID.SAILING_SKILLGUIDE_REGULAR_HULL, ItemID.SAILING_SKILLGUIDE_OAK_HULL,
		ItemID.SAILING_SKILLGUIDE_TEAK_HULL, ItemID.SAILING_SKILLGUIDE_MAHOGANY_HULL, ItemID.SAILING_SKILLGUIDE_CAMPHOR_HULL,
		ItemID.SAILING_SKILLGUIDE_IRONWOOD_HULL, ItemID.SAILING_SKILLGUIDE_ROSEWOOD_HULL};
	/** Bronze .. dragon. */
	private static final int[] HELMS = {ItemID.SAILING_SKILLGUIDE_HELM_BRONZE, ItemID.SAILING_SKILLGUIDE_HELM_IRON,
		ItemID.SAILING_SKILLGUIDE_HELM_STEEL, ItemID.SAILING_SKILLGUIDE_HELM_MITHRIL, ItemID.SAILING_SKILLGUIDE_HELM_ADAMANT,
		ItemID.SAILING_SKILLGUIDE_HELM_RUNE, ItemID.SAILING_SKILLGUIDE_HELM_DRAGON};
	/** Wooden .. rosewood. */
	private static final int[] MASTS = {ItemID.SAILING_SKILLGUIDE_MAST_WOODEN, ItemID.SAILING_SKILLGUIDE_MAST_OAK,
		ItemID.SAILING_SKILLGUIDE_MAST_TEAK, ItemID.SAILING_SKILLGUIDE_MAST_MAHOGANY, ItemID.SAILING_SKILLGUIDE_MAST_CAMPHOR,
		ItemID.SAILING_SKILLGUIDE_MAST_IRONWOOD, ItemID.SAILING_SKILLGUIDE_MAST_ROSEWOOD};
	/** Bronze .. dragon. */
	private static final int[] KEELS = {ItemID.SAILING_SKILLGUIDE_KEEL_BRONZE, ItemID.SAILING_SKILLGUIDE_KEEL_IRON,
		ItemID.SAILING_SKILLGUIDE_KEEL_STEEL, ItemID.SAILING_SKILLGUIDE_KEEL_MITHRIL, ItemID.SAILING_SKILLGUIDE_KEEL_ADAMANT,
		ItemID.SAILING_SKILLGUIDE_KEEL_RUNE, ItemID.SAILING_SKILLGUIDE_KEEL_DRAGON};
	private static final int[] CANNONS = {ItemID.SAILING_SKILLGUIDE_BRONZE_CANNON, ItemID.SAILING_SKILLGUIDE_IRON_CANNON,
		ItemID.SAILING_SKILLGUIDE_STEEL_CANNON, ItemID.SAILING_SKILLGUIDE_MITHRIL_CANNON, ItemID.SAILING_SKILLGUIDE_ADAMANT_CANNON,
		ItemID.SAILING_SKILLGUIDE_RUNE_CANNON, ItemID.SAILING_SKILLGUIDE_DRAGON_CANNON};
	private static final int[] HOOKS = {ItemID.SAILING_SKILLGUIDE_SALVAGING_HOOK_BRONZE, ItemID.SAILING_SKILLGUIDE_SALVAGING_HOOK_IRON,
		ItemID.SAILING_SKILLGUIDE_SALVAGING_HOOK_STEEL, ItemID.SAILING_SKILLGUIDE_SALVAGING_HOOK_MITHRIL,
		ItemID.SAILING_SKILLGUIDE_SALVAGING_HOOK_ADAMANT, ItemID.SAILING_SKILLGUIDE_SALVAGING_HOOK_RUNE,
		ItemID.SAILING_SKILLGUIDE_SALVAGING_HOOK_DRAGON};
	private static final int[] HOLDS = {ItemID.SAILING_SKILLGUIDE_BOAT_CARGO_HOLD_REGULAR, ItemID.SAILING_SKILLGUIDE_BOAT_CARGO_HOLD_OAK,
		ItemID.SAILING_SKILLGUIDE_BOAT_CARGO_HOLD_TEAK, ItemID.SAILING_SKILLGUIDE_BOAT_CARGO_HOLD_MAHOGANY,
		ItemID.SAILING_SKILLGUIDE_BOAT_CARGO_HOLD_CAMPHOR, ItemID.SAILING_SKILLGUIDE_BOAT_CARGO_HOLD_IRONWOOD,
		ItemID.SAILING_SKILLGUIDE_BOAT_CARGO_HOLD_ROSEWOOD};
	/** The facilities that are one of a kind, by their name in lower case. */
	private static final Map<String, Integer> NAMED = new HashMap<>();

	static
	{
		NAMED.put("rope trawling net", ItemID.SAILING_SKILLGUIDE_ROPE_TRAWLING_NET);
		NAMED.put("linen trawling net", ItemID.SAILING_SKILLGUIDE_LINEN_TRAWLING_NET);
		NAMED.put("hemp trawling net", ItemID.SAILING_SKILLGUIDE_HEMP_TRAWLING_NET);
		NAMED.put("cotton trawling net", ItemID.SAILING_SKILLGUIDE_COTTON_TRAWLING_NET);
		NAMED.put("salvaging station", ItemID.SAILING_SKILLGUIDE_SALVAGING_STATION);
		NAMED.put("chum station", ItemID.SAILING_SKILLGUIDE_CHUM_STATION);
		NAMED.put("advanced chum station", ItemID.SAILING_SKILLGUIDE_CHUM_STATION_ADVANCED);
		NAMED.put("chum spreader", ItemID.SAILING_SKILLGUIDE_CHUM_SPREADER);
		NAMED.put("fathom stone", ItemID.SAILING_SKILLGUIDE_FATHOM_STONE);
		NAMED.put("fathom pearl", ItemID.SAILING_SKILLGUIDE_FATHOM_PEARL);
		NAMED.put("range", ItemID.SAILING_SKILLGUIDE_RANGE);
		NAMED.put("keg", ItemID.SAILING_SKILLGUIDE_KEG);
		NAMED.put("anchor", ItemID.SAILING_SKILLGUIDE_ANCHOR);
		NAMED.put("wind catcher", ItemID.SAILING_SKILLGUIDE_WIND_CATCHER);
		NAMED.put("gale catcher", ItemID.SAILING_SKILLGUIDE_GALE_CATCHER);
		NAMED.put("crystal extractor", ItemID.SAILING_SKILLGUIDE_CRYSTAL_EXTRACTOR);
		NAMED.put("inoculation station", ItemID.SAILING_SKILLGUIDE_FACILITY_INOCULATION_STATION);
		NAMED.put("teleport focus", ItemID.SAILING_SKILLGUIDE_TELEPORTATION_FOCUS);
		NAMED.put("greater teleport focus", ItemID.SAILING_SKILLGUIDE_TELEPORTATION_FOCUS_GREATER);
		NAMED.put("ballistic attractor", ItemID.SAILING_SKILLGUIDE_BALLISTIC_ATTRACTOR);
		NAMED.put("bosun's workbench", ItemID.SAILING_SKILLGUIDE_BOSUNS_WORKBENCH);
		NAMED.put("eternal brazier", ItemID.SAILING_SKILLGUIDE_BOAT_ETERNAL_BRAZIER);
	}

	private PartPictures()
	{
	}

	/** The item that pictures {@code part}; -1 when none is known. */
	static int item(Part part)
	{
		if (part == null)
		{
			return -1;
		}
		final int tier = Math.min(6, Math.max(0, Recommend.rank(part)));
		switch (part.table)
		{
			case HULL:
				return HULLS[tier];
			case HELM:
				return HELMS[tier];
			case SAIL:
				return MASTS[tier];
			case KEEL:
				return KEELS[tier];
			default:
				break;
		}
		final Integer named = NAMED.get(part.name.toLowerCase(Locale.ROOT).trim());
		if (named != null)
		{
			return named;
		}
		final String family = part.family();
		if (Families.CANNON.equals(family))
		{
			return CANNONS[tier];
		}
		if (Families.HOOK.equals(family))
		{
			return HOOKS[tier];
		}
		if (Families.CARGO.equals(family))
		{
			return HOLDS[tier];
		}
		return -1;
	}

	/**
	 * Whether a picture has anything in it: the game hands back an empty picture for an item whose model it has not
	 * loaded, and an empty square beside the words would read as a fault.
	 */
	static boolean drawn(Image picture)
	{
		if (!(picture instanceof BufferedImage))
		{
			return picture != null;
		}
		final BufferedImage b = (BufferedImage) picture;
		for (int py = 0; py < b.getHeight(); py++)
		{
			for (int px = 0; px < b.getWidth(); px++)
			{
				if ((b.getRGB(px, py) >>> 24) != 0)
				{
					return true;
				}
			}
		}
		return false;
	}
}
