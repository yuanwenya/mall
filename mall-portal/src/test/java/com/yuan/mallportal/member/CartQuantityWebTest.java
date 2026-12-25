package com.yuan.mallportal.member;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallcartwriteapi.web.*;
import com.yuan.mallcartwriteapi.CartWriteApiConfiguration;
import com.yuan.mallportal.member.mapper.MemberAccountMapper;
import com.yuan.mallportal.member.mapper.MemberCartWriteMapper;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.springframework.jdbc.datasource.AbstractDataSource;
import java.sql.Connection;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.*;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.junit.jupiter.api.Assertions.*;

class CartQuantityWebTest {
    private static final String TEST_KEY = "unit_test_only_credential_1234567890";
    private final ObjectMapper json = new ObjectMapper();
    private final MemberIdentity identity = new MemberIdentity(8, "sample", "member", 2);
    private final String path = "/internal/member/cart/items/1/quantity";
    private static class Fixture {
        long version;
        int writes;
        boolean stale, broken;
        final CartQuantityService service;
        Fixture() {
            var accounts = new MemberAccountService(null) {
                @Override public MemberAccount requireActiveAccount(MemberIdentity input) {
                    if (stale || input == null) throw new MemberAccessRejectedException();
                    return new MemberAccount(8, "sample", 1, 1500, 2);
                }
            };
            service = new CartQuantityService(accounts, (id, member, auth, quantity, expected) -> {
                writes++;
                if (broken) throw new IllegalStateException("private-database-detail");
                if (id != 1 || member != 8 || expected != version) return 0;
                version++; return 1;
            });
        }
    }
    private MockMvc mvc(Fixture f) {
        return MockMvcBuilders.standaloneSetup(new CartQuantityController(f.service))
                .setControllerAdvice(new CartQuantityExceptionHandler())
                .addFilters(new MemberInternalAccessFilter(TEST_KEY, json)).build();
    }

    @Test
    void explicitMapperFactoriesCreateBothProxiesWithoutConnecting() throws Exception {
        var dataSource = new AbstractDataSource() {
            public Connection getConnection() { throw new AssertionError("must not connect"); }
            public Connection getConnection(String user, String password) { throw new AssertionError("must not connect"); }
        };
        var mybatis = new Configuration(new Environment("offline", new JdbcTransactionFactory(), dataSource));
        for (String name : new String[]{"MemberAccountMapper.xml", "MemberCartWriteMapper.xml"}) {
            String resource = "mapper/" + name;
            try (var input = getClass().getClassLoader().getResourceAsStream(resource)) {
                assertNotNull(input);
                new XMLMapperBuilder(input, mybatis, resource, mybatis.getSqlFragments()).parse();
            }
        }
        var factory = new SqlSessionFactoryBuilder().build(mybatis);
        var config = new CartWriteApiConfiguration();
        var accounts = config.cartWriteAccountMapper(factory);
        var writer = config.cartQuantityWriteMapper(factory);
        accounts.afterPropertiesSet(); writer.afterPropertiesSet();
        assertInstanceOf(MemberAccountMapper.class, accounts.getObject());
        assertInstanceOf(MemberCartWriteMapper.class, writer.getObject());
    }

    @Test
    void patchReturnsAcceptedQuantityVersionAndTrace() throws Exception {
        var f = new Fixture();
        var response = mvc(f).perform(patch(path).header("X-Internal-Credential", TEST_KEY)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(new CartQuantityCommand(identity, 3, 0L))))
                .andReturn().getResponse();
        assertEquals(200, response.getStatus());
        var body = json.readTree(response.getContentAsString());
        assertEquals(3, body.path("data").path("quantity").asInt());
        assertEquals(1, body.path("data").path("version").asLong());
        assertEquals(response.getHeader("X-Trace-Id"), body.path("traceId").asText());
    }

    @Test
    void oldVersionReturns409WithNoPartialResult() throws Exception {
        var f = new Fixture(); f.version = 1;
        var response = mvc(f).perform(patch(path).header("X-Internal-Credential", TEST_KEY)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(new CartQuantityCommand(identity, 3, 0L))))
                .andReturn().getResponse();
        assertEquals(409, response.getStatus());
        assertTrue(json.readTree(response.getContentAsString()).path("data").isNull());
    }

    @Test
    void missingValuesAndBadPathIdAre400() throws Exception {
        for (var command : new CartQuantityCommand[]{new CartQuantityCommand(identity, null, 0L), new CartQuantityCommand(identity, 3, null)}) {
            var f = new Fixture();
            var response = mvc(f).perform(patch(path).header("X-Internal-Credential", TEST_KEY)
                    .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(command))).andReturn().getResponse();
            assertEquals(400, response.getStatus()); assertEquals(0, f.writes);
        }
        assertEquals(400, mvc(new Fixture()).perform(patch("/internal/member/cart/items/not-a-number/quantity")
                .header("X-Internal-Credential", TEST_KEY).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new CartQuantityCommand(identity, 3, 0L))))
                .andReturn().getResponse().getStatus());
    }

    @Test
    void staleIdentityAndMissingInternalCredentialCannotWrite() throws Exception {
        var stale = new Fixture(); stale.stale = true;
        assertEquals(401, mvc(stale).perform(patch(path).header("X-Internal-Credential", TEST_KEY)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(new CartQuantityCommand(identity, 3, 0L))))
                .andReturn().getResponse().getStatus());
        var untrusted = new Fixture();
        assertEquals(403, mvc(untrusted).perform(patch(path).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new CartQuantityCommand(identity, 3, 0L))))
                .andReturn().getResponse().getStatus());
        assertEquals(0, stale.writes); assertEquals(0, untrusted.writes);
    }

    @Test
    void storageFailureIs500AndHidesDetails() throws Exception {
        var f = new Fixture(); f.broken = true;
        var response = mvc(f).perform(patch(path).header("X-Internal-Credential", TEST_KEY)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(new CartQuantityCommand(identity, 3, 0L))))
                .andReturn().getResponse();
        assertEquals(500, response.getStatus()); assertFalse(response.getContentAsString().contains("private-database-detail"));
    }
}
