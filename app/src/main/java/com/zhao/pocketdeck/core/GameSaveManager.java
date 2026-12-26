package com.zhao.pocketdeck.core;

import android.content.Context;
import android.os.Environment;
import android.util.Log;

import androidx.preference.PreferenceManager;

import com.zhao.pocketdeck.container.Shortcut;
import com.zhao.pocketdeck.xenvironment.ImageFs;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Per-game save discovery, backup and restore.
 *
 * Backups live beside the public artwork directories:
 *   /storage/emulated/0/Winlator/Saves/<Game Name>/
 *
 * Save locations are discovered under the Wine user's common save roots, then persisted in
 * save.json so discovery only has to succeed once. Automatic backups are intentionally scoped:
 * if no per-game root is known they do nothing instead of archiving the whole Wine profile.
 */
public final class GameSaveManager {
    private static final String TAG = "GameSaveManager";
    public static final String EXTRA_ENABLED = "gameSavesEnabled";
    public static final String EXTRA_AUTO_BACKUP = "autoSaveBackup";
    private static final String EXTRA_SAVE_FOLDER = "gameSaveFolder";
    private static final String EXTRA_BACKUP_LOCATION = "gameBackupLocation";
    private static final String CUSTOM_ENTRY_PREFIX = ".ludashi-save-folder/";
    public static final String PREF_ALL_SHORTCUTS = "game_saves_all_shortcuts";
    private static final String AUTO_FILE = "auto-latest.zip";
    private static final String AUTO_PREV_FILE = "auto-prev.zip";
    public static final String PRE_RESTORE_FILE = "pre-restore.zip.bak";
    public static final String CRASH_CANDIDATE_FILE = "crash-candidate.zip.bak";
    private static final int MAX_AUTO_HISTORY = 5;
    private static final String MAP_FILE = "save.json";
    private static final int KEEP_THRESHOLD = 50;

    private static final String[] SAVE_ROOTS = {
            "Documents/My Games",
            "Saved Games",
            "AppData/Roaming",
            "Documents",
            "AppData/Local",
            "AppData/LocalLow"
    };

    private static final String[] IDENTITY_ROOTS = {
            "AppData/Roaming/FLT",
            "AppData/Roaming/GSE Saves/settings"
    };

    private GameSaveManager() {}

    public static final class BackupResult {
        public final boolean ok;
        public final String path;
        public final int fileCount;
        public final boolean wholeProfile;
        public final String error;

        BackupResult(boolean ok, String path, int fileCount, boolean wholeProfile, String error) {
            this.ok = ok;
            this.path = path;
            this.fileCount = fileCount;
            this.wholeProfile = wholeProfile;
            this.error = error;
        }
    }

    public static final class RestoreResult {
        public final boolean ok;
        public final int fileCount;
        public final String error;

        RestoreResult(boolean ok, int fileCount, String error) {
            this.ok = ok;
            this.fileCount = fileCount;
            this.error = error;
        }
    }

    private static final class Candidate {
        final String relPath;
        final int score;

        Candidate(String relPath, int score) {
            this.relPath = relPath;
            this.score = score;
        }
    }

    public static File getGameDir(Shortcut shortcut) {
        String selected = shortcut.getExtra(EXTRA_BACKUP_LOCATION);
        if (!selected.isEmpty()) return new File(selected, sanitize(shortcut.name));
        return defaultGameDir(shortcut);
    }

    private static File defaultGameDir(Shortcut shortcut) {
        File root = new File(Environment.getExternalStorageDirectory(), "Winlator/Saves");
        File named = new File(root, sanitize(shortcut.name));
        if (!named.isDirectory() && (!shortcut.getExtra("gogGameId").isEmpty() || !shortcut.getExtra("ludashiStore").isEmpty())) {
            File legacy = new File(root, sanitize(FileUtils.getBasename(shortcut.file.getPath())));
            if (legacy.isDirectory()) return legacy;
        }
        return named;
    }

    /** The first custom save folder as a Windows path ("C:\\..."), or "" when none is set. */
    public static String getSaveFolder(Shortcut shortcut) {
        List<String> folders = getSaveFolders(shortcut);
        return folders.isEmpty() ? "" : folders.get(0);
    }

    /**
     * The custom save folders as Windows paths ("D:\\Games\\Foo\\Save"), in the order set. Any Wine
     * drive works (C:, the game's D:, an SD card's E:, ...), so saves kept next to the game or on
     * another drive can be backed up too. Empty when save locations are detected automatically.
     */
    public static List<String> getSaveFolders(Shortcut shortcut) {
        List<String> out = new ArrayList<>();
        for (String stored : storedFolders(shortcut)) out.add(toWindowsPath(stored));
        return out;
    }

    public static String getBackupLocation(Shortcut shortcut) {
        return shortcut.getExtra(EXTRA_BACKUP_LOCATION);
    }

    /** One save folder (or none, for automatic detection). */
    public static void setLocations(Shortcut shortcut, String saveFolder, String backupLocation) throws IOException {
        List<String> folders = new ArrayList<>();
        if (saveFolder != null && !saveFolder.trim().isEmpty()) folders.add(saveFolder);
        setLocations(shortcut, folders, backupLocation);
    }

    /** Several save folders, each a Windows path on any Wine drive; an empty list means automatic detection. */
    public static void setLocations(Shortcut shortcut, List<String> saveFolders, String backupLocation) throws IOException {
        List<String> stored = new ArrayList<>();
        for (String folder : saveFolders) {
            if (folder == null || folder.trim().isEmpty()) continue;
            String normalized = normalizeSaveFolder(folder);
            File directory = resolveSaveFolder(shortcut, normalized);
            if (directory.exists() && !directory.isDirectory()) throw new IOException("The save path is not a folder: " + folder.trim());
            boolean duplicate = false;
            for (String other : stored) duplicate |= other.equalsIgnoreCase(normalized);
            if (!duplicate) stored.add(normalized);
        }
        File destination = backupLocation == null || backupLocation.trim().isEmpty() ? null : new File(backupLocation).getCanonicalFile();
        if (destination != null && (!destination.isDirectory() || !destination.canWrite())) {
            throw new IOException("The backup folder is not writable");
        }
        shortcut.putExtra(EXTRA_SAVE_FOLDER, stored.isEmpty() ? null : String.join(FOLDER_SEPARATOR, stored));
        shortcut.putExtra(EXTRA_BACKUP_LOCATION, destination == null ? null : destination.getPath());
        shortcut.saveData();
    }

    /**
     * "D:\\Games\\Foo" / "d:/games/foo" / "Games/Foo" (C: assumed) -> "D:/Games/Foo". The folder must be
     * below a drive's root, and "." / ".." components are refused.
     */
    static String normalizeSaveFolder(String input) throws IOException {
        String path = input.trim().replace('\\', '/');
        char drive = 'C';
        if (path.length() >= 2 && path.charAt(1) == ':' && Character.isLetter(path.charAt(0))) {
            drive = Character.toUpperCase(path.charAt(0));
            path = path.substring(2);
        }
        while (path.startsWith("/")) path = path.substring(1);
        while (path.endsWith("/")) path = path.substring(0, path.length() - 1);
        if (path.isEmpty()) throw new IOException("Choose a folder inside the drive, not the drive itself");
        for (String part : path.split("/", -1)) {
            if (part.isEmpty() || part.equals(".") || part.equals("..") || part.indexOf(':') >= 0
                    || part.indexOf('|') >= 0 || part.indexOf(0) >= 0) throw new IOException("Enter a folder such as C:\\Users\\Public\\Documents\\Game");
        }
        return drive + ":/" + path;
    }

    private static final String FOLDER_SEPARATOR = "|";

    /** The stored folders, normalized ("X:/path"); a legacy value is a C:-relative path. */
    private static List<String> storedFolders(Shortcut shortcut) {
        String raw = shortcut.getExtra(EXTRA_SAVE_FOLDER);
        List<String> out = new ArrayList<>();
        if (raw.isEmpty()) return out;
        for (String part : raw.split("\\|")) {
            if (part.isEmpty()) continue;
            boolean hasDrive = part.length() >= 2 && part.charAt(1) == ':';
            out.add(hasDrive ? part : "C:/" + part);
        }
        return out;
    }

    private static String toWindowsPath(String stored) {
        return stored.substring(0, 2) + "\\" + stored.substring(3).replace('/', '\\');
    }

    /** The Unix directory behind a Wine drive letter: drive_c for C:, else the prefix's dosdevices link. */
    private static File driveRoot(Shortcut shortcut, char letter) throws IOException {
        File wine = new File(shortcut.container.getRootDir(), ".wine");
        File root = letter == 'C' ? new File(wine, "drive_c")
                : new File(wine, "dosdevices/" + Character.toLowerCase(letter) + ":");
        if (letter != 'C' && !root.exists()) throw new IOException("Drive " + letter + ": is not set up in this container");
        return root.getCanonicalFile();
    }

    /** The Wine drive letters this container has (C: first), for the save-folder browser. */
    public static List<Character> availableDrives(Shortcut shortcut) {
        List<Character> out = new ArrayList<>();
        File wine = new File(shortcut.container.getRootDir(), ".wine");
        if (new File(wine, "drive_c").isDirectory()) out.add('C');
        for (char letter = 'D'; letter <= 'Z'; letter++) {
            if (new File(wine, "dosdevices/" + Character.toLowerCase(letter) + ":").isDirectory()) out.add(letter);
        }
        return out;
    }

    /** The Unix directory behind a Wine drive, or null when the container does not have it. */
    public static File driveDirectory(Shortcut shortcut, char letter) {
        try {
            File root = driveRoot(shortcut, Character.toUpperCase(letter));
            return root.isDirectory() ? root : null;
        } catch (IOException e) {
            return null;
        }
    }

    private static File resolveSaveFolder(Shortcut shortcut, String source) throws IOException {
        String normalized = normalizeSaveFolder(source);
        File drive = driveRoot(shortcut, normalized.charAt(0));
        File current = drive;
        for (String component : normalized.substring(3).split("/")) {
            File next = new File(current, component);
            if (!next.exists()) {
                File[] matches = current.listFiles((dir, name) -> name.equalsIgnoreCase(component));
                if (matches != null && matches.length == 1) next = matches[0];
            }
            current = next.getCanonicalFile();
            if (!current.getPath().startsWith(drive.getPath().endsWith(File.separator) ? drive.getPath() : drive.getPath() + File.separator)) {
                throw new IOException("The save folder points outside drive " + normalized.charAt(0) + ":");
            }
        }
        return current;
    }

    /** The custom save folders resolved to Unix directories, in order; empty when none is set. */
    private static List<File> customSaveFolders(Shortcut shortcut) throws IOException {
        List<File> out = new ArrayList<>();
        for (String stored : storedFolders(shortcut)) out.add(resolveSaveFolder(shortcut, stored));
        return out;
    }

    /** Archive prefix of custom folder {@code index}: the first keeps the original single-folder prefix. */
    private static String customPrefix(int index) {
        return index == 0 ? CUSTOM_ENTRY_PREFIX : ".ludashi-save-folder-" + index + "/";
    }

    /** The custom folder index an archive entry belongs to, or -1 for a profile entry. */
    private static int customIndex(String name) {
        if (name.startsWith(CUSTOM_ENTRY_PREFIX)) return 0;
        String head = ".ludashi-save-folder-";
        if (!name.startsWith(head)) return -1;
        int slash = name.indexOf('/', head.length());
        if (slash < 0) return -1;
        try {
            return Integer.parseInt(name.substring(head.length(), slash));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static boolean isEnabled(Shortcut shortcut) {
        return "1".equals(shortcut.getExtra(EXTRA_ENABLED, "0"));
    }

    public static void setEnabled(Shortcut shortcut, boolean enabled) {
        shortcut.putExtra(EXTRA_ENABLED, enabled ? "1" : "0");
        if (!enabled) shortcut.putExtra(EXTRA_AUTO_BACKUP, "0");
        shortcut.saveData();
    }

    public static boolean isAutoBackupEnabled(Shortcut shortcut) {
        return "1".equals(shortcut.getExtra(EXTRA_AUTO_BACKUP, "0"));
    }

    public static void setAutoBackupEnabled(Shortcut shortcut, boolean enabled) {
        shortcut.putExtra(EXTRA_AUTO_BACKUP, enabled ? "1" : "0");
        if (enabled) shortcut.putExtra(EXTRA_ENABLED, "1");
        shortcut.saveData();
    }

    public static boolean isGlobalAutoBackupEnabled(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(PREF_ALL_SHORTCUTS, false);
    }

    public static boolean shouldAutoBackup(Context context, Shortcut shortcut) {
        return isGlobalAutoBackupEnabled(context)
                || (isEnabled(shortcut) && isAutoBackupEnabled(shortcut));
    }

    public static File getLatestBackup(Shortcut shortcut) {
        File dir = getGameDir(shortcut);
        File[] files = dir.listFiles((d, name) -> name.toLowerCase(Locale.ROOT).endsWith(".zip")
                && !name.endsWith(".tmp"));
        if (files == null || files.length == 0) return null;
        File latest = files[0];
        for (int i = 1; i < files.length; i++) {
            if (files[i].lastModified() > latest.lastModified()) latest = files[i];
        }
        return latest;
    }

    public static List<File> listBackups(Shortcut shortcut) {
        File dir = getGameDir(shortcut);
        File[] files = dir.listFiles((d, name) -> {
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".tmp")) return false;
            return lower.endsWith(".zip")
                    || name.equals(PRE_RESTORE_FILE)
                    || name.equals(CRASH_CANDIDATE_FILE);
        });
        if (files == null || files.length == 0) return Collections.emptyList();
        List<File> list = new ArrayList<>();
        Collections.addAll(list, files);
        list.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return list;
    }

    public static boolean deleteBackup(Shortcut shortcut, File archive) {
        if (shortcut == null || archive == null || !archive.isFile()) return false;
        try {
            File gameDir = getGameDir(shortcut).getCanonicalFile();
            File target = archive.getCanonicalFile();
            if (!gameDir.equals(target.getParentFile())) return false;
            return target.delete();
        } catch (IOException e) {
            return false;
        }
    }

    private static void rotateAutoBackups(File gameDir, File latest) {
        // Keep up to MAX_AUTO_HISTORY versions: auto-latest.zip, auto-prev.zip,
        // and auto-history-1..3.zip (backward compatible with auto-prev.zip).
        int historySlots = Math.max(0, MAX_AUTO_HISTORY - 2);
        for (int i = historySlots; i >= 1; i--) {
            File dest = new File(gameDir, "auto-history-" + i + ".zip");
            if (i == historySlots && dest.exists()) dest.delete();
            File src = (i == 1)
                    ? new File(gameDir, AUTO_PREV_FILE)
                    : new File(gameDir, "auto-history-" + (i - 1) + ".zip");
            if (src.exists()) {
                if (dest.exists()) dest.delete();
                if (!src.renameTo(dest)) {
                    FileUtils.copy(src, dest);
                    src.delete();
                }
            }
        }
        File prev = new File(gameDir, AUTO_PREV_FILE);
        if (prev.exists()) prev.delete();
        if (!latest.renameTo(prev) && !latest.delete()) {
            Log.w(TAG, "Could not rotate previous auto backup");
        }
    }

    /** Saves a separate .bak snapshot after a non-zero guest exit without touching normal auto backups. */
    public static BackupResult backupCrashCandidate(Shortcut shortcut) {
        return writeBackupArchive(shortcut, true, CRASH_CANDIDATE_FILE, false);
    }

    public static List<String> getSaveRoots(Shortcut shortcut) {
        List<String> selected = getSaveFolders(shortcut);
        if (!selected.isEmpty()) return selected;
        List<String> remembered = loadMap(shortcut);
        if (!remembered.isEmpty()) return remembered;
        return rediscoverSaveRoots(shortcut);
    }

    public static List<String> rediscoverSaveRoots(Shortcut shortcut) {
        List<String> selected = getSaveFolders(shortcut);
        if (!selected.isEmpty()) return selected;
        List<String> roots = discover(shortcut);
        if (!roots.isEmpty()) saveMap(shortcut, roots);
        return roots;
    }

    public static BackupResult backup(Shortcut shortcut, boolean automatic) {
        String targetName = automatic
                ? AUTO_FILE
                : sanitize(shortcut.name) + "_" + System.currentTimeMillis() + ".zip";
        return writeBackupArchive(shortcut, automatic, targetName, automatic);
    }

    private static BackupResult writeBackupArchive(Shortcut shortcut, boolean requireScopedRoots,
                                                   String targetName, boolean rotateAuto) {
        try {
            List<File> customs = customSaveFolders(shortcut);
            File custom = customs.isEmpty() ? null : customs.get(0);
            File profile = profileDir(shortcut);
            boolean anyCustom = false;
            for (File folder : customs) anyCustom |= folder.isDirectory();
            if (custom != null && !anyCustom) {
                return new BackupResult(false, null, 0, false, "The configured save folders do not exist");
            }
            if (custom == null && !profile.isDirectory()) {
                return new BackupResult(false, null, 0, false, "Wine profile not found");
            }

            List<String> roots = custom == null ? getSaveRoots(shortcut) : Collections.emptyList();
            boolean wholeProfile = custom == null && roots.isEmpty();
            if (requireScopedRoots && wholeProfile) {
                return new BackupResult(false, null, 0, false, "No per-game save location detected");
            }

            File gameDir = getGameDir(shortcut);
            File canonicalGameDir = gameDir.getCanonicalFile();
            for (File folder : customs) {
                if (canonicalGameDir.equals(folder) || canonicalGameDir.getPath().startsWith(folder.getPath() + File.separator)) {
                    return new BackupResult(false, null, 0, false, "The backup folder is inside the save folder");
                }
            }
            if (!gameDir.exists() && !gameDir.mkdirs()) {
                return new BackupResult(false, null, 0, wholeProfile, "Could not create save folder");
            }

            File out = new File(gameDir, targetName);
            File tmp = new File(gameDir, out.getName() + ".tmp");
            if (tmp.exists()) tmp.delete();

            List<String> effectiveRoots = wholeProfile || custom != null ? null : new ArrayList<>(roots);
            if (effectiveRoots != null) {
                for (String identityRoot : IDENTITY_ROOTS) {
                    if (new File(profile, identityRoot).exists() && !effectiveRoots.contains(identityRoot)) {
                        effectiveRoots.add(identityRoot);
                    }
                }
            }

            List<ZipSource> sources = new ArrayList<>();
            if (custom == null) {
                sources.add(new ZipSource(profile, effectiveRoots, ""));
            } else {
                for (int i = 0; i < customs.size(); i++) {
                    if (customs.get(i).isDirectory()) sources.add(new ZipSource(customs.get(i), null, customPrefix(i)));
                }
            }
            int count = writeZip(sources, tmp);
            if (count == 0) {
                tmp.delete();
                return new BackupResult(false, null, 0, wholeProfile, "No save files to back up");
            }

            if (rotateAuto && out.exists()) {
                rotateAutoBackups(gameDir, out);
            } else if (out.exists() && !out.delete()) {
                tmp.delete();
                return new BackupResult(false, null, count, wholeProfile, "Could not replace previous backup");
            }
            if (!tmp.renameTo(out)) {
                FileUtils.copy(tmp, out);
                tmp.delete();
            }
            if (!out.isFile()) {
                return new BackupResult(false, null, count, wholeProfile, "Could not finish backup");
            }

            return new BackupResult(true, out.getAbsolutePath(), count, wholeProfile, null);
        } catch (Exception e) {
            Log.e(TAG, "Backup failed", e);
            return new BackupResult(false, null, 0, false,
                    e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
        }
    }

    public static RestoreResult restoreLatest(Shortcut shortcut) {
        return restoreFile(shortcut, getLatestBackup(shortcut));
    }

    public static RestoreResult restoreFile(Shortcut shortcut, File archive) {
        if (archive == null || !archive.isFile()) return new RestoreResult(false, 0, "No backup found");

        try {
            File profile = profileDir(shortcut);
            if (!profile.exists() && !profile.mkdirs()) {
                return new RestoreResult(false, 0, "Could not create Wine profile");
            }

            // Best-effort safety snapshot before overwriting current saves.
            // Stored with .bak extension so getLatestBackup() (*.zip) never picks it.
            try {
                File gameDir = getGameDir(shortcut);
                if (gameDir.exists() || gameDir.mkdirs()) {
                    List<File> customs = customSaveFolders(shortcut);
                    File custom = customs.isEmpty() ? null : customs.get(0);
                    List<String> roots = custom == null ? getSaveRoots(shortcut) : Collections.emptyList();
                    boolean wholeProfile = custom == null && roots.isEmpty();
                    List<String> effectiveRoots = wholeProfile || custom != null ? null : new ArrayList<>(roots);
                    if (effectiveRoots != null) {
                        for (String identityRoot : IDENTITY_ROOTS) {
                            if (new File(profile, identityRoot).exists() && !effectiveRoots.contains(identityRoot)) {
                                effectiveRoots.add(identityRoot);
                            }
                        }
                    }
                    List<ZipSource> preSources = new ArrayList<>();
                    if (custom == null) {
                        if (!wholeProfile && profile.isDirectory()) {
                            preSources.add(new ZipSource(profile, effectiveRoots, ""));
                        }
                    } else {
                        for (int i = 0; i < customs.size(); i++) {
                            if (customs.get(i).isDirectory()) {
                                preSources.add(new ZipSource(customs.get(i), null, customPrefix(i)));
                            }
                        }
                    }
                    if (!preSources.isEmpty()) {
                        File preOut = new File(gameDir, PRE_RESTORE_FILE);
                        File preTmp = new File(gameDir, PRE_RESTORE_FILE + ".tmp");
                        if (preTmp.exists()) preTmp.delete();
                        int preCount = writeZip(preSources, preTmp);
                        if (preCount > 0) {
                            if (preOut.exists()) preOut.delete();
                            if (!preTmp.renameTo(preOut)) {
                                FileUtils.copy(preTmp, preOut);
                                preTmp.delete();
                            }
                        } else {
                            preTmp.delete();
                        }
                    }
                }
            } catch (Exception ignored) {}

            File canonicalProfile = profile.getCanonicalFile();
            List<File> customTargets = null;
            int written = 0;

            try (ZipInputStream zis = new ZipInputStream(
                    new BufferedInputStream(new FileInputStream(archive)))) {
                ZipEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    String name = entry.getName().replace('\\', '/');
                    int index = customIndex(name);
                    boolean customEntry = index >= 0;
                    File customTarget = null;
                    if (customEntry) {
                        if (customTargets == null) customTargets = customSaveFolders(shortcut);
                        if (index >= customTargets.size()) {
                            return new RestoreResult(false, written, "Set the save folders before restoring this backup");
                        }
                        customTarget = customTargets.get(index);
                        customTarget.mkdirs();
                    }
                    File target = customEntry ? customTarget : canonicalProfile;
                    String rel = customEntry ? name.substring(name.indexOf('/') + 1) : remapArchiveEntry(name);
                    if (rel == null || rel.isEmpty()) {
                        zis.closeEntry();
                        continue;
                    }

                    File out = new File(target, rel).getCanonicalFile();
                    if (!out.getPath().startsWith(target.getPath() + File.separator)) {
                        zis.closeEntry();
                        continue;
                    }

                    if (entry.isDirectory()) {
                        out.mkdirs();
                    } else {
                        if (!customEntry && isIdentityPath(rel) && out.isFile()) {
                            zis.closeEntry();
                            continue;
                        }
                        File parent = out.getParentFile();
                        if (parent != null) parent.mkdirs();
                        try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(out))) {
                            byte[] buffer = new byte[64 * 1024];
                            int read;
                            while ((read = zis.read(buffer)) != -1) bos.write(buffer, 0, read);
                        }
                        written++;
                    }
                    zis.closeEntry();
                }
            }
            return new RestoreResult(true, written, null);
        } catch (Exception e) {
            Log.e(TAG, "Restore failed", e);
            return new RestoreResult(false, 0,
                    e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
        }
    }

    private static File profileDir(Shortcut shortcut) {
        return new File(shortcut.container.getRootDir(), ".wine/drive_c/users/" + ImageFs.USER);
    }

    /** One tree to archive: {@code base} (or only {@code roots} below it), its entries under {@code prefix}. */
    private static final class ZipSource {
        final File base;
        final List<String> roots;
        final String prefix;

        ZipSource(File base, List<String> roots, String prefix) {
            this.base = base;
            this.roots = roots;
            this.prefix = prefix;
        }
    }

    private static int writeZip(List<ZipSource> sources, File out) throws IOException {
        int count = 0;
        try (ZipOutputStream zos = new ZipOutputStream(
                new BufferedOutputStream(new FileOutputStream(out)))) {
            for (ZipSource source : sources) count += writeZipSource(zos, source.base, source.roots, source.prefix);
        }
        return count;
    }

    private static int writeZipSource(ZipOutputStream zos, File profile, List<String> roots, String entryPrefix) throws IOException {
        List<File> starts = new ArrayList<>();
        if (roots == null) {
            starts.add(profile);
        } else {
            File profileCanon = profile.getCanonicalFile();
            String base = profileCanon.getPath() + File.separator;
            for (String rel : roots) {
                File f = new File(profileCanon, rel).getCanonicalFile();
                if ((f.getPath().equals(profileCanon.getPath()) || f.getPath().startsWith(base))
                        && f.exists()) starts.add(f);
            }
        }

        int count = 0;
        Set<String> seen = new HashSet<>();
        {
            ArrayDeque<File> stack = new ArrayDeque<>(starts);
            while (!stack.isEmpty()) {
                File f = stack.removeLast();
                if (!f.exists() || Files.isSymbolicLink(f.toPath())) continue;
                String rel = relative(profile, f);
                if (f.isDirectory()) {
                    if (isNoiseDir(rel)) continue;
                    File[] children = f.listFiles();
                    if (children != null) {
                        for (File child : children) stack.addLast(child);
                    }
                    continue;
                }
                if (isFrontendShortcut(rel)) continue;
                if (!seen.add(rel)) continue;

                zos.putNextEntry(new ZipEntry(entryPrefix + rel));
                try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(f))) {
                    byte[] buffer = new byte[64 * 1024];
                    int read;
                    while ((read = in.read(buffer)) != -1) zos.write(buffer, 0, read);
                }
                zos.closeEntry();
                count++;
            }
        }
        return count;
    }

    private static List<String> loadMap(Shortcut shortcut) {
        File mapFile = new File(defaultGameDir(shortcut), MAP_FILE);
        if (!mapFile.isFile()) return Collections.emptyList();
        try {
            JSONObject json = new JSONObject(FileUtils.readString(mapFile));
            JSONArray arr = json.optJSONArray("roots");
            if (arr == null) return Collections.emptyList();
            File profile = profileDir(shortcut);
            List<String> valid = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                String rel = arr.optString(i, "");
                if (!rel.isEmpty() && new File(profile, rel).exists()) valid.add(rel);
            }
            return valid;
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private static void saveMap(Shortcut shortcut, List<String> roots) {
        try {
            File dir = defaultGameDir(shortcut);
            dir.mkdirs();
            JSONObject json = new JSONObject();
            json.put("game", shortcut.name);
            json.put("roots", new JSONArray(roots));
            json.put("updatedAt", System.currentTimeMillis());
            FileUtils.writeString(new File(dir, MAP_FILE), json.toString(2));
        } catch (Exception e) {
            Log.w(TAG, "Could not persist save map", e);
        }
    }

    private static List<String> discover(Shortcut shortcut) {
        File profile = profileDir(shortcut);
        if (!profile.isDirectory()) return Collections.emptyList();

        List<String> identifiers = new ArrayList<>();
        addIdentifier(identifiers, shortcut.name);
        String exe = shortcut.path != null ? shortcut.path.replace('\\', '/') : "";
        int slash = exe.lastIndexOf('/');
        if (slash >= 0) exe = exe.substring(slash + 1);
        int dot = exe.lastIndexOf('.');
        if (dot > 0) exe = exe.substring(0, dot);
        addIdentifier(identifiers, exe);
        addIdentifier(identifiers, shortcut.wmClass);
        if (identifiers.isEmpty()) return Collections.emptyList();

        Map<String, Candidate> hits = new LinkedHashMap<>();
        for (String root : SAVE_ROOTS) {
            File rootDir = new File(profile, root);
            File[] first = rootDir.listFiles();
            if (first == null) continue;
            for (File d1 : first) {
                if (!d1.isDirectory()) continue;
                scoreCandidate(profile, d1, identifiers, hits);
                File[] second = d1.listFiles();
                if (second != null) {
                    for (File d2 : second) {
                        if (d2.isDirectory()) scoreCandidate(profile, d2, identifiers, hits);
                    }
                }
            }
        }

        List<Candidate> ranked = new ArrayList<>(hits.values());
        ranked.sort((a, b) -> Integer.compare(b.score, a.score));
        List<String> kept = new ArrayList<>();
        for (Candidate candidate : ranked) {
            boolean nested = false;
            for (String parent : kept) {
                if (candidate.relPath.equals(parent) || candidate.relPath.startsWith(parent + "/")) {
                    nested = true;
                    break;
                }
            }
            if (!nested) kept.add(candidate.relPath);
        }
        return kept;
    }

    private static void scoreCandidate(File profile, File dir, List<String> ids,
                                       Map<String, Candidate> out) {
        String candidateName = normalize(dir.getName());
        if (candidateName.isEmpty()) return;
        int best = 0;
        for (String id : ids) best = Math.max(best, score(id, candidateName));
        if (best < KEEP_THRESHOLD) return;

        String rel = relative(profile, dir);
        Candidate old = out.get(rel);
        if (old == null || best > old.score) out.put(rel, new Candidate(rel, best));
    }

    private static void addIdentifier(List<String> out, String raw) {
        String n = normalize(raw);
        if (!n.isEmpty() && !out.contains(n)) out.add(n);
    }

    private static String normalize(String value) {
        if (value == null) return "";
        String lower = value.toLowerCase(Locale.ROOT)
                .replace("®", "").replace("™", "").replace("©", "");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (Character.isLetterOrDigit(c)) out.append(c);
        }
        return out.toString();
    }

    private static int score(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        if (a.equals(b)) return 100;
        if (a.contains(b) || b.contains(a)) return 70;

        int max = Math.max(a.length(), b.length());
        if (max > 0) {
            double ratio = 1.0 - (double) levenshtein(a, b) / max;
            if (ratio >= 0.85) return 50;
        }
        return 0;
    }

    private static int levenshtein(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev;
            prev = cur;
            cur = tmp;
        }
        return prev[b.length()];
    }

    private static String relative(File profile, File f) {
        String base = profile.getAbsolutePath();
        String path = f.getAbsolutePath();
        if (path.equals(base)) return "";
        String rel = path.substring(Math.min(path.length(), base.length()));
        while (rel.startsWith(File.separator)) rel = rel.substring(1);
        return rel.replace(File.separatorChar, '/');
    }

    private static boolean isNoiseDir(String rel) {
        String p = rel.replace('\\', '/').toLowerCase(Locale.ROOT);
        return p.equals("appdata/local/temp")
                || p.startsWith("appdata/local/temp/")
                || p.equals("appdata/local/crashdumps")
                || p.startsWith("appdata/local/crashdumps/");
    }

    private static boolean isFrontendShortcut(String rel) {
        String p = rel.replace('\\', '/').toLowerCase(Locale.ROOT);
        if (!p.startsWith("desktop/")) return false;
        return p.endsWith(".lnk") || p.endsWith(".desktop") || p.endsWith(".url");
    }

    private static boolean isIdentityPath(String rel) {
        String p = rel.replace('\\', '/');
        for (String root : IDENTITY_ROOTS) {
            if (p.equalsIgnoreCase(root) || p.toLowerCase(Locale.ROOT)
                    .startsWith(root.toLowerCase(Locale.ROOT) + "/")) return true;
        }
        return false;
    }

    private static String remapArchiveEntry(String raw) {
        if (raw == null) return null;
        String p = raw.replace('\\', '/');
        while (p.startsWith("/")) p = p.substring(1);
        if (p.isEmpty()) return null;

        String lower = p.toLowerCase(Locale.ROOT);
        if (lower.startsWith("drive_c/users/")) {
            String[] parts = p.split("/", 4);
            if (parts.length < 4) return null;
            p = parts[3];
        }
        if (p.equals("..") || p.startsWith("../") || p.contains("/../")) return null;
        return p;
    }

    private static String sanitize(String name) {
        if (name == null) return "Game";
        String safe = name.replaceAll("[/\\\\:*?\"<>|]", "_").trim();
        return safe.isEmpty() ? "Game" : safe;
    }
}
