package com.mootrius.ironmanhelper.quest;

import com.mootrius.ironmanhelper.model.GuideStep;
import java.util.Collection;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;

/**
 * Safely checks Quest Helper availability and runtime PluginMessage compatibility
 * using ONLY official RuneLite PluginManager metadata (zero reflection into external plugin internals).
 */
@Singleton
public class QuestCompatibilityService
{
	public static final String QUEST_HELPER_NAMESPACE = "questhelper";
	public static final String START_MESSAGE_NAME = "start";
	public static final String SELECTED_MESSAGE_NAME = "selected";
	public static final String SOURCE_PLUGIN_NAME = "Ironman Helper";

	private final PluginManager pluginManager;
	private volatile boolean confirmedInboundPluginMessageSupport = false;
	private volatile boolean confirmedOutboundSelectedSupport = false;

	@Inject
	public QuestCompatibilityService(PluginManager pluginManager)
	{
		this.pluginManager = pluginManager;
	}

	public boolean isQuestHelperInstalled()
	{
		return findQuestHelperPlugin() != null;
	}

	public boolean isQuestHelperEnabled()
	{
		Plugin plugin = findQuestHelperPlugin();
		return plugin != null && pluginManager != null && pluginManager.isPluginEnabled(plugin);
	}

	public QuestIntegrationMode determineModeForStep(GuideStep step)
	{
		if (step == null || step.getQuestHelperName() == null || step.getQuestHelperName().trim().isEmpty())
		{
			return QuestIntegrationMode.UNSUPPORTED_QUEST;
		}
		if (!isQuestHelperInstalled())
		{
			return QuestIntegrationMode.QUEST_HELPER_NOT_INSTALLED;
		}
		if (!isQuestHelperEnabled())
		{
			return QuestIntegrationMode.QUEST_HELPER_DISABLED;
		}
		return confirmedInboundPluginMessageSupport
			? QuestIntegrationMode.PLUGIN_MESSAGE_PR2756
			: QuestIntegrationMode.ASSISTED_FALLBACK;
	}

	public void markInboundPluginMessageConfirmed()
	{
		this.confirmedInboundPluginMessageSupport = true;
	}

	public void markOutboundSelectedConfirmed()
	{
		this.confirmedOutboundSelectedSupport = true;
	}

	public boolean isConfirmedInboundPluginMessageSupport()
	{
		return confirmedInboundPluginMessageSupport;
	}

	public boolean isConfirmedOutboundSelectedSupport()
	{
		return confirmedOutboundSelectedSupport;
	}

	public void resetRuntimeDetection()
	{
		this.confirmedInboundPluginMessageSupport = false;
		this.confirmedOutboundSelectedSupport = false;
	}

	private Plugin findQuestHelperPlugin()
	{
		if (pluginManager == null)
		{
			return null;
		}
		Collection<Plugin> plugins = pluginManager.getPlugins();
		if (plugins == null)
		{
			return null;
		}
		for (Plugin plugin : plugins)
		{
			if (plugin == null)
			{
				continue;
			}
			String simpleName = plugin.getClass().getSimpleName();
			if ("QuestHelperPlugin".equals(simpleName))
			{
				return plugin;
			}
			PluginDescriptor desc = plugin.getClass().getAnnotation(PluginDescriptor.class);
			if (desc != null && "Quest Helper".equalsIgnoreCase(desc.name()))
			{
				return plugin;
			}
		}
		return null;
	}
}
