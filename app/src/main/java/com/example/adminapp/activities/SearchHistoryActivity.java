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
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class SearchHistoryActivity extends AppCompatActivity {

    public static final String EXTRA_DEVICE_ID = "extra_device_id";

    private String deviceId = "";
    private String selectedDate = "";
    private boolean onlyBlocked = false;
    private boolean isUpdatingUi = false;

    private TextView tvDateHeader, tvEmpty;
    private ProgressBar progressBar;
    private SwitchMaterial switchSafeSearch;
    private LinearLayout listContainer;

    private DatabaseReference safeSearchRef, historyRef;
    private ValueEventListener safeSearchListener, historyListener;
    private final List<SearchItem> allItems = new ArrayList<>();
    private final Calendar calendar = Calendar.getInstance();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("hh:mm a", Locale.getDefault());

    private static class SearchItem {
        String query, engine;
        boolean blocked;
        long timestamp;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        deviceId = getIntent().getStringExtra(EXTRA_DEVICE_ID);
        if (TextUtils.isEmpty(deviceId)) { finish(); return; }

        selectedDate = dateFormat.format(new Date());
        setContentView(buildUi());

        safeSearchRef = FirebaseDatabase.getInstance().getReference("settings")
                .child(deviceId).child("forceSafeSearch");
        listenSafeSearch();
        loadSearches(selectedDate);
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF1F5F9);

        MaterialToolbar toolbar = new MaterialToolbar(this);
        toolbar.setTitle("🔍 Search & SafeSearch");
        toolbar.setBackgroundColor(0xFF1E293B);
        toolbar.setTitleTextColor(0xFFFFFFFF);
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert);
        toolbar.setNavigationOnClickListener(v -> finish());
        root.addView(toolbar);

        NestedScrollView scroll = new NestedScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(14), dp(14), dp(24));

        // Force SafeSearch Toggle Card
        MaterialCardView cardSafe = makeCard(0xFFFFFFFF, 0xFFE2E8F0);
        LinearLayout rowSafe = new LinearLayout(this);
        rowSafe.setOrientation(LinearLayout.HORIZONTAL);
        rowSafe.setGravity(Gravity.CENTER_VERTICAL);
        rowSafe.setPadding(dp(14), dp(12), dp(14), dp(12));

        LinearLayout safeTxt = new LinearLayout(this);
        safeTxt.setOrientation(LinearLayout.VERTICAL);
        TextView t1 = new TextView(this);
        t1.setText("🛡️ Force SafeSearch & Bad Search Block");
        t1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t1.setTypeface(null, Typeface.BOLD);
        t1.setTextColor(0xFF0F172A);
        safeTxt.addView(t1);
        TextView t2 = new TextView(this);
        t2.setText("Google/Bing SafeSearch চালু ও খারাপ সার্চ সাথে সাথে বন্ধ করবে");
        t2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        t2.setTextColor(0xFF64748B);
        safeTxt.addView(t2);
        rowSafe.addView(safeTxt, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        switchSafeSearch = new SwitchMaterial(this);
        switchSafeSearch.setChecked(true);
        switchSafeSearch.setOnCheckedChangeListener((b, checked) -> {
            if (!isUpdatingUi) {
                safeSearchRef.setValue(checked);
                Toast.makeText(this, checked ? "SafeSearch Enforced!" : "SafeSearch Disabled", Toast.LENGTH_SHORT).show();
            }
        });
        rowSafe.addView(switchSafeSearch);
        cardSafe.addView(rowSafe);
        body.addView(cardSafe);

        // Date & Filter bar
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, dp(6), 0, dp(10));

        tvDateHeader = new TextView(this);
        tvDateHeader.setText("Date: " + selectedDate);
        tvDateHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvDateHeader.setTypeface(null, Typeface.BOLD);
        tvDateHeader.setTextColor(0xFF334155);
        bar.addView(tvDateHeader, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        MaterialButton btnFilter = new MaterialButton(this);
        btnFilter.setText("All");
        btnFilter.setOnClickListener(v -> {
            onlyBlocked = !onlyBlocked;
            btnFilter.setText(onlyBlocked ? "Blocked Only" : "All");
            renderList();
        });
        bar.addView(btnFilter);

        MaterialButton btnDate = new MaterialButton(this);
        btnDate.setText("📅 Date");
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dlp.leftMargin = dp(8);
        btnDate.setOnClickListener(v -> showDatePicker());
        bar.addView(btnDate, dlp);
        body.addView(bar);

        progressBar = new ProgressBar(this);
        body.addView(progressBar);

        tvEmpty = new TextView(this);
        tvEmpty.setText("এই তারিখে কোনো Search History পাওয়া যায়নি।");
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
            loadSearches(selectedDate);
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void listenSafeSearch() {
        safeSearchListener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot s) {
                if (isFinishing() || isDestroyed()) return;
                isUpdatingUi = true;
                Boolean v = s.getValue(Boolean.class);
                switchSafeSearch.setChecked(v == null || v);
                isUpdatingUi = false;
            }
            @Override public void onCancelled(@NonNull DatabaseError e) {}
        };
        safeSearchRef.addValueEventListener(safeSearchListener);
    }

    private void loadSearches(String date) {
        if (historyRef != null && historyListener != null) historyRef.removeEventListener(historyListener);
        progressBar.setVisibility(View.VISIBLE);
        historyRef = FirebaseDatabase.getInstance().getReference("devices")
                .child(deviceId).child("searchHistory").child(date);
        historyListener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (isFinishing() || isDestroyed()) return;
                progressBar.setVisibility(View.GONE);
                allItems.clear();
                for (DataSnapshot c : snapshot.getChildren()) {
                    SearchItem it = new SearchItem();
                    it.query = c.child("query").getValue(String.class);
                    it.engine = c.child("engine").getValue(String.class);
                    it.blocked = Boolean.TRUE.equals(c.child("blocked").getValue(Boolean.class));
                    Long ts = c.child("timestamp").getValue(Long.class);
                    it.timestamp = ts != null ? ts : 0L;
                    if (!TextUtils.isEmpty(it.query)) allItems.add(it);
                }
                Collections.sort(allItems, (a, b) -> Long.compare(b.timestamp, a.timestamp));
                renderList();
            }
            @Override public void onCancelled(@NonNull DatabaseError error) { progressBar.setVisibility(View.GONE); }
        };
        historyRef.addValueEventListener(historyListener);
    }

    private void renderList() {
        listContainer.removeAllViews();
        int shown = 0;
        for (SearchItem it : allItems) {
            if (onlyBlocked && !it.blocked) continue;
            shown++;
            MaterialCardView card = makeCard(it.blocked ? 0xFFFEF2F2 : 0xFFFFFFFF, it.blocked ? 0xFFFCA5A5 : 0xFFE2E8F0);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));

            TextView tvQ = new TextView(this);
            tvQ.setText((it.blocked ? "🚫 " : "🔍 ") + it.query);
            tvQ.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            tvQ.setTypeface(null, Typeface.BOLD);
            tvQ.setTextColor(it.blocked ? 0xFFB91C1C : 0xFF0F172A);
            row.addView(tvQ);

            TextView tvMeta = new TextView(this);
            String timeStr = it.timestamp > 0 ? timeFormat.format(new Date(it.timestamp)) : "";
            tvMeta.setText((!TextUtils.isEmpty(it.engine) ? it.engine : "Search")
                    + (it.blocked ? " • BLOCKED" : " • Allowed") + " • " + timeStr);
            tvMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvMeta.setTextColor(0xFF64748B);
            tvMeta.setPadding(0, dp(3), 0, 0);
            row.addView(tvMeta);

            card.addView(row);
            listContainer.addView(card);
        }
        tvEmpty.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
    }

    private MaterialCardView makeCard(int bg, int stroke) {
        MaterialCardView c = new MaterialCardView(this);
        c.setCardBackgroundColor(bg);
        c.setStrokeColor(stroke);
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

    @Override
    protected void onDestroy() {
        if (safeSearchRef != null && safeSearchListener != null) safeSearchRef.removeEventListener(safeSearchListener);
        if (historyRef != null && historyListener != null) historyRef.removeEventListener(historyListener);
        super.onDestroy();
    }
}
