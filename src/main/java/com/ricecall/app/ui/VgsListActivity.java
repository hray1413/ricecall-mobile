package com.ricecall.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.ricecall.app.Config;
import com.ricecall.app.R;
import com.ricecall.app.RiceCallApp;
import com.ricecall.app.model.Models;
import com.ricecall.app.net.ApiClient;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Server list screen using res/layout/vgs_list.xml and res/layout/vgs_item.xml.
 */
public class VgsListActivity extends AppCompatActivity {
    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_TITLE = "title";

    public static final int MODE_RECOMMEND = 0;
    public static final int MODE_MINE = 1;
    public static final int MODE_FAVORITE = 2;

    private final List<Models.Server> servers = new ArrayList<>();
    private ServerAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.vgs_list);

        int mode = getIntent().getIntExtra(EXTRA_MODE, MODE_RECOMMEND);
        String titleStr = getIntent().getStringExtra(EXTRA_TITLE);

        TextView title = findViewById(R.id.rc_title_bar_title);
        Button left = findViewById(R.id.rc_title_bar_left);
        Button right = findViewById(R.id.rc_title_bar_right);
        title.setText(titleStr != null ? titleStr : getString(R.string.vg));
        left.setOnClickListener(v -> finish());
        right.setVisibility(View.INVISIBLE);

        ListView list = findViewById(R.id.voice_groups_list);
        adapter = new ServerAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            Models.Server s = servers.get(pos);
            Intent it = new Intent(this, SingleVgActivity.class);
            it.putExtra(SingleVgActivity.EXTRA_SERVER_ID, s.serverId);
            it.putExtra(SingleVgActivity.EXTRA_SERVER_NAME, s.name);
            startActivity(it);
        });

        loadServers(mode);
    }

    private void loadServers(int mode) {
        String uid = RiceCallApp.get().session().getUserId();
        String path = mode == MODE_RECOMMEND ? "/recommend-servers" : "/servers";
        java.util.Map<String, String> query = mode == MODE_RECOMMEND
                ? Collections.singletonMap("region", Config.DEFAULT_REGION)
                : Collections.singletonMap("userId", uid);

        RiceCallApp.get().api().getArray(path, query, new ApiClient.Callback<JSONArray>() {
            @Override
            public void onSuccess(JSONArray data, String message) {
                servers.clear();
                for (Models.Server s : Models.Server.listFromJson(data)) {
                    if (mode == MODE_FAVORITE && !s.favorite) continue;
                    servers.add(s);
                }
                adapter.notifyDataSetChanged();
            }

            @Override
            public void onError(int status, String message) {
                UiHelper.toast(VgsListActivity.this, "載入失敗：" + message);
            }
        });
    }

    private class ServerAdapter extends BaseAdapter {
        @Override public int getCount() { return servers.size(); }
        @Override public Object getItem(int pos) { return servers.get(pos); }
        @Override public long getItemId(int pos) { return pos; }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(VgsListActivity.this).inflate(R.layout.vgs_item, parent, false);
            Models.Server s = servers.get(pos);
            ImageView icon = v.findViewById(R.id.voice_groups_item_portrait);
            TextView nick = v.findViewById(R.id.voice_groups_item_nick);
            TextView idText = v.findViewById(R.id.voice_groups_item_id);
            TextView count = v.findViewById(R.id.voice_groups_item_online_count);

            nick.setText(s.name);
            idText.setText("ID: " + s.displayId);
            count.setText(getString(R.string.online_count, s.onlineCount));
            RiceCallApp.get().images().load(icon, s.avatarUrl, R.drawable.ic_launcher);
            return v;
        }
    }
}
