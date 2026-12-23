# 2h Sailing Shipwright

> The full description of 2h Sailing Shipwright - every part of the panel and every setting. The short version, with
> pictures, is the plugin's page on the Plugin Hub (the repository's README).

A sidebar panel for Sailing: every boat you own, what each part and facility is, what upgrading it would do, and
what it needs. Everything is read from the game itself - your boats from the game's own values for each boat slot,
the parts, their levels, materials and effects from the game's tables - so the numbers are the game's, and a
rebalance shows up without an update.

The panel is one page with one scroll bar: the boats on top, the two drawings, the boat's numbers, and under them a
list of what to build next, from the boat as you bought it to level 99. Text can be 150%, 175% (the default) or
200%; nothing is cut at any of them, and past 175% the panel rearranges itself (the numbers in one column, long names
on two lines) rather than cut anything. Every row of the build list is one square of the panel's grid, and at 175% a
row's short line is always one line.

The colours mean the same thing everywhere: **green** - you can build it now ("upgrade available"); **blue** - what
you have is the best you can build at your level; **amber** - it needs a level; **white** - it is built.

## The boats

One tab per boat you own, in the game's slot order. The open boat's tab is wide: its slot number, its type, where it
is (aboard now, the dock's name, at the shipyard, Lost, Capsized or Bottled), its name, and **Δn**, the number of
things you can build now. The other boats are narrow tabs: with two boats, the number, the type and the count; with
three or more, the number, the type under it and an amber dot when an upgrade is available there. Click a narrow tab to
open that boat. The panel opens on the boat you are on, else the last one you boarded. The header is the wheel and the name on two lines with the Discord and settings icons at the top right, a thin rule,
and one row under it: your real Sailing and Construction levels at the left and **BOATS** (the boats you own against the
limit for your Sailing level: 1, 2, 3, 4 and 5 boats at Sailing 1, 15, 50, 78 and 91) at the right; at big text sizes
the boats move to a line of their own. Logged out, or with no boat yet, the panel shows a faint skiff with nothing
built and a centred line saying what to do ("Log in to see your boats"). Boats lent to you by a quest are hidden unless you turn that setting off.

**The eye** at the bottom right of the open tab hides the two drawings, so the list below gets their room. Click it
again to bring them back. The choice is kept in the setting "Hide boat drawings".

## The drawing

A side view over a top-down plan of the boat type. Callouts: **A** hull, **B** mast and sails, **C** keel (a raft has
none), **D** helm, **E** cargo hold. Each callout's colour is its state: green - an upgrade is available; blue - the
best for your level; grey - the top tier is built; amber - an empty slot that needs a level. Rest the mouse on a
callout and a tip says it in words ("Upgrade available - Hull: mahogany → camphor", "Best for your level - Helm:
mithril. Next: adamant at 72."). The callout you picked is amber. The plan shows the boat's facility hotspots,
numbered as the game numbers them and placed from the game's own layout of the boat: solid = built, dashed = free,
green ring = an upgrade is available. One line under the drawings explains the colours.

Click a callout or a built hotspot and the build list scrolls to that part and opens it. When the part is at its top
tier, the list scrolls to its built row and outlines it. Click a free hotspot and the list shows what fits there.

## The numbers

A box of nine stats in two columns (one at the biggest text sizes), each a name at the left and its value at the right:
hitpoints, base speed, speed cap, acceleration, wind boost (ticks), armour (how much damage every hit loses: armour 4 takes 4 off each hit and
blocks hits of 4 or less), cargo slots, rapids and storm resistance. Under them, the four waters (fetid,
crystal-flecked, tangled kelp, icy seas) with a tick or a cross. These are the boat as it is now. For the boat you
are on, the game's own side-panel figures are used. Rest the mouse on a stat and a tip says what it does; on the
waters, what each one needs.

A green arrow after a stat's name means something you can build now would raise it. Click a stat and the build list
shows what raises it: for each part, the best tier you can build that raises it, then the first tier a level away
that raises it further, each with how much ("+60", "+25%") and "upgrade available" or the level. Click a row to go back to the
build list with that part opened; click the stat again, or "× back", to close the answer. The four waters and
things you could build in a free hotspot are not in these lists.

## What to build next

The boat's whole road, on the page itself (the sidebar's one scroll bar scrolls everything). A switch on its title
line, **Suggested | All**, picks what it lists; the count beside "N built" says how many upgrades are available now
in the list you are looking at ("3 upgrades available").

- **Suggested** (the default) lists what helps most players: the parts, the facilities on the boat, and the
  facilities the Barracuda Trials and salvaging want.
- **All** lists everything that fits the boat: the built parts open, every tier of every part, and every facility a
  free spot can take that is not on the boat yet, each tier its own row; the names of those extras are grey ("grey names: optional extras"). The choice is kept
  (the setting "Show every build").

- **Built**, folded into one line ("9 built ›") in Suggested at first; the panel remembers whether you leave it open
  or folded, in Suggested and in All, for every boat and after a restart. Open, it shows the built parts in place, dimmed, each
  with a tick on the road line and the level its tier needs, under "level 15: the boat as bought" (a raft 1, a skiff 15, a sloop 50). Click a
  built part to open it: what it gives the boat, its tiers, what is next ("upgrade available: adamant", "Next:
  adamant at 72" or "top tier" - a click opens that row) and the wiki link.
- **What you can build now**, each with a green dot and a short line saying what it does (on a second line when it
  is very long; it is never cut off mid-phrase - a long line is shortened to a briefer wording first).
- **A dashed amber line**, "Sailing lvl 70, you are here".
- **Later**: every higher tier at its level, each with a light blue ring and its level in amber beside it, and a
  facility the boat does not have that a free hotspot takes (an inoculation station, a wind catcher, a crystal
  extractor, a salvaging hook, a salvaging station). A row shows the Sailing level while Sailing is short; one held
  back by Construction alone reads "C" and its level and comes first.
- The list calls the mast and sails "Sails" ("Sails › mahogany"), so every name fits on one line.
- **Level 99**, where nothing is left to build.

Clicking a callout, a hotspot, a stat or a tier scrolls the page to its row or answer; "× back" returns it.

**A row opened.** Click a row to open it in place, inside a gold frame with its details; click it again, or another row, to close it. It shows what the
tier needs (when a level is short, "needs Sailing 72, 2 to go"), the game's description of a facility, one line per
stat it changes against what is built - before, after in amber, and the change (+25%, x2, +60, +3t) - who wants it
("Jubbly Jive needs it. Helps: salvaging."), what must be had first, the part's tiers, the materials, and two
controls: **check inventory** and **wiki**. Effects without a number in the game's tables are said in words.

**The tiers** are a row of dots, one for every tier of the part: a white dot with a tick and its name for the one on
the boat ("✓ mahogany"), a green dot with its name for the best you can build (upgrade available), small hollow
green dots for tiers you could build but would skip, grey rings with the level for the ones above, and small blue
dots for tiers behind you. A small key under the dots names the kinds that row shows. Click a tier above the built
one to jump to its row. A tier you would skip has no row of its own: clicking it shows that tier in the open row, with
its own changes, materials and inventory check, until you pick another tier or close the row. Rest the mouse on a tier
for its card: its level, what it changes and its materials.

**The materials** are one row of cells: the item's picture and have/need, green when you have enough, orange when you
have some, red when you have none. Rest the mouse on a cell for the item's card - need, have, bank, inventory, short. "Have" is your bank (the last
time you opened it on this account - kept between sessions) plus your inventory (a setting). Noted items count as the
item. Until you have opened your bank once, materials count your inventory only and the card says so.

**What fits a free hotspot.** Tap a free hotspot on the plan: the box lists everything that fits there, the best tier
you can build of each kind, with "build" or its level. Click one to open it as a row, with its materials, the
inventory check and the wiki. A boat holds at most two cannons. Options that need a schematic say so.

## Inventory check

An opened row with materials has a **check inventory** button. Click it to check your inventory against that part's
materials; while it is on the button reads **checking inventory**, and clicking it again turns the check off. It also
turns off when you close the bank, close the row, open another row, hotspot or boat, when the part is built, and when
you log out. One check is on at a time.

**In the panel** the row's materials change to NEED and CARRY: what the part needs against what is in your inventory
as real items. Under each material is where the rest is - `bank 400`, `noted`, or how many you are short. A strip
shows how many of your 28 inventory slots the build takes (a stackable material takes one), and one line says what to
do: "At the bank: un-note 5 lead bar, take 180 adamantite nails + 20 swamp tar." For a facility the check also looks
for a saw and a hammer, any version, carried or worn, and lists one only while you have none (your filtered bank
shows them too). The shipyard has free ones.

**At the bank** your bank shows only that part's materials, through RuneLite's own Bank Tags plugin (it has to be
on; a setting turns the filter off), and each one carries the number still to take out. The bank is filtered once
each time you open it, so a tab you click afterwards stays yours.

**On your items** a material you carry in full is outlined green, one still short orange, and a noted one amber with
an N: the check counts real items only, so un-note it at a bank. When the build needs more room than you have free,
the things that are not part of it are outlined red (never a saw or a hammer).

**The Missing box** lists every material you are not carrying in full, how many, and where they are: "in bank", "not
in bank", "bank has 400, 80 short", "un-note 5 + 1 in bank". Nothing missing reads "All good". It sits left of your
inventory until the check turns off. Hold Alt (RuneLite's key for moving overlays) to drag it; Alt with a
right-click puts it back.

## Right-click: Open in wiki

Right-click any name - a boat type, part, facility, callout, hotspot option or material - for "Open in wiki". On a
material inside an opened row a second line opens the part's page. The **wiki** link in an opened row opens the
part's page too. It opens the OSRS Wiki in your browser; nothing else is sent anywhere.

## Settings

In RuneLite's settings for the plugin, and in the panel's own settings menu (the settings icon at the top):

- **Show locked upgrades** (on): the levels above yours are listed on the road, with the level you need.
- **Hide boat drawings** (off): the eye on the open tab; hides the two drawings.
- **Count inventory** (on): materials you carry count as owned, as well as your bank.
- **Hide quest boats** (on): boats lent to you by a quest are not shown.
- **Right-click: Open in wiki** (on).
- **Show every build** (off): the build list's All - everything that fits the boat, not only the suggestions.
- **Text size** (175%): makes all of the panel's text bigger or smaller together: 150%, 175% or 200%. A size saved
  by an earlier version moves to the nearest of the three.
- **Show only the materials in the bank** (on): with a row's inventory check lit, your bank shows only that part's
  materials. Needs RuneLite's Bank Tags plugin on.
- **Sidebar icon** (Boat with 2h coin): the sidebar button can be the boat with the 2h coin or the boat alone; the
  panel stays open when you change it.

## Privacy

Nothing is uploaded. The plugin reads the game and your bank on your computer, keeps one copy of your bank's item
counts in your RuneLite profile for the next session, and opens the wiki only when you choose it.
