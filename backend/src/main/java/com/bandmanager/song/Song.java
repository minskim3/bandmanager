package com.bandmanager.song;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

/** 영상 ID와 멤버가 입력한 곡 제목·아티스트만 저장한다. 영상 제목·썸네일은 저장하지 않는다 (FR-5.7, NFR-17). */
@Entity
public class Song {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long bandId;

	private String youtubeVideoId;

	private String title;

	private String artist;

	@Enumerated(EnumType.STRING)
	private SongStatus status;

	private Long submittedBy;

	private Instant createdAt;

	protected Song() {
	}

	Song(Long bandId, String youtubeVideoId, String title, String artist, Long submittedBy) {
		this.bandId = bandId;
		this.youtubeVideoId = youtubeVideoId;
		this.title = title;
		this.artist = artist;
		this.status = SongStatus.CANDIDATE;
		this.submittedBy = submittedBy;
		this.createdAt = Instant.now();
	}

	/** FR-9: 합주곡으로 확정. 되돌리는 기능은 없다. */
	void select() {
		this.status = SongStatus.SELECTED;
	}

	public Long getId() {
		return id;
	}

	public Long getBandId() {
		return bandId;
	}

	public String getYoutubeVideoId() {
		return youtubeVideoId;
	}

	public String getTitle() {
		return title;
	}

	public String getArtist() {
		return artist;
	}

	public SongStatus getStatus() {
		return status;
	}

	public Long getSubmittedBy() {
		return submittedBy;
	}

}
