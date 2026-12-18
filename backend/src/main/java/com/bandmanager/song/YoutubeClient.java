package com.bandmanager.song;

import java.util.Collection;
import java.util.List;
import java.util.Map;

interface YoutubeClient {

	/** 퍼갈 수 있는 영상만 최대 10개 (FR-5.1, FR-5.3). 한도 초과면 429, 키가 없으면 503. */
	List<YoutubeVideo> search(String query);

	/** 영상 ID별 현재 제목·썸네일. 없어진 영상은 빠진다. */
	Map<String, YoutubeVideo> videos(Collection<String> videoIds);

}
