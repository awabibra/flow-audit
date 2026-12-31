package io.flowaudit.client;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Minimal HTTP GET abstraction so venue clients can be tested without real network calls.
 */
@FunctionalInterface
public interface HttpTransport {

    Response get(URI uri);

    record Response(int statusCode, String body) {
    }

    static HttpTransport jdkDefault() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();

        return uri -> {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            try {
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                return new Response(response.statusCode(), response.body());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ClientException("HTTP request interrupted for " + uri, e);
            } catch (IOException e) {
                throw new ClientException("HTTP request failed for " + uri, e);
            }
        };
    }
}
