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

	private Long accountId;

	private Instant createdAt;

	protected Member() {
	}

	Member(Long bandId, String nickname) {
		this.bandId = bandId;
		this.nickname = nickname;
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

	public Long getAccountId() {
		return accountId;
	}

	void linkAccount(Long accountId) {
		this.accountId = accountId;
	}

}
