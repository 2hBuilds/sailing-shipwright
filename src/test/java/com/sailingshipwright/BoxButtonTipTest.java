package com.sailingshipwright;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The box button has no words, so it says what it is once the mouse has rested on it for 0.694 s (the user's
 * number, 2026-12-04; it was 1 s). The view is driven with real mouse events and painted; the tip is found by its brown ground.
 */
public class BoxButtonTipTest
{
	private static final int WIDTH = 225;
	private static final int HEIGHT = 2400;

	private final FakeGameData game = FakeGameData.exampleAccount();
	private final List<String> asked = new ArrayList<>();
	private ShipwrightView view;
	private Ink.Region button;
	private Point onButton;

	private PanelModel model(String litKey)
	{
		return PanelModel.build(game, new PartCatalog(game), new Levels(70, 65), FakeGameData.exampleHoldings(),
			new SailingShipwrightConfig()
			{
			}, litKey);
	}

	/** Runs {@code task} on the Swing thread, after everything already waiting there, and waits for it. */
	private static void onPanel(Runnable task)
	{
		final CountDownLatch done = new CountDownLatch(1);
		final AtomicReference<Throwable> failure = new AtomicReference<>();
		SwingUtilities.invokeLater(() ->
		{
			try
			{
				task.run();
			}
			catch (RuntimeException | Error e)
			{
				failure.set(e);
			}
			finally
			{
				done.countDown();
			}
		});
		try
		{
			assertTrue("the Swing thread answered", done.await(20, TimeUnit.SECONDS));
		}
		catch (InterruptedException e)
		{
			throw new AssertionError(e);
		}
		if (failure.get() != null)
		{
			throw new AssertionError(failure.get());
		}
	}

	/** Paints the view and counts the pixels of a hover card's ground. */
	private int tipPixels()
	{
		final BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = image.createGraphics();
		view.paint(g);
		g.dispose();
		final int ground = HoverCard.GROUND.getRGB() & 0xffffff;
		int count = 0;
		for (int y = 0; y < HEIGHT; y++)
		{
			for (int x = 0; x < WIDTH; x++)
			{
				if ((image.getRGB(x, y) & 0xffffff) == ground)
				{
					count++;
				}
			}
		}
		return count;
	}

	/** The first upgrade of the sloop that can be built now and has materials. */
	private Upgrade readyUpgrade()
	{
		for (Upgrade u : model(null).boats.get(0).upgrades)
		{
			if (u.state == Upgrade.State.READY && !u.target.materials.isEmpty())
			{
				return u;
			}
		}
		throw new AssertionError("no ready upgrade");
	}

	private Ink.Region tipRegion()
	{
		for (Ink.Region r : view.regions())
		{
			if (r.tip != null && r.tip.title.startsWith("Inventory check"))
			{
				return r;
			}
		}
		return null;
	}

	private void move(Point p)
	{
		final MouseEvent e = new MouseEvent(view, MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0, p.x, p.y, 0, false);
		for (MouseMotionListener l : view.getMouseMotionListeners())
		{
			l.mouseMoved(e);
		}
	}

	private void press(Point p)
	{
		final MouseEvent e = new MouseEvent(view, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
			InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON1);
		for (MouseListener l : view.getMouseListeners())
		{
			l.mousePressed(e);
		}
	}

	/**
	 * Waits past the tip's delay: a later timer on the same Swing timer queue, so the view's own timer has fired
	 * before this one does.
	 */
	private static void rest()
	{
		final CountDownLatch done = new CountDownLatch(1);
		final Timer later = new Timer(ShipwrightView.TIP_DELAY_MS + 400, e -> done.countDown());
		later.setRepeats(false);
		later.start();
		try
		{
			assertTrue("the wait ended", done.await(20, TimeUnit.SECONDS));
		}
		catch (InterruptedException e)
		{
			throw new AssertionError(e);
		}
		onPanel(() ->
		{
		});
	}

	@Before
	public void setUp()
	{
		onPanel(() ->
		{
			view = new ShipwrightView(url ->
			{
			}, asked::add);
			view.setSize(WIDTH, HEIGHT);
			view.setModel(model(null));
			view.select("U:" + readyUpgrade().tag);
			tipPixels();
			button = tipRegion();
		});
		assertNotNull("the opened row has a check button", button);
		onButton = new Point(Math.round((button.bounds.x + button.bounds.width / 2f) * ShipwrightView.DEFAULT_ZOOM),
			Math.round((button.bounds.y + button.bounds.height / 2f) * ShipwrightView.DEFAULT_ZOOM));
	}

	@Test
	public void t1TheTipWaitsItsTime()
	{
		assertEquals("0.69420 s, in the whole milliseconds a timer counts", 694, ShipwrightView.TIP_DELAY_MS);
		final int[] seen = new int[1];
		onPanel(() ->
		{
			move(onButton);
			seen[0] = tipPixels();
		});
		assertEquals("the mouse has only just arrived: no tip", 0, seen[0]);
		rest();
		onPanel(() -> seen[0] = tipPixels());
		assertTrue("its time on the button: the tip is up", seen[0] > 500);
	}

	@Test
	public void t2TheTipGoesWhenTheMouseLeavesOrClicks()
	{
		final int[] seen = new int[1];
		onPanel(() -> move(onButton));
		rest();
		onPanel(() ->
		{
			move(new Point(2, 2));
			seen[0] = tipPixels();
		});
		assertEquals("the mouse left the button", 0, seen[0]);

		onPanel(() -> move(onButton));
		rest();
		onPanel(() ->
		{
			press(onButton);
			seen[0] = tipPixels();
		});
		assertEquals("a click puts the tip away", 0, seen[0]);
		assertEquals("and the click still reaches the button", 1, asked.size());
		assertNotNull(asked.get(0));
	}

	@Test
	public void t3NoTipAwayFromTheButton()
	{
		final int[] seen = new int[1];
		onPanel(() -> move(new Point(60, 40)));
		rest();
		onPanel(() -> seen[0] = tipPixels());
		assertEquals(0, seen[0]);
	}

	@Test
	public void t4TheTipSaysWhatTheButtonDoes()
	{
		assertEquals("Inventory check", button.tip.title);
		assertEquals("Click to check your inventory and bank for what this part needs.", button.tip.description);

		// Lit, it says it is on and how it goes off.
		final PanelModel.BoatView sloop = model(null).boats.get(0);
		final Upgrade selected = readyUpgrade();
		final String key = PanelModel.key(sloop.boat, selected);
		final Ink.Region[] lit = new Ink.Region[1];
		onPanel(() ->
		{
			view.setModel(model(key));
			tipPixels();
			lit[0] = tipRegion();
		});
		assertTrue("the lit row is the one open", asked.isEmpty());
		assertEquals("Inventory check: on", lit[0].tip.title);
		assertEquals("Click to turn it off. Closing this row or the bank turns it off too.", lit[0].tip.description);
	}
}
