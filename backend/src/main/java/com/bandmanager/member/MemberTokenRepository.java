package com.bandmanager.member;

import org.springframework.data.jpa.repository.JpaRepository;

interface MemberTokenRepository extends JpaRepository<MemberToken, Long> {

}
