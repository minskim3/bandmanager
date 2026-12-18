package com.bandmanager.song;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface VoteRepository extends JpaRepository<Vote, Long> {

	/** 이미 투표했으면 아무것도 하지 않는다. 동시에 눌러도 유니크 제약 위반이 나지 않는다. */
	@Modifying
	@Query(value = """
			insert into vote (song_id, member_id, created_at) values (:songId, :memberId, now())
			on conflict (song_id, member_id) do nothing
			""", nativeQuery = true)
	void insertIgnoringDuplicate(Long songId, Long memberId);

	@Modifying
	@Query("delete from Vote v where v.songId = :songId and v.memberId = :memberId")
	void deleteBySongIdAndMemberId(Long songId, Long memberId);

	@Query("select v.songId as songId, count(v) as count from Vote v where v.songId in :songIds group by v.songId")
	List<VoteCount> countBySongIds(Collection<Long> songIds);

	@Query("select v.songId from Vote v where v.memberId = :memberId and v.songId in :songIds")
	List<Long> findVotedSongIds(Long memberId, Collection<Long> songIds);

	interface VoteCount {

		Long getSongId();

		Long getCount();

	}

}
