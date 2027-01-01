package com.ricecall.app.ui;

import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;

import com.ricecall.app.Config;
import com.ricecall.app.R;
import com.ricecall.app.RiceCallApp;
import com.ricecall.app.model.SessionStore;
import com.ricecall.app.net.ApiClient;

import org.json.JSONObject;

/**
 * Login screen using original res/layout/login2.xml.
 * Connects to POST https://api.ricecall.com/account/login.
 * Long-press logo to switch between prod (api.ricecall.com) and dev (api-dev.ricecall.com).
 */
public class LoginActivity extends AppCompatActivity {
    private EditText accountInput;
    private EditText passwordInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.login2);

        SessionStore session = RiceCallApp.get().session();
        ImageView logo = findViewById(R.id.login_logo);
        accountInput = findViewById(R.id.login_account);
        passwordInput = findViewById(R.id.login_password);
        Button enterBtn = findViewById(R.id.login_enter);

        accountInput.setText(session.getAccount());

        logo.setOnLongClickListener(v -> {
            boolean nextDev = !session.isDevEnv();
            session.setDevEnv(nextDev);
            UiHelper.toast(this, "已切換至：" + Config.apiUrl(session));
            return true;
        });

        enterBtn.setOnClickListener(v -> doLogin());
    }

    private void doLogin() {
        String account = accountInput.getText().toString().trim();
        String password = passwordInput.getText().toString();
        if (account.isEmpty()) {
            UiHelper.toast(this, getString(R.string.input_account));
            return;
        }
        if (password.isEmpty()) {
            UiHelper.toast(this, getString(R.string.input_password));
            return;
        }

        ProgressDialog loading = UiHelper.showLoading(this, getString(R.string.logining));
        RiceCallApp.get().api().login(account, password, new ApiClient.Callback<JSONObject>() {
            @Override
            public void onSuccess(JSONObject data, String message) {
                UiHelper.dismiss(loading);
                if (data == null) {
                    UiHelper.toast(LoginActivity.this, "登入回應無效");
                    return;
                }
                String token = data.optString("token", "");
                String userId = data.optString("userId", "");
                if (token.isEmpty() || userId.isEmpty()) {
                    UiHelper.toast(LoginActivity.this, "缺少 token 或 userId");
                    return;
                }
                SessionStore session = RiceCallApp.get().session();
                session.setToken(token);
                session.setUserId(userId);
                session.setAccount(account);
                RiceCallApp.get().socket().connect();
                startActivity(new Intent(LoginActivity.this, MainActivity.class));
                finish();
            }

            @Override
            public void onError(int status, String message) {
                UiHelper.dismiss(loading);
                UiHelper.toast(LoginActivity.this, "登入失敗：" + message);
            }
        });
    }
}
