package com.bandmanager.song;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface SongRepository extends JpaRepository<Song, Long> {

	List<Song> findByBandIdOrderById(Long bandId);

	List<Song> findByBandIdAndStatusOrderById(Long bandId, SongStatus status);

}
