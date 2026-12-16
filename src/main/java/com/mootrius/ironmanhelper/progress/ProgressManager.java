package com.mootrius.ironmanhelper.progress;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.QuestHandoffState;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.RuneLite;

/**
 * Manages per-character local JSON persistence under ~/.runelite/mootrius-ironman-helper/profiles/.
 * Uses atomic writes (.tmp -> target) and rolling .bak backups to guard against file corruption.
 */
@Slf4j
@Singleton
public class ProgressManager
{
	private final Path storageDir;
	private final Gson prettyGson;
	private final GuideManager guideManager;
	private final DataMigrationService migrationService;

	private volatile AccountProgress activeProgress;

	@Inject
	public ProgressManager(Gson baseGson, GuideManager guideManager, DataMigrationService migrationService)
	{
		this(
			RuneLite.RUNELITE_DIR.toPath().resolve("mootrius-ironman-helper").resolve("profiles"),
			baseGson,
			guideManager,
			migrationService
		);
	}

	public ProgressManager(
		Path storageDir,
		Gson baseGson,
		GuideManager guideManager,
		DataMigrationService migrationService)
	{
		this.storageDir = storageDir;
		this.prettyGson = baseGson.newBuilder().setPrettyPrinting().create();
		this.guideManager = guideManager;
		this.migrationService = migrationService;
	}

	public synchronized AccountProgress loadProfile(String profileKey, String characterName)
	{
		String safeKey = AccountProfileManager.sanitizeKey(profileKey);
		Path file = getProfileFile(safeKey);
		Path backup = getBackupFile(safeKey);

		AccountProgress loaded = readProgressSafe(file);
		if (loaded == null && Files.exists(backup))
		{
			log.warn("Primary progress file for '{}' was corrupted or missing; recovering from backup.", safeKey);
			loaded = readProgressSafe(backup);
		}

		if (loaded == null)
		{
			loaded = createFreshProgress(safeKey, characterName);
		}
		else
		{
			loaded.setProfileKey(safeKey);
			if (characterName != null && !characterName.isEmpty() && !characterName.startsWith("Not logged in"))
			{
				loaded.setCharacterName(characterName);
			}
			if (migrationService.migrateIfNeeded(loaded))
			{
				createPreMigrationBackup(file, safeKey);
				saveProgress(loaded);
			}
		}

		this.activeProgress = loaded;
		return loaded;
	}

	public synchronized AccountProgress getActiveProgress()
	{
		if (activeProgress == null)
		{
			activeProgress = createFreshProgress("default_offline", "Not logged in");
		}
		return activeProgress;
	}

	public synchronized void saveActiveProgress()
	{
		if (activeProgress != null)
		{
			saveProgress(activeProgress);
		}
	}

	public synchronized void saveProgress(AccountProgress progress)
	{
		if (progress == null || progress.getProfileKey() == null)
		{
			return;
		}
		try
		{
			Files.createDirectories(storageDir);
			String safeKey = AccountProfileManager.sanitizeKey(progress.getProfileKey());
			Path target = getProfileFile(safeKey);
			Path backup = getBackupFile(safeKey);
			Path temp = storageDir.resolve(safeKey + ".json.tmp");

			progress.setLastUpdatedEpochMs(System.currentTimeMillis());
			String json = prettyGson.toJson(progress);

			// Preserve existing valid file as .bak before replacing
			if (Files.exists(target))
			{
				Files.copy(target, backup, StandardCopyOption.REPLACE_EXISTING);
			}

			Files.writeString(temp, json, StandardCharsets.UTF_8);
			try
			{
				Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			}
			catch (AtomicMoveNotSupportedException ex)
			{
				Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
			}
		}
		catch (IOException ex)
		{
			log.error("Failed to save Ironman Helper progress for profile '{}'", progress.getProfileKey(), ex);
		}
	}

	public synchronized void exportToFile(AccountProgress progress, Path destination) throws IOException
	{
		if (destination.getParent() != null)
		{
			Files.createDirectories(destination.getParent());
		}
		Files.writeString(destination, prettyGson.toJson(progress), StandardCharsets.UTF_8);
	}

	public synchronized AccountProgress importFromFile(Path source, String targetProfileKey, String characterName)
		throws IOException
	{
		String content = Files.readString(source, StandardCharsets.UTF_8);
		AccountProgress imported = prettyGson.fromJson(content, AccountProgress.class);
		if (imported == null)
		{
			throw new IOException("Imported progress file was empty or invalid JSON.");
		}
		imported.setProfileKey(AccountProfileManager.sanitizeKey(targetProfileKey));
		if (characterName != null && !characterName.isEmpty())
		{
			imported.setCharacterName(characterName);
		}
		migrationService.migrateIfNeeded(imported);
		this.activeProgress = imported;
		saveProgress(imported);
		return imported;
	}

	public synchronized AccountProgress resetActiveProgress()
	{
		AccountProgress current = getActiveProgress();
		AccountProgress fresh = createFreshProgress(current.getProfileKey(), current.getCharacterName());
		this.activeProgress = fresh;
		saveProgress(fresh);
		return fresh;
	}

	public Path getProfileFile(String profileKey)
	{
		return storageDir.resolve(AccountProfileManager.sanitizeKey(profileKey) + ".json");
	}

	public Path getBackupFile(String profileKey)
	{
		return storageDir.resolve(AccountProfileManager.sanitizeKey(profileKey) + ".json.bak");
	}

	public Path getStorageDir()
	{
		return storageDir;
	}

	private AccountProgress createFreshProgress(String profileKey, String characterName)
	{
		GuideStep first = guideManager.getFirstStep();
		return AccountProgress.builder()
			.dataVersion(AccountProgress.CURRENT_DATA_VERSION)
			.guideVersion(guideManager.getGuideVersion())
			.profileKey(profileKey)
			.characterName(characterName)
			.lastUpdatedEpochMs(System.currentTimeMillis())
			.currentChapterId(first.getChapterId())
			.currentStepId(first.getId())
			.questHandoffState(QuestHandoffState.inactive())
			.syncedInitially(false)
			.build();
	}

	private AccountProgress readProgressSafe(Path path)
	{
		if (!Files.exists(path))
		{
			return null;
		}
		try
		{
			String json = Files.readString(path, StandardCharsets.UTF_8);
			AccountProgress parsed = prettyGson.fromJson(json, AccountProgress.class);
			if (parsed == null || parsed.getCurrentStepId() == null)
			{
				return null;
			}
			return parsed;
		}
		catch (IOException | JsonParseException ex)
		{
			log.warn("Could not read progress file {}: {}", path, ex.getMessage());
			return null;
		}
	}

	private void createPreMigrationBackup(Path file, String safeKey)
	{
		if (!Files.exists(file))
		{
			return;
		}
		try
		{
			Path migrationBackup = storageDir.resolve(safeKey + ".pre-migration-" + System.currentTimeMillis() + ".json");
			Files.copy(file, migrationBackup, StandardCopyOption.REPLACE_EXISTING);
		}
		catch (IOException ex)
		{
			log.warn("Could not create pre-migration backup for '{}': {}", safeKey, ex.getMessage());
		}
	}
}
