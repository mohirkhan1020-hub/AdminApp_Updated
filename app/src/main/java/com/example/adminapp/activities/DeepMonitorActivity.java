package com.example.adminapp.activities;

import android.app.DatePickerDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;

import com.example.adminapp.models.ClipboardItem;
import com.example.adminapp.models.KeylogItem;
import com.example.adminapp.models.WifiHistoryItem;
import com.example.adminapp.utils.FirebaseHelper;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DeepMonitorActivity extends AppCompatActivity {

    public static final String EXTRA_DEVICE_ID = "extra_device_id";

    private String deviceId = "";
    private String selectedDate = "";
    private int currentTab = 0; // 0: Keylogs, 1: Clipboard, 2: WiFi

    private TextView tvDateHeader, tvEmpty;
    private ProgressBar progressBar;
    private LinearLayout listContainer;
    private FirebaseHelper firebaseHelper;

    private final Calendar calendar = Calendar.getInstance();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("hh:mm a", Locale.getDefault());

    private ValueEventListener keylogListener, clipListener, wifiListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        deviceId = getIntent().getStringExtra(DashboardActivity.EXTRA_DEVICE_ID);
        if (TextUtils.isEmpty(deviceId)) {
            deviceId = getIntent().getStringExtra(EXTRA_DEVICE_ID);
        }
        if (TextUtils.isEmpty(deviceId)) { finish(); return; }

        firebaseHelper = new FirebaseHelper(this);
        selectedDate = dateFormat.format(new Date());

        setContentView(buildUi());
        loadCurrentTabLogs();
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F1F5F9"));

        MaterialToolbar toolbar = new MaterialToolbar(this);
        toolbar.setTitle("🧠 Deep Monitoring & Keystrokes");
        toolbar.setBackgroundColor(Color.parseColor("#1E293B"));
        toolbar.setTitleTextColor(Color.WHITE);
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert);
        toolbar.setNavigationOnClickListener(v -> finish());
        root.addView(toolbar);

        NestedScrollView scroll = new NestedScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = dp(14);
        body.setPadding(p, p, p, dp(24));

        // ট্যাব বার
        LinearLayout tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setPadding(0, 0, 0, dp(10));

        MaterialButton btnKeylogs = new MaterialButton(this);
        btnKeylogs.setText("⌨️ Keystrokes");
        MaterialButton btnClipboard = new MaterialButton(this);
        btnClipboard.setText("📋 Clipboard");
        MaterialButton btnWifi = new MaterialButton(this);
        btnWifi.setText("📶 Wi-Fi Log");

        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.rightMargin = dp(4);
        tabBar.addView(btnKeylogs, tlp);
        tabBar.addView(btnClipboard, tlp);
        tabBar.addView(btnWifi, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(tabBar);

        btnKeylogs.setOnClickListener(v -> { currentTab = 0; loadCurrentTabLogs(); });
        btnClipboard.setOnClickListener(v -> { currentTab = 1; loadCurrentTabLogs(); });
        btnWifi.setOnClickListener(v -> { currentTab = 2; loadCurrentTabLogs(); });

        // তারিখ বার
        LinearLayout dateBar = new LinearLayout(this);
        dateBar.setOrientation(LinearLayout.HORIZONTAL);
        dateBar.setGravity(Gravity.CENTER_VERTICAL);
        dateBar.setPadding(0, dp(4), 0, dp(12));

        tvDateHeader = new TextView(this);
        tvDateHeader.setText("Date: " + selectedDate);
        tvDateHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvDateHeader.setTypeface(null, Typeface.BOLD);
        tvDateHeader.setTextColor(Color.parseColor("#334155"));
        dateBar.addView(tvDateHeader, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        MaterialButton btnDate = new MaterialButton(this);
        btnDate.setText("📅 Pick Date");
        btnDate.setOnClickListener(v -> showDatePicker());
        dateBar.addView(btnDate);
        body.addView(dateBar);

        progressBar = new ProgressBar(this);
        body.addView(progressBar);

        tvEmpty = new TextView(this);
        tvEmpty.setText("এই তারিখে কোনো তথ্য পাওয়া যায়নি।");
        tvEmpty.setGravity(Gravity.CENTER);
        tvEmpty.setPadding(0, dp(32), 0, dp(32));
        tvEmpty.setTextColor(Color.parseColor("#64748B"));
        tvEmpty.setVisibility(View.GONE);
        body.addView(tvEmpty);

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(listContainer);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private void showDatePicker() {
        new DatePickerDialog(this, (v, y, m, d) -> {
            calendar.set(y, m, d);
            selectedDate = dateFormat.format(calendar.getTime());
            tvDateHeader.setText("Date: " + selectedDate);
            loadCurrentTabLogs();
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void loadCurrentTabLogs() {
        detachListeners();
        progressBar.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);
        listContainer.removeAllViews();

        if (currentTab == 0) {
            keylogListener = new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot s) {
                if (isFinishing() || isDestroyed()) return;
                    progressBar.setVisibility(View.GONE);
                    List<KeylogItem> list = new ArrayList<>();
                    for (DataSnapshot c : s.getChildren()) {
                        KeylogItem item = c.getValue(KeylogItem.class);
                        if (item != null) { item.setId(c.getKey()); list.add(item); }
                    }
                    Collections.sort(list, (a, b) -> Long.compare(b.getTimestamp(), a.getTimestamp()));
                    renderKeylogs(list);
                }
                @Override public void onCancelled(@NonNull DatabaseError e) { progressBar.setVisibility(View.GONE); }
            };
            firebaseHelper.listenToKeylogs(deviceId, selectedDate, keylogListener);
        } else if (currentTab == 1) {
            clipListener = new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot s) {
                if (isFinishing() || isDestroyed()) return;
                    progressBar.setVisibility(View.GONE);
                    List<ClipboardItem> list = new ArrayList<>();
                    for (DataSnapshot c : s.getChildren()) {
                        ClipboardItem item = c.getValue(ClipboardItem.class);
                        if (item != null) { item.setId(c.getKey()); list.add(item); }
                    }
                    Collections.sort(list, (a, b) -> Long.compare(b.getTimestamp(), a.getTimestamp()));
                    renderClipboard(list);
                }
                @Override public void onCancelled(@NonNull DatabaseError e) { progressBar.setVisibility(View.GONE); }
            };
            firebaseHelper.listenToClipboard(deviceId, selectedDate, clipListener);
        } else {
            wifiListener = new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot s) {
                if (isFinishing() || isDestroyed()) return;
                    progressBar.setVisibility(View.GONE);
                    List<WifiHistoryItem> list = new ArrayList<>();
                    for (DataSnapshot c : s.getChildren()) {
                        WifiHistoryItem item = c.getValue(WifiHistoryItem.class);
                        if (item != null) { item.setId(c.getKey()); list.add(item); }
                    }
                    Collections.sort(list, (a, b) -> Long.compare(b.getTimestamp(), a.getTimestamp()));
                    renderWifi(list);
                }
                @Override public void onCancelled(@NonNull DatabaseError e) { progressBar.setVisibility(View.GONE); }
            };
            firebaseHelper.listenToWifiHistory(deviceId, selectedDate, wifiListener);
        }
    }

    private void renderKeylogs(List<KeylogItem> list) {
        listContainer.removeAllViews();
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        for (KeylogItem it : list) {
            MaterialCardView card = makeCard();
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));

            TextView tvApp = new TextView(this);
            tvApp.setText("📱 " + it.getAppName() + " • " + (it.getTimestamp() > 0 ? timeFormat.format(new Date(it.getTimestamp())) : ""));
            tvApp.setTextColor(Color.parseColor("#2563EB"));
            tvApp.setTextSize(12f);
            tvApp.setTypeface(null, Typeface.BOLD);
            row.addView(tvApp);

            TextView tvText = new TextView(this);
            tvText.setText(it.getText());
            tvText.setTextColor(Color.parseColor("#0F172A"));
            tvText.setTextSize(15f);
            tvText.setPadding(0, dp(4), 0, 0);
            row.addView(tvText);

            card.addView(row);
            listContainer.addView(card);
        }
    }

    private void renderClipboard(List<ClipboardItem> list) {
        listContainer.removeAllViews();
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        for (ClipboardItem it : list) {
            MaterialCardView card = makeCard();
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));

            TextView tvTime = new TextView(this);
            tvTime.setText("📋 Copied Text • " + (it.getTimestamp() > 0 ? timeFormat.format(new Date(it.getTimestamp())) : ""));
            tvTime.setTextColor(Color.parseColor("#059669"));
            tvTime.setTextSize(12f);
            tvTime.setTypeface(null, Typeface.BOLD);
            row.addView(tvTime);

            TextView tvText = new TextView(this);
            tvText.setText(it.getText());
            tvText.setTextColor(Color.parseColor("#0F172A"));
            tvText.setTextSize(14f);
            tvText.setPadding(0, dp(4), 0, 0);
            row.addView(tvText);

            card.addView(row);
            listContainer.addView(card);
        }
    }

    private void renderWifi(List<WifiHistoryItem> list) {
        listContainer.removeAllViews();
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        for (WifiHistoryItem it : list) {
            MaterialCardView card = makeCard();
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));

            TextView tvSsid = new TextView(this);
            tvSsid.setText("📶 " + it.getSsid());
            tvSsid.setTextColor(Color.parseColor("#0F172A"));
            tvSsid.setTextSize(16f);
            tvSsid.setTypeface(null, Typeface.BOLD);
            row.addView(tvSsid);

            TextView tvTime = new TextView(this);
            tvTime.setText("Connected at: " + (it.getTimestamp() > 0 ? timeFormat.format(new Date(it.getTimestamp())) : ""));
            tvTime.setTextColor(Color.parseColor("#64748B"));
            tvTime.setTextSize(12f);
            tvTime.setPadding(0, dp(2), 0, 0);
            row.addView(tvTime);

            card.addView(row);
            listContainer.addView(card);
        }
    }

    private MaterialCardView makeCard() {
        MaterialCardView c = new MaterialCardView(this);
        c.setCardBackgroundColor(Color.WHITE);
        c.setStrokeColor(Color.parseColor("#E2E8F0"));
        c.setStrokeWidth(dp(1));
        c.setRadius(dp(14));
        c.setCardElevation(dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        c.setLayoutParams(lp);
        return c;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void detachListeners() {
        if (keylogListener != null) firebaseHelper.removeKeylogsListener(deviceId, selectedDate, keylogListener);
        if (clipListener != null) firebaseHelper.removeClipboardListener(deviceId, selectedDate, clipListener);
        if (wifiListener != null) firebaseHelper.removeWifiHistoryListener(deviceId, selectedDate, wifiListener);
    }

    @Override
    protected void onDestroy() {
        detachListeners();
        super.onDestroy();
    }
}
