import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Standalone diagnostic lab: no Spring, HTTP, credentials, database or external services. */
public final class R14JvmLab {
    // Deliberate, bounded retention. RELEASE removes this static root; never copied into application code.
    static volatile RetentionRoot retained;
    static final class RetentionRoot {
        final RetainedChunk[] chunks = new RetainedChunk[16];
        RetentionRoot() { for (int i=0;i<chunks.length;i++) chunks[i]=new RetainedChunk(); }
    }
    static final class RetainedChunk {
        final byte[] payload = new byte[1024*1024];
        RetainedChunk() { payload[0]=1; payload[payload.length-1]=1; }
    }
    public static void main(String[] args) throws Exception {
        var sequence=new AtomicInteger();
        var gate=new CountDownLatch(1);
        var entered=new CountDownLatch(2);
        var pool=new ThreadPoolExecutor(2,2,30,TimeUnit.SECONDS,new ArrayBlockingQueue<>(4),r->{
            var t=new Thread(r,"r14-export-"+sequence.incrementAndGet()); t.setDaemon(true); return t;
        },new ThreadPoolExecutor.AbortPolicy());
        var watchdog=new Thread(()->{
            try { Thread.sleep(90000); } catch(InterruptedException ignored){return;}
            pool.shutdownNow(); System.exit(2);
        },"r14-lab-watchdog");
        watchdog.setDaemon(true);watchdog.start();
        try {
            for(int i=0;i<6;i++) pool.execute(()->{
                entered.countDown();
                try { gate.await(60,TimeUnit.SECONDS); } catch(InterruptedException stopped){Thread.currentThread().interrupt();}
            });
            if(!entered.await(3,TimeUnit.SECONDS)) throw new IllegalStateException("Workers did not start");
            System.out.println("READY pid="+ProcessHandle.current().pid()+" active="+pool.getActiveCount()+" queued="+pool.getQueue().size());
            var reader=new BufferedReader(new InputStreamReader(System.in));
            for(String line;(line=reader.readLine())!=null;){
                switch(line){
                    case "RETAIN" -> {retained=new RetentionRoot();System.out.println("RETAINED bytes=16777216 chunks=16");}
                    case "RELEASE" -> {retained=null;gate.countDown();pool.shutdown();pool.awaitTermination(3,TimeUnit.SECONDS);System.out.println("RELEASED active="+pool.getActiveCount()+" queued="+pool.getQueue().size());}
                    case "EXIT" -> {System.out.println("DONE");return;}
                    default -> throw new IllegalArgumentException("Unknown lab command");
                }
            }
        } finally {retained=null;gate.countDown();pool.shutdownNow();watchdog.interrupt();}
    }
}
