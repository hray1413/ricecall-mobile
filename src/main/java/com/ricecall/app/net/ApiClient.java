package com.ricecall.app.net;

import android.os.Handler;
import android.os.Looper;

import com.ricecall.app.Config;
import com.ricecall.app.model.SessionStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * REST client matching RiceCall Main Service HTTP contract:
 * https://github.com/NerdyHomeReOpen/RiceCall/blob/main/src/shared/main-service-http.ts
 */
public class ApiClient {
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    public interface Callback<T> {
        void onSuccess(T data, String message);
        void onError(int status, String message);
    }

    private final SessionStore session;
    private final OkHttpClient client;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public ApiClient(SessionStore session) {
        this.session = session;
        this.client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .build();
    }

    public void getObject(String path, Map<String, String> query, Callback<JSONObject> cb) {
        request("GET", buildUrl(path, query), null, true, body -> body.optJSONObject("data"), cb);
    }

    public void getArray(String path, Map<String, String> query, Callback<JSONArray> cb) {
        request("GET", buildUrl(path, query), null, true, body -> {
            JSONArray arr = body.optJSONArray("data");
            return arr != null ? arr : new JSONArray();
        }, cb);
    }

    public void postObject(String path, JSONObject payload, boolean auth, Callback<JSONObject> cb) {
        request("POST", Config.apiUrl(session) + path, payload, auth, body -> body.optJSONObject("data"), cb);
    }

    // ---- Auth endpoints ----

    public void login(String account, String password, Callback<JSONObject> cb) {
        try {
            JSONObject body = new JSONObject();
            body.put("account", account);
            body.put("password", password);
            body.put("version", Config.CLIENT_VERSION);
            postObject("/account/login", body, false, cb);
        } catch (Exception e) {
            postError(cb, -1, e.getMessage());
        }
    }

    public void register(String account, String password, String name, String email, Callback<JSONObject> cb) {
        try {
            JSONObject body = new JSONObject();
            body.put("account", account);
            body.put("password", password);
            body.put("name", name);
            body.put("email", email);
            body.put("locale", "zh-TW");
            postObject("/account/register", body, false, cb);
        } catch (Exception e) {
            postError(cb, -1, e.getMessage());
        }
    }

    public void verifyToken(String token, Callback<JSONObject> cb) {
        try {
            JSONObject body = new JSONObject();
            body.put("token", token);
            body.put("version", Config.CLIENT_VERSION);
            postObject("/token/verify", body, true, cb);
        } catch (Exception e) {
            postError(cb, -1, e.getMessage());
        }
    }

    private interface Parser<T> {
        T parse(JSONObject envelope);
    }

    private String buildUrl(String path, Map<String, String> query) {
        StringBuilder sb = new StringBuilder(Config.apiUrl(session)).append(path);
        if (query != null && !query.isEmpty()) {
            boolean first = true;
            for (Map.Entry<String, String> e : query.entrySet()) {
                if (e.getValue() == null || e.getValue().isEmpty()) continue;
                sb.append(first ? '?' : '&');
                first = false;
                try {
                    sb.append(URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8.name()))
                      .append('=')
                      .append(URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8.name()));
                } catch (Exception ignored) {
                }
            }
        }
        return sb.toString();
    }

    private <T> void request(String method, String url, JSONObject payload, boolean auth, Parser<T> parser, Callback<T> cb) {
        executor.execute(() -> {
            Request.Builder rb = new Request.Builder().url(url);
            String token = session.getToken();
            if (auth && !token.isEmpty()) {
                rb.header("Authorization", "Bearer " + token);
            }
            if ("POST".equals(method)) {
                String raw = payload == null ? "{}" : payload.toString();
                rb.post(RequestBody.create(raw, JSON));
            } else {
                rb.get();
            }

            try (Response resp = client.newCall(rb.build()).execute()) {
                String raw = resp.body() != null ? resp.body().string() : "";
                JSONObject json = raw.isEmpty() ? new JSONObject() : new JSONObject(raw);
                if (!resp.isSuccessful()) {
                    String msg = json.optString("message", "HTTP " + resp.code());
                    postError(cb, resp.code(), msg);
                    return;
                }
                T data = parser.parse(json);
                String msg = json.optString("message", "");
                postSuccess(cb, data, msg);
            } catch (IOException e) {
                postError(cb, 0, e.getMessage() == null ? "Network error" : e.getMessage());
            } catch (Exception e) {
                postError(cb, -1, e.getMessage() == null ? "Parse error" : e.getMessage());
            }
        });
    }

    private <T> void postSuccess(Callback<T> cb, T data, String msg) {
        if (cb == null) return;
        mainHandler.post(() -> cb.onSuccess(data, msg));
    }

    private <T> void postError(Callback<T> cb, int status, String msg) {
        if (cb == null) return;
        mainHandler.post(() -> cb.onError(status, msg));
    }
}
