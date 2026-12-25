package com.yuan.mallgateway;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicReference;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.cloud.gateway.config.GatewayProperties;
import org.springframework.cloud.gateway.filter.factory.RemoveRequestHeaderGatewayFilterFactory;
import org.springframework.cloud.gateway.filter.factory.StripPrefixGatewayFilterFactory;
import org.springframework.cloud.gateway.handler.predicate.PathRoutePredicateFactory;
import org.springframework.cloud.gateway.handler.predicate.MethodRoutePredicateFactory;
import org.springframework.boot.context.properties.bind.PropertySourcesPlaceholdersResolver;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.http.HttpMethod;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.*;

class GatewayRouteContractTest {
    @Test void exportReadRoutesUseAdminAndOnlyGet() throws Exception {
        var route=routes().getRoutes().get(21);
        assertEquals("admin-export-read",route.getId());
        assertEquals("lb://mall-admin",route.getUri().toString());
        assertTrue(matches(route,"/mall-admin/exports/abc"));
        assertTrue(matches(route,"/mall-admin/exports/abc/file"));
        assertFalse(matches(route,"/mall-admin/exports/abc/cancel"));
        assertEquals("GET",route.getPredicates().get(1).getArgs().values().iterator().next());
    }
    @Test void exportWriteRoutesDoNotExposeFilesystemOrInternalPaths() throws Exception {
        var route=routes().getRoutes().get(22);
        assertTrue(matches(route,"/mall-admin/exports/products"));
        assertTrue(matches(route,"/mall-admin/exports/abc/cancel"));
        assertFalse(matches(route,"/mall-admin/internal/exports/products"));
        assertFalse(matches(route,"/mall-admin/var/exports/file.csv"));
        assertEquals("POST",route.getPredicates().get(1).getArgs().values().iterator().next());
    }
    @Test void searchRouteAllowsOnlyPublicSearchAndFacets() throws Exception {
        var route=routes().getRoutes().get(20);
        assertEquals("product-search",route.getId());
        assertTrue(matches(route,"/mall-search/products/search"));
        assertTrue(matches(route,"/mall-search/products/facets"));
        assertFalse(matches(route,"/mall-search/internal/rebuild"));
        assertEquals("Method",route.getPredicates().get(1).getName());
        assertEquals("GET",route.getPredicates().get(1).getArgs().values().iterator().next());
    }
    private GatewayProperties routes() throws IOException {
        var properties = new Properties();
        try (var input = getClass().getClassLoader().getResourceAsStream("application.properties")) {
            assertNotNull(input);
            properties.load(input);
        }
        var values = new LinkedHashMap<String, Object>();
        properties.forEach((key, value) -> values.put(key.toString(), value));
        var environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("offline-cart-address",
                java.util.Map.of("MALL_CART_WRITE_URL", "http://127.0.0.1:18004")));
        return new Binder(java.util.List.of(new MapConfigurationPropertySource(values)),
                new PropertySourcesPlaceholdersResolver(environment))
                .bind("spring.cloud.gateway.server.webflux", Bindable.of(GatewayProperties.class)).get();
    }

    private boolean matches(RouteDefinition route, String path) {
        var config = new PathRoutePredicateFactory.Config();
        config.setPatterns(new ArrayList<>(route.getPredicates().get(0).getArgs().values()));
        return new PathRoutePredicateFactory().apply(config)
                .test(MockServerWebExchange.from(MockServerHttpRequest.get(path)));
    }

    @Test
    void actualRouteConfigurationAllowsProductsAndSessionsButNotInternalApis() throws Exception {
        var definitions = routes().getRoutes();
        assertEquals(23, definitions.size());
        assertTrue(matches(definitions.get(0), "/mall-admin/products"));
        assertTrue(matches(definitions.get(0), "/mall-admin/products/1"));
        assertTrue(matches(definitions.get(1), "/mall-auth/auth/admin/login"));
        assertTrue(matches(definitions.get(1), "/mall-auth/auth/admin/me"));
        assertTrue(matches(definitions.get(1), "/mall-auth/auth/admin/logout"));
        for (var route : definitions) {
            assertFalse(matches(route, "/mall-admin/internal/admin/accounts/verify"));
            assertFalse(matches(route, "/mall-auth/internal/admin/accounts/verify"));
            assertFalse(matches(route, "/mall-admin/actuator/env"));
            assertFalse(matches(route, "/mall-portal/internal/member/checkout/quote-without-coupon"));
            assertFalse(matches(route, "/mall-auth/internal/member/accounts/current"));
            assertFalse(matches(route, "/mall-auth/auth/member/register"));
            assertFalse(matches(route, "/mall-portal/internal/member/checkout/quote-with-coupon"));
            assertFalse(matches(route, "/mall-auth/internal/member/checkout/quote-with-coupon"));
            assertFalse(matches(route, "/mall-portal/internal/member/coupons/list"));
            assertFalse(matches(route, "/mall-auth/internal/member/coupons/list"));
            assertFalse(matches(route, "/mall-auth/internal/member/checkout/cart/quote-with-coupon"));
            assertFalse(matches(route, "/mall-portal/internal/member/checkout/cart/quote-without-coupon"));
            assertFalse(matches(route, "/mall-portal/internal/member/cart/items"));
        }
    }

    @Test
    void portalCartRouteUsesExistingWriteProcessAndOnlyPublicPost() throws Exception {
        var route = routes().getRoutes().get(5);
        assertEquals("portal-cart-add", route.getId());
        assertEquals("http://127.0.0.1:18004", route.getUri().toString());
        assertTrue(matches(route, "/mall-portal/cart/items"));
        assertFalse(matches(route, "/mall-portal/cart/items/1"));
        assertFalse(matches(route, "/mall-portal/internal/member/cart/items"));
        var method = route.getPredicates().get(1);
        assertEquals("Method", method.getName());
        var methodConfig = new MethodRoutePredicateFactory.Config();
        methodConfig.setMethods(HttpMethod.valueOf(method.getArgs().values().iterator().next()));
        var predicate = new MethodRoutePredicateFactory().apply(methodConfig);
        assertTrue(predicate.test(MockServerWebExchange.from(MockServerHttpRequest.post("/mall-portal/cart/items"))));
        assertFalse(predicate.test(MockServerWebExchange.from(MockServerHttpRequest.get("/mall-portal/cart/items"))));
        var strip = new StripPrefixGatewayFilterFactory.Config(); strip.setParts(1);
        var captured = new AtomicReference<ServerWebExchange>();
        new StripPrefixGatewayFilterFactory().apply(strip).filter(MockServerWebExchange.from(
                MockServerHttpRequest.post("/mall-portal/cart/items").header("Authorization", "Bearer test-only")
                        .body("{\"skuId\":101,\"quantity\":3}")),
                forwarded -> { captured.set(forwarded); return Mono.empty(); }).block();
        assertEquals("/cart/items", captured.get().getRequest().getURI().getRawPath());
        assertEquals("Bearer test-only", captured.get().getRequest().getHeaders().getFirst("Authorization"));
    }

    @Test
    void cartListIsAnExplicitGetRouteToExistingPortalProcess() throws Exception {
        var route = routes().getRoutes().get(6);
        assertEquals("portal-cart-list", route.getId());
        assertEquals("http://127.0.0.1:18004", route.getUri().toString());
        assertTrue(matches(route, "/mall-portal/cart/list"));
        assertFalse(matches(route, "/mall-portal/cart/list/promotion"));
        assertFalse(matches(route, "/mall-portal/internal/member/cart/list"));
        var method = new MethodRoutePredicateFactory.Config(); method.setMethods(HttpMethod.GET);
        assertEquals("GET", route.getPredicates().get(1).getArgs().values().iterator().next());
        var predicate = new MethodRoutePredicateFactory().apply(method);
        assertTrue(predicate.test(MockServerWebExchange.from(MockServerHttpRequest.get("/mall-portal/cart/list"))));
        assertFalse(predicate.test(MockServerWebExchange.from(MockServerHttpRequest.post("/mall-portal/cart/list"))));
    }

    @Test
    void removeRouteExposesOnlyDeleteAndClearPosts() throws Exception {
        var route = routes().getRoutes().get(7);
        assertEquals("portal-cart-remove", route.getId());
        assertEquals("http://127.0.0.1:18004", route.getUri().toString());
        assertTrue(matches(route, "/mall-portal/cart/delete"));
        assertTrue(matches(route, "/mall-portal/cart/clear"));
        assertFalse(matches(route, "/mall-portal/cart/delete/all"));
        assertFalse(matches(route, "/mall-portal/internal/member/cart/clear"));
        assertEquals("Method", route.getPredicates().get(1).getName());
        assertEquals("POST", route.getPredicates().get(1).getArgs().values().iterator().next());
    }

    @Test
    void cartProductRouteUsesSingleProductPathAndGetOnly() throws Exception {
        var route = routes().getRoutes().get(8);
        assertEquals("portal-cart-product", route.getId());
        assertEquals("http://127.0.0.1:18004", route.getUri().toString());
        assertTrue(matches(route, "/mall-portal/cart/getProduct/1"));
        assertFalse(matches(route, "/mall-portal/cart/getProduct/1/extra"));
        assertFalse(matches(route, "/mall-portal/internal/member/cart/getProduct/1"));
        assertEquals("GET", route.getPredicates().get(1).getArgs().values().iterator().next());
    }

    @Test
    void changeSkuRouteOnlyExposesExplicitPost() throws Exception {
        var route = routes().getRoutes().get(9);
        assertEquals("portal-cart-sku-change", route.getId());
        assertTrue(matches(route, "/mall-portal/cart/update/attr"));
        assertFalse(matches(route, "/mall-portal/cart/update/attr/extra"));
        assertFalse(matches(route, "/mall-portal/internal/member/cart/update/attr"));
        assertEquals("POST", route.getPredicates().get(1).getArgs().values().iterator().next());
        assertEquals("http://127.0.0.1:18004", route.getUri().toString());
    }

    @Test
    void checkedRouteUsesExistingWriteProcessAndExplicitPost() throws Exception {
        var route = routes().getRoutes().get(10);
        assertEquals("portal-cart-checked", route.getId());
        assertTrue(matches(route, "/mall-portal/cart/update/checked"));
        assertFalse(matches(route, "/mall-portal/cart/update/checked/extra"));
        assertFalse(matches(route, "/mall-portal/internal/member/cart/update/checked"));
        assertEquals("POST", route.getPredicates().get(1).getArgs().values().iterator().next());
        assertEquals("http://127.0.0.1:18004", route.getUri().toString());
    }

    @Test
    void quantityRouteAllowsOnlyPatchToTheOwnedItemPath() throws Exception {
        var route = routes().getRoutes().get(11);
        assertEquals("portal-cart-quantity", route.getId());
        assertEquals("http://127.0.0.1:18004", route.getUri().toString());
        assertTrue(matches(route, "/mall-portal/cart/items/201/quantity"));
        assertFalse(matches(route, "/mall-portal/cart/items/201/quantity/extra"));
        assertFalse(matches(route, "/mall-portal/internal/member/cart/items/201/quantity"));
        var methodConfig = new MethodRoutePredicateFactory.Config();
        methodConfig.setMethods(HttpMethod.valueOf(route.getPredicates().get(1).getArgs().values().iterator().next()));
        var predicate = new MethodRoutePredicateFactory().apply(methodConfig);
        assertTrue(predicate.test(MockServerWebExchange.from(MockServerHttpRequest.patch("/mall-portal/cart/items/201/quantity"))));
        assertFalse(predicate.test(MockServerWebExchange.from(MockServerHttpRequest.get("/mall-portal/cart/items/201/quantity"))));
        assertFalse(predicate.test(MockServerWebExchange.from(MockServerHttpRequest.post("/mall-portal/cart/items/201/quantity"))));
    }

    @Test
    void addressReadRouteExposesOnlyGetAndNoNestedInternalPaths() throws Exception {
        var route = routes().getRoutes().get(12);
        assertEquals("portal-member-address-read", route.getId());
        assertEquals("http://127.0.0.1:18004", route.getUri().toString());
        assertTrue(matches(route, "/mall-portal/member/address/list"));
        assertTrue(matches(route, "/mall-portal/member/address/1"));
        assertFalse(matches(route, "/mall-portal/member/address/delete/1"));
        assertFalse(matches(route, "/mall-portal/member/address/1/extra"));
        assertFalse(matches(route, "/mall-portal/internal/member/address/1"));
        var methods = new MethodRoutePredicateFactory.Config();
        methods.setMethods(HttpMethod.valueOf(route.getPredicates().get(1).getArgs().values().iterator().next()));
        var predicate = new MethodRoutePredicateFactory().apply(methods);
        assertTrue(predicate.test(MockServerWebExchange.from(MockServerHttpRequest.get("/mall-portal/member/address/list"))));
        assertFalse(predicate.test(MockServerWebExchange.from(MockServerHttpRequest.post("/mall-portal/member/address/add"))));
    }

    @Test
    void addressAddRouteIsAnExplicitPostToExistingPortal() throws Exception {
        var route = routes().getRoutes().get(13);
        assertEquals("portal-member-address-add", route.getId());
        assertEquals("http://127.0.0.1:18004", route.getUri().toString());
        assertTrue(matches(route, "/mall-portal/member/address/add"));
        assertFalse(matches(route, "/mall-portal/member/address/add/extra"));
        assertFalse(matches(route, "/mall-portal/internal/member/address/add"));
        assertEquals("POST", route.getPredicates().get(1).getArgs().values().iterator().next());
    }

    @Test
    void addressChangeRouteOnlyExposesUpdateAndDeletePosts() throws Exception {
        var route = routes().getRoutes().get(14);
        assertEquals("portal-member-address-change", route.getId());
        assertEquals("http://127.0.0.1:18004", route.getUri().toString());
        assertTrue(matches(route, "/mall-portal/member/address/update/2"));
        assertTrue(matches(route, "/mall-portal/member/address/delete/2"));
        assertFalse(matches(route, "/mall-portal/member/address/delete/2/extra"));
        assertFalse(matches(route, "/mall-portal/internal/member/address/delete/2"));
        assertEquals("POST", route.getPredicates().get(1).getArgs().values().iterator().next());
    }

    @Test
    void confirmationExposesPreviewButNotOrderCreation() throws Exception {
        var route=routes().getRoutes().get(15);
        assertEquals("portal-confirm-order",route.getId());
        assertTrue(matches(route,"/mall-portal/order/generateConfirmOrder"));
        assertFalse(matches(route,"/mall-portal/order/generateOrder"));
        assertEquals("POST",route.getPredicates().get(1).getArgs().values().iterator().next());
    }

    @Test
    void placeOrderIsAnExplicitPostWithoutOpeningOtherOrderOperations() throws Exception {
        var route=routes().getRoutes().get(16);
        assertEquals("portal-place-order",route.getId());
        assertEquals("http://127.0.0.1:18004",route.getUri().toString());
        assertTrue(matches(route,"/mall-portal/order/generateOrder"));
        assertFalse(matches(route,"/mall-portal/order/paySuccess"));
        assertFalse(matches(route,"/mall-portal/internal/order/generateOrder"));
        assertEquals("POST",route.getPredicates().get(1).getArgs().values().iterator().next());
    }

    @Test
    void lifecycleRoutesDoNotExposeUnsignedPaySuccessOrJobs() throws Exception {
        var definitions=routes().getRoutes();
        assertTrue(matches(definitions.get(17),"/mall-portal/order/detail/42"));
        assertTrue(matches(definitions.get(17),"/mall-portal/payment/query/order42"));
        assertEquals("GET",definitions.get(17).getPredicates().get(1).getArgs().values().iterator().next());
        assertTrue(matches(definitions.get(18),"/mall-portal/order/cancelUserOrder"));
        assertTrue(matches(definitions.get(19),"/mall-portal/payment/notify"));
        for(var route:definitions){
            assertFalse(matches(route,"/mall-portal/order/paySuccess"));
            assertFalse(matches(route,"/mall-portal/internal/order/scan"));
        }
    }

    @Test
    void memberRoutesExposeOnlyTheImplementedSessionAndQuotePaths() throws Exception {
        var definitions = routes().getRoutes();
        var sessions = definitions.get(2);
        var checkout = definitions.get(3);
        assertEquals("member-session", sessions.getId());
        assertEquals("lb://mall-auth", sessions.getUri().toString());
        assertEquals("member-checkout", checkout.getId());
        assertEquals("lb://mall-auth", checkout.getUri().toString());
        for (String action : new String[]{"login", "me", "logout"}) {
            assertTrue(matches(sessions, "/mall-auth/auth/member/" + action));
            assertFalse(matches(checkout, "/mall-auth/auth/member/" + action));
        }
        assertTrue(matches(checkout, "/mall-auth/auth/member/checkout/quote-without-coupon"));
        assertTrue(matches(checkout, "/mall-auth/auth/member/checkout/quote-with-coupon"));
        assertTrue(matches(checkout, "/mall-auth/auth/member/checkout/cart/quote-with-coupon"));
        assertTrue(matches(checkout, "/mall-auth/auth/member/checkout/cart/quote-without-coupon"));
        assertFalse(matches(checkout, "/mall-auth/auth/member/checkout/cart/quote-with-coupon/extra"));
        assertFalse(matches(sessions, "/mall-auth/auth/member/checkout/quote-with-coupon"));
        assertFalse(matches(checkout, "/mall-auth/auth/member/checkout/quote-with-coupon/extra"));
        assertFalse(matches(checkout, "/auth/member/checkout/quote-with-coupon"));
        assertFalse(matches(sessions, "/mall-auth/auth/member/checkout/quote-without-coupon"));
        assertFalse(matches(checkout, "/mall-auth/auth/member/checkout/quote-without-coupon/extra"));
        assertFalse(matches(checkout, "/auth/member/checkout/quote-without-coupon"));
    }

    @Test
    void couponListRouteIsExplicitAndStripsOnlyTheServicePrefix() throws Exception {
        var route = routes().getRoutes().get(4);
        assertEquals("member-coupons", route.getId());
        assertEquals("lb://mall-auth", route.getUri().toString());
        assertTrue(matches(route, "/mall-auth/auth/member/coupons/list"));
        assertFalse(matches(route, "/mall-auth/auth/member/coupons/claim"));
        assertFalse(matches(route, "/mall-auth/auth/member/coupons/list/extra"));
        var config = new StripPrefixGatewayFilterFactory.Config();
        config.setParts(Integer.parseInt(route.getFilters().get(0).getArgs().values().iterator().next()));
        var captured = new AtomicReference<ServerWebExchange>();
        new StripPrefixGatewayFilterFactory().apply(config).filter(MockServerWebExchange.from(
                MockServerHttpRequest.post("/mall-auth/auth/member/coupons/list")
                        .header("Authorization", "Bearer unit-test-only").body("{\"pageNum\":1,\"pageSize\":20}")),
                exchange -> { captured.set(exchange); return Mono.empty(); }).block();
        assertEquals("/auth/member/coupons/list", captured.get().getRequest().getURI().getRawPath());
        assertEquals("Bearer unit-test-only", captured.get().getRequest().getHeaders().getFirst("Authorization"));
    }

    @Test
    void memberPostKeepsBodyTokenAndQueryButRemovesUntrustedInternalHeader() throws Exception {
        assertForwardedMemberPost("quote-without-coupon", false);
    }

    @Test
    void memberCouponPostKeepsClaimIdTokenAndBody() throws Exception {
        assertForwardedMemberPost("quote-with-coupon", true);
    }

    @Test
    void cartPostKeepsPointsAndTokenWithoutItems() throws Exception {
        assertForwardedMemberPost("cart/quote-without-coupon", false);
    }

    @Test
    void cartCouponPostKeepsPointsClaimAndTokenWithoutItems() throws Exception {
        assertForwardedMemberPost("cart/quote-with-coupon", true);
    }

    private void assertForwardedMemberPost(String action, boolean withCoupon) throws Exception {
        var definition = routes().getRoutes().get(3).getFilters().get(0);
        assertEquals("StripPrefix", definition.getName());
        var prefixFactory = new StripPrefixGatewayFilterFactory();
        var prefixConfig = prefixFactory.newConfig();
        prefixConfig.setParts(Integer.parseInt(definition.getArgs().values().iterator().next()));
        var headerDefinition = routes().getDefaultFilters().get(0);
        var headerFactory = new RemoveRequestHeaderGatewayFilterFactory();
        var headerConfig = headerFactory.newConfig();
        headerConfig.setName(headerDefinition.getArgs().values().iterator().next());
        var captured = new AtomicReference<ServerWebExchange>();
        String body = (action.startsWith("cart/") ? "{\"requestedPoints\":500"
                : "{\"items\":[{\"skuId\":101,\"quantity\":1}],\"requestedPoints\":500")
                + (withCoupon ? ",\"memberCouponId\":501}" : "}");
        var request = MockServerHttpRequest.post("/mall-auth/auth/member/checkout/" + action + "?view=full")
                .header("Authorization", "Bearer unit-test-only")
                .header("X-Internal-Credential", "untrusted-unit-test-header")
                .header("Content-Type", "application/json").body(body);
        headerFactory.apply(headerConfig).filter(MockServerWebExchange.from(request), exchange ->
                prefixFactory.apply(prefixConfig).filter(exchange, forwarded -> {
                    captured.set(forwarded); return Mono.empty();
                })).block();
        var forwarded = captured.get().getRequest();
        assertEquals("POST", forwarded.getMethod().name());
        assertEquals("/auth/member/checkout/" + action, forwarded.getURI().getRawPath());
        assertEquals("view=full", forwarded.getURI().getRawQuery());
        assertEquals("Bearer unit-test-only", forwarded.getHeaders().getFirst("Authorization"));
        assertNull(forwarded.getHeaders().getFirst("X-Internal-Credential"));
        String actual = DataBufferUtils.join(forwarded.getBody()).map(buffer -> {
            byte[] bytes = new byte[buffer.readableByteCount()]; buffer.read(bytes);
            DataBufferUtils.release(buffer); return new String(bytes, StandardCharsets.UTF_8);
        }).block();
        assertEquals(body, actual);
    }

    @Test
    void actualPrefixFilterKeepsProductIdAndQueryString() throws Exception {
        var definition = routes().getRoutes().get(0).getFilters().get(0);
        assertEquals("StripPrefix", definition.getName());
        var factory = new StripPrefixGatewayFilterFactory();
        var config = factory.newConfig();
        config.setParts(Integer.parseInt(definition.getArgs().values().iterator().next()));
        var captured = new AtomicReference<ServerWebExchange>();
        factory.apply(config).filter(MockServerWebExchange.from(
                MockServerHttpRequest.get("/mall-admin/products/1?view=full")), exchange -> {
                    captured.set(exchange);
                    return Mono.empty();
                }).block();
        assertEquals("/products/1", captured.get().getRequest().getURI().getRawPath());
        assertEquals("view=full", captured.get().getRequest().getURI().getRawQuery());
    }

    @Test
    void actualDefaultFilterRemovesInternalCredentialButKeepsAuthorization() throws Exception {
        var definition = routes().getDefaultFilters().get(0);
        assertEquals("RemoveRequestHeader", definition.getName());
        var factory = new RemoveRequestHeaderGatewayFilterFactory();
        var config = factory.newConfig();
        config.setName(definition.getArgs().values().iterator().next());
        var captured = new AtomicReference<ServerWebExchange>();
        factory.apply(config).filter(MockServerWebExchange.from(MockServerHttpRequest.get("/mall-admin/products/1")
                .header("X-Internal-Credential", "not-a-real-credential")
                .header("Authorization", "Bearer test-only")), exchange -> {
                    captured.set(exchange);
                    return Mono.empty();
                }).block();
        assertNull(captured.get().getRequest().getHeaders().getFirst("X-Internal-Credential"));
        assertEquals("Bearer test-only", captured.get().getRequest().getHeaders().getFirst("Authorization"));
    }
}
