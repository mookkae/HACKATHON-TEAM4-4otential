package com.softeer.golroom.support;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.context.ImportTestcontainers;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

// 상속하면 컨텍스트가 개발용 DB 가 아니라 TestContainers 가 띄운 MySQL 컨테이너에 붙는다
@SpringBootTest
@AutoConfigureMockMvc
@ImportTestcontainers(TestContainers.class)
public abstract class IntegrationTestSupport {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    // 테스트 전이 아니라 후에 지운다
    // @Sql 픽스처는 스프링 리스너가 JUnit 콜백보다 먼저 실행하므로, 앞에서 지우면 픽스처가 날아간다
    @AfterEach
    void clearTables() {
        jdbcTemplate.execute("set foreign_key_checks = 0");
        tableNames().forEach(table -> jdbcTemplate.execute("delete from `" + table + "`"));
        jdbcTemplate.execute("set foreign_key_checks = 1");
    }

    // FK 순서를 손으로 적으면 테이블이 늘 때마다 같이 고쳐야 하므로 스키마에서 읽는다
    private List<String> tableNames() {
        return jdbcTemplate.queryForList(
                "select table_name from information_schema.tables where table_schema = database()",
                String.class);
    }
}
