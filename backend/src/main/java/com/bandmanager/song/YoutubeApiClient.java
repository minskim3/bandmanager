package com.bandmanager.song;

import java.time.Duration;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;

/** YouTube Data API v3. 키는 서버 환경 변수로만 받는다 (NFR-5). */
@Component
class YoutubeApiClient implements YoutubeClient {

	static final String QUOTA_EXCEEDED_MESSAGE = "오늘 검색을 모두 썼어요. 오후 5시 이후 다시 시도해 주세요";

	private static final String BASE_URL = "https://www.googleapis.com/youtube/v3";

	private static final int MAX_IDS_PER_REQUEST = 50;

	private final RestClient restClient;

	private final String apiKey;

	@Autowired
	YoutubeApiClient(@Value("${youtube.api-key:}") String apiKey) {
		this(RestClient.builder().requestFactory(timeoutRequestFactory()), apiKey);
	}

	// YouTube가 응답하지 않아도 요청 스레드가 무한정 묶이지 않게 한다. 시간이 지나면 502로 끝난다.
	private static SimpleClientHttpRequestFactory timeoutRequestFactory() {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(Duration.ofSeconds(2));
		factory.setReadTimeout(Duration.ofSeconds(5));
		return factory;
	}

	YoutubeApiClient(RestClient.Builder builder, String apiKey) {
		this.restClient = builder.baseUrl(BASE_URL).build();
		this.apiKey = apiKey;
	}

	@Override
	public List<YoutubeVideo> search(String query) {
		SearchResponse response = call(() -> restClient.get()
			.uri("/search?part=snippet&type=video&videoEmbeddable=true&maxResults=10&q={q}&key={key}", query, apiKey)
			.retrieve()
			.body(SearchResponse.class));
		return response.items()
			.stream()
			// search.list는 제목에 HTML 엔티티(&#39; 등)를 넣어 보낸다. 원래 글자로 되돌린다.
			.map(item -> toVideo(item.id().videoId(), item.snippet(), true))
			.toList();
	}

	@Override
	public Map<String, YoutubeVideo> videos(Collection<String> videoIds) {
		List<String> ids = videoIds.stream().distinct().toList();
		Map<String, YoutubeVideo> videos = new LinkedHashMap<>();
		for (int from = 0; from < ids.size(); from += MAX_IDS_PER_REQUEST) {
			String joined = String.join(",", ids.subList(from, Math.min(from + MAX_IDS_PER_REQUEST, ids.size())));
			VideosResponse response = call(() -> restClient.get()
				.uri("/videos?part=snippet&id={ids}&key={key}", joined, apiKey)
				.retrieve()
				.body(VideosResponse.class));
			for (VideoItem item : response.items()) {
				videos.put(item.id(), toVideo(item.id(), item.snippet(), false));
			}
		}
		return videos;
	}

	private <T> T call(Supplier<T> request) {
		if (apiKey == null || apiKey.isBlank()) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "지금은 곡 검색을 쓸 수 없어요");
		}
		try {
			return request.get();
		}
		catch (HttpClientErrorException.Forbidden e) {
			if (isQuotaExceeded(e)) {
				throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, QUOTA_EXCEEDED_MESSAGE);
			}
			throw youtubeFailed(e);
		}
		catch (RestClientException e) {
			throw youtubeFailed(e);
		}
	}

	private static boolean isQuotaExceeded(HttpClientErrorException e) {
		ErrorResponse body;
		try {
			body = e.getResponseBodyAs(ErrorResponse.class);
		}
		catch (RuntimeException parseFailed) {
			return false;
		}
		return body != null && body.error() != null && body.error().errors() != null
				&& body.error().errors().stream().anyMatch(error -> "quotaExceeded".equals(error.reason()));
	}

	private static ResponseStatusException youtubeFailed(Exception cause) {
		return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "YouTube에 연결하지 못했어요. 잠시 후 다시 시도해 주세요",
				cause);
	}

	private static YoutubeVideo toVideo(String videoId, Snippet snippet, boolean unescape) {
		String title = unescape ? HtmlUtils.htmlUnescape(snippet.title()) : snippet.title();
		String channelTitle = unescape ? HtmlUtils.htmlUnescape(snippet.channelTitle()) : snippet.channelTitle();
		return new YoutubeVideo(videoId, title, channelTitle, thumbnailUrl(snippet.thumbnails()));
	}

	private static String thumbnailUrl(Map<String, Thumbnail> thumbnails) {
		if (thumbnails == null) {
			return null;
		}
		for (String size : List.of("medium", "default", "high")) {
			Thumbnail thumbnail = thumbnails.get(size);
			if (thumbnail != null) {
				return thumbnail.url();
			}
		}
		return null;
	}

	record SearchResponse(List<SearchItem> items) {
		SearchResponse {
			items = items == null ? List.of() : items;
		}
	}

	record SearchItem(SearchId id, Snippet snippet) {
	}

	record SearchId(String videoId) {
	}

	record VideosResponse(List<VideoItem> items) {
		VideosResponse {
			items = items == null ? List.of() : items;
		}
	}

	record VideoItem(String id, Snippet snippet) {
	}

	record Snippet(String title, String channelTitle, Map<String, Thumbnail> thumbnails) {
	}

	record Thumbnail(String url) {
	}

	record ErrorResponse(ErrorBody error) {
	}

	record ErrorBody(List<ErrorDetail> errors) {
	}

	record ErrorDetail(String reason) {
	}

}
