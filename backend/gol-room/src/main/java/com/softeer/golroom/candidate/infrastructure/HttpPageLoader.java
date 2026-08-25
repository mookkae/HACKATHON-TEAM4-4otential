package com.softeer.golroom.candidate.infrastructure;

import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class HttpPageLoader {

    // 여기어때 앞단의 Cloudflare 가 클라이언트 지문을 보고 403 을 준다.
    // 지문은 스택마다 달라서, curl 은 HTTP/1.1 로만 통과하지만 JDK 는 반대로 HTTP/2 로만 통과한다.
    // 실측: JDK HTTP/2 는 200, JDK HTTP/1.1 은 헤더를 아무리 채워도 403.
    // 버전을 내려 잡으면 여기어때가 통째로 죽으므로 기본값(HTTP_2)을 유지한다
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_2)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    // UA 가 없으면 HTTP/1.1 이어도 403 이다
    private static final String USER_AGENT = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    public String load(URI url) {
        return load(url, Map.of());
    }

    public String load(URI url, Map<String, String> headers) {
        HttpRequest.Builder request = HttpRequest.newBuilder(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept-Language", "ko-KR,ko;q=0.9")
                .timeout(Duration.ofSeconds(10))
                .GET();
        headers.forEach(request::header);

        try {
            HttpResponse<String> response =
                    CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new BusinessException(CandidateErrorCode.LINK_READ_FAILED);
            }
            return response.body();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new BusinessException(CandidateErrorCode.LINK_READ_FAILED);
        } catch (IOException exception) {
            throw new BusinessException(CandidateErrorCode.LINK_READ_FAILED);
        }
    }
}
