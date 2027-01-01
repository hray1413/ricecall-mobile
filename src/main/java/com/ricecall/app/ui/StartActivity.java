package com.ricecall.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.ricecall.app.R;
import com.ricecall.app.RiceCallApp;
import com.ricecall.app.model.SessionStore;
import com.ricecall.app.net.ApiClient;
import com.ricecall.app.ui.UiHelper;

import org.json.JSONObject;

public class StartActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundResource(R.drawable.bg_title);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher);
        root.addView(logo);

        TextView label = new TextView(this);
        label.setText(R.string.app_name);
        label.setTextColor(getResources().getColor(R.color.white));
        label.setTextSize(18f);
        label.setPadding(0, 24, 0, 0);
        root.addView(label);
        setContentView(root);

        SessionStore session = RiceCallApp.get().session();
        if (session.isLoggedIn()) {
            verifyAndEnter(session.getToken());
        } else {
            goLogin();
        }
    }

    private void verifyAndEnter(String token) {
        RiceCallApp.get().api().verifyToken(token, new ApiClient.Callback<JSONObject>() {
            @Override
            public void onSuccess(JSONObject data, String message) {
                if (data != null) {
                    String newToken = data.optString("token", "");
                    if (!newToken.isEmpty()) {
                        RiceCallApp.get().session().setToken(newToken);
                    }
                }
                RiceCallApp.get().socket().connect();
                startActivity(new Intent(StartActivity.this, MainActivity.class));
                finish();
            }

            @Override
            public void onError(int status, String message) {
                if (status == 401 || status == 403) {
                    RiceCallApp.get().session().clearAuth();
                }
                UiHelper.toast(StartActivity.this, "驗證失敗：" + (message == null ? "未知錯誤" : message));
                goLogin();
            }
        });
    }

    private void goLogin() {
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }
}
