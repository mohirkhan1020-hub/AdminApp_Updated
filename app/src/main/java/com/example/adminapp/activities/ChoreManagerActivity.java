package com.example.adminapp.activities;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;

import com.example.adminapp.models.ChoreTask;
import com.example.adminapp.utils.FirebaseHelper;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ChoreManagerActivity extends AppCompatActivity {

    public static final String EXTRA_DEVICE_ID = "extra_device_id";

    private String deviceId = "";
    private FirebaseHelper firebaseHelper;
    private ProgressBar progressBar;
    private LinearLayout tasksContainer;
    private TextView tvEmpty;
    private ValueEventListener tasksListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        deviceId = getIntent().getStringExtra(DashboardActivity.EXTRA_DEVICE_ID);
        if (TextUtils.isEmpty(deviceId)) {
            deviceId = getIntent().getStringExtra(EXTRA_DEVICE_ID);
        }
        if (TextUtils.isEmpty(deviceId)) { finish(); return; }

        firebaseHelper = new FirebaseHelper(this);
        setContentView(buildUi());
        listenToTasks();
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F1F5F9"));

        MaterialToolbar toolbar = new MaterialToolbar(this);
        toolbar.setTitle("📋 Chores & Study Rewards");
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

        MaterialCardView createCard = makeCard(Color.WHITE, Color.parseColor("#CBD5E1"));
        LinearLayout createInner = new LinearLayout(this);
        createInner.setOrientation(LinearLayout.VERTICAL);
        createInner.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView tvHeading = new TextView(this);
        tvHeading.setText("➕ নতুন কাজের বিনিময়ে স্ক্রিন টাইম দিন");
        tvHeading.setTypeface(null, Typeface.BOLD);
        tvHeading.setTextSize(16f);
        tvHeading.setTextColor(Color.parseColor("#0F172A"));
        createInner.addView(tvHeading);

        EditText etTitle = new EditText(this);
        etTitle.setHint("কাজের নাম (যেমন: গণিত হোমওয়ার্ক / বই পড়া)...");
        createInner.addView(etTitle);

        EditText etBonus = new EditText(this);
        etBonus.setHint("বোনাস স্ক্রিন টাইম (মিনিট, যেমন: 30)");
        etBonus.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etBonus.setText("30");
        createInner.addView(etBonus);

        MaterialButton btnAssign = new MaterialButton(this);
        btnAssign.setText("টাস্ক এসাইন করুন (Assign Task)");
        btnAssign.setCornerRadius(dp(12));
        btnAssign.setOnClickListener(v -> {
            String title = etTitle.getText().toString().trim();
            String bonusStr = etBonus.getText().toString().trim();
            if (TextUtils.isEmpty(title)) {
                etTitle.setError("কাজের বিবরণ দিন");
                return;
            }
            int bonus = 30;
            try { bonus = Integer.parseInt(bonusStr); } catch (Exception ignored) {}

            btnAssign.setEnabled(false);
            firebaseHelper.createChoreTask(deviceId, title, bonus, (ok, msg) -> {
                if (isFinishing() || isDestroyed()) return;
                btnAssign.setEnabled(true);
                if (ok) {
                    etTitle.setText("");
                    Toast.makeText(this, "✅ নতুন টাস্ক যুক্ত হয়েছে!", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "ব্যর্থ: " + msg, Toast.LENGTH_SHORT).show();
                }
            });
        });
        createInner.addView(btnAssign);

        createCard.addView(createInner);
        body.addView(createCard);

        TextView tvListHead = new TextView(this);
        tvListHead.setText("চলমান ও সম্পন্ন কাজের তালিকা:");
        tvListHead.setTypeface(null, Typeface.BOLD);
        tvListHead.setPadding(dp(4), dp(16), 0, dp(8));
        tvListHead.setTextColor(Color.parseColor("#334155"));
        body.addView(tvListHead);

        progressBar = new ProgressBar(this);
        body.addView(progressBar);

        tvEmpty = new TextView(this);
        tvEmpty.setText("এখনো কোনো কাজ এসাইন করা হয়নি।");
        tvEmpty.setGravity(Gravity.CENTER);
        tvEmpty.setPadding(0, dp(30), 0, dp(30));
        tvEmpty.setTextColor(Color.parseColor("#64748B"));
        body.addView(tvEmpty);

        tasksContainer = new LinearLayout(this);
        tasksContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(tasksContainer);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private void listenToTasks() {
        tasksListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (isFinishing() || isDestroyed()) return;
                progressBar.setVisibility(View.GONE);
                List<ChoreTask> list = new ArrayList<>();
                for (DataSnapshot c : snapshot.getChildren()) {
                    ChoreTask t = c.getValue(ChoreTask.class);
                    if (t != null) { t.setId(c.getKey()); list.add(t); }
                }
                Collections.sort(list, (a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
                renderTasks(list);
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {
                if (!isFinishing() && !isDestroyed()) progressBar.setVisibility(View.GONE);
            }
        };
        firebaseHelper.listenToChoreTasks(deviceId, tasksListener);
    }

    private void renderTasks(List<ChoreTask> list) {
        tasksContainer.removeAllViews();
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);

        for (ChoreTask t : list) {
            MaterialCardView card = makeCard(Color.WHITE, Color.parseColor("#E2E8F0"));
            LinearLayout inner = new LinearLayout(this);
            inner.setOrientation(LinearLayout.VERTICAL);
            inner.setPadding(dp(14), dp(14), dp(14), dp(14));

            TextView tvT = new TextView(this);
            tvT.setText("📝 " + t.getTitle());
            tvT.setTypeface(null, Typeface.BOLD);
            tvT.setTextSize(16f);
            tvT.setTextColor(Color.parseColor("#0F172A"));
            inner.addView(tvT);

            TextView tvR = new TextView(this);
            tvR.setText("🎁 রিওয়ার্ড: +" + t.getRewardMinutes() + " মিনিট বোনাস");
            tvR.setTextColor(Color.parseColor("#2563EB"));
            tvR.setTextSize(13f);
            tvR.setPadding(0, dp(2), 0, dp(6));
            inner.addView(tvR);

            String st = t.getStatus();
            if ("SUBMITTED".equals(st)) {
                TextView tvStatus = new TextView(this);
                tvStatus.setText("🔔 শিশু কাজ শেষ করে অনুমোদনের অনুরোধ পাঠিয়েছে!");
                tvStatus.setTextColor(Color.parseColor("#D97706"));
                tvStatus.setTypeface(null, Typeface.BOLD);
                tvStatus.setPadding(0, 0, 0, dp(6));
                inner.addView(tvStatus);

                LinearLayout btnRow = new LinearLayout(this);
                btnRow.setOrientation(LinearLayout.HORIZONTAL);

                MaterialButton btnApprove = new MaterialButton(this);
                btnApprove.setText("✅ Approve (+" + t.getRewardMinutes() + "m)");
                btnApprove.setBackgroundColor(Color.parseColor("#059669"));
                btnApprove.setOnClickListener(v ->
                        firebaseHelper.updateChoreTaskStatus(deviceId, t.getId(), "APPROVED", t.getRewardMinutes(), (ok, m) -> {
                            if (!isFinishing() && !isDestroyed()) {
                                Toast.makeText(this, "অনুমোদিত! শিশুর ফোনে +" + t.getRewardMinutes() + " মি. যোগ হয়েছে।", Toast.LENGTH_LONG).show();
                            }
                        }));

                MaterialButton btnReject = new MaterialButton(this);
                btnReject.setText("❌ Reject");
                btnReject.setBackgroundColor(Color.parseColor("#DC2626"));
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                rlp.leftMargin = dp(8);
                btnReject.setOnClickListener(v ->
                        firebaseHelper.updateChoreTaskStatus(deviceId, t.getId(), "REJECTED", 0, (ok, m) -> {
                            if (!isFinishing() && !isDestroyed()) {
                                Toast.makeText(this, "টাস্কটি রিজেক্ট করা হয়েছে।", Toast.LENGTH_SHORT).show();
                            }
                        }));

                btnRow.addView(btnApprove, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                btnRow.addView(btnReject, rlp);
                inner.addView(btnRow);
            } else if ("APPROVED".equals(st)) {
                TextView tvAppr = new TextView(this);
                tvAppr.setText("✅ অনুমোদিত (+" + t.getRewardMinutes() + "m দেওয়া হয়েছে)");
                tvAppr.setTextColor(Color.parseColor("#059669"));
                tvAppr.setTypeface(null, Typeface.BOLD);
                inner.addView(tvAppr);
            } else if ("REJECTED".equals(st)) {
                TextView tvRej = new TextView(this);
                tvRej.setText("❌ অনুমোদন হয়নি (শিশু পুনরায় জমা দিতে পারবে)");
                tvRej.setTextColor(Color.parseColor("#DC2626"));
                tvRej.setTypeface(null, Typeface.BOLD);
                inner.addView(tvRej);
            } else {
                TextView tvPend = new TextView(this);
                tvPend.setText("⏳ শিশু এখনো কাজ সম্পন্ন করেনি (চলমান)");
                tvPend.setTextColor(Color.parseColor("#64748B"));
                inner.addView(tvPend);
            }

            card.addView(inner);
            tasksContainer.addView(card);
        }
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
        lp.bottomMargin = dp(10);
        c.setLayoutParams(lp);
        return c;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override
    protected void onDestroy() {
        if (tasksListener != null) firebaseHelper.removeChoreTasksListener(deviceId, tasksListener);
        super.onDestroy();
    }
}