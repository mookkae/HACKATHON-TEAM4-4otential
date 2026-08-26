package com.softeer.golroom.vote.application.dto;

import com.softeer.golroom.candidate.application.dto.CandidateInfo;
import java.util.List;

// 투표 화면의 카드는 목록 화면의 카드와 같다. 스키마가 둘이면 후보에 항목이 늘 때마다 양쪽을 고쳐야 한다
public record CandidateTally(
        CandidateInfo card,
        int voteCount,
        int percentage,
        List<String> voterNicknames) {}
