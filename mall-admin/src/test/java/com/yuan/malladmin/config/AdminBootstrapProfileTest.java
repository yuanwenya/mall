package com.yuan.malladmin.config;

import com.yuan.malladmin.mapper.AdminAccountMapper;
import com.yuan.malladmin.model.AdminAccount;
import com.yuan.malladmin.service.AdminBootstrapService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

import static org.junit.jupiter.api.Assertions.*;

class AdminBootstrapProfileTest {
    @Test
    void bootstrapProfileWiresRunnerAndPreservesExistingAccount() {
        var mapper = new ExistingAccountMapper();
        try (var context = context(mapper, true, "docker", "bootstrap")) {
            assertNotNull(context.getBean(AdminBootstrapService.class));
            context.getBean(AdminBootstrapRunner.class)
                    .run(new DefaultApplicationArguments(new String[0]));
            assertEquals(1, mapper.reads);
        }
    }

    @Test
    void ordinaryDockerProfileDoesNotExposeBootstrapComponents() {
        try (var context = context(new ExistingAccountMapper(), true, "docker")) {
            assertTrue(context.getBeansOfType(AdminBootstrapService.class).isEmpty());
            assertTrue(context.getBeansOfType(AdminBootstrapRunner.class).isEmpty());
        }
    }

    @Test
    void bootstrapRunnerStillRequiresExplicitEnablementAndLocalStillWorks() {
        for (String profile : List.of("bootstrap", "local")) {
            try (var context = context(new ExistingAccountMapper(), false, profile)) {
                assertNotNull(context.getBean(AdminBootstrapService.class));
                assertTrue(context.getBeansOfType(AdminBootstrapRunner.class).isEmpty());
            }
        }
    }

    private AnnotationConfigApplicationContext context(ExistingAccountMapper mapper,
            boolean enabled, String... profiles) {
        var context = new AnnotationConfigApplicationContext();
        context.getEnvironment().setActiveProfiles(profiles);
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource(
                "bootstrap-test", Map.of(
                "mall.bootstrap.enabled", Boolean.toString(enabled),
                "mall.bootstrap.username", "learner",
                "mall.bootstrap.password", "test-only-password")));
        context.registerBean(AdminAccountMapper.class, () -> mapper);
        context.register(PasswordConfig.class, AdminBootstrapService.class,
                AdminBootstrapRunner.class);
        context.refresh();
        return context;
    }

    private static class ExistingAccountMapper implements AdminAccountMapper {
        int reads;
        public AdminAccount selectByUsername(String username) {
            reads++;
            return new AdminAccount();
        }
        public AdminAccount selectAccessStateById(Long adminId) { throw new AssertionError(); }
        public List<String> selectPermissionCodesByAdminId(Long adminId) { throw new AssertionError(); }
        public int insert(AdminAccount account) { throw new AssertionError("Existing account must not be overwritten"); }
        public int insertRoleByCode(Long adminId, String roleCode) { throw new AssertionError("Existing account must not receive roles"); }
    }
}
