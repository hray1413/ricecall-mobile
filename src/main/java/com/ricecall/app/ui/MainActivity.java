package com.ricecall.app.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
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
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager.widget.PagerAdapter;
import androidx.viewpager.widget.ViewPager;

import com.ricecall.app.Config;
import com.ricecall.app.R;
import com.ricecall.app.RiceCallApp;
import com.ricecall.app.model.Models;
import com.ricecall.app.model.SessionStore;
import com.ricecall.app.net.ApiClient;
import com.ricecall.app.net.SocketManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Main tabbed shell inflating the original RaidCall XML layouts:
 *   - main_1.xml (bottom navigation)
 *   - vgs_main.xml (voice groups / servers)
 *   - friends_main.xml + friends.xml + recent.xml
 *   - notifications_main.xml + notification_item.xml
 *   - settings_main.xml
 */
public class MainActivity extends AppCompatActivity implements SocketManager.EventListener {
    private static final int TAB_VGS = 0;
    private static final int TAB_FRIENDS = 1;
    private static final int TAB_NOTIFICATIONS = 2;
    private static final int TAB_SETTINGS = 3;

    private RelativeLayout mainContent;
    private View tabVgsView;
    private View tabFriendsView;
    private View tabNotificationsView;
    private View tabSettingsView;

    private TextView tabVgsText, tabFriendsText, tabNotificationsText, tabSettingsText;
    private ImageView notifyBadge;
    private TextView friendsNick;

    private final List<Models.Friend> friends = new ArrayList<>();
    private final List<Models.Friend> filteredFriends = new ArrayList<>();
    private final List<Models.NotificationItem> notifications = new ArrayList<>();
    private FriendsGroupAdapter friendsAdapter;
    private FriendsAdapter recentAdapter;
    private NotificationAdapter notificationAdapter;
    private View hintBar;
    private TextView hintServerName, hintChannelName;
    private ProgressBar imStatusBar;
    private Button imReconnectBtn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main_1);

        mainContent = findViewById(R.id.main_content);
        tabVgsText = findViewById(R.id.main_tags_voice_groups_text);
        tabFriendsText = findViewById(R.id.main_tags_friends_text);
        tabNotificationsText = findViewById(R.id.main_tags_messages_text);
        tabSettingsText = findViewById(R.id.main_tags_settings_text);
        notifyBadge = findViewById(R.id.main_tags_notifications_count);

        findViewById(R.id.main_tags_voice_groups_layout).setOnClickListener(v -> showTab(TAB_VGS));
        findViewById(R.id.main_tags_friends_layout).setOnClickListener(v -> showTab(TAB_FRIENDS));
        findViewById(R.id.main_tags_messages_layout).setOnClickListener(v -> showTab(TAB_NOTIFICATIONS));
        findViewById(R.id.main_tags_settings_layout).setOnClickListener(v -> showTab(TAB_SETTINGS));

        LayoutInflater inflater = LayoutInflater.from(this);
        tabVgsView = buildVgsTab(inflater);
        tabFriendsView = buildFriendsTab(inflater);
        tabNotificationsView = buildNotificationsTab(inflater);
        tabSettingsView = buildSettingsTab(inflater);

        RiceCallApp.get().socket().addListener(this);
        if (!RiceCallApp.get().socket().isConnected()) {
            RiceCallApp.get().socket().connect();
        }

        showTab(TAB_VGS);
        loadCurrentUser();
        loadFriends();
        loadNotifications();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateHintBar();
    }

    @Override
    protected void onDestroy() {
        RiceCallApp.get().socket().removeListener(this);
        super.onDestroy();
    }

    private void showTab(int index) {
        mainContent.removeAllViews();
        View target = tabVgsView;
        if (index == TAB_FRIENDS) target = tabFriendsView;
        else if (index == TAB_NOTIFICATIONS) target = tabNotificationsView;
        else if (index == TAB_SETTINGS) target = tabSettingsView;

        mainContent.addView(target, new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        int focused = getResources().getColor(R.color.font_blue);
        int normal = getResources().getColor(R.color.black);
        tabVgsText.setTextColor(index == TAB_VGS ? focused : normal);
        tabFriendsText.setTextColor(index == TAB_FRIENDS ? focused : normal);
        tabNotificationsText.setTextColor(index == TAB_NOTIFICATIONS ? focused : normal);
        tabSettingsText.setTextColor(index == TAB_SETTINGS ? focused : normal);

        if (index == TAB_FRIENDS) loadFriends();
        else if (index == TAB_NOTIFICATIONS) loadNotifications();
        else if (index == TAB_VGS) updateHintBar();
    }

    // ---- Tab 0: Voice Groups / Servers (vgs_main.xml) ----

    private View buildVgsTab(LayoutInflater inflater) {
        View v = inflater.inflate(R.layout.vgs_main, null);
        View titleBar = v.findViewById(R.id.voice_groups_main_title_bar);
        TextView title = titleBar.findViewById(R.id.rc_title_bar_title);
        Button left = titleBar.findViewById(R.id.rc_title_bar_left);
        Button right = titleBar.findViewById(R.id.rc_title_bar_right);
        title.setText(R.string.app_name);
        left.setVisibility(View.INVISIBLE);
        right.setVisibility(View.INVISIBLE);

        EditText idInput = v.findViewById(R.id.voice_groups_main_channel_id);
        Button joinBtn = v.findViewById(R.id.voice_groups_main_join_channel);
        joinBtn.setOnClickListener(x -> {
            String query = idInput.getText().toString().trim();
            if (query.isEmpty()) {
                UiHelper.toast(this, getString(R.string.input_right_vg_id));
                return;
            }
            joinServerByQuery(query);
        });

        v.findViewById(R.id.voice_groups_main_recommend_layout).setOnClickListener(x -> openVgsList(VgsListActivity.MODE_RECOMMEND, getString(R.string.vg_class_recommend)));
        v.findViewById(R.id.voice_groups_main_entertainment_layout).setOnClickListener(x -> openVgsList(VgsListActivity.MODE_RECOMMEND, getString(R.string.vg_class_entertaiment)));
        v.findViewById(R.id.voice_groups_main_hot_layout).setOnClickListener(x -> openVgsList(VgsListActivity.MODE_RECOMMEND, getString(R.string.vg_class_hot)));
        v.findViewById(R.id.voice_groups_main_i_recent_layout).setOnClickListener(x -> openVgsList(VgsListActivity.MODE_MINE, getString(R.string.vg_class_recent)));
        v.findViewById(R.id.voice_groups_main_i_create_layout).setOnClickListener(x -> openVgsList(VgsListActivity.MODE_MINE, getString(R.string.vg_class_mine)));
        v.findViewById(R.id.voice_groups_main_i_collect_layout).setOnClickListener(x -> openVgsList(VgsListActivity.MODE_FAVORITE, getString(R.string.vg_class_collector)));

        hintBar = v.findViewById(R.id.voice_groups_main_hint);
        hintServerName = v.findViewById(R.id.voice_groups_main_hint_session_name);
        hintChannelName = v.findViewById(R.id.voice_groups_main_hint_channel_name);
        hintBar.setOnClickListener(x -> {
            SessionStore s = RiceCallApp.get().session();
            if (!s.getLastServerId().isEmpty()) {
                openServer(s.getLastServerId(), s.getLastServerName());
            }
        });
        v.findViewById(R.id.voice_groups_main_hint_close).setOnClickListener(x -> {
            RiceCallApp.get().voice().leaveChannel();
            String sid = RiceCallApp.get().session().getLastServerId();
            if (!sid.isEmpty()) RiceCallApp.get().socket().disconnectServer(sid);
            RiceCallApp.get().session().clearLastRoom();
            updateHintBar();
        });
        updateHintBar();
        return v;
    }

    private void updateHintBar() {
        if (hintBar == null) return;
        SessionStore s = RiceCallApp.get().session();
        if (!s.getLastServerId().isEmpty()) {
            hintBar.setVisibility(View.VISIBLE);
            hintServerName.setText(s.getLastServerName());
            hintChannelName.setText(s.getLastChannelName());
        } else {
            hintBar.setVisibility(View.GONE);
        }
    }

    private void openVgsList(int mode, String title) {
        Intent it = new Intent(this, VgsListActivity.class);
        it.putExtra(VgsListActivity.EXTRA_MODE, mode);
        it.putExtra(VgsListActivity.EXTRA_TITLE, title);
        startActivity(it);
    }

    private void joinServerByQuery(String query) {
        Map<String, String> q = new HashMap<>();
        q.put("query", query);
        RiceCallApp.get().api().getArray("/server/search", q, new ApiClient.Callback<JSONArray>() {
            @Override
            public void onSuccess(JSONArray data, String message) {
                List<Models.Server> list = Models.Server.listFromJson(data);
                if (list.isEmpty()) {
                    // Fallback: try direct serverId lookup
                    openServer(query, query);
                    return;
                }
                Models.Server first = list.get(0);
                openServer(first.serverId, first.name);
            }

            @Override
            public void onError(int status, String message) {
                openServer(query, query);
            }
        });
    }

    private void openServer(String serverId, String serverName) {
        Intent it = new Intent(this, SingleVgActivity.class);
        it.putExtra(SingleVgActivity.EXTRA_SERVER_ID, serverId);
        it.putExtra(SingleVgActivity.EXTRA_SERVER_NAME, serverName);
        startActivity(it);
    }

    // ---- Tab 1: Friends + Recent (friends_main.xml) ----

    private View buildFriendsTab(LayoutInflater inflater) {
        View v = inflater.inflate(R.layout.friends_main, null);
        friendsNick = v.findViewById(R.id.friends_main_nick);
        String name = RiceCallApp.get().session().getUserName();
        friendsNick.setText(name.isEmpty() ? getString(R.string.app_name) : name);

        v.findViewById(R.id.friends_main_icon).setOnClickListener(x -> {
            Intent it = new Intent(this, ProfileActivity.class);
            it.putExtra(ProfileActivity.EXTRA_USER_ID, RiceCallApp.get().session().getUserId());
            startActivity(it);
        });

        View pageFriends = inflater.inflate(R.layout.friends, null);
        ExpandableListView friendsList = pageFriends.findViewById(R.id.friends_list);
        EditText searchInput = pageFriends.findViewById(R.id.friends_search_keyword);
        imStatusBar = pageFriends.findViewById(R.id.friends_im_connecting);
        imReconnectBtn = pageFriends.findViewById(R.id.friends_im_reconnect);
        updateImBanner();

        imReconnectBtn.setOnClickListener(x -> {
            RiceCallApp.get().socket().connect();
            updateImBanner();
        });

        friendsAdapter = new FriendsGroupAdapter(filteredFriends);
        friendsList.setAdapter(friendsAdapter);
        friendsList.expandGroup(0);
        friendsList.setOnChildClickListener((parent, view, groupPos, childPos, id) -> {
            if (childPos >= 0 && childPos < filteredFriends.size()) {
                openChat(filteredFriends.get(childPos));
            }
            return true;
        });

        pageFriends.findViewById(R.id.friends_search_cancel).setOnClickListener(x -> {
            searchInput.setText("");
            applyFriendFilter("");
        });

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFriendFilter(s.toString());
            }
        });

        View pageRecent = inflater.inflate(R.layout.recent, null);
        ListView recentList = pageRecent.findViewById(R.id.recent_list);
        recentAdapter = new FriendsAdapter(friends);
        recentList.setAdapter(recentAdapter);
        recentList.setOnItemClickListener((parent, view, pos, id) -> openChat(friends.get(pos)));

        ViewPager pager = v.findViewById(R.id.friends_main_content);
        pager.setAdapter(new SimplePagerAdapter(pageFriends, pageRecent));
        v.findViewById(R.id.friends_main_tags_friends).setOnClickListener(x -> pager.setCurrentItem(0));
        v.findViewById(R.id.friends_main_tags_recent_layout).setOnClickListener(x -> pager.setCurrentItem(1));
        return v;
    }

    private void updateImBanner() {
        if (imStatusBar == null || imReconnectBtn == null) return;
        boolean ok = RiceCallApp.get().socket().isConnected();
        imStatusBar.setVisibility(ok ? View.GONE : View.VISIBLE);
        imReconnectBtn.setVisibility(ok ? View.GONE : View.VISIBLE);
    }

    private void applyFriendFilter(String kw) {
        filteredFriends.clear();
        String lower = kw.trim().toLowerCase();
        for (Models.Friend f : friends) {
            if (lower.isEmpty() || f.displayName().toLowerCase().contains(lower) || f.targetId.toLowerCase().contains(lower)) {
                filteredFriends.add(f);
            }
        }
        if (friendsAdapter != null) friendsAdapter.notifyDataSetChanged();
    }

    private void openChat(Models.Friend f) {
        Intent it = new Intent(this, ChattingActivity.class);
        it.putExtra(ChattingActivity.EXTRA_TARGET_ID, f.targetId);
        it.putExtra(ChattingActivity.EXTRA_TARGET_NAME, f.displayName());
        startActivity(it);
    }

    // ---- Tab 2: Notifications (notifications_main.xml) ----

    private View buildNotificationsTab(LayoutInflater inflater) {
        View v = inflater.inflate(R.layout.notifications_main, null);
        TextView title = v.findViewById(R.id.rc_title_bar_title);
        Button left = v.findViewById(R.id.rc_title_bar_left);
        Button right = v.findViewById(R.id.rc_title_bar_right);
        title.setText(R.string.notification);
        left.setVisibility(View.INVISIBLE);
        right.setText(R.string.clear);
        right.setOnClickListener(x -> {
            notifications.clear();
            if (notificationAdapter != null) notificationAdapter.notifyDataSetChanged();
            updateNotifyBadge();
        });

        ListView list = v.findViewById(R.id.notifications_list);
        notificationAdapter = new NotificationAdapter();
        list.setAdapter(notificationAdapter);
        return v;
    }

    // ---- Tab 3: Settings (settings_main.xml) ----

    private View buildSettingsTab(LayoutInflater inflater) {
        View v = inflater.inflate(R.layout.settings_main, null);
        TextView title = v.findViewById(R.id.rc_title_bar_title);
        Button left = v.findViewById(R.id.rc_title_bar_left);
        Button right = v.findViewById(R.id.rc_title_bar_right);
        title.setText(R.string.settings);
        left.setVisibility(View.INVISIBLE);
        right.setVisibility(View.INVISIBLE);

        v.findViewById(R.id.settings_main_remind).setOnClickListener(x ->
                startActivity(new Intent(this, SettingsRemindActivity.class)));
        v.findViewById(R.id.settings_main_about).setOnClickListener(x ->
                startActivity(new Intent(this, AboutActivity.class)));
        v.findViewById(R.id.settings_main_checkupdate).setOnClickListener(x ->
                UiHelper.toast(this, "目前版本：" + Config.CLIENT_VERSION + "（" + Config.apiUrl(RiceCallApp.get().session()) + "）"));
        v.findViewById(R.id.settings_main_logoutRC).setOnClickListener(x ->
                new AlertDialog.Builder(this)
                        .setTitle(R.string.settings_logout)
                        .setMessage("確定要登出 RiceCall 嗎？")
                        .setPositiveButton(R.string.ok, (d, w) -> {
                            RiceCallApp.get().logoutAndDisconnect();
                            startActivity(new Intent(this, LoginActivity.class));
                            finish();
                        })
                        .setNegativeButton(R.string.cancel, null)
                        .show());
        v.findViewById(R.id.settings_main_quit).setOnClickListener(x -> {
            RiceCallApp.get().voice().leaveChannel();
            RiceCallApp.get().socket().disconnect();
            finishAffinity();
        });
        return v;
    }

    // ---- API loads ----

    private void loadCurrentUser() {
        String uid = RiceCallApp.get().session().getUserId();
        if (uid.isEmpty()) return;
        RiceCallApp.get().api().getObject("/user", Collections.singletonMap("userId", uid),
                new ApiClient.Callback<JSONObject>() {
                    @Override
                    public void onSuccess(JSONObject data, String message) {
                        if (data == null) return;
                        Models.User u = Models.User.fromJson(data);
                        RiceCallApp.get().session().setUserName(u.name);
                        if (friendsNick != null && !u.name.isEmpty()) friendsNick.setText(u.name);
                    }

                    @Override
                    public void onError(int status, String message) {}
                });
    }

    private void loadFriends() {
        String uid = RiceCallApp.get().session().getUserId();
        if (uid.isEmpty()) return;
        RiceCallApp.get().api().getArray("/friends", Collections.singletonMap("userId", uid),
                new ApiClient.Callback<JSONArray>() {
                    @Override
                    public void onSuccess(JSONArray data, String message) {
                        friends.clear();
                        friends.addAll(Models.Friend.listFromJson(data));
                        applyFriendFilter("");
                        if (recentAdapter != null) recentAdapter.notifyDataSetChanged();
                    }

                    @Override
                    public void onError(int status, String message) {}
                });
    }

    private void loadNotifications() {
        String uid = RiceCallApp.get().session().getUserId();
        if (uid.isEmpty()) return;
        notifications.clear();
        RiceCallApp.get().api().getArray("/friend-applications", Collections.singletonMap("receiverId", uid),
                new ApiClient.Callback<JSONArray>() {
                    @Override
                    public void onSuccess(JSONArray data, String message) {
                        if (data != null) {
                            for (int i = 0; i < data.length(); i++) {
                                JSONObject o = data.optJSONObject(i);
                                if (o == null) continue;
                                Models.NotificationItem n = new Models.NotificationItem();
                                n.type = Models.NotificationItem.TYPE_FRIEND_APPLICATION;
                                n.id = Models.str(o, "senderId");
                                n.title = "好友請求";
                                n.subtitle = Models.str(o, "name", "senderId");
                                n.content = Models.str(o, "description", "content");
                                n.timestamp = Models.lng(o, "createdAt");
                                notifications.add(n);
                            }
                        }
                        if (notificationAdapter != null) notificationAdapter.notifyDataSetChanged();
                        updateNotifyBadge();
                    }

                    @Override
                    public void onError(int status, String message) {}
                });

        RiceCallApp.get().api().getArray("/member-invitations", Collections.singletonMap("receiverId", uid),
                new ApiClient.Callback<JSONArray>() {
                    @Override
                    public void onSuccess(JSONArray data, String message) {
                        if (data != null) {
                            for (int i = 0; i < data.length(); i++) {
                                JSONObject o = data.optJSONObject(i);
                                if (o == null) continue;
                                Models.NotificationItem n = new Models.NotificationItem();
                                n.type = Models.NotificationItem.TYPE_MEMBER_INVITATION;
                                n.id = Models.str(o, "serverId");
                                n.title = "群組邀請";
                                n.subtitle = Models.str(o, "name", "serverId");
                                n.content = Models.str(o, "description", "content");
                                n.timestamp = Models.lng(o, "createdAt");
                                notifications.add(n);
                            }
                        }
                        if (notificationAdapter != null) notificationAdapter.notifyDataSetChanged();
                        updateNotifyBadge();
                    }

                    @Override
                    public void onError(int status, String message) {}
                });
    }

    private void updateNotifyBadge() {
        if (notifyBadge != null) {
            notifyBadge.setVisibility(notifications.isEmpty() ? View.INVISIBLE : View.VISIBLE);
        }
    }

    @Override
    public void onEvent(String event, Object... args) {
        if ("connect".equals(event) || "disconnect".equals(event) || "connect_error".equals(event)) {
            updateImBanner();
        } else if ("friendApplicationAdd".equals(event) || "memberInvitationAdd".equals(event)) {
            loadNotifications();
        } else if ("friendAdd".equals(event) || "friendUpdate".equals(event)) {
            loadFriends();
        }
    }

    // ---- Adapters ----

    private class FriendsGroupAdapter extends BaseExpandableListAdapter {
        private final List<Models.Friend> data;

        FriendsGroupAdapter(List<Models.Friend> data) {
            this.data = data;
        }

        @Override public int getGroupCount() { return 1; }
        @Override public int getChildrenCount(int groupPos) { return data.size(); }
        @Override public Object getGroup(int groupPos) { return getString(R.string.friend); }
        @Override public Object getChild(int groupPos, int childPos) { return data.get(childPos); }
        @Override public long getGroupId(int groupPos) { return groupPos; }
        @Override public long getChildId(int groupPos, int childPos) { return childPos; }
        @Override public boolean hasStableIds() { return false; }
        @Override public boolean isChildSelectable(int groupPos, int childPos) { return true; }

        @Override
        public View getGroupView(int groupPos, boolean isExpanded, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(MainActivity.this).inflate(R.layout.friends_group_item, parent, false);
            TextView name = v.findViewById(R.id.friends_group_item_name);
            TextView count = v.findViewById(R.id.friends_group_item_count);
            if (name != null) name.setText(R.string.friend);
            if (count != null) count.setText("[" + data.size() + "]");
            ImageView ind = v.findViewById(R.id.friends_group_item_indicator);
            if (ind != null) ind.setImageResource(isExpanded ? R.drawable.xx : R.drawable.xx);
            return v;
        }

        @Override
        public View getChildView(int groupPos, int childPos, boolean isLastChild, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(MainActivity.this).inflate(R.layout.friends_item, parent, false);
            Models.Friend f = data.get(childPos);
            ImageView icon = v.findViewById(R.id.friends_item_icon);
            TextView name = v.findViewById(R.id.friends_item_name);
            TextView sig = v.findViewById(R.id.friends_item_signature);
            name.setText(f.displayName());
            sig.setText(f.signature);
            RiceCallApp.get().images().load(icon, f.avatarUrl, R.drawable.ic_launcher);
            return v;
        }
    }

    private class FriendsAdapter extends BaseAdapter {
        private final List<Models.Friend> data;

        FriendsAdapter(List<Models.Friend> data) {
            this.data = data;
        }

        @Override public int getCount() { return data.size(); }
        @Override public Object getItem(int pos) { return data.get(pos); }
        @Override public long getItemId(int pos) { return pos; }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(MainActivity.this).inflate(R.layout.friends_item, parent, false);
            Models.Friend f = data.get(pos);
            ImageView icon = v.findViewById(R.id.friends_item_icon);
            TextView name = v.findViewById(R.id.friends_item_name);
            TextView sig = v.findViewById(R.id.friends_item_signature);
            name.setText(f.displayName());
            sig.setText(f.signature);
            RiceCallApp.get().images().load(icon, f.avatarUrl, R.drawable.ic_launcher);
            return v;
        }
    }

    private class NotificationAdapter extends BaseAdapter {
        @Override public int getCount() { return notifications.size(); }
        @Override public Object getItem(int pos) { return notifications.get(pos); }
        @Override public long getItemId(int pos) { return pos; }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(MainActivity.this).inflate(R.layout.notification_item, parent, false);
            Models.NotificationItem item = notifications.get(pos);
            TextView typeName = v.findViewById(R.id.notification_item_typename);
            TextView hint = v.findViewById(R.id.notification_item_hint);
            View detail = v.findViewById(R.id.notification_item_detail);
            TextView ts = v.findViewById(R.id.notification_item_timestamp);
            TextView content = v.findViewById(R.id.notification_item_content);
            Button decline = v.findViewById(R.id.notification_item_decline);
            Button accept = v.findViewById(R.id.notification_item_accept);

            typeName.setText(item.title);
            hint.setText(item.subtitle);
            ts.setText(UiHelper.formatDateTime(item.timestamp));
            content.setText(item.content.isEmpty() ? item.subtitle : item.content);

            v.findViewById(R.id.notification_item_simple).setOnClickListener(x ->
                    detail.setVisibility(detail.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));

            accept.setOnClickListener(x -> {
                if (item.type == Models.NotificationItem.TYPE_FRIEND_APPLICATION) {
                    RiceCallApp.get().socket().approveFriendApplication(item.id);
                } else {
                    RiceCallApp.get().socket().acceptMemberInvitation(item.id);
                }
                notifications.remove(item);
                notifyDataSetChanged();
                updateNotifyBadge();
            });

            decline.setOnClickListener(x -> {
                if (item.type == Models.NotificationItem.TYPE_FRIEND_APPLICATION) {
                    RiceCallApp.get().socket().rejectFriendApplication(item.id);
                } else {
                    RiceCallApp.get().socket().rejectMemberInvitation(item.id);
                }
                notifications.remove(item);
                notifyDataSetChanged();
                updateNotifyBadge();
            });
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
