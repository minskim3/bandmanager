package com.bandmanager.recording;

import com.bandmanager.comment.CommentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/bands/{code}")
class RecordingController {

	private static final String TOKEN_HEADER = "X-Member-Token";

	private final RecordingService recordingService;

	RecordingController(RecordingService recordingService) {
		this.recordingService = recordingService;
	}

	// FR-11
	@PostMapping(path = "/songs/{songId}/recordings", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	Created upload(@PathVariable String code, @RequestHeader(name = TOKEN_HEADER, required = false) String token,
			@PathVariable Long songId, @RequestPart MultipartFile file, @Valid @ModelAttribute RecordingForm form,
			HttpServletRequest request) {
		Recording recording = recordingService.upload(code, token, request, songId, file, form.rehearsalDate(),
				form.place());
		return new Created(recording.getId());
	}

	// FR-12
	@PostMapping("/songs/{songId}/video-links")
	@ResponseStatus(HttpStatus.CREATED)
	Created addVideoLink(@PathVariable String code, @RequestHeader(name = TOKEN_HEADER, required = false) String token,
			@PathVariable Long songId, @Valid @RequestBody VideoLinkRequest body, HttpServletRequest request) {
		Recording recording = recordingService.addVideoLink(code, token, request, songId, body.url(),
				body.rehearsalDate(), body.place());
		return new Created(recording.getId());
	}

	// FR-13
	@GetMapping("/songs/{songId}/recordings")
	List<DateGroupResponse> timeline(@PathVariable String code,
			@RequestHeader(name = TOKEN_HEADER, required = false) String token, @PathVariable Long songId) {
		RecordingService.Timeline timeline = recordingService.timeline(code, token, songId);
		return timeline.groups()
			.stream()
			.map(group -> new DateGroupResponse(group.rehearsalDate(),
					group.entries().stream().map(entry -> RecordingResponse.of(entry, timeline)).toList()))
			.toList();
	}

	// FR-14
	@GetMapping("/recordings/recent")
	List<RecentResponse> recent(@PathVariable String code,
			@RequestHeader(name = TOKEN_HEADER, required = false) String token) {
		RecordingService.Recent recent = recordingService.recent(code, token);
		return recent.recordings()
			.stream()
			.map(r -> new RecentResponse(r.getId(), r.getSongId(), r.getSongTitle(), r.getRehearsalDate(),
					recent.nicknames().get(r.getMemberId()), recent.lastComments().get(r.getId())))
			.toList();
	}

	// FR-15
	@GetMapping("/recordings/{id}/play-url")
	PlayUrl playUrl(@PathVariable String code, @RequestHeader(name = TOKEN_HEADER, required = false) String token,
			@PathVariable Long id) {
		return new PlayUrl(recordingService.playUrl(code, token, id));
	}

	// FR-16
	@DeleteMapping("/recordings/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable String code, @RequestHeader(name = TOKEN_HEADER, required = false) String token,
			@PathVariable Long id, HttpServletRequest request) {
		recordingService.delete(code, token, request, id);
	}

	record RecordingForm(@NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate rehearsalDate,
			@Size(max = 50) String place) {
	}

	/** FR-12: http(s) 링크만. javascript: 같은 링크가 화면에 나가지 않게 한다 */
	record VideoLinkRequest(@NotBlank @Size(max = 500) @Pattern(regexp = "\\s*https?://\\S+\\s*") String url,
			@NotNull LocalDate rehearsalDate, @Size(max = 50) String place) {
	}

	record Created(Long id) {
	}

	record PlayUrl(String url) {
	}

	/** uploader: 탈퇴 등으로 멤버를 못 찾으면 null. lastComment: 댓글이 없으면 null */
	record RecentResponse(Long id, Long songId, String songTitle, LocalDate rehearsalDate, String uploader,
			CommentService.LastComment lastComment) {
	}

	record DateGroupResponse(LocalDate rehearsalDate, List<RecordingResponse> recordings) {
	}

	/** take: 같은 날 녹음이 2개 이상일 때만 (FR-13.2). deletable: 올린 계정과 연결된 멤버일 때 (FR-16) */
	record RecordingResponse(Long id, RecordingType type, Integer take, String place, String uploader, String videoUrl,
			boolean deletable, Instant createdAt) {

		static RecordingResponse of(RecordingTimeline.Entry entry, RecordingService.Timeline timeline) {
			Recording r = entry.recording();
			return new RecordingResponse(r.getId(), r.getType(), entry.take(), r.getPlace(),
					timeline.nicknames().get(r.getMemberId()), r.getVideoUrl(),
					r.uploadedBy(timeline.me().getAccountId()), r.getCreatedAt());
		}

	}

}
