package com.example.adminapp.fragments;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.util.Base64;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;

import com.example.adminapp.R;
import com.example.adminapp.activities.ActivityTimelineActivity;
import com.example.adminapp.activities.CallMonitorActivity;
import com.example.adminapp.activities.ChatMonitorActivity;
import com.example.adminapp.activities.ChoreManagerActivity;
import com.example.adminapp.activities.DashboardActivity;
import com.example.adminapp.activities.DeepMonitorActivity;
import com.example.adminapp.activities.FlaggedImagesActivity;
import com.example.adminapp.activities.LocationMapActivity;
import com.example.adminapp.activities.NotificationsMonitorActivity;
import com.example.adminapp.activities.OneWayAudioActivity;
import com.example.adminapp.activities.RemoteCameraActivity;
import com.example.adminapp.activities.ScreenMirrorActivity;
import com.example.adminapp.activities.SearchHistoryActivity;
import com.example.adminapp.activities.SecurityControlActivity;
import com.example.adminapp.activities.SnapshotsActivity;
import com.example.adminapp.activities.SocialAlertsActivity;
import com.example.adminapp.activities.TodaysEventsActivity;
import com.example.adminapp.activities.WebSafetyActivity;
import com.example.adminapp.activities.YoutubeMonitorActivity;
import com.example.adminapp.models.UnlockRequest;
import com.example.adminapp.utils.FirebaseHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class HomeFragment extends Fragment {

    private static final String ARG_ID = "arg_id";
    private static final String ARG_NAME = "arg_name";

    private String deviceId = "";
    private String deviceName = "Child Device";
    private TextView tvChildNameHeader, tvChildStatusBadge, tvCurrentLimitSummary;
    private TextView tvTelemetryStatus, tvTodayScreenTime, tvLiveLocPreview, tvRequestTitle;
    private TextView tvInstantBlockStatus;
    private MaterialCardView cardTimeRequest, cardInstantBlock;
    private FirebaseHelper firebaseHelper;

    private ValueEventListener deviceListener, requestListener, instantBlockListener, allSettingsListener, flashlightStateListener;
    private DatabaseReference flashlightStateRef;
    private UnlockRequest pendingRequest = null;
    private boolean instantBlockEnabled = false;
    private boolean isUpdatingUi = false;
    private boolean isFlashlightOn = false;
    private boolean isGrayscaleOn = false;
    private boolean proBannerAdded = false;

    // 4 Security & Anti-Bypass Tile states
    private boolean networkTogglesBlocked = true;
    private boolean powerMenuBlocked = true;
    private boolean googleSearchBlocked = false;
    private boolean remoteWifiEnabled = true;

    private TextView tvTileWifiDataStatus, tvTilePowerStatus, tvTileGoogleStatus, tvTileRemoteWifiStatus;

    private SwitchMaterial switchInstantBlock, switchAntiUninstall;
    private SwitchMaterial switchGoogleSearchBlock, switchGuardSettingsHome, switchGuardPlayStoreHome;
    private SwitchMaterial switchAutoLockNewHome, switchAdultWebHome, switchBlockUnknownCallsHome;
    private SwitchMaterial switchMonitorAllNotifsHome;

    private MaterialCardView cardAppApproval;
    private TextView tvAppApprovalTitle;
    private DatabaseReference appApprovalsRef;
    private ValueEventListener appApprovalsListener;
    private String pendingAppKey = "", pendingAppPackage = "", pendingAppName = "";

    private MediaPlayer sosAudioPlayer;
    private File sosAudioTempFile;

    private final ActivityResultLauncher<String> micPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (Boolean.TRUE.equals(granted)) {
                    startIntercomRecording();
                } else if (isAdded()) {
                    toast("মাইক্রোফোন পারমিশন ছাড়া ইন্টারকম ভয়েস পাঠানো যাবে না।");
                }
            });

    public static HomeFragment newInstance(String deviceId, String deviceName) {
        HomeFragment f = new HomeFragment();
        Bundle b = new Bundle();
        b.putString(ARG_ID, deviceId);
        b.putString(ARG_NAME, deviceName);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            deviceId = getArguments().getString(ARG_ID, "");
            deviceName = getArguments().getString(ARG_NAME, "Child Device");
        }

        proBannerAdded = false;
        firebaseHelper = new FirebaseHelper(requireContext());
        tvChildNameHeader = view.findViewById(R.id.tvChildNameHeader);
        tvChildStatusBadge = view.findViewById(R.id.tvChildStatusBadge);
        tvCurrentLimitSummary = view.findViewById(R.id.tvCurrentLimitSummary);
        tvTelemetryStatus = view.findViewById(R.id.tvTelemetryStatus);
        tvTodayScreenTime = view.findViewById(R.id.tvTodayScreenTime);
        tvLiveLocPreview = view.findViewById(R.id.tvLiveLocPreview);
        cardTimeRequest = view.findViewById(R.id.cardTimeRequest);
        tvRequestTitle = view.findViewById(R.id.tvRequestTitle);
        MaterialButton btnApproveRequest = view.findViewById(R.id.btnApproveRequest);
        MaterialButton btnRejectRequest = view.findViewById(R.id.btnRejectRequest);

        cardAppApproval = view.findViewById(R.id.cardAppApproval);
        tvAppApprovalTitle = view.findViewById(R.id.tvAppApprovalTitle);
        MaterialButton btnApproveApp = view.findViewById(R.id.btnApproveApp);
        MaterialButton btnRejectApp = view.findViewById(R.id.btnRejectApp);

        tvChildNameHeader.setText(deviceName);

        cardInstantBlock = view.findViewById(R.id.cardInstantBlock);
        tvInstantBlockStatus = view.findViewById(R.id.tvInstantBlockStatus);

        MaterialCardView cardLockNow = view.findViewById(R.id.cardLockNow);
        MaterialCardView cardTimeLimit = view.findViewById(R.id.cardTimeLimit);
        MaterialCardView cardBlockApps = view.findViewById(R.id.cardBlockApps);
        MaterialCardView cardViewReport = view.findViewById(R.id.cardViewReport);
        MaterialCardView cardRingSiren = view.findViewById(R.id.cardRingSiren);
        MaterialCardView cardLiveLocation = view.findViewById(R.id.cardLiveLocation);
        MaterialCardView cardChatMonitor = view.findViewById(R.id.cardChatMonitor);
        MaterialCardView cardWebSafety = view.findViewById(R.id.cardWebSafety);
        MaterialCardView cardCallMonitor = view.findViewById(R.id.cardCallMonitor);
        MaterialCardView cardYoutubeMonitor = view.findViewById(R.id.cardYoutubeMonitor);
        MaterialCardView cardTodaysEvents = view.findViewById(R.id.cardTodaysEvents);
        MaterialCardView cardRemoteCamera = view.findViewById(R.id.cardRemoteCamera);
        MaterialCardView cardScreenMirror = view.findViewById(R.id.cardScreenMirror);
        MaterialCardView cardOneWayAudio = view.findViewById(R.id.cardOneWayAudio);
        MaterialCardView cardNotifications = view.findViewById(R.id.cardNotifications);
        MaterialCardView cardSocialAlerts = view.findViewById(R.id.cardSocialAlerts);
        MaterialCardView cardFlaggedImages = view.findViewById(R.id.cardFlaggedImages);

        if (cardLockNow != null) cardLockNow.setOnClickListener(v -> confirmRemoteLock());
        if (cardTimeLimit != null) cardTimeLimit.setOnClickListener(v -> {
            if (getActivity() instanceof DashboardActivity) ((DashboardActivity) getActivity()).openTimeLimitScreen();
        });
        if (cardBlockApps != null) cardBlockApps.setOnClickListener(v -> {
            if (getActivity() instanceof DashboardActivity) ((DashboardActivity) getActivity()).switchTab(R.id.nav_apps);
        });
        if (cardViewReport != null) cardViewReport.setOnClickListener(v -> {
            if (getActivity() instanceof DashboardActivity) ((DashboardActivity) getActivity()).switchTab(R.id.nav_reports);
        });
        if (cardRingSiren != null) cardRingSiren.setOnClickListener(v -> showTwoWayRingDialog());

        if (cardLiveLocation != null) cardLiveLocation.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), LocationMapActivity.class);
            intent.putExtra(DashboardActivity.EXTRA_DEVICE_ID, deviceId);
            intent.putExtra(DashboardActivity.EXTRA_DEVICE_NAME, deviceName);
            startActivity(intent);
        });

        if (cardChatMonitor != null) cardChatMonitor.setOnClickListener(v -> openActivity(ChatMonitorActivity.class, ChatMonitorActivity.EXTRA_DEVICE_ID));
        if (cardWebSafety != null) cardWebSafety.setOnClickListener(v -> openActivity(WebSafetyActivity.class, WebSafetyActivity.EXTRA_DEVICE_ID));
        if (cardCallMonitor != null) cardCallMonitor.setOnClickListener(v -> openActivity(CallMonitorActivity.class, CallMonitorActivity.EXTRA_DEVICE_ID));
        if (cardYoutubeMonitor != null) cardYoutubeMonitor.setOnClickListener(v -> openActivity(YoutubeMonitorActivity.class, YoutubeMonitorActivity.EXTRA_DEVICE_ID));
        if (cardTodaysEvents != null) cardTodaysEvents.setOnClickListener(v -> openActivity(TodaysEventsActivity.class, TodaysEventsActivity.EXTRA_DEVICE_ID));
        if (cardRemoteCamera != null) cardRemoteCamera.setOnClickListener(v -> openActivity(RemoteCameraActivity.class, RemoteCameraActivity.EXTRA_DEVICE_ID));
        if (cardScreenMirror != null) cardScreenMirror.setOnClickListener(v -> openActivity(ScreenMirrorActivity.class, ScreenMirrorActivity.EXTRA_DEVICE_ID));
        if (cardOneWayAudio != null) cardOneWayAudio.setOnClickListener(v -> openActivity(OneWayAudioActivity.class, OneWayAudioActivity.EXTRA_DEVICE_ID));
        if (cardNotifications != null) cardNotifications.setOnClickListener(v -> openActivity(NotificationsMonitorActivity.class, NotificationsMonitorActivity.EXTRA_DEVICE_ID));
        if (cardSocialAlerts != null) cardSocialAlerts.setOnClickListener(v -> openActivity(SocialAlertsActivity.class, SocialAlertsActivity.EXTRA_DEVICE_ID));
        if (cardFlaggedImages != null) cardFlaggedImages.setOnClickListener(v -> openActivity(FlaggedImagesActivity.class, FlaggedImagesActivity.EXTRA_DEVICE_ID));

        if (btnApproveRequest != null) btnApproveRequest.setOnClickListener(v -> handlePendingRequest(true));
        if (btnRejectRequest != null) btnRejectRequest.setOnClickListener(v -> handlePendingRequest(false));
        if (btnApproveApp != null) btnApproveApp.setOnClickListener(v -> handleAppApproval(true));
        if (btnRejectApp != null) btnRejectApp.setOnClickListener(v -> handleAppApproval(false));

        bindSecurityTileCards(view);
        setupAllControlSwitches(view);
        loadSummaryAndStatus();
        listenForPendingRequests();
        listenForPendingAppApprovals();
        listenToInstantBlock();
        addSecurityControlsBanner(view);
    }

    private void bindSecurityTileCards(View root) {
        List<MaterialCardView> cards = new ArrayList<>();
        collectCards(root, cards);

        for (MaterialCardView card : cards) {
            List<TextView> tvs = new ArrayList<>();
            collectTextViews(card, tvs);
            if (tvs.size() < 2) continue;

            TextView titleTv = null;
            for (TextView tv : tvs) {
                String txt = tv.getText() != null ? tv.getText().toString().trim() : "";
                if (txt.equalsIgnoreCase("Wi-Fi / Data Lock")
                        || txt.equalsIgnoreCase("Power Button Lock")
                        || txt.equalsIgnoreCase("Google Search")
                        || txt.equalsIgnoreCase("Remote Wi-Fi")) {
                    titleTv = tv;
                    break;
                }
            }
            if (titleTv == null) continue;

            String title = titleTv.getText().toString().trim();
            int titleIdx = tvs.indexOf(titleTv);
            TextView statusTv = (titleIdx + 1 < tvs.size()) ? tvs.get(titleIdx + 1) : tvs.get(tvs.size() - 1);
            TextView iconTv = (titleIdx > 0) ? tvs.get(0) : null;

            card.setClickable(true);
            card.setFocusable(true);

            if (title.equalsIgnoreCase("Wi-Fi / Data Lock")) {
                tvTileWifiDataStatus = statusTv;
                card.setOnClickListener(v -> {
                    boolean next = !networkTogglesBlocked;
                    networkTogglesBlocked = next;
                    updateSecurityTileTexts();
                    firebaseHelper.sendNetworkToggleBlock(deviceId, next, (ok, m) -> {
                        if (isAdded()) toast(next ? "Wi-Fi / Data Lock ON" : "Wi-Fi / Data Lock OFF");
                    });
                });
            } else if (title.equalsIgnoreCase("Power Button Lock")) {
                tvTilePowerStatus = statusTv;
                if (iconTv != null) {
                    iconTv.setText("🔌");
                }
                card.setOnClickListener(v -> {
                    boolean next = !powerMenuBlocked;
                    powerMenuBlocked = next;
                    updateSecurityTileTexts();
                    firebaseHelper.sendPowerMenuBlock(deviceId, next, (ok, m) -> {
                        if (isAdded()) toast(next ? "Power Button Lock ON" : "Power Button Lock OFF");
                    });
                });
            } else if (title.equalsIgnoreCase("Google Search")) {
                tvTileGoogleStatus = statusTv;
                card.setOnClickListener(v -> {
                    boolean next = !googleSearchBlocked;
                    googleSearchBlocked = next;
                    updateSecurityTileTexts();
                    firebaseHelper.sendGoogleSearchBlock(deviceId, next, (ok, m) -> {
                        if (isAdded()) toast(next ? "Google Search Blocked" : "Google Search Allowed (YT Filter ON)");
                    });
                });
            } else if (title.equalsIgnoreCase("Remote Wi-Fi")) {
                tvTileRemoteWifiStatus = statusTv;
                card.setOnClickListener(v -> {
                    boolean next = !remoteWifiEnabled;
                    remoteWifiEnabled = next;
                    updateSecurityTileTexts();
                    firebaseHelper.sendRemoteWifiToggle(deviceId, next, (ok, m) -> {
                        if (isAdded()) toast(next ? "Remote Wi-Fi: ON command sent" : "Remote Wi-Fi: OFF command sent");
                    });
                });
            }
        }
        updateSecurityTileTexts();
    }

    private void updateSecurityTileTexts() {
        if (tvTileWifiDataStatus != null) {
            tvTileWifiDataStatus.setText(networkTogglesBlocked ? "LOCKED" : "UNLOCKED");
            tvTileWifiDataStatus.setTextColor(networkTogglesBlocked ? 0xFF059669 : 0xFFDC2626);
        }
        if (tvTilePowerStatus != null) {
            tvTilePowerStatus.setText(powerMenuBlocked ? "LOCKED" : "UNLOCKED");
            tvTilePowerStatus.setTextColor(powerMenuBlocked ? 0xFF059669 : 0xFFDC2626);
        }
        if (tvTileGoogleStatus != null) {
            tvTileGoogleStatus.setText(googleSearchBlocked ? "BLOCKED" : "YT FILTER ON");
            tvTileGoogleStatus.setTextColor(googleSearchBlocked ? 0xFFDC2626 : 0xFF4F46E5);
        }
        if (tvTileRemoteWifiStatus != null) {
            tvTileRemoteWifiStatus.setText(remoteWifiEnabled ? "WIFI ON" : "WIFI OFF");
            tvTileRemoteWifiStatus.setTextColor(remoteWifiEnabled ? 0xFF059669 : 0xFF64748B);
        }
    }

    private void collectCards(View v, List<MaterialCardView> out) {
        if (v instanceof MaterialCardView) {
            out.add((MaterialCardView) v);
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                collectCards(vg.getChildAt(i), out);
            }
        }
    }

    private void collectTextViews(View v, List<TextView> out) {
        if (v instanceof TextView) {
            out.add((TextView) v);
        } else if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                collectTextViews(vg.getChildAt(i), out);
            }
        }
    }

    @Nullable
    private LinearLayout findMainVerticalContainer(View root) {
        if (cardInstantBlock != null && cardInstantBlock.getParent() instanceof LinearLayout) {
            LinearLayout ll = (LinearLayout) cardInstantBlock.getParent();
            if (ll.getOrientation() == LinearLayout.VERTICAL) {
                return ll;
            }
        }
        if (root instanceof NestedScrollView || root instanceof ScrollView) {
            ViewGroup sv = (ViewGroup) root;
            if (sv.getChildCount() > 0 && sv.getChildAt(0) instanceof LinearLayout) {
                return (LinearLayout) sv.getChildAt(0);
            }
        }
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                LinearLayout found = findMainVerticalContainer(vg.getChildAt(i));
                if (found != null) return found;
            }
        }
        if (root instanceof LinearLayout && ((LinearLayout) root).getOrientation() == LinearLayout.VERTICAL) {
            return (LinearLayout) root;
        }
        return null;
    }

    private void addSecurityControlsBanner(View root) {
        if (!isAdded() || proBannerAdded) return;
        LinearLayout parent = findMainVerticalContainer(root);
        if (parent == null) return;
        proBannerAdded = true;

        int insertIdx = (cardInstantBlock != null && cardInstantBlock.getParent() == parent)
                ? parent.indexOfChild(cardInstantBlock) + 1
                : parent.getChildCount();

        float d = getResources().getDisplayMetrics().density;

        MaterialCardView cardSec = new MaterialCardView(requireContext());
        cardSec.setCardBackgroundColor(0xFF1E293B);
        cardSec.setRadius(16 * d);
        cardSec.setCardElevation(3 * d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(10 * d);
        lp.bottomMargin = Math.round(6 * d);
        cardSec.setLayoutParams(lp);

        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Math.round(16 * d), Math.round(14 * d), Math.round(16 * d), Math.round(14 * d));

        LinearLayout textCol = new LinearLayout(requireContext());
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView tvT = new TextView(requireContext());
        tvT.setText("🛡️ Anti-Tamper & Security Controls");
        tvT.setTextColor(0xFFFFFFFF);
        tvT.setTextSize(15f);
        tvT.setTypeface(null, Typeface.BOLD);
        textCol.addView(tvT);

        TextView tvS = new TextView(requireContext());
        tvS.setText("Uninstall, Quick Settings, Power Menu ও Alert ON/OFF করুন →");
        tvS.setTextColor(0xFFCBD5E1);
        tvS.setTextSize(12f);
        textCol.addView(tvS);

        row.addView(textCol, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        cardSec.addView(row);
        cardSec.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), SecurityControlActivity.class);
            intent.putExtra(SecurityControlActivity.EXTRA_DEVICE_ID, deviceId);
            intent.putExtra(SecurityControlActivity.EXTRA_DEVICE_NAME, deviceName);
            startActivity(intent);
        });

        parent.addView(cardSec, insertIdx++);

        LinearLayout proRow = new LinearLayout(requireContext());
        proRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = Math.round(8 * d);
        proRow.setLayoutParams(rlp);

        proRow.addView(makeProChip("🔍 Searches", 0xFF0F766E, () -> openActivity(SearchHistoryActivity.class, SearchHistoryActivity.EXTRA_DEVICE_ID), d, true));
        proRow.addView(makeProChip("📸 Snapshot", 0xFF7C3AED, () -> openActivity(SnapshotsActivity.class, SnapshotsActivity.EXTRA_DEVICE_ID), d, true));
        proRow.addView(makeProChip("🕒 Timeline", 0xFF2563EB, () -> openActivity(ActivityTimelineActivity.class, ActivityTimelineActivity.EXTRA_DEVICE_ID), d, false));
        parent.addView(proRow, insertIdx++);

        LinearLayout proRow2 = new LinearLayout(requireContext());
        proRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp2 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp2.bottomMargin = Math.round(8 * d);
        proRow2.setLayoutParams(rlp2);

        proRow2.addView(makeProChip("🧠 Deep Monitor", 0xFF059669, () -> openActivity(DeepMonitorActivity.class, DashboardActivity.EXTRA_DEVICE_ID), d, true));
        proRow2.addView(makeProChip("🎙️ Intercom", 0xFFD97706, this::showIntercomDialog, d, true));
        proRow2.addView(makeProChip("📋 Chores", 0xFF4F46E5, () -> openActivity(ChoreManagerActivity.class, DashboardActivity.EXTRA_DEVICE_ID), d, false));
        parent.addView(proRow2, insertIdx++);

        LinearLayout proRow3 = new LinearLayout(requireContext());
        proRow3.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp3 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp3.bottomMargin = Math.round(8 * d);
        proRow3.setLayoutParams(rlp3);

        proRow3.addView(makeProChip("🔦 Flashlight", 0xFFDC2626, this::toggleFlashlight, d, true));
        proRow3.addView(makeProChip("🌙 Grayscale", 0xFF475569, this::toggleGrayscale, d, true));
        proRow3.addView(makeProChip("📢 Lock Notice", 0xFF7C3AED, this::showLockNoticeDialog, d, false));
        parent.addView(proRow3, insertIdx++);

        LinearLayout proRow4 = new LinearLayout(requireContext());
        proRow4.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp4 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp4.bottomMargin = Math.round(10 * d);
        proRow4.setLayoutParams(rlp4);

        proRow4.addView(makeProChip("🆘 SOS Audio", 0xFFB91C1C, this::showSosAudioDialog, d, true));
        proRow4.addView(makeProChip("📜 Audit Log", 0xFF334155, this::showAuditLogDialog, d, false));
        parent.addView(proRow4, insertIdx);
    }

    private MaterialCardView makeProChip(String label, int color, Runnable onClick, float d, boolean rightMargin) {
        MaterialCardView c = new MaterialCardView(requireContext());
        c.setCardBackgroundColor(color);
        c.setRadius(12 * d);
        c.setCardElevation(2 * d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        if (rightMargin) lp.rightMargin = Math.round(6 * d);
        c.setLayoutParams(lp);
        TextView tv = new TextView(requireContext());
        tv.setText(label);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(12f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(Math.round(6 * d), Math.round(12 * d), Math.round(6 * d), Math.round(12 * d));
        c.addView(tv);
        c.setOnClickListener(v -> onClick.run());
        return c;
    }

    private void showTwoWayRingDialog() {
        if (!isAdded()) return;
        DatabaseReference cmdRef = FirebaseDatabase.getInstance().getReference("commands").child(deviceId);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("📢 Two-Way Urgent Ring")
                .setMessage("শিশুর ফোন Silent বা Vibrate মোডে থাকলেও ফুল ভলিউমে রিং বাজবে এবং শিশু ফোনে Acknowledge করতে পারবে।")
                .setPositiveButton("🔊 Start Loud Ring", (d, w) -> {
                    cmdRef.child("urgentRing").setValue(true);
                    firebaseHelper.sendRemoteSiren(deviceId, (ok, msg) -> {
                        if (isAdded()) toast(ok ? getString(R.string.msg_siren_sent) : msg);
                    });
                })
                .setNeutralButton("🔇 Stop Ring", (d, w) -> {
                    cmdRef.child("siren").setValue(false);
                    cmdRef.child("urgentRing").setValue(false);
                    toast("Ring stopped");
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }