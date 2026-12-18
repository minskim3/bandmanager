package com.bandmanager.member;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

	@Enumerated(EnumType.STRING)
	private Session session;

	private Long accountId;

	private Instant createdAt;

	protected Member() {
	}

	Member(Long bandId, String nickname, Session session) {
		this.bandId = bandId;
		this.nickname = nickname;
		this.session = session;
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

	public Session getSession() {
		return session;
	}

	public Long getAccountId() {
		return accountId;
	}

	void linkAccount(Long accountId) {
		this.accountId = accountId;
	}

}
