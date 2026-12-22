package com.sailingshipwright;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.banktags.BankTag;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.eq;

/**
 * The inventory check's saw and hammer: a facility is built with them. The scenario is a facility needing 4 camphor
 * planks and 8 adamantite bars.
 */
public class GatherToolsTest
{
	private static final int[] SAWS = {ItemID.POH_SAW, ItemID.WEARABLE_SAW, ItemID.WEARABLE_SAW_OFFHAND,
		ItemID.EYEGLO_CRYSTAL_SAW};
	private static final int[] HAMMERS = {ItemID.HAMMER, ItemID.IMCANDO_HAMMER, ItemID.IMCANDO_HAMMER_OFFHAND};

	private final FakeGameData game = FakeGameData.exampleAccount();

	/** Item ids to quantities, given side by side. */
	private static Map<Integer, Integer> items(int... idQty)
	{
		final Map<Integer, Integer> out = new HashMap<>();
		for (int i = 0; i < idQty.length; i += 2)
		{
			out.merge(idQty[i], idQty[i + 1], Integer::sum);
		}
		return out;
	}

	/** The materials carried, plus {@code extra} in the inventory. */
	private static Map<Integer, Integer> carried(int... extra)
	{
		final Map<Integer, Integer> out = items(FakeGameData.CAMPHOR_PLANK, 4, FakeGameData.ADAMANTITE_BAR, 8);
		items(extra).forEach((k, v) -> out.merge(k, v, Integer::sum));
		return out;
	}

	private static Holdings holdings(Map<Integer, Integer> inventory, Map<Integer, Integer> worn, Map<Integer, Integer> bank,
		int freeSlots)
	{
		return new Holdings(bank, inventory, new HashMap<>(), worn, freeSlots, true, 0L, true);
	}

	private Gather gather(Holdings h, boolean facility)
	{
		final List<Part.Need> needs = java.util.Arrays.asList(new Part.Need(FakeGameData.CAMPHOR_PLANK, 4),
			new Part.Need(FakeGameData.ADAMANTITE_BAR, 8));
		return Gather.of(needs, 1, h, game::itemName, game::stackable, facility);
	}

	private Gather facility(Map<Integer, Integer> inventory, Map<Integer, Integer> worn, Map<Integer, Integer> bank)
	{
		return gather(holdings(inventory, worn, bank, 10), true);
	}

	private static List<String> missing(Gather g)
	{
		return g.missingTools().stream().map(t -> t.kind.word).collect(Collectors.toList());
	}

	private static List<GatherBoxOverlay.Line> box(Gather g)
	{
		return GatherBoxOverlay.lines(new GatherState("k", "Part", g));
	}

	@Test
	public void t1MaterialsAloneDoNotBuildAFacility()
	{
		final Gather g = facility(carried(), items(), items());
		assertFalse(g.ready());
		assertEquals(java.util.Arrays.asList("saw", "hammer"), missing(g));
		assertEquals("free at the shipyard", g.missingTools().get(0).words());
		assertEquals("free at the shipyard", g.missingTools().get(1).words());
	}

	@Test
	public void t2WithASawAndAHammerItIsReady()
	{
		final Gather g = facility(carried(ItemID.POH_SAW, 1, ItemID.HAMMER, 1), items(), items());
		assertTrue(g.ready());
		assertTrue(missing(g).isEmpty());
		assertEquals("ready to build", g.errand());
	}

	@Test
	public void t3EveryVersionCountsCarriedOrWorn()
	{
		for (int saw : SAWS)
		{
			assertTrue(Tools.is(saw));
			assertEquals(Collections.singletonList("hammer"), missing(facility(carried(saw, 1), items(), items())));
			assertEquals(Collections.singletonList("hammer"), missing(facility(carried(), items(saw, 1), items())));
		}
		for (int hammer : HAMMERS)
		{
			assertTrue(Tools.is(hammer));
			assertEquals(Collections.singletonList("saw"), missing(facility(carried(hammer, 1), items(), items())));
			assertEquals(Collections.singletonList("saw"), missing(facility(carried(), items(hammer, 1), items())));
		}
	}

	@Test
	public void t4ANotedHammerDoesNotCount()
	{
		final Holdings h = new Holdings(items(), carried(ItemID.HAMMER, 1), items(ItemID.HAMMER, 1), items(), 10, true, 0L, true);
		assertEquals(java.util.Arrays.asList("saw", "hammer"), missing(gather(h, true)));
	}

	@Test
	public void t5AHammerInTheBankIsToTake()
	{
		final Gather g = facility(carried(ItemID.POH_SAW, 1), items(), items(ItemID.HAMMER, 1));
		assertEquals("in bank", g.missingTools().get(0).words());
		assertEquals("At the bank: take 1 hammer.", g.errand());
		final GatherItemsOverlay.Mark mark = GatherItemsOverlay.mark(g, ItemID.HAMMER, true, 1, false);
		assertEquals("1", mark.text);
		assertEquals(GatherItemsOverlay.ORANGE, mark.colour);
		assertFalse(mark.outline);
		assertNull("a placeholder holds none", GatherItemsOverlay.mark(g, ItemID.HAMMER, true, 0, false));
		assertNull("carried: no mark on the saw in the bank", GatherItemsOverlay.mark(g, ItemID.POH_SAW, true, 1, false));
	}

	@Test
	public void t6OnlyThePreferredVersionInTheBankIsMarked()
	{
		final Gather g = facility(carried(ItemID.POH_SAW, 1), items(),
			items(ItemID.IMCANDO_HAMMER_OFFHAND, 1, ItemID.IMCANDO_HAMMER, 1));
		assertEquals(ItemID.IMCANDO_HAMMER, g.missingTools().get(0).itemId);
		assertEquals("1", GatherItemsOverlay.mark(g, ItemID.IMCANDO_HAMMER, true, 1, false).text);
		assertNull(GatherItemsOverlay.mark(g, ItemID.IMCANDO_HAMMER_OFFHAND, true, 1, false));
	}

	@Test
	public void t7SlotsForToolsMissingCarriedAndWorn()
	{
		// 4 planks and 8 bars take 12 slots, all filled.
		final Gather none = facility(carried(), items(), items());
		assertEquals(14, none.slotsNeeded());
		assertEquals(12, none.slotsFilled());
		final Gather carriedBoth = facility(carried(ItemID.POH_SAW, 1, ItemID.HAMMER, 1), items(), items());
		assertEquals(14, carriedBoth.slotsNeeded());
		assertEquals(14, carriedBoth.slotsFilled());
		final Gather wornBoth = facility(carried(), items(ItemID.WEARABLE_SAW, 1, ItemID.IMCANDO_HAMMER_OFFHAND, 1), items());
		assertEquals(12, wornBoth.slotsNeeded());
		assertEquals(12, wornBoth.slotsFilled());
		assertEquals(1, gather(holdings(carried(), items(), items(), 1), true).slotsShort());
	}

	@Test
	public void t8AHullNeedsNoTools()
	{
		final Gather g = gather(holdings(carried(), items(), items(), 10), false);
		assertTrue(g.tools.isEmpty());
		assertTrue(g.ready());
		assertEquals(12, g.slotsNeeded());
		assertNull(GatherItemsOverlay.mark(g, ItemID.HAMMER, true, 1, false));
	}

	@Test
	public void t9TheMissingBoxListsToolsAfterMaterialsAndBeforeSlots()
	{
		final Gather g = gather(holdings(items(FakeGameData.CAMPHOR_PLANK, 4), items(), items(ItemID.POH_SAW, 1), 0), true);
		final List<GatherBoxOverlay.Line> lines = box(g);
		assertEquals(4, lines.size());
		assertEquals(FakeGameData.ADAMANTITE_BAR, lines.get(0).itemId);
		assertLine(lines.get(1), ItemID.POH_SAW, "Saw", "in bank", new Color(163, 163, 163));
		assertLine(lines.get(2), ItemID.HAMMER, "Hammer", "free at the shipyard", new Color(255, 201, 74));
		assertTrue(lines.get(3).text.startsWith("Free up "));

		assertTrue("held: no row, All good", box(facility(carried(ItemID.POH_SAW, 1, ItemID.HAMMER, 1), items(), items())).isEmpty());
		assertEquals("materials carried, no tools: not All good", 2, box(facility(carried(), items(), items())).size());
	}

	private static void assertLine(GatherBoxOverlay.Line line, int item, String text, String note, Color colour)
	{
		assertEquals(item, line.itemId);
		assertEquals(text, line.text);
		assertEquals(note, line.note);
		assertEquals(colour, line.noteColour);
	}

	private String bars()
	{
		return game.itemName(FakeGameData.ADAMANTITE_BAR).toLowerCase(java.util.Locale.ROOT);
	}

	@Test
	public void t10TheErrandsWording()
	{
		assertEquals("Free at the shipyard: a hammer.",
			facility(carried(ItemID.POH_SAW, 1), items(), items()).errand());
		assertEquals("Free at the shipyard: a saw and a hammer.", facility(carried(), items(), items()).errand());
		assertEquals("At the bank: take 8 " + bars() + " + 1 saw.",
			facility(items(FakeGameData.CAMPHOR_PLANK, 4, ItemID.HAMMER, 1), items(),
				items(FakeGameData.ADAMANTITE_BAR, 8, ItemID.POH_SAW, 1)).errand());
		assertEquals("Still to get: 8 " + bars() + ". Free at the shipyard: a saw.",
			facility(items(FakeGameData.CAMPHOR_PLANK, 4, ItemID.HAMMER, 1), items(), items()).errand());
	}

	@Test
	public void t11ThePluginFollowsWhatIsWornAndShowsTheToolsInTheBank() throws Exception
	{
		final GameFlowTest flow = new GameFlowTest();
		flow.setUp();
		flow.state(net.runelite.api.GameState.LOGGED_IN);
		final PanelModel m = flow.tick();
		flow.toggle(flow.cannonKey(m));
		assertTrue(box(flow.plugin.gatherState().gather).stream().anyMatch(l -> "Hammer".equals(l.text)));

		flow.plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.WORN, GameFlowTest.container(ItemID.HAMMER, 1)));
		flow.tick();
		final List<GatherBoxOverlay.Line> lines = box(flow.plugin.gatherState().gather);
		assertFalse(lines.stream().anyMatch(l -> "Hammer".equals(l.text)));
		assertTrue(lines.stream().anyMatch(l -> "Saw".equals(l.text)));

		final ArgumentCaptor<BankTag> tag = ArgumentCaptor.forClass(BankTag.class);
		Mockito.verify(flow.tagManager).registerTag(eq(SailingShipwrightPlugin.BANK_TAG), tag.capture());
		assertTrue(tag.getValue().contains(ItemID.EYEGLO_CRYSTAL_SAW));
		assertTrue("held or not", tag.getValue().contains(ItemID.HAMMER));

		PanelModel.BoatView sloop = null;
		for (PanelModel.BoatView v : flow.plugin.lastModel().boats)
		{
			if (v.boat.type == Boat.SLOOP)
			{
				sloop = v;
			}
		}
		final Upgrade hull = sloop.upgrades.stream()
			.filter(u -> u.target != null && u.target.table != PartTable.FACILITY && !u.target.materials.isEmpty())
			.findFirst().orElseThrow(AssertionError::new);
		flow.show("U:" + hull.tag);
		flow.settle();
		flow.toggle(PanelModel.key(sloop.boat, hull));
		assertTrue(flow.plugin.gatherState().gather.tools.isEmpty());
		assertFalse(tag.getValue().contains(ItemID.EYEGLO_CRYSTAL_SAW));
	}

	@Test
	public void t12TheCarryTableHasARowForAMissingToolAndTheWordsFit()
	{
		final FakeGameData data = FakeGameData.exampleAccount();
		final Holdings none = holdings(items(), items(), items(ItemID.POH_SAW, 1), 10);
		final PanelModel model = PanelModel.build(data, new PartCatalog(data), new Levels(70, 65), none,
			new SailingShipwrightConfig()
			{
			}, null);
		final Part part = model.boats.get(0).road.now.stream().map(r -> r.part)
			.filter(p -> p.table == PartTable.FACILITY && !p.materials.isEmpty()).findFirst().orElseThrow(AssertionError::new);
		for (int percent : new int[]{175, 200})
		{
			final float zoom = percent / 100f;
			final Graphics2D g = new BufferedImage(400, 800, BufferedImage.TYPE_INT_ARGB).createGraphics();
			final Ink ink = new Ink(g, Math.round(225 / zoom), true, null);
			ink.zoom = zoom;
			ink.spoken = new ArrayList<>();
			ink.starts = new ArrayList<>();
			final float x = BuildList.FRAME_X + 2f;
			final float w = BuildList.frameWidth(ink, ink.width) - 4f;
			MaterialsTable.paintCarry(ink, model, model.materials.gather(part, 1), part, x, 0f, w);
			for (String words : new String[]{"saw", "in bank", "hammer", "free at the shipyard"})
			{
				final int at = ink.spoken.indexOf(words);
				assertTrue(percent + ": " + words + " in " + ink.spoken, at >= 0);
				final float end = ink.starts.get(at) + Ink.width(g, Ink.ui(RowDetails.WORDS, false, 0f), words);
				assertTrue(percent + ": " + words + " ends at " + end + " of " + (x + w), end <= x + w);
			}

			ink.spoken.clear();
			ink.starts.clear();
			final Holdings both = holdings(items(ItemID.POH_SAW, 1, ItemID.HAMMER, 1), items(), items(), 10);
			MaterialsTable.paintCarry(ink, model, Gather.of(part.materials, 1, both, data::itemName, data::stackable, true),
				part, x, 0f, w);
			assertFalse(ink.spoken.contains("saw"));
			assertFalse(ink.spoken.contains("hammer"));
			g.dispose();
		}
	}
}
