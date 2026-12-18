package com.bandmanager.song;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bandmanager.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.server.ResponseStatusException;

// 실제 YouTube는 부르지 않는다. YouTube 응답 해석은 YoutubeApiClientTest에서 확인한다.
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SongApiTest {

	static final String VIDEO_ID = "dQw4w9WgXcQ";

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@MockitoBean
	YoutubeClient youtube;

	@Test
	@Tag("FR-5")
	void 검색하면_영상_목록을_돌려준다() throws Exception {
		Band band = joinedBand();
		given(youtube.search("혁오 톰보이")).willReturn(
				List.of(new YoutubeVideo(VIDEO_ID, "HYUKOH - TOMBOY", "HYUKOH", "https://i.ytimg.com/vi/x/mqdefault.jpg")));

		search(band, "  혁오 톰보이 ").andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(1)))
			.andExpect(jsonPath("$[0].videoId").value(VIDEO_ID))
			.andExpect(jsonPath("$[0].title").value("HYUKOH - TOMBOY"))
			.andExpect(jsonPath("$[0].channelTitle").value("HYUKOH"))
			.andExpect(jsonPath("$[0].thumbnailUrl").value("https://i.ytimg.com/vi/x/mqdefault.jpg"));
	}

	@Test
	@Tag("FR-5")
	void 검색어가_비어_있으면_YouTube를_부르지_않고_400() throws Exception {
		Band band = joinedBand();

		search(band, "   ").andExpect(status().isBadRequest());
		mvc.perform(get("/api/bands/{code}/youtube-search", band.code).header("X-Member-Token", band.token))
			.andExpect(status().isBadRequest());
		verify(youtube, never()).search(anyString());
	}

	@Test
	@Tag("FR-5")
	void 검색_한도를_다_쓰면_429와_안내_문구() throws Exception {
		Band band = joinedBand();
		given(youtube.search(anyString()))
			.willThrow(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, YoutubeApiClient.QUOTA_EXCEEDED_MESSAGE));

		search(band, "톰보이").andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.detail").value("오늘 검색을 모두 썼어요. 오후 5시 이후 다시 시도해 주세요"));
	}

	@Test
	@Tag("FR-5")
	void 멤버_토큰이_없거나_다른_밴드의_것이면_검색할_수_없다() throws Exception {
		Band band = joinedBand();
		Band other = joinedBand();

		mvc.perform(get("/api/bands/{code}/youtube-search", band.code).param("q", "톰보이"))
			.andExpect(status().isUnauthorized());
		mvc.perform(get("/api/bands/{code}/youtube-search", band.code).param("q", "톰보이")
			.header("X-Member-Token", other.token)).andExpect(status().isUnauthorized());
		verify(youtube, never()).search(anyString());
	}

	@Test
	@Tag("FR-5")
	void 후보곡을_추가하면_영상_ID와_입력한_제목_아티스트만_저장한다() throws Exception {
		Band band = joinedBand();

		String body = addSong(band, VIDEO_ID, "  톰보이 ", " 혁오  ").andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.videoId").value(VIDEO_ID))
			.andExpect(jsonPath("$.title").value("톰보이"))
			.andExpect(jsonPath("$.artist").value("혁오"))
			.andExpect(jsonPath("$.status").value("CANDIDATE"))
			.andReturn()
			.getResponse()
			.getContentAsString();

		Number id = JsonPath.read(body, "$.id");
		Map<String, Object> row = jdbc.queryForMap("select * from song where id = ?", id.longValue());
		assertThat(row)
			.containsOnlyKeys("id", "band_id", "youtube_video_id", "title", "artist", "status", "submitted_by",
					"created_at")
			.containsEntry("submitted_by", band.memberId)
			.containsEntry("youtube_video_id", VIDEO_ID);
	}

	@Test
	@Tag("FR-5")
	void 곡_제목_아티스트_영상_ID가_잘못되면_400() throws Exception {
		Band band = joinedBand();

		addSong(band, VIDEO_ID, " ", "혁오").andExpect(status().isBadRequest());
		addSong(band, VIDEO_ID, "톰보이", "\u3000").andExpect(status().isBadRequest());
		addSong(band, VIDEO_ID, "가".repeat(101), "혁오").andExpect(status().isBadRequest());
		addSong(band, VIDEO_ID, "톰보이", "가".repeat(51)).andExpect(status().isBadRequest());
		addSong(band, "short", "톰보이", "혁오").andExpect(status().isBadRequest());
		addSong(band, "dQw4w9WgXc!", "톰보이", "혁오").andExpect(status().isBadRequest());
		addSong(band, VIDEO_ID, "가".repeat(100), "가".repeat(50)).andExpect(status().isCreated());
	}

	@Test
	@Tag("FR-5")
	void 멤버_토큰이_없으면_곡을_추가할_수_없다() throws Exception {
		Band band = joinedBand();

		mvc.perform(post("/api/bands/{code}/songs", band.code).contentType(MediaType.APPLICATION_JSON)
			.content(songJson(VIDEO_ID, "톰보이", "혁오"))).andExpect(status().isUnauthorized());
	}

	@Test
	@Tag("FR-5")
	void 곡_목록은_YouTube에서_받은_현재_영상_제목과_썸네일을_함께_준다() throws Exception {
		Band band = joinedBand();
		addSong(band, VIDEO_ID, "톰보이", "혁오").andExpect(status().isCreated());
		addSong(band, "aaaaaaaaaaa", "사라진 영상", "누군가").andExpect(status().isCreated());
		given(youtube.videos(anyCollection())).willReturn(Map.of(VIDEO_ID,
				new YoutubeVideo(VIDEO_ID, "HYUKOH - TOMBOY", "HYUKOH", "https://i.ytimg.com/vi/x/mqdefault.jpg")));

		listSongs(band, null).andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(2)))
			.andExpect(jsonPath("$[0].title").value("톰보이"))
			.andExpect(jsonPath("$[0].artist").value("혁오"))
			.andExpect(jsonPath("$[0].status").value("CANDIDATE"))
			.andExpect(jsonPath("$[0].videoId").value(VIDEO_ID))
			.andExpect(jsonPath("$[0].videoTitle").value("HYUKOH - TOMBOY"))
			.andExpect(jsonPath("$[0].thumbnailUrl").value("https://i.ytimg.com/vi/x/mqdefault.jpg"))
			.andExpect(jsonPath("$[1].title").value("사라진 영상"))
			.andExpect(jsonPath("$[1].videoTitle").doesNotExist());
		verify(youtube).videos(List.of(VIDEO_ID, "aaaaaaaaaaa"));
	}

	@Test
	@Tag("FR-5")
	void 상태로_곡_목록을_거른다() throws Exception {
		Band band = joinedBand();
		addSong(band, VIDEO_ID, "톰보이", "혁오").andExpect(status().isCreated());
		given(youtube.videos(anyCollection())).willReturn(Map.of());

		listSongs(band, "CANDIDATE").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
		listSongs(band, "SELECTED").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
		listSongs(band, "WRONG").andExpect(status().isBadRequest());
	}

	@Test
	@Tag("FR-5")
	void 곡이_없으면_YouTube를_부르지_않는다() throws Exception {
		Band band = joinedBand();

		listSongs(band, null).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
		verify(youtube, never()).videos(anyCollection());
	}

	@Test
	@Tag("FR-5")
	void 영상_정보를_못_받아와도_곡_목록은_보여준다() throws Exception {
		Band band = joinedBand();
		addSong(band, VIDEO_ID, "톰보이", "혁오").andExpect(status().isCreated());
		given(youtube.videos(any()))
			.willThrow(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, YoutubeApiClient.QUOTA_EXCEEDED_MESSAGE));

		listSongs(band, null).andExpect(status().isOk())
			.andExpect(jsonPath("$[0].title").value("톰보이"))
			.andExpect(jsonPath("$[0].videoTitle").doesNotExist());
	}

	@Test
	@Tag("NFR-1")
	void 다른_밴드의_곡은_목록에_섞이지_않고_다른_밴드_토큰으로는_볼_수_없다() throws Exception {
		Band bandA = joinedBand();
		Band bandB = joinedBand();
		addSong(bandA, VIDEO_ID, "A의 곡", "혁오").andExpect(status().isCreated());
		addSong(bandB, VIDEO_ID, "B의 곡", "혁오").andExpect(status().isCreated());
		given(youtube.videos(anyCollection())).willReturn(Map.of());

		listSongs(bandA, null).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].title").value("A의 곡"));
		mvc.perform(get("/api/bands/{code}/songs", bandB.code).header("X-Member-Token", bandA.token))
			.andExpect(status().isUnauthorized());
		mvc.perform(post("/api/bands/{code}/songs", bandB.code).header("X-Member-Token", bandA.token)
			.contentType(MediaType.APPLICATION_JSON)
			.content(songJson(VIDEO_ID, "몰래", "추가"))).andExpect(status().isUnauthorized());
		listSongs(bandB, null).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].title").value("B의 곡"));
	}

	@Test
	void 없는_밴드면_404() throws Exception {
		Band band = joinedBand();

		mvc.perform(get("/api/bands/{code}/songs", "nope000000").header("X-Member-Token", band.token))
			.andExpect(status().isNotFound());
	}

	private record Band(String code, String token, long memberId) {
	}

	private Band joinedBand() throws Exception {
		String created = mvc.perform(post("/api/bands").contentType(MediaType.APPLICATION_JSON).content("""
				{"name": "주말밴드"}
				""")).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		String code = JsonPath.read(created, "$.code");
		String joined = mvc
			.perform(post("/api/bands/{code}/members", code).contentType(MediaType.APPLICATION_JSON).content("""
					{"nickname": "민서", "session": "DRUM"}
					"""))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		Number memberId = JsonPath.read(joined, "$.memberId");
		return new Band(code, JsonPath.read(joined, "$.token"), memberId.longValue());
	}

	private ResultActions search(Band band, String q) throws Exception {
		return mvc.perform(
				get("/api/bands/{code}/youtube-search", band.code).param("q", q).header("X-Member-Token", band.token));
	}

	private ResultActions addSong(Band band, String videoId, String title, String artist) throws Exception {
		return mvc.perform(post("/api/bands/{code}/songs", band.code).header("X-Member-Token", band.token)
			.contentType(MediaType.APPLICATION_JSON)
			.content(songJson(videoId, title, artist)));
	}

	private ResultActions listSongs(Band band, String status) throws Exception {
		var request = get("/api/bands/{code}/songs", band.code).header("X-Member-Token", band.token);
		if (status != null) {
			request.param("status", status);
		}
		return mvc.perform(request);
	}

	private static String songJson(String videoId, String title, String artist) {
		return """
				{"videoId": "%s", "title": "%s", "artist": "%s"}
				""".formatted(videoId, title, artist);
	}

}
