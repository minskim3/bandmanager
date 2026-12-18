package com.bandmanager.member;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface MemberRepository extends JpaRepository<Member, Long> {

	boolean existsByBandIdAndNickname(Long bandId, String nickname);

	Optional<Member> findByTokenHash(String tokenHash);

}
