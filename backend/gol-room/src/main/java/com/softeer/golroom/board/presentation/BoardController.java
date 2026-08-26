package com.softeer.golroom.board.presentation;

import com.softeer.golroom.board.application.BoardService;
import com.softeer.golroom.board.application.dto.BoardInfo;
import com.softeer.golroom.board.presentation.request.BoardCreateRequest;
import com.softeer.golroom.board.presentation.request.BoardJoinRequest;
import com.softeer.golroom.board.presentation.request.BoardSettingsUpdateRequest;
import com.softeer.golroom.board.presentation.request.PaymentMethodsUpdateRequest;
import com.softeer.golroom.board.presentation.response.BoardResponse;
import com.softeer.golroom.board.presentation.response.BoardSummaryResponse;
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
@RequestMapping("/api/boards")
public class BoardController {

    private final BoardService boardService;

    @PostMapping
    public ResponseEntity<BoardResponse> create(@CurrentUser UserIdentity identity,
                                                @Valid @RequestBody BoardCreateRequest request) {
        BoardInfo info = boardService.create(identity.id(), request.toCommand());

        return ResponseEntity.created(URI.create("/api/boards/" + info.code()))
                .body(BoardResponse.from(info));
    }

    // 조회 주체는 인증 정보에서 나오므로 경로에 사용자를 넣지 않는다
    @GetMapping
    public ResponseEntity<List<BoardSummaryResponse>> joined(@CurrentUser UserIdentity identity) {
        return ResponseEntity.ok(boardService.joinedBy(identity.id()).stream()
                .map(BoardSummaryResponse::from)
                .toList());
    }

    @GetMapping("/{code}")
    public ResponseEntity<BoardResponse> find(@PathVariable String code) {
        return ResponseEntity.ok(BoardResponse.from(boardService.find(code)));
    }

    @PostMapping("/{code}/members")
    public ResponseEntity<BoardResponse> join(@PathVariable String code,
                                              @CurrentUser UserIdentity identity,
                                              @Valid @RequestBody BoardJoinRequest request) {
        return ResponseEntity.ok(
                BoardResponse.from(boardService.join(code, identity.id(), request.nickname())));
    }

    // 날짜와 인원을 화면이 함께 보여주고 함께 저장하므로 전체 교체다
    @PutMapping("/{code}/settings")
    public ResponseEntity<BoardResponse> changeSettings(
            @PathVariable String code,
            @CurrentUser UserIdentity identity,
            @Valid @RequestBody BoardSettingsUpdateRequest request) {
        return ResponseEntity.ok(BoardResponse.from(
                boardService.changeSettings(code, identity.id(), request.toCommand())));
    }

    // 부분 수정이 아니라 화면이 보여준 체크 상태 전체로 갈아끼우므로 PATCH 가 아니라 PUT 이다
    @PutMapping("/{code}/payment-methods")
    public ResponseEntity<BoardResponse> changePaymentMethods(
            @PathVariable String code,
            @CurrentUser UserIdentity identity,
            @Valid @RequestBody PaymentMethodsUpdateRequest request) {
        return ResponseEntity.ok(BoardResponse.from(
                boardService.changePaymentMethods(code, identity.id(), request.paymentMethods())));
    }
}
