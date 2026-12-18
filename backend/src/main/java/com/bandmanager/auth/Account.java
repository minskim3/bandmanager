package com.bandmanager.auth;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

/** 카카오 로그인 사용자. 카카오 회원번호와 닉네임만 둔다 (FR-20, NFR-15). */
@Entity
public class Account {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long kakaoId;

	private String kakaoNickname;

	private Instant createdAt;

	protected Account() {
	}

	Account(Long kakaoId, String kakaoNickname) {
		this.kakaoId = kakaoId;
		this.kakaoNickname = kakaoNickname;
		this.createdAt = Instant.now();
	}

	public Long getId() {
		return id;
	}

	Long getKakaoId() {
		return kakaoId;
	}

	String getKakaoNickname() {
		return kakaoNickname;
	}

	void updateNickname(String kakaoNickname) {
		this.kakaoNickname = kakaoNickname;
	}

}
