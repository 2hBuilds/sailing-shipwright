package com.sailingshipwright;

/** Small readers for DB field values, which arrive as Integer, Boolean, Long or String. */
final class Rows
{
	private Rows()
	{
	}

	/** The value as an int: a number, a boolean as 1 / 0, else {@code otherwise}. */
	static int asInt(Object value, int otherwise)
	{
		if (value instanceof Number)
		{
			return ((Number) value).intValue();
		}
		if (value instanceof Boolean)
		{
			return (Boolean) value ? 1 : 0;
		}
		return otherwise;
	}

	/** The field's first element as an int, or {@code otherwise} when the field is empty. */
	static int firstInt(Object[] values, int otherwise)
	{
		return values == null || values.length == 0 ? otherwise : asInt(values[0], otherwise);
	}

	/** The field's first element as a string, or "" when there is none. */
	static String firstString(Object[] values)
	{
		return values == null || values.length == 0 || values[0] == null ? "" : String.valueOf(values[0]);
	}

	/** Every element as an int (non-numbers as -1). */
	static int[] ints(Object[] values)
	{
		if (values == null)
		{
			return new int[0];
		}
		final int[] out = new int[values.length];
		for (int i = 0; i < values.length; i++)
		{
			out[i] = asInt(values[i], -1);
		}
		return out;
	}
}
