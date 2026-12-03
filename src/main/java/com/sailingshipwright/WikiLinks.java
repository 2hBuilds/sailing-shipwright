package com.sailingshipwright;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/** Links to the OSRS Wiki: its search jumps straight to a page whose name matches exactly. */
final class WikiLinks
{
	private static final String SEARCH = "https://oldschool.runescape.wiki/w/Special:Search?search=";

	private WikiLinks()
	{
	}

	static String searchUrl(String name)
	{
		try
		{
			return SEARCH + URLEncoder.encode(name.trim(), "UTF-8");
		}
		catch (UnsupportedEncodingException e)
		{
			// UTF-8 is always there.
			return SEARCH;
		}
	}
}
