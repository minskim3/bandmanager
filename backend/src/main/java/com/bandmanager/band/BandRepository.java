package com.bandmanager.band;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface BandRepository extends JpaRepository<Band, Long> {

	Optional<Band> findByCode(String code);

}
