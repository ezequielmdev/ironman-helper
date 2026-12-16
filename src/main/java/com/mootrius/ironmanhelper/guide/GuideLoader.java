package com.mootrius.ironmanhelper.guide;

import com.google.gson.Gson;
import com.mootrius.ironmanhelper.model.GuideDocument;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;

/**
 * Loads the versioned Mootrius Ironman Guide JSON resource using classpath streams
 * (Plugin Hub JAR-safe, never relies on unpacked filesystem URLs).
 */
@Slf4j
@Singleton
public class GuideLoader
{
	public static final String DEFAULT_GUIDE_RESOURCE = "/guide/mootrius_guide.json";

	private final Gson gson;

	@Inject
	public GuideLoader(Gson gson)
	{
		this.gson = gson;
	}

	public GuideDocument loadDefaultGuide()
	{
		return loadFromResource(DEFAULT_GUIDE_RESOURCE);
	}

	public GuideDocument loadFromResource(String resourcePath)
	{
		try (InputStream stream = GuideLoader.class.getResourceAsStream(resourcePath))
		{
			if (stream == null)
			{
				throw new IllegalStateException("Guide resource not found on classpath: " + resourcePath);
			}
			try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8))
			{
				GuideDocument document = gson.fromJson(reader, GuideDocument.class);
				validate(document);
				log.info("Loaded guide '{}' version {} ({} chapters, {} steps)",
					document.getTitle(), document.getGuideVersion(),
					document.getChaptersOrEmpty().size(), document.getStepsOrEmpty().size());
				return document;
			}
		}
		catch (IOException ex)
		{
			throw new IllegalStateException("Failed to load guide resource: " + resourcePath, ex);
		}
	}

	private void validate(GuideDocument document)
	{
		if (document == null)
		{
			throw new IllegalStateException("Parsed guide document is null");
		}
		if (document.getChaptersOrEmpty().isEmpty() || document.getStepsOrEmpty().isEmpty())
		{
			throw new IllegalStateException("Guide document must contain chapters and steps");
		}
	}
}
