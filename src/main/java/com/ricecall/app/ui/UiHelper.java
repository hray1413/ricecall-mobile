package com.ricecall.app.ui;

import android.app.ProgressDialog;
import android.content.Context;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class UiHelper {
    private static final SimpleDateFormat TIME_FMT = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private static final SimpleDateFormat DATE_TIME_FMT = new SimpleDateFormat("MM/dd HH:mm", Locale.getDefault());

    private UiHelper() {}

    public static void toast(Context ctx, String msg) {
        if (ctx == null || msg == null || msg.isEmpty()) return;
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
    }

    public static ProgressDialog showLoading(Context ctx, String message) {
        ProgressDialog pd = new ProgressDialog(ctx);
        pd.setMessage(message);
        pd.setCancelable(false);
        pd.show();
        return pd;
    }

    public static void dismiss(ProgressDialog pd) {
        if (pd != null && pd.isShowing()) {
            try {
                pd.dismiss();
            } catch (Exception ignored) {
            }
        }
    }

    public static String formatTime(long ms) {
        if (ms <= 0) return "";
        return TIME_FMT.format(new Date(ms));
    }

    public static String formatDateTime(long ms) {
        if (ms <= 0) return "";
        return DATE_TIME_FMT.format(new Date(ms));
    }
}
