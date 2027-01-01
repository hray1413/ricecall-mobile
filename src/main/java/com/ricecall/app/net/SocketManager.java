package com.ricecall.app.net;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.ricecall.app.Config;
import com.ricecall.app.model.SessionStore;

import org.json.JSONObject;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import io.socket.client.Ack;
import io.socket.client.IO;
import io.socket.client.Socket;

/**
 * Socket.IO v4 client matching RiceCall Main Service contract
 * (src/main/socket/web.ts and src/shared/main-service-socket.ts).
 */
public class SocketManager {
    private static final String TAG = "RiceCallSocket";
    private static final long HEARTBEAT_INTERVAL_MS = 30_000L;

    public interface EventListener {
        void onEvent(String event, Object... args);
    }

    public interface AckCallback {
        void onResult(boolean ok, JSONObject data, String errorMessage);
    }

    private final SessionStore session;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<EventListener> listeners = new CopyOnWriteArrayList<>();
    private Socket socket;
    private int heartbeatSeq = 0;
    private boolean connected = false;

    private final Runnable heartbeatRunnable = new Runnable() {
        @Override
        public void run() {
            if (socket != null && socket.connected()) {
                try {
                    JSONObject payload = new JSONObject();
                    payload.put("seq", ++heartbeatSeq);
                    socket.emit("heartbeat", payload, (Ack) args -> {
                        // Latency tracking hook
                    });
                } catch (Exception e) {
                    Log.w(TAG, "heartbeat failed", e);
                }
                mainHandler.postDelayed(this, HEARTBEAT_INTERVAL_MS);
            }
        }
    };

    private static final String[] FORWARDED_EVENTS = new String[]{
            "actionMessage",
            "channelAdd",
            "channelMemberUpdate",
            "channelMessage",
            "channelRemove",
            "channelUpdate",
            "directMessage",
            "friendAdd",
            "friendApplicationAdd",
            "friendApplicationRemove",
            "friendApplicationUpdate",
            "friendGroupAdd",
            "friendGroupRemove",
            "friendGroupUpdate",
            "friendUpdate",
            "joinSfuChannel",
            "leaveSfuChannel",
            "memberInvitationAdd",
            "memberInvitationRemove",
            "memberInvitationUpdate",
            "openPopup",
            "playSound",
            "queueMembersSet",
            "serverAdd",
            "serverMemberApplicationAdd",
            "serverMemberApplicationRemove",
            "serverMemberApplicationUpdate",
            "serverMemberUpdate",
            "serverOnlineMemberAdd",
            "serverOnlineMemberRemove",
            "serverOnlineMemberUpdate",
            "serverUpdate",
            "sfuProducerAdd",
            "sfuProducerRemove",
            "shakeWindow",
            "userUpdate",
            "error"
    };

    public SocketManager(SessionStore session) {
        this.session = session;
    }

    public void addListener(EventListener listener) {
        listeners.add(listener);
    }

    public void removeListener(EventListener listener) {
        listeners.remove(listener);
    }

    public boolean isConnected() {
        return connected && socket != null && socket.connected();
    }

    public synchronized void connect() {
        String token = session.getToken();
        if (token.isEmpty()) return;
        if (socket != null) {
            if (socket.connected()) return;
            disconnect();
        }
        heartbeatSeq = 0;

        try {
            String query = "token=" + URLEncoder.encode(token, StandardCharsets.UTF_8.name())
                    + "&version=" + URLEncoder.encode(Config.CLIENT_VERSION, StandardCharsets.UTF_8.name());

            IO.Options opts = IO.Options.builder()
                    .setTransports(new String[]{"websocket"})
                    .setReconnection(true)
                    .setReconnectionDelay(1000)
                    .setReconnectionDelayMax(20000)
                    .setTimeout(10000)
                    .setQuery(query)
                    .build();

            socket = IO.socket(URI.create(Config.wsUrl(session)), opts);

            socket.on(Socket.EVENT_CONNECT, args -> {
                connected = true;
                mainHandler.removeCallbacks(heartbeatRunnable);
                mainHandler.post(heartbeatRunnable);
                dispatch("connect", args);
            });

            socket.on(Socket.EVENT_DISCONNECT, args -> {
                connected = false;
                mainHandler.removeCallbacks(heartbeatRunnable);
                dispatch("disconnect", args);
            });

            socket.on(Socket.EVENT_CONNECT_ERROR, args -> {
                connected = false;
                Log.w(TAG, "connect_error: " + (args.length > 0 ? args[0] : ""));
                dispatch("connect_error", args);
            });

            socket.on("tokenUpdate", args -> {
                if (args.length > 0 && args[0] instanceof JSONObject) {
                    String newToken = ((JSONObject) args[0]).optString("token", "");
                    if (!newToken.isEmpty()) {
                        session.setToken(newToken);
                    }
                }
                dispatch("tokenUpdate", args);
            });

            for (String ev : FORWARDED_EVENTS) {
                socket.on(ev, args -> dispatch(ev, args));
            }

            socket.connect();
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize Socket.IO", e);
        }
    }

    public synchronized void disconnect() {
        mainHandler.removeCallbacks(heartbeatRunnable);
        connected = false;
        if (socket != null) {
            try {
                socket.emit("disconnectUser");
                socket.off();
                socket.disconnect();
            } catch (Exception ignored) {
            }
            socket = null;
        }
    }

    public void emit(String event, JSONObject payload) {
        if (socket == null) return;
        socket.emit(event, payload == null ? new JSONObject() : payload);
    }

    public void emitWithAck(String event, JSONObject payload, AckCallback cb) {
        if (socket == null || !socket.connected()) {
            if (cb != null) mainHandler.post(() -> cb.onResult(false, null, "Socket not connected"));
            return;
        }
        socket.emit(event, payload == null ? new JSONObject() : payload, (Ack) args -> {
            if (cb == null) return;
            mainHandler.post(() -> {
                if (args != null && args.length > 0 && args[0] instanceof JSONObject) {
                    JSONObject res = (JSONObject) args[0];
                    boolean ok = res.optBoolean("ok", false);
                    if (ok) {
                        cb.onResult(true, res.optJSONObject("data"), "");
                    } else {
                        JSONObject err = res.optJSONObject("error");
                        String msg = err != null ? err.optString("message", "Unknown error") : "Request failed";
                        cb.onResult(false, null, msg);
                    }
                } else {
                    cb.onResult(false, null, "Empty ACK");
                }
            });
        });
    }

    // ---- Convenience emits ----

    public void connectServer(String serverId) {
        emit("connectServer", obj("serverId", serverId));
    }

    public void disconnectServer(String serverId) {
        emit("disconnectServer", obj("serverId", serverId));
    }

    public void connectChannel(String serverId, String channelId, String password) {
        JSONObject p = obj("serverId", serverId);
        try {
            p.put("channelId", channelId);
            if (password != null && !password.isEmpty()) p.put("password", password);
        } catch (Exception ignored) {
        }
        emit("connectChannel", p);
    }

    public void sendChannelMessage(String serverId, String channelId, String content) {
        try {
            JSONObject preset = new JSONObject();
            preset.put("type", "general");
            preset.put("content", content);
            JSONObject p = new JSONObject();
            p.put("serverId", serverId);
            p.put("channelId", channelId);
            p.put("preset", preset);
            emit("sendChannelMessage", p);
        } catch (Exception ignored) {
        }
    }

    public void sendDirectMessage(String targetId, String content) {
        try {
            JSONObject preset = new JSONObject();
            preset.put("type", "general");
            preset.put("content", content);
            JSONObject p = new JSONObject();
            p.put("targetId", targetId);
            p.put("preset", preset);
            emit("sendDirectMessage", p);
        } catch (Exception ignored) {
        }
    }

    public void joinQueue(String serverId, String channelId) {
        JSONObject p = obj("serverId", serverId);
        try {
            p.put("channelId", channelId);
        } catch (Exception ignored) {
        }
        emit("joinQueue", p);
    }

    public void leaveQueue(String serverId, String channelId) {
        JSONObject p = obj("serverId", serverId);
        try {
            p.put("channelId", channelId);
        } catch (Exception ignored) {
        }
        emit("leaveQueue", p);
    }

    public void approveFriendApplication(String senderId) {
        try {
            JSONObject p = new JSONObject();
            p.put("senderId", senderId);
            p.put("friendGroupId", JSONObject.NULL);
            p.put("note", "");
            emit("approveFriendApplication", p);
        } catch (Exception ignored) {
        }
    }

    public void rejectFriendApplication(String senderId) {
        emit("rejectFriendApplication", obj("senderId", senderId));
    }

    public void acceptMemberInvitation(String serverId) {
        emit("acceptMemberInvitation", obj("serverId", serverId));
    }

    public void rejectMemberInvitation(String serverId) {
        emit("rejectMemberInvitation", obj("serverId", serverId));
    }

    private void dispatch(String event, Object... args) {
        mainHandler.post(() -> {
            for (EventListener l : listeners) {
                l.onEvent(event, args);
            }
        });
    }

    private static JSONObject obj(String k, String v) {
        JSONObject o = new JSONObject();
        try {
            o.put(k, v);
        } catch (Exception ignored) {
        }
        return o;
    }
}
