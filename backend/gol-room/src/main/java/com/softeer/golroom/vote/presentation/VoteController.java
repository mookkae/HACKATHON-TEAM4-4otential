package com.softeer.golroom.vote.presentation;

import com.softeer.golroom.board.application.BoardService;
import com.softeer.golroom.user.application.dto.UserIdentity;
import com.softeer.golroom.user.presentation.support.CurrentUser;
import com.softeer.golroom.vote.application.VoteService;
import com.softeer.golroom.vote.presentation.request.VoteCastRequest;
import com.softeer.golroom.vote.presentation.response.ShareResultResponse;
import com.softeer.golroom.vote.presentation.response.VoteResponse;
import com.softeer.golroom.vote.presentation.sse.VoteRealtimeSender;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequiredArgsConstructor
public class VoteController {

    private final VoteService voteService;
    private final VoteRealtimeSender voteRealtimeSender;
    private final BoardService boardService;

    @GetMapping(value = "/api/boards/{code}/votes/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter boardStream(@PathVariable String code, @CurrentUser UserIdentity identity) {
        return voteRealtimeSender.subscribeBoard(boardService.findAsMember(code, identity.id()).id());
    }

    @PostMapping("/api/boards/{code}/votes")
    public ResponseEntity<VoteResponse> create(@PathVariable String code,
                                                @CurrentUser UserIdentity identity) {
        VoteResponse response = VoteResponse.from(voteService.create(code, identity.id()));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/api/boards/{code}/votes/latest")
    public ResponseEntity<VoteResponse> findLatest(@PathVariable String code,
                                                    @CurrentUser UserIdentity identity) {
        return ResponseEntity.ok(VoteResponse.from(voteService.getLatestForBoard(code, identity.id())));
    }

    @PostMapping("/api/votes/{voteId}/casts")
    public ResponseEntity<VoteResponse> cast(@PathVariable Long voteId,
                                              @CurrentUser UserIdentity identity,
                                              @Valid @RequestBody VoteCastRequest request) {
        return ResponseEntity.ok(VoteResponse.from(voteService.cast(voteId, request.candidateId(), identity.id())));
    }

    @PostMapping("/api/votes/{voteId}/close")
    public ResponseEntity<VoteResponse> close(@PathVariable Long voteId, @CurrentUser UserIdentity identity) {
        return ResponseEntity.ok(VoteResponse.from(voteService.close(voteId, identity.id())));
    }

    @GetMapping("/api/votes/{voteId}")
    public ResponseEntity<VoteResponse> find(@PathVariable Long voteId, @CurrentUser UserIdentity identity) {
        return ResponseEntity.ok(VoteResponse.from(voteService.getResult(voteId, identity.id())));
    }

    @GetMapping("/api/votes/share/{shareCode}")
    public ResponseEntity<ShareResultResponse> findByShareCode(@PathVariable String shareCode) {
        return ResponseEntity.ok(ShareResultResponse.from(voteService.getResultByShareCode(shareCode)));
    }

    @GetMapping(value = "/api/votes/{voteId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable Long voteId, @CurrentUser UserIdentity identity) {
        voteService.getResult(voteId, identity.id());
        return voteRealtimeSender.subscribe(voteId);
    }
}
