package org.gamifiedtodo;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

public final class HttpTestClient {

    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    private HttpTestClient() {}

    public static HttpResponse<String> get(String url) throws IOException, InterruptedException {
        return send(url, "GET", Map.of());
    }

    public static HttpResponse<String> send(String url, String method, Map<String, String> headers)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url));
        headers.forEach(request::header);
        request.method(method, HttpRequest.BodyPublishers.noBody());
        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
