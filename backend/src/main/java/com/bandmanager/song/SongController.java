package com.bandmanager.song;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/bands/{code}")
class SongController {

	private static final String TOKEN_HEADER = "X-Member-Token";

	private final SongService songService;

	SongController(SongService songService) {
		this.songService = songService;
	}

	@GetMapping("/youtube-search")
	List<YoutubeVideo> search(@PathVariable String code, @RequestHeader(name = TOKEN_HEADER, required = false) String token,
			@RequestParam(required = false) String q) {
		return songService.search(code, token, q);
	}

	@PostMapping("/songs")
	@ResponseStatus(HttpStatus.CREATED)
	SongResponse add(@PathVariable String code, @RequestHeader(name = TOKEN_HEADER, required = false) String token,
			@Valid @RequestBody AddSongRequest request) {
		Song song = songService.add(code, token, request.videoId(), request.title(), request.artist());
		return SongResponse.of(song, null, 0, false);
	}

	@GetMapping("/songs")
	List<SongResponse> list(@PathVariable String code, @RequestHeader(name = TOKEN_HEADER, required = false) String token,
			@RequestParam(required = false) SongStatus status) {
		SongService.Listed listed = songService.list(code, token, status);
		return listed.songs()
			.stream()
			.map(song -> SongResponse.of(song, listed.videos().get(song.getYoutubeVideoId()),
					listed.voteCounts().getOrDefault(song.getId(), 0L), listed.myVotes().contains(song.getId())))
			.toList();
	}

	// FR-8
	@PutMapping("/songs/{songId}/vote")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void vote(@PathVariable String code, @RequestHeader(name = TOKEN_HEADER, required = false) String token,
			@PathVariable Long songId) {
		songService.vote(code, token, songId);
	}

	@DeleteMapping("/songs/{songId}/vote")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void unvote(@PathVariable String code, @RequestHeader(name = TOKEN_HEADER, required = false) String token,
			@PathVariable Long songId) {
		songService.unvote(code, token, songId);
	}

	// FR-9: 합주곡으로 확정. SELECTED로만 바꿀 수 있다
	@PatchMapping("/songs/{songId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void update(@PathVariable String code, @RequestHeader(name = TOKEN_HEADER, required = false) String token,
			@PathVariable Long songId, @Valid @RequestBody UpdateSongRequest request) {
		if (request.status() != SongStatus.SELECTED) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "합주곡으로 확정만 할 수 있어요");
		}
		songService.select(code, token, songId);
	}

	record UpdateSongRequest(@NotNull SongStatus status) {
	}

	record AddSongRequest(@NotNull @Pattern(regexp = "[A-Za-z0-9_-]{11}") String videoId,
			@NotBlank @Size(max = 100) String title, @NotBlank @Size(max = 50) String artist) {
	}

	/** videoTitle·thumbnailUrl은 YouTube에서 방금 받아온 값이다. 못 받아왔으면 null. */
	record SongResponse(Long id, String videoId, String title, String artist, SongStatus status, String videoTitle,
			String thumbnailUrl, long voteCount, boolean myVote) {

		static SongResponse of(Song song, YoutubeVideo video, long voteCount, boolean myVote) {
			return new SongResponse(song.getId(), song.getYoutubeVideoId(), song.getTitle(), song.getArtist(),
					song.getStatus(), video == null ? null : video.title(), video == null ? null : video.thumbnailUrl(),
					voteCount, myVote);
		}

	}

}
