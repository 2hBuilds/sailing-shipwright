package com.sailingshipwright;

/**
 * What the box button is lit for, as the in-game overlays read it: the part and the check against the inventory and
 * the bank. It is there for as long as the button is lit; closing the bank turns it off. Built on the client thread whenever
 * the inventory, the bank or the boats change; immutable.
 */
final class GatherState
{
	/** The key of the lit button ({@link PanelModel#key}). */
	final String key;
	final String partName;
	final Gather gather;

	GatherState(String key, String partName, Gather gather)
	{
		this.key = key;
		this.partName = partName;
		this.gather = gather;
	}
}
