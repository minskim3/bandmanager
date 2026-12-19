package com.bandmanager.comment;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface CommentRepository extends JpaRepository<Comment, Long> {

	/** NFR-1: 이 밴드의 녹음 파일인지. 영상 링크에는 재생 위치가 없어 댓글을 달지 않는다 */
	@Query(value = """
			select exists (select 1 from recording r join song s on s.id = r.song_id
			where r.id = :recordingId and s.band_id = :bandId and r.type = 'AUDIO')
			""", nativeQuery = true)
	boolean audioInBand(Long recordingId, Long bandId);

	/** FR-18: 재생 위치순, 같은 위치면 먼저 쓴 순 */
	@Query("""
			select c.id as id, c.seconds as seconds, c.content as content, c.memberId as memberId,
			m.nickname as nickname, c.createdAt as createdAt
			from Comment c join Member m on m.id = c.memberId
			where c.recordingId = :recordingId order by c.seconds, c.id
			""")
	List<CommentView> findViews(Long recordingId);

	/** NFR-1: 다른 밴드의 댓글은 찾지 않는다 */
	@Query(value = """
			select c.* from comment c join recording r on r.id = c.recording_id join song s on s.id = r.song_id
			where c.id = :id and s.band_id = :bandId
			""", nativeQuery = true)
	Optional<Comment> findInBand(Long id, Long bandId);

	/** FR-14: 녹음마다 가장 최근에 쓴 댓글 하나 */
	@Query(value = """
			select distinct on (c.recording_id) c.recording_id as recordingId, c.seconds as seconds,
			c.content as content, m.nickname as nickname
			from comment c join member m on m.id = c.member_id
			where c.recording_id in (:recordingIds) order by c.recording_id, c.id desc
			""", nativeQuery = true)
	List<LastComment> findLastComments(Collection<Long> recordingIds);

	interface CommentView {

		Long getId();

		Integer getSeconds();

		String getContent();

		Long getMemberId();

		String getNickname();

		Instant getCreatedAt();

	}

	interface LastComment {

		Long getRecordingId();

		Integer getSeconds();

		String getContent();

		String getNickname();

	}

}
