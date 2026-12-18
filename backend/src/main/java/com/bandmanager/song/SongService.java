package com.bandmanager.song;

import com.bandmanager.member.Member;
import com.bandmanager.member.MemberService;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class SongService {

	private static final Logger log = LoggerFactory.getLogger(SongService.class);

	private final SongRepository songRepository;

	private final MemberService memberService;

	private final YoutubeClient youtubeClient;

	SongService(SongRepository songRepository, MemberService memberService, YoutubeClient youtubeClient) {
		this.songRepository = songRepository;
		this.memberService = memberService;
		this.youtubeClient = youtubeClient;
	}

	List<YoutubeVideo> search(String bandCode, String token, String query) {
		memberService.authenticate(bandCode, token);
		// FR-5.6: 검색어가 비어 있으면 YouTube를 부르지 않는다
		if (query == null || query.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색어를 입력해 주세요");
		}
		return youtubeClient.search(query.strip());
	}

	@Transactional
	Song add(String bandCode, String token, String videoId, String title, String artist) {
		Member member = memberService.authenticate(bandCode, token);
		return songRepository.save(new Song(member.getBandId(), videoId, title.strip(), artist.strip(), member.getId()));
	}

	/** 이 밴드의 곡과 YouTube의 현재 영상 정보 (FR-5.7). YouTube를 기다리는 동안 DB 연결을 잡지 않도록 트랜잭션을 두지 않는다. */
	Listed list(String bandCode, String token, SongStatus status) {
		Member member = memberService.authenticate(bandCode, token);
		List<Song> songs = status == null ? songRepository.findByBandIdOrderById(member.getBandId())
				: songRepository.findByBandIdAndStatusOrderById(member.getBandId(), status);
		return new Listed(songs, videosOf(songs));
	}

	// 영상 정보를 못 받아와도(한도 초과 등) 곡 목록은 보여준다
	private Map<String, YoutubeVideo> videosOf(List<Song> songs) {
		if (songs.isEmpty()) {
			return Map.of();
		}
		try {
			return youtubeClient.videos(songs.stream().map(Song::getYoutubeVideoId).toList());
		}
		catch (ResponseStatusException e) {
			log.warn("YouTube 영상 정보를 받아오지 못했어요: {}", e.getReason());
			return Map.of();
		}
	}

	record Listed(List<Song> songs, Map<String, YoutubeVideo> videos) {
	}

}
