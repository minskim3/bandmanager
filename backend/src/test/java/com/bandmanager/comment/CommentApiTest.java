package com.bandmanager.comment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bandmanager.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class CommentApiTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	@Tag("FR-17")
	@Tag("FR-18")
	void 로그인_없이_재생_위치에_댓글을_달고_재생_위치순으로_본다() throws Exception {
		Band band = band();
		long recordingId = audio(band, "2026-12-01T10:00:00Z");

		write(band.code, band.minseo, recordingId, "  여기 박자 빨라져요  ", 95).andExpect(status().isCreated());
		write(band.code, band.jiwoo, recordingId, "인트로 좋다", 3).andExpect(status().isCreated());
		write(band.code, band.jiwoo, recordingId, "같은 위치 두 번째", 95).andExpect(status().isCreated());

		comments(band.code, band.minseo, recordingId).andExpect(status().isOk())
			.andExpect(jsonPath("$[*].seconds", contains(3, 95, 95)))
			.andExpect(jsonPath("$[*].content", contains("인트로 좋다", "여기 박자 빨라져요", "같은 위치 두 번째")))
			.andExpect(jsonPath("$[*].nickname", contains("지우", "민서", "지우")))
			.andExpect(jsonPath("$[*].mine", contains(false, true, false)));
	}

	@Test
	@Tag("FR-17")
	void 댓글이_비었거나_200자를_넘거나_재생_위치가_음수면_400() throws Exception {
		Band band = band();
		long recordingId = audio(band, "2026-12-01T10:00:00Z");

		write(band.code, band.minseo, recordingId, "   ", 0).andExpect(status().isBadRequest());
		write(band.code, band.minseo, recordingId, "가".repeat(201), 0).andExpect(status().isBadRequest());
		write(band.code, band.minseo, recordingId, "앞", -1).andExpect(status().isBadRequest());
		write(band.code, band.minseo, recordingId, "가".repeat(200), 0).andExpect(status().isCreated());
		mvc.perform(post("/api/bands/{code}/recordings/{id}/comments", band.code, recordingId)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"content\": \"토큰 없음\", \"seconds\": 1}")).andExpect(status().isUnauthorized());
	}

	@Test
	@Tag("FR-17")
	void 영상_링크에는_댓글을_달_수_없다() throws Exception {
		Band band = band();
		long videoId = jdbc.queryForObject("""
				insert into recording (song_id, type, video_url, rehearsal_date, member_id, created_at)
				values (?, 'VIDEO_LINK', 'https://youtu.be/x', '2026-12-01', ?, now()) returning id
				""", Long.class, band.songId, band.minseoId);

		write(band.code, band.minseo, videoId, "영상", 0).andExpect(status().isNotFound());
	}

	@Test
	@Tag("FR-19")
	void 내가_쓴_댓글만_지울_수_있다() throws Exception {
		Band band = band();
		long recordingId = audio(band, "2026-12-01T10:00:00Z");
		long commentId = id(write(band.code, band.minseo, recordingId, "지울 댓글", 10));

		mvc.perform(delete("/api/bands/{code}/comments/{id}", band.code, commentId).header("X-Member-Token", band.jiwoo))
			.andExpect(status().isForbidden());
		mvc.perform(delete("/api/bands/{code}/comments/{id}", band.code, commentId).header("X-Member-Token", band.minseo))
			.andExpect(status().isNoContent());
		comments(band.code, band.minseo, recordingId).andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	@Tag("NFR-1")
	void 다른_밴드의_녹음과_댓글은_보거나_쓰거나_지울_수_없다() throws Exception {
		Band band = band();
		Band other = band();
		long recordingId = audio(band, "2026-12-01T10:00:00Z");
		long commentId = id(write(band.code, band.minseo, recordingId, "우리 밴드 댓글", 10));

		comments(other.code, other.minseo, recordingId).andExpect(status().isNotFound());
		write(other.code, other.minseo, recordingId, "남의 밴드", 1).andExpect(status().isNotFound());
		mvc.perform(delete("/api/bands/{code}/comments/{id}", other.code, commentId).header("X-Member-Token", other.minseo))
			.andExpect(status().isNotFound());
		// 다른 밴드 토큰으로 우리 밴드 코드에 접근해도 막힌다
		comments(band.code, other.minseo, recordingId).andExpect(status().isUnauthorized());
	}

	@Test
	@Tag("FR-14")
	void 밴드_홈에서_최근_녹음_4개와_각각의_마지막_댓글을_본다() throws Exception {
		Band band = band();
		Band other = band();
		audio(band, "2026-12-01T10:00:00Z");
		long second = audio(band, "2026-12-02T10:00:00Z");
		long third = audio(band, "2026-12-03T10:00:00Z");
		long fourth = audio(band, "2026-12-04T10:00:00Z");
		long newest = audio(band, "2026-12-05T10:00:00Z");
		audio(other, "2026-12-06T10:00:00Z");
		jdbc.update("""
				insert into recording (song_id, type, video_url, rehearsal_date, member_id, created_at)
				values (?, 'VIDEO_LINK', 'https://youtu.be/x', '2026-12-07', ?, '2026-12-07T10:00:00Z')
				""", band.songId, band.minseoId);
		write(band.code, band.minseo, newest, "처음 쓴 댓글", 50).andExpect(status().isCreated());
		write(band.code, band.jiwoo, newest, "나중에 쓴 댓글", 10).andExpect(status().isCreated());

		mvc.perform(get("/api/bands/{code}/recordings/recent", band.code).header("X-Member-Token", band.minseo))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[*].id", contains((int) newest, (int) fourth, (int) third, (int) second)))
			.andExpect(jsonPath("$[0].songTitle").value("톰보이"))
			.andExpect(jsonPath("$[0].uploader").value("민서"))
			.andExpect(jsonPath("$[0].lastComment.content").value("나중에 쓴 댓글"))
			.andExpect(jsonPath("$[0].lastComment.nickname").value("지우"))
			.andExpect(jsonPath("$[0].lastComment.seconds").value(10))
			.andExpect(jsonPath("$[1].lastComment").value(nullValue()));
		mvc.perform(get("/api/bands/{code}/recordings/recent", band.code)).andExpect(status().isUnauthorized());
	}

	@Test
	@Tag("FR-16")
	void 녹음을_지우면_댓글도_지워진다() throws Exception {
		Band band = band();
		long recordingId = audio(band, "2026-12-01T10:00:00Z");
		write(band.code, band.minseo, recordingId, "댓글", 1).andExpect(status().isCreated());

		jdbc.update("delete from recording where id = ?", recordingId);

		assertThat(jdbc.queryForObject("select count(*) from comment where recording_id = ?", Integer.class,
					recordingId))
			.isZero();
	}

	record Band(String code, long songId, String minseo, long minseoId, String jiwoo) {
	}

	/** 합주곡 하나와 멤버 민서·지우. 댓글은 로그인이 필요 없어서 카카오 연결은 하지 않는다 */
	private Band band() throws Exception {
		String created = mvc.perform(post("/api/bands").contentType(MediaType.APPLICATION_JSON).content("""
				{"name": "주말밴드"}
				""")).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		String code = JsonPath.read(created, "$.code");
		String minseoJoined = join(code, "민서");
		String minseo = JsonPath.read(minseoJoined, "$.token");
		long minseoId = JsonPath.<Number>read(minseoJoined, "$.memberId").longValue();
		String jiwoo = JsonPath.read(join(code, "지우"), "$.token");
		String added = mvc.perform(post("/api/bands/{code}/songs", code).header("X-Member-Token", minseo)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"videoId\": \"dQw4w9WgXcQ\", \"title\": \"톰보이\", \"artist\": \"혁오\"}"))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		long songId = JsonPath.<Number>read(added, "$.id").longValue();
		mvc.perform(patch("/api/bands/{code}/songs/{id}", code, songId).header("X-Member-Token", minseo)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"status\": \"SELECTED\"}")).andExpect(status().isNoContent());
		return new Band(code, songId, minseo, minseoId, jiwoo);
	}

	private String join(String code, String nickname) throws Exception {
		return mvc.perform(post("/api/bands/{code}/members", code).contentType(MediaType.APPLICATION_JSON)
			.content("{\"nickname\": \"%s\", \"session\": \"BASS\"}".formatted(nickname)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
	}

	/** S3 업로드는 RecordingApiTest가 확인하므로, 여기서는 녹음 행만 넣는다 */
	private long audio(Band band, String createdAt) {
		return jdbc.queryForObject("""
				insert into recording (song_id, type, file_key, rehearsal_date, member_id, created_at)
				values (?, 'AUDIO', 'bands/test.m4a', '2026-12-01', ?, ?::timestamptz) returning id
				""", Long.class, band.songId, band.minseoId, createdAt);
	}

	private ResultActions write(String code, String token, long recordingId, String content, int seconds)
			throws Exception {
		return mvc.perform(post("/api/bands/{code}/recordings/{id}/comments", code, recordingId)
			.header("X-Member-Token", token)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"content\": \"%s\", \"seconds\": %d}".formatted(content, seconds)));
	}

	private ResultActions comments(String code, String token, long recordingId) throws Exception {
		return mvc.perform(get("/api/bands/{code}/recordings/{id}/comments", code, recordingId)
			.header("X-Member-Token", token));
	}

	private long id(ResultActions created) throws Exception {
		return JsonPath.<Number>read(created.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(),
				"$.id").longValue();
	}

}
