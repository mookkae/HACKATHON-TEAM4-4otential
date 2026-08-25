package com.softeer.golroom.comment.presentation;

import com.softeer.golroom.comment.application.CommentService;
import com.softeer.golroom.comment.application.dto.CommentInfo;
import com.softeer.golroom.comment.presentation.request.CommentContentRequest;
import com.softeer.golroom.comment.presentation.response.CommentResponse;
import com.softeer.golroom.user.application.dto.UserIdentity;
import com.softeer.golroom.user.presentation.support.CurrentUser;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class CommentController {

    private final CommentService commentService;

    // 후보만으로 방을 찾는 조회가 아직 없어 경로로 방을 받는다
    @PostMapping("/boards/{code}/candidates/{candidateId}/comments")
    public ResponseEntity<CommentResponse> create(@PathVariable String code,
                                                  @PathVariable Long candidateId,
                                                  @CurrentUser UserIdentity identity,
                                                  @Valid @RequestBody CommentContentRequest request) {
        CommentInfo info = commentService.create(
                code, identity.token(), candidateId, request.content());

        return ResponseEntity.created(URI.create("/api/comments/" + info.id()))
                .body(CommentResponse.of(info, identity.id()));
    }

    @GetMapping("/boards/{code}/candidates/{candidateId}/comments")
    public ResponseEntity<List<CommentResponse>> findByCandidate(
            @PathVariable String code,
            @PathVariable Long candidateId,
            @CurrentUser UserIdentity identity) {
        return ResponseEntity.ok(
                commentService.findByCandidate(code, identity.token(), candidateId).stream()
                        .map(info -> CommentResponse.of(info, identity.id()))
                        .toList());
    }

    // 코멘트는 만들어진 뒤로는 그 자체로 식별되므로 방을 다시 받지 않는다
    @PatchMapping("/comments/{commentId}")
    public ResponseEntity<CommentResponse> update(
            @PathVariable Long commentId,
            @CurrentUser UserIdentity identity,
            @Valid @RequestBody CommentContentRequest request) {
        return ResponseEntity.ok(CommentResponse.of(
                commentService.update(commentId, identity.token(), request.content()),
                identity.id()));
    }

    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<Void> delete(@PathVariable Long commentId,
                                       @CurrentUser UserIdentity identity) {
        commentService.delete(commentId, identity.token());

        return ResponseEntity.noContent().build();
    }
}
