package com.ricecall.app.ui;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.BaseExpandableListAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ExpandableListView;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.viewpager.widget.PagerAdapter;
import androidx.viewpager.widget.ViewPager;

import com.ricecall.app.R;
import com.ricecall.app.RiceCallApp;
import com.ricecall.app.model.Models;
import com.ricecall.app.net.ApiClient;
import com.ricecall.app.net.SfuVoiceManager;
import com.ricecall.app.net.SocketManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Voice group / server screen reusing:
 *   - single_vg_main.xml
 *   - single_vg_list_main.xml (channel tree)
 *   - single_vg_chatting_main.xml + single_vg_mode.xml (channel chat + voice status)
 *   - single_vg_members_main.xml (online members)
 */
public class SingleVgActivity extends AppCompatActivity implements SocketManager.EventListener, SfuVoiceManager.StatusListener {
    public static final String EXTRA_SERVER_ID = "server_id";
    public static final String EXTRA_SERVER_NAME = "server_name";
    private static final int REQ_RECORD_AUDIO = 1001;

    private String serverId = "";
    private String serverName = "";
    private String currentChannelId = "";
    private String currentChannelName = "";
    private String myUserId = "";

    private TextView titleView;
    private TextView channelNameLabel;
    private TextView voiceModeName;
    private TextView voiceHint;
    private Button queueBtn;
    private EditText chatInput;
    private ListView chatListView;
    private ViewPager pager;

    private final List<Models.Channel> groupHeaders = new ArrayList<>();
    private final Map<String, List<Models.Channel>> channelTree = new LinkedHashMap<>();
    private final List<Models.ChatMessage> messages = new ArrayList<>();
    private final List<Models.Member> members = new ArrayList<>();

    private ChannelAdapter channelAdapter;
    private ChannelChatAdapter chatAdapter;
    private MemberAdapter memberAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.single_vg_main);

        serverId = getIntent().getStringExtra(EXTRA_SERVER_ID);
        serverName = getIntent().getStringExtra(EXTRA_SERVER_NAME);
        if (serverId == null) serverId = "";
        if (serverName == null) serverName = serverId;
        myUserId = RiceCallApp.get().session().getUserId();

        titleView = findViewById(R.id.rc_title_bar_title);
        Button leftBtn = findViewById(R.id.rc_title_bar_left);
        Button rightBtn = findViewById(R.id.rc_title_bar_right);
        titleView.setText(serverName);
        leftBtn.setOnClickListener(v -> finish());
        rightBtn.setText(R.string.sound_on);
        rightBtn.setOnClickListener(v -> {
            SfuVoiceManager vm = RiceCallApp.get().voice();
            boolean next = !vm.isSpeakerOn();
            vm.setSpeakerOn(next);
            rightBtn.setText(next ? R.string.sound_on : R.string.sound_off);
        });

        LayoutInflater inf = LayoutInflater.from(this);
        View pageChannels = buildChannelsPage(inf);
        View pageChat = buildChatPage(inf);
        View pageMembers = buildMembersPage(inf);

        pager = findViewById(R.id.single_vg_main_content);
        pager.setAdapter(new SimplePagerAdapter(pageChannels, pageChat, pageMembers));

        findViewById(R.id.single_vg_main_tag_list).setOnClickListener(v -> pager.setCurrentItem(0));
        findViewById(R.id.single_vg_main_tag_chatting).setOnClickListener(v -> pager.setCurrentItem(1));
        findViewById(R.id.single_vg_main_tag_members).setOnClickListener(v -> pager.setCurrentItem(2));

        RiceCallApp.get().socket().addListener(this);
        RiceCallApp.get().voice().setStatusListener(this);
        RiceCallApp.get().socket().connectServer(serverId);

        loadServerInfo();
        loadChannels();
        loadMembers();
        ensureMicPermission();
    }

    @Override
    protected void onDestroy() {
        RiceCallApp.get().socket().removeListener(this);
        RiceCallApp.get().voice().setStatusListener(null);
        super.onDestroy();
    }

    private void ensureMicPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, REQ_RECORD_AUDIO);
        }
    }

    private View buildChannelsPage(LayoutInflater inf) {
        View v = inf.inflate(R.layout.single_vg_list_main, null);
        ExpandableListView tree = v.findViewById(R.id.single_vg_list_main_list);
        channelAdapter = new ChannelAdapter();
        tree.setAdapter(channelAdapter);
        tree.setOnChildClickListener((parent, view, groupPos, childPos, id) -> {
            Models.Channel ch = channelTree.get(groupHeaders.get(groupPos).channelId).get(childPos);
            enterChannel(ch);
            pager.setCurrentItem(1);
            return true;
        });
        return v;
    }

    private View buildChatPage(LayoutInflater inf) {
        View v = inf.inflate(R.layout.single_vg_chatting_main, null);
        channelNameLabel = v.findViewById(R.id.single_vg_chatting_main_groupname);
        voiceModeName = v.findViewById(R.id.single_vg_mode_top_name);
        voiceHint = v.findViewById(R.id.single_vg_mode_top_hint);
        queueBtn = v.findViewById(R.id.single_vg_mode_queue);
        queueBtn.setVisibility(View.VISIBLE);
        queueBtn.setOnClickListener(x -> toggleMicOrQueue());

        chatListView = v.findViewById(R.id.single_vg_chatting_main_messages_list);
        chatAdapter = new ChannelChatAdapter();
        chatListView.setAdapter(chatAdapter);

        chatInput = v.findViewById(R.id.chatting_bottombar_input);
        v.findViewById(R.id.chatting_bottombar_send).setOnClickListener(x -> sendChannelMessage());
        return v;
    }

    private View buildMembersPage(LayoutInflater inf) {
        View v = inf.inflate(R.layout.single_vg_members_main, null);
        ListView list = v.findViewById(R.id.single_vg_members_main_list);
        memberAdapter = new MemberAdapter();
        list.setAdapter(memberAdapter);
        return v;
    }

    private void toggleMicOrQueue() {
        if (currentChannelId.isEmpty()) {
            UiHelper.toast(this, "請先進入頻道");
            return;
        }
        SfuVoiceManager vm = RiceCallApp.get().voice();
        boolean next = !vm.isMicActive();
        if (next) {
            RiceCallApp.get().socket().joinQueue(serverId, currentChannelId);
        } else {
            RiceCallApp.get().socket().leaveQueue(serverId, currentChannelId);
        }
        vm.setMicActive(next);
        queueBtn.setText(next ? "下 麥" : getString(R.string.vg_queue));
    }

    private void enterChannel(Models.Channel ch) {
        currentChannelId = ch.channelId;
        currentChannelName = ch.name;
        channelNameLabel.setText(ch.name);
        voiceModeName.setText("free".equalsIgnoreCase(ch.voiceMode)
                ? getString(R.string.vg_mode_free)
                : getString(R.string.vg_mode_mic));
        RiceCallApp.get().session().setLastRoom(serverId, serverName, currentChannelId, currentChannelName);
        RiceCallApp.get().socket().connectChannel(serverId, currentChannelId, null);
        loadChannelMessages();
    }

    private void sendChannelMessage() {
        String text = chatInput.getText().toString().trim();
        if (text.isEmpty() || currentChannelId.isEmpty()) return;
        chatInput.setText("");
        RiceCallApp.get().socket().sendChannelMessage(serverId, currentChannelId, text);
        Models.ChatMessage local = new Models.ChatMessage();
        local.senderId = myUserId;
        local.senderName = RiceCallApp.get().session().getUserName();
        local.content = text;
        local.timestamp = System.currentTimeMillis();
        messages.add(local);
        chatAdapter.notifyDataSetChanged();
        if (!messages.isEmpty()) chatListView.setSelection(messages.size() - 1);
    }

    private void loadServerInfo() {
        Map<String, String> q = new HashMap<>();
        q.put("userId", myUserId);
        q.put("serverId", serverId);
        RiceCallApp.get().api().getObject("/server", q, new ApiClient.Callback<JSONObject>() {
            @Override
            public void onSuccess(JSONObject data, String message) {
                if (data == null) return;
                Models.Server s = Models.Server.fromJson(data);
                if (!s.name.isEmpty()) {
                    serverName = s.name;
                    titleView.setText(serverName);
                }
            }

            @Override
            public void onError(int status, String message) {}
        });
    }

    private void loadChannels() {
        Map<String, String> q = new HashMap<>();
        q.put("userId", myUserId);
        q.put("serverId", serverId);
        RiceCallApp.get().api().getArray("/channels", q, new ApiClient.Callback<JSONArray>() {
            @Override
            public void onSuccess(JSONArray data, String message) {
                List<Models.Channel> all = Models.Channel.listFromJson(data);
                groupHeaders.clear();
                channelTree.clear();

                Models.Channel defaultGroup = new Models.Channel();
                defaultGroup.channelId = "__root__";
                defaultGroup.name = getString(R.string.vg_hall);
                defaultGroup.isCategory = true;

                for (Models.Channel c : all) {
                    if (c.isCategory) {
                        groupHeaders.add(c);
                        channelTree.put(c.channelId, new ArrayList<>());
                    }
                }
                for (Models.Channel c : all) {
                    if (c.isCategory) continue;
                    List<Models.Channel> bucket = channelTree.get(c.categoryId);
                    if (bucket == null) {
                        if (!channelTree.containsKey(defaultGroup.channelId)) {
                            groupHeaders.add(0, defaultGroup);
                            channelTree.put(defaultGroup.channelId, new ArrayList<>());
                        }
                        bucket = channelTree.get(defaultGroup.channelId);
                    }
                    bucket.add(c);
                }
                channelAdapter.notifyDataSetChanged();

                if (currentChannelId.isEmpty()) {
                    for (Models.Channel c : all) {
                        if (!c.isCategory) {
                            enterChannel(c);
                            break;
                        }
                    }
                }
            }

            @Override
            public void onError(int status, String message) {
                UiHelper.toast(SingleVgActivity.this, "載入頻道失敗：" + message);
            }
        });
    }

    private void loadChannelMessages() {
        if (currentChannelId.isEmpty()) return;
        Map<String, String> q = new HashMap<>();
        q.put("serverId", serverId);
        q.put("channelId", currentChannelId);
        RiceCallApp.get().api().getObject("/channel-messages", q, new ApiClient.Callback<JSONObject>() {
            @Override
            public void onSuccess(JSONObject data, String message) {
                if (data == null) return;
                JSONArray arr = data.optJSONArray("messages");
                if (arr == null) arr = data.optJSONArray("items");
                messages.clear();
                messages.addAll(Models.ChatMessage.listFromJson(arr));
                chatAdapter.notifyDataSetChanged();
                if (!messages.isEmpty()) chatListView.setSelection(messages.size() - 1);
            }

            @Override
            public void onError(int status, String message) {}
        });
    }

    private void loadMembers() {
        RiceCallApp.get().api().getArray("/server-online-members",
                Collections.singletonMap("serverId", serverId),
                new ApiClient.Callback<JSONArray>() {
                    @Override
                    public void onSuccess(JSONArray data, String message) {
                        members.clear();
                        members.addAll(Models.Member.listFromJson(data));
                        memberAdapter.notifyDataSetChanged();
                    }

                    @Override
                    public void onError(int status, String message) {}
                });
    }

    @Override
    public void onEvent(String event, Object... args) {
        if (args == null) return;
        if ("channelMessage".equals(event) && args.length > 0 && args[0] instanceof JSONObject) {
            Models.ChatMessage m = Models.ChatMessage.fromJson((JSONObject) args[0]);
            messages.add(m);
            chatAdapter.notifyDataSetChanged();
            if (!messages.isEmpty()) chatListView.setSelection(messages.size() - 1);
        } else if ("joinSfuChannel".equals(event) && args.length > 0 && args[0] instanceof JSONObject) {
            JSONObject obj = (JSONObject) args[0];
            String cid = obj.optString("channelId", currentChannelId);
            RiceCallApp.get().voice().joinChannel(cid);
            JSONArray producers = obj.optJSONArray("producers");
            if (producers != null) {
                for (int i = 0; i < producers.length(); i++) {
                    JSONObject p = producers.optJSONObject(i);
                    if (p != null) {
                        RiceCallApp.get().voice().onProducerAdded(
                                p.optString("producerId"), p.optString("userId"));
                    }
                }
            }
        } else if ("leaveSfuChannel".equals(event)) {
            RiceCallApp.get().voice().leaveChannel();
        } else if ("sfuProducerAdd".equals(event) && args.length > 0 && args[0] instanceof JSONObject) {
            JSONObject p = (JSONObject) args[0];
            RiceCallApp.get().voice().onProducerAdded(p.optString("producerId"), p.optString("userId"));
        } else if ("sfuProducerRemove".equals(event) && args.length > 0 && args[0] instanceof JSONObject) {
            JSONObject p = (JSONObject) args[0];
            RiceCallApp.get().voice().onProducerRemoved(p.optString("producerId"));
        } else if ("serverOnlineMemberAdd".equals(event) || "serverOnlineMemberRemove".equals(event)) {
            loadMembers();
        }
    }

    @Override
    public void onVoiceStatus(String status, int speakerCount, boolean micActive) {
        if (voiceHint != null) {
            voiceHint.setText(status + "（說話中：" + speakerCount + "）");
        }
    }

    // ---- Adapters ----

    private class ChannelAdapter extends BaseExpandableListAdapter {
        @Override public int getGroupCount() { return groupHeaders.size(); }
        @Override public int getChildrenCount(int g) {
            List<Models.Channel> kids = channelTree.get(groupHeaders.get(g).channelId);
            return kids == null ? 0 : kids.size();
        }
        @Override public Object getGroup(int g) { return groupHeaders.get(g); }
        @Override public Object getChild(int g, int c) { return channelTree.get(groupHeaders.get(g).channelId).get(c); }
        @Override public long getGroupId(int g) { return g; }
        @Override public long getChildId(int g, int c) { return c; }
        @Override public boolean hasStableIds() { return false; }
        @Override public boolean isChildSelectable(int g, int c) { return true; }

        @Override
        public View getGroupView(int g, boolean isExpanded, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(SingleVgActivity.this).inflate(R.layout.single_vg_list_group_item, parent, false);
            Models.Channel grp = groupHeaders.get(g);
            ((TextView) v.findViewById(R.id.single_vg_list_group_item_name)).setText(grp.name);
            ((TextView) v.findViewById(R.id.single_vg_list_group_item_count)).setText("[" + getChildrenCount(g) + "]");
            ImageView ind = v.findViewById(R.id.single_vg_list_group_item_indicator);
            ind.setImageResource(isExpanded ? R.drawable.xx : R.drawable.xx);
            return v;
        }

        @Override
        public View getChildView(int g, int c, boolean isLastChild, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(SingleVgActivity.this).inflate(R.layout.single_vg_list_child_item, parent, false);
            Models.Channel ch = channelTree.get(groupHeaders.get(g).channelId).get(c);
            ((TextView) v.findViewById(R.id.single_vg_list_child_item_name)).setText(ch.name);
            ((TextView) v.findViewById(R.id.single_vg_list_child_item_count)).setText("[" + ch.memberCount + "]");
            return v;
        }
    }

    private class ChannelChatAdapter extends BaseAdapter {
        @Override public int getCount() { return messages.size(); }
        @Override public Object getItem(int pos) { return messages.get(pos); }
        @Override public long getItemId(int pos) { return pos; }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(SingleVgActivity.this).inflate(R.layout.single_vg_chatting_message_item, parent, false);
            Models.ChatMessage m = messages.get(pos);
            boolean mine = myUserId.equals(m.senderId);
            View recv = v.findViewById(R.id.single_vg_chatting_message_item_receive_layout);
            View send = v.findViewById(R.id.single_vg_chatting_message_item_send_layout);
            if (mine) {
                recv.setVisibility(View.GONE);
                send.setVisibility(View.VISIBLE);
                ((TextView) v.findViewById(R.id.single_vg_chatting_message_item_timestamp_send)).setText(UiHelper.formatTime(m.timestamp));
                ((TextView) v.findViewById(R.id.single_vg_chatting_message_item_message_send)).setText(m.content);
            } else {
                send.setVisibility(View.GONE);
                recv.setVisibility(View.VISIBLE);
                ((TextView) v.findViewById(R.id.single_vg_chatting_message_item_name_receive)).setText(m.senderName);
                ((TextView) v.findViewById(R.id.single_vg_chatting_message_item_timestamp_receive)).setText(UiHelper.formatTime(m.timestamp));
                ((TextView) v.findViewById(R.id.single_vg_chatting_message_item_message_receive)).setText(m.content);
            }
            return v;
        }
    }

    private class MemberAdapter extends BaseAdapter {
        @Override public int getCount() { return members.size(); }
        @Override public Object getItem(int pos) { return members.get(pos); }
        @Override public long getItemId(int pos) { return pos; }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(SingleVgActivity.this).inflate(R.layout.single_vg_members_item, parent, false);
            Models.Member m = members.get(pos);
            ImageView icon = v.findViewById(R.id.single_vg_members_item_portrait);
            TextView name = v.findViewById(R.id.single_vg_members_item_name);
            name.setText(m.displayName());
            RiceCallApp.get().images().load(icon, m.avatarUrl, R.drawable.ic_launcher);
            return v;
        }
    }

    private static class SimplePagerAdapter extends PagerAdapter {
        private final View[] pages;

        SimplePagerAdapter(View... pages) {
            this.pages = pages;
        }

        @Override public int getCount() { return pages.length; }
        @Override public boolean isViewFromObject(@NonNull View view, @NonNull Object obj) { return view == obj; }

        @NonNull
        @Override
        public Object instantiateItem(@NonNull ViewGroup container, int position) {
            container.addView(pages[position]);
            return pages[position];
        }

        @Override
        public void destroyItem(@NonNull ViewGroup container, int position, @NonNull Object obj) {
            container.removeView((View) obj);
        }
    }
}
