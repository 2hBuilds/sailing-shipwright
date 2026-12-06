package com.sailingshipwright;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** {@link IconSwap}: the order of the toolbar's calls, with fakes in place of the toolbar. */
public class IconSwapTest
{
	private final List<String> log = new ArrayList<>();
	private final List<Runnable> queued = new ArrayList<>();
	private String current = "old";

	private IconSwap<String> swapper()
	{
		return new IconSwap<>(b -> log.add("remove " + b), b -> log.add("add " + b), b -> log.add("open " + b),
			() -> current, queued::add);
	}

	private void runQueued()
	{
		final List<Runnable> now = new ArrayList<>(queued);
		queued.clear();
		now.forEach(Runnable::run);
	}

	@Test
	public void showingPanelIsOpenedAfterTheAdd()
	{
		current = "new";
		swapper().swap("old", "new", true);
		assertEquals(List.of("remove old", "add new"), log);
		assertEquals(1, queued.size());
		runQueued();
		assertEquals(List.of("remove old", "add new", "open new"), log);
	}

	@Test
	public void notShowingMeansNoOpen()
	{
		current = "new";
		swapper().swap("old", "new", false);
		assertTrue(queued.isEmpty());
		assertEquals(List.of("remove old", "add new"), log);
	}

	@Test
	public void swappingTwiceLeavesOneButtonAndOpensOnlyTheLast()
	{
		final IconSwap<String> swap = swapper();
		swap.swap("a", "b", true);
		current = "c";
		swap.swap("b", "c", true);
		runQueued();
		assertEquals(List.of("remove a", "add b", "remove b", "add c", "open c"), log);
	}
}
