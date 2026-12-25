package com.yuan.malladmin.export;
import com.yuan.malladmin.mapper.*;
import com.yuan.malladmin.model.AdminAccount;
import com.yuan.malladmin.service.AdminPermissionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ThreadPoolExecutor;
import static org.junit.jupiter.api.Assertions.*;
class ExportWiringTest {
 @TempDir Path root;
 @Test void featureIsOffUnlessExplicitlyEnabled(){try(var context=new AnnotationConfigApplicationContext()){context.register(StatisticsExecutorConfig.class,ExportController.class);context.refresh();assertTrue(context.getBeansOfType(ExportJobService.class).isEmpty());assertTrue(context.getBeansOfType(ThreadPoolExecutor.class).isEmpty());}}
 @Test void enabledBeanGraphUsesBoundedPoolWithoutAnyDatabaseCall(){try(var context=new AnnotationConfigApplicationContext()){context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("offline-export",Map.of("mall.export.enabled","true","mall.export.directory",root.toString())));context.registerBean(ExportDao.class,()->(ExportDao)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{ExportDao.class},(o,m,a)->{throw new AssertionError("No SQL during offline wiring");}));context.registerBean(AdminAccountMapper.class,()->(AdminAccountMapper)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{AdminAccountMapper.class},(o,m,a)->{throw new AssertionError("No account query");}));context.registerBean(AdminPermissionService.class,()->new AdminPermissionService(null,null));context.registerBean(PlatformTransactionManager.class,ExportPersistenceTest.Manager::new);context.registerBean(com.fasterxml.jackson.databind.ObjectMapper.class,()->new com.fasterxml.jackson.databind.ObjectMapper());context.register(StatisticsExecutorConfig.class,ExportController.class);context.refresh();var pool=context.getBean("statisticsExecutor",ThreadPoolExecutor.class);assertEquals(2,pool.getCorePoolSize());assertEquals(4,pool.getMaximumPoolSize());assertEquals(8,pool.getQueue().remainingCapacity());assertInstanceOf(ThreadPoolExecutor.AbortPolicy.class,pool.getRejectedExecutionHandler());assertNotNull(context.getBean(ExportController.class));assertNotSame(context.getBean("taskScheduler"),context.getBean("exportControlScheduler"));assertEquals(1,context.getBean("taskScheduler",org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler.class).getScheduledThreadPoolExecutor().getCorePoolSize());}}
 @Test void requestIdentityComesFromValidatedPermissionService(){var permissions=new AdminPermissionService(null,null){public long requireAndGetId(String permission){assertEquals("product:read",permission);return 42;}};AdminAccountMapper mapper=(AdminAccountMapper)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{AdminAccountMapper.class},(o,m,a)->{if(m.getName().equals("selectAccessStateById")){assertEquals(42L,a[0]);var account=new AdminAccount();account.setEnabled(1);return account;}if(m.getName().equals("selectPermissionCodesByAdminId"))return java.util.List.of("product:read");throw new AssertionError(m.getName());});var access=new AdminExportAccess(permissions,mapper);assertEquals(42,access.currentOwner());assertTrue(access.mayRun(42));}
}
