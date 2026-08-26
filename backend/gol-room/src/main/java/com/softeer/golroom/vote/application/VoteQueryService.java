package com.softeer.golroom.vote.application;

import com.softeer.golroom.vote.domain.VoteRepository;
import com.softeer.golroom.vote.domain.VoteStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 투표 상태는 vote 가 소유한다. candidate 에는 boolean 만 넘어가 엔티티도 리포지토리도 경계를 안 넘는다
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VoteQueryService {

    private final VoteRepository voteRepository;

    public boolean hasOpenVote(String boardCode) {
        return voteRepository.existsByBoard_CodeAndStatus(boardCode, VoteStatus.OPEN);
    }
}
