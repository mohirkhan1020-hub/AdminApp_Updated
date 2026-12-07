package com.example.adminapp.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.MenuItem;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.adminapp.R;
import com.example.adminapp.models.ChildDevice;
import com.example.adminapp.utils.FirebaseHelper;
import com.example.adminapp.utils.PinHelper;
import com.example.adminapp.utils.PrefsHelper;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.List;

public class SettingsActivity extends AppCompatActivity {

    private TextInputEditText etNewPin;
    private FirebaseHelper firebaseHelper;
    private PrefsHelper prefsHelper;
    private String deviceId = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        firebaseHelper = new FirebaseHelper(this);
        prefsHelper = new PrefsHelper(this);
        deviceId = getIntent().getStringExtra(DashboardActivity.EXTRA_DEVICE_ID);
        if (deviceId == null) deviceId = "";

        MaterialToolbar toolbar = findViewById(R.id.toolbarSettings);
        toolbar.setNavigationOnClickListener(v -> finish());
        MenuItem updateItem = toolbar.getMenu().add(0, 9901, 0, "🚀 Child Update");
        updateItem.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 9901) {
                showPublishUpdateDialog();
                return true;
            }
            return false;
        });

        etNewPin = findViewById(R.id.etNewPin);
        MaterialButton btnUpdatePin = findViewById(R.id.btnUpdatePin);
        TextView tvAccountEmail = findViewById(R.id.tvAccountEmail);
        MaterialButton btnLogout = findViewById(R.id.btnLogout);

        etNewPin.setText(prefsHelper.getDefaultPin());
        if (firebaseHelper.getCurrentUser() != null) {
            tvAccountEmail.setText(firebaseHelper.getCurrentUser().getEmail());
        }

        if (btnLogout.getParent() instanceof LinearLayout) {
            LinearLayout parent = (LinearLayout) btnLogout.getParent();
            if (parent.getOrientation() == LinearLayout.VERTICAL) {
                MaterialButton btnPushUpdate = new MaterialButton(this);
                btnPushUpdate.setText("🚀 Push Child App Remote Update");
                btnPushUpdate.setBackgroundColor(0xFF2563EB);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                int m = Math.round(10 * getResources().getDisplayMetrics().density);
                lp.bottomMargin = m;
                btnPushUpdate.setLayoutParams(lp);
                btnPushUpdate.setOnClickListener(v -> showPublishUpdateDialog());
                int idx = parent.indexOfChild(btnLogout);
                parent.addView(btnPushUpdate, Math.max(0, idx));
            }
        }

        loadCurrentPinFromFirebase();

        btnUpdatePin.setOnClickListener(v -> {
            String pin = etNewPin.getText() != null ? etNewPin.getText().toString().trim() : "";
            if (!PinHelper.isValidPin(pin)) {
                etNewPin.setError(getString(R.string.err_invalid_pin));
                return;
            }
            firebaseHelper.savePin(deviceId, pin, (success, msg) -> {
                if (isFinishing() || isDestroyed()) return;
                if (success) {
                    prefsHelper.setDefaultPin(pin);
                    Toast.makeText(this, R.string.msg_pin_updated, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                }
            });
        });

        btnLogout.setOnClickListener(v -> {
            firebaseHelper.logout();
            prefsHelper.clearAll();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    private void showPublishUpdateDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        EditText etVer = new EditText(this);
        etVer.setInputType(InputType.TYPE_CLASS_NUMBER);
        etVer.setHint("New Version Code (e.g. 24)");
        layout.addView(etVer);

        EditText etUrl = new EditText(this);
        etUrl.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        etUrl.setHint("Direct APK Download URL (https://...)");
        layout.addView(etUrl);

        FirebaseDatabase.getInstance().getReference("updates").child("childApp")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot s) {
                        if (isFinishing() || isDestroyed()) return;
                        Object v = s.child("versionCode").getValue();
                        String u = s.child("apkUrl").getValue(String.class);
                        if (v instanceof Number && TextUtils.isEmpty(etVer.getText())) {
                            etVer.setText(String.valueOf(((Number) v).intValue()));
                        }
                        if (!TextUtils.isEmpty(u) && TextUtils.isEmpty(etUrl.getText())) {
                            etUrl.setText(u);
                        }
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) {}
                });

        new MaterialAlertDialogBuilder(this)
                .setTitle("🚀 Push Child App Update")
                .setMessage("ChildApp ব্যাকগ্রাউন্ডে নতুন APK ডাউনলোড করে আপডেট করবে।")
                .setView(layout)
                .setPositiveButton("Publish", (d, w) -> {
                    String verStr = etVer.getText().toString().trim();
                    String url = etUrl.getText().toString().trim();
                    if (TextUtils.isEmpty(verStr) || TextUtils.isEmpty(url)) {
                        Toast.makeText(this, "Version Code এবং APK URL দিন", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        int ver = Integer.parseInt(verStr);
                        firebaseHelper.publishChildAppUpdate(ver, url, (ok, msg) -> {
                            if (!isFinishing() && !isDestroyed()) {
                                Toast.makeText(this,
                                        ok ? "✅ Child App Update Published!" : ("Failed: " + msg),
                                        Toast.LENGTH_LONG).show();
                            }
                        });
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, "সঠিক Version Code দিন", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void loadCurrentPinFromFirebase() {
        if (!TextUtils.isEmpty(deviceId)) {
            firebaseHelper.fetchSettings(deviceId, (limitMin, start, end, pin) -> {
                if (!isFinishing() && !isDestroyed() && PinHelper.isValidPin(pin)) {
                    prefsHelper.setDefaultPin(pin);
                    etNewPin.setText(pin);
                }
            });
        } else {
            firebaseHelper.loadMyChildren(new FirebaseHelper.ChildrenCallback() {
                @Override
                public void onLoaded(List<ChildDevice> devices) {
                    if (isFinishing() || isDestroyed() || devices == null || devices.isEmpty()) return;
                    firebaseHelper.fetchSettings(devices.get(0).getDeviceId(), (limitMin, start, end, pin) -> {
                        if (!isFinishing() && !isDestroyed() && PinHelper.isValidPin(pin)) {
                            prefsHelper.setDefaultPin(pin);
                            etNewPin.setText(pin);
                        }
                    });
                }

                @Override
                public void onError(String message) {}
            });
        }
    }
}