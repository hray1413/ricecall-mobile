package com.ricecall.app;

import android.app.Application;

import com.ricecall.app.model.SessionStore;
import com.ricecall.app.net.ApiClient;
import com.ricecall.app.net.ImageLoader;
import com.ricecall.app.net.SfuVoiceManager;
import com.ricecall.app.net.SocketManager;

public class RiceCallApp extends Application {
    private static RiceCallApp sInstance;

    private SessionStore sessionStore;
    private ApiClient apiClient;
    private SocketManager socketManager;
    private SfuVoiceManager voiceManager;
    private ImageLoader imageLoader;

    @Override
    public void onCreate() {
        super.onCreate();
        sInstance = this;
        sessionStore = new SessionStore(this);
        apiClient = new ApiClient(sessionStore);
        socketManager = new SocketManager(sessionStore);
        voiceManager = new SfuVoiceManager(this, socketManager);
        imageLoader = new ImageLoader();
    }

    public static RiceCallApp get() {
        return sInstance;
    }

    public SessionStore session() {
        return sessionStore;
    }

    public ApiClient api() {
        return apiClient;
    }

    public SocketManager socket() {
        return socketManager;
    }

    public SfuVoiceManager voice() {
        return voiceManager;
    }

    public ImageLoader images() {
        return imageLoader;
    }

    public void logoutAndDisconnect() {
        voiceManager.leaveChannel();
        socketManager.disconnect();
        sessionStore.clearAuth();
    }
}
