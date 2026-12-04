package com.sailingshipwright;

import java.util.Locale;

/**
 * What the box button is lit for, as the in-game overlays read it: the part and the check against the inventory and
 * the bank. It is there for as long as the button is lit, bank open or closed. Built on the client thread whenever
 * the inventory, the bank or the boats change; immutable.
 */
final class GatherState
{
	/** The key of the lit button ({@link PanelModel#key}). */
	final String key;
	final String partName;
	final Gather gather;
	/** true for a facility: building it also needs a saw and a hammer (OSRS Wiki, Boat facilities). */
	final boolean facility;

	GatherState(String key, String partName, Gather gather, boolean facility)
	{
		this.key = key;
		this.partName = partName;
		this.gather = gather;
		this.facility = facility;
	}

	/** The name of the bank tag that shows this part's materials: lower case, as Bank Tags keeps its names. */
	String tagName()
	{
		return partName.toLowerCase(Locale.ROOT) + " materials";
	}
}
