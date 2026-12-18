package com.bandmanager.song;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

class YoutubeApiClientTest {

	MockRestServiceServer server;

	YoutubeApiClient client;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder();
		server = MockRestServiceServer.bindTo(builder).build();
		client = new YoutubeApiClient(builder, "test-key");
	}

	@Test
	@Tag("FR-5")
	void 검색은_퍼갈_수_있는_영상만_10개까지_요청하고_결과를_읽는다() {
		server.expect(requestTo(startsWith("https://www.googleapis.com/youtube/v3/search?")))
			.andExpect(queryParam("part", "snippet"))
			.andExpect(queryParam("type", "video"))
			.andExpect(queryParam("videoEmbeddable", "true"))
			.andExpect(queryParam("maxResults", "10"))
			.andExpect(queryParam("key", "test-key"))
			.andRespond(withSuccess("""
					{
					  "kind": "youtube#searchListResponse",
					  "items": [{
					    "kind": "youtube#searchResult",
					    "id": {"kind": "youtube#video", "videoId": "dQw4w9WgXcQ"},
					    "snippet": {
					      "title": "Don&#39;t Look Back &amp; Smile",
					      "channelTitle": "Tom &amp; Jerry",
					      "thumbnails": {
					        "default": {"url": "https://i.ytimg.com/vi/dQw4w9WgXcQ/default.jpg", "width": 120},
					        "medium": {"url": "https://i.ytimg.com/vi/dQw4w9WgXcQ/mqdefault.jpg", "width": 320}
					      }
					    }
					  }]
					}
					""", MediaType.APPLICATION_JSON));

		List<YoutubeVideo> videos = client.search("톰보이");

		assertThat(videos).containsExactly(new YoutubeVideo("dQw4w9WgXcQ", "Don't Look Back & Smile", "Tom & Jerry",
				"https://i.ytimg.com/vi/dQw4w9WgXcQ/mqdefault.jpg"));
		server.verify();
	}

	@Test
	@Tag("FR-5")
	void 영상_정보는_ID를_묶어_한_번에_받는다() {
		server.expect(requestTo(startsWith("https://www.googleapis.com/youtube/v3/videos?")))
			.andExpect(queryParam("part", "snippet"))
			.andExpect(queryParam("id", "aaaaaaaaaaa%2Cbbbbbbbbbbb"))
			.andRespond(withSuccess("""
					{
					  "items": [{
					    "id": "aaaaaaaaaaa",
					    "snippet": {
					      "title": "Rock & Roll",
					      "channelTitle": "채널",
					      "thumbnails": {"default": {"url": "https://i.ytimg.com/vi/aaaaaaaaaaa/default.jpg"}}
					    }
					  }]
					}
					""", MediaType.APPLICATION_JSON));

		Map<String, YoutubeVideo> videos = client.videos(List.of("aaaaaaaaaaa", "bbbbbbbbbbb", "aaaaaaaaaaa"));

		assertThat(videos).containsOnlyKeys("aaaaaaaaaaa");
		assertThat(videos.get("aaaaaaaaaaa")).isEqualTo(new YoutubeVideo("aaaaaaaaaaa", "Rock & Roll", "채널",
				"https://i.ytimg.com/vi/aaaaaaaaaaa/default.jpg"));
		server.verify();
	}

	@Test
	@Tag("FR-5")
	void 한도를_다_쓰면_429와_안내_문구() {
		server.expect(requestTo(startsWith("https://www.googleapis.com/youtube/v3/search?")))
			.andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON).body("""
					{
					  "error": {
					    "code": 403,
					    "message": "The request cannot be completed because you have exceeded your quota.",
					    "errors": [{"message": "...", "domain": "youtube.quota", "reason": "quotaExceeded"}]
					  }
					}
					"""));

		assertThatThrownBy(() -> client.search("톰보이")).isInstanceOfSatisfying(ResponseStatusException.class, e -> {
			assertThat(e.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
			assertThat(e.getReason()).isEqualTo("오늘 검색을 모두 썼어요. 오후 5시 이후 다시 시도해 주세요");
		});
	}

	@Test
	void 한도_초과가_아닌_403이나_서버_오류는_502() {
		server.expect(requestTo(startsWith("https://www.googleapis.com/youtube/v3/search?")))
			.andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON).body("""
					{"error": {"code": 403, "errors": [{"reason": "forbidden"}]}}
					"""));

		assertThatThrownBy(() -> client.search("톰보이")).isInstanceOfSatisfying(ResponseStatusException.class,
				e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));

		server.reset();
		server.expect(requestTo(startsWith("https://www.googleapis.com/youtube/v3/search?")))
			.andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

		assertThatThrownBy(() -> client.search("톰보이")).isInstanceOfSatisfying(ResponseStatusException.class,
				e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
	}

	@Test
	void 키가_없으면_YouTube를_부르지_않고_503() {
		YoutubeApiClient noKey = new YoutubeApiClient(RestClient.builder(), "");

		assertThatThrownBy(() -> noKey.search("톰보이")).isInstanceOfSatisfying(ResponseStatusException.class,
				e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
	}

}
