package com.softeer.golroom.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.context.ImportTestcontainers;

// 통합테스트 부모 클래스
// 상속하면 컨텍스트가 개발용 DB 가 아니라 TestContainers 가 띄운 MySQL 컨테이너에 붙는다
@SpringBootTest
@ImportTestcontainers(TestContainers.class)
public abstract class IntegrationTestSupport {
}
