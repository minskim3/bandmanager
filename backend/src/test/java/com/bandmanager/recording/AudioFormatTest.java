package com.bandmanager.recording;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("NFR-3")
class AudioFormatTest {

	static final byte[] M4A = { 0, 0, 0, 0x20, 'f', 't', 'y', 'p', 'M', '4', 'A', ' ' };

	static final byte[] MP3_FRAME = { (byte) 0xFF, (byte) 0xFB, (byte) 0x90, 0x64 };

	static final byte[] ADTS = { (byte) 0xFF, (byte) 0xF1, 0x50, (byte) 0x80 };

	static final byte[] ID3 = "ID3\u0004\u0000".getBytes(StandardCharsets.ISO_8859_1);

	@Test
	void 확장자_Content_Type_시그니처가_모두_맞으면_형식을_알아낸다() {
		assertThat(AudioFormat.detect("합주.M4A", "audio/x-m4a", M4A)).contains(AudioFormat.M4A);
		assertThat(AudioFormat.detect("a.mp3", "audio/mpeg", MP3_FRAME)).contains(AudioFormat.MP3);
		assertThat(AudioFormat.detect("a.mp3", "audio/mpeg", ID3)).contains(AudioFormat.MP3);
		assertThat(AudioFormat.detect("a.aac", "audio/aac; charset=binary", ADTS)).contains(AudioFormat.AAC);
	}

	@Test
	void 기기마다_다른_Content_Type이어도_오디오_계열이면_확장자와_시그니처로_받는다() {
		assertThat(AudioFormat.detect("녹음.m4a", "audio/mpeg", M4A)).contains(AudioFormat.M4A);
		assertThat(AudioFormat.detect("녹음.m4a", "audio/mp4a-latm", M4A)).contains(AudioFormat.M4A);
		assertThat(AudioFormat.detect("녹음.m4a", "application/octet-stream", M4A)).contains(AudioFormat.M4A);
	}

	@Test
	void 셋_중_하나라도_맞지_않으면_거부한다() {
		assertThat(AudioFormat.detect("a.wav", "audio/x-m4a", M4A)).isEmpty();
		assertThat(AudioFormat.detect("a.m4a", "video/mp4", M4A)).isEmpty();
		assertThat(AudioFormat.detect("a.m4a", "text/html", M4A)).isEmpty();
		assertThat(AudioFormat.detect("a.m4a", "audio/x-m4a", MP3_FRAME)).isEmpty();
		assertThat(AudioFormat.detect("a.m4a", null, M4A)).isEmpty();
		assertThat(AudioFormat.detect(null, "audio/x-m4a", M4A)).isEmpty();
	}

	@Test
	void MP3와_ADTS는_Layer_비트로_구분한다() {
		assertThat(AudioFormat.detect("a.mp3", "audio/mpeg", ADTS)).isEmpty();
		assertThat(AudioFormat.detect("a.aac", "audio/aac", MP3_FRAME)).isEmpty();
	}

	@Test
	void 시그니처보다_짧은_파일은_거부한다() {
		assertThat(AudioFormat.detect("a.m4a", "audio/mp4", new byte[] { 0, 0, 0 })).isEmpty();
		assertThat(AudioFormat.detect("a.mp3", "audio/mpeg", new byte[] { (byte) 0xFF })).isEmpty();
	}

}
