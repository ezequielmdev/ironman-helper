package com.mootrius.ironmanhelper.progress;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.QuestHandoffState;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.util.Filepath;

/**
 * Manages per-character local JSON persistence under RuneLite's plugin data directory
 * (~/.runelite/plugin-data/ironman-helper/profiles/) via {@link Filepath}.
 * Uses atomic writes (.tmp -> target) and rolling .bak backups to guard against file corruption.
 */
@Slf4j
@Singleton
public class ProgressManager
{
	private Filepath storageDir;
	private final Gson prettyGson;
	private final GuideManager guideManager;
	private final DataMigrationService migrationService;

	private volatile AccountProgress activeProgress;

	@Inject
	public ProgressManager(Gson baseGson, GuideManager guideManager, DataMigrationService migrationService)
	{
		this(null, baseGson, guideManager, migrationService);
	}

	public ProgressManager(
		Filepath storageDir,
		Gson baseGson,
		GuideManager guideManager,
		DataMigrationService migrationService)
	{
		this.storageDir = storageDir;
		this.prettyGson = baseGson.newBuilder().setPrettyPrinting().create();
		this.guideManager = guideManager;
		this.migrationService = migrationService;
	}

	public synchronized void setStorageDir(Filepath storageDir)
	{
		this.storageDir = storageDir;
	}

	public synchronized AccountProgress loadProfile(String profileKey, String characterName)
	{
		String safeKey = AccountProfileManager.sanitizeKey(profileKey);
		AccountProgress loaded = null;
		Filepath file = null;

		if (storageDir != null)
		{
			file = getProfileFile(safeKey);
			Filepath backup = getBackupFile(safeKey);

			loaded = readProgressSafe(file);
			if (loaded == null && backup.exists())
			{
				log.warn("Primary progress file for '{}' was corrupted or missing; recovering from backup.", safeKey);
				loaded = readProgressSafe(backup);
			}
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
				if (file != null)
				{
					createPreMigrationBackup(file, safeKey);
				}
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
		if (progress == null || progress.getProfileKey() == null || storageDir == null)
		{
			return;
		}
		try
		{
			storageDir.createDirectories();
			String safeKey = AccountProfileManager.sanitizeKey(progress.getProfileKey());
			Filepath target = getProfileFile(safeKey);
			Filepath backup = getBackupFile(safeKey);
			Filepath temp = storageDir.joinSegment(safeKey + ".json.tmp");

			progress.setLastUpdatedEpochMs(System.currentTimeMillis());
			String json = prettyGson.toJson(progress);

			// Preserve existing valid file as .bak before replacing
			if (target.exists())
			{
				target.copyTo(backup, StandardCopyOption.REPLACE_EXISTING);
			}

			temp.write(json);
			try
			{
				temp.moveTo(target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			}
			catch (AtomicMoveNotSupportedException ex)
			{
				temp.moveTo(target, StandardCopyOption.REPLACE_EXISTING);
			}
		}
		catch (IOException ex)
		{
			log.error("Failed to save Ironman Helper progress for profile '{}'", progress.getProfileKey(), ex);
		}
	}

	public synchronized void exportToFile(AccountProgress progress, Filepath destination) throws IOException
	{
		if (!destination.isRoot())
		{
			destination.getParent().createDirectories();
		}
		destination.write(prettyGson.toJson(progress));
	}

	public synchronized AccountProgress importFromFile(Filepath source, String targetProfileKey, String characterName)
		throws IOException
	{
		AccountProgress imported;
		try (BufferedReader reader = source.openBufferedReader())
		{
			imported = prettyGson.fromJson(reader, AccountProgress.class);
		}
		catch (JsonParseException ex)
		{
			throw new IOException("Imported progress file contains invalid JSON.", ex);
		}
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

	public Filepath getProfileFile(String profileKey)
	{
		return storageDir.joinSegment(AccountProfileManager.sanitizeKey(profileKey) + ".json");
	}

	public Filepath getBackupFile(String profileKey)
	{
		return storageDir.joinSegment(AccountProfileManager.sanitizeKey(profileKey) + ".json.bak");
	}

	public Filepath getStorageDir()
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

	private AccountProgress readProgressSafe(Filepath path)
	{
		if (path == null || !path.exists())
		{
			return null;
		}
		try (BufferedReader reader = path.openBufferedReader())
		{
			AccountProgress parsed = prettyGson.fromJson(reader, AccountProgress.class);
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

	private void createPreMigrationBackup(Filepath file, String safeKey)
	{
		if (file == null || !file.exists() || storageDir == null)
		{
			return;
		}
		try
		{
			Filepath migrationBackup = storageDir.joinSegment(
				safeKey + ".pre-migration-" + System.currentTimeMillis() + ".json");
			file.copyTo(migrationBackup, StandardCopyOption.REPLACE_EXISTING);
		}
		catch (IOException ex)
		{
			log.warn("Could not create pre-migration backup for '{}': {}", safeKey, ex.getMessage());
		}
	}
}
