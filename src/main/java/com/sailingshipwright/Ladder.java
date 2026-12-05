package com.sailingshipwright;

import java.util.ArrayList;
import java.util.List;

/**
 * The tier ladder of one upgrade: every tier of the part in the game's order, each marked as behind you, built,
 * ready to build or locked; and the same upgrade looked at for a tier further up than the one the plugin proposes
 * ("looking ahead"), so its stats, levels and materials can be compared before the levels are there.
 */
final class Ladder
{
	enum Kind
	{
		/** A tier under the one on the boat. */
		PAST,
		/** The tier on the boat. */
		BUILT,
		/** Above the built tier, and your levels allow it. */
		READY,
		/** Above the built tier, a level short. */
		LOCKED
	}

	/** One tier on the ladder. */
	static final class Rung
	{
		final Part part;
		final Kind kind;
		/** true for the tier the card is showing (the proposed one, or the one picked). */
		final boolean shown;
		/** What stands under the tier's name: "built", "ready", or the level that unlocks it ("52", "C61"). */
		final String under;

		Rung(Part part, Kind kind, boolean shown, String under)
		{
			this.part = part;
			this.kind = kind;
			this.shown = shown;
			this.under = under;
		}
	}

	private Ladder()
	{
	}

	/** The rungs of an upgrade's ladder; empty when the part has one tier only. */
	static List<Rung> rungs(Upgrade u, Levels levels)
	{
		final List<Rung> out = new ArrayList<>();
		if (u.tiers.size() < 2)
		{
			return out;
		}
		final int at = u.current == null ? -1 : u.tiers.indexOf(u.current);
		final Part shown = u.target != null ? u.target : u.current;
		for (int i = 0; i < u.tiers.size(); i++)
		{
			final Part p = u.tiers.get(i);
			final Kind kind = i < at ? Kind.PAST : i == at ? Kind.BUILT : p.buildable(levels) ? Kind.READY : Kind.LOCKED;
			final String under = kind == Kind.BUILT ? "built" : kind == Kind.READY ? "ready" : kind == Kind.LOCKED
				? unlocks(p, levels) : "";
			out.add(new Rung(p, kind, p == shown && kind != Kind.BUILT, under));
		}
		return out;
	}

	/**
	 * The level that unlocks a tier, as short as the ladder needs it: the Sailing level, or "C" and the Construction
	 * level when Construction is the one further short.
	 */
	static String unlocks(Part p, Levels levels)
	{
		final int sGap = p.sailing - levels.sailing;
		final int cGap = p.construction - levels.construction;
		return cGap > sGap ? "C" + p.construction : String.valueOf(p.sailing);
	}

	/**
	 * The upgrade looked at for another tier: {@code row} is a tier above the built one. The result compares the
	 * built tier with that tier (ready when the levels allow it, locked when not) and is marked {@link Upgrade#ahead}
	 * unless it is the tier the plugin proposes anyway. Any other row gives the upgrade back unchanged.
	 */
	static Upgrade ahead(Upgrade u, int row, Levels levels)
	{
		final int at = u.current == null ? -1 : u.tiers.indexOf(u.current);
		for (int i = at + 1; i < u.tiers.size(); i++)
		{
			final Part p = u.tiers.get(i);
			if (p.row != row)
			{
				continue;
			}
			if (p == u.target)
			{
				return u;
			}
			return new Upgrade(u.tag, u.title, u.slot, u.hotspots, u.current, p, null,
				p.buildable(levels) ? Upgrade.State.READY : Upgrade.State.LOCKED, StatDelta.between(u.current, p), u.tiers, true);
		}
		return u;
	}

	/**
	 * The tier just under the one the card shows, when that tier is itself above the built one: what the shown tier
	 * is a step over ("+2 vs teak"). Null when the shown tier is the very next one, or nothing is shown.
	 */
	static Part before(Upgrade u)
	{
		if (u.target == null)
		{
			return null;
		}
		final int at = u.current == null ? -1 : u.tiers.indexOf(u.current);
		final int shown = u.tiers.indexOf(u.target);
		return shown - 1 > at && shown - 1 >= 0 ? u.tiers.get(shown - 1) : null;
	}
}
