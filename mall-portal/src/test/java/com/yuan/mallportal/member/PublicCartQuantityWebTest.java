package com.yuan.mallportal.member;

import cn.dev33.satoken.stp.StpLogic;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallcartwriteapi.filter.CartTraceIdFilter;
import com.yuan.mallcartwriteapi.web.*;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.*;
import com.yuan.mallportal.member.session.MemberSessionReader;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

/** Standalone MVC with in-memory account/cart adapters; no app startup, SQL connection or Redis. */
class PublicCartQuantityWebTest {
    private final ObjectMapper json = new ObjectMapper();
    private final String path = "/cart/items/201/quantity";
    private static class Fixture {
        CartItem row = new CartItem(201, 8, 101, 3, 1, 4);
        boolean stale, deleted, revokeBeforeWrite, broken;
        int writes, attempted;
        final CartQuantityService service;
        Fixture() {
            var accounts = new MemberAccountService(null) {
                @Override public MemberAccount requireActiveAccount(MemberIdentity identity) {
                    if (stale || identity == null || identity.id() != 8) throw new MemberAccessRejectedException();
                    return new MemberAccount(8, "sample", 1, 1000, 2);
                }
            };
            service = new CartQuantityService(accounts, (id, member, auth, quantity, version) -> {
                attempted++;
                if (broken) throw new IllegalStateException("private-database-detail");
                if (deleted || revokeBeforeWrite || row.id() != id || row.memberId() != member
                        || auth != 2 || row.version() != version) return 0;
                writes++;
                row = new CartItem(id, member, row.skuId(), quantity, row.checked(), version + 1);
                return 1;
            });
        }
    }
    private MockMvc mvc(Fixture f) {
        var reader = new MemberSessionReader(new StpLogic("member")) {
            @Override public MemberIdentity current() {
                var request = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
                if (!"Bearer test-only-member".equals(request.getHeader("Authorization"))) {
                    throw new MemberAccessRejectedException();
                }
                return new MemberIdentity(8, "sample", "member", 2);
            }
        };
        return MockMvcBuilders.standaloneSetup(new PublicCartQuantityController(reader, f.service))
                .setControllerAdvice(new PublicCartAddExceptionHandler()).addFilters(new CartTraceIdFilter()).build();
    }

    @Test
    void publicPatchSetsAbsoluteQuantityAndReturnsVersionAndTraceWithoutInternalHeader() throws Exception {
        var f = new Fixture();
        var response = mvc(f).perform(patch(path).header("Authorization", "Bearer test-only-member")
                .contentType("application/json").content("{\"quantity\":5,\"version\":4}"))
                .andReturn().getResponse();
        assertEquals(200, response.getStatus());
        var body = json.readTree(response.getContentAsString());
        assertEquals(201, body.path("data").path("cartItemId").asLong());
        assertEquals(5, body.path("data").path("quantity").asInt());
        assertEquals(5, body.path("data").path("version").asLong());
        assertEquals(response.getHeader("X-Trace-Id"), body.path("traceId").asText());
        assertEquals(new CartItem(201, 8, 101, 5, 1, 5), f.row); assertEquals(1, f.writes);
    }

    @Test
    void missingOrStaleMemberSessionCannotReachTheWrite() throws Exception {
        var f = new Fixture(); var mvc = mvc(f);
        assertEquals(401, mvc.perform(patch(path).contentType("application/json")
                .content("{\"quantity\":5,\"version\":4}")).andReturn().getResponse().getStatus());
        f.stale = true;
        assertEquals(401, mvc.perform(patch(path).header("Authorization", "Bearer test-only-member")
                .contentType("application/json").content("{\"quantity\":5,\"version\":4}"))
                .andReturn().getResponse().getStatus());
        assertEquals(0, f.attempted);
    }

    @Test
    void missingInvalidOrOverflowFieldsAndInvalidPathAre400() throws Exception {
        var f = new Fixture(); var mvc = mvc(f);
        for (String body : new String[]{"{}", "{\"quantity\":5}", "{\"quantity\":0,\"version\":4}",
                "{\"quantity\":1000,\"version\":4}", "{\"quantity\":5,\"version\":-1}",
                "{\"quantity\":5,\"version\":9223372036854775807}"}) {
            assertEquals(400, mvc.perform(patch(path).header("Authorization", "Bearer test-only-member")
                    .contentType("application/json").content(body)).andReturn().getResponse().getStatus());
        }
        for (String id : new String[]{"invalid", "0", "-1"}) {
            assertEquals(400, mvc.perform(patch("/cart/items/" + id + "/quantity")
                    .header("Authorization", "Bearer test-only-member").contentType("application/json")
                    .content("{\"quantity\":5,\"version\":4}")).andReturn().getResponse().getStatus());
        }
        assertEquals(0, f.attempted);
    }

    @Test
    void successfulUpdateMakesAnIdenticalOldVersionRetryConflict() throws Exception {
        var f = new Fixture(); var mvc = mvc(f);
        for (int expected : new int[]{200, 409}) {
            assertEquals(expected, mvc.perform(patch(path).header("Authorization", "Bearer test-only-member")
                    .contentType("application/json").content("{\"quantity\":5,\"version\":4}"))
                    .andReturn().getResponse().getStatus());
        }
        assertEquals(1, f.writes); assertEquals(5, f.row.quantity());
    }

    @Test
    void foreignDeletedOrAccountRevokedBeforeWriteIsRejected() throws Exception {
        for (int mode = 0; mode < 3; mode++) {
            var f = new Fixture();
            if (mode == 0) f.row = new CartItem(201, 9, 101, 3, 1, 4);
            if (mode == 1) f.deleted = true;
            if (mode == 2) f.revokeBeforeWrite = true;
            assertEquals(409, mvc(f).perform(patch(path).header("Authorization", "Bearer test-only-member")
                    .contentType("application/json").content("{\"quantity\":5,\"version\":4}"))
                    .andReturn().getResponse().getStatus());
            assertEquals(0, f.writes);
        }
    }

    @Test
    void sameQuantityStillAdvancesVersionUnderExistingServiceRules() throws Exception {
        var f = new Fixture();
        assertEquals(200, mvc(f).perform(patch(path).header("Authorization", "Bearer test-only-member")
                .contentType("application/json").content("{\"quantity\":3,\"version\":4}"))
                .andReturn().getResponse().getStatus());
        assertEquals(3, f.row.quantity()); assertEquals(5, f.row.version());
    }

    @Test
    void unexpectedStorageErrorDoesNotExposePrivateDetails() throws Exception {
        var f = new Fixture(); f.broken = true;
        var response = mvc(f).perform(patch(path).header("Authorization", "Bearer test-only-member")
                .contentType("application/json").content("{\"quantity\":5,\"version\":4}"))
                .andReturn().getResponse();
        assertEquals(500, response.getStatus()); assertFalse(response.getContentAsString().contains("private-database-detail"));
    }
}
