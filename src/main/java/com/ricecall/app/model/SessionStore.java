package com.ricecall.app.model;

import android.content.Context;
import android.content.SharedPreferences;

public class SessionStore {
    private static final String PREF_NAME = "ricecall_prefs";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_ACCOUNT = "account";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_ENV_DEV = "env_dev";
    private static final String KEY_LAST_SERVER_ID = "last_server_id";
    private static final String KEY_LAST_SERVER_NAME = "last_server_name";
    private static final String KEY_LAST_CHANNEL_ID = "last_channel_id";
    private static final String KEY_LAST_CHANNEL_NAME = "last_channel_name";
    private static final String KEY_REMIND_DISPLAY = "remind_display";
    private static final String KEY_REMIND_SOUND = "remind_sound";
    private static final String KEY_REMIND_VIBRATE = "remind_vibrate";
    private static final String KEY_REMIND_HIDE = "remind_hide_content";

    private final SharedPreferences prefs;

    public SessionStore(Context context) {
        this.prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public String getToken() {
        return prefs.getString(KEY_TOKEN, "");
    }

    public void setToken(String token) {
        prefs.edit().putString(KEY_TOKEN, token == null ? "" : token).apply();
    }

    public String getUserId() {
        return prefs.getString(KEY_USER_ID, "");
    }

    public void setUserId(String userId) {
        prefs.edit().putString(KEY_USER_ID, userId == null ? "" : userId).apply();
    }

    public String getAccount() {
        return prefs.getString(KEY_ACCOUNT, "");
    }

    public void setAccount(String account) {
        prefs.edit().putString(KEY_ACCOUNT, account == null ? "" : account).apply();
    }

    public String getUserName() {
        return prefs.getString(KEY_USER_NAME, "");
    }

    public void setUserName(String name) {
        prefs.edit().putString(KEY_USER_NAME, name == null ? "" : name).apply();
    }

    public boolean isLoggedIn() {
        return !getToken().isEmpty() && !getUserId().isEmpty();
    }

    public boolean isDevEnv() {
        return prefs.getBoolean(KEY_ENV_DEV, false);
    }

    public void setDevEnv(boolean dev) {
        prefs.edit().putBoolean(KEY_ENV_DEV, dev).apply();
    }

    public void setLastRoom(String serverId, String serverName, String channelId, String channelName) {
        prefs.edit()
                .putString(KEY_LAST_SERVER_ID, serverId == null ? "" : serverId)
                .putString(KEY_LAST_SERVER_NAME, serverName == null ? "" : serverName)
                .putString(KEY_LAST_CHANNEL_ID, channelId == null ? "" : channelId)
                .putString(KEY_LAST_CHANNEL_NAME, channelName == null ? "" : channelName)
                .apply();
    }

    public void clearLastRoom() {
        prefs.edit()
                .remove(KEY_LAST_SERVER_ID)
                .remove(KEY_LAST_SERVER_NAME)
                .remove(KEY_LAST_CHANNEL_ID)
                .remove(KEY_LAST_CHANNEL_NAME)
                .apply();
    }

    public String getLastServerId() {
        return prefs.getString(KEY_LAST_SERVER_ID, "");
    }

    public String getLastServerName() {
        return prefs.getString(KEY_LAST_SERVER_NAME, "");
    }

    public String getLastChannelId() {
        return prefs.getString(KEY_LAST_CHANNEL_ID, "");
    }

    public String getLastChannelName() {
        return prefs.getString(KEY_LAST_CHANNEL_NAME, "");
    }

    public boolean isRemindDisplay() {
        return prefs.getBoolean(KEY_REMIND_DISPLAY, true);
    }

    public void setRemindDisplay(boolean v) {
        prefs.edit().putBoolean(KEY_REMIND_DISPLAY, v).apply();
    }

    public boolean isRemindSound() {
        return prefs.getBoolean(KEY_REMIND_SOUND, true);
    }

    public void setRemindSound(boolean v) {
        prefs.edit().putBoolean(KEY_REMIND_SOUND, v).apply();
    }

    public boolean isRemindVibrate() {
        return prefs.getBoolean(KEY_REMIND_VIBRATE, true);
    }

    public void setRemindVibrate(boolean v) {
        prefs.edit().putBoolean(KEY_REMIND_VIBRATE, v).apply();
    }

    public boolean isRemindHideContent() {
        return prefs.getBoolean(KEY_REMIND_HIDE, false);
    }

    public void setRemindHideContent(boolean v) {
        prefs.edit().putBoolean(KEY_REMIND_HIDE, v).apply();
    }

    public void clearAuth() {
        prefs.edit()
                .remove(KEY_TOKEN)
                .remove(KEY_USER_ID)
                .remove(KEY_USER_NAME)
                .remove(KEY_LAST_SERVER_ID)
                .remove(KEY_LAST_SERVER_NAME)
                .remove(KEY_LAST_CHANNEL_ID)
                .remove(KEY_LAST_CHANNEL_NAME)
                .apply();
    }
}
