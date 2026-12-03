package com.sailingshipwright;

import net.runelite.api.gameval.DBTableID.SailingBoat;

/** The core part slots of a boat, with their callout letters. The cargo hold (E) is a facility hotspot instead. */
enum Slot
{
	HULL("A", "HULL", PartTable.HULL, SailingBoat.COL_HULL_OPTION, false),
	SAILS("B", "MAST & SAILS", PartTable.SAIL, SailingBoat.COL_SAIL_OPTION, false),
	KEEL("C", "KEEL", PartTable.KEEL, SailingBoat.COL_KEEL_OPTION, false),
	HELM("D", "HELM", PartTable.HELM, SailingBoat.COL_STEERING_OPTION, false),
	BRAZIER("F", "BRAZIER", PartTable.BRAZIER, SailingBoat.COL_BRAZIER_OPTION, true);

	/** The letter on the drawing's callout and the card's tag. */
	final String letter;
	final String title;
	final PartTable table;
	/** The boat type's option list column. */
	final int optionColumn;
	/** true: the varbit is 0 for empty and v for option v-1 (brazier); false: the varbit is the option index. */
	final boolean mayBeEmpty;

	Slot(String letter, String title, PartTable table, int optionColumn, boolean mayBeEmpty)
	{
		this.letter = letter;
		this.title = title;
		this.table = table;
		this.optionColumn = optionColumn;
		this.mayBeEmpty = mayBeEmpty;
	}

	/** The slot's varbit for boat slot index {@code i} (0..4). */
	int varbit(int i)
	{
		switch (this)
		{
			case HULL:
				return BoatVarbits.HULL[i];
			case SAILS:
				return BoatVarbits.SAIL[i];
			case KEEL:
				return BoatVarbits.KEEL[i];
			case HELM:
				return BoatVarbits.STEERING[i];
			default:
				return BoatVarbits.BRAZIER[i];
		}
	}
}
