package com.bandmanager.member;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface MemberRepository extends JpaRepository<Member, Long> {

	boolean existsByBandIdAndNickname(Long bandId, String nickname);

	@Query("select m from Member m join MemberToken t on t.memberId = m.id where t.tokenHash = :tokenHash")
	Optional<Member> findByTokenHash(String tokenHash);

	Optional<Member> findByBandIdAndAccountId(Long bandId, Long accountId);

}
