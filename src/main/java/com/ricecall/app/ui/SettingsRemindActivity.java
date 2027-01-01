package com.ricecall.app.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.ricecall.app.R;
import com.ricecall.app.RiceCallApp;
import com.ricecall.app.model.SessionStore;

public class SettingsRemindActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.settings_remind);

        TextView title = findViewById(R.id.rc_title_bar_title);
        Button left = findViewById(R.id.rc_title_bar_left);
        Button right = findViewById(R.id.rc_title_bar_right);
        if (title != null) title.setText(R.string.settings_remind);
        if (left != null) left.setOnClickListener(v -> finish());
        if (right != null) right.setVisibility(View.INVISIBLE);

        SessionStore s = RiceCallApp.get().session();
        bindSwitch(findViewById(R.id.settings_remind_display_switch), s.isRemindDisplay(), s::setRemindDisplay);
        bindSwitch(findViewById(R.id.settings_remind_sound_switch), s.isRemindSound(), s::setRemindSound);
        bindSwitch(findViewById(R.id.settings_remind_vibrate_switch), s.isRemindVibrate(), s::setRemindVibrate);
        bindSwitch(findViewById(R.id.settings_remind_hide_content_switch), s.isRemindHideContent(), s::setRemindHideContent);
    }

    private interface BoolSetter {
        void set(boolean value);
    }

    private void bindSwitch(View view, boolean initial, BoolSetter setter) {
        if (view == null) return;
        final boolean[] state = new boolean[]{initial};
        updateVisual(view, state[0]);
        view.setOnClickListener(v -> {
            state[0] = !state[0];
            setter.set(state[0]);
            updateVisual(view, state[0]);
        });
    }

    private void updateVisual(View view, boolean on) {
        if (view instanceof FrameLayout) {
            view.setAlpha(on ? 1.0f : 0.45f);
        }
    }
}
