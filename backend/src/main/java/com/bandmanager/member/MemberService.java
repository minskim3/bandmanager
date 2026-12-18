package com.bandmanager.member;

import com.bandmanager.band.Band;
import com.bandmanager.band.BandService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MemberService {

	private final SecureRandom random = new SecureRandom();

	private final MemberRepository memberRepository;

	private final MemberTokenRepository memberTokenRepository;

	private final BandService bandService;

	MemberService(MemberRepository memberRepository, MemberTokenRepository memberTokenRepository,
			BandService bandService) {
		this.memberRepository = memberRepository;
		this.memberTokenRepository = memberTokenRepository;
		this.bandService = bandService;
	}

	@Transactional
	Joined join(String bandCode, String rawNickname, Session session) {
		Band band = bandService.getByCode(bandCode);
		String nickname = rawNickname.strip();
		if (memberRepository.existsByBandIdAndNickname(band.getId(), nickname)) {
			throw duplicateNickname();
		}
		Member member;
		try {
			member = memberRepository.saveAndFlush(new Member(band.getId(), nickname, session));
		}
		catch (DataIntegrityViolationException e) {
			throw duplicateNickname();
		}
		return new Joined(member, issueToken(member));
	}

	/**
	 * FR-22: 지금 기기의 멤버와 로그인한 카카오 계정을 연결한다. 연결은 밴드마다 따로다 (FR-22.4).
	 * token은 이 기기가 다른 멤버로 바뀌었을 때(FR-22.2)만 새로 발급하고, 아니면 null.
	 */
	@Transactional
	Joined linkAccount(String bandCode, String token, Long accountId) {
		Member me = authenticate(bandCode, token);
		if (me.getAccountId() != null) {
			if (me.getAccountId().equals(accountId)) {
				return new Joined(me, null);
			}
			// FR-22.3
			throw new ResponseStatusException(HttpStatus.CONFLICT, "이 멤버는 다른 카카오 계정과 연결되어 있어요");
		}
		// FR-22.2: 다른 기기의 토큰은 그대로 두고 이 기기용 토큰을 하나 더 발급한다
		Member linked = memberRepository.findByBandIdAndAccountId(me.getBandId(), accountId).orElse(null);
		if (linked != null) {
			return new Joined(linked, issueToken(linked));
		}
		// FR-22.1
		me.linkAccount(accountId);
		memberRepository.saveAndFlush(me);
		return new Joined(me, null);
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

	private String issueToken(Member member) {
		String token = newToken();
		memberTokenRepository.save(new MemberToken(member.getId(), hash(token)));
		return token;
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

	/** FR-24: 입장한 순서 */
	@Transactional(readOnly = true)
	List<Member> members(String bandCode, String token) {
		Member me = authenticate(bandCode, token);
		return memberRepository.findByBandIdOrderById(me.getBandId());
	}

	record Joined(Member member, String token) {
	}

}
