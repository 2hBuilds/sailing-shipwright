package com.sailingshipwright;

import java.util.Locale;

/**
 * Which parts need a schematic before they can be built. The DB's requirement columns were not shown to say it
 * (prompt 3.5), so this is the OSRS Wiki's list, Lost schematics (boats-and-parts.md 3.7, fetched 2026-12-02), plus
 * the ballistic attractor (Ava) and the bosun's workbench (The Red Reef).
 */
final class Schematics
{
	private static final String[] NEEDED = {
		"salvaging station", "gale catcher", "rosewood hull", "rosewood cargo hold", "dragon helm",
		"dragon salvaging hook", "eternal brazier", "dragon cannon", "rosewood sail", "rosewood mast", "dragon keel",
		"ballistic attractor", "bosun's workbench"};

	private Schematics()
	{
	}

	static boolean needed(Part part)
	{
		final String name = part.name.toLowerCase(Locale.ROOT);
		for (String n : NEEDED)
		{
			if (name.startsWith(n) || name.contains(n))
			{
				return true;
			}
		}
		return false;
	}
}
