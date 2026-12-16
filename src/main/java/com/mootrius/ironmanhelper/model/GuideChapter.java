package com.mootrius.ironmanhelper.model;

import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import java.util.Collections;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GuideChapter
{
	private String id;
	private int number;
	private String title;
	private String titlePt;
	private String titleEs;
	private String summary;
	private String wikiUrl;
	private List<String> stepIds;

	public String getLocalizedTitle(GuideLanguage language)
	{
		if (language == GuideLanguage.PT_BR && titlePt != null && !titlePt.isEmpty())
		{
			return titlePt;
		}
		if (language == GuideLanguage.ES && titleEs != null && !titleEs.isEmpty())
		{
			return titleEs;
		}
		return title;
	}

	public List<String> getStepIdsOrEmpty()
	{
		return stepIds != null ? stepIds : Collections.emptyList();
	}
}
