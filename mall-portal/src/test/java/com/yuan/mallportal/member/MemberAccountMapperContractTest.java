package com.yuan.mallportal.member;

import com.yuan.mallportal.member.model.MemberCredentials;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MemberAccountMapperContractTest {
    @Test
    void insertBindsOnlyUsernameAndHashWithoutOverwritingExistingAccount() throws Exception {
        var statement = configuration().getMappedStatement(
                "com.yuan.mallportal.member.mapper.MemberAccountMapper.insertAccount");
        var query = statement.getBoundSql(Map.of("username", "sample", "passwordHash", "not-real"));
        String sql = query.getSql().toUpperCase();
        assertEquals(2, query.getParameterMappings().size());
        assertTrue(sql.contains("INSERT INTO UMS_MEMBER_ACCOUNT"));
        assertFalse(sql.contains("ON DUPLICATE"));
        assertFalse(sql.contains("REPLACE"));
        assertFalse(sql.contains("NOT-REAL"));
    }
    @Test
    void passwordUpdateBindsHashAndChecksEnabledVersion() throws Exception {
        var statement = configuration().getMappedStatement(
                "com.yuan.mallportal.member.mapper.MemberAccountMapper.changePasswordAndAdvanceVersion");
        var query = statement.getBoundSql(Map.of("id", 8L, "passwordHash", "sample-not-real", "expectedVersion", 2L));
        String sql = query.getSql().replaceAll("\\s+", " ");
        assertTrue(sql.contains("password_hash = ?"));
        assertTrue(sql.contains("auth_version = auth_version + 1"));
        assertTrue(sql.contains("status = 1 AND auth_version = ?"));
        assertEquals(3, query.getParameterMappings().size());
        assertFalse(sql.contains("sample-not-real"));
    }
    private Configuration configuration() throws Exception {
        var config = new Configuration();
        try (var input = getClass().getClassLoader().getResourceAsStream("mapper/MemberAccountMapper.xml")) {
            assertNotNull(input);
            new XMLMapperBuilder(input, config, "mapper/MemberAccountMapper.xml", config.getSqlFragments()).parse();
        }
        return config;
    }

    @Test
    void bindsCredentialQueryAndMapsAllConstructorArguments() throws Exception {
        var statement = configuration().getMappedStatement(
                "com.yuan.mallportal.member.mapper.MemberAccountMapper.selectCredentialsByUsername");
        var query = statement.getBoundSql(Map.of("username", "member' OR '1'='1"));
        assertTrue(query.getSql().contains("username = ?"));
        assertFalse(query.getSql().contains("OR '1'"));
        assertEquals(1, query.getParameterMappings().size());
        assertEquals(5, statement.getResultMaps().get(0).getConstructorResultMappings().size());
    }

    @Test
    void accountLookupDoesNotSelectPasswordAndCredentialsDoNotPrintIt() throws Exception {
        var statement = configuration().getMappedStatement(
                "com.yuan.mallportal.member.mapper.MemberAccountMapper.selectAccountById");
        var query = statement.getBoundSql(Map.of("id", 8L));
        assertFalse(query.getSql().contains("password_hash"));
        assertTrue(query.getSql().contains("id = ?"));
        assertEquals(5, statement.getResultMaps().get(0).getConstructorResultMappings().size());
        assertFalse(new MemberCredentials(8, "sample", "not-a-real-hash", 1, 0)
                .toString().contains("not-a-real-hash"));
    }
}
