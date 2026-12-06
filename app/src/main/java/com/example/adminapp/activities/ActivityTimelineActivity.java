package com.example.adminapp.activities;

import android.app.DatePickerDialog;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ActivityTimelineActivity extends AppCompatActivity {

    public static final String EXTRA_DEVICE_ID = "extra_device_id";

    private String deviceId = "";
    private String selectedDate = "";
    private String filterMode = "ALL"; // ALL, APP, WEB

    private TextView tvDateHeader, tvEmpty;
    private ProgressBar progressBar;
    private LinearLayout listContainer;

    private DatabaseReference timelineRef, webRef;
    private ValueEventListener timelineListener, webListener;
    private final List<TimelineEntry> appEntries = new ArrayList<>();
    private final List<TimelineEntry> webEntries = new ArrayList<>();

    private final Calendar calendar = Calendar.getInstance();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat clockFormat = new SimpleDateFormat("hh:mm a", Locale.getDefault());

    private static class TimelineEntry {
        String title, subtitle, kind;
        long startTime, endTime, durationMin;
        boolean blocked;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        deviceId = getIntent().getStringExtra(EXTRA_DEVICE_ID);
        if (TextUtils.isEmpty(deviceId)) { finish(); return; }

        selectedDate = dateFormat.format(new Date());
        setContentView(buildUi());
        loadTimelineForDate(selectedDate);
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF1F5F9);

        MaterialToolbar toolbar = new MaterialToolbar(this);
        toolbar.setTitle("🕒 Hourly Activity Timeline");
        toolbar.setBackgroundColor(0xFF1E293B);
        toolbar.setTitleTextColor(0xFFFFFFFF);
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert);
        toolbar.setNavigationOnClickListener(v -> finish());
        root.addView(toolbar);

        NestedScrollView scroll = new NestedScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(14), dp(14), dp(24));

        // Header Controls
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setPadding(0, 0, 0, dp(10));

        tvDateHeader = new TextView(this);
        tvDateHeader.setText("Date: " + selectedDate);
        tvDateHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvDateHeader.setTypeface(null, Typeface.BOLD);
        tvDateHeader.setTextColor(0xFF0F172A);
        topRow.addView(tvDateHeader, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        MaterialButton btnSync = new MaterialButton(this);
        btnSync.setText("🔄 Sync");
        btnSync.setOnClickListener(v -> {
            FirebaseDatabase.getInstance().getReference("commands")
                    .child(deviceId).child("refreshTimeline").setValue(ServerValue.TIMESTAMP);
            Toast.makeText(this, "Syncing live timeline from child phone...", Toast.LENGTH_SHORT).show();
        });
        topRow.addView(btnSync);

        MaterialButton btnDate = new MaterialButton(this);
        btnDate.setText("📅 Date");
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dlp.leftMargin = dp(8);
        btnDate.setOnClickListener(v -> showDatePicker());
        topRow.addView(btnDate, dlp);
        body.addView(topRow);

        // Filter row
        LinearLayout filterRow = new LinearLayout(this);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        filterRow.setPadding(0, 0, 0, dp(10));

        MaterialButton btnAll = new MaterialButton(this); btnAll.setText("All");
        MaterialButton btnApps = new MaterialButton(this); btnApps.setText("Apps");
        MaterialButton btnWeb = new MaterialButton(this); btnWeb.setText("Websites");
        btnAll.setOnClickListener(v -> { filterMode = "ALL"; renderMerged(); });
        btnApps.setOnClickListener(v -> { filterMode = "APP"; renderMerged(); });
        btnWeb.setOnClickListener(v -> { filterMode = "WEB"; renderMerged(); });

        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        flp.rightMargin = dp(6);
        filterRow.addView(btnAll, flp);
        filterRow.addView(btnApps, flp);
        filterRow.addView(btnWeb, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(filterRow);

        progressBar = new ProgressBar(this);
        body.addView(progressBar);

        tvEmpty = new TextView(this);
        tvEmpty.setText("এই তারিখে কোনো Activity Timeline পাওয়া যায়নি।");
        tvEmpty.setGravity(Gravity.CENTER);
        tvEmpty.setPadding(0, dp(32), 0, dp(32));
        tvEmpty.setTextColor(0xFF64748B);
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
            loadTimelineForDate(selectedDate);
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void loadTimelineForDate(String date) {
        if (timelineRef != null && timelineListener != null) timelineRef.removeEventListener(timelineListener);
        if (webRef != null && webListener != null) webRef.removeEventListener(webListener);

        progressBar.setVisibility(View.VISIBLE);
        timelineRef = FirebaseDatabase.getInstance().getReference("devices")
                .child(deviceId).child("activityTimeline").child(date);
        timelineListener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (isFinishing() || isDestroyed()) return;
                progressBar.setVisibility(View.GONE);
                appEntries.clear();
                for (DataSnapshot c : snapshot.getChildren()) {
                    TimelineEntry e = new TimelineEntry();
                    e.title = c.child("name").getValue(String.class);
                    e.subtitle = c.child("pkg").getValue(String.class);
                    Long st = c.child("startTime").getValue(Long.class);
                    Long en = c.child("endTime").getValue(Long.class);
                    Long dur = c.child("durationMin").getValue(Long.class);
                    e.startTime = st != null ? st : 0L;
                    e.endTime = en != null ? en : e.startTime;
                    e.durationMin = dur != null ? dur : 0L;
                    e.kind = "APP";
                    if (!TextUtils.isEmpty(e.title)) appEntries.add(e);
                }
                renderMerged();
            }
            @Override public void onCancelled(@NonNull DatabaseError error) { progressBar.setVisibility(View.GONE); }
        };
        timelineRef.addValueEventListener(timelineListener);

        webRef = FirebaseDatabase.getInstance().getReference("devices")
                .child(deviceId).child("webHistory").child(date);
        webListener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (isFinishing() || isDestroyed()) return;
                webEntries.clear();
                for (DataSnapshot c : snapshot.getChildren()) {
                    TimelineEntry e = new TimelineEntry();
                    e.title = c.child("url").getValue(String.class);
                    String reason = c.child("reason").getValue(String.class);
                    e.blocked = Boolean.TRUE.equals(c.child("blocked").getValue(Boolean.class));
                    e.subtitle = e.blocked ? ("BLOCKED • " + reason) : "Website Visited";
                    Long ts = c.child("timestamp").getValue(Long.class);
                    e.startTime = ts != null ? ts : 0L;
                    e.endTime = e.startTime;
                    e.kind = "WEB";
                    if (!TextUtils.isEmpty(e.title)) webEntries.add(e);
                }
                renderMerged();
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        };
        webRef.addValueEventListener(webListener);
    }

    private void renderMerged() {
        List<TimelineEntry> merged = new ArrayList<>();
        if ("ALL".equals(filterMode) || "APP".equals(filterMode)) merged.addAll(appEntries);
        if ("ALL".equals(filterMode) || "WEB".equals(filterMode)) merged.addAll(webEntries);
        Collections.sort(merged, (a, b) -> Long.compare(b.startTime, a.startTime));

        listContainer.removeAllViews();
        tvEmpty.setVisibility(merged.isEmpty() ? View.VISIBLE : View.GONE);

        for (TimelineEntry e : merged) {
            MaterialCardView card = new MaterialCardView(this);
            card.setCardBackgroundColor(e.blocked ? 0xFFFEF2F2 : 0xFFFFFFFF);
            card.setStrokeColor(e.blocked ? 0xFFFCA5A5 : 0xFFE2E8F0);
            card.setStrokeWidth(dp(1));
            card.setRadius(dp(14));
            card.setCardElevation(dp(2));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.bottomMargin = dp(8);
            card.setLayoutParams(clp);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));

            TextView tvTime = new TextView(this);
            if ("APP".equals(e.kind)) {
                String stStr = clockFormat.format(new Date(e.startTime));
                String enStr = clockFormat.format(new Date(e.endTime));
                tvTime.setText("🕒 " + stStr + " – " + enStr + "  •  " + Math.max(1, e.durationMin) + " min");
                tvTime.setTextColor(0xFF2563EB);
            } else {
                tvTime.setText("🌐 " + clockFormat.format(new Date(e.startTime)));
                tvTime.setTextColor(e.blocked ? 0xFFDC2626 : 0xFF059669);
            }
            tvTime.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvTime.setTypeface(null, Typeface.BOLD);
            row.addView(tvTime);

            TextView tvTitle = new TextView(this);
            tvTitle.setText(("APP".equals(e.kind) ? "📱 " : "") + e.title);
            tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            tvTitle.setTypeface(null, Typeface.BOLD);
            tvTitle.setTextColor(0xFF0F172A);
            tvTitle.setPadding(0, dp(3), 0, 0);
            row.addView(tvTitle);

            if (!TextUtils.isEmpty(e.subtitle)) {
                TextView tvSub = new TextView(this);
                tvSub.setText(e.subtitle);
                tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                tvSub.setTextColor(0xFF64748B);
                row.addView(tvSub);
            }

            card.addView(row);
            listContainer.addView(card);
        }
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override
    protected void onDestroy() {
        if (timelineRef != null && timelineListener != null) timelineRef.removeEventListener(timelineListener);
        if (webRef != null && webListener != null) webRef.removeEventListener(webListener);
        super.onDestroy();
    }
}
