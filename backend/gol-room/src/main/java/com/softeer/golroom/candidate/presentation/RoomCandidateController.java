package com.softeer.golroom.candidate.presentation;

import com.softeer.golroom.candidate.application.RoomCandidateService;
import com.softeer.golroom.candidate.presentation.request.CandidatePreviewRequest;
import com.softeer.golroom.candidate.presentation.request.CandidateRegisterRequest;
import com.softeer.golroom.candidate.presentation.response.CandidateResponse;
import com.softeer.golroom.candidate.presentation.response.PreviewResponse;
import com.softeer.golroom.user.application.dto.UserIdentity;
import com.softeer.golroom.user.presentation.support.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/boards/{code}/candidates")
public class RoomCandidateController {

    private final RoomCandidateService candidateService;

    @PostMapping("/preview")
    public ResponseEntity<PreviewResponse> preview(@PathVariable String code,
                                                   @CurrentUser UserIdentity identity,
                                                   @Valid @RequestBody CandidatePreviewRequest request) {
        return ResponseEntity.ok(
                PreviewResponse.from(candidateService.preview(code, identity.token(), request.url())));
    }

    @PostMapping
    public ResponseEntity<List<CandidateResponse>> register(
            @PathVariable String code,
            @CurrentUser UserIdentity identity,
            @Valid @RequestBody CandidateRegisterRequest request) {

        List<CandidateResponse> created =
                candidateService.registerFromLink(code, identity.token(), request.toCommand())
                        .stream().map(CandidateResponse::from).toList();

        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    // 후보에는 등록자 닉네임과 가격이 함께 담긴다. 초대 코드만 아는 사람이 볼 것이 아니다
    @GetMapping
    public ResponseEntity<List<CandidateResponse>> list(@PathVariable String code,
                                                        @CurrentUser UserIdentity identity) {
        return ResponseEntity.ok(candidateService.list(code, identity.token()).stream()
                .map(CandidateResponse::from).toList());
    }

    @DeleteMapping("/{candidateId}")
    public ResponseEntity<Void> remove(@PathVariable String code,
                                       @CurrentUser UserIdentity identity,
                                       @PathVariable Long candidateId) {
        candidateService.remove(code, identity.token(), candidateId);

        return ResponseEntity.noContent().build();
    }
}
