package com.mootrius.ironmanhelper.ui;

import java.awt.Dimension;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import javax.swing.JPanel;
import javax.swing.Scrollable;
import net.runelite.client.ui.PluginPanel;

/**
 * Scrollable container matching Quest Helper's FixedWidthPanel pattern.
 * Forces viewport width tracking so child components wrap cleanly inside RuneLite's
 * 225px sidebar without ever overflowing or clipping horizontally.
 */
public class FixedWidthPanel extends JPanel implements Scrollable
{
	public FixedWidthPanel()
	{
		super();
	}

	public FixedWidthPanel(LayoutManager layout)
	{
		super(layout);
	}

	@Override
	public Dimension getPreferredSize()
	{
		Dimension pref = super.getPreferredSize();
		int maxWidth = getParent() != null && getParent().getWidth() > 0
			? getParent().getWidth()
			: PluginPanel.PANEL_WIDTH;
		return new Dimension(maxWidth, pref.height);
	}

	@Override
	public Dimension getPreferredScrollableViewportSize()
	{
		return getPreferredSize();
	}

	@Override
	public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction)
	{
		return 16;
	}

	@Override
	public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction)
	{
		return 48;
	}

	@Override
	public boolean getScrollableTracksViewportWidth()
	{
		return true;
	}

	@Override
	public boolean getScrollableTracksViewportHeight()
	{
		return false;
	}
}
