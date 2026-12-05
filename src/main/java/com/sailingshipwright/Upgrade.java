package com.sailingshipwright;

import java.util.Collections;
import java.util.List;

/** One slot's upgrade picture: what is there, what you can build, what comes after. Immutable. */
final class Upgrade
{
	enum State
	{
		/** {@code target} can be built now. */
		READY,
		/** No tier above can be built yet; {@code target} is the next one, a few levels away. */
		LOCKED,
		/** The best tier for your levels is built; {@code next} is the next tier, further off. */
		MAX,
		/** The top tier is built. */
		TOP
	}

	/** The tag on the drawing and the card: "A".."F" for a core part, hotspot numbers ("5", "3·4") for a facility. */
	final String tag;
	/** "HULL", "CANNON", "HOOKS ×2". */
	final String title;
	/** null for a facility. */
	final Slot slot;
	/** The hotspot indexes (0-based) a facility upgrade covers; empty for a core part. */
	final List<Integer> hotspots;
	/** null when the slot is empty (no brazier). */
	final Part current;
	/** READY: what to build; LOCKED: the next tier; else null. */
	final Part target;
	/** The tier after {@code target} (READY), or the next tier (MAX); null at the top. */
	final Part next;
	final State state;
	/** current -> target (READY, LOCKED), else empty. */
	final List<StatDelta.Change> changes;
	/** Every tier of this part, in the game's order (the ladder); {@code current} and {@code target} are among them. */
	final List<Part> tiers;
	/**
	 * true when {@code target} is a tier the player picked on the ladder, not the one the plugin proposes
	 * ({@link Ladder#ahead}): the card then compares the built tier with it.
	 */
	final boolean ahead;

	Upgrade(String tag, String title, Slot slot, List<Integer> hotspots, Part current, Part target, Part next,
		State state, List<StatDelta.Change> changes, List<Part> tiers, boolean ahead)
	{
		this.tiers = Collections.unmodifiableList(tiers);
		this.ahead = ahead;
		this.tag = tag;
		this.title = title;
		this.slot = slot;
		this.hotspots = Collections.unmodifiableList(hotspots);
		this.current = current;
		this.target = target;
		this.next = next;
		this.state = state;
		this.changes = changes;
	}

	/** How many hotspots this facility upgrade covers (2 for both hooks). */
	int count()
	{
		return Math.max(1, hotspots.size());
	}

	boolean isCargo()
	{
		return slot == null && current != null && Families.CARGO.equals(current.family());
	}

	/** "Sailing 72, 2 to go" (or Construction) for a LOCKED or MAX upgrade's next tier; "" otherwise. */
	String lockText(Levels levels)
	{
		final Part p = state == State.LOCKED ? target : next;
		return p == null ? "" : lockText(p, levels);
	}

	/** The level a part still needs: the skill furthest short, "Sailing 72, 2 to go"; "" when both are met. */
	static String lockText(Part p, Levels levels)
	{
		final int sGap = p.sailing - levels.sailing;
		final int cGap = p.construction - levels.construction;
		if (sGap <= 0 && cGap <= 0)
		{
			return "";
		}
		return sGap >= cGap
			? "Sailing " + p.sailing + ", " + sGap + " to go"
			: "Construction " + p.construction + ", " + cGap + " to go";
	}

	/** The one-line effect for a row. */
	String summary()
	{
		final Part p = target != null ? target : next;
		return p == null ? "" : Wording.summary(changes, p);
	}
}
