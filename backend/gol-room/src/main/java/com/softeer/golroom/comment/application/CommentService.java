package com.softeer.golroom.comment.application;

import com.softeer.golroom.board.application.BoardService;
import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.board.domain.BoardMemberRepository;
import com.softeer.golroom.comment.application.dto.CommentInfo;
import com.softeer.golroom.comment.domain.Comment;
import com.softeer.golroom.comment.domain.CommentRepository;
import com.softeer.golroom.comment.exception.CommentErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.candidate.application.CandidateQueryService;
import com.softeer.golroom.user.application.UserService;
import com.softeer.golroom.user.domain.User;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentService {

    private final CommentRepository commentRepository;
    private final BoardService boardService;
    // 작성자를 참여에 붙여야 방마다 다른 닉네임이 남는다
    private final BoardMemberRepository boardMemberRepository;
    private final UserService userService;
    private final CandidateQueryService candidateQueryService;

    @Transactional
    public CommentInfo create(String code, Long userId, Long candidateId, String content) {
        BoardMember writer = writerOf(code, userId);

        // 지워진 후보는 화면에 흐리게 남아 입력창이 없지만, 서버도 같은 규칙을 정해 둔다
        if (!candidateQueryService.isLive(code, candidateId)) {
            throw new BusinessException(candidateQueryService.exists(code, candidateId)
                    ? CommentErrorCode.CANDIDATE_DELETED
                    : CommentErrorCode.CANDIDATE_NOT_FOUND);
        }

        return CommentInfo.from(
                commentRepository.save(Comment.of(writer, candidateId, content)));
    }

    // 지워진 후보에 달린 코멘트도 그대로 읽힌다. 그래서 조회는 후보가 있는지만 본다
    public List<CommentInfo> findByCandidate(String code, Long userId, Long candidateId) {
        boardService.findAsMember(code, userId);

        if (!candidateQueryService.exists(code, candidateId)) {
            throw new BusinessException(CommentErrorCode.CANDIDATE_NOT_FOUND);
        }

        return commentRepository.findAllByCandidateIdOrderByIdAsc(candidateId).stream()
                .map(CommentInfo::from)
                .toList();
    }

    @Transactional
    public CommentInfo update(Long commentId, Long userId, String content) {
        Comment comment = writableComment(commentId, userId);
        comment.updateContent(content);

        return CommentInfo.from(comment);
    }

    @Transactional
    public void delete(Long commentId, Long userId) {
        commentRepository.delete(writableComment(commentId, userId));
    }

    // 참여자 판정은 BoardService 한 곳에서 한다(#38). 판정이 끝난 뒤라 여기서 참여를 못 찾으면
    // 사용자 요청이 잘못된 게 아니라 불변조건이 깨진 것이므로 unchecked exception 으로 알린다
    private BoardMember writerOf(String code, Long userId) {
        boardService.findAsMember(code, userId);

        return boardMemberRepository.findByBoard_CodeAndUser_Id(code, userId)
                .orElseThrow(() -> new IllegalStateException(
                        "BoardMember not found for board=" + code + ", user=" + userId));
    }

    private Comment writableComment(Long commentId, Long userId) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new BusinessException(CommentErrorCode.COMMENT_NOT_FOUND));

        if (!comment.isWrittenBy(userService.getById(userId))) {
            throw new BusinessException(CommentErrorCode.COMMENT_FORBIDDEN);
        }
        return comment;
    }
}
