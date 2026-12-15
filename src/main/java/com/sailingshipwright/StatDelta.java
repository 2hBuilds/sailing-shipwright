package com.sailingshipwright;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * What swapping one part for another does, stat by stat, in the game's own display formulas (client scripts
 * 8848-8855; runelite-api.md 4c). Every display formula of the plugin lives here.
 */
final class StatDelta
{
	/** One changed stat: its label, before and after as shown, the delta chip and a short form for one-line rows. */
	static final class Change
	{
		/** null for a cannon's numbers and the keel's creatures. */
		final Stats.Kind kind;
		final String label;
		final String before;
		final String after;
		/** The chip: "+25%", "x2", "+60", "+3t"; "" for none. */
		final String chip;
		/** Plain words for a change with no number ("opens crystal-flecked waters"); "" for a number row. */
		final String words;
		/** The short form for a one-line row: "speed 2.0→2.5", "storms Full". */
		final String brief;
		/** true when the change costs you (a higher recovery fee): drawn as a cost, not in the effect's amber. */
		final boolean worse;

		Change(Stats.Kind kind, String label, String before, String after, String chip, String words, String brief)
		{
			this(kind, label, before, after, chip, words, brief, false);
		}

		Change(Stats.Kind kind, String label, String before, String after, String chip, String words, String brief,
			boolean worse)
		{
			this.worse = worse;
			this.kind = kind;
			this.label = label;
			this.before = before;
			this.after = after;
			this.chip = chip;
			this.words = words;
			this.brief = brief;
		}

		boolean isNumber()
		{
			return words.isEmpty();
		}

		@Override
		public String toString()
		{
			return isNumber() ? label + " " + before + " -> " + after + " " + chip : words;
		}
	}

	private static final String[] STORM = {"None", "Partial", "Full"};
	private static final String[] RAPIDS = {"None", "Gentle", "Strong", "Powerful", "Deadly"};
	/** The crystallised helm's share of damage taken (OSRS Wiki, Helm; boats-and-parts.md 3.2). */
	private static final String[] CRYSTAL_HELM = {"100%", "66%", "33%"};

	private StatDelta()
	{
	}

	/** Speed and speed cap: value / 128, one decimal (192 -> "1.5"). */
	static String speed(int value)
	{
		return String.format(Locale.ROOT, "%.1f", value / 128.0);
	}

	/** Acceleration: bonus / 128 + 0.5 (0 -> "0.5", 64 -> "1.0"). */
	static String acceleration(int bonus)
	{
		return String.format(Locale.ROOT, "%.1f", bonus / 128.0 + 0.5);
	}

	/**
	 * Armour as the wiki's "flat armour", the damage every hit loses: 400 -> "4"; none -> "None". Positive, so more armour
	 * reads as a bigger number like every other stat (the user, 2026-12-15: "Why is armour negative").
	 */
	static String armour(int armour)
	{
		final int flat = armour / 100;
		return flat == 0 ? "None" : String.valueOf(flat);
	}

	static String storm(int level)
	{
		return STORM[clamp(level, STORM.length)];
	}

	static String rapids(int level)
	{
		return RAPIDS[clamp(level, RAPIDS.length)];
	}

	static String crystalHelm(int level)
	{
		return CRYSTAL_HELM[clamp(level, CRYSTAL_HELM.length)];
	}

	private static int clamp(int i, int n)
	{
		return Math.max(0, Math.min(n - 1, i));
	}

	/** A rise as a percentage, "×2" when it doubles: 2.0 -> 2.5 "+25%", 1.5 -> 2.5 "+67%". */
	static String ratioChip(double before, double after)
	{
		if (before <= 0)
		{
			return "";
		}
		if (Math.abs(after - 2 * before) < 1e-9)
		{
			return "×2";
		}
		final long pct = Math.round((after - before) / before * 100);
		return (pct >= 0 ? "+" : "") + pct + "%";
	}

	private static String signed(int n)
	{
		return (n >= 0 ? "+" : "") + n;
	}

	/** The order changes are listed in: speed first, as the pictures read. */
	private static final Stats.Kind[] ORDER = {
		Stats.Kind.BASE_SPEED, Stats.Kind.SPEED_CAP, Stats.Kind.ACCELERATION, Stats.Kind.BOOST, Stats.Kind.HP,
		Stats.Kind.ARMOUR, Stats.Kind.CARGO, Stats.Kind.STORM, Stats.Kind.RAPIDS, Stats.Kind.CRYSTAL_HELM,
		Stats.Kind.FETID, Stats.Kind.CRYSTAL_FLECKED, Stats.Kind.TANGLED_KELP, Stats.Kind.ICY_SEAS,
		Stats.Kind.WIND_MOTES, Stats.Kind.AMMO_SAVE, Stats.Kind.AUTO_REPAIR, Stats.Kind.RECOVERY_COST};

	/** The changes from {@code now} (null = nothing built) to {@code next}, in a fixed order. */
	static List<Change> between(Part now, Part next)
	{
		final Stats a = now == null ? Stats.NONE : now.stats;
		final Stats b = next.stats;
		final List<Change> out = new ArrayList<>();
		for (Stats.Kind kind : ORDER)
		{
			final int x = a.get(kind);
			final int y = b.get(kind);
			if (x != y)
			{
				final Change c = change(kind, x, y, next.table);
				if (c != null)
				{
					out.add(now == null && c.isNumber() ? fresh(c) : c);
				}
			}
		}
		if (next.combat != null)
		{
			final Part.Combat ca = now == null ? null : now.combat;
			final int d0 = ca == null ? 0 : ca.damage;
			final int a0 = ca == null ? 0 : ca.accuracy;
			if (d0 != next.combat.damage)
			{
				out.add(new Change(null, "RANGED STR", String.valueOf(d0), String.valueOf(next.combat.damage),
					signed(next.combat.damage - d0), "", "ranged str " + (ca == null ? "" : d0 + " → ") + next.combat.damage));
			}
			if (a0 != next.combat.accuracy)
			{
				out.add(new Change(null, "ACCURACY", String.valueOf(a0), String.valueOf(next.combat.accuracy),
					signed(next.combat.accuracy - a0), "", "accuracy " + (ca == null ? "" : a0 + " → ") + next.combat.accuracy));
			}
		}
		final int flatBefore = a.get(Stats.Kind.ARMOUR) / 100;
		final int flatAfter = b.get(Stats.Kind.ARMOUR) / 100;
		final List<String> blocked = Wording.newlyBlocked(flatBefore, flatAfter);
		if (!blocked.isEmpty())
		{
			final String w = "fully blocks " + String.join(", ", blocked);
			out.add(new Change(null, "", "", "", "", w, w));
		}
		return Collections.unmodifiableList(out);
	}

	private static Change change(Stats.Kind kind, int x, int y, PartTable table)
	{
		switch (kind)
		{
			case HP:
			{
				final String label = table == PartTable.HULL ? "HULL HP" : table == PartTable.KEEL ? "KEEL HP" : "HITPOINTS";
				return new Change(kind, label, String.valueOf(x), String.valueOf(y), signed(y - x), "", "HP " + signed(y - x));
			}
			case BASE_SPEED:
				return new Change(kind, "BASE SPEED", speed(x), speed(y), ratioChip(x, y), "",
					"speed " + speed(x) + "→" + speed(y));
			case SPEED_CAP:
				return new Change(kind, "SPEED CAP", speed(x), speed(y), (y >= x ? "+" : "-") + speed(Math.abs(y - x)), "",
					"cap " + speed(y));
			case ACCELERATION:
			{
				final String chip = ratioChip(x / 128.0 + 0.5, y / 128.0 + 0.5);
				return new Change(kind, "ACCELERATION", acceleration(x), acceleration(y), chip, "",
					"acceleration " + (chip.equals("×2") ? "×2" : acceleration(x) + "→" + acceleration(y)));
			}
			case BOOST:
				return new Change(kind, "WIND BOOST", String.valueOf(x), String.valueOf(y), signed(y - x) + "t", "",
					"wind " + signed(y - x) + "t");
			case ARMOUR:
				return new Change(kind, "ARMOUR", armour(x), armour(y), signed(y / 100 - x / 100), "",
					"armour " + armour(x) + "→" + armour(y));
			case CARGO:
				return new Change(kind, "CARGO SLOTS", String.valueOf(x), String.valueOf(y), signed(y - x), "",
					x + " → " + y + " cargo slots (" + signed(y - x) + ")");
			case STORM:
				return new Change(kind, "STORMS", storm(x), storm(y), "", "",
					"storms " + storm(y));
			case RAPIDS:
				return new Change(kind, "RAPIDS", rapids(x), rapids(y), "", "", "rapids " + rapids(x) + " → " + rapids(y));
			case CRYSTAL_HELM:
				return words(kind, "crystallised helm takes " + crystalHelm(y) + " damage");
			case FETID:
				return y > x ? words(kind, "opens fetid waters") : null;
			case CRYSTAL_FLECKED:
				return y > x ? words(kind, "opens crystal-flecked waters") : null;
			case TANGLED_KELP:
				return y > x ? words(kind, "immune to tangled kelp") : null;
			case ICY_SEAS:
				return y > x ? words(kind, "opens icy seas") : null;
			case WIND_MOTES:
				return new Change(kind, "WIND MOTES", String.valueOf(x), String.valueOf(y), signed(y - x), "",
					"stores " + y + " wind motes");
			case AMMO_SAVE:
				return new Change(kind, "AMMO SAVED", x + "%", y + "%", signed(y - x) + "%", "",
					y + "% of fired cannonballs come back");
			case AUTO_REPAIR:
				return words(kind, "crew repair the boat with repair kits from the cargo hold");
			case RECOVERY_COST:
				// The extra fee to recover the boat if it capsizes: a cost of the bigger hull, never a gain.
				return new Change(kind, "RECOVERY FEE", "+" + x + "%", "+" + y + "%", signed(y - x) + "%", "",
					"recovery fee +" + y + "%", y > x);
			default:
				return null;
		}
	}

	/** A change on a free spot reads as the new thing's own number: "cargo slots 160", not "0 → 160". */
	private static Change fresh(Change c)
	{
		final String brief = c.kind == Stats.Kind.CARGO ? c.after + " cargo slots"
			: c.kind == Stats.Kind.AMMO_SAVE || c.kind == Stats.Kind.WIND_MOTES ? c.brief
			: c.label.toLowerCase(Locale.ROOT) + " " + c.after;
		return new Change(c.kind, c.label, c.before, c.after, c.chip, c.words, brief, c.worse);
	}

	private static Change words(Stats.Kind kind, String w)
	{
		return new Change(kind, "", "", "", "", w, w);
	}
}
