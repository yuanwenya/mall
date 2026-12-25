package com.yuan.malladmin.export;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
class ExportContextTest {
 final TaskContextDecorator decorator=new TaskContextDecorator();
 final TaskContextDecorator.Context context=new TaskContextDecorator.Context("job",1,"a".repeat(32));
 @Test void contextExistsOnlyWithinTask(){assertNull(TaskContextDecorator.current());decorator.decorate(context,()->assertEquals(context,TaskContextDecorator.current())).run();assertNull(TaskContextDecorator.current());assertNull(MDC.get("exportJobId"));}
 @Test void nestedFailureRestoresOuterAndThenClears(){decorator.decorate(context,()->{var inner=new TaskContextDecorator.Context("inner",2,"b".repeat(32));assertThrows(IllegalStateException.class,()->decorator.decorate(inner,()->{throw new IllegalStateException();}).run());assertEquals(context,TaskContextDecorator.current());}).run();assertNull(TaskContextDecorator.current());}
 @Test void reusedThreadDoesNotRetainPreviousIdentity()throws Exception{var pool=Executors.newSingleThreadExecutor();try{pool.submit(decorator.decorate(context,()->assertEquals(1,TaskContextDecorator.current().ownerId()))).get(5,TimeUnit.SECONDS);assertNull(pool.submit(TaskContextDecorator::current).get(5,TimeUnit.SECONDS));}finally{pool.shutdownNow();}}
}
