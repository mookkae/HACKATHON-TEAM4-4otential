package com.softeer.golroom.candidate.presentation;

import com.softeer.golroom.candidate.application.CandidateSort;
import com.softeer.golroom.candidate.application.RoomCandidateService;
import com.softeer.golroom.candidate.application.dto.CandidateListQuery;
import com.softeer.golroom.candidate.presentation.sse.CandidateRealtimeSender;
import com.softeer.golroom.board.application.BoardService;
import com.softeer.golroom.candidate.presentation.request.CandidatePreviewRequest;
import com.softeer.golroom.candidate.presentation.request.CandidateRegisterRequest;
import com.softeer.golroom.candidate.presentation.response.CandidatePageResponse;
import com.softeer.golroom.candidate.presentation.response.CandidateResponse;
import com.softeer.golroom.candidate.presentation.response.PreviewResponse;
import com.softeer.golroom.candidate.presentation.response.RefreshResponse;
import com.softeer.golroom.user.application.dto.UserIdentity;
import com.softeer.golroom.user.presentation.support.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/boards/{code}/candidates")
public class RoomCandidateController {

    // 한 번에 지나치게 많이 긁어가지 못하게 막는다
    private static final int MAX_PAGE_SIZE = 50;

    // 화면의 필터 칩이 "체크인 3시 이전" 처럼 시 단위라 초까지 받을 이유가 없다
    private static final String TIME_PATTERN = "HH:mm";

    private final RoomCandidateService candidateService;
    private final BoardService boardService;
    private final CandidateRealtimeSender candidateRealtimeSender;

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribe(@PathVariable String code, @CurrentUser UserIdentity identity) {
        return candidateRealtimeSender.subscribe(boardService.findAsMember(code, identity.id()).id());
    }

    @PostMapping("/preview")
    public ResponseEntity<PreviewResponse> preview(@PathVariable String code,
                                                   @CurrentUser UserIdentity identity,
                                                   @Valid @RequestBody CandidatePreviewRequest request) {
        return ResponseEntity.ok(
                PreviewResponse.from(candidateService.preview(code, identity.id(), request.url())));
    }

    @PostMapping
    public ResponseEntity<List<CandidateResponse>> register(
            @PathVariable String code,
            @CurrentUser UserIdentity identity,
            @Valid @RequestBody CandidateRegisterRequest request) {

        List<CandidateResponse> created =
                candidateService.registerFromLink(code, identity.id(), request.toCommand())
                        .stream().map(CandidateResponse::from).toList();

        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    // 후보에는 등록자 닉네임과 가격이 함께 담긴다. 초대 코드만 아는 사람이 볼 것이 아니다.
    //
    // 정렬과 필터를 안 보내면 최신 등록순으로 조건 없이 내려준다.
    // me 는 사용자 식별에 이미 쓰이는 이름이라 여기서 다시 쓰지 않는다
    @GetMapping
    public ResponseEntity<CandidatePageResponse> list(
            @PathVariable String code,
            @CurrentUser UserIdentity identity,
            @RequestParam(defaultValue = "LATEST") CandidateSort sort,
            @RequestParam(required = false) Boolean freeCancellation,
            @RequestParam(required = false)
            @DateTimeFormat(pattern = TIME_PATTERN) LocalTime checkInBefore,
            @RequestParam(required = false)
            @DateTimeFormat(pattern = TIME_PATTERN) LocalTime checkOutAfter,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_PAGE_SIZE) int size) {

        CandidateListQuery query = new CandidateListQuery(
                sort, freeCancellation, checkInBefore, checkOutAfter, page, size);

        return ResponseEntity.ok(
                CandidatePageResponse.from(candidateService.list(code, identity.id(), query)));
    }

    @PostMapping("/refresh")
    public ResponseEntity<RefreshResponse> refresh(@PathVariable String code,
                                                   @CurrentUser UserIdentity identity) {
        return ResponseEntity.ok(
                RefreshResponse.from(candidateService.refreshStale(code, identity.id())));
    }

    @DeleteMapping("/{candidateId}")
    public ResponseEntity<Void> remove(@PathVariable String code,
                                       @CurrentUser UserIdentity identity,
                                       @PathVariable Long candidateId) {
        candidateService.remove(code, identity.id(), candidateId);

        return ResponseEntity.noContent().build();
    }
}
