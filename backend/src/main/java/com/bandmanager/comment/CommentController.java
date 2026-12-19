package com.bandmanager.comment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bands/{code}")
class CommentController {

	private static final String TOKEN_HEADER = "X-Member-Token";

	private final CommentService commentService;

	CommentController(CommentService commentService) {
		this.commentService = commentService;
	}

	// FR-18
	@GetMapping("/recordings/{recordingId}/comments")
	List<CommentResponse> list(@PathVariable String code,
			@RequestHeader(name = TOKEN_HEADER, required = false) String token, @PathVariable Long recordingId) {
		CommentService.Comments comments = commentService.list(code, token, recordingId);
		return comments.views()
			.stream()
			.map(c -> new CommentResponse(c.getId(), c.getSeconds(), c.getContent(), c.getNickname(),
					c.getMemberId().equals(comments.myMemberId()), c.getCreatedAt()))
			.toList();
	}

	// FR-17
	@PostMapping("/recordings/{recordingId}/comments")
	@ResponseStatus(HttpStatus.CREATED)
	Created write(@PathVariable String code, @RequestHeader(name = TOKEN_HEADER, required = false) String token,
			@PathVariable Long recordingId, @Valid @RequestBody CommentRequest body) {
		return new Created(commentService.write(code, token, recordingId, body.content(), body.seconds()).getId());
	}

	// FR-19
	@DeleteMapping("/comments/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable String code, @RequestHeader(name = TOKEN_HEADER, required = false) String token,
			@PathVariable Long id) {
		commentService.delete(code, token, id);
	}

	/** seconds: 재생 위치(초). 녹음은 100MB 이하라 하루(86400초)를 넘지 않는다 */
	record CommentRequest(@NotBlank @Size(max = 200) String content, @NotNull @Min(0) @Max(86400) Integer seconds) {
	}

	record Created(Long id) {
	}

	/** mine: 내가 쓴 댓글이라 지울 수 있다 (FR-19) */
	record CommentResponse(Long id, int seconds, String content, String nickname, boolean mine, Instant createdAt) {
	}

}
