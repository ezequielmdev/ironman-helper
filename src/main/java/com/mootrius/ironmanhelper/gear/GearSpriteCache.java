package com.mootrius.ironmanhelper.gear;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.game.ItemManager;
import net.runelite.client.util.AsyncBufferedImage;

/**
 * Caches authentic RuneLite ItemManager sprites with asynchronous repaint notification
 * and crisp pixel-art-friendly fallback placeholders when an icon is still loading or offline.
 */
@Slf4j
@Singleton
public class GearSpriteCache
{
	private final ItemManager itemManager;
	private final Map<Integer, BufferedImage> cache = new ConcurrentHashMap<>();
	private final Map<Integer, BufferedImage> placeholders = new ConcurrentHashMap<>();

	@Inject
	public GearSpriteCache(@Nullable ItemManager itemManager)
	{
		this.itemManager = itemManager;
	}

	/**
	 * Returns the authentic RuneLite sprite for the item ID if available, or a clean placeholder
	 * while the AsyncBufferedImage loads (invoking {@code onLoadedCallback} once ready).
	 */
	public BufferedImage getSprite(GearProgressionNode node, @Nullable Runnable onLoadedCallback)
	{
		if (node == null || node.getItemId() <= 0)
		{
			return getPlaceholder(0, "?", GearCategory.UTILITY);
		}
		int itemId = node.getItemId();
		BufferedImage cached = cache.get(itemId);
		if (cached != null)
		{
			return cached;
		}

		if (itemManager != null)
		{
			try
			{
				AsyncBufferedImage asyncImg = itemManager.getImage(itemId);
				if (asyncImg != null)
				{
					cache.put(itemId, asyncImg);
					if (onLoadedCallback != null)
					{
						asyncImg.onLoaded(onLoadedCallback);
					}
					return asyncImg;
				}
			}
			catch (Exception ex)
			{
				log.debug("Could not fetch ItemManager sprite for itemId={}: {}", itemId, ex.getMessage());
			}
		}

		return getPlaceholder(itemId, node.getName(), node.getCategory());
	}

	public void clear()
	{
		cache.clear();
	}

	private BufferedImage getPlaceholder(int itemId, String name, GearCategory category)
	{
		return placeholders.computeIfAbsent(itemId, id -> buildPlaceholder(name, category));
	}

	private static BufferedImage buildPlaceholder(String name, GearCategory category)
	{
		int w = 36;
		int h = 32;
		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

		Color accent = category != null ? category.getAccentColor() : new Color(180, 150, 95);
		g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 60));
		g.fillRoundRect(3, 3, w - 6, h - 6, 6, 6);
		g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 195));
		g.drawRoundRect(3, 3, w - 7, h - 7, 6, 6);

		String initials = extractInitials(name);
		g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
		FontMetrics fm = g.getFontMetrics();
		int tx = (w - fm.stringWidth(initials)) / 2;
		int ty = ((h - fm.getHeight()) / 2) + fm.getAscent();
		g.setColor(new Color(245, 240, 225));
		g.drawString(initials, tx, ty);
		g.dispose();
		return img;
	}

	private static String extractInitials(String name)
	{
		if (name == null || name.trim().isEmpty())
		{
			return "?";
		}
		String[] parts = name.trim().split("\\s+");
		if (parts.length == 1)
		{
			return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
		}
		return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase();
	}
}
