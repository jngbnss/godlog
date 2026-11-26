package dev.godlog.system;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 백업 스크립트가 성공할 때마다 남기는 시각 파일을 읽는다. 조용히 실패한 백업을 화면에서 알아채기 위한 것. */
@Component
public class BackupStatusReader {

	public record BackupStatus(Instant lastBackupAt, Long daysAgo) {
	}

	private final Path statusFile;
	private final Clock clock;

	BackupStatusReader(@Value("${app.backup.status-file}") String statusFile, Clock clock) {
		this.statusFile = Path.of(statusFile);
		this.clock = clock;
	}

	public BackupStatus read() {
		try {
			Instant last = Instant.parse(Files.readString(statusFile).strip());
			return new BackupStatus(last, Math.max(0, Duration.between(last, clock.instant()).toDays()));
		}
		catch (Exception e) {
			// 파일이 없거나 읽을 수 없으면 "백업 기록 없음"으로 본다.
			return new BackupStatus(null, null);
		}
	}
}
