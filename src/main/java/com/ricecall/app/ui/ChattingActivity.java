package com.ricecall.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.ricecall.app.R;
import com.ricecall.app.RiceCallApp;
import com.ricecall.app.model.Models;
import com.ricecall.app.net.ApiClient;
import com.ricecall.app.net.SocketManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Direct message screen using res/layout/chatting_main.xml and chatting_item.xml.
 */
public class ChattingActivity extends AppCompatActivity implements SocketManager.EventListener {
    public static final String EXTRA_TARGET_ID = "target_id";
    public static final String EXTRA_TARGET_NAME = "target_name";

    private String targetId;
    private String myUserId;
    private final List<Models.ChatMessage> messages = new ArrayList<>();
    private ChatAdapter adapter;
    private ListView listView;
    private EditText input;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.chatting_main);

        targetId = getIntent().getStringExtra(EXTRA_TARGET_ID);
        String targetName = getIntent().getStringExtra(EXTRA_TARGET_NAME);
        myUserId = RiceCallApp.get().session().getUserId();

        TextView title = findViewById(R.id.rc_title_bar_title);
        Button left = findViewById(R.id.rc_title_bar_left);
        Button right = findViewById(R.id.rc_title_bar_right);
        title.setText(targetName != null ? targetName : targetId);
        left.setOnClickListener(v -> finish());
        right.setVisibility(View.INVISIBLE);

        listView = findViewById(R.id.chatting_main_list);
        adapter = new ChatAdapter();
        listView.setAdapter(adapter);

        input = findViewById(R.id.chatting_bottombar_input);
        findViewById(R.id.chatting_bottombar_send).setOnClickListener(v -> send());

        RiceCallApp.get().socket().addListener(this);
        loadHistory();
    }

    @Override
    protected void onDestroy() {
        RiceCallApp.get().socket().removeListener(this);
        super.onDestroy();
    }

    private void loadHistory() {
        if (targetId == null || targetId.isEmpty()) return;
        RiceCallApp.get().api().getObject("/direct-messages",
                Collections.singletonMap("targetId", targetId),
                new ApiClient.Callback<JSONObject>() {
                    @Override
                    public void onSuccess(JSONObject data, String message) {
                        if (data == null) return;
                        JSONArray arr = data.optJSONArray("messages");
                        if (arr == null) arr = data.optJSONArray("items");
                        messages.clear();
                        messages.addAll(Models.ChatMessage.listFromJson(arr));
                        adapter.notifyDataSetChanged();
                        scrollToBottom();
                    }

                    @Override
                    public void onError(int status, String message) {}
                });
    }

    private void send() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) return;
        input.setText("");
        RiceCallApp.get().socket().sendDirectMessage(targetId, text);
        Models.ChatMessage local = new Models.ChatMessage();
        local.senderId = myUserId;
        local.content = text;
        local.timestamp = System.currentTimeMillis();
        messages.add(local);
        adapter.notifyDataSetChanged();
        scrollToBottom();
    }

    private void scrollToBottom() {
        if (!messages.isEmpty()) listView.setSelection(messages.size() - 1);
    }

    @Override
    public void onEvent(String event, Object... args) {
        if ("directMessage".equals(event) && args.length > 0 && args[0] instanceof JSONObject) {
            Models.ChatMessage msg = Models.ChatMessage.fromJson((JSONObject) args[0]);
            if (targetId.equals(msg.senderId)) {
                messages.add(msg);
                adapter.notifyDataSetChanged();
                scrollToBottom();
            }
        }
    }

    private class ChatAdapter extends BaseAdapter {
        @Override public int getCount() { return messages.size(); }
        @Override public Object getItem(int pos) { return messages.get(pos); }
        @Override public long getItemId(int pos) { return pos; }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(ChattingActivity.this).inflate(R.layout.chatting_item, parent, false);
            Models.ChatMessage m = messages.get(pos);
            boolean mine = myUserId.equals(m.senderId);

            View leftLayout = v.findViewById(R.id.chatting_item_layout_left);
            View rightLayout = v.findViewById(R.id.chatting_item_layout_right);
            View leftAvatar = v.findViewById(R.id.chatting_item_portrait_left);

            if (mine) {
                leftLayout.setVisibility(View.GONE);
                leftAvatar.setVisibility(View.GONE);
                rightLayout.setVisibility(View.VISIBLE);
                ((TextView) v.findViewById(R.id.chatting_item_text_right)).setText(m.content);
                ((TextView) v.findViewById(R.id.chatting_item_timestamp_right)).setText(UiHelper.formatTime(m.timestamp));
                v.findViewById(R.id.chatting_item_image_right).setVisibility(View.GONE);
                v.findViewById(R.id.chatting_item_progressbar_right).setVisibility(View.GONE);
            } else {
                rightLayout.setVisibility(View.GONE);
                leftLayout.setVisibility(View.VISIBLE);
                leftAvatar.setVisibility(View.VISIBLE);
                ((TextView) v.findViewById(R.id.chatting_item_text_left)).setText(m.content);
                ((TextView) v.findViewById(R.id.chatting_item_timestamp_left)).setText(UiHelper.formatTime(m.timestamp));
                v.findViewById(R.id.chatting_item_image_left).setVisibility(View.GONE);
                v.findViewById(R.id.chatting_item_progressbar_left).setVisibility(View.GONE);
            }
            return v;
        }
    }
}
