package com.bandmanager.comment;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

/** FR-17: 녹음의 재생 위치(초)에 다는 댓글. 녹음 파일에만 달 수 있다 */
@Entity
class Comment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long recordingId;

	private Long memberId;

	private String content;

	private int seconds;

	private Instant createdAt;

	protected Comment() {
	}

	Comment(Long recordingId, Long memberId, String content, int seconds) {
		this.recordingId = recordingId;
		this.memberId = memberId;
		this.content = content;
		this.seconds = seconds;
		this.createdAt = Instant.now();
	}

	Long getId() {
		return id;
	}

	Long getRecordingId() {
		return recordingId;
	}

	Long getMemberId() {
		return memberId;
	}

	String getContent() {
		return content;
	}

	int getSeconds() {
		return seconds;
	}

	Instant getCreatedAt() {
		return createdAt;
	}

}
