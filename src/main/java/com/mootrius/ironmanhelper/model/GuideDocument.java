package com.mootrius.ironmanhelper.model;

import java.util.Collections;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GuideDocument
{
	private String schemaVersion;
	private String guideVersion;
	private String title;
	private String author;
	private String sourceUrl;
	private long wikiRevisionId;
	private String license;
	private String attribution;
	private int totalChapters;
	private int totalSteps;
	private List<GuideChapter> chapters;
	private List<GuideStep> steps;

	public List<GuideChapter> getChaptersOrEmpty()
	{
		return chapters != null ? chapters : Collections.emptyList();
	}

	public List<GuideStep> getStepsOrEmpty()
	{
		return steps != null ? steps : Collections.emptyList();
	}
}
