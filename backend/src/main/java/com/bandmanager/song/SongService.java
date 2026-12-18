package com.bandmanager.song;

import com.bandmanager.member.Member;
import com.bandmanager.member.MemberService;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SongService {

	private static final Logger log = LoggerFactory.getLogger(SongService.class);

	private final SongRepository songRepository;

	private final VoteRepository voteRepository;

	private final MemberService memberService;

	private final YoutubeClient youtubeClient;

	SongService(SongRepository songRepository, VoteRepository voteRepository, MemberService memberService,
			YoutubeClient youtubeClient) {
		this.songRepository = songRepository;
		this.voteRepository = voteRepository;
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

	/** FR-8: 후보곡에 1표. 이미 투표했으면 그대로. */
	@Transactional
	void vote(String bandCode, String token, Long songId) {
		Member member = memberService.authenticate(bandCode, token);
		Song song = lockedBandSong(member, songId);
		if (song.getStatus() != SongStatus.CANDIDATE) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 합주곡으로 확정된 곡이에요");
		}
		voteRepository.insertIgnoringDuplicate(song.getId(), member.getId());
	}

	/** FR-8: 투표 취소. 투표하지 않았으면 그대로. */
	@Transactional
	void unvote(String bandCode, String token, Long songId) {
		Member member = memberService.authenticate(bandCode, token);
		voteRepository.deleteBySongIdAndMemberId(bandSong(member, songId).getId(), member.getId());
	}

	/** FR-9: 밴드 멤버 누구나 확정할 수 있다. */
	@Transactional
	void select(String bandCode, String token, Long songId) {
		Member member = memberService.authenticate(bandCode, token);
		lockedBandSong(member, songId).select();
	}

	// NFR-1: 다른 밴드의 곡은 없는 곡과 똑같이 404
	/** FR-13: 이 밴드의 곡. 없거나 다른 밴드의 곡이면 404 (NFR-1) */
	@Transactional(readOnly = true)
	public Song findBandSong(Member member, Long songId) {
		return bandSong(member, songId);
	}

	/** FR-11, 12: 합주 기록은 합주곡에만 올린다. 후보곡이면 409 */
	@Transactional(readOnly = true)
	public Song findSelectedSong(Member member, Long songId) {
		Song song = bandSong(member, songId);
		if (song.getStatus() != SongStatus.SELECTED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "합주곡으로 확정된 곡에만 올릴 수 있어요");
		}
		return song;
	}

	private Song bandSong(Member member, Long songId) {
		return songRepository.findByIdAndBandId(songId, member.getBandId()).orElseThrow(SongService::songNotFound);
	}

	private Song lockedBandSong(Member member, Long songId) {
		return songRepository.findForUpdate(songId, member.getBandId()).orElseThrow(SongService::songNotFound);
	}

	private static ResponseStatusException songNotFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "곡을 찾을 수 없어요");
	}

	/** 이 밴드의 곡과 YouTube의 현재 영상 정보 (FR-5.7). YouTube를 기다리는 동안 DB 연결을 잡지 않도록 트랜잭션을 두지 않는다. */
	Listed list(String bandCode, String token, SongStatus status) {
		Member member = memberService.authenticate(bandCode, token);
		List<Song> songs = status == null ? songRepository.findByBandIdOrderById(member.getBandId())
				: songRepository.findByBandIdAndStatusOrderById(member.getBandId(), status);
		List<Long> ids = songs.stream().map(Song::getId).toList();
		Map<Long, Long> voteCounts = ids.isEmpty() ? Map.of()
				: voteRepository.countBySongIds(ids)
					.stream()
					.collect(Collectors.toMap(VoteRepository.VoteCount::getSongId, VoteRepository.VoteCount::getCount));
		Set<Long> myVotes = ids.isEmpty() ? Set.of() : new HashSet<>(voteRepository.findVotedSongIds(member.getId(), ids));
		// FR-10: 득표순, 같으면 먼저 추가된 곡이 위 (songs는 id순으로 와서 정렬이 안정적이다)
		List<Song> sorted = songs.stream()
			.sorted(Comparator.comparing((Song song) -> voteCounts.getOrDefault(song.getId(), 0L)).reversed())
			.toList();
		return new Listed(sorted, videosOf(sorted), voteCounts, myVotes);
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

	record Listed(List<Song> songs, Map<String, YoutubeVideo> videos, Map<Long, Long> voteCounts, Set<Long> myVotes) {
	}

}
