package com.ricecall.app.ui;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.ricecall.app.Config;
import com.ricecall.app.R;
import com.ricecall.app.RiceCallApp;

public class AboutActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.about);

        TextView version = findViewById(R.id.about_version);
        String api = Config.apiUrl(RiceCallApp.get().session());
        version.setText(getString(R.string.version_description, Config.CLIENT_VERSION) + "\n" + api);

        findViewById(R.id.about_close).setOnClickListener(v -> finish());
    }
}
