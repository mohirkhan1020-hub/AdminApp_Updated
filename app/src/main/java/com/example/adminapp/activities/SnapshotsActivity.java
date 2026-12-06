package com.example.adminapp.activities;

import android.app.Dialog;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.ImageView;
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
import com.google.firebase.database.ValueEventListener;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SnapshotsActivity extends AppCompatActivity {

    public static final String EXTRA_DEVICE_ID = "extra_device_id";

    private String deviceId = "";
    private TextView tvStatus, tvEmpty;
    private ProgressBar progressBar;
    private LinearLayout galleryContainer;

    private DatabaseReference snapshotsRef, statusRef, cmdRef;
    private ValueEventListener snapshotsListener, statusListener;
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.getDefault());

    private static class SnapItem {
        String id, type, data;
        long timestamp;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        deviceId = getIntent().getStringExtra(EXTRA_DEVICE_ID);
        if (TextUtils.isEmpty(deviceId)) { finish(); return; }

        cmdRef = FirebaseDatabase.getInstance().getReference("commands").child(deviceId).child("snapshot");
        snapshotsRef = FirebaseDatabase.getInstance().getReference("devices").child(deviceId).child("snapshots");
        statusRef = FirebaseDatabase.getInstance().getReference("devices").child(deviceId)
                .child("liveStream").child("snapshot_status");

        setContentView(buildUi());
        listenStatus();
        listenSnapshots();
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF1F5F9);

        MaterialToolbar toolbar = new MaterialToolbar(this);
        toolbar.setTitle("📸 Instant Low-Data Snapshot");
        toolbar.setBackgroundColor(0xFF1E293B);
        toolbar.setTitleTextColor(0xFFFFFFFF);
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert);
        toolbar.setNavigationOnClickListener(v -> finish());
        root.addView(toolbar);

        NestedScrollView scroll = new NestedScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(14), dp(14), dp(24));

        MaterialCardView ctrlCard = makeCard(0xFFFFFFFF, 0xFFE2E8F0);
        LinearLayout ctrlInner = new LinearLayout(this);
        ctrlInner.setOrientation(LinearLayout.VERTICAL);
        ctrlInner.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView tvInfo = new TextView(this);
        tvInfo.setText("লাইভ স্ট্রিম না চালিয়ে কম ডাটায় শিশুর ফোনের তাৎক্ষণিক ১টি স্ক্রিনশট বা ক্যামেরার ছবি নিন:");
        tvInfo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvInfo.setTextColor(0xFF475569);
        tvInfo.setPadding(0, 0, 0, dp(10));
        ctrlInner.addView(tvInfo);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        MaterialButton btnScreen = new MaterialButton(this);
        btnScreen.setText("📱 Screen");
        btnScreen.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnScreen.setOnClickListener(v -> requestSnapshot("SCREEN"));

        MaterialButton btnBack = new MaterialButton(this);
        btnBack.setText("📷 Back Cam");
        btnBack.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnBack.setOnClickListener(v -> requestSnapshot("CAMERA_BACK"));

        MaterialButton btnFront = new MaterialButton(this);
        btnFront.setText("🤳 Front Cam");
        btnFront.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnFront.setOnClickListener(v -> requestSnapshot("CAMERA_FRONT"));

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        blp.rightMargin = dp(6);
        btnRow.addView(btnScreen, blp);
        btnRow.addView(btnBack, blp);
        btnRow.addView(btnFront, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        ctrlInner.addView(btnRow);

        tvStatus = new TextView(this);
        tvStatus.setText("Ready • Low-Data Mode");
        tvStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvStatus.setTextColor(0xFF2563EB);
        tvStatus.setPadding(0, dp(8), 0, 0);
        ctrlInner.addView(tvStatus);

        ctrlCard.addView(ctrlInner);
        body.addView(ctrlCard);

        progressBar = new ProgressBar(this);
        progressBar.setVisibility(View.GONE);
        body.addView(progressBar);

        tvEmpty = new TextView(this);
        tvEmpty.setText("এখনো কোনো Snapshot নেওয়া হয়নি।");
        tvEmpty.setGravity(Gravity.CENTER);
        tvEmpty.setPadding(0, dp(30), 0, dp(30));
        tvEmpty.setTextColor(0xFF64748B);
        body.addView(tvEmpty);

        galleryContainer = new LinearLayout(this);
        galleryContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(galleryContainer);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private void requestSnapshot(String type) {
        progressBar.setVisibility(View.VISIBLE);
        tvStatus.setText("Requesting silent " + type + " snapshot...");
        Map<String, Object> cmd = new HashMap<>();
        cmd.put("type", type);
        cmd.put("reqId", System.currentTimeMillis());
        cmdRef.setValue(cmd);
    }

    private void listenStatus() {
        statusListener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot s) {
                if (!s.exists() || isFinishing() || isDestroyed()) return;
                String st = s.child("status").getValue(String.class);
                String info = s.child("info").getValue(String.class);
                if (!TextUtils.isEmpty(st)) {
                    tvStatus.setText(st + (!TextUtils.isEmpty(info) ? " • " + info : ""));
                    if ("READY".equalsIgnoreCase(st) || "ERROR".equalsIgnoreCase(st)) {
                        progressBar.setVisibility(View.GONE);
                    }
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError e) {}
        };
        statusRef.addValueEventListener(statusListener);
    }

    private void listenSnapshots() {
        snapshotsListener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (isFinishing() || isDestroyed()) return;
                progressBar.setVisibility(View.GONE);
                List<SnapItem> list = new ArrayList<>();
                for (DataSnapshot c : snapshot.getChildren()) {
                    SnapItem it = new SnapItem();
                    it.id = c.getKey();
                    it.type = c.child("type").getValue(String.class);
                    it.data = c.child("data").getValue(String.class);
                    Long ts = c.child("timestamp").getValue(Long.class);
                    it.timestamp = ts != null ? ts : 0L;
                    if (!TextUtils.isEmpty(it.data)) list.add(it);
                }
                Collections.sort(list, (a, b) -> Long.compare(b.timestamp, a.timestamp));
                renderGallery(list);
            }
            @Override public void onCancelled(@NonNull DatabaseError e) {}
        };
        snapshotsRef.addValueEventListener(snapshotsListener);
    }

    private void renderGallery(List<SnapItem> list) {
        galleryContainer.removeAllViews();
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        for (SnapItem item : list) {
            Bitmap bmp = null;
            try {
                byte[] b = Base64.decode(item.data, Base64.DEFAULT);
                bmp = BitmapFactory.decodeByteArray(b, 0, b.length);
            } catch (Exception ignored) {}
            if (bmp == null) continue;
            final Bitmap finalBmp = bmp;

            MaterialCardView card = makeCard(0xFFFFFFFF, 0xFFE2E8F0);
            LinearLayout inner = new LinearLayout(this);
            inner.setOrientation(LinearLayout.VERTICAL);
            inner.setPadding(dp(12), dp(12), dp(12), dp(12));

            TextView tvHead = new TextView(this);
            tvHead.setText("📸 " + (item.type != null ? item.type : "SNAPSHOT") + " • "
                    + (item.timestamp > 0 ? timeFormat.format(new Date(item.timestamp)) : ""));
            tvHead.setTypeface(null, Typeface.BOLD);
            tvHead.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tvHead.setTextColor(0xFF0F172A);
            tvHead.setPadding(0, 0, 0, dp(8));
            inner.addView(tvHead);

            ImageView iv = new ImageView(this);
            iv.setImageBitmap(finalBmp);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setAdjustViewBounds(true);
            iv.setMaxHeight(dp(260));
            iv.setOnClickListener(v -> showFullScreen(finalBmp));
            inner.addView(iv);

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setPadding(0, dp(8), 0, 0);

            MaterialButton btnSave = new MaterialButton(this);
            btnSave.setText("💾 Save");
            btnSave.setOnClickListener(v -> saveToGallery(finalBmp));
            actions.addView(btnSave, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            MaterialButton btnDel = new MaterialButton(this);
            btnDel.setText("🗑️ Delete");
            btnDel.setBackgroundColor(0xFFDC2626);
            LinearLayout.LayoutParams delLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            delLp.leftMargin = dp(8);
            btnDel.setOnClickListener(v -> {
                if (item.id != null) snapshotsRef.child(item.id).removeValue();
            });
            actions.addView(btnDel, delLp);

            inner.addView(actions);
            card.addView(inner);
            galleryContainer.addView(card);
        }
    }

    private void showFullScreen(Bitmap bmp) {
        if (bmp == null || bmp.isRecycled()) return;
        Dialog d = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImageBitmap(bmp);
        iv.setBackgroundColor(0xFF000000);
        iv.setOnClickListener(v -> d.dismiss());
        d.setContentView(iv);
        d.show();
    }

    private void saveToGallery(Bitmap bmp) {
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, "ChildSnap_" + System.currentTimeMillis() + ".jpg");
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AdminGuard");
            }
            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri != null) {
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os != null) {
                        bmp.compress(Bitmap.CompressFormat.JPEG, 92, os);
                        Toast.makeText(this, "Saved to Pictures/AdminGuard", Toast.LENGTH_SHORT).show();
                    }
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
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
        if (snapshotsRef != null && snapshotsListener != null) snapshotsRef.removeEventListener(snapshotsListener);
        if (statusRef != null && statusListener != null) statusRef.removeEventListener(statusListener);
        super.onDestroy();
    }
}
