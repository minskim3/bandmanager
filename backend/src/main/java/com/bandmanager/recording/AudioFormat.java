package com.bandmanager.recording;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * NFR-3: 올릴 수 있는 녹음 형식. 형식은 확장자와 파일 시그니처로 정하고, Content-Type은 오디오 계열인지만 본다.
 * 브라우저가 보내는 Content-Type은 기기마다 달라서(안드로이드는 m4a를 audio/mpeg나 application/octet-stream으로 보내기도 한다)
 * 형식 판단에 쓰지 않는다. 저장할 때 쓰는 Content-Type은 여기서 정한다 (변환은 하지 않는다).
 */
enum AudioFormat {

	M4A("m4a", "audio/mp4"),

	MP3("mp3", "audio/mpeg"),

	AAC("aac", "audio/aac");

	/** 시그니처 확인에 읽는 앞부분 바이트 수 */
	static final int HEAD_BYTES = 12;

	private final String extension;

	private final String storedContentType;

	AudioFormat(String extension, String storedContentType) {
		this.extension = extension;
		this.storedContentType = storedContentType;
	}

	String extension() {
		return extension;
	}

	String storedContentType() {
		return storedContentType;
	}

	/** 확장자·시그니처가 한 형식에 맞지 않거나 Content-Type이 오디오 계열이 아니면 비어 있다 */
	static Optional<AudioFormat> detect(String filename, String contentType, byte[] head) {
		if (filename == null || contentType == null || head == null) {
			return Optional.empty();
		}
		String name = filename.toLowerCase(Locale.ROOT);
		String type = contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
		if (!type.startsWith("audio/") && !type.equals("application/octet-stream")) {
			return Optional.empty();
		}
		return Arrays.stream(values())
			.filter(format -> name.endsWith("." + format.extension))
			.filter(format -> format.matchesSignature(head))
			.findFirst();
	}

	private boolean matchesSignature(byte[] head) {
		return switch (this) {
			// ISO 기반 미디어 파일: 4~7번째 바이트가 "ftyp"
			case M4A -> head.length >= 8 && "ftyp".equals(new String(head, 4, 4, StandardCharsets.ISO_8859_1));
			// ID3 태그, 또는 MPEG 오디오 프레임 동기(11비트) + Layer가 00이 아님
			case MP3 -> startsWithId3(head) || (frameSync(head) && (head[1] & 0x06) != 0);
			// ID3 태그, ADTS(12비트 동기 + Layer 00), 또는 ADIF
			case AAC -> startsWithId3(head) || (frameSync(head) && (head[1] & 0xF6) == 0xF0) || startsWith(head, "ADIF");
		};
	}

	private static boolean frameSync(byte[] head) {
		return head.length >= 2 && (head[0] & 0xFF) == 0xFF && (head[1] & 0xE0) == 0xE0;
	}

	private static boolean startsWithId3(byte[] head) {
		return startsWith(head, "ID3");
	}

	private static boolean startsWith(byte[] head, String magic) {
		byte[] bytes = magic.getBytes(StandardCharsets.ISO_8859_1);
		return head.length >= bytes.length && Arrays.equals(head, 0, bytes.length, bytes, 0, bytes.length);
	}

}
