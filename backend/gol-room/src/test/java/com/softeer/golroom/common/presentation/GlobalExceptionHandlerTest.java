package com.softeer.golroom.common.presentation;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.common.exception.ErrorCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// 슬라이스는 컨트롤러뿐 아니라 WebMvcConfigurer 와 HandlerMethodArgumentResolver 도 함께 올린다
// 기능 패키지가 그런 빈을 추가할 때마다 이 테스트가 그쪽 의존까지 떠안게 되므로 타입으로 잘라낸다
@WebMvcTest(
        controllers = GlobalExceptionHandlerTest.TestController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = {WebMvcConfigurer.class, HandlerMethodArgumentResolver.class}))
@Import({GlobalExceptionHandler.class, GlobalExceptionHandlerTest.TestController.class})
class GlobalExceptionHandlerTest {

    private static final String PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON_VALUE;

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("BusinessException은 ErrorCode의 상태와 code를 담은 ProblemDetail로 내려간다")
    void businessException() throws Exception {
        mockMvc.perform(get("/test/business"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("BOARD_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value("보드를 찾을 수 없습니다."));
    }

    @Test
    @DisplayName("@Valid 실패는 400 INVALID_REQUEST와 필드별 errors를 담는다")
    void validationFailure() throws Exception {
        mockMvc.perform(post("/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.errors[0].field").value("title"))
                .andExpect(jsonPath("$.errors[0].message").value("제목은 필수입니다."));
    }

    @Test
    @DisplayName("깨진 JSON은 필드 사유 없이 400 INVALID_REQUEST로 내려간다")
    void malformedJson() throws Exception {
        mockMvc.perform(post("/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.errors").isEmpty());
    }

    // 목록 정렬처럼 enum 을 쿼리 파라미터로 받는 곳에서 오타가 나면 이 경로를 탄다
    @Test
    @DisplayName("해석할 수 없는 쿼리 파라미터는 400 INVALID_REQUEST와 파라미터명을 담는다")
    void queryParameterTypeMismatch() throws Exception {
        mockMvc.perform(get("/test/sort").param("sort", "없는값"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.errors[0].field").value("sort"))
                .andExpect(jsonPath("$.errors[0].message").value("값을 해석할 수 없습니다."));
    }

    @Test
    @DisplayName("매핑되지 않은 예외는 내부 메시지를 감추고 500 INTERNAL_ERROR로 내려간다")
    void unexpectedException() throws Exception {
        mockMvc.perform(get("/test/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value("서버 오류가 발생했습니다."));
    }

    // 잠금을 걸지 않은 쓰기 경로에서 유니크 제약이 걸리면 지금은 500 이 나간다.
    // 다시 눌러 회복할 수 있는 실패라 서버 오류로 알리지 않는다
    @Test
    @DisplayName("제약 위반은 500 이 아니라 409 DATA_CONFLICT로 내려간다")
    void dataIntegrityViolation() throws Exception {
        mockMvc.perform(get("/test/conflict"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("DATA_CONFLICT"));
    }

    // 락 대기 초과나 교착으로 트랜잭션이 죽은 경우다. 다시 시도하면 되는 실패다
    @Test
    @DisplayName("잠금 획득 실패는 409 CONCURRENT_REQUEST로 내려간다")
    void lockAcquisitionFailure() throws Exception {
        mockMvc.perform(get("/test/lock-timeout"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_REQUEST"));
    }

    @RestController
    static class TestController {

        @GetMapping("/test/business")
        void business() {
            throw new BusinessException(TestErrorCode.BOARD_NOT_FOUND);
        }

        @PostMapping("/test/validate")
        void validate(@Valid @RequestBody TestRequest request) {
        }

        @GetMapping("/test/sort")
        void sort(@RequestParam TestSort sort) {
        }

        @GetMapping("/test/boom")
        void boom() {
            throw new IllegalStateException("노출되면 안 되는 내부 메시지");
        }

        @GetMapping("/test/conflict")
        void conflict() {
            throw new DataIntegrityViolationException("uk_board_members_board_user 위반");
        }

        @GetMapping("/test/lock-timeout")
        void lockTimeout() {
            throw new CannotAcquireLockException("lock wait timeout exceeded");
        }
    }

    record TestRequest(@NotBlank(message = "제목은 필수입니다.") String title) {
    }

    enum TestSort {
        LATEST
    }

    enum TestErrorCode implements ErrorCode {

        BOARD_NOT_FOUND(HttpStatus.NOT_FOUND, "보드를 찾을 수 없습니다.");

        private final HttpStatus status;
        private final String message;

        TestErrorCode(HttpStatus status, String message) {
            this.status = status;
            this.message = message;
        }

        @Override
        public String code() {
            return name();
        }

        @Override
        public HttpStatus status() {
            return status;
        }

        @Override
        public String message() {
            return message;
        }
    }
}
