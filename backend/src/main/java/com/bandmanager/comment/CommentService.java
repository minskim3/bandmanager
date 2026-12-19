package com.bandmanager.comment;

import com.bandmanager.member.Member;
import com.bandmanager.member.MemberService;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** FR-17~19. 본인 확인은 멤버 토큰으로 한다 (NFR-2). 로그인은 필요 없다 (FR-21) */
@Service
public class CommentService {

	private final CommentRepository commentRepository;

	private final MemberService memberService;

	CommentService(CommentRepository commentRepository, MemberService memberService) {
		this.commentRepository = commentRepository;
		this.memberService = memberService;
	}

	@Transactional(readOnly = true)
	Comments list(String bandCode, String token, Long recordingId) {
		Member me = memberService.authenticate(bandCode, token);
		requireAudio(me, recordingId);
		return new Comments(commentRepository.findViews(recordingId), me.getId());
	}

	@Transactional
	Comment write(String bandCode, String token, Long recordingId, String content, int seconds) {
		Member me = memberService.authenticate(bandCode, token);
		requireAudio(me, recordingId);
		return commentRepository.save(new Comment(recordingId, me.getId(), content.strip(), seconds));
	}

	@Transactional
	void delete(String bandCode, String token, Long commentId) {
		Member me = memberService.authenticate(bandCode, token);
		Comment comment = commentRepository.findInBand(commentId, me.getBandId())
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "댓글을 찾을 수 없어요"));
		if (!comment.getMemberId().equals(me.getId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "내가 쓴 댓글만 지울 수 있어요");
		}
		commentRepository.delete(comment);
	}

	/** FR-14: 녹음 ID → 마지막 댓글. 밴드 범위 확인은 녹음 ID를 넘기는 쪽에서 한다 */
	@Transactional(readOnly = true)
	public Map<Long, LastComment> lastComments(Collection<Long> recordingIds) {
		if (recordingIds.isEmpty()) {
			return Map.of();
		}
		return commentRepository.findLastComments(recordingIds)
			.stream()
			.collect(Collectors.toMap(CommentRepository.LastComment::getRecordingId,
					c -> new LastComment(c.getNickname(), c.getContent(), c.getSeconds())));
	}

	private void requireAudio(Member me, Long recordingId) {
		if (!commentRepository.audioInBand(recordingId, me.getBandId())) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "녹음을 찾을 수 없어요");
		}
	}

	record Comments(List<CommentRepository.CommentView> views, Long myMemberId) {
	}

	public record LastComment(String nickname, String content, int seconds) {
	}

}
