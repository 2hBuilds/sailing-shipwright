package com.sailingshipwright;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.function.Supplier;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

/**
 * What the lit box button draws on items, in the look of 2h Inventory Setups Quick Check, for as long as the button
 * is lit. In the bank: on each of the part's materials, how many still to take out, in bold orange at the item's
 * bottom-right. In the inventory: a green outline on a material carried in full, an orange one on a material still
 * short, an amber outline and "N" on a material carried as a note (un-note it), and a red outline on things that
 * are not part of the build when the build needs their room.
 */
final class GatherItemsOverlay extends WidgetItemOverlay
{
	static final Color ORANGE = new Color(255, 152, 31);
	static final Color AMBER = new Color(255, 201, 74);
	static final Color GREEN = new Color(102, 220, 143);
	static final Color RED = new Color(235, 96, 80);

	/** What to draw on one item: a number or letter at its corner ("" for none) and whether to outline it. */
	static final class Mark
	{
		final String text;
		final Color colour;
		final boolean outline;

		Mark(String text, Color colour, boolean outline)
		{
			this.text = text;
			this.colour = colour;
			this.outline = outline;
		}
	}

	private final Supplier<GatherState> state;
	private final ItemManager itemManager;

	GatherItemsOverlay(Supplier<GatherState> state, ItemManager itemManager)
	{
		this.state = state;
		this.itemManager = itemManager;
		showOnBank();
		showOnInventory();
	}

	@Override
	public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem widgetItem)
	{
		final GatherState s = state.get();
		if (s == null)
		{
			return;
		}
		final int item = itemManager.canonicalize(itemId);
		final int widget = widgetItem.getWidget() == null ? -1 : widgetItem.getWidget().getId();
		if ((widget >>> 16) == InterfaceID.SHARED_BANK)
		{
			// A group's shared storage is neither this bank nor the inventory.
			return;
		}
		// The bank's own item grid, not the inventory beside it.
		final boolean inBank = widget == InterfaceID.Bankmain.ITEMS;
		final boolean note = !inBank && itemManager.getItemComposition(itemId).getNote() != -1;
		final Mark mark = mark(s.gather, s.gather.row(item), tool(item), inBank, widgetItem.getQuantity(), note);
		if (mark == null)
		{
			return;
		}
		final Rectangle bounds = widgetItem.getCanvasBounds();
		if (mark.outline)
		{
			graphics.drawImage(itemManager.getItemOutline(itemId, widgetItem.getQuantity(), mark.colour), bounds.x, bounds.y, null);
		}
		if (!mark.text.isEmpty())
		{
			number(graphics, bounds, mark.text, mark.colour);
		}
	}

	/**
	 * The mark for one item, or null for none.
	 *
	 * @param row      the material's row of the check; null when the item is not one of the part's materials
	 * @param tool     the item is a saw or a hammer
	 * @param inBank   the item sits in the bank's own grid (not the inventory beside it)
	 * @param quantity how many the slot holds (0 for a bank placeholder)
	 * @param note     the inventory item is a bank note
	 */
	static Mark mark(Gather gather, Gather.Row row, boolean tool, boolean inBank, int quantity, boolean note)
	{
		if (inBank)
		{
			return row != null && row.take() > 0 && quantity > 0
				? new Mark(String.valueOf(row.take()), ORANGE, false) : null;
		}
		if (row == null)
		{
			// Not part of the build: worth putting away only when the build needs the room.
			return gather.slotsShort() > 0 && !tool ? new Mark("", RED, true) : null;
		}
		if (note)
		{
			return row.unnote() > 0 ? new Mark("N", AMBER, true) : null;
		}
		return new Mark("", row.ok() ? GREEN : ORANGE, true);
	}

	/** Whether an item is a saw or a hammer: a facility is built with them, so they are never "in the way". */
	static boolean tool(int itemId)
	{
		switch (itemId)
		{
			case ItemID.POH_SAW:
			case ItemID.EYEGLO_CRYSTAL_SAW:
			case ItemID.WEARABLE_SAW:
			case ItemID.HAMMER:
			case ItemID.IMCANDO_HAMMER:
			case ItemID.IMCANDO_HAMMER_OFFHAND:
				return true;
			default:
				return false;
		}
	}

	/** {@code text} at the item's bottom-right corner, bold with a black edge. */
	static void number(Graphics2D graphics, Rectangle bounds, String text, Color colour)
	{
		final Font font = FontManager.getRunescapeBoldFont();
		graphics.setFont(font);
		final FontMetrics metrics = graphics.getFontMetrics(font);
		final int x = bounds.x + bounds.width - 1 - metrics.stringWidth(text);
		final int y = bounds.y + bounds.height - 1;
		graphics.setColor(Color.BLACK);
		for (int dy = -1; dy <= 1; dy++)
		{
			for (int dx = -1; dx <= 1; dx++)
			{
				if (dx != 0 || dy != 0)
				{
					graphics.drawString(text, x + dx, y + dy);
				}
			}
		}
		graphics.setColor(colour);
		graphics.drawString(text, x, y);
	}
}
