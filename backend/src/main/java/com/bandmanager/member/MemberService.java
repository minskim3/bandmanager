package com.bandmanager.member;

import com.bandmanager.band.Band;
import com.bandmanager.band.BandService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MemberService {

	private final SecureRandom random = new SecureRandom();

	private final MemberRepository memberRepository;

	private final BandService bandService;

	MemberService(MemberRepository memberRepository, BandService bandService) {
		this.memberRepository = memberRepository;
		this.bandService = bandService;
	}

	@Transactional
	Joined join(String bandCode, String rawNickname) {
		Band band = bandService.getByCode(bandCode);
		String nickname = rawNickname.strip();
		if (memberRepository.existsByBandIdAndNickname(band.getId(), nickname)) {
			throw duplicateNickname();
		}
		String token = newToken();
		try {
			Member member = memberRepository.saveAndFlush(new Member(band.getId(), nickname, hash(token)));
			return new Joined(member, token);
		}
		catch (DataIntegrityViolationException e) {
			throw duplicateNickname();
		}
	}

	/** 멤버 토큰으로 이 밴드의 멤버를 찾는다. 토큰이 없거나 다른 밴드의 것이면 401 (NFR-1, NFR-2). */
	@Transactional(readOnly = true)
	public Member authenticate(String bandCode, String token) {
		Band band = bandService.getByCode(bandCode);
		if (token == null || token.isBlank()) {
			throw unauthorized();
		}
		return memberRepository.findByTokenHash(hash(token))
			.filter(member -> member.getBandId().equals(band.getId()))
			.orElseThrow(MemberService::unauthorized);
	}

	private String newToken() {
		byte[] bytes = new byte[32];
		random.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	private static String hash(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static ResponseStatusException duplicateNickname() {
		return new ResponseStatusException(HttpStatus.CONFLICT, "이미 쓰고 있는 닉네임이에요");
	}

	private static ResponseStatusException unauthorized() {
		return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "이 밴드에 입장한 기기가 아니에요");
	}

	record Joined(Member member, String token) {
	}

}
