package com.bandmanager.member;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

/** 기기 하나의 멤버 토큰. DB에는 해시만 둔다. 같은 멤버가 기기마다 토큰을 하나씩 가진다 (FR-22.2). */
@Entity
class MemberToken {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long memberId;

	private String tokenHash;

	private Instant createdAt;

	protected MemberToken() {
	}

	MemberToken(Long memberId, String tokenHash) {
		this.memberId = memberId;
		this.tokenHash = tokenHash;
		this.createdAt = Instant.now();
	}

}
