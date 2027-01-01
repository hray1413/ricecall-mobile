package com.ricecall.app.net;

import android.content.Context;
import android.media.AudioManager;

import org.json.JSONObject;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Coordinates RiceCall mediasoup SFU signaling over Socket.IO:
 *   - createSfuTransport ({ direction: "send" | "recv", channelId })
 *   - connectSfuTransport ({ transportId, dtlsParameters })
 *   - createSfuProducer ({ transportId, kind, rtpParameters, channelId })
 *   - createSfuConsumer ({ transportId, producerId, rtpCapabilities, channelId })
 *
 * Audio routing uses AudioManager (MODE_IN_COMMUNICATION + speakerphone toggle).
 * Plug your native mediasoup-client / libwebrtc engine into {@link MediaEngine}
 * without changing any UI code.
 */
public class SfuVoiceManager {
    public interface MediaEngine {
        void onJoinChannel(String channelId, JSONObject recvTransportParams);
        void onLeaveChannel();
        void onProducerAdded(String producerId, String userId);
        void onProducerRemoved(String producerId);
        void setMicActive(boolean active);
    }

    public interface StatusListener {
        void onVoiceStatus(String status, int speakerCount, boolean micActive);
    }

    private final AudioManager audioManager;
    private final SocketManager socket;
    private final Set<String> activeProducerIds = Collections.synchronizedSet(new HashSet<>());
    private MediaEngine mediaEngine;
    private StatusListener statusListener;
    private String currentChannelId = "";
    private boolean micActive = false;
    private boolean speakerOn = true;

    public SfuVoiceManager(Context context, SocketManager socket) {
        this.audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        this.socket = socket;
    }

    public void setMediaEngine(MediaEngine engine) {
        this.mediaEngine = engine;
    }

    public void setStatusListener(StatusListener listener) {
        this.statusListener = listener;
    }

    public boolean isSpeakerOn() {
        return speakerOn;
    }

    public void setSpeakerOn(boolean on) {
        this.speakerOn = on;
        if (audioManager != null) {
            audioManager.setSpeakerphoneOn(on);
        }
    }

    public boolean isMicActive() {
        return micActive;
    }

    public String getCurrentChannelId() {
        return currentChannelId;
    }

    public void joinChannel(String channelId) {
        if (channelId == null || channelId.isEmpty()) return;
        currentChannelId = channelId;
        activeProducerIds.clear();
        if (audioManager != null) {
            audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
            audioManager.setSpeakerphoneOn(speakerOn);
        }

        try {
            JSONObject payload = new JSONObject();
            payload.put("direction", "recv");
            payload.put("channelId", channelId);
            socket.emitWithAck("createSfuTransport", payload, (ok, data, error) -> {
                if (ok && data != null) {
                    if (mediaEngine != null) {
                        mediaEngine.onJoinChannel(channelId, data);
                        notifyStatus("語音已連線（SFU）");
                    } else {
                        notifyStatus("SFU 信令已就緒（需掛載 mediasoup/WebRTC 音訊引擎）");
                    }
                } else {
                    notifyStatus("SFU 連線失敗：" + error);
                }
            });
        } catch (Exception e) {
            notifyStatus("SFU 初始化錯誤：" + e.getMessage());
        }
    }

    public void leaveChannel() {
        currentChannelId = "";
        micActive = false;
        activeProducerIds.clear();
        if (mediaEngine != null) {
            mediaEngine.onLeaveChannel();
        }
        if (audioManager != null) {
            audioManager.setMode(AudioManager.MODE_NORMAL);
        }
        notifyStatus("未加入語音");
    }

    public void onProducerAdded(String producerId, String userId) {
        if (producerId != null && !producerId.isEmpty()) {
            activeProducerIds.add(producerId);
            if (mediaEngine != null) mediaEngine.onProducerAdded(producerId, userId);
            notifyStatus(mediaEngine != null ? "語音通話中" : "SFU 信令已連線");
        }
    }

    public void onProducerRemoved(String producerId) {
        if (producerId != null) {
            activeProducerIds.remove(producerId);
            if (mediaEngine != null) mediaEngine.onProducerRemoved(producerId);
            notifyStatus(mediaEngine != null ? "語音通話中" : "SFU 信令已連線");
        }
    }

    public void setMicActive(boolean active) {
        this.micActive = active;
        if (mediaEngine != null) {
            mediaEngine.setMicActive(active);
        }
        notifyStatus(active ? "麥克風已開啟" : "麥克風已靜音");
    }

    private void notifyStatus(String text) {
        if (statusListener != null) {
            statusListener.onVoiceStatus(text, activeProducerIds.size(), micActive);
        }
    }
}
