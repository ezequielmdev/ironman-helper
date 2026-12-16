package com.mootrius.ironmanhelper.progress;

import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Player;
import net.runelite.client.config.ConfigManager;

/**
 * Resolves a stable, collision-free local profile identifier per RuneScape character
 * (e.g. CK8, Iron GyomeiH, or any other account) without ever storing credentials or tokens.
 */
@Singleton
public class AccountProfileManager
{
	private static final String DEFAULT_OFFLINE_PROFILE = "default_offline";
	private static final String LAUNCH_ACCOUNT_PROP = "mootrius.launchAccount";

	private final Client client;
	private final ConfigManager configManager;

	private volatile String activeProfileKey = DEFAULT_OFFLINE_PROFILE;
	private volatile String activeCharacterName = "Not logged in";

	@Inject
	public AccountProfileManager(Client client, ConfigManager configManager)
	{
		this.client = client;
		this.configManager = configManager;
		String launchHint = System.getProperty(LAUNCH_ACCOUNT_PROP);
		if (launchHint != null && !launchHint.trim().isEmpty())
		{
			this.activeCharacterName = launchHint.trim();
			this.activeProfileKey = sanitizeKey("char_" + launchHint.trim());
		}
	}

	/**
	 * Refreshes active profile identity from RuneLite's official RS profile key and local player display name.
	 * Returns true if the active profile changed (e.g. login or account switch between CK8 and Iron GyomeiH).
	 */
	public boolean refreshActiveProfile()
	{
		String resolvedKey = resolveProfileKey();
		String resolvedName = resolveCharacterName();

		boolean changed = !resolvedKey.equals(activeProfileKey);
		this.activeProfileKey = resolvedKey;
		this.activeCharacterName = resolvedName;
		return changed;
	}

	public void refreshCharacterDisplayName()
	{
		String live = resolveLiveCharacterName();
		if (live != null && !live.isEmpty())
		{
			this.activeCharacterName = live;
		}
	}

	public String getActiveProfileKey()
	{
		return activeProfileKey;
	}

	public String getActiveCharacterName()
	{
		return activeCharacterName;
	}

	public boolean isLoggedInAccount()
	{
		return client != null && client.getGameState() == GameState.LOGGED_IN;
	}

	private String resolveProfileKey()
	{
		String rsKey = configManager != null ? configManager.getRSProfileKey() : null;
		String charName = resolveLiveCharacterName();

		// Prefer RuneLite's official RSProfileKey (unique per Jagex character & game mode)
		if (rsKey != null && !rsKey.trim().isEmpty())
		{
			return sanitizeKey(rsKey);
		}
		if (charName != null && !charName.isEmpty())
		{
			return sanitizeKey("char_" + charName);
		}
		String launchHint = System.getProperty(LAUNCH_ACCOUNT_PROP);
		if (launchHint != null && !launchHint.trim().isEmpty())
		{
			return sanitizeKey("char_" + launchHint.trim());
		}
		return DEFAULT_OFFLINE_PROFILE;
	}

	private String resolveCharacterName()
	{
		String live = resolveLiveCharacterName();
		if (live != null && !live.isEmpty())
		{
			return live;
		}
		String launchHint = System.getProperty(LAUNCH_ACCOUNT_PROP);
		if (launchHint != null && !launchHint.trim().isEmpty())
		{
			return launchHint.trim() + " (offline)";
		}
		return "Not logged in";
	}

	private String resolveLiveCharacterName()
	{
		if (client == null || client.getGameState() != GameState.LOGGED_IN)
		{
			return null;
		}
		Player local = client.getLocalPlayer();
		if (local != null && local.getName() != null && !local.getName().trim().isEmpty())
		{
			return local.getName().trim();
		}
		return null;
	}

	public static String sanitizeKey(String raw)
	{
		if (raw == null || raw.trim().isEmpty())
		{
			return DEFAULT_OFFLINE_PROFILE;
		}
		String sanitized = raw.trim().toLowerCase().replaceAll("[^a-z0-9._-]", "_");
		while (sanitized.endsWith("."))
		{
			sanitized = sanitized.substring(0, sanitized.length() - 1);
		}
		if (sanitized.isEmpty())
		{
			return DEFAULT_OFFLINE_PROFILE;
		}
		return sanitized;
	}
}
