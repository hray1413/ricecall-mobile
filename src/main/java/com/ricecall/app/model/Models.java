package com.ricecall.app.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class Models {
    private Models() {}

    public static String str(JSONObject obj, String... keys) {
        if (obj == null) return "";
        for (String k : keys) {
            if (obj.has(k) && !obj.isNull(k)) {
                String v = obj.optString(k, "");
                if (!v.isEmpty()) return v;
            }
        }
        return "";
    }

    public static int num(JSONObject obj, String... keys) {
        if (obj == null) return 0;
        for (String k : keys) {
            if (obj.has(k) && !obj.isNull(k)) {
                return obj.optInt(k, 0);
            }
        }
        return 0;
    }

    public static long lng(JSONObject obj, String... keys) {
        if (obj == null) return 0L;
        for (String k : keys) {
            if (obj.has(k) && !obj.isNull(k)) {
                return obj.optLong(k, 0L);
            }
        }
        return 0L;
    }

    public static boolean bool(JSONObject obj, String... keys) {
        if (obj == null) return false;
        for (String k : keys) {
            if (obj.has(k) && !obj.isNull(k)) {
                return obj.optBoolean(k, false);
            }
        }
        return false;
    }

    public static class User {
        public String userId = "";
        public String account = "";
        public String name = "";
        public String signature = "";
        public String about = "";
        public String gender = "";
        public String country = "";
        public String avatarUrl = "";
        public int birthYear;
        public int birthMonth;
        public int birthDay;
        public String status = "";

        public static User fromJson(JSONObject o) {
            User u = new User();
            u.userId = str(o, "userId", "id");
            u.account = str(o, "account");
            u.name = str(o, "name", "nickname", "account");
            u.signature = str(o, "signature", "sign");
            u.about = str(o, "about");
            u.gender = str(o, "gender");
            u.country = str(o, "country");
            u.avatarUrl = str(o, "avatarUrl", "avatar");
            u.birthYear = num(o, "birthYear");
            u.birthMonth = num(o, "birthMonth");
            u.birthDay = num(o, "birthDay");
            u.status = str(o, "status");
            return u;
        }
    }

    public static class Server {
        public String serverId = "";
        public String displayId = "";
        public String name = "";
        public String slogan = "";
        public String description = "";
        public String avatarUrl = "";
        public String lobbyId = "";
        public int onlineCount;
        public boolean favorite;

        public static Server fromJson(JSONObject o) {
            Server s = new Server();
            s.serverId = str(o, "serverId", "id");
            s.displayId = str(o, "specialId", "displayId", "serverId");
            s.name = str(o, "name");
            s.slogan = str(o, "slogan");
            s.description = str(o, "description");
            s.avatarUrl = str(o, "avatarUrl", "avatar");
            s.lobbyId = str(o, "receptionLobbyId", "lobbyId");
            s.onlineCount = num(o, "onlineMemberCount", "onlineCount", "memberCount");
            s.favorite = bool(o, "favorite");
            return s;
        }

        public static List<Server> listFromJson(JSONArray arr) {
            List<Server> list = new ArrayList<>();
            if (arr == null) return list;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) list.add(fromJson(o));
            }
            return list;
        }
    }

    public static class Channel {
        public String channelId = "";
        public String serverId = "";
        public String name = "";
        public String categoryId = "";
        public String voiceMode = "free";
        public String visibility = "public";
        public boolean isLobby;
        public boolean isCategory;
        public int userLimit;
        public int memberCount;

        public static Channel fromJson(JSONObject o) {
            Channel c = new Channel();
            c.channelId = str(o, "channelId", "id");
            c.serverId = str(o, "serverId");
            c.name = str(o, "name");
            c.categoryId = str(o, "categoryId", "parentId");
            c.voiceMode = str(o, "voiceMode");
            if (c.voiceMode.isEmpty()) c.voiceMode = "free";
            c.visibility = str(o, "visibility");
            c.isLobby = bool(o, "isLobby");
            String type = str(o, "type");
            c.isCategory = "category".equalsIgnoreCase(type);
            c.userLimit = num(o, "userLimit");
            c.memberCount = num(o, "memberCount", "onlineCount");
            return c;
        }

        public static List<Channel> listFromJson(JSONArray arr) {
            List<Channel> list = new ArrayList<>();
            if (arr == null) return list;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) list.add(fromJson(o));
            }
            return list;
        }
    }

    public static class Friend {
        public String targetId = "";
        public String name = "";
        public String note = "";
        public String signature = "";
        public String avatarUrl = "";
        public String status = "";
        public String currentServerId = "";

        public String displayName() {
            if (!note.isEmpty()) return note;
            if (!name.isEmpty()) return name;
            return targetId;
        }

        public static Friend fromJson(JSONObject o) {
            Friend f = new Friend();
            f.targetId = str(o, "targetId", "userId", "id");
            f.name = str(o, "name", "nickname", "account");
            f.note = str(o, "note");
            f.signature = str(o, "signature");
            f.avatarUrl = str(o, "avatarUrl", "avatar");
            f.status = str(o, "status");
            f.currentServerId = str(o, "currentServerId");
            return f;
        }

        public static List<Friend> listFromJson(JSONArray arr) {
            List<Friend> list = new ArrayList<>();
            if (arr == null) return list;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) list.add(fromJson(o));
            }
            return list;
        }
    }

    public static class Member {
        public String userId = "";
        public String name = "";
        public String nickname = "";
        public String avatarUrl = "";
        public String currentChannelId = "";
        public int permissionLevel;

        public String displayName() {
            if (!nickname.isEmpty()) return nickname;
            if (!name.isEmpty()) return name;
            return userId;
        }

        public static Member fromJson(JSONObject o) {
            Member m = new Member();
            m.userId = str(o, "userId", "id");
            m.name = str(o, "name", "account");
            m.nickname = str(o, "nickname");
            m.avatarUrl = str(o, "avatarUrl", "avatar");
            m.currentChannelId = str(o, "currentChannelId");
            m.permissionLevel = num(o, "permissionLevel");
            return m;
        }

        public static List<Member> listFromJson(JSONArray arr) {
            List<Member> list = new ArrayList<>();
            if (arr == null) return list;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) list.add(fromJson(o));
            }
            return list;
        }
    }

    public static class ChatMessage {
        public String id = "";
        public String senderId = "";
        public String senderName = "";
        public String content = "";
        public String type = "general";
        public long timestamp;

        public static ChatMessage fromJson(JSONObject o) {
            ChatMessage m = new ChatMessage();
            m.id = str(o, "messageId", "id");
            m.senderId = str(o, "senderId", "userId");
            m.senderName = str(o, "name", "nickname", "senderName");
            if (m.senderName.isEmpty()) {
                m.senderName = m.senderId;
            }
            m.content = str(o, "content", "message", "text");
            m.type = str(o, "type");
            m.timestamp = lng(o, "timestamp", "createdAt");
            return m;
        }

        public static List<ChatMessage> listFromJson(JSONArray arr) {
            List<ChatMessage> list = new ArrayList<>();
            if (arr == null) return list;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) list.add(fromJson(o));
            }
            return list;
        }
    }

    public static class NotificationItem {
        public static final int TYPE_FRIEND_APPLICATION = 1;
        public static final int TYPE_MEMBER_INVITATION = 2;

        public int type;
        public String id = "";        // senderId for friend app, serverId for invitation
        public String title = "";
        public String subtitle = "";
        public String content = "";
        public long timestamp;
    }
}
