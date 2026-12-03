package com.sailingshipwright;

import net.runelite.api.gameval.DBTableID;

/** The DB tables a part or facility row lives in, with the columns the plugin reads from each. */
enum PartTable
{
	KEEL(DBTableID.SailingBoatKeel.COL_NAME, DBTableID.SailingBoatKeel.COL_DESCRIPTION,
		DBTableID.SailingBoatKeel.COL_SAILING_REQUIREMENT, DBTableID.SailingBoatKeel.COL_CONSTRUCTION_REQUIREMENT,
		DBTableID.SailingBoatKeel.COL_MATERIAL, DBTableID.SailingBoatKeel.COL_FACILITY_STATS, -1),
	HULL(DBTableID.SailingBoatHull.COL_NAME, DBTableID.SailingBoatHull.COL_DESCRIPTION,
		DBTableID.SailingBoatHull.COL_SAILING_REQUIREMENT, DBTableID.SailingBoatHull.COL_CONSTRUCTION_REQUIREMENT,
		DBTableID.SailingBoatHull.COL_MATERIAL, DBTableID.SailingBoatHull.COL_FACILITY_STATS, -1),
	SAIL(DBTableID.SailingBoatSail.COL_NAME, DBTableID.SailingBoatSail.COL_DESCRIPTION,
		DBTableID.SailingBoatSail.COL_SAILING_REQUIREMENT, DBTableID.SailingBoatSail.COL_CONSTRUCTION_REQUIREMENT,
		DBTableID.SailingBoatSail.COL_MATERIAL, DBTableID.SailingBoatSail.COL_FACILITY_STATS, -1),
	HELM(DBTableID.SailingBoatSteering.COL_NAME, DBTableID.SailingBoatSteering.COL_DESCRIPTION,
		DBTableID.SailingBoatSteering.COL_SAILING_REQUIREMENT, DBTableID.SailingBoatSteering.COL_CONSTRUCTION_REQUIREMENT,
		DBTableID.SailingBoatSteering.COL_MATERIAL, DBTableID.SailingBoatSteering.COL_FACILITY_STATS, -1),
	BRAZIER(DBTableID.SailingBoatBrazier.COL_NAME, DBTableID.SailingBoatBrazier.COL_DESCRIPTION,
		DBTableID.SailingBoatBrazier.COL_SAILING_REQUIREMENT, DBTableID.SailingBoatBrazier.COL_CONSTRUCTION_REQUIREMENT,
		DBTableID.SailingBoatBrazier.COL_MATERIAL, DBTableID.SailingBoatBrazier.COL_FACILITY_STATS, -1),
	FACILITY(DBTableID.SailingBoatFacility.COL_NAME, DBTableID.SailingBoatFacility.COL_DESCRIPTION,
		DBTableID.SailingBoatFacility.COL_SAILING_REQUIREMENT, DBTableID.SailingBoatFacility.COL_CONSTRUCTION_REQUIREMENT,
		DBTableID.SailingBoatFacility.COL_MATERIAL, DBTableID.SailingBoatFacility.COL_FACILITY_STATS,
		DBTableID.SailingBoatFacility.COL_COMBAT_FACILITY_DATA);

	final int colName;
	final int colDescription;
	final int colSailing;
	final int colConstruction;
	final int colMaterial;
	final int colStats;
	/** -1 when the table has no such column. */
	final int colCombat;

	PartTable(int colName, int colDescription, int colSailing, int colConstruction, int colMaterial, int colStats,
		int colCombat)
	{
		this.colName = colName;
		this.colDescription = colDescription;
		this.colSailing = colSailing;
		this.colConstruction = colConstruction;
		this.colMaterial = colMaterial;
		this.colStats = colStats;
		this.colCombat = colCombat;
	}
}
