package com.sailingshipwright;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * What a part's tier says to the mouse: the card shown when it rests on a tier dot of an opened row, and the wiki
 * pages a right-click on a name offers.
 */
final class PartCard
{
	private PartCard()
	{
	}

	/** What a tier of the ladder says when the mouse rests on it: its level, what it changes, its materials. */
	static HoverCard.Content tierCard(PanelModel model, Upgrade u, Ladder.Rung r, String hint)
	{
		final List<Object[]> rows = new java.util.ArrayList<>();
		final StringBuilder words = new StringBuilder();
		for (StatDelta.Change c : StatDelta.between(u.current, r.part))
		{
			if (c.isNumber())
			{
				rows.add(new Object[]{sentenceCase(c.label), c.before + " > " + c.after, c.worse ? HoverCard.RED : HoverCard.GREEN});
			}
			else
			{
				words.append(words.length() == 0 ? "" : "; ").append(c.words);
			}
		}
		for (Materials.Line l : model.materials.lines(r.part.materials, u.count()))
		{
			rows.add(new Object[]{l.name, Materials.amount(l.have) + " / " + Materials.amount(l.need),
				l.status() == Materials.Status.ALL ? HoverCard.GREEN : l.status() == Materials.Status.SOME ? HoverCard.ORANGE
					: HoverCard.RED});
		}
		final String lock = Upgrade.lockText(r.part, model.levels);
		return new HoverCard.Content(r.part.name, null, lock.isEmpty() ? "You can build this" : "Needs " + lock, rows,
			words.toString(), hint);
	}

	private static String sentenceCase(String label)
	{
		return label.isEmpty() ? label : label.substring(0, 1) + label.substring(1).toLowerCase(Locale.ROOT);
	}

	static List<String> wiki(PanelModel model, String name)
	{
		return model.wikiOnRightClick ? Collections.singletonList(name) : Collections.emptyList();
	}
}
