package com.bandmanager.song;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bandmanager.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class VoteApiTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@MockitoBean
	YoutubeClient youtube;

	@BeforeEach
	void youtubeAnswersNothing() {
		given(youtube.videos(anyCollection())).willReturn(Map.of());
	}

	@Test
	@Tag("FR-8")
	void 투표하면_득표수와_내_투표가_보이고_다시_누르면_취소된다() throws Exception {
		String code = newBand();
		String minseo = join(code, "민서");
		String jiwoo = join(code, "지우");
		long song = addSong(code, minseo, "톰보이");

		vote(code, minseo, song).andExpect(status().isNoContent());
		vote(code, jiwoo, song).andExpect(status().isNoContent());
		list(code, minseo).andExpect(jsonPath("$[0].voteCount").value(2)).andExpect(jsonPath("$[0].myVote").value(true));

		unvote(code, minseo, song).andExpect(status().isNoContent());
		list(code, minseo).andExpect(jsonPath("$[0].voteCount").value(1)).andExpect(jsonPath("$[0].myVote").value(false));
		list(code, jiwoo).andExpect(jsonPath("$[0].myVote").value(true));

		// 투표하지 않은 곡을 취소해도 오류가 아니다
		unvote(code, minseo, song).andExpect(status().isNoContent());
	}

	@Test
	@Tag("FR-8")
	void 같은_곡에_여러_번_투표해도_1표만_센다() throws Exception {
		String code = newBand();
		String minseo = join(code, "민서");
		long song = addSong(code, minseo, "톰보이");

		vote(code, minseo, song).andExpect(status().isNoContent());
		vote(code, minseo, song).andExpect(status().isNoContent());

		// 동시에 눌러도 1표 (유니크 제약 위반이 500으로 나가지 않는다)
		ExecutorService pool = Executors.newFixedThreadPool(4);
		List<Callable<Integer>> votes = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			votes.add(() -> vote(code, minseo, song).andReturn().getResponse().getStatus());
		}
		for (Future<Integer> result : pool.invokeAll(votes)) {
			assertThat(result.get()).isEqualTo(204);
		}
		pool.shutdown();

		assertThat(jdbc.queryForObject("select count(*) from vote where song_id = ?", Integer.class, song)).isEqualTo(1);
	}

	@Test
	@Tag("FR-10")
	void 후보곡은_득표순이고_같으면_먼저_추가된_곡이_위() throws Exception {
		String code = newBand();
		String a = join(code, "민서");
		String b = join(code, "지우");
		long first = addSong(code, a, "첫 곡");
		long second = addSong(code, a, "둘째 곡");
		long third = addSong(code, a, "셋째 곡");

		vote(code, a, third);
		vote(code, b, third);
		vote(code, a, second);

		list(code, a, "CANDIDATE").andExpect(jsonPath("$[*].id").value(contains((int) third, (int) second, (int) first)));
	}

	@Test
	@Tag("FR-9")
	void 확정하면_합주곡_목록으로_옮겨진다() throws Exception {
		String code = newBand();
		String minseo = join(code, "민서");
		String jiwoo = join(code, "지우");
		long song = addSong(code, minseo, "톰보이");
		addSong(code, minseo, "위잉위잉");

		// 곡을 올린 사람이 아니어도 확정할 수 있다
		select(code, jiwoo, song).andExpect(status().isNoContent());
		// 이미 확정된 곡을 다시 확정해도 그대로
		select(code, minseo, song).andExpect(status().isNoContent());

		list(code, minseo, "SELECTED").andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].id").value(song));
		list(code, minseo, "CANDIDATE").andExpect(jsonPath("$", hasSize(1)));
	}

	@Test
	@Tag("FR-8")
	void 합주곡에는_투표할_수_없다() throws Exception {
		String code = newBand();
		String minseo = join(code, "민서");
		long song = addSong(code, minseo, "톰보이");
		select(code, minseo, song);

		vote(code, minseo, song).andExpect(status().isConflict());
	}

	@Test
	@Tag("FR-9")
	void 확정은_SELECTED로만_바꿀_수_있다() throws Exception {
		String code = newBand();
		String minseo = join(code, "민서");
		long song = addSong(code, minseo, "톰보이");

		patchStatus(code, minseo, song, "{\"status\": \"CANDIDATE\"}").andExpect(status().isBadRequest());
		patchStatus(code, minseo, song, "{}").andExpect(status().isBadRequest());
		patchStatus(code, minseo, song, "{\"status\": \"WRONG\"}").andExpect(status().isBadRequest());
	}

	@Test
	@Tag("NFR-1")
	void 다른_밴드의_곡이나_없는_곡에는_투표_확정할_수_없다() throws Exception {
		String codeA = newBand();
		String tokenA = join(codeA, "민서");
		long songA = addSong(codeA, tokenA, "톰보이");
		String codeB = newBand();
		String tokenB = join(codeB, "지우");

		vote(codeB, tokenB, songA).andExpect(status().isNotFound());
		unvote(codeB, tokenB, songA).andExpect(status().isNotFound());
		select(codeB, tokenB, songA).andExpect(status().isNotFound());
		vote(codeA, tokenA, 999_999).andExpect(status().isNotFound());

		list(codeA, tokenA).andExpect(jsonPath("$[0].voteCount").value(0))
			.andExpect(jsonPath("$[0].status").value("CANDIDATE"));
	}

	@Test
	@Tag("NFR-2")
	void 멤버_토큰이_없거나_다른_밴드의_것이면_투표_확정할_수_없다() throws Exception {
		String codeA = newBand();
		String tokenA = join(codeA, "민서");
		long song = addSong(codeA, tokenA, "톰보이");
		String tokenB = join(newBand(), "지우");

		mvc.perform(put("/api/bands/{code}/songs/{id}/vote", codeA, song)).andExpect(status().isUnauthorized());
		vote(codeA, tokenB, song).andExpect(status().isUnauthorized());
		select(codeA, tokenB, song).andExpect(status().isUnauthorized());
	}

	private String newBand() throws Exception {
		String created = mvc.perform(post("/api/bands").contentType(MediaType.APPLICATION_JSON).content("""
				{"name": "주말밴드"}
				""")).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(created, "$.code");
	}

	private String join(String code, String nickname) throws Exception {
		String joined = mvc.perform(post("/api/bands/{code}/members", code).contentType(MediaType.APPLICATION_JSON)
			.content("{\"nickname\": \"%s\", \"session\": \"DRUM\"}".formatted(nickname)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(joined, "$.token");
	}

	private long addSong(String code, String token, String title) throws Exception {
		String added = mvc.perform(post("/api/bands/{code}/songs", code).header("X-Member-Token", token)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"videoId\": \"dQw4w9WgXcQ\", \"title\": \"%s\", \"artist\": \"혁오\"}".formatted(title)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		Number id = JsonPath.read(added, "$.id");
		return id.longValue();
	}

	private ResultActions vote(String code, String token, long songId) throws Exception {
		return mvc.perform(put("/api/bands/{code}/songs/{id}/vote", code, songId).header("X-Member-Token", token));
	}

	private ResultActions unvote(String code, String token, long songId) throws Exception {
		return mvc.perform(delete("/api/bands/{code}/songs/{id}/vote", code, songId).header("X-Member-Token", token));
	}

	private ResultActions select(String code, String token, long songId) throws Exception {
		return patchStatus(code, token, songId, "{\"status\": \"SELECTED\"}");
	}

	private ResultActions patchStatus(String code, String token, long songId, String body) throws Exception {
		return mvc.perform(patch("/api/bands/{code}/songs/{id}", code, songId).header("X-Member-Token", token)
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private ResultActions list(String code, String token) throws Exception {
		return list(code, token, null);
	}

	private ResultActions list(String code, String token, String status) throws Exception {
		var request = get("/api/bands/{code}/songs", code).header("X-Member-Token", token);
		if (status != null) {
			request.param("status", status);
		}
		return mvc.perform(request).andExpect(status().isOk());
	}

}
