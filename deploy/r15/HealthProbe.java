import java.net.URI;
import java.net.http.*;
import java.time.Duration;

/** Image-local readiness probe. Does not expose credentials or response bodies. */
public final class HealthProbe {
    public static void main(String[] args) {
        try {
            var client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();
            var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:8081/actuator/health/readiness"))
                    .timeout(Duration.ofSeconds(3)).GET().build();
            int status=client.send(request,HttpResponse.BodyHandlers.discarding()).statusCode();
            if(status!=200) System.exit(1);
        } catch(Exception failure) {System.exit(1);}
    }
}
