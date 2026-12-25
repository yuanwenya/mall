import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

/** User-started failure-only account stub. Never returns a principal or issues tokens. */
public final class AccountFailureStub {
    public static void main(String[] args) throws Exception {
        String mode=args.length==0?"down":args[0];
        if(!mode.equals("down")&&!mode.equals("slow")&&!mode.equals("reject")) throw new IllegalArgumentException("down | slow | reject");
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",18091),4);
        var pool=new ThreadPoolExecutor(4,4,10,TimeUnit.SECONDS,new ArrayBlockingQueue<>(4),new ThreadPoolExecutor.AbortPolicy());
        var watchdog=Executors.newSingleThreadScheduledExecutor();
        server.setExecutor(pool);
        server.createContext("/internal/admin/accounts/verify",exchange->{
            try(exchange){
                if(!exchange.getRequestMethod().equals("POST") || !exchange.getRequestURI().getPath().equals("/internal/admin/accounts/verify")) {
                    exchange.sendResponseHeaders(404,-1);return;
                }
                // Discard bounded request bytes. No credential/header/body logging.
                if(exchange.getRequestBody().readNBytes(8193).length>8192){exchange.sendResponseHeaders(413,-1);return;}
                if(mode.equals("slow")) {
                    try{Thread.sleep(3500);}catch(InterruptedException stopped){Thread.currentThread().interrupt();return;}
                }
                int code=mode.equals("reject")?401:503;
                byte[] bytes=("{\"code\":"+code+",\"message\":\"R14 failure-only stub\",\"data\":null}").getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type","application/json");
                exchange.sendResponseHeaders(code,bytes.length);exchange.getResponseBody().write(bytes);
            }catch(java.io.IOException disconnected){ /* Expected when the caller times out. */ }
        });
        Runnable stop=()->{server.stop(0);pool.shutdownNow();watchdog.shutdownNow();};
        Runtime.getRuntime().addShutdownHook(new Thread(stop,"r14-stub-shutdown"));
        watchdog.schedule(stop,120,TimeUnit.SECONDS);
        server.start();
        System.out.println("R14 failure-only stub: 127.0.0.1:18091 mode="+mode+"; auto-stop after 120 seconds");
    }
}
