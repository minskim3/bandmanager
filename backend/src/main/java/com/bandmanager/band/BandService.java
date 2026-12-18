package com.bandmanager.band;

import java.security.SecureRandom;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BandService {

	private static final String BASE62 = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

	private static final int CODE_LENGTH = 10;

	private final SecureRandom random = new SecureRandom();

	private final BandRepository bandRepository;

	BandService(BandRepository bandRepository) {
		this.bandRepository = bandRepository;
	}

	@Transactional
	Band create(String name) {
		return bandRepository.save(new Band(newCode(), name.strip()));
	}

	@Transactional(readOnly = true)
	public Band getByCode(String code) {
		return bandRepository.findByCode(code)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "밴드를 찾을 수 없어요"));
	}

	// NFR-1: 추측할 수 없는 base62 10자
	private String newCode() {
		StringBuilder code = new StringBuilder(CODE_LENGTH);
		for (int i = 0; i < CODE_LENGTH; i++) {
			code.append(BASE62.charAt(random.nextInt(BASE62.length())));
		}
		return code.toString();
	}

}
