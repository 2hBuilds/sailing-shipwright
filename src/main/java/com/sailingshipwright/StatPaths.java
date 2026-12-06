package com.sailingshipwright;

import java.util.ArrayList;
import java.util.List;

/**
 * What raises one of a boat's stats next (the user's pick "4 + 2 + 1", 2026-12-05): for every part and built facility
 * of the boat, the best tier you can build now that raises the stat, and the first tier after it that raises it
 * further but needs a level you do not have. The stats block marks a stat with a green arrow when something can be
 * built for it now, says the list when the mouse rests on the stat, and pins it open on a click.
 */
final class StatPaths
{
	/** One way up for a stat. */
	static final class Step
	{
		final Upgrade upgrade;
		/** The tier that raises the stat. */
		final Part tier;
		/** How much, compared with what is built: "+30", "+25%", "+2t"; a second stat of the cell joins it ("cap +0.5"). */
		final String amount;
		final boolean ready;
		/** "upgrade", or the level that unlocks it as the ladder writes it ("lvl 67", "lvl C75"). */
		final String when;

		Step(Upgrade upgrade, Part tier, String amount, boolean ready, String when)
		{
			this.upgrade = upgrade;
			this.tier = tier;
			this.amount = amount;
			this.ready = ready;
			this.when = when;
		}

		/** "Hull > camphor". */
		String what()
		{
			final String title = upgrade.title;
			return title.substring(0, 1) + title.substring(1).toLowerCase(java.util.Locale.ROOT) + " > " + tier.tier();
		}

		@Override
		public String toString()
		{
			return what() + " " + amount + " " + when;
		}
	}

	private StatPaths()
	{
	}

	/**
	 * The steps for a stat: {@code kind} is the stat, {@code also} a second stat shown in the same cell (the speed
	 * cap beside the base speed) or null. Ready steps come first, in the boat's own order of parts; then the locked
	 * ones, the nearest level first.
	 */
	static List<Step> steps(PanelModel.BoatView view, Stats.Kind kind, Stats.Kind also, Levels levels)
	{
		final List<Step> ready = new ArrayList<>();
		final List<Step> locked = new ArrayList<>();
		for (Upgrade u : view.upgrades)
		{
			final int at = u.current == null ? -1 : u.tiers.indexOf(u.current);
			Part best = null;
			for (int i = at + 1; i < u.tiers.size(); i++)
			{
				final Part p = u.tiers.get(i);
				if (p.buildable(levels) && !amount(u.current, p, kind, also).isEmpty())
				{
					best = p;
				}
			}
			if (best != null)
			{
				ready.add(new Step(u, best, amount(u.current, best, kind, also), true, "upgrade"));
			}
			// The first tier a level away that raises the stat beyond what can be built now.
			final Part from = best != null ? best : u.current;
			for (int i = Math.max(at, best == null ? at : u.tiers.indexOf(best)) + 1; i < u.tiers.size(); i++)
			{
				final Part p = u.tiers.get(i);
				if (!p.buildable(levels) && !amount(from, p, kind, also).isEmpty())
				{
					locked.add(new Step(u, p, amount(u.current, p, kind, also), false, "lvl " + Ladder.unlocks(p, levels)));
					break;
				}
			}
		}
		locked.sort((a, b) -> Integer.compare(UpgradeFinder.gap(a.tier, levels), UpgradeFinder.gap(b.tier, levels)));
		ready.addAll(locked);
		return ready;
	}

	/** Whether something that can be built now raises the stat: the green arrow. */
	static boolean readyNow(List<Step> steps)
	{
		return !steps.isEmpty() && steps.get(0).ready;
	}

	/**
	 * How much {@code to} raises the stat over {@code from}: the change's chip (or its short words when it has no
	 * number), the second stat's joined as "cap +0.5"; "" when it raises neither. A change that costs you is not a
	 * raise.
	 */
	static String amount(Part from, Part to, Stats.Kind kind, Stats.Kind also)
	{
		String main = "";
		String second = "";
		for (StatDelta.Change c : StatDelta.between(from, to))
		{
			if (c.worse || c.kind == null)
			{
				continue;
			}
			final String words = c.chip.isEmpty() ? c.brief : c.chip;
			if (c.kind == kind)
			{
				main = words;
			}
			else if (c.kind == also)
			{
				second = "cap " + words;
			}
		}
		return main.isEmpty() ? second : second.isEmpty() ? main : main + " · " + second;
	}
}
