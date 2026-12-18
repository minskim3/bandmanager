package com.bandmanager.recording;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;
import java.time.LocalDate;

/** 합주곡의 녹음 파일(S3 키) 또는 영상 링크 (FR-11, 12). 테이크 번호는 저장하지 않는다 (FR-13). */
@Entity
class Recording {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long songId;

	@Enumerated(EnumType.STRING)
	private RecordingType type;

	private String fileKey;

	private String videoUrl;

	private LocalDate rehearsalDate;

	private String place;

	private Long memberId;

	private Long accountId;

	private Instant createdAt;

	protected Recording() {
	}

	Recording(Long songId, RecordingType type, String fileKey, String videoUrl, LocalDate rehearsalDate, String place,
			Long memberId, Long accountId, Instant createdAt) {
		this.songId = songId;
		this.type = type;
		this.fileKey = fileKey;
		this.videoUrl = videoUrl;
		this.rehearsalDate = rehearsalDate;
		this.place = place;
		this.memberId = memberId;
		this.accountId = accountId;
		this.createdAt = createdAt;
	}

	static Recording audio(Long songId, String fileKey, LocalDate rehearsalDate, String place, Long memberId,
			Long accountId) {
		return new Recording(songId, RecordingType.AUDIO, fileKey, null, rehearsalDate, place, memberId, accountId,
				Instant.now());
	}

	static Recording videoLink(Long songId, String videoUrl, LocalDate rehearsalDate, String place, Long memberId,
			Long accountId) {
		return new Recording(songId, RecordingType.VIDEO_LINK, null, videoUrl, rehearsalDate, place, memberId, accountId,
				Instant.now());
	}

	/** FR-16: 올린 카카오 계정만 지울 수 있다. 계정이 탈퇴로 지워졌으면 아무도 못 지운다. */
	boolean uploadedBy(Long accountId) {
		return this.accountId != null && this.accountId.equals(accountId);
	}

	Long getId() {
		return id;
	}

	Long getSongId() {
		return songId;
	}

	RecordingType getType() {
		return type;
	}

	String getFileKey() {
		return fileKey;
	}

	String getVideoUrl() {
		return videoUrl;
	}

	LocalDate getRehearsalDate() {
		return rehearsalDate;
	}

	String getPlace() {
		return place;
	}

	Long getMemberId() {
		return memberId;
	}

	Instant getCreatedAt() {
		return createdAt;
	}

}
