package com.mootrius.ironmanhelper;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

/**
 * Official RuneLite developer launcher entrypoint.
 * Supports launching cleanly for CK8, Iron GyomeiH, or any other Jagex account via
 * RuneLite's official built-in Jagex Auth sidebar panel (no credentials stored, no launcher tampering).
 */
public class IronmanHelperPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(IronmanHelperPlugin.class);
		RuneLite.main(args);
	}
}
