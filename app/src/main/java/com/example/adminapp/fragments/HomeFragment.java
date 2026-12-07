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

    // 4 Security & Anti-Bypass Tile states & switches
    private boolean networkTogglesBlocked = true;
    private boolean powerMenuBlocked = true;
    private boolean googleSearchBlocked = false;
    private boolean remoteWifiEnabled = true;

    private TextView tvTileWifiDataStatus, tvTilePowerStatus, tvTileGoogleStatus, tvTileRemoteWifiStatus;
    private SwitchMaterial swTileWifiData, swTilePower, swTileGoogle, swTileRemoteWifi;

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

    private SwitchMaterial attachTileSwitch(MaterialCardView card) {
        if (card.getChildCount() > 0 && card.getChildAt(0) instanceof LinearLayout) {
            LinearLayout inner = (LinearLayout) card.getChildAt(0);
            View existing = inner.findViewWithTag("sec_tile_switch");
            if (existing instanceof SwitchMaterial) return (SwitchMaterial) existing;

            SwitchMaterial sw = new SwitchMaterial(requireContext());
            sw.setTag("sec_tile_switch");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Math.round(4 * getResources().getDisplayMetrics().density);
            sw.setLayoutParams(lp);
            inner.addView(sw);
            return sw;
        }
        return null;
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
            SwitchMaterial tileSw = attachTileSwitch(card);

            if (title.equalsIgnoreCase("Wi-Fi / Data Lock")) {
                tvTileWifiDataStatus = statusTv;
                swTileWifiData = tileSw;
                if (swTileWifiData != null) {
                    swTileWifiData.setOnCheckedChangeListener((b, checked) -> {
                        if (isUpdatingUi) return;
                        networkTogglesBlocked = checked;
                        updateSecurityTileTexts();
                        firebaseHelper.sendNetworkToggleBlock(deviceId, checked, (ok, m) -> {
                            if (isAdded()) toast(checked ? "Wi-Fi / Data Lock ON" : "Wi-Fi / Data Lock OFF");
                        });
                    });
                }
                card.setOnClickListener(v -> {
                    if (swTileWifiData != null) swTileWifiData.setChecked(!networkTogglesBlocked);
                });
            } else if (title.equalsIgnoreCase("Power Button Lock")) {
                tvTilePowerStatus = statusTv;
                swTilePower = tileSw;
                if (iconTv != null) iconTv.setText("🔌");
                if (swTilePower != null) {
                    swTilePower.setOnCheckedChangeListener((b, checked) -> {
                        if (isUpdatingUi) return;
                        powerMenuBlocked = checked;
                        updateSecurityTileTexts();
                        firebaseHelper.sendPowerMenuBlock(deviceId, checked, (ok, m) -> {
                            if (isAdded()) toast(checked ? "Power Button Lock ON" : "Power Button Lock OFF");
                        });
                    });
                }
                card.setOnClickListener(v -> {
                    if (swTilePower != null) swTilePower.setChecked(!powerMenuBlocked);
                });
            } else if (title.equalsIgnoreCase("Google Search")) {
                tvTileGoogleStatus = statusTv;
                swTileGoogle = tileSw;
                if (swTileGoogle != null) {
                    swTileGoogle.setOnCheckedChangeListener((b, checked) -> {
                        if (isUpdatingUi) return;
                        googleSearchBlocked = checked;
                        updateSecurityTileTexts();
                        firebaseHelper.sendGoogleSearchBlock(deviceId, checked, (ok, m) -> {
                            if (isAdded()) toast(checked ? "Google Search Blocked" : "Google Search Allowed (YT Filter ON)");
                        });
                    });
                }
                card.setOnClickListener(v -> {
                    if (swTileGoogle != null) swTileGoogle.setChecked(!googleSearchBlocked);
                });
            } else if (title.equalsIgnoreCase("Remote Wi-Fi")) {
                tvTileRemoteWifiStatus = statusTv;
                swTileRemoteWifi = tileSw;
                if (swTileRemoteWifi != null) {
                    swTileRemoteWifi.setOnCheckedChangeListener((b, checked) -> {
                        if (isUpdatingUi) return;
                        remoteWifiEnabled = checked;
                        updateSecurityTileTexts();
                        firebaseHelper.sendRemoteWifiToggle(deviceId, checked, (ok, m) -> {
                            if (isAdded()) toast(checked ? "Remote Wi-Fi: ON command sent" : "Remote Wi-Fi: OFF command sent");
                        });
                    });
                }
                card.setOnClickListener(v -> {
                    if (swTileRemoteWifi != null) swTileRemoteWifi.setChecked(!remoteWifiEnabled);
                });
            }
        }
        updateSecurityTileTexts();
    }

    private void updateSecurityTileTexts() {
        boolean prevUpdating = isUpdatingUi;
        isUpdatingUi = true;
        if (tvTileWifiDataStatus != null) {
            tvTileWifiDataStatus.setText(networkTogglesBlocked ? "LOCKED" : "UNLOCKED");
            tvTileWifiDataStatus.setTextColor(networkTogglesBlocked ? 0xFF059669 : 0xFFDC2626);
        }
        if (swTileWifiData != null) swTileWifiData.setChecked(networkTogglesBlocked);

        if (tvTilePowerStatus != null) {
            tvTilePowerStatus.setText(powerMenuBlocked ? "LOCKED" : "UNLOCKED");
            tvTilePowerStatus.setTextColor(powerMenuBlocked ? 0xFF059669 : 0xFFDC2626);
        }
        if (swTilePower != null) swTilePower.setChecked(powerMenuBlocked);

        if (tvTileGoogleStatus != null) {
            tvTileGoogleStatus.setText(googleSearchBlocked ? "BLOCKED" : "YT FILTER ON");
            tvTileGoogleStatus.setTextColor(googleSearchBlocked ? 0xFFDC2626 : 0xFF4F46E5);
        }
        if (swTileGoogle != null) swTileGoogle.setChecked(googleSearchBlocked);

        if (tvTileRemoteWifiStatus != null) {
            tvTileRemoteWifiStatus.setText(remoteWifiEnabled ? "WIFI ON" : "WIFI OFF");
            tvTileRemoteWifiStatus.setTextColor(remoteWifiEnabled ? 0xFF059669 : 0xFF64748B);
        }
        if (swTileRemoteWifi != null) swTileRemoteWifi.setChecked(remoteWifiEnabled);
        isUpdatingUi = prevUpdating;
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
  private void setupAllControlSwitches(View view) {
        switchInstantBlock = view.findViewById(R.id.switchInstantBlock);
        switchAntiUninstall = view.findViewById(R.id.switchAntiUninstall);
        switchGoogleSearchBlock = view.findViewById(R.id.switchGoogleSearchBlock);
        switchGuardSettingsHome = view.findViewById(R.id.switchGuardSettingsHome);
        switchGuardPlayStoreHome = view.findViewById(R.id.switchGuardPlayStoreHome);
        switchAutoLockNewHome = view.findViewById(R.id.switchAutoLockNewHome);
        switchAdultWebHome = view.findViewById(R.id.switchAdultWebHome);
        switchBlockUnknownCallsHome = view.findViewById(R.id.switchBlockUnknownCallsHome);
        switchMonitorAllNotifsHome = view.findViewById(R.id.switchMonitorAllNotifsHome);

        if (switchInstantBlock != null) {
            switchInstantBlock.setOnCheckedChangeListener((btn, checked) -> {
                if (isUpdatingUi) return;
                firebaseHelper.sendInstantBlock(deviceId, checked, (ok, msg) -> {
                    if (isAdded()) toast(checked ? "Device Instant Blocked!" : "Instant Block Lifted");
                });
            });
        }
        if (cardInstantBlock != null) {
            cardInstantBlock.setOnClickListener(v -> {
                if (switchInstantBlock != null) switchInstantBlock.setChecked(!instantBlockEnabled);
            });
        }

        if (switchAntiUninstall != null) {
            switchAntiUninstall.setOnCheckedChangeListener((btn, checked) -> {
                if (isUpdatingUi) return;
                firebaseHelper.setShieldFlag(deviceId, "preventUninstall", checked, null);
                toast(checked ? "Anti-Delete Protection ON" : "Anti-Delete Protection OFF");
            });
        }
        if (switchGoogleSearchBlock != null) {
            switchGoogleSearchBlock.setOnCheckedChangeListener((btn, checked) -> {
                if (isUpdatingUi) return;
                googleSearchBlocked = checked;
                updateSecurityTileTexts();
                firebaseHelper.sendGoogleSearchBlock(deviceId, checked, null);
                toast(checked ? "Google Search Blocked" : "Google Search Allowed");
            });
        }
        if (switchGuardSettingsHome != null) {
            switchGuardSettingsHome.setOnCheckedChangeListener((btn, checked) -> {
                if (isUpdatingUi) return;
                firebaseHelper.setShieldFlag(deviceId, "guardSettings", checked, null);
                toast(checked ? "Settings Guard ON" : "Settings Guard OFF");
            });
        }
        if (switchGuardPlayStoreHome != null) {
            switchGuardPlayStoreHome.setOnCheckedChangeListener((btn, checked) -> {
                if (isUpdatingUi) return;
                firebaseHelper.setShieldFlag(deviceId, "guardPlayStore", checked, null);
                toast(checked ? "Play Store Locked" : "Play Store Unlocked");
            });
        }
        if (switchAutoLockNewHome != null) {
            switchAutoLockNewHome.setOnCheckedChangeListener((btn, checked) -> {
                if (isUpdatingUi) return;
                firebaseHelper.setShieldFlag(deviceId, "autoLockNewApps", checked, null);
                toast(checked ? "Auto-Lock New Apps ON" : "Auto-Lock New Apps OFF");
            });
        }
        if (switchAdultWebHome != null) {
            switchAdultWebHome.setOnCheckedChangeListener((btn, checked) -> {
                if (isUpdatingUi) return;
                firebaseHelper.setSettingPathBoolean(deviceId, "webSafety/blockAdultSites", checked, null);
                toast(checked ? "Adult Web Filter ON" : "Adult Web Filter OFF");
            });
        }
        if (switchBlockUnknownCallsHome != null) {
            switchBlockUnknownCallsHome.setOnCheckedChangeListener((btn, checked) -> {
                if (isUpdatingUi) return;
                firebaseHelper.setSettingPathBoolean(deviceId, "blockUnknownCalls", checked, null);
                toast(checked ? "Unknown Caller Block ON" : "Unknown Caller Block OFF");
            });
        }
        if (switchMonitorAllNotifsHome != null) {
            switchMonitorAllNotifsHome.setOnCheckedChangeListener((btn, checked) -> {
                if (isUpdatingUi) return;
                firebaseHelper.setSettingPathBoolean(deviceId, "monitorAllNotifications", checked, null);
                toast(checked ? "All Notifications Monitor ON" : "All Notifications Monitor OFF");
            });
        }

        allSettingsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!isAdded()) return;
                isUpdatingUi = true;

                Object limObj = snapshot.child("dailyLimitMin").getValue();
                int limitMin = limObj instanceof Number ? ((Number) limObj).intValue() : 0;
                String sleepStart = snapshot.child("sleepStart").getValue(String.class);
                String sleepEnd = snapshot.child("sleepEnd").getValue(String.class);
                String limitPart = limitMin > 0 ? (limitMin + "m") : "Unlimited";
                String sleepPart = (!TextUtils.isEmpty(sleepStart) && !TextUtils.isEmpty(sleepEnd))
                        ? (sleepStart + "-" + sleepEnd) : "No Bedtime";
                tvCurrentLimitSummary.setText("Limit: " + limitPart + " • " + sleepPart);

                DataSnapshot t = snapshot.child("antiTamper");
                Boolean pu = t.child("preventUninstall").getValue(Boolean.class);
                Boolean gs = t.child("guardSettings").getValue(Boolean.class);
                Boolean gp = t.child("guardPlayStore").getValue(Boolean.class);
                Boolean al = t.child("autoLockNewApps").getValue(Boolean.class);
                Boolean bn = t.child("blockNetworkToggles").getValue(Boolean.class);
                Boolean bp = t.child("blockPowerMenu").getValue(Boolean.class);

                Boolean googleBlk = snapshot.child("blockGoogleSearch").getValue(Boolean.class);
                Boolean remWifi = snapshot.child("remoteWifiEnabled").getValue(Boolean.class);
                Boolean adultBlk = snapshot.child("webSafety").child("blockAdultSites").getValue(Boolean.class);
                Boolean unkCall = snapshot.child("blockUnknownCalls").getValue(Boolean.class);
                Boolean monNotif = snapshot.child("monitorAllNotifications").getValue(Boolean.class);
                Boolean grayBlk = snapshot.child("bedtimeGrayscale").getValue(Boolean.class);
                isGrayscaleOn = Boolean.TRUE.equals(grayBlk);

                networkTogglesBlocked = (bn == null || bn);
                powerMenuBlocked = (bp == null || bp);
                googleSearchBlocked = Boolean.TRUE.equals(googleBlk);
                if (remWifi != null) remoteWifiEnabled = remWifi;
                updateSecurityTileTexts();

                if (switchAntiUninstall != null) switchAntiUninstall.setChecked(pu == null || pu);
                if (switchGoogleSearchBlock != null) switchGoogleSearchBlock.setChecked(googleSearchBlocked);
                if (switchGuardSettingsHome != null) switchGuardSettingsHome.setChecked(gs == null || gs);
                if (switchGuardPlayStoreHome != null) switchGuardPlayStoreHome.setChecked(Boolean.TRUE.equals(gp));
                if (switchAutoLockNewHome != null) switchAutoLockNewHome.setChecked(Boolean.TRUE.equals(al));
                if (switchAdultWebHome != null) switchAdultWebHome.setChecked(adultBlk == null || adultBlk);
                if (switchBlockUnknownCallsHome != null) switchBlockUnknownCallsHome.setChecked(Boolean.TRUE.equals(unkCall));
                if (switchMonitorAllNotifsHome != null) switchMonitorAllNotifsHome.setChecked(monNotif == null || monNotif);
                isUpdatingUi = false;
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        };
        firebaseHelper.listenToAllDeviceSettings(deviceId, allSettingsListener);
    }

    private void toast(String msg) {
        if (isAdded()) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
    }

    private void openActivity(Class<?> cls, String extraKey) {
        if (!isAdded() || getContext() == null) return;
        Intent intent = new Intent(requireContext(), cls);
        intent.putExtra(extraKey, deviceId);
        startActivity(intent);
    }

    private void listenToInstantBlock() {
        instantBlockListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!isAdded()) return;
                instantBlockEnabled = Boolean.TRUE.equals(snapshot.getValue(Boolean.class));
                isUpdatingUi = true;
                if (switchInstantBlock != null) switchInstantBlock.setChecked(instantBlockEnabled);
                isUpdatingUi = false;
                if (tvInstantBlockStatus != null && cardInstantBlock != null) {
                    if (instantBlockEnabled) {
                        tvInstantBlockStatus.setText("🔒 INSTANT BLOCK ACTIVE (All Apps Frozen)");
                        cardInstantBlock.setCardBackgroundColor(0xFFFEE2E2);
                    } else {
                        tvInstantBlockStatus.setText("⚡ Instant Block All Apps (Freeze Phone)");
                        cardInstantBlock.setCardBackgroundColor(0xFFFFFFFF);
                    }
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        };
        firebaseHelper.listenToInstantBlock(deviceId, instantBlockListener);

        flashlightStateRef = FirebaseDatabase.getInstance().getReference("commands").child(deviceId).child("flashlight");
        flashlightStateListener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot s) {
                if (isAdded()) isFlashlightOn = Boolean.TRUE.equals(s.getValue(Boolean.class));
            }
            @Override public void onCancelled(@NonNull DatabaseError e) {}
        };
        flashlightStateRef.addValueEventListener(flashlightStateListener);
    }

    private void listenForPendingAppApprovals() {
        if (TextUtils.isEmpty(deviceId)) return;
        appApprovalsRef = FirebaseDatabase.getInstance().getReference("requests")
                .child(deviceId).child("appApprovals");
        appApprovalsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!isAdded()) return;
                String foundKey = "", foundPkg = "", foundName = "";
                for (DataSnapshot c : snapshot.getChildren()) {
                    String status = c.child("status").getValue(String.class);
                    if ("PENDING".equals(status) && c.getKey() != null) {
                        foundKey = c.getKey();
                        foundPkg = c.child("packageName").getValue(String.class);
                        foundName = c.child("appName").getValue(String.class);
                        break;
                    }
                }
                pendingAppKey = foundKey;
                pendingAppPackage = foundPkg != null ? foundPkg : "";
                pendingAppName = foundName != null ? foundName : pendingAppPackage;
                if (cardAppApproval != null && tvAppApprovalTitle != null) {
                    if (!TextUtils.isEmpty(pendingAppKey)) {
                        cardAppApproval.setVisibility(View.VISIBLE);
                        tvAppApprovalTitle.setText("New App Installed: " + pendingAppName);
                    } else {
                        cardAppApproval.setVisibility(View.GONE);
                    }
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        };
        appApprovalsRef.addValueEventListener(appApprovalsListener);
    }

    private void handleAppApproval(boolean allow) {
        if (TextUtils.isEmpty(pendingAppKey)) return;
        final String key = pendingAppKey;
        final String targetPkg = pendingAppPackage, targetName = pendingAppName;
        DatabaseReference blockedRef = FirebaseDatabase.getInstance().getReference("settings")
                .child(deviceId).child("blockedApps");
        if (allow) {
            appApprovalsRef.child(key).child("status").setValue("APPROVED");
            blockedRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                    Set<String> set = FirebaseHelper.parseStringSet(snapshot);
                    set.remove(targetPkg);
                    blockedRef.setValue(new ArrayList<>(set));
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });
            toast(targetName + " allowed!");
        } else {
            appApprovalsRef.child(key).child("status").setValue("REJECTED");
            blockedRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                    Set<String> set = FirebaseHelper.parseStringSet(snapshot);
                    if (!TextUtils.isEmpty(targetPkg)) {
                        set.add(targetPkg);
                        blockedRef.setValue(new ArrayList<>(set));
                    }
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });
            toast(targetName + " blocked!");
        }
    }

    private void handlePendingRequest(boolean approve) {
        if (pendingRequest == null) return;
        firebaseHelper.respondToTimeRequest(deviceId, pendingRequest.getRequestId(), approve, (ok, msg) -> {
            if (isAdded() && ok) toast(getString(approve ? R.string.msg_request_approved : R.string.msg_request_rejected));
        });
    }

    private void listenForPendingRequests() {
        requestListener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!isAdded()) return;
                UnlockRequest found = null;
                for (DataSnapshot c : snapshot.getChildren()) {
                    if ("appApprovals".equals(c.getKey())) continue;
                    UnlockRequest r = c.getValue(UnlockRequest.class);
                    if (r != null && "PENDING".equals(r.getStatus())) {
                        r.setRequestId(c.getKey());
                        found = r;
                    }
                }
                pendingRequest = found;
                if (cardTimeRequest != null && tvRequestTitle != null) {
                    if (found != null) {
                        cardTimeRequest.setVisibility(View.VISIBLE);
                        tvRequestTitle.setText(getString(R.string.request_pending_title, found.getAppName()));
                    } else {
                        cardTimeRequest.setVisibility(View.GONE);
                    }
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        };
        firebaseHelper.listenToTimeRequests(deviceId, requestListener);
    }

    private void loadSummaryAndStatus() {
        deviceListener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!isAdded()) return;
                String name = snapshot.child("deviceName").getValue(String.class);
                if (name != null) {
                    deviceName = name;
                    tvChildNameHeader.setText(name);
                }
                Boolean onlinePresence = snapshot.child("online").getValue(Boolean.class);
                Long lastSeen = snapshot.child("lastSeen").getValue(Long.class);
                long age = lastSeen != null ? (System.currentTimeMillis() - lastSeen) : Long.MAX_VALUE;
                boolean online = (Boolean.TRUE.equals(onlinePresence) && (lastSeen == null || age < 30 * 60 * 1000L))
                        || (lastSeen != null && age < 6 * 60 * 1000L);

                tvChildStatusBadge.setText(online ? "● Online" : "○ Offline");
                tvChildStatusBadge.setBackgroundResource(online ? R.drawable.bg_badge_online : R.drawable.bg_badge_offline);
                tvChildStatusBadge.setTextColor(ContextCompat.getColor(
                        requireContext(), online ? R.color.colorAccent : R.color.colorOfflineGray));

                DataSnapshot tel = snapshot.child("telemetry");
                if (tel.exists()) {
                    Object batObj = tel.child("battery").getValue();
                    int bat = batObj instanceof Number ? ((Number) batObj).intValue() : -1;
                    boolean charging = Boolean.TRUE.equals(tel.child("charging").getValue(Boolean.class));
                    String net = tel.child("network").getValue(String.class);
                    if (bat >= 0) {
                        CharSequence seenRel = lastSeen != null && lastSeen > 0
                                ? DateUtils.getRelativeTimeSpanString(lastSeen, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
                                : "Just now";
                        tvTelemetryStatus.setText("🔋 " + bat + "%" + (charging ? "⚡" : "")
                                + " • " + (net != null ? net : "Online") + " • " + seenRel);
                    }
                }

                String todayKey = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
                long totalMins = 0L;
                for (DataSnapshot u : snapshot.child("usage").child(todayKey).getChildren()) {
                    Object val = u.getValue();
                    if (val instanceof Number) totalMins += ((Number) val).longValue();
                }
                tvTodayScreenTime.setText(String.format(Locale.getDefault(), "%dh %02dm", totalMins / 60, totalMins % 60));

                DataSnapshot locSnap = snapshot.child("location");
                if (locSnap.exists()) {
                    Object latObj = locSnap.child("lat").getValue(), lngObj = locSnap.child("lng").getValue();
                    if (latObj instanceof Number && lngObj instanceof Number) {
                        tvLiveLocPreview.setText(String.format(Locale.US, "GPS: %.4f, %.4f • Tap for map",
                                ((Number) latObj).doubleValue(), ((Number) lngObj).doubleValue()));
                    }
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        };
        firebaseHelper.listenToDevice(deviceId, deviceListener);
    }

    private void confirmRemoteLock() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.confirm_lock_title)
                .setMessage(getString(R.string.confirm_lock_msg, deviceName))
                .setPositiveButton(android.R.string.ok, (d, w) ->
                        firebaseHelper.sendRemoteLock(deviceId, (ok, msg) -> {
                            if (isAdded()) toast(ok ? getString(R.string.msg_lock_sent) : msg);
                        }))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void stopSosAudioPlayer() {
        if (sosAudioPlayer != null) {
            try {
                if (sosAudioPlayer.isPlaying()) sosAudioPlayer.stop();
                sosAudioPlayer.release();
            } catch (Exception ignored) {}
            sosAudioPlayer = null;
        }
        if (sosAudioTempFile != null && sosAudioTempFile.exists()) {
            try { sosAudioTempFile.delete(); } catch (Exception ignored) {}
            sosAudioTempFile = null;
        }
    }

    @Override
    public void onDestroyView() {
        stopSosAudioPlayer();
        if (deviceListener != null) { firebaseHelper.removeDeviceListener(deviceId, deviceListener); deviceListener = null; }
        if (requestListener != null) { firebaseHelper.removeTimeRequestsListener(deviceId, requestListener); requestListener = null; }
        if (instantBlockListener != null) { firebaseHelper.removeInstantBlockListener(deviceId, instantBlockListener); instantBlockListener = null; }
        if (allSettingsListener != null) { firebaseHelper.removeAllDeviceSettingsListener(deviceId, allSettingsListener); allSettingsListener = null; }
        if (appApprovalsRef != null && appApprovalsListener != null) { appApprovalsRef.removeEventListener(appApprovalsListener); appApprovalsListener = null; }
        if (flashlightStateRef != null && flashlightStateListener != null) { flashlightStateRef.removeEventListener(flashlightStateListener); flashlightStateListener = null; }
        super.onDestroyView();
    }

    private void toggleFlashlight() {
        isFlashlightOn = !isFlashlightOn;
        firebaseHelper.sendFlashlightCommand(deviceId, isFlashlightOn, (ok, m) ->
                toast(isFlashlightOn ? "🔦 Flashlight Turned ON" : "🔦 Flashlight Turned OFF"));
    }

    private void toggleGrayscale() {
        isGrayscaleOn = !isGrayscaleOn;
        firebaseHelper.sendGrayscaleCommand(deviceId, isGrayscaleOn, (ok, m) ->
                toast(isGrayscaleOn ? "🌙 Bedtime Grayscale ON" : "🌙 Bedtime Grayscale OFF"));
    }

    private void showLockNoticeDialog() {
        EditText et = new EditText(requireContext());
        et.setHint("ফোন হারিয়ে গেলে সহায়িকা বার্তা (যেমন: এই নম্বরে কল দিন)...");
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("📢 Lockscreen Custom Notice")
                .setView(et)
                .setPositiveButton("Set Notice", (d, w) -> {
                    String msg = et.getText().toString().trim();
                    firebaseHelper.sendLockscreenNotice(deviceId, msg, true, (ok, m) -> toast("Notice Displayed on Child Phone!"));
                })
                .setNeutralButton("Clear Notice", (d, w) ->
                        firebaseHelper.sendLockscreenNotice(deviceId, "", false, (ok, m) -> toast("Notice Cleared!")))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showIntercomDialog() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("🎙️ Live Voice Intercom")
                .setMessage("মাইক দিয়ে ৫ সেকেন্ডের লাইভ অডিও বার্তা পাঠান। শিশুর ফোনের স্পিকারে কল ছাড়াই সরাসরি বেজে উঠবে!")
                .setPositiveButton("🎙️ Record & Send (5s)", (d, w) -> startIntercomRecording())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void startIntercomRecording() {
        if (!isAdded()) return;
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO);
            return;
        }
        toast("🎙️ কথা বলুন (রেকর্ড হচ্ছে)...");
        final File file = new File(requireContext().getCacheDir(), "admin_intercom_" + System.currentTimeMillis() + ".3gp");
        final MediaRecorder rec = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? new MediaRecorder(requireContext())
                : new MediaRecorder();
        try {
            rec.setAudioSource(MediaRecorder.AudioSource.MIC);
            rec.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
            rec.setOutputFile(file.getAbsolutePath());
            rec.prepare();
            rec.start();

            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try {
                    rec.stop();
                } catch (Exception ignored) {
                } finally {
                    try { rec.release(); } catch (Exception ignored) {}
                }
                try {
                    if (file.exists() && file.length() > 200) {
                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        try (FileInputStream fis = new FileInputStream(file)) {
                            byte[] buf = new byte[4096];
                            int n;
                            while ((n = fis.read(buf)) != -1) {
                                baos.write(buf, 0, n);
                            }
                        }
                        String b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
                        firebaseHelper.sendIntercomVoice(deviceId, b64, 5, (ok, msg) -> {
                            if (isAdded()) toast("📢 শিশুর স্পিকারে ভয়েস মেসেজ বেজে উঠেছে!");
                        });
                    }
                } catch (Exception e) {
                    if (isAdded()) toast("ভয়েস পাঠানো যায়নি: " + e.getMessage());
                } finally {
                    try { if (file.exists()) file.delete(); } catch (Exception ignored) {}
                }
            }, 5000L);
        } catch (Exception e) {
            try { rec.release(); } catch (Exception ignored) {}
            try { if (file.exists()) file.delete(); } catch (Exception ignored) {}
            toast("রেকর্ড শুরু করা যায়নি: " + e.getMessage());
        }
    }

    private void showSosAudioDialog() {
        if (!isAdded()) return;
        float d = getResources().getDisplayMetrics().density;
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(Math.round(16 * d), Math.round(8 * d), Math.round(16 * d), Math.round(8 * d));

        ProgressBar pb = new ProgressBar(requireContext());
        container.addView(pb);

        ScrollView scroll = new ScrollView(requireContext());
        LinearLayout list = new LinearLayout(requireContext());
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        container.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.round(320 * d)));

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("🆘 SOS Recorded Audio Clips")
                .setView(container)
                .setPositiveButton("Close", null)
                .setOnDismissListener(dialog -> stopSosAudioPlayer())
                .show();

        FirebaseDatabase.getInstance().getReference("devices").child(deviceId).child("sosAudio")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (!isAdded()) return;
                        pb.setVisibility(View.GONE);
                        class Clip {
                            String date, key, b64;
                            long ts;
                            int dur;
                        }
                        List<Clip> clips = new ArrayList<>();
                        for (DataSnapshot dateSnap : snapshot.getChildren()) {
                            for (DataSnapshot item : dateSnap.getChildren()) {
                                String data = item.child("data").getValue(String.class);
                                if (TextUtils.isEmpty(data)) continue;
                                Clip c = new Clip();
                                c.date = dateSnap.getKey();
                                c.key = item.getKey();
                                c.b64 = data;
                                Long t = item.child("timestamp").getValue(Long.class);
                                Integer du = item.child("durationSec").getValue(Integer.class);
                                c.ts = t != null ? t : 0L;
                                c.dur = du != null ? du : 10;
                                clips.add(c);
                            }
                        }
                        Collections.sort(clips, (a, b) -> Long.compare(b.ts, a.ts));
                        if (clips.isEmpty()) {
                            TextView empty = new TextView(requireContext());
                            empty.setText("কোনো SOS অডিও রেকর্ডিং পাওয়া যায়নি।");
                            empty.setGravity(Gravity.CENTER);
                            empty.setPadding(0, Math.round(24 * d), 0, Math.round(24 * d));
                            list.addView(empty);
                            return;
                        }
                        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault());
                        for (Clip c : clips) {
                            LinearLayout row = new LinearLayout(requireContext());
                            row.setOrientation(LinearLayout.HORIZONTAL);
                            row.setGravity(Gravity.CENTER_VERTICAL);
                            row.setPadding(0, Math.round(6 * d), 0, Math.round(6 * d));

                            TextView tv = new TextView(requireContext());
                            tv.setText("🎙️ " + (c.ts > 0 ? fmt.format(new Date(c.ts)) : c.date) + " (" + c.dur + "s)");
                            tv.setTextColor(0xFF0F172A);
                            tv.setTextSize(13f);
                            row.addView(tv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                            MaterialButton btnPlay = new MaterialButton(requireContext());
                            btnPlay.setText("▶ Play");
                            btnPlay.setOnClickListener(v -> {
                                stopSosAudioPlayer();
                                try {
                                    byte[] bytes = Base64.decode(c.b64, Base64.DEFAULT);
                                    sosAudioTempFile = new File(requireContext().getCacheDir(), "sos_play_" + System.currentTimeMillis() + ".3gp");
                                    try (FileOutputStream fos = new FileOutputStream(sosAudioTempFile)) {
                                        fos.write(bytes);
                                    }
                                    sosAudioPlayer = new MediaPlayer();
                                    sosAudioPlayer.setAudioAttributes(new AudioAttributes.Builder()
                                            .setUsage(AudioAttributes.USAGE_MEDIA)
                                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                            .build());
                                    sosAudioPlayer.setDataSource(sosAudioTempFile.getAbsolutePath());
                                    sosAudioPlayer.setOnCompletionListener(mp -> {
                                        btnPlay.setText("▶ Play");
                                        stopSosAudioPlayer();
                                    });
                                    sosAudioPlayer.prepare();
                                    sosAudioPlayer.start();
                                    btnPlay.setText("⏹ Playing");
                                } catch (Exception e) {
                                    toast("অডিও প্লে করা যায়নি");
                                }
                            });
                            row.addView(btnPlay);
                            list.addView(row);
                        }
                    }

                    @Override public void onCancelled(@NonNull DatabaseError error) {
                        if (isAdded()) pb.setVisibility(View.GONE);
                    }
                });
    }

    private void showAuditLogDialog() {
        if (!isAdded()) return;
        float d = getResources().getDisplayMetrics().density;
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(Math.round(16 * d), Math.round(8 * d), Math.round(16 * d), Math.round(8 * d));

        ProgressBar pb = new ProgressBar(requireContext());
        container.addView(pb);

        ScrollView scroll = new ScrollView(requireContext());
        LinearLayout list = new LinearLayout(requireContext());
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        container.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.round(320 * d)));

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("📜 Anti-Tamper Audit Log")
                .setView(container)
                .setPositiveButton("Close", null)
                .show();

        FirebaseDatabase.getInstance().getReference("devices").child(deviceId).child("auditLog")
                .limitToLast(40)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (!isAdded()) return;
                        pb.setVisibility(View.GONE);
                        class Audit {
                            String type, details;
                            long time;
                        }
                        List<Audit> audits = new ArrayList<>();
                        for (DataSnapshot c : snapshot.getChildren()) {
                            Audit a = new Audit();
                            a.type = c.child("type").getValue(String.class);
                            a.details = c.child("details").getValue(String.class);
                            Long t = c.child("time").getValue(Long.class);
                            a.time = t != null ? t : 0L;
                            audits.add(a);
                        }
                        Collections.sort(audits, (a, b) -> Long.compare(b.time, a.time));
                        if (audits.isEmpty()) {
                            TextView empty = new TextView(requireContext());
                            empty.setText("কোনো টেম্পারিং লগ পাওয়া যায়নি।");
                            empty.setGravity(Gravity.CENTER);
                            empty.setPadding(0, Math.round(24 * d), 0, Math.round(24 * d));
                            list.addView(empty);
                            return;
                        }
                        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault());
                        for (Audit a : audits) {
                            TextView tv = new TextView(requireContext());
                            tv.setText("🚨 " + (a.type != null ? a.type : "ALERT") + "\n"
                                    + (a.details != null ? a.details : "") + "\n"
                                    + (a.time > 0 ? fmt.format(new Date(a.time)) : ""));
                            tv.setTextSize(13f);
                            tv.setTextColor(0xFF0F172A);
                            tv.setPadding(0, Math.round(8 * d), 0, Math.round(8 * d));
                            list.addView(tv);
                        }
                    }

                    @Override public void onCancelled(@NonNull DatabaseError error) {
                        if (isAdded()) pb.setVisibility(View.GONE);
                    }
                });
    }
}