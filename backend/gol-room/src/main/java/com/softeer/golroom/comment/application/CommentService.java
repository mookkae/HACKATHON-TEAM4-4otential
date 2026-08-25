package com.softeer.golroom.comment.application;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.board.domain.BoardMemberRepository;
import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.board.exception.BoardErrorCode;
import com.softeer.golroom.comment.application.dto.CommentInfo;
import com.softeer.golroom.comment.domain.CandidateCommentCount;
import com.softeer.golroom.comment.domain.Comment;
import com.softeer.golroom.comment.domain.CommentRepository;
import com.softeer.golroom.comment.exception.CommentErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.infrastructure.candidate.CandidateService;
import com.softeer.golroom.user.application.UserService;
import com.softeer.golroom.user.domain.User;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentService {

    private final CommentRepository commentRepository;
    private final BoardRepository boardRepository;
    private final BoardMemberRepository boardMemberRepository;
    private final UserService userService;

    // #23 이 후보 도메인을 완성하면 교체될 임시 구현이다. 그때 이 의존만 바꾸면 된다
    private final CandidateService candidateService;

    @Transactional
    public CommentInfo create(String code, String userToken, Long candidateId, String content) {
        BoardMember writer = memberOf(code, userToken, candidateId);

        return CommentInfo.from(
                commentRepository.save(Comment.of(writer, candidateId, content)));
    }

    public List<CommentInfo> findByCandidate(String code, String userToken, Long candidateId) {
        memberOf(code, userToken, candidateId);

        return commentRepository.findAllByCandidateIdOrderByIdAsc(candidateId).stream()
                .map(CommentInfo::from)
                .toList();
    }

    @Transactional
    public CommentInfo update(Long commentId, String userToken, String content) {
        Comment comment = writableComment(commentId, userToken);
        comment.updateContent(content);

        return CommentInfo.from(comment);
    }

    @Transactional
    public void delete(Long commentId, String userToken) {
        commentRepository.delete(writableComment(commentId, userToken));
    }

    // 후보 목록을 조립하는 쪽에서 카드마다 붙일 코멘트 수를 한 번에 가져간다
    public Map<Long, Long> countsByCandidateIds(Collection<Long> candidateIds) {
        if (candidateIds.isEmpty()) {
            return Map.of();
        }
        return commentRepository.countGroupedByCandidateId(candidateIds).stream()
                .collect(Collectors.toMap(
                        CandidateCommentCount::candidateId, CandidateCommentCount::count));
    }

    // 마감된 후보에도 코멘트는 남아야 하므로 후보가 살아 있는지는 보지 않고 소속만 본다
    private BoardMember memberOf(String code, String userToken, Long candidateId) {
        Board board = boardRepository.findByCode(code)
                .orElseThrow(() -> new BusinessException(BoardErrorCode.BOARD_NOT_FOUND));
        User user = userService.getByToken(userToken);

        BoardMember member = boardMemberRepository.findByBoardAndUser(board, user)
                .orElseThrow(() -> new BusinessException(BoardErrorCode.NOT_A_MEMBER));

        candidateService.getCandidate(board.getId(), candidateId)
                .orElseThrow(() -> new BusinessException(CommentErrorCode.CANDIDATE_NOT_FOUND));

        return member;
    }

    private Comment writableComment(Long commentId, String userToken) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new BusinessException(CommentErrorCode.COMMENT_NOT_FOUND));

        if (!comment.isWrittenBy(userService.getByToken(userToken))) {
            throw new BusinessException(CommentErrorCode.COMMENT_FORBIDDEN);
        }
        return comment;
    }
}
