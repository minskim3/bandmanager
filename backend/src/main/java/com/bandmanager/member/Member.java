package com.bandmanager.member;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

@Entity
public class Member {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long bandId;

	private String nickname;

	private String tokenHash;

	private Instant createdAt;

	protected Member() {
	}

	Member(Long bandId, String nickname, String tokenHash) {
		this.bandId = bandId;
		this.nickname = nickname;
		this.tokenHash = tokenHash;
		this.createdAt = Instant.now();
	}

	public Long getId() {
		return id;
	}

	public Long getBandId() {
		return bandId;
	}

	public String getNickname() {
		return nickname;
	}

}
