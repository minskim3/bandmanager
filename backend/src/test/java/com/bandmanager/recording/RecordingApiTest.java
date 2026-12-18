package com.bandmanager.recording;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bandmanager.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class RecordingApiTest {

	private static final AtomicLong NEXT_KAKAO_ID = new AtomicLong(System.nanoTime());

	private static final byte[] M4A = { 0, 0, 0, 0x20, 'f', 't', 'y', 'p', 'M', '4', 'A', ' ', 1, 2, 3, 4 };

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@MockitoSpyBean
	RecordingRepository recordingRepository;

	@Value("${storage.endpoint}")
	String s3Endpoint;

	S3Client s3;

	@BeforeEach
	void s3Client() {
		s3 = S3Client.builder()
			.region(Region.AP_NORTHEAST_2)
			.endpointOverride(URI.create(s3Endpoint))
			.forcePathStyle(true)
			.credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
			.build();
	}

	@AfterEach
	void closeS3() {
		s3.close();
	}

	@Test
	@Tag("FR-11")
	@Tag("FR-15")
	void 녹음을_올리면_기록에_보이고_서명_URL로_같은_파일을_받는다() throws Exception {
		Band band = bandWithSelectedSong();

		upload(band, band.minseo, m4a("합주.m4a"), "2026-12-18", " 학생회관 B101 ").andExpect(status().isCreated());

		timeline(band, band.minseo.token).andExpect(jsonPath("$", hasSize(1)))
			.andExpect(jsonPath("$[0].rehearsalDate").value("2026-12-18"))
			.andExpect(jsonPath("$[0].recordings[0].type").value("AUDIO"))
			.andExpect(jsonPath("$[0].recordings[0].take").value(nullValue()))
			.andExpect(jsonPath("$[0].recordings[0].place").value("학생회관 B101"))
			.andExpect(jsonPath("$[0].recordings[0].uploader").value("민서"))
			.andExpect(jsonPath("$[0].recordings[0].deletable").value(true));
		long id = onlyRecordingId(band);

		String body = mvc.perform(get("/api/bands/{code}/recordings/{id}/play-url", band.code, id)
			.header("X-Member-Token", band.jiwoo.token)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		HttpResponse<byte[]> file = HttpClient.newHttpClient()
			.send(HttpRequest.newBuilder(URI.create(JsonPath.read(body, "$.url"))).build(),
					HttpResponse.BodyHandlers.ofByteArray());
		assertThat(file.statusCode()).isEqualTo(200);
		assertThat(file.body()).isEqualTo(M4A);
		assertThat(file.headers().firstValue("Content-Type")).contains("audio/mp4");
	}

	@Test
	@Tag("FR-12")
	@Tag("FR-13")
	@Tag("FR-16")
	void 날짜별로_묶고_같은_날_녹음에_테이크를_붙이며_지우면_다시_센다() throws Exception {
		Band band = bandWithSelectedSong();
		upload(band, band.minseo, m4a("1.m4a"), "2026-12-18").andExpect(status().isCreated());
		upload(band, band.jiwoo, m4a("2.m4a"), "2026-12-18").andExpect(status().isCreated());
		upload(band, band.minseo, m4a("old.m4a"), "2026-12-11").andExpect(status().isCreated());
		videoLink(band, band.minseo, "https://youtu.be/abc", "2026-12-18").andExpect(status().isCreated());

		timeline(band, band.minseo.token).andExpect(jsonPath("$[*].rehearsalDate", contains("2026-12-18", "2026-12-11")))
			.andExpect(jsonPath("$[0].recordings[*].take", contains(1, 2, null)))
			.andExpect(jsonPath("$[0].recordings[*].uploader", contains("민서", "지우", "민서")))
			.andExpect(jsonPath("$[0].recordings[*].deletable", contains(true, false, true)))
			.andExpect(jsonPath("$[0].recordings[2].type").value("VIDEO_LINK"))
			.andExpect(jsonPath("$[0].recordings[2].videoUrl").value("https://youtu.be/abc"))
			.andExpect(jsonPath("$[1].recordings[0].take").value(nullValue()));

		long take1 = JsonPath.<Number>read(timelineBody(band), "$[0].recordings[0].id").longValue();
		String key = fileKey(take1);
		deleteRecording(band, band.minseo, take1).andExpect(status().isNoContent());

		timeline(band, band.minseo.token).andExpect(jsonPath("$[0].recordings[*].take", contains(null, null)));
		assertThatThrownBy(() -> s3.headObject(r -> r.bucket(TestcontainersConfiguration.RECORDING_BUCKET).key(key)))
			.isInstanceOf(NoSuchKeyException.class);
	}

	@Test
	@Tag("FR-16")
	void 올린_카카오_계정으로_로그인한_경우에만_지울_수_있다() throws Exception {
		Band band = bandWithSelectedSong();
		upload(band, band.minseo, m4a("합주.m4a"), "2026-12-18").andExpect(status().isCreated());
		long id = onlyRecordingId(band);

		deleteRecording(band, band.jiwoo, id).andExpect(status().isForbidden());
		mvc.perform(delete("/api/bands/{code}/recordings/{id}", band.code, id).header("X-Member-Token", band.minseo.token))
			.andExpect(status().isUnauthorized());
		timeline(band, band.minseo.token).andExpect(jsonPath("$[0].recordings", hasSize(1)));
	}

	@Test
	@Tag("NFR-3")
	void 확장자_Content_Type_시그니처가_맞지_않으면_거부하고_아무것도_저장하지_않는다() throws Exception {
		Band band = bandWithSelectedSong();

		upload(band, band.minseo, new MockMultipartFile("file", "a.wav", "audio/x-m4a", M4A), "2026-12-18")
			.andExpect(status().isBadRequest());
		upload(band, band.minseo, new MockMultipartFile("file", "a.m4a", "text/plain", M4A), "2026-12-18")
			.andExpect(status().isBadRequest());
		upload(band, band.minseo, new MockMultipartFile("file", "a.m4a", "audio/x-m4a", "<html>".getBytes()),
				"2026-12-18")
			.andExpect(status().isBadRequest());
		upload(band, band.minseo, new MockMultipartFile("file", "a.m4a", "audio/x-m4a", new byte[0]), "2026-12-18")
			.andExpect(status().isBadRequest());

		timeline(band, band.minseo.token).andExpect(jsonPath("$", hasSize(0)));
		assertThat(storedFiles(band)).isZero();
	}

	@Test
	@Tag("NFR-3")
	void 파일이_100MB를_넘으면_거부한다() throws Exception {
		Band band = bandWithSelectedSong();
		MockMultipartFile huge = new MockMultipartFile("file", "a.m4a", "audio/x-m4a", M4A) {
			@Override
			public long getSize() {
				return RecordingService.MAX_FILE_SIZE + 1;
			}
		};

		upload(band, band.minseo, huge, "2026-12-18").andExpect(status().isContentTooLarge());
		assertThat(storedFiles(band)).isZero();
	}

	@Test
	@Tag("NFR-11")
	void DB_저장이_실패하면_올라간_파일을_지운다() throws Exception {
		Band band = bandWithSelectedSong();
		willThrow(new DataIntegrityViolationException("저장 실패")).given(recordingRepository).saveAndFlush(any());

		// MockMvc는 처리되지 않은 예외를 500으로 바꾸지 않고 그대로 던진다
		assertThatThrownBy(() -> upload(band, band.minseo, m4a("합주.m4a"), "2026-12-18"))
			.hasRootCauseInstanceOf(DataIntegrityViolationException.class);

		assertThat(storedFiles(band)).isZero();
	}

	@Test
	@Tag("FR-21")
	void 로그인하지_않았거나_이_기기의_멤버와_연결되지_않은_계정이면_올릴_수_없다() throws Exception {
		Band band = bandWithSelectedSong();
		MockHttpSession notLinked = loggedIn();

		mvc.perform(multipart("/api/bands/{code}/songs/{id}/recordings", band.code, band.songId).file(m4a("a.m4a"))
			.param("rehearsalDate", "2026-12-18")
			.header("X-Member-Token", band.minseo.token)).andExpect(status().isUnauthorized());
		mvc.perform(multipart("/api/bands/{code}/songs/{id}/recordings", band.code, band.songId).file(m4a("a.m4a"))
			.param("rehearsalDate", "2026-12-18")
			.header("X-Member-Token", band.minseo.token)
			.session(notLinked)).andExpect(status().isForbidden());
		mvc.perform(post("/api/bands/{code}/songs/{id}/video-links", band.code, band.songId)
			.header("X-Member-Token", band.minseo.token)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"https://youtu.be/abc\", \"rehearsalDate\": \"2026-12-18\"}"))
			.andExpect(status().isUnauthorized());
		assertThat(storedFiles(band)).isZero();
	}

	@Test
	@Tag("FR-11")
	void 후보곡에는_올릴_수_없다() throws Exception {
		Band band = bandWithSelectedSong();
		long candidate = addSong(band.code, band.minseo.token, "후보곡");

		mvc.perform(multipart("/api/bands/{code}/songs/{id}/recordings", band.code, candidate).file(m4a("a.m4a"))
			.param("rehearsalDate", "2026-12-18")
			.header("X-Member-Token", band.minseo.token)
			.session(band.minseo.session)).andExpect(status().isConflict());
	}

	@Test
	@Tag("FR-12")
	void 영상_링크는_http_https만_받는다() throws Exception {
		Band band = bandWithSelectedSong();

		videoLink(band, band.minseo, "javascript:alert(1)", "2026-12-18").andExpect(status().isBadRequest());
		videoLink(band, band.minseo, "https://youtu.be/abc", null).andExpect(status().isBadRequest());
		timeline(band, band.minseo.token).andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	@Tag("NFR-1")
	void 다른_밴드의_곡과_기록에는_접근할_수_없다() throws Exception {
		Band band = bandWithSelectedSong();
		upload(band, band.minseo, m4a("합주.m4a"), "2026-12-18").andExpect(status().isCreated());
		long id = onlyRecordingId(band);
		Band other = bandWithSelectedSong();

		mvc.perform(get("/api/bands/{code}/songs/{id}/recordings", other.code, band.songId)
			.header("X-Member-Token", other.minseo.token)).andExpect(status().isNotFound());
		mvc.perform(get("/api/bands/{code}/recordings/{id}/play-url", other.code, id)
			.header("X-Member-Token", other.minseo.token)).andExpect(status().isNotFound());
		mvc.perform(multipart("/api/bands/{code}/songs/{id}/recordings", other.code, band.songId).file(m4a("a.m4a"))
			.param("rehearsalDate", "2026-12-18")
			.header("X-Member-Token", other.minseo.token)
			.session(other.minseo.session)).andExpect(status().isNotFound());
		deleteRecording(other, other.minseo, id).andExpect(status().isNotFound());
		timeline(band, band.minseo.token).andExpect(jsonPath("$[0].recordings", hasSize(1)));
	}

	record Member(String token, MockHttpSession session) {
	}

	record Band(String code, long bandId, long songId, Member minseo, Member jiwoo) {
	}

	/** 합주곡 하나와, 각자 카카오 로그인해서 이 밴드 멤버와 연결한 민서·지우 */
	private Band bandWithSelectedSong() throws Exception {
		String created = mvc.perform(post("/api/bands").contentType(MediaType.APPLICATION_JSON).content("""
				{"name": "주말밴드"}
				""")).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		String code = JsonPath.read(created, "$.code");
		Member minseo = linkedMember(code, "민서");
		Member jiwoo = linkedMember(code, "지우");
		long songId = addSong(code, minseo.token, "톰보이");
		mvc.perform(patch("/api/bands/{code}/songs/{id}", code, songId).header("X-Member-Token", minseo.token)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"status\": \"SELECTED\"}")).andExpect(status().isNoContent());
		Long bandId = jdbc.queryForObject("select id from band where code = ?", Long.class, code);
		return new Band(code, bandId, songId, minseo, jiwoo);
	}

	private Member linkedMember(String code, String nickname) throws Exception {
		String joined = mvc.perform(post("/api/bands/{code}/members", code).contentType(MediaType.APPLICATION_JSON)
			.content("{\"nickname\": \"%s\", \"session\": \"DRUM\"}".formatted(nickname))).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		String token = JsonPath.read(joined, "$.token");
		MockHttpSession session = loggedIn();
		mvc.perform(post("/api/bands/{code}/members/me/account", code).header("X-Member-Token", token).session(session))
			.andExpect(status().isOk());
		return new Member(token, session);
	}

	/** 카카오 로그인을 마친 세션 (계정을 만들고 세션에 계정 ID를 넣는다) */
	private MockHttpSession loggedIn() {
		Long accountId = jdbc.queryForObject(
				"insert into account (kakao_id, kakao_nickname, created_at) values (?, '카카오', now()) returning id",
				Long.class, NEXT_KAKAO_ID.incrementAndGet());
		MockHttpSession session = new MockHttpSession();
		session.setAttribute("accountId", accountId);
		return session;
	}

	private long addSong(String code, String token, String title) throws Exception {
		String added = mvc.perform(post("/api/bands/{code}/songs", code).header("X-Member-Token", token)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"videoId\": \"dQw4w9WgXcQ\", \"title\": \"%s\", \"artist\": \"혁오\"}".formatted(title)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.<Number>read(added, "$.id").longValue();
	}

	private static MockMultipartFile m4a(String filename) {
		return new MockMultipartFile("file", filename, "audio/x-m4a", M4A);
	}

	private ResultActions upload(Band band, Member member, MockMultipartFile file, String date) throws Exception {
		return upload(band, member, file, date, null);
	}

	private ResultActions upload(Band band, Member member, MockMultipartFile file, String date, String place)
			throws Exception {
		var request = multipart("/api/bands/{code}/songs/{id}/recordings", band.code, band.songId).file(file)
			.header("X-Member-Token", member.token)
			.session(member.session);
		if (date != null) {
			request.param("rehearsalDate", date);
		}
		if (place != null) {
			request.param("place", place);
		}
		return mvc.perform(request);
	}

	private ResultActions videoLink(Band band, Member member, String url, String date) throws Exception {
		String dateJson = date == null ? "null" : "\"" + date + "\"";
		return mvc.perform(post("/api/bands/{code}/songs/{id}/video-links", band.code, band.songId)
			.header("X-Member-Token", member.token)
			.session(member.session)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"%s\", \"rehearsalDate\": %s}".formatted(url, dateJson)));
	}

	private ResultActions deleteRecording(Band band, Member member, long id) throws Exception {
		return mvc.perform(delete("/api/bands/{code}/recordings/{id}", band.code, id)
			.header("X-Member-Token", member.token)
			.session(member.session));
	}

	private ResultActions timeline(Band band, String token) throws Exception {
		return mvc.perform(get("/api/bands/{code}/songs/{id}/recordings", band.code, band.songId)
			.header("X-Member-Token", token)).andExpect(status().isOk());
	}

	private String timelineBody(Band band) throws Exception {
		return timeline(band, band.minseo.token).andReturn().getResponse().getContentAsString();
	}

	private long onlyRecordingId(Band band) throws Exception {
		return JsonPath.<Number>read(timelineBody(band), "$[0].recordings[0].id").longValue();
	}

	private String fileKey(long recordingId) {
		return jdbc.queryForObject("select file_key from recording where id = ?", String.class, recordingId);
	}

	private int storedFiles(Band band) {
		return s3.listObjectsV2(r -> r.bucket(TestcontainersConfiguration.RECORDING_BUCKET)
			.prefix("bands/" + band.bandId + "/")).keyCount();
	}

}
