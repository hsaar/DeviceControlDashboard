package com.controller.DevicelDashboard.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

// 하루에 한 번 mysqldump로 DB 전체를 파일 하나에 저장한다. 복원 방법은 docs/SYSTEM.md에 있다.
// 백업 파일에는 계정의 비밀번호 해시도 들어 있으므로 프로젝트 폴더 밖에 둔다.
@Component
public class DatabaseBackup {

    private static final Pattern FILE = Pattern.compile("pc_control_(\\d{4}-\\d{2}-\\d{2})\\.sql");

    private final String url;
    private final String username;
    private final String password;
    private final String mysqldump;
    private final Path dir;
    private final int keepDays;

    // 백업이 오래 걸려도 예약과 순차 부팅이 멈추지 않게 별도 스레드에서 실행한다.
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "db-backup");
        thread.setDaemon(true);
        return thread;
    });

    private volatile boolean failed;

    public DatabaseBackup(@Value("${spring.datasource.url}") String url,
                          @Value("${spring.datasource.username:}") String username,
                          @Value("${spring.datasource.password:}") String password,
                          @Value("${backup.mysqldump}") String mysqldump,
                          @Value("${backup.dir}") String dir,
                          @Value("${backup.keep-days}") int keepDays) {
        if (keepDays < 1) {
            throw new IllegalArgumentException("backup.keep-days는 1 이상이어야 합니다.");
        }
        this.url = url;
        this.username = username;
        this.password = password;
        this.mysqldump = mysqldump;
        this.dir = Path.of(dir);
        this.keepDays = keepDays;
    }

    // 1시간마다 오늘 백업이 있는지 본다. 서버가 꺼져 있었거나 실패했으면 다음 확인 때 만든다.
    // 첫 백업은 오래된 기록 삭제(LogCleaner, 1분 뒤)보다 먼저 한다.
    @PostConstruct
    void start() {
        if (url.startsWith("jdbc:mysql:")) { // 자동 테스트의 H2는 백업하지 않는다.
            worker.scheduleWithFixedDelay(() -> backup(LocalDate.now()), 20, 3600, TimeUnit.SECONDS);
        }
    }

    @PreDestroy
    void stop() {
        worker.shutdownNow();
    }

    /** 마지막 백업이 실패했는지. 화면 위쪽 알림에 쓴다. */
    public boolean isFailed() {
        return failed;
    }

    /** 마지막 백업 파일이 저장된 시각. 없으면 null */
    public LocalDateTime lastBackupAt() {
        try (Stream<Path> list = Files.list(dir)) {
            Path last = list.filter(f -> FILE.matcher(f.getFileName().toString()).matches())
                    .max(Comparator.comparing(f -> f.getFileName().toString())).orElse(null);
            return last == null ? null
                    : LocalDateTime.ofInstant(Files.getLastModifiedTime(last).toInstant(), ZoneId.systemDefault());
        } catch (IOException e) {
            return null; // 폴더가 아직 없음
        }
    }

    void backup(LocalDate today) {
        try {
            Files.createDirectories(dir);
            Path file = dir.resolve("pc_control_" + today + ".sql");
            if (!Files.exists(file)) {
                dump(file);
                System.out.println("[백업] 저장: " + file);
            }
            failed = false;
            deleteOld(today);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // 서버 종료
        } catch (Exception e) {
            failed = true;
            System.out.println("[백업] 실패: " + e.getMessage());
        }
    }

    private void dump(Path file) throws IOException, InterruptedException {
        URI db = URI.create(url.substring("jdbc:".length()));
        Path temp = dir.resolve(file.getFileName() + ".tmp"); // 끝까지 저장된 것만 .sql로 바꾼다.
        Path errors = dir.resolve("mysqldump_error.log");
        ProcessBuilder builder = new ProcessBuilder(mysqldump,
                "--host=" + db.getHost(), "--port=" + (db.getPort() < 0 ? 3306 : db.getPort()), "--protocol=TCP",
                "--user=" + username, "--single-transaction", "--no-tablespaces", "--set-gtid-purged=OFF",
                "--default-character-set=utf8mb4", "--result-file=" + temp, db.getPath().substring(1));
        builder.environment().put("MYSQL_PWD", password); // 명령줄에 넣으면 작업 관리자에 보인다.
        builder.redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(errors.toFile());

        Process process = builder.start();
        try {
            if (!process.waitFor(10, TimeUnit.MINUTES)) {
                throw new IOException("10분 안에 끝나지 않았습니다.");
            }
            if (process.exitValue() != 0) {
                throw new IOException(new String(Files.readAllBytes(errors), StandardCharsets.UTF_8).strip());
            }
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE);
            Files.deleteIfExists(errors);
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
            }
        }
    }

    // 이 클래스가 만든 이름의 파일만 지운다.
    private void deleteOld(LocalDate today) throws IOException {
        List<Path> files;
        try (Stream<Path> list = Files.list(dir)) {
            files = list.toList();
        }
        for (Path file : files) {
            Matcher name = FILE.matcher(file.getFileName().toString());
            if (name.matches() && LocalDate.parse(name.group(1)).isBefore(today.minusDays(keepDays))) {
                Files.delete(file);
            }
        }
    }
}
