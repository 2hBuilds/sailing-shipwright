package com.sailingshipwright;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The frozen tests of the prompt's section 7 (T22 is local: ConfigTest). The example account is FakeGameData's. */
public class LogicTest
{
	private static final Levels LEVELS = new Levels(70, 65);

	private FakeGameData game;

	@Before
	public void setUp()
	{
		game = FakeGameData.exampleAccount();
	}

	private FleetReader.Fleet fleet()
	{
		return FleetReader.read(game, new PartCatalog(game));
	}

	private Boat boat(int type)
	{
		return fleet().boats.stream().filter(b -> b.type == type).findFirst().orElseThrow(AssertionError::new);
	}

	private static Upgrade upgrade(List<Upgrade> list, String tag)
	{
		return list.stream().filter(u -> u.tag.equals(tag)).findFirst().orElseThrow(() -> new AssertionError("no " + tag));
	}

	private static StatDelta.Change change(Upgrade u, Stats.Kind kind)
	{
		return u.changes.stream().filter(c -> c.kind == kind).findFirst().orElseThrow(() -> new AssertionError("no " + kind));
	}

	private static boolean hasWords(Upgrade u, String words)
	{
		return u.changes.stream().anyMatch(c -> c.words.equals(words));
	}

	private Materials materials(Holdings h)
	{
		return new Materials(h, game::itemName);
	}

	@Test
	public void t01OwnedTypeAndQuestBoats()
	{
		assertEquals("Sloop", fleet().boats.get(0).typeName);
		assertEquals("Salty Sea Dog", fleet().boats.get(0).name);

		game.clearSlot(1);
		assertEquals(2, fleet().boats.size());
		assertTrue(fleet().boats.stream().noneMatch(b -> b.slot == 2));

		game.varbits.put(BoatVarbits.OWNED[4], 1);
		game.varbits.put(BoatVarbits.TYPE[4], 3);
		final FleetReader.Fleet f = fleet();
		assertEquals(3, f.boats.size());
		assertTrue(f.boats.get(2).temporary);
		assertEquals(2, f.visible(true).size());
		assertEquals(3, f.visible(false).size());
		assertEquals(2, f.owned());
	}

	@Test
	public void t02MahoganyHull()
	{
		final Part hull = boat(Boat.SLOOP).part(Slot.HULL);
		assertEquals("Mahogany hull", hull.name);
		assertEquals(100, hull.stats.get(Stats.Kind.HP));
		assertEquals("2.0", StatDelta.speed(hull.stats.get(Stats.Kind.BASE_SPEED)));
	}

	@Test
	public void t03HullMahoganyToCamphor()
	{
		final Upgrade u = upgrade(UpgradeFinder.forBoat(boat(Boat.SLOOP), LEVELS), "A");
		assertEquals(Upgrade.State.READY, u.state);
		assertEquals("Camphor hull", u.target.name);
		final StatDelta.Change speed = change(u, Stats.Kind.BASE_SPEED);
		assertEquals("2.0", speed.before);
		assertEquals("2.5", speed.after);
		assertEquals("+25%", speed.chip);
		assertEquals("+60", change(u, Stats.Kind.HP).chip);
		assertEquals(67, u.target.sailing);
		assertEquals(59, u.target.construction);
		assertTrue(u.target.buildable(LEVELS));
		assertEquals("Ironwood hull", u.next.name);
	}

	@Test
	public void t04SailsMahoganyToCamphor()
	{
		final Upgrade u = upgrade(UpgradeFinder.forBoat(boat(Boat.SLOOP), LEVELS), "B");
		final StatDelta.Change acc = change(u, Stats.Kind.ACCELERATION);
		assertEquals("0.5", acc.before);
		assertEquals("1.0", acc.after);
		assertEquals("x2", acc.chip);
		final StatDelta.Change boost = change(u, Stats.Kind.BOOST);
		assertEquals("27", boost.before);
		assertEquals("30", boost.after);
		assertEquals("+3t", boost.chip);
		final StatDelta.Change storm = change(u, Stats.Kind.STORM);
		assertEquals("Partial", storm.before);
		assertEquals("Full", storm.after);
	}

	@Test
	public void t05KeelMithrilToAdamant()
	{
		final Upgrade u = upgrade(UpgradeFinder.forBoat(boat(Boat.SLOOP), LEVELS), "C");
		final StatDelta.Change armour = change(u, Stats.Kind.ARMOUR);
		assertEquals("-4", armour.before);
		assertEquals("-6", armour.after);
		final StatDelta.Change hp = change(u, Stats.Kind.HP);
		assertEquals("90", hp.before);
		assertEquals("100", hp.after);
		assertTrue(hasWords(u, "opens crystal-flecked waters"));
		assertTrue(hasWords(u, "fully blocks bull sharks, mogres, ospreys, stingrays"));
	}

	@Test
	public void t06HelmLockedAtSeventy()
	{
		final Upgrade u = upgrade(UpgradeFinder.forBoat(boat(Boat.SLOOP), LEVELS), "D");
		assertEquals(Upgrade.State.LOCKED, u.state);
		assertEquals("Mithril helm", u.current.name);
		assertEquals("Adamant helm", u.target.name);
		assertEquals("Sailing 72, 2 to go", Upgrade.lockText(u.target, LEVELS));
		assertTrue(hasWords(u, "immune to tangled kelp"));
	}

	@Test
	public void t07TheRaft()
	{
		final Boat raft = boat(Boat.RAFT);
		assertFalse(raft.has(Slot.KEEL));
		assertEquals(1, raft.hotspots.size());
		final Upgrade u = upgrade(UpgradeFinder.forBoat(raft, LEVELS), "A");
		assertEquals("Oak hull", u.current.name);
		assertEquals("Camphor hull", u.target.name);
		final StatDelta.Change speed = change(u, Stats.Kind.BASE_SPEED);
		assertEquals("1.5", speed.before);
		assertEquals("2.5", speed.after);
		assertEquals("+67%", speed.chip);
		assertTrue(UpgradeFinder.forBoat(raft, LEVELS).stream().noneMatch(x -> "C".equals(x.tag)));
	}

	@Test
	public void t08FreeAndAbsentHotspots()
	{
		final Boat sloop = boat(Boat.SLOOP);
		assertEquals(13, sloop.hotspots.size());
		assertTrue(sloop.hotspots.get(4).free());
		assertFalse(sloop.hotspots.get(0).free());
		game.varbits.put(BoatVarbits.HOTSPOT[1][8], 1);
		assertEquals(7, boat(Boat.SKIFF).hotspots.size());
	}

	@Test
	public void t09BuiltFacilityIsOptionVMinusOne()
	{
		final Boat sloop = boat(Boat.SLOOP);
		final Boat.Hotspot h = sloop.hotspots.get(8);
		final int v = game.varbit(BoatVarbits.HOTSPOT[0][8]);
		assertEquals(h.options.get(v - 1), h.built);
		assertEquals("Steel cannon", h.built.name);
	}

	@Test
	public void t10CannonOnlySpot()
	{
		final Boat sloop = boat(Boat.SLOOP);
		final List<HotspotAdvisor.Option> options = HotspotAdvisor.options(sloop, sloop.hotspots.get(9), LEVELS, true);
		final List<String> names = options.stream().map(o -> o.part.name).collect(Collectors.toList());
		assertTrue(names.toString(), names.contains("Adamant cannon"));
		assertTrue(names.contains("Ballistic attractor"));
		assertTrue(names.stream().noneMatch(n -> n.contains("Range")));
		assertTrue(options.stream().filter(o -> o.part.name.equals("Ballistic attractor")).findFirst().get().schematic);
		assertFalse(options.stream().filter(o -> o.part.name.equals("Adamant cannon")).findFirst().get().schematic);

		game.spot(0, net.runelite.api.gameval.DBTableID.SailingBoat.Row.SAILING_BOAT_SLOOP, 6, game.cannon(4));
		final Boat two = boat(Boat.SLOOP);
		final List<HotspotAdvisor.Option> after = HotspotAdvisor.options(two, two.hotspots.get(9), LEVELS, true);
		assertTrue(after.stream().noneMatch(o -> o.part.family().equals(Families.CANNON)));
		assertTrue(after.stream().anyMatch(o -> o.part.name.equals("Ballistic attractor")));
	}

	@Test
	public void t11CargoHolds()
	{
		final StatDelta.Change sloop = change(upgrade(UpgradeFinder.forBoat(boat(Boat.SLOOP), LEVELS), "E"), Stats.Kind.CARGO);
		assertEquals("120", sloop.before);
		assertEquals("160", sloop.after);
		assertEquals("+40", sloop.chip);
		final StatDelta.Change skiff = change(upgrade(UpgradeFinder.forBoat(boat(Boat.SKIFF), LEVELS), "E"), Stats.Kind.CARGO);
		assertEquals("90", skiff.before);
		assertEquals("120", skiff.after);
		assertEquals("+30", skiff.chip);
	}

	@Test
	public void t12DisplayFormulas()
	{
		assertEquals("2.5", StatDelta.speed(320));
		assertEquals("2.0", StatDelta.speed(256));
		assertEquals("1.5", StatDelta.speed(192));
		assertEquals("1.0", StatDelta.acceleration(64));
		assertEquals("0.5", StatDelta.acceleration(0));
	}

	@Test
	public void t13SpecialPorts()
	{
		assertEquals("Capsized", FleetReader.place(game, 254));
		assertEquals("Lost", FleetReader.place(game, 253));
		assertEquals("Bottled", FleetReader.place(game, 255));
		assertEquals("Port Sarim", FleetReader.place(game, 3));
	}

	@Test
	public void t14LockedByConstruction()
	{
		final Upgrade keel = upgrade(UpgradeFinder.forBoat(boat(Boat.SLOOP), new Levels(70, 60)), "C");
		assertEquals(Upgrade.State.LOCKED, keel.state);
		assertEquals("Adamant keel", keel.target.name);
		assertEquals("Construction 62, 2 to go", Upgrade.lockText(keel.target, new Levels(70, 60)));
	}

	@Test
	public void t15HullMaterialsAgainstTheBank()
	{
		final Upgrade hull = upgrade(UpgradeFinder.forBoat(boat(Boat.SLOOP), LEVELS), "A");
		final Materials m = materials(FakeGameData.exampleHoldings());
		final List<Materials.Line> lines = m.lines(hull.target.materials, 1);
		final Map<Integer, Materials.Line> by = new HashMap<>();
		lines.forEach(l -> by.put(l.itemId, l));
		assertEquals(16, by.get(FakeGameData.LARGE_CAMPHOR_HULL_PARTS).have);
		assertEquals(Materials.Status.ALL, by.get(FakeGameData.LARGE_CAMPHOR_HULL_PARTS).status());
		final Materials.Line nails = by.get(FakeGameData.ADAMANTITE_NAILS);
		assertEquals(600, nails.need);
		assertEquals(450, nails.have);
		assertEquals(150, nails.shortBy());
		assertEquals(Materials.Status.SOME, nails.status());
		assertEquals(25, by.get(FakeGameData.SWAMP_TAR).need);
		assertEquals(120, by.get(FakeGameData.SWAMP_TAR).have);
		assertEquals(Materials.Status.ALL, by.get(FakeGameData.SWAMP_TAR).status());
		assertEquals(5, by.get(FakeGameData.LEAD_BAR).need);
		assertEquals(9, by.get(FakeGameData.LEAD_BAR).have);
		assertEquals(Materials.Status.ALL, by.get(FakeGameData.LEAD_BAR).status());
		assertEquals("three of the four are fully owned", 3, lines.stream().filter(l -> l.status() == Materials.Status.ALL).count());
		assertEquals("get 150 more adamantite nails, then build", m.verdict(lines, false));
	}

	@Test
	public void t16HooksAreJoinedAndTheirMaterialsCountTwice()
	{
		final List<Upgrade> ups = UpgradeFinder.forBoat(boat(Boat.SLOOP), LEVELS);
		final Materials m = materials(FakeGameData.exampleHoldings());
		final Upgrade hooks = ups.stream().filter(u -> u.title.startsWith("HOOKS")).findFirst().orElseThrow(AssertionError::new);
		assertEquals("3·4", hooks.tag);
		assertEquals(2, hooks.count());
		final Upgrade cannon = ups.stream().filter(u -> "CANNON".equals(u.title)).findFirst().orElseThrow(AssertionError::new);
		// Both hooks and the cannon take adamantite bars: 20 in all, 12 in hand, so the bars are short on the second part.
		final int need = m.lines(hooks.target.materials, hooks.count()).stream()
			.filter(l -> l.itemId == FakeGameData.ADAMANTITE_BAR).mapToInt(l -> l.need).sum()
			+ m.lines(cannon.target.materials, cannon.count()).stream()
			.filter(l -> l.itemId == FakeGameData.ADAMANTITE_BAR).mapToInt(l -> l.need).sum();
		assertEquals(20, need);
	}

	@Test
	public void t17NotedAndUnnotedCountOnce()
	{
		final Map<Integer, Integer> inv = Holdings.count(game,
			new int[]{FakeGameData.CAMPHOR_PLANK, FakeGameData.CAMPHOR_PLANK_NOTED}, new int[]{5, 20});
		assertEquals(1, inv.size());
		assertEquals(Integer.valueOf(25), inv.get(FakeGameData.CAMPHOR_PLANK));
		final Map<Integer, Integer> bank = Holdings.count(game,
			new int[]{FakeGameData.CAMPHOR_PLANK_NOTED}, new int[]{30});
		assertEquals(55, new Holdings(bank, inv, true, 0L, true).have(FakeGameData.CAMPHOR_PLANK));
	}

	@Test
	public void t18BankNeverSeen()
	{
		final Map<Integer, Integer> inv = new HashMap<>();
		inv.put(FakeGameData.ADAMANTITE_NAILS, 30);
		final Holdings h = new Holdings(new HashMap<>(), inv, false, 0L, true);
		assertFalse(h.bankSeen);
		assertEquals(30, h.have(FakeGameData.ADAMANTITE_NAILS));
		assertEquals(0, h.bank(FakeGameData.ADAMANTITE_NAILS));
	}

	@Test
	public void t19TheCannonSpotsOptionsAndWhatIsInHandOfEach()
	{
		final Boat sloop = boat(Boat.SLOOP);
		final List<HotspotAdvisor.Option> options = HotspotAdvisor.options(sloop, sloop.hotspots.get(9), LEVELS, true);
		final Materials m = materials(FakeGameData.exampleHoldings());
		final HotspotAdvisor.Option cannon = options.stream().filter(o -> o.part.name.equals("Adamant cannon"))
			.findFirst().orElseThrow(AssertionError::new);
		assertEquals("2nd", cannon.ordinal);
		final List<Materials.Line> cannonLines = m.lines(cannon.part.materials, 1);
		assertEquals("all three materials are in hand", cannonLines.size(),
			cannonLines.stream().filter(l -> l.status() == Materials.Status.ALL).count());
		final HotspotAdvisor.Option ba = options.stream().filter(o -> o.part.name.equals("Ballistic attractor"))
			.findFirst().orElseThrow(AssertionError::new);
		final List<Materials.Line> baLines = m.lines(ba.part.materials, 1);
		assertEquals(5, baLines.size());
		assertEquals("four of the five", 4, baLines.stream().filter(l -> l.status() == Materials.Status.ALL).count());
	}

	@Test
	public void t20TheSkiff()
	{
		final List<Upgrade> ups = UpgradeFinder.forBoat(boat(Boat.SKIFF), LEVELS);
		final String[] tags = {"A", "B", "C"};
		final int[] next = {81, 83, 85};
		for (int i = 0; i < 3; i++)
		{
			final Upgrade u = upgrade(ups, tags[i]);
			assertEquals(tags[i], Upgrade.State.MAX, u.state);
			assertEquals(next[i], u.next.sailing);
		}
		final List<Upgrade> ready = ups.stream().filter(u -> u.state == Upgrade.State.READY).collect(Collectors.toList());
		assertEquals(2, ready.size());
		assertEquals("Camphor cargo hold", upgrade(ups, "E").target.name);
		assertTrue(ready.stream().anyMatch(u -> u.target.name.equals("Advanced chum station")));
		assertEquals(Upgrade.State.LOCKED, upgrade(ups, "D").state);
	}

	@Test
	public void t21WikiSearchUrl()
	{
		assertEquals("https://oldschool.runescape.wiki/w/Special:Search?search=Large+camphor+hull+parts",
			WikiLinks.searchUrl("Large camphor hull parts"));
	}

	@Test
	public void t23SloopTotals()
	{
		final Stats t = boat(Boat.SLOOP).totals();
		assertEquals(190, t.get(Stats.Kind.HP));
		assertEquals("2.0", StatDelta.speed(t.get(Stats.Kind.BASE_SPEED)));
		assertEquals("3.5", StatDelta.speed(t.get(Stats.Kind.SPEED_CAP)));
		assertEquals("0.5", StatDelta.acceleration(t.get(Stats.Kind.ACCELERATION)));
		assertEquals(27, t.get(Stats.Kind.BOOST));
		assertEquals("-4", StatDelta.armour(t.get(Stats.Kind.ARMOUR)));
		assertEquals(120, t.get(Stats.Kind.CARGO));
	}

	@Test
	public void t24BoatLimitByLevel()
	{
		final int[] level = {1, 14, 15, 49, 50, 77, 78, 90, 91, 99};
		final int[] limit = {1, 1, 2, 2, 3, 3, 4, 4, 5, 5};
		for (int i = 0; i < level.length; i++)
		{
			assertEquals("Sailing " + level[i], limit[i], new Levels(level[i], 1).boatLimit());
		}
	}

	@Test
	public void fixRecoveryFeeIsACostNotAGain()
	{
		final Part before = new Part(1, PartTable.HULL, "Oak base", "", 20, 8, java.util.Collections.emptyList(),
			hullStats(game, 5), null);
		final Part after = new Part(2, PartTable.HULL, "Mahogany base", "", 48, 41, java.util.Collections.emptyList(),
			hullStats(game, 15), null);
		final StatDelta.Change fee = StatDelta.between(before, after).stream()
			.filter(c -> c.kind == Stats.Kind.RECOVERY_COST).findFirst().orElseThrow(AssertionError::new);
		assertTrue(fee.worse);
		assertEquals("+10%", fee.chip);
		assertTrue(Wording.summary(StatDelta.between(before, after), after).indexOf("recovery") < 0);
	}

	private static Stats hullStats(FakeGameData game, int fee)
	{
		return game.statsRow(Stats.Kind.RECOVERY_COST, fee);
	}

	@Test
	public void fixTierWordsForPartsNamedWithoutOne()
	{
		final java.util.function.Function<String, String> tier = n -> new Part(1, PartTable.FACILITY, n, "", 1, 1,
			java.util.Collections.emptyList(), Stats.NONE, null).tier();
		assertEquals("basic", tier.apply("Cargo hold"));
		assertEquals("oak", tier.apply("Oak base"));
		assertEquals("oak", tier.apply("Oak cargo hold"));
		assertEquals("advanced", tier.apply("Advanced chum station"));
		assertEquals("spreader", tier.apply("Chum spreader"));
		assertEquals("basic", tier.apply("Chum station"));
		assertEquals("greater", tier.apply("Greater teleport focus"));
	}

	@Test
	public void fixHotspotTilesComeFromTheGame()
	{
		final Boat skiff = boat(Boat.SKIFF);
		assertEquals(3843, skiff.hotspots.get(0).tileX());
		assertEquals(6453, skiff.hotspots.get(0).tileY());
		assertEquals(3844, skiff.hotspots.get(6).tileX());
		final double[] bow = BoatDrawing.place(skiff, skiff.hotspots.get(0));
		final double[] stern = BoatDrawing.place(skiff, skiff.hotspots.get(5));
		assertTrue("the cargo-only spot is at the bow end", bow[0] > stern[0]);
	}

	@Test
	public void bankMemoryRoundTrips()
	{
		final Map<Integer, Integer> items = new HashMap<>();
		items.put(8, 30);
		items.put(2, 420);
		final String s = BankMemory.encode(1234L, items);
		assertEquals("1234|2:420,8:30", s);
		final BankMemory.Copy c = BankMemory.decode(s);
		assertEquals(1234L, c.seenAt);
		assertEquals(items, c.items);
		assertNull(BankMemory.decode("garbage"));
	}
}
