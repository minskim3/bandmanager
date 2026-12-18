package com.bandmanager.recording;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface RecordingRepository extends JpaRepository<Recording, Long> {

	List<Recording> findBySongId(Long songId);

	/** NFR-1: 다른 밴드의 기록은 찾지 않는다 */
	@Query("select r from Recording r join Song s on s.id = r.songId where r.id = :id and s.bandId = :bandId")
	Optional<Recording> findInBand(Long id, Long bandId);

	@Query("select m.id as id, m.nickname as nickname from Member m where m.id in :ids")
	List<Nickname> findNicknames(Collection<Long> ids);

	interface Nickname {

		Long getId();

		String getNickname();

	}

}
