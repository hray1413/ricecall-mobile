package com.ricecall.app.ui;

import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.ricecall.app.R;
import com.ricecall.app.RiceCallApp;
import com.ricecall.app.model.Models;
import com.ricecall.app.net.ApiClient;

import org.json.JSONObject;

import java.util.Collections;

public class ProfileActivity extends AppCompatActivity {
    public static final String EXTRA_USER_ID = "user_id";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.profile_main);

        findViewById(R.id.profile_main_back).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.profile_main_title)).setText(R.string.profile_mine);

        String uid = getIntent().getStringExtra(EXTRA_USER_ID);
        if (uid == null || uid.isEmpty()) uid = RiceCallApp.get().session().getUserId();

        RiceCallApp.get().api().getObject("/user", Collections.singletonMap("userId", uid),
                new ApiClient.Callback<JSONObject>() {
                    @Override
                    public void onSuccess(JSONObject data, String message) {
                        if (data == null) return;
                        Models.User u = Models.User.fromJson(data);
                        ((TextView) findViewById(R.id.profile_main_nick)).setText(u.name);
                        ((TextView) findViewById(R.id.profile_main_account)).setText(u.account);
                        ((TextView) findViewById(R.id.profile_main_sign_text)).setText(u.signature);
                        ((TextView) findViewById(R.id.profile_main_sex_text)).setText(u.gender);
                        ((TextView) findViewById(R.id.profile_main_region_text)).setText(u.country);
                        ((TextView) findViewById(R.id.profile_main_introduce_text)).setText(u.about);
                        if (u.birthYear > 0) {
                            ((TextView) findViewById(R.id.profile_main_birthday_text))
                                    .setText(u.birthYear + "/" + u.birthMonth + "/" + u.birthDay);
                        }
                        ImageView portrait = findViewById(R.id.profile_main_portrait);
                        RiceCallApp.get().images().load(portrait, u.avatarUrl, R.drawable.ic_launcher);
                    }

                    @Override
                    public void onError(int status, String message) {
                        UiHelper.toast(ProfileActivity.this, "載入個人檔案失敗：" + message);
                    }
                });
    }
}
