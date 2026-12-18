package com.bandmanager.song;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface SongRepository extends JpaRepository<Song, Long> {

	Optional<Song> findByIdAndBandId(Long id, Long bandId);

	/** 투표와 확정이 동시에 일어나도 확정된 곡에 표가 들어가지 않게, 곡 행을 잠그고 읽는다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from Song s where s.id = :id and s.bandId = :bandId")
	Optional<Song> findForUpdate(Long id, Long bandId);

	List<Song> findByBandIdOrderById(Long bandId);

	List<Song> findByBandIdAndStatusOrderById(Long bandId, SongStatus status);

}
