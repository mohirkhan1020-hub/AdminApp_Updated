package com.example.adminapp.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.adminapp.R;
import com.example.adminapp.utils.FirebaseHelper;
import com.example.adminapp.utils.PinHelper;
import com.example.adminapp.utils.PrefsHelper;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class SettingsActivity extends AppCompatActivity {

    private TextInputEditText etNewPin, etUpdateVersionCode, etUpdateApkUrl;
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

        etNewPin = findViewById(R.id.etNewPin);
        MaterialButton btnUpdatePin = findViewById(R.id.btnUpdatePin);
        etUpdateVersionCode = findViewById(R.id.etUpdateVersionCode);
        etUpdateApkUrl = findViewById(R.id.etUpdateApkUrl);
        MaterialButton btnPushChildUpdate = findViewById(R.id.btnPushChildUpdate);
        TextView tvAccountEmail = findViewById(R.id.tvAccountEmail);
        MaterialButton btnLogout = findViewById(R.id.btnLogout);

        etNewPin.setText(prefsHelper.getDefaultPin());
        if (firebaseHelper.getCurrentUser() != null) {
            tvAccountEmail.setText(firebaseHelper.getCurrentUser().getEmail());
        }

        btnUpdatePin.setOnClickListener(v -> {
            String pin = etNewPin.getText() != null ? etNewPin.getText().toString().trim() : "";
            if (!PinHelper.isValidPin(pin)) {
                etNewPin.setError(getString(R.string.err_invalid_pin));
                return;
            }
            firebaseHelper.savePin(deviceId, pin, (success, msg) -> {
                if (success) {
                    prefsHelper.setDefaultPin(pin);
                    Toast.makeText(this, R.string.msg_pin_updated, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                }
            });
        });

        FirebaseDatabase.getInstance().getReference("updates").child("childApp")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (isFinishing() || isDestroyed()) return;
                        Object v = snapshot.child("versionCode").getValue();
                        String url = snapshot.child("apkUrl").getValue(String.class);
                        if (v instanceof Number && etUpdateVersionCode != null) {
                            etUpdateVersionCode.setText(String.valueOf(((Number) v).intValue()));
                        }
                        if (!TextUtils.isEmpty(url) && etUpdateApkUrl != null) {
                            etUpdateApkUrl.setText(url);
                        }
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) {}
                });

        if (btnPushChildUpdate != null) {
            btnPushChildUpdate.setOnClickListener(v -> {
                String verStr = etUpdateVersionCode.getText() != null ? etUpdateVersionCode.getText().toString().trim() : "";
                String url = etUpdateApkUrl.getText() != null ? etUpdateApkUrl.getText().toString().trim() : "";
                if (TextUtils.isEmpty(verStr) || TextUtils.isEmpty(url)) {
                    Toast.makeText(this, "Version Code এবং APK Download URL দিন", Toast.LENGTH_SHORT).show();
                    return;
                }
                try {
                    int verCode = Integer.parseInt(verStr);
                    firebaseHelper.publishChildAppUpdate(verCode, url, (ok, msg) -> {
                        if (!isFinishing()) {
                            Toast.makeText(this, ok ? "অটো-আপডেট কমান্ড পাঠানো হয়েছে!" : msg, Toast.LENGTH_LONG).show();
                        }
                    });
                } catch (NumberFormatException e) {
                    Toast.makeText(this, "সঠিক সংখ্যায় Version Code দিন", Toast.LENGTH_SHORT).show();
                }
            });
        }

        btnLogout.setOnClickListener(v -> {
            firebaseHelper.logout();
            prefsHelper.clearAll();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }
}
