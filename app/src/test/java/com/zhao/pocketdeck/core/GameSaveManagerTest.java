package com.zhao.pocketdeck.core;

import com.zhao.pocketdeck.container.Container;
import com.zhao.pocketdeck.container.DisplayXPresentModeTest;
import com.zhao.pocketdeck.container.Shortcut;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(shadows = DisplayXPresentModeTest.GpuShadow.class)
public class GameSaveManagerTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    @Test public void customFoldersSurviveReloadAndRestoreProgramDataSaves() throws Exception {
        Shortcut shortcut = shortcut();
        File drive = new File(shortcut.container.getRootDir(), ".wine/drive_c");
        File source = new File(drive, "ProgramData/Game/Saves");
        assertTrue(source.mkdirs());
        File save = new File(source, "slot1.sav");
        byte[] contents = "test save".getBytes(StandardCharsets.UTF_8);
        Files.write(save.toPath(), contents);
        File destination = temporary.newFolder();
        GameSaveManager.setLocations(shortcut, "c:\\programdata\\game\\Saves", destination.getPath());

        Shortcut reloaded = new Shortcut(shortcut.container, shortcut.file);
        assertEquals("C:\\programdata\\game\\Saves", GameSaveManager.getSaveFolder(reloaded));
        assertEquals(new File(destination, shortcut.name), GameSaveManager.getGameDir(reloaded));
        GameSaveManager.BackupResult backup = GameSaveManager.backup(reloaded, true);
        assertTrue(backup.error, backup.ok);
        assertEquals(1, backup.fileCount);
        assertTrue(save.delete());
        assertTrue(GameSaveManager.restoreLatest(reloaded).ok);
        assertArrayEquals(contents, Files.readAllBytes(save.toPath()));
    }

    @Test public void legacyProfileArchiveStillRestoresWithCustomFolderConfigured() throws Exception {
        Shortcut shortcut = shortcut();
        GameSaveManager.setLocations(shortcut, "C:\\ProgramData\\Game", temporary.newFolder().getPath());
        File folder = GameSaveManager.getGameDir(shortcut);
        assertTrue(folder.mkdirs());
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(new File(folder, "old.zip").toPath()))) {
            zip.putNextEntry(new ZipEntry("drive_c/users/olduser/Documents/Game/slot1.sav"));
            zip.write(42);
            zip.closeEntry();
        }
        assertEquals(1, GameSaveManager.restoreLatest(shortcut).fileCount);
        File restored = new File(shortcut.container.getRootDir(), ".wine/drive_c/users/xuser/Documents/Game/slot1.sav");
        assertArrayEquals(new byte[]{42}, Files.readAllBytes(restored.toPath()));
    }

    @Test public void rejectsDriveRootsAndTraversal() {
        for (String path : new String[]{"C:\\", "D:/", "C:\\ProgramData\\..\\Game", "C:\\Game\\.\\Save", "C:\\a|b"}) {
            assertThrows(IOException.class, () -> GameSaveManager.normalizeSaveFolder(path));
        }
    }

    @Test public void normalizesAnyDriveLetter() throws Exception {
        assertEquals("D:/Game/Save", GameSaveManager.normalizeSaveFolder("d:\\Game\\Save\\"));
        assertEquals("C:/ProgramData/Game", GameSaveManager.normalizeSaveFolder("/ProgramData/Game"));
    }

    @Test public void backsUpAndRestoresSeveralFoldersOnDifferentDrives() throws Exception {
        Shortcut shortcut = shortcut();
        File wine = new File(shortcut.container.getRootDir(), ".wine");
        File gameDrive = temporary.newFolder("games");
        assertTrue(new File(wine, "dosdevices").mkdirs());
        Files.createSymbolicLink(new File(wine, "dosdevices/d:").toPath(), gameDrive.toPath());
        File first = new File(wine, "drive_c/ProgramData/Game");
        File second = new File(gameDrive, "Game/Save");
        assertTrue(first.mkdirs());
        assertTrue(second.mkdirs());
        File a = new File(first, "settings.ini");
        File b = new File(second, "slot1.sav");
        Files.write(a.toPath(), new byte[]{1});
        Files.write(b.toPath(), new byte[]{2});

        GameSaveManager.setLocations(shortcut, java.util.Arrays.asList("C:\\ProgramData\\Game", "D:\\Game\\Save"),
                temporary.newFolder().getPath());
        Shortcut reloaded = new Shortcut(shortcut.container, shortcut.file);
        assertEquals(java.util.Arrays.asList("C:\\ProgramData\\Game", "D:\\Game\\Save"), GameSaveManager.getSaveFolders(reloaded));
        GameSaveManager.BackupResult backup = GameSaveManager.backup(reloaded, true);
        assertTrue(backup.error, backup.ok);
        assertEquals(2, backup.fileCount);
        assertTrue(a.delete());
        assertTrue(b.delete());
        assertTrue(GameSaveManager.restoreLatest(reloaded).ok);
        assertArrayEquals(new byte[]{1}, Files.readAllBytes(a.toPath()));
        assertArrayEquals(new byte[]{2}, Files.readAllBytes(b.toPath()));
    }

    @Test public void refusesADriveTheContainerDoesNotHave() throws Exception {
        Shortcut shortcut = shortcut();
        assertThrows(IOException.class, () -> GameSaveManager.setLocations(shortcut, "Q:\\Saves", null));
    }

    private Shortcut shortcut() throws IOException {
        Container container = new Container(1);
        container.setRootDir(temporary.newFolder());
        File file = new File(container.getRootDir(), "Game.desktop");
        Files.write(file.toPath(), "[Desktop Entry]\nName=Game\nExec=wine Game.exe\n".getBytes(StandardCharsets.UTF_8));
        return new Shortcut(container, file);
    }
}
