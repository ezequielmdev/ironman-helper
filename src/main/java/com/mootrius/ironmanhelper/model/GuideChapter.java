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
	private String titleDe;
	private String titleFr;
	private String titleNl;
	private String titleJa;
	private String summary;
	private String stage;
	private String wikiUrl;
	private List<String> stepIds;

	public String getLocalizedTitle(GuideLanguage language)
	{
		if (language == null)
		{
			return title;
		}
		switch (language)
		{
			case PT_BR:
				return nonEmpty(titlePt, title);
			case ES:
				return nonEmpty(titleEs, title);
			case DE:
				return nonEmpty(titleDe, title);
			case FR:
				return nonEmpty(titleFr, title);
			case NL:
				return nonEmpty(titleNl, title);
			case JA:
				return nonEmpty(titleJa, title);
			default:
				return title;
		}
	}

	private static String nonEmpty(String value, String fallback)
	{
		return value != null && !value.isEmpty() ? value : fallback;
	}

	public List<String> getStepIdsOrEmpty()
	{
		return stepIds != null ? stepIds : Collections.emptyList();
	}
}
