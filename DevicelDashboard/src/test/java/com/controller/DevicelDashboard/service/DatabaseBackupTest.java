package com.controller.DevicelDashboard.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseBackupTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 31);

    @TempDir
    Path dir;

    private DatabaseBackup backup(String mysqldump) {
        return new DatabaseBackup("jdbc:mysql://127.0.0.1:1/pc_control?a=b", "user", "", mysqldump, dir.toString(), 30);
    }

    private Path create(String name) throws Exception {
        return Files.writeString(dir.resolve(name), "x");
    }

    @Test
    void deletesOnlyItsOwnFilesOlderThanKeepDays() throws Exception {
        Path today = create("pc_control_2027-01-31.sql"); // 오늘 백업이 있으면 다시 만들지 않는다.
        Path limit = create("pc_control_2027-01-01.sql");
        Path old = create("pc_control_2026-12-31.sql");
        Path other = create("pc_control_2020-01-01 복사본.sql");
        DatabaseBackup backup = backup("no-such-program");
        backup.backup(TODAY);
        assertFalse(backup.isFailed());
        assertEquals("x", Files.readString(today));
        assertTrue(Files.exists(limit));
        assertFalse(Files.exists(old));
        assertTrue(Files.exists(other));
    }

    @Test
    void failureIsReportedAndKeepsOldBackups() throws Exception {
        Path old = create("pc_control_2026-01-01.sql");
        DatabaseBackup backup = backup("no-such-program");
        backup.backup(TODAY);
        assertTrue(backup.isFailed());
        assertTrue(Files.exists(old));
        assertFalse(Files.exists(dir.resolve("pc_control_2027-01-31.sql")));

        create("pc_control_2027-01-31.sql");
        backup.backup(TODAY);
        assertFalse(backup.isFailed());
    }
}
