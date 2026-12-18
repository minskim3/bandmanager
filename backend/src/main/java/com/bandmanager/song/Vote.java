package com.bandmanager.song;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

/** 후보곡 한 곡에 멤버 한 명이 주는 1표 (FR-8). 추가는 VoteRepository.insertIgnoringDuplicate로만 한다. */
@Entity
class Vote {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long songId;

	private Long memberId;

	private Instant createdAt;

	protected Vote() {
	}

}
