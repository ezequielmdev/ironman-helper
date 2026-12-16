package com.mootrius.ironmanhelper.quest;

public enum QuestIntegrationMode
{
	/**
	 * Quest Helper responded to PR #2756 / PR #2846 PluginMessage protocol.
	 * Automatic helper startup and selection tracking active.
	 */
	PLUGIN_MESSAGE_PR2756("Auto (PluginMessage PR #2756)"),

	/**
	 * Quest Helper is installed and enabled, but the installed release does not yet
	 * include inbound PR #2756 PluginMessage handling. Assisted handoff is active:
	 * overlays suspend, quest name is copied/highlighted, and completion is auto-detected.
	 */
	ASSISTED_FALLBACK("Assisted Handoff (Official Quest Helper)"),

	/**
	 * Quest Helper is installed in RuneLite but currently turned off.
	 */
	QUEST_HELPER_DISABLED("Quest Helper Disabled"),

	/**
	 * Quest Helper is not installed in this RuneLite instance.
	 */
	QUEST_HELPER_NOT_INSTALLED("Quest Helper Not Installed"),

	/**
	 * The current step has no corresponding Quest Helper entry.
	 */
	UNSUPPORTED_QUEST("No Quest Helper Available");

	private final String displayLabel;

	QuestIntegrationMode(String displayLabel)
	{
		this.displayLabel = displayLabel;
	}

	public String getDisplayLabel()
	{
		return displayLabel;
	}
}
