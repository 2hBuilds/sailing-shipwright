package com.sailingshipwright;

import java.util.ArrayList;
import java.util.List;

/**
 * The tier ladder of one upgrade: every tier of the part in the game's order, each marked as behind you, built,
 * ready to build or locked.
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
		/** What stands under the tier's name: "built", "upgrade", or the level that unlocks it ("52", "C61"). */
		final String under;

		Rung(Part part, Kind kind, String under)
		{
			this.part = part;
			this.kind = kind;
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
		for (int i = 0; i < u.tiers.size(); i++)
		{
			final Part p = u.tiers.get(i);
			final Kind kind = i < at ? Kind.PAST : i == at ? Kind.BUILT : p.buildable(levels) ? Kind.READY : Kind.LOCKED;
			final String under = kind == Kind.BUILT ? "built" : kind == Kind.READY ? "upgrade" : kind == Kind.LOCKED
				? unlocks(p, levels) : "";
			out.add(new Rung(p, kind, under));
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
	 * What the build list writes at the left of a row that needs a level: the Sailing level while Sailing is short (the
	 * road is ordered by it), and "C" and the Construction level only when Sailing is met and Construction is the one
	 * short.
	 */
	static String roadLevel(Part p, Levels levels)
	{
		return p.sailing > levels.sailing || p.construction <= levels.construction
			? String.valueOf(p.sailing) : "C" + p.construction;
	}

	/** {@link #roadLevel} with the skill spelled out, for tips and sentences: "Sailing 72", "Construction 75". */
	static String roadLevelWords(Part p, Levels levels)
	{
		final String l = roadLevel(p, levels);
		return l.startsWith("C") ? "Construction " + l.substring(1) : "Sailing " + l;
	}
}
