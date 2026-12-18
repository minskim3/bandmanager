package com.bandmanager.recording;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface RecordingRepository extends JpaRepository<Recording, Long> {

	List<Recording> findBySongId(Long songId);

	/** NFR-1: 다른 밴드의 기록은 찾지 않는다 */
	@Query("select r from Recording r join Song s on s.id = r.songId where r.id = :id and s.bandId = :bandId")
	Optional<Recording> findInBand(Long id, Long bandId);

	/** FR-14: 이 밴드에 최근 올린 녹음 파일 (영상 링크 제외) */
	@Query("""
			select r.id as id, r.songId as songId, s.title as songTitle, r.rehearsalDate as rehearsalDate,
			r.memberId as memberId
			from Recording r join Song s on s.id = r.songId
			where s.bandId = :bandId and r.type = com.bandmanager.recording.RecordingType.AUDIO
			order by r.createdAt desc, r.id desc
			""")
	List<Recent> findRecent(Long bandId, Limit limit);

	@Query("select m.id as id, m.nickname as nickname from Member m where m.id in :ids")
	List<Nickname> findNicknames(Collection<Long> ids);

	interface Recent {

		Long getId();

		Long getSongId();

		String getSongTitle();

		LocalDate getRehearsalDate();

		Long getMemberId();

	}

	interface Nickname {

		Long getId();

		String getNickname();

	}

}
