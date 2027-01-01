package com.ricecall.app.ui;

import android.app.Activity;
import android.os.Bundle;
import android.widget.ImageView;

import com.ricecall.app.R;
import com.ricecall.app.RiceCallApp;

public class ImageDisplayerActivity extends Activity {
    public static final String EXTRA_IMAGE_URL = "image_url";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.image_displayer);

        findViewById(R.id.image_displayer_left).setOnClickListener(v -> finish());
        ImageView img = findViewById(R.id.image_displayer_src);
        String url = getIntent().getStringExtra(EXTRA_IMAGE_URL);
        RiceCallApp.get().images().load(img, url, R.drawable.ic_launcher);
    }
}
