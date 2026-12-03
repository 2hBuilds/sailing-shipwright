package com.sailingshipwright;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * The per-account copy of the last bank seen, as one RS-profile config value: "&lt;epoch ms&gt;|id:qty,id:qty,...". Only
 * this codec lives here; the plugin reads and writes the key through {@code ConfigManager}.
 */
final class BankMemory
{
	static final String KEY = "bank";

	/** A decoded copy. */
	static final class Copy
	{
		final long seenAt;
		final Map<Integer, Integer> items;

		Copy(long seenAt, Map<Integer, Integer> items)
		{
			this.seenAt = seenAt;
			this.items = items;
		}
	}

	private BankMemory()
	{
	}

	static String encode(long seenAt, Map<Integer, Integer> items)
	{
		final StringBuilder sb = new StringBuilder().append(seenAt).append('|');
		boolean first = true;
		for (Map.Entry<Integer, Integer> e : new TreeMap<>(items).entrySet())
		{
			if (e.getValue() <= 0)
			{
				continue;
			}
			if (!first)
			{
				sb.append(',');
			}
			sb.append(e.getKey()).append(':').append(e.getValue());
			first = false;
		}
		return sb.toString();
	}

	/** The copy in {@code value}, or null when there is none or it does not read. */
	static Copy decode(String value)
	{
		if (value == null || value.isEmpty())
		{
			return null;
		}
		final int bar = value.indexOf('|');
		if (bar < 0)
		{
			return null;
		}
		try
		{
			final long seenAt = Long.parseLong(value.substring(0, bar));
			final Map<Integer, Integer> items = new HashMap<>();
			final String list = value.substring(bar + 1);
			if (!list.isEmpty())
			{
				for (String pair : list.split(","))
				{
					final int colon = pair.indexOf(':');
					items.put(Integer.parseInt(pair.substring(0, colon)), Integer.parseInt(pair.substring(colon + 1)));
				}
			}
			return new Copy(seenAt, items);
		}
		catch (RuntimeException e)
		{
			return null;
		}
	}
}
