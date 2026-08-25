package com.softeer.golroom.comment.domain;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    @Query("""
            select c from Comment c
            join fetch c.writer w
            join fetch w.user
            where c.candidateId = :candidateId
            order by c.id asc
            """)
    List<Comment> findAllByCandidateIdOrderByIdAsc(@Param("candidateId") Long candidateId);

    // 후보 카드마다 한 번씩 세면 목록 화면에서 N+1 이 된다
    @Query("""
            select new com.softeer.golroom.comment.domain.CandidateCommentCount(c.candidateId, count(c))
            from Comment c
            where c.candidateId in :candidateIds
            group by c.candidateId
            """)
    List<CandidateCommentCount> countGroupedByCandidateId(
            @Param("candidateIds") Collection<Long> candidateIds);
}
