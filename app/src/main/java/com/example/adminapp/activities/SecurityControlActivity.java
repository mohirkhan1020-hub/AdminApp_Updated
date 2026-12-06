package com.example.adminapp.activities;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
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

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public class SecurityControlActivity extends AppCompatActivity {

    public static final String EXTRA_DEVICE_ID = "extra_device_id";
    public static final String EXTRA_DEVICE_NAME = "extra_device_name";

    private String deviceId = "";
    private String deviceName = "Child Device";
    private boolean isUpdatingUi = false;

    private DatabaseReference antiTamperRef;
    private DatabaseReference commandsRef;
    private ValueEventListener tamperListener;

    private final Map<String, SwitchMaterial> switchMap = new LinkedHashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        deviceId = getIntent().getStringExtra(EXTRA_DEVICE_ID);
        String name = getIntent().getStringExtra(EXTRA_DEVICE_NAME);
        if (!TextUtils.isEmpty(name)) deviceName = name;

        if (TextUtils.isEmpty(deviceId)) {
            finish();
            return;
        }

        antiTamperRef = FirebaseDatabase.getInstance().getReference("settings")
                .child(deviceId).child("antiTamper");
        commandsRef = FirebaseDatabase.getInstance().getReference("commands")
                .child(deviceId);

        setContentView(buildProUi());
        listenToAntiTamper();
    }

    private View buildProUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF1F5F9);

        MaterialToolbar toolbar = new MaterialToolbar(this);
        toolbar.setTitle("Anti-Tamper & Security");
        toolbar.setSubtitle(deviceName);
        toolbar.setBackgroundColor(0xFF1E293B);
        toolbar.setTitleTextColor(0xFFFFFFFF);
        toolbar.setSubtitleTextColor(0xFFCBD5E1);
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert);
        toolbar.setNavigationOnClickListener(v -> finish());
        root.addView(toolbar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        NestedScrollView scroll = new NestedScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int p = dp(16);
        content.setPadding(p, p, p, dp(28));

        // Top Summary Banner
        MaterialCardView banner = createCard(0xFFEFF6FF, 0xFFBFDBFE);
        LinearLayout bannerInner = new LinearLayout(this);
        bannerInner.setOrientation(LinearLayout.VERTICAL);
        bannerInner.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView tvBannerTitle = new TextView(this);
        tvBannerTitle.setText("🛡️ Full Tamper & Alert Control");
        tvBannerTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvBannerTitle.setTypeface(null, Typeface.BOLD);
        tvBannerTitle.setTextColor(0xFF1E3A8A);
        bannerInner.addView(tvBannerTitle);

        TextView tvBannerSub = new TextView(this);
        tvBannerSub.setText("প্রতিটি সুরক্ষা ও অ্যালার্ট আপনার পছন্দমতো এখান থেকে ON বা OFF করতে পারবেন।");
        tvBannerSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvBannerSub.setTextColor(0xFF334155);
        tvBannerSub.setPadding(0, dp(4), 0, dp(10));
        bannerInner.addView(tvBannerSub);

        MaterialButton btnEnableAll = new MaterialButton(this);
        btnEnableAll.setText("✅ Enable All Recommended Security");
        btnEnableAll.setCornerRadius(dp(12));
        btnEnableAll.setOnClickListener(v -> enableAllRecommended());
        bannerInner.addView(btnEnableAll);
        banner.addView(bannerInner);
        content.addView(banner);

        // Section 1: App & System Protection
        content.addView(createSectionHeader("🔒 App & System Tamper Protection"));
        MaterialCardView cardSystem = createCard(0xFFFFFFFF, 0xFFE2E8F0);
        LinearLayout sysList = createCardList();
        addToggleRow(sysList, "preventUninstall",
                "Anti-Uninstall & Device Admin Guard",
                "Uninstall, Force Stop, Clear Data ও Device Admin বন্ধ করা আটকাবে", true, true);
        addDivider(sysList);
        addToggleRow(sysList, "guardSettings",
                "Settings & Developer Options Guard",
                "সেটিংসে Child Guard পেজ ও Developer Options খোলা আটকাবে", true, true);
        addDivider(sysList);
        addToggleRow(sysList, "guardPlayStore",
                "Lock Google Play Store",
                "Play Store অ্যাপ খোলা ও নতুন অ্যাপ ডাউনলোড বন্ধ রাখবে", false, true);
        addDivider(sysList);
        addToggleRow(sysList, "autoLockNewApps",
                "Auto-Lock Newly Installed Apps",
                "নতুন কোনো অ্যাপ ইনস্টল হলেই প্যারেন্টের অনুমোদনের আগ পর্যন্ত লক রাখবে", false, true);
        addDivider(sysList);
        addToggleRow(sysList, "blockPowerMenu",
                "Block Power / Restart Menu",
                "Power বাটন চেপে ফোন বন্ধ বা রিস্টার্ট করার মেনু ব্লক করবে", true, true);
        cardSystem.addView(sysList);
        content.addView(cardSystem);

        // Section 2: Quick Settings Tile Shields
        content.addView(createSectionHeader("📶 Quick Settings Tile Shields"));
        MaterialCardView cardQs = createCard(0xFFFFFFFF, 0xFFE2E8F0);
        LinearLayout qsList = createCardList();
        addToggleRow(qsList, "blockNetworkToggles",
                "Master Quick Settings Shield",
                "বন্ধ করলে নিচের সব Quick Settings টাইল শিল্ড একসাথে বন্ধ হবে", true, true);
        addDivider(qsList);
        addToggleRow(qsList, "blockWifiToggle",
                "Shield Wi-Fi Tile",
                "নোটিফিকেশন প্যানেল থেকে Wi-Fi অন/অফ করা আটকাবে", true, true);
        addDivider(qsList);
        addToggleRow(qsList, "blockDataToggle",
                "Shield Mobile Data / Airplane / Hotspot",
                "Quick Panel থেকে Mobile Data, Airplane Mode ও Hotspot বন্ধ করা আটকাবে", true, true);
        addDivider(qsList);
        addToggleRow(qsList, "blockPowerSaverToggle",
                "Shield Power Saver / Ultra Power Tile",
                "Power Saving মোড দিয়ে অ্যাপ ব্যাকগ্রাউন্ড কিল করা আটকাবে", true, true);
        cardQs.addView(qsList);
        content.addView(cardQs);

        // Section 3: Security & Tamper Alerts
        content.addView(createSectionHeader("🚨 Tamper & Security Alerts"));
        MaterialCardView cardAlerts = createCard(0xFFFFFFFF, 0xFFE2E8F0);
        LinearLayout alertList = createCardList();
        addToggleRow(alertList, "alertWrongPin",
                "Wrong PIN Alert (3 Failed Attempts)",
                "শিশুর ফোনে পরপর ৩ বার ভুল PIN দিলে অ্যালার্ট পাঠাবে", true, false);
        addDivider(alertList);
        addToggleRow(alertList, "alertAirplaneMode",
                "Airplane Mode Alert",
                "ফোনে Airplane Mode চালু করলেই সাথে সাথে অ্যালার্ট পাঠাবে", true, false);
        addDivider(alertList);
        addToggleRow(alertList, "alertSimRemoved",
                "SIM Card Removed Alert",
                "ফোন থেকে SIM কার্ড খুলে ফেললে বা না পাওয়া গেলে অ্যালার্ট পাঠাবে", true, false);
        addDivider(alertList);
        addToggleRow(alertList, "alertDeviceReboot",
                "Device Reboot Alert",
                "শিশুর ফোন রিস্টার্ট বা বন্ধ করে চালু হলে অ্যালার্ট পাঠাবে", true, false);
        cardAlerts.addView(alertList);
        content.addView(cardAlerts);

        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private TextView createSectionHeader(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(0xFF475569);
        tv.setPadding(dp(4), dp(18), dp(4), dp(8));
        return tv;
    }

    private MaterialCardView createCard(int bgColor, int strokeColor) {
        MaterialCardView card = new MaterialCardView(this);
        card.setCardBackgroundColor(bgColor);
        card.setStrokeColor(strokeColor);
        card.setStrokeWidth(dp(1));
        card.setRadius(dp(16));
        card.setCardElevation(dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        card.setLayoutParams(lp);
        return card;
    }

    private LinearLayout createCardList() {
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(14), dp(6), dp(14), dp(6));
        return list;
    }

    private void addDivider(LinearLayout parent) {
        View div = new View(this);
        div.setBackgroundColor(0xFFE2E8F0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        lp.topMargin = dp(4);
        lp.bottomMargin = dp(4);
        parent.addView(div, lp);
    }

    private void addToggleRow(LinearLayout parent, String key, String title, String desc,
                              boolean defaultVal, boolean mirrorToCommand) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setPadding(0, 0, dp(12), 0);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(0xFF0F172A);
        textCol.addView(tvTitle);

        TextView tvDesc = new TextView(this);
        tvDesc.setText(desc);
        tvDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvDesc.setTextColor(0xFF64748B);
        tvDesc.setPadding(0, dp(2), 0, 0);
        textCol.addView(tvDesc);

        SwitchMaterial sw = new SwitchMaterial(this);
        sw.setChecked(defaultVal);
        sw.setOnCheckedChangeListener((btn, checked) -> {
            if (isUpdatingUi) return;
            antiTamperRef.child(key).setValue(checked);
            if (mirrorToCommand) {
                commandsRef.child(key).setValue(checked);
            }
            Toast.makeText(this, title + (checked ? " ON" : " OFF"), Toast.LENGTH_SHORT).show();
        });

        row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
        row.addView(textCol, textLp);
        row.addView(sw);

        switchMap.put(key, sw);
        parent.addView(row);
    }

    private void enableAllRecommended() {
        Map<String, Object> tamperMap = new HashMap<>();
        Map<String, Object> cmdMap = new HashMap<>();
        for (String key : switchMap.keySet()) {
            boolean val = !"guardPlayStore".equals(key) && !"autoLockNewApps".equals(key);
            tamperMap.put(key, val);
            if (!key.startsWith("alert")) {
                cmdMap.put(key, val);
            }
        }
        antiTamperRef.updateChildren(tamperMap);
        commandsRef.updateChildren(cmdMap);
        Toast.makeText(this, "✅ Recommended security settings enabled!", Toast.LENGTH_SHORT).show();
    }

    private void listenToAntiTamper() {
        tamperListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (isFinishing() || isDestroyed()) return;
                isUpdatingUi = true;
                for (Map.Entry<String, SwitchMaterial> entry : switchMap.entrySet()) {
                    String key = entry.getKey();
                    Boolean val = snapshot.child(key).getValue(Boolean.class);
                    boolean defaultOn = !"guardPlayStore".equals(key) && !"autoLockNewApps".equals(key);
                    entry.getValue().setChecked(val != null ? val : defaultOn);
                }
                isUpdatingUi = false;
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };
        antiTamperRef.addValueEventListener(tamperListener);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        if (antiTamperRef != null && tamperListener != null) {
            antiTamperRef.removeEventListener(tamperListener);
        }
        super.onDestroy();
    }
}
