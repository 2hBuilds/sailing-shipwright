package com.sailingshipwright;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.overlay.OverlayPosition;
import org.junit.Test;
import org.mockito.Mockito;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * What the lit box button draws on items and in the Missing box (frozen 2026-12-04; changed the same day at the
 * user's request: everything stays for as long as the button is lit, nothing flashes or fades). The scenario of GatherTest: a
 * hull needing 10 hull parts, 300 nails, 20 swamp tar and 5 lead bars; the inventory holds the 10 parts, 120 nails
 * and 5 NOTED lead bars; the bank holds 400 nails and 2,072 swamp tar.
 */
public class GatherMarksTest
{
	private final FakeGameData game = FakeGameData.exampleAccount();

	private static final List<Part.Need> HULL = Arrays.asList(
		new Part.Need(FakeGameData.CAMPHOR_HULL_PARTS, 10), new Part.Need(FakeGameData.ADAMANTITE_NAILS, 300),
		new Part.Need(FakeGameData.SWAMP_TAR, 20), new Part.Need(FakeGameData.LEAD_BAR, 5));

	private Gather gather(int freeSlots)
	{
		final int[] invIds = {FakeGameData.CAMPHOR_HULL_PARTS, FakeGameData.ADAMANTITE_NAILS, FakeGameData.LEAD_BAR_NOTED};
		final int[] invQty = {10, 120, 5};
		final int[] bankIds = {FakeGameData.ADAMANTITE_NAILS, FakeGameData.SWAMP_TAR};
		final int[] bankQty = {400, 2072};
		return Gather.of(HULL, 1, new Holdings(Holdings.count(game, bankIds, bankQty), Holdings.count(game, invIds, invQty),
			Holdings.countNoted(game, invIds, invQty), Collections.emptyMap(), freeSlots, true, 0L, true), game::itemName, game::stackable, false);
	}

	private static GatherItemsOverlay.Mark bank(Gather g, int item, int quantity)
	{
		return GatherItemsOverlay.mark(g, item, true, quantity, false);
	}

	private static GatherItemsOverlay.Mark carried(Gather g, int item, boolean note)
	{
		return GatherItemsOverlay.mark(g, item, false, 1, note);
	}

	@Test
	public void m1ABankItemShowsHowManyToTakeOut()
	{
		final Gather g = gather(16);
		final GatherItemsOverlay.Mark nails = bank(g, FakeGameData.ADAMANTITE_NAILS, 400);
		assertEquals("180", nails.text);
		assertEquals(GatherItemsOverlay.ORANGE, nails.colour);
		assertFalse("a number only, no outline", nails.outline);
		assertEquals("20", bank(g, FakeGameData.SWAMP_TAR, 2072).text);
	}

	@Test
	public void m2NothingOnABankItemThatIsNotNeededOrNotThere()
	{
		final Gather g = gather(16);
		assertNull("carried in full", bank(g, FakeGameData.CAMPHOR_HULL_PARTS, 3));
		assertNull("a placeholder holds none", bank(g, FakeGameData.SWAMP_TAR, 0));
		assertNull("not a material", bank(g, FakeGameData.ROPE, 6));
		assertNull("the bars are carried as notes: nothing to take", bank(g, FakeGameData.LEAD_BAR, 9));
	}

	@Test
	public void m3ANotedMaterialIsMarkedToUnNote()
	{
		final Gather g = gather(16);
		final GatherItemsOverlay.Mark note = carried(g, FakeGameData.LEAD_BAR, true);
		assertEquals("N", note.text);
		assertEquals(GatherItemsOverlay.AMBER, note.colour);
		assertTrue(note.outline);
	}

	@Test
	public void m4ACarriedMaterialIsGreenAndOneStillShortIsOrange()
	{
		// Changed 2026-12-04 at the user's request: the marks stay for as long as the button is lit (they flashed).
		final Gather g = gather(16);
		final GatherItemsOverlay.Mark ok = carried(g, FakeGameData.CAMPHOR_HULL_PARTS, false);
		assertEquals(GatherItemsOverlay.GREEN, ok.colour);
		assertEquals("", ok.text);
		assertTrue(ok.outline);
		final GatherItemsOverlay.Mark shortOf = carried(g, FakeGameData.ADAMANTITE_NAILS, false);
		assertEquals(GatherItemsOverlay.ORANGE, shortOf.colour);
		assertTrue(shortOf.outline);
	}

	@Test
	public void m5ThingsThatAreNotPartOfTheBuildAreLeftAloneWhenThereIsRoom()
	{
		final Gather g = gather(16);
		assertEquals(0, g.slotsShort());
		assertNull(carried(g, FakeGameData.ROPE, false));
		assertNull(carried(g, FakeGameData.MAHOGANY_PLANK, false));
	}

	@Test
	public void m6OtherThingsAreMarkedOnlyWhenTheBuildNeedsTheirRoom()
	{
		// The build takes 10 + 1 + 1 + 5 = 17 slots; 11 are filled, so 6 more are needed.
		final Gather cramped = gather(2);
		assertTrue(cramped.slotsShort() > 0);
		final GatherItemsOverlay.Mark rope = carried(cramped, FakeGameData.ROPE, false);
		assertEquals(GatherItemsOverlay.RED, rope.colour);
		assertEquals("", rope.text);
		assertTrue(rope.outline);
		assertNull("a hammer is never in the way", carried(cramped, ItemID.HAMMER, false));
		assertNull("nor a saw", carried(cramped, ItemID.POH_SAW, false));
	}

	@Test
	public void m7ASawOrAHammerIsATool()
	{
		assertTrue(Tools.is(ItemID.POH_SAW));
		assertTrue(Tools.is(ItemID.EYEGLO_CRYSTAL_SAW));
		assertTrue(Tools.is(ItemID.WEARABLE_SAW));
		assertTrue(Tools.is(ItemID.HAMMER));
		assertTrue(Tools.is(ItemID.IMCANDO_HAMMER));
		assertFalse(Tools.is(ItemID.PLANK_SACK));
	}

	@Test
	public void m8TheMissingBoxListsWhatIsNotCarriedAndWhereItIs()
	{
		final GatherState s = new GatherState("k", "Camphor hull", gather(16));
		final List<GatherBoxOverlay.Line> lines = GatherBoxOverlay.lines(s);
		assertEquals("nails, tar and lead bars; the hull parts are carried", 3, lines.size());
		assertEquals(FakeGameData.ADAMANTITE_NAILS, lines.get(0).itemId);
		assertEquals("x180", lines.get(0).text);
		assertEquals("in bank", lines.get(0).note);
		assertEquals("x20", lines.get(1).text);
		assertEquals("x5", lines.get(2).text);
		assertEquals("un-note 5 at a bank", lines.get(2).note);
	}

	@Test
	public void m9TheMissingBoxSaysWhatTheBankLacksAndWhenSlotsAreShort()
	{
		final List<Part.Need> needs = Arrays.asList(new Part.Need(FakeGameData.ADAMANTITE_NAILS, 600),
			new Part.Need(FakeGameData.ROPE, 2), new Part.Need(FakeGameData.CAMPHOR_HULL_PARTS, 14));
		final int[] invIds = {FakeGameData.CAMPHOR_HULL_PARTS, FakeGameData.ADAMANTITE_NAILS};
		final int[] invQty = {10, 120};
		final int[] bankIds = {FakeGameData.ADAMANTITE_NAILS, FakeGameData.CAMPHOR_HULL_PARTS};
		final int[] bankQty = {400, 9};
		final Gather g = Gather.of(needs, 1, new Holdings(Holdings.count(game, bankIds, bankQty), Holdings.count(game, invIds, invQty),
			Holdings.countNoted(game, invIds, invQty), Collections.emptyMap(), 1, true, 0L, true), game::itemName, game::stackable, false);
		final List<GatherBoxOverlay.Line> lines = GatherBoxOverlay.lines(new GatherState("k", "Part", g));
		assertEquals("x480", lines.get(0).text);
		assertEquals("600 needed, 520 owned: the bank cannot cover it", "bank has 400, 80 short", lines.get(0).note);
		assertEquals("x2", lines.get(1).text);
		assertEquals("not in bank", lines.get(1).note);
		assertEquals("x4", lines.get(2).text);
		assertEquals("in bank", lines.get(2).note);
		// 2 ropes and 4 hull parts need 6 free slots; 1 is free.
		assertEquals("Free up 5 slots", lines.get(3).text);
		assertEquals(-1, lines.get(3).itemId);
	}

	@Test
	public void m11TheMissingBoxSitsLeftOfTheInventoryBottomsLevel()
	{
		// Changed 2026-12-04 at the user's request: one default place, bank open or closed (it moved beside the bank).
		final Point anchor = GatherBoxOverlay.anchor(new Rectangle(1300, 700, 190, 260), false, null);
		assertEquals("its right edge is just left of the inventory", 1300 - 10, anchor.x);
		assertEquals("its bottom is the inventory's bottom", 700 + 260, anchor.y);
		assertNull("the inventory never seen: no place yet", GatherBoxOverlay.anchor(null, false, null));
	}

	@Test
	public void m12TheBoxDoesNotMoveWhenTheBankOpensOrTheInventoryIsHidden()
	{
		final Point closed = GatherBoxOverlay.anchor(new Rectangle(1300, 700, 190, 260), false, null);
		// The bank opens and the game reports the inventory 15 px further right (seen in game, 2026-12-04): kept.
		assertEquals(closed, GatherBoxOverlay.anchor(new Rectangle(1315, 700, 190, 260), true, closed));
		// Another side tab: no inventory to go by, kept.
		assertEquals(closed, GatherBoxOverlay.anchor(null, false, closed));
		assertEquals(closed, GatherBoxOverlay.anchor(null, true, closed));
		// The bank closed and the inventory somewhere else (the window was resized): the box follows it.
		assertEquals(900 - 10, GatherBoxOverlay.anchor(new Rectangle(900, 400, 190, 260), false, closed).x);
		// The very first reading comes with the bank already open: taken, and put right when the bank closes.
		final Point first = GatherBoxOverlay.anchor(new Rectangle(1315, 700, 190, 260), true, null);
		assertEquals(1315 - 10, first.x);
		assertEquals(closed, GatherBoxOverlay.anchor(new Rectangle(1300, 700, 190, 260), false, first));
	}

	@Test
	public void m13APlaceThatIsNotOnTheCanvasIsPassedOver()
	{
		assertNull("never drawn: no place yet", GatherBoxOverlay.onCanvas(new Rectangle(-1, -1, 0, 0), 765, 503));
		assertNull("off the right edge", GatherBoxOverlay.onCanvas(new Rectangle(700, 10, 200, 100), 765, 503));
		assertNull(GatherBoxOverlay.onCanvas(null, 765, 503));
		final Rectangle bank = new Rectangle(12, 2, 488, 334);
		assertEquals(bank, GatherBoxOverlay.onCanvas(bank, 765, 503));
	}

	/** One frame as RuneLite's overlay renderer draws a dynamic, movable overlay (OverlayRenderer, client 1.13.9). */
	private static void frame(GatherBoxOverlay overlay, BufferedImage canvas)
	{
		final Rectangle bounds = overlay.getBounds();
		final Point location = overlay.getPreferredLocation() != null ? new Point(overlay.getPreferredLocation())
			: new Point(bounds.x, bounds.y);
		final Graphics2D g = canvas.createGraphics();
		g.translate(location.x, location.y);
		bounds.setLocation(location);
		final Dimension size = overlay.render(g);
		g.dispose();
		if (size != null)
		{
			bounds.setSize(size);
		}
		else
		{
			bounds.setSize(0, 0);
		}
	}

	private static boolean painted(BufferedImage canvas, int x, int y)
	{
		return (canvas.getRGB(x, y) >>> 24) != 0;
	}

	@Test
	public void m14TheBoxKeepsItsPlaceWhenTheBankOpensAndGoesWhereItIsDragged()
	{
		final Widget inventory = Mockito.mock(Widget.class);
		Mockito.when(inventory.getBounds()).thenReturn(new Rectangle(1300, 700, 190, 260));
		final Client client = Mockito.mock(Client.class);
		Mockito.when(client.getCanvasWidth()).thenReturn(1600);
		Mockito.when(client.getCanvasHeight()).thenReturn(1000);
		Mockito.when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(inventory);
		final GatherState[] lit = {new GatherState("k", "Camphor hull", gather(16))};
		final boolean[] bank = {false};
		final GatherBoxOverlay overlay = new GatherBoxOverlay(client, () -> lit[0], () -> bank[0], game::itemImage);
		assertEquals(OverlayPosition.DYNAMIC, overlay.getPosition());
		assertTrue("the player can drag it", overlay.isMovable());
		assertFalse("it never snaps into a corner", overlay.isSnappable());

		// The first frame already draws at the default place, not at the corner the renderer starts it in.
		BufferedImage canvas = new BufferedImage(1600, 1000, BufferedImage.TYPE_INT_ARGB);
		frame(overlay, canvas);
		final Rectangle home = new Rectangle(overlay.getBounds());
		assertEquals(1300 - GatherBoxOverlay.WIDTH - 10, home.x);
		assertEquals("bottoms level", 700 + 260, home.y + home.height);
		assertEquals(GatherBoxOverlay.WIDTH, home.width);
		assertTrue(painted(canvas, home.x + 3, home.y + 3));
		assertFalse("nothing at the corner", painted(canvas, 3, 3));

		// The bank opens and the game reports the inventory 15 px further right: the box stays exactly where it was.
		bank[0] = true;
		Mockito.when(inventory.getBounds()).thenReturn(new Rectangle(1315, 700, 190, 260));
		canvas = new BufferedImage(1600, 1000, BufferedImage.TYPE_INT_ARGB);
		frame(overlay, canvas);
		assertEquals(home, overlay.getBounds());
		assertTrue(painted(canvas, home.x + 3, home.y + 3));

		// Another side tab hides the inventory with the bank closed again: still exactly there.
		bank[0] = false;
		Mockito.when(inventory.getBounds()).thenReturn(new Rectangle(1300, 700, 190, 260));
		Mockito.when(inventory.isHidden()).thenReturn(true);
		canvas = new BufferedImage(1600, 1000, BufferedImage.TYPE_INT_ARGB);
		frame(overlay, canvas);
		assertEquals(home, overlay.getBounds());

		// The player drags it: it is drawn where they put it, and stays there with the bank closed again.
		overlay.setPreferredLocation(new Point(200, 300));
		Mockito.when(inventory.isHidden()).thenReturn(false);
		canvas = new BufferedImage(1600, 1000, BufferedImage.TYPE_INT_ARGB);
		frame(overlay, canvas);
		assertEquals(new Point(200, 300), overlay.getBounds().getLocation());
		assertTrue(painted(canvas, 203, 303));
		assertFalse(painted(canvas, home.x + 3, home.y + 3));

		// Put back (RuneLite's reset clears the dragged place): the default again.
		overlay.setPreferredLocation(null);
		canvas = new BufferedImage(1600, 1000, BufferedImage.TYPE_INT_ARGB);
		frame(overlay, canvas);
		assertEquals(home, overlay.getBounds());

		// The button goes out: nothing is drawn and there is nothing to hover or drag.
		lit[0] = null;
		canvas = new BufferedImage(1600, 1000, BufferedImage.TYPE_INT_ARGB);
		frame(overlay, canvas);
		assertTrue(overlay.getBounds().isEmpty());
		assertFalse(painted(canvas, home.x + 3, home.y + 3));
	}

	private static Gather.Row row(int need, int carried, int noted, int bank)
	{
		return new Gather.Row(FakeGameData.ROPE, "Rope", need, carried, noted, bank, false);
	}

	@Test
	public void m15EveryMissingOneIsAccountedFor()
	{
		// Changed 2026-12-04 at the user's request: "x6, un-note 5" left the sixth unexplained.
		assertEquals("all of it noted", "un-note 5 at a bank", GatherBoxOverlay.where(row(5, 0, 5, 0)));
		assertEquals("six needed, five noted, the sixth in the bank", "un-note 5, take 1", GatherBoxOverlay.where(row(6, 0, 5, 3)));
		assertEquals("the sixth is nowhere", "un-note 5, 1 short", GatherBoxOverlay.where(row(6, 0, 5, 0)));
		assertEquals("un-note 5, take 1, 2 short", GatherBoxOverlay.where(row(8, 0, 5, 1)));
		assertEquals("in bank", GatherBoxOverlay.where(row(6, 2, 0, 9)));
		assertEquals("bank has 3, 1 short", GatherBoxOverlay.where(row(6, 2, 0, 3)));
		assertEquals("not in bank", GatherBoxOverlay.where(row(6, 2, 0, 0)));
		assertEquals("more notes than needed: only the needed ones", "un-note 4 at a bank", GatherBoxOverlay.where(row(6, 2, 9, 0)));
	}

	@Test
	public void m16TheBoxWidensForLongWordsAndNoFurtherThanItsLimit()
	{
		final BufferedImage scratch = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = scratch.createGraphics();
		final java.awt.FontMetrics small = g.getFontMetrics(net.runelite.client.ui.FontManager.getRunescapeSmallFont());
		for (Gather.Row r : new Gather.Row[]{row(5, 0, 5, 0), row(6, 0, 5, 3), row(6, 0, 5, 0), row(28, 0, 14, 9),
			row(600, 120, 0, 400), row(2500, 0, 0, 2072), row(6, 2, 0, 0), row(6, 2, 0, 9)})
		{
			final GatherState s = new GatherState("k", "Part", new Gather(Arrays.asList(r), Collections.emptyList(), 20));
			final List<GatherBoxOverlay.Line> lines = GatherBoxOverlay.lines(s);
			final int width = GatherBoxOverlay.width(g, lines);
			assertTrue(width >= GatherBoxOverlay.WIDTH && width <= GatherBoxOverlay.WIDEST);
			final String words = lines.get(0).note;
			// 48 px in for the picture, 6 px of edge on the right.
			assertTrue(words + " is " + small.stringWidth(words) + " wide, the box " + width, small.stringWidth(words) <= width - 48 - 6);
		}
		// Short words keep the usual width.
		final List<GatherBoxOverlay.Line> usual = GatherBoxOverlay.lines(new GatherState("k", "Part",
			new Gather(Arrays.asList(row(6, 2, 0, 9)), Collections.emptyList(), 20)));
		assertEquals(GatherBoxOverlay.WIDTH, GatherBoxOverlay.width(g, usual));
		g.dispose();
	}

	/**
	 * The user, 2026-12-21: the box's pictures looked "kind of off" beside the bank's. They were shrunk to 27 x 24, which
	 * drops whole rows of pixels; each is now drawn as the game made it, 36 x 32, one under the other.
	 */
	@Test
	public void m17ThePicturesAreDrawnAtTheirOwnSizeAndDoNotOverlap()
	{
		final BufferedImage picture = new BufferedImage(36, 32, BufferedImage.TYPE_INT_RGB);
		for (int py = 0; py < 32; py++)
		{
			for (int px = 0; px < 36; px++)
			{
				picture.setRGB(px, py, 0xff000000 | px * 7 << 16 | py * 8 << 8 | 200);
			}
		}
		final GatherState s = new GatherState("k", "Part",
			new Gather(Arrays.asList(row(6, 2, 0, 9), row(6, 2, 0, 0)), Collections.emptyList(), 0));
		final List<GatherBoxOverlay.Line> lines = GatherBoxOverlay.lines(s);
		assertEquals("two materials and the slots", 3, lines.size());
		final BufferedImage canvas = new BufferedImage(GatherBoxOverlay.WIDEST, GatherBoxOverlay.height(lines), BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = canvas.createGraphics();
		new GatherBoxOverlay(null, () -> s, () -> false, id -> picture)
			.paint(g, s, lines, 0, 0, GatherBoxOverlay.width(g, lines), canvas.getHeight());
		g.dispose();
		for (int line = 0; line < 2; line++)
		{
			for (int py = 0; py < 32; py++)
			{
				for (int px = 0; px < 36; px++)
				{
					assertEquals("line " + line + ", pixel " + px + "," + py, picture.getRGB(px, py),
						canvas.getRGB(6 + px, 37 + 34 * line + py));
				}
			}
		}
	}

	@Test
	public void m10NothingMissingLeavesTheBoxEmptyForAllGood()
	{
		final int[] invIds = {FakeGameData.ADAMANTITE_NAILS};
		final int[] invQty = {300};
		final Gather g = Gather.of(Arrays.asList(new Part.Need(FakeGameData.ADAMANTITE_NAILS, 300)), 1,
			new Holdings(Holdings.count(game, new int[0], new int[0]), Holdings.count(game, invIds, invQty),
				Holdings.countNoted(game, invIds, invQty), Collections.emptyMap(), 27, true, 0L, true), game::itemName,
			game::stackable, false);
		assertTrue(g.ready());
		assertTrue(GatherBoxOverlay.lines(new GatherState("k", "Part", g)).isEmpty());
	}
}
