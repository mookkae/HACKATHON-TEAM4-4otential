package com.softeer.golroom.support;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

// @ImportTestcontainers 가 이 인터페이스의 static 필드를 읽어 컨테이너를 띄우고
// @ServiceConnection 이 접속 정보를 데이터소스 자동설정에 그대로 물린다
// 필드가 인터페이스에 한 번만 존재하므로 테스트 컨텍스트가 여러 개여도 컨테이너는 하나다
interface TestContainers {

    // 개발용 compose 와 같은 MySQL 8.4 LTS
    @ServiceConnection
    MySQLContainer MYSQL = new MySQLContainer(DockerImageName.parse("mysql:8.4"))
            .withEnv("TZ", "Asia/Seoul")
            .withUrlParam("characterEncoding", "UTF-8");
}
