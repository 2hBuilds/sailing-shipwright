package com.sailingshipwright;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The inventory check (frozen 2026-12-04). The scenario of the design pitches: a hull needing 10 hull parts, 300
 * nails, 20 swamp tar and 5 lead bars; the inventory holds the 10 parts, 120 nails and 5 NOTED lead bars; the bank
 * holds 400 nails and 2,072 swamp tar.
 */
public class GatherTest
{
	private final FakeGameData game = FakeGameData.exampleAccount();

	private static final List<Part.Need> HULL = Arrays.asList(
		new Part.Need(FakeGameData.CAMPHOR_HULL_PARTS, 10), new Part.Need(FakeGameData.ADAMANTITE_NAILS, 300),
		new Part.Need(FakeGameData.SWAMP_TAR, 20), new Part.Need(FakeGameData.LEAD_BAR, 5));

	private Holdings holdings(int[] invIds, int[] invQty, int[] bankIds, int[] bankQty, int freeSlots)
	{
		return new Holdings(Holdings.count(game, bankIds, bankQty), Holdings.count(game, invIds, invQty),
			Holdings.countNoted(game, invIds, invQty), Collections.emptyMap(), freeSlots, true, 0L, true);
	}

	private Holdings scenario()
	{
		// 10 parts fill 10 slots, the nails one, the noted bars one: 16 free.
		return holdings(
			new int[]{FakeGameData.CAMPHOR_HULL_PARTS, FakeGameData.ADAMANTITE_NAILS, FakeGameData.LEAD_BAR_NOTED}, new int[]{10, 120, 5},
			new int[]{FakeGameData.ADAMANTITE_NAILS, FakeGameData.SWAMP_TAR}, new int[]{400, 2072}, 16);
	}

	private Gather gather(List<Part.Need> needs, int times, Holdings h)
	{
		return Gather.of(needs, times, h, game::itemName, game::stackable, false);
	}

	@Test
	public void g1EachRowSaysWhatIsCarriedAndWhereTheRestIs()
	{
		final Gather g = gather(HULL, 1, scenario());
		final Gather.Row parts = g.row(FakeGameData.CAMPHOR_HULL_PARTS);
		assertTrue(parts.ok());
		assertEquals("", parts.tag());

		final Gather.Row nails = g.row(FakeGameData.ADAMANTITE_NAILS);
		assertEquals(120, nails.carried);
		assertEquals(180, nails.missing());
		assertEquals(180, nails.take());
		assertEquals(0, nails.lacking());
		assertEquals("bank 400", nails.tag());
		assertEquals(Materials.Status.SOME, nails.status());

		final Gather.Row tar = g.row(FakeGameData.SWAMP_TAR);
		assertEquals(0, tar.carried);
		assertEquals(20, tar.take());
		assertEquals("bank 2,072", tar.tag());
		assertEquals(Materials.Status.NONE, tar.status());

		final Gather.Row lead = g.row(FakeGameData.LEAD_BAR);
		assertEquals("a noted bar is not carried", 0, lead.carried);
		assertEquals(5, lead.noted);
		assertEquals(5, lead.unnote());
		assertEquals(0, lead.take());
		assertEquals("noted", lead.tag());

		assertEquals(1, g.carriedCount());
		assertFalse(g.ready());
	}

	@Test
	public void g2SlotsCountStacksOnce()
	{
		final Gather g = gather(HULL, 1, scenario());
		assertEquals("10 parts + nails + tar + 5 bars", 17, g.slotsNeeded());
		assertEquals("10 parts + the nails stack", 11, g.slotsFilled());
		assertEquals(0, g.slotsShort());
	}

	@Test
	public void g3TheErrandIsOnePlainLine()
	{
		assertEquals("At the bank: un-note 5 lead bar, take 180 adamantite nails + 20 swamp tar.",
			gather(HULL, 1, scenario()).errand());
	}

	@Test
	public void g4OwnedNowhereIsStillToGet()
	{
		final Holdings empty = holdings(new int[0], new int[0], new int[0], new int[0], 28);
		final Gather g = gather(Collections.singletonList(new Part.Need(FakeGameData.CAMPHOR_HULL_PARTS, 10)), 1, empty);
		assertEquals("-10", g.row(FakeGameData.CAMPHOR_HULL_PARTS).tag());
		assertEquals("Still to get: 10 camphor hull parts.", g.errand());
	}

	@Test
	public void g5EverythingCarriedUnnotedIsReady()
	{
		final Holdings h = holdings(
			new int[]{FakeGameData.CAMPHOR_HULL_PARTS, FakeGameData.ADAMANTITE_NAILS, FakeGameData.SWAMP_TAR, FakeGameData.LEAD_BAR},
			new int[]{10, 300, 25, 5}, new int[0], new int[0], 11);
		final Gather g = gather(HULL, 1, h);
		assertTrue(g.ready());
		assertEquals(4, g.carriedCount());
		assertEquals("ready to build", g.errand());
	}

	@Test
	public void g6TooFewFreeSlotsIsSaid()
	{
		final Holdings h = holdings(new int[0], new int[0], new int[]{FakeGameData.CAMPHOR_HULL_PARTS}, new int[]{10}, 2);
		final Gather g = gather(Collections.singletonList(new Part.Need(FakeGameData.CAMPHOR_HULL_PARTS, 10)), 1, h);
		assertEquals(8, g.slotsShort());
		assertEquals("At the bank: take 10 camphor hull parts. Free up 8 slots.", g.errand());
	}

	@Test
	public void g7BothHooksNeedTwice()
	{
		final Gather g = gather(Collections.singletonList(new Part.Need(FakeGameData.ADAMANTITE_BAR, 6)), 2,
			holdings(new int[]{FakeGameData.ADAMANTITE_BAR}, new int[]{8}, new int[0], new int[0], 20));
		assertEquals(12, g.row(FakeGameData.ADAMANTITE_BAR).need);
		assertEquals(4, g.row(FakeGameData.ADAMANTITE_BAR).lacking());
	}

	@Test
	public void g8ABankThatCoversOnlyPartLeavesTheRestLacking()
	{
		final Gather g = gather(Collections.singletonList(new Part.Need(FakeGameData.ADAMANTITE_NAILS, 300)), 1,
			holdings(new int[0], new int[0], new int[]{FakeGameData.ADAMANTITE_NAILS}, new int[]{100}, 28));
		final Gather.Row nails = g.row(FakeGameData.ADAMANTITE_NAILS);
		assertEquals(100, nails.take());
		assertEquals(200, nails.lacking());
		assertEquals("-200", nails.tag());
		assertEquals("At the bank: take 100 adamantite nails. Still to get: 200 adamantite nails.", g.errand());
	}

	@Test
	public void g9NotedAndUnnotedOfOneItemAreKeptApart()
	{
		final int[] ids = {FakeGameData.LEAD_BAR_NOTED, FakeGameData.LEAD_BAR};
		final int[] qty = {5, 2};
		final Map<Integer, Integer> noted = Holdings.countNoted(game, ids, qty);
		assertEquals(Integer.valueOf(5), noted.get(FakeGameData.LEAD_BAR));
		final Holdings h = new Holdings(new HashMap<>(), Holdings.count(game, ids, qty), noted, new HashMap<>(), 26, true, 0L, true);
		assertEquals("have still counts both, as before", 7, h.have(FakeGameData.LEAD_BAR));
		final Gather.Row lead = gather(Collections.singletonList(new Part.Need(FakeGameData.LEAD_BAR, 5)), 1, h).row(FakeGameData.LEAD_BAR);
		assertEquals(2, lead.carried);
		assertEquals(3, lead.unnote());
		assertEquals("noted", lead.tag());
	}

	@Test
	public void g10TheCheckIgnoresTheCountInventorySetting()
	{
		final Holdings off = new Holdings(scenario(), false);
		assertEquals("the setting only changes the HAVE column", 0, off.inventory(FakeGameData.CAMPHOR_HULL_PARTS));
		assertTrue(gather(HULL, 1, off).row(FakeGameData.CAMPHOR_HULL_PARTS).ok());
	}
}
