package com.yuan.mallportal.member;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.mapper.MemberAccountMapper;
import com.yuan.mallportal.member.mapper.MemberCouponMapper;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.*;
import com.yuan.mallportal.member.web.*;
import com.yuan.mallportal.pricing.*;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class MemberCheckoutTest {
    private static final String TEST_KEY = "unit_test_only_credential_1234567890";
    private final ObjectMapper json = new ObjectMapper();
    private final MemberIdentity identity = new MemberIdentity(8, "old-name", "member", 2);
    private final List<SkuSelection> items = List.of(new SkuSelection(101, 1));

    private static class Fixture {
        MemberAccount account = new MemberAccount(8, "current-name", 1, 1500, 2);
        int skuReads;
        int accountReads;
        int cartReads;
        long cartMemberId;
        List<CartItem> cartRows = List.of(new CartItem(1, 8, 101, 1, 1, 0));
        boolean broken;
        int couponReads;
        long couponOwner = 8;
        MemberCoupon.State couponState = MemberCoupon.State.AVAILABLE;
        BigDecimal couponDiscount = BigDecimal.TEN;
        int couponEnabled = 1;
        boolean couponExpired;
        boolean couponBroken;
        final MemberCheckoutService service;

        Fixture() {
            var mapper = new MemberAccountMapper() {
                public MemberAccount selectAccountById(long id) {
                    accountReads++;
                    if (broken) throw new IllegalStateException("private-database-detail");
                    return account;
                }
                public MemberCredentials selectCredentialsByUsername(String username) { throw new AssertionError(); }
                public int insertAccount(String username, String hash) { throw new AssertionError(); }
                public int changePasswordAndAdvanceVersion(long id, String hash, long version) { throw new AssertionError(); }
            };
            var pricing = new PricingService();
            var checkout = new CheckoutService(new CheckoutItemNormalizer(), ids -> {
                skuReads++;
                return List.of(new SkuQuote(101, new BigDecimal("100.00"), 10));
            }, pricing, ids -> List.of(), new PromotionPricingService(pricing));
            var allocator = new DiscountAllocator();
            var quotes = new CheckoutQuoteFacade(checkout,
                    new CouponPricingService(new CouponScopeService(), allocator,
                            Clock.fixed(Instant.parse("2026-11-01T00:00:00Z"), ZoneOffset.UTC)),
                    new IntegrationPricingService(allocator), new FreightPricingService());
            var couponMapper = new MemberCouponMapper() {
                public MemberCoupon selectOwnedCoupon(long id, long memberId) {
                    couponReads++;
                    return id == 501 && memberId == couponOwner
                            ? new MemberCoupon(501, couponOwner, 10, couponState) : null;
                }
                public CouponTemplateRow selectTemplate(long id) {
                    if (couponBroken) throw new IllegalStateException("private-coupon-detail");
                    return new CouponTemplateRow(10, "SKU", new BigDecimal("50.00"), couponDiscount, couponEnabled,
                            LocalDateTime.of(2026, 10, 31, 0, 0), couponExpired
                            ? LocalDateTime.of(2026, 11, 1, 0, 0) : LocalDateTime.of(2026, 11, 2, 0, 0));
                }
                public List<Long> selectSkuIds(long id) { return List.of(101L); }
            };
            var accounts = new MemberAccountService(mapper);
            var cart = new CartSelectionService(accounts, id -> { cartReads++; cartMemberId = id; return cartRows; });
            service = new MemberCheckoutService(accounts, quotes, new MemberCouponReadService(couponMapper), cart);
        }
    }

    private MockMvc mvc(Fixture f) {
        return MockMvcBuilders.standaloneSetup(new MemberInternalCheckoutController(f.service))
                .setControllerAdvice(new MemberCheckoutExceptionHandler())
                .addFilters(new MemberInternalAccessFilter(TEST_KEY, json)).build();
    }

    @Test
    void cartQuoteUsesStoredQuantityAndReadsAccountOnce() {
        var f = new Fixture(); f.cartRows = List.of(new CartItem(1, 8, 101, 2, 1, 0));
        var result = f.service.quoteCartWithoutCoupon(identity, 500L);
        assertEquals(new BigDecimal("200.00"), result.promotion().originalAmount());
        assertEquals(new BigDecimal("195.00"), result.amount().payableAmount());
        assertEquals(1, f.accountReads); assertEquals(1, f.cartReads); assertEquals(8, f.cartMemberId);
        assertFalse(result.couponSelected());
    }

    @Test
    void selectedCartAndDatabaseCouponUseTheSamePricingPipeline() {
        var f = new Fixture(); var result = f.service.quoteCartWithCoupon(identity, 500L, 501L);
        assertEquals(new BigDecimal("91.00"), result.amount().payableAmount());
        assertTrue(result.couponSelected());
        assertEquals(1, f.accountReads); assertEquals(1, f.couponReads);
        assertEquals(MemberCoupon.State.AVAILABLE, f.couponState);
        assertEquals(1500, f.account.integrationPoints());
        assertEquals(1, f.cartRows.get(0).checked());
    }

    @Test
    void emptyCartOrStaleAccountStopsBeforeSkuQueries() {
        var empty = new Fixture(); empty.cartRows = List.of();
        assertThrows(IllegalArgumentException.class, () -> empty.service.quoteCartWithoutCoupon(identity, 0L));
        assertEquals(0, empty.skuReads);
        var stale = new Fixture(); stale.account = new MemberAccount(8, "sample", 1, 1500, 3);
        assertThrows(MemberAccessRejectedException.class, () -> stale.service.quoteCartWithCoupon(identity, 0L, 501L));
        assertEquals(0, stale.cartReads); assertEquals(0, stale.couponReads);
    }

    @Test
    void cartQuoteStillChecksCurrentAvailableStock() {
        var f = new Fixture(); f.cartRows = List.of(new CartItem(1, 8, 101, 11, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> f.service.quoteCartWithoutCoupon(identity, 0L));
        assertEquals(1, f.skuReads);
    }

    @Test
    void cartQuoteDoesNotAllowAnotherMembersCoupon() {
        var f = new Fixture(); f.couponOwner = 9;
        assertThrows(IllegalArgumentException.class, () -> f.service.quoteCartWithCoupon(identity, 0L, 501L));
        assertEquals(0, f.skuReads);
    }

    @Test
    void internalCartEndpointsTakeNoItemsAndReturnBothQuoteBranches() throws Exception {
        for (boolean withCoupon : new boolean[]{false, true}) {
            Object command = withCoupon ? new MemberCartCouponCheckoutCommand(identity, 500L, 501L)
                    : new MemberCartCheckoutCommand(identity, 500L);
            assertFalse(json.valueToTree(command).has("items"));
            var response = mvc(new Fixture()).perform(post("/internal/member/checkout/cart/"
                            + (withCoupon ? "quote-with-coupon" : "quote-without-coupon"))
                    .header("X-Internal-Credential", TEST_KEY).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsBytes(command))).andReturn().getResponse();
            assertEquals(200, response.getStatus());
            var data = json.readTree(response.getContentAsString()).path("data");
            assertEquals(withCoupon, data.path("couponSelected").asBoolean());
            assertEquals(withCoupon ? 91 : 95, data.path("amount").path("payableAmount").asInt());
        }
    }

    @Test
    void missingClaimIdInCartCouponRequestIs400WithoutReadingCart() throws Exception {
        var f = new Fixture();
        var response = mvc(f).perform(post("/internal/member/checkout/cart/quote-with-coupon")
                .header("X-Internal-Credential", TEST_KEY).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new MemberCartCouponCheckoutCommand(identity, 0L, null))))
                .andReturn().getResponse();
        assertEquals(400, response.getStatus()); assertEquals(0, f.cartReads);
    }

    @Test
    void cartHttpStillRequiresInternalCredential() throws Exception {
        var f = new Fixture();
        var response = mvc(f).perform(post("/internal/member/checkout/cart/quote-without-coupon")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new MemberCartCheckoutCommand(identity, 0L))))
                .andReturn().getResponse();
        assertEquals(403, response.getStatus()); assertEquals(0, f.cartReads);
    }

    @Test
    void usesDatabaseBalanceAndRealPricingPipeline() {
        var f = new Fixture();
        var result = f.service.quoteWithoutCoupon(identity, items, 500L);
        assertEquals(500, result.integration().usedPoints());
        assertEquals(new BigDecimal("95.00"), result.amount().payableAmount());
        assertFalse(result.couponSelected());
        assertEquals(1500, f.account.integrationPoints()); // preview never debits the account
        assertEquals(1, f.skuReads);
    }

    @Test
    void doesNotInventEnoughPointsForTheRequestedDeduction() {
        var f = new Fixture();
        f.account = new MemberAccount(8, "sample", 1, 100, 2);
        assertThrows(IllegalArgumentException.class, () -> f.service.quoteWithoutCoupon(identity, items, 500L));
    }

    @Test
    void disabledOrStaleAccountsStopBeforeReadingProducts() {
        for (var account : List.of(new MemberAccount(8, "sample", 0, 1500, 2),
                new MemberAccount(8, "sample", 1, 1500, 3))) {
            var f = new Fixture(); f.account = account;
            assertThrows(MemberAccessRejectedException.class,
                    () -> f.service.quoteWithoutCoupon(identity, items, 0L));
            assertEquals(0, f.skuReads);
        }
    }

    @Test
    void missingIdentityAndMissingPointsCannotProduceAQuote() {
        var f = new Fixture();
        assertThrows(MemberAccessRejectedException.class, () -> f.service.quoteWithoutCoupon(null, items, 0L));
        assertThrows(IllegalArgumentException.class, () -> f.service.quoteWithoutCoupon(identity, items, null));
        assertEquals(0, f.skuReads);
    }

    @Test
    void internalHttpReturnsQuoteAndTraceWithoutAccountBalance() throws Exception {
        var response = mvc(new Fixture()).perform(post("/internal/member/checkout/quote-without-coupon")
                .header("X-Internal-Credential", TEST_KEY).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new MemberCheckoutCommand(identity, items, 500L))))
                .andReturn().getResponse();
        assertEquals(200, response.getStatus());
        var body = json.readTree(response.getContentAsString());
        assertEquals(500, body.path("data").path("integration").path("usedPoints").asLong());
        assertEquals(95, body.path("data").path("amount").path("payableAmount").asInt());
        assertFalse(body.path("data").has("integrationPoints"));
        assertEquals(response.getHeader("X-Trace-Id"), body.path("traceId").asText());
    }

    @Test
    void internalCredentialIsRequiredBeforeAnyProductRead() throws Exception {
        var f = new Fixture();
        var response = mvc(f).perform(post("/internal/member/checkout/quote-without-coupon")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new MemberCheckoutCommand(identity, items, 0L))))
                .andReturn().getResponse();
        assertEquals(403, response.getStatus());
        assertEquals(0, f.skuReads);
    }

    @Test
    void staleIdentityIs401AtTheHttpBoundary() throws Exception {
        var f = new Fixture(); f.account = new MemberAccount(8, "sample", 1, 1500, 3);
        var response = mvc(f).perform(post("/internal/member/checkout/quote-without-coupon")
                .header("X-Internal-Credential", TEST_KEY).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new MemberCheckoutCommand(identity, items, 0L))))
                .andReturn().getResponse();
        assertEquals(401, response.getStatus());
        assertTrue(json.readTree(response.getContentAsString()).path("data").isNull());
    }

    @Test
    void invalidQuantityAndMissingPointsAre400() throws Exception {
        for (var command : List.of(new MemberCheckoutCommand(identity, List.of(new SkuSelection(101, 0)), 0L),
                new MemberCheckoutCommand(identity, items, null))) {
            var response = mvc(new Fixture()).perform(post("/internal/member/checkout/quote-without-coupon")
                    .header("X-Internal-Credential", TEST_KEY).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsBytes(command))).andReturn().getResponse();
            assertEquals(400, response.getStatus());
        }
    }

    @Test
    void databaseFailureIs500AndDoesNotLeakDetails() throws Exception {
        var f = new Fixture(); f.broken = true;
        var response = mvc(f).perform(post("/internal/member/checkout/quote-without-coupon")
                .header("X-Internal-Credential", TEST_KEY).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new MemberCheckoutCommand(identity, items, 0L))))
                .andReturn().getResponse();
        assertEquals(500, response.getStatus());
        assertFalse(response.getContentAsString().contains("private-database-detail"));
        assertTrue(json.readTree(response.getContentAsString()).path("data").isNull());
    }

    @Test
    void couponQuoteUsesReaderAmountsBeforePointsAndFreight() {
        var f = new Fixture();
        var result = f.service.quoteWithCoupon(identity, items, 500L, 501L);
        assertTrue(result.couponSelected());
        assertEquals(new BigDecimal("10.00"), result.coupon().couponAmount());
        assertEquals(new BigDecimal("90.00"), result.coupon().payableAmount());
        assertEquals(new BigDecimal("85.00"), result.integration().payableAmount());
        assertEquals(new BigDecimal("6.00"), result.amount().freightAmount());
        assertEquals(new BigDecimal("91.00"), result.amount().payableAmount());
        f.couponDiscount = new BigDecimal("15.00");
        assertEquals(new BigDecimal("86.00"), f.service.quoteWithCoupon(identity, items, 500L, 501L)
                .amount().payableAmount());
        assertEquals(MemberCoupon.State.AVAILABLE, f.couponState);
        assertEquals(1500, f.account.integrationPoints());
    }

    @Test
    void someoneElsesHeldOrUsedCouponStopsBeforeProductReads() {
        for (String mode : new String[]{"owner", "held", "used"}) {
            var f = new Fixture();
            if (mode.equals("owner")) f.couponOwner = 9;
            if (mode.equals("held")) f.couponState = MemberCoupon.State.HELD;
            if (mode.equals("used")) f.couponState = MemberCoupon.State.USED;
            assertThrows(IllegalArgumentException.class, () -> f.service.quoteWithCoupon(identity, items, 0L, 501L));
            assertEquals(0, f.skuReads);
        }
    }

    @Test
    void pricingStillRejectsDisabledAndJustExpiredTemplatesAfterReading() {
        for (boolean expired : new boolean[]{false, true}) {
            var f = new Fixture();
            f.couponExpired = expired;
            f.couponEnabled = expired ? 1 : 0;
            assertThrows(IllegalArgumentException.class, () -> f.service.quoteWithCoupon(identity, items, 0L, 501L));
        }
    }

    @Test
    void staleAccountStopsBeforeReadingCoupons() {
        var f = new Fixture(); f.account = new MemberAccount(8, "sample", 1, 1500, 3);
        assertThrows(MemberAccessRejectedException.class, () -> f.service.quoteWithCoupon(identity, items, 0L, 501L));
        assertEquals(0, f.couponReads);
    }

    @Test
    void couponHttpReturnsSelectedCouponAndCompleteAmounts() throws Exception {
        var response = mvc(new Fixture()).perform(post("/internal/member/checkout/quote-with-coupon")
                .header("X-Internal-Credential", TEST_KEY).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new MemberCouponCheckoutCommand(identity, items, 500L, 501L))))
                .andReturn().getResponse();
        assertEquals(200, response.getStatus());
        var data = json.readTree(response.getContentAsString()).path("data");
        assertTrue(data.path("couponSelected").asBoolean());
        assertEquals(10, data.path("coupon").path("couponAmount").asInt());
        assertEquals(91, data.path("amount").path("payableAmount").asInt());
    }

    @Test
    void missingOrInvalidClaimIdReturns400WithoutProductReads() throws Exception {
        for (Long id : new Long[]{null, 0L}) {
            var f = new Fixture();
            var response = mvc(f).perform(post("/internal/member/checkout/quote-with-coupon")
                    .header("X-Internal-Credential", TEST_KEY).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsBytes(new MemberCouponCheckoutCommand(identity, items, 0L, id))))
                    .andReturn().getResponse();
            assertEquals(400, response.getStatus());
            assertEquals(0, f.skuReads);
            assertEquals(0, f.couponReads);
        }
    }

    @Test
    void couponHttpStillRequiresInternalCredential() throws Exception {
        var f = new Fixture();
        var response = mvc(f).perform(post("/internal/member/checkout/quote-with-coupon")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new MemberCouponCheckoutCommand(identity, items, 0L, 501L))))
                .andReturn().getResponse();
        assertEquals(403, response.getStatus()); assertEquals(0, f.couponReads);
    }

    @Test
    void couponStorageFailureReturns500WithoutReturningPartialQuote() throws Exception {
        var f = new Fixture(); f.couponBroken = true;
        var response = mvc(f).perform(post("/internal/member/checkout/quote-with-coupon")
                .header("X-Internal-Credential", TEST_KEY).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new MemberCouponCheckoutCommand(identity, items, 0L, 501L))))
                .andReturn().getResponse();
        assertEquals(500, response.getStatus());
        assertTrue(json.readTree(response.getContentAsString()).path("data").isNull());
        assertFalse(response.getContentAsString().contains("private-coupon-detail"));
    }
}
