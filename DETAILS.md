# 2h Sailing Shipwright

> The full description of 2h Sailing Shipwright - every part of the panel and every setting. The short version, with
> pictures, is the plugin's page on the Plugin Hub (the repository's README).

A sidebar panel for Sailing: every boat you own, what each part and facility is, what upgrading it would do, and
what it needs. Everything is read from the game itself - your boats from the game's own values for each boat slot,
the parts, their levels, materials and effects from the game's tables - so the numbers are the game's, and a
rebalance shows up without an update.

## The boats

One tab per boat you own, in the game's slot order: the slot number, the boat type, its name, where it is (aboard
now, the dock's name, at the shipyard, Lost, Capsized or Bottled) and **Δn**, the number of upgrades you can build
now. The panel opens on the boat you are on, else the last one you boarded. The header shows your real Sailing and
Construction levels and the boats you own against the limit for your Sailing level (1, 2, 3, 4 and 5 boats at
Sailing 1, 15, 50, 78 and 91). Boats lent to you by a quest are hidden unless you turn that setting off.

## Particulars

The selected boat's stats now: hitpoints, base speed and speed cap, acceleration, wind boost (ticks), armour (how
much every hit is reduced), cargo slots, rapids and storm resistance, and the four waters (fetid, crystal-flecked,
tangled kelp, icy seas) with a tick or a cross. When a part is selected, every stat it would change reads
**now → after** in amber. For the boat you are on, the game's own side-panel figures are used.

A green arrow after a stat's name means something you can build now would raise it. Click a stat to pin a short
list under the stats: for each part, the best tier you can build that raises it, then the first tier a level away
that raises it further, each with how much ("+60", "+25%") and "ready" or the level ("lvl 81", or "lvl C75" when
Construction is the one you are short on). Click a row to open that part's card on that tier; click the stat again
to close the list. The four waters and things you could build in a free hotspot are not in these lists.

## The drawing

A side view over a top-down plan of the boat type. Callouts: **A** hull, **B** mast and sails, **C** keel (a raft has
none), **D** helm, **E** cargo hold. A callout is amber when an upgrade is ready, red with the level when the next
tier is locked, and marked MAX when you have the best you can build at your level. The plan shows the boat's
facility hotspots, numbered as the game numbers them and placed from the game's own layout of the boat: solid =
built, dashed = free, amber ring = an upgrade is ready. Click a callout, a part or a hotspot to open it in the card.

## The card

For a part or built facility: its current tier and the best tier you can build now, your levels against its
Sailing and Construction requirements, the game's description of it, and one row per stat it changes - before,
after in large amber, and the change (+25%, x2, +60, +3t). Effects without a number in the game's tables are said
in words ("higher salvage success chance (rate not published)", "Summon Boat spell"). A keel lists the sea
creatures it newly blocks completely. A bigger hull's higher recovery fee is shown as a cost. Then the tier
ladder and the materials.

**The tier ladder** is a row of dots, one for every tier of the part in the game's order: a small dot for a tier
behind you, a big dot marked "built" for the one on the boat, a green ring marked "ready" for one your levels allow,
and a grey ring with the level that unlocks it for a locked one (the Sailing level, or "C" and the Construction
level when Construction is the one you are short on). An amber ring marks the tier the card is showing. Click any
tier above the built one and the card shows that tier instead - its levels, its stats compared with what is built,
its materials - tagged LOOKING AHEAD when you cannot build it yet; one more line says what it adds over the tier in
between ("over mahogany: HP +30"). Click the proposed tier, or select another part, to put the card back. Rest the
mouse on a tier for its card: its level, what it changes and its materials. The inventory check's box icon works
for a tier you are looking ahead at, so you can gather for it early.

A part already at the best tier for your levels shows MAX and the next tier. One whose next tier is up to five
levels away shows locked, with "Sailing 72, 2 to go" (or Construction).

For a free hotspot: everything that fits there, the best tier you can build of each kind, its effect and its
materials. **Best pick** marks the option you can build now with the most of its materials in hand. A boat holds at
most two cannons. Options that need a schematic say so.

## Materials

Each material of the upgrade: what you need, what you have, and the shortfall, in green (have it all), orange (some)
or red (none). Click a material to open it in place: its picture, your bank and inventory counts apart, and how many
you are short. Hover the picture for the item's card. "Have" is your bank (the last time you opened it on this
account - kept between sessions) plus your inventory (a setting). Noted items count as the item. Until you have
opened your bank once, materials count your inventory only and the card says so.

**Short for all** adds up every ready upgrade's materials on the boat and lists what you are still short, so a
material two upgrades share is counted for both.

## Inventory check

Every card with materials has a small box icon at its top right. Rest the mouse on it to see what it does. Click it
to check your inventory against that part's materials; click it again to turn the check off. It also turns off when
the part is built, when you select another part, hotspot or boat, and when you log out. One check is on at a time.

**In the panel** the card's table changes to NEED and CARRY: what the part needs against what is in your inventory
as real items. Beside each material is where the rest is - `bank 400`, `noted`, or how many you are short. A strip
shows how many of your 28 inventory slots the build takes (a stackable material takes one), and one line says what
to do: "At the bank: un-note 5 lead bar, take 180 adamantite nails + 20 swamp tar." A facility also needs a saw and
a hammer. Click a material to open it in place, as in the plain table.

**At the bank** your bank shows only that part's materials, through RuneLite's own Bank Tags plugin (it has to be
on; a setting turns the filter off), and each one carries the number still to take out. The bank is filtered once
each time you open it, so a tab you click afterwards stays yours.

**On your items** a material you carry in full is outlined green, one still short orange, and a noted one amber with
an N: the check counts real items only, so un-note it at a bank. When the build needs more room than you have free,
the things that are not part of it are outlined red (never a saw or a hammer).

**The Missing box** lists every material you are not carrying in full, how many, and where they are: "in bank", "not
in bank", "bank has 400, 80 short", "un-note 5 + 1 in bank". Nothing missing reads "All good". It sits left of your
inventory, bank open or closed. Hold Alt (RuneLite's key for moving overlays) to drag it; Alt with a right-click
puts it back.

## Right-click: Open in wiki

Right-click any name - a boat type, part, facility, callout, hotspot option or material - for "Open in wiki". On a
material inside a part's card a second line opens the part's page. It opens the OSRS Wiki in your browser; nothing
else is sent anywhere.

## Settings

In RuneLite's settings for the plugin, and in the panel's own settings menu (the settings icon at the top):

- **Show locked upgrades** (on): upgrades within five levels are shown, with the level you need.
- **Materials in every row** (off): the have/need count on every upgrade row, not only in the card.
- **Count inventory** (on): materials you carry count as owned, as well as your bank.
- **Hide quest boats** (on): boats lent to you by a quest are not shown.
- **Right-click: Open in wiki** (on).
- **Text size** (125%): makes all of the panel's text bigger or smaller together, from 75% to 150%.
- **Show only the materials in the bank** (on): with a card's box icon lit, your bank shows only that part's
  materials. Needs RuneLite's Bank Tags plugin on.

## Privacy

Nothing is uploaded. The plugin reads the game and your bank on your computer, keeps one copy of your bank's item
counts in your RuneLite profile for the next session, and opens the wiki only when you choose it.
