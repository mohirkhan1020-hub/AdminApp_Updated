package com.example.adminapp.fragments;

import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.adminapp.R;
import com.example.adminapp.adapters.AppListAdapter;
import com.example.adminapp.models.AppInfo;
import com.example.adminapp.utils.AdminViewModel;
import com.example.adminapp.utils.FirebaseHelper;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class AppControlFragment extends Fragment {

    private static final String ARG_ID = "arg_id";
    private String deviceId = "";
    private AppListAdapter adapter;
    private ProgressBar progressApps;
    private TextView tvNoApps;
    private FirebaseHelper firebaseHelper;

    public static AppControlFragment newInstance(String deviceId) {
        AppControlFragment f = new AppControlFragment();
        Bundle b = new Bundle();
        b.putString(ARG_ID, deviceId);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_app_control, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) deviceId = getArguments().getString(ARG_ID, "");

        firebaseHelper = new FirebaseHelper(requireContext());
        TextInputEditText etSearch = view.findViewById(R.id.etSearchApps);
        RecyclerView rvApps = view.findViewById(R.id.rvApps);
        progressApps = view.findViewById(R.id.progressApps);
        tvNoApps = view.findViewById(R.id.tvNoApps);
        ExtendedFloatingActionButton fabSave = view.findViewById(R.id.fabSaveBlocklist);

        adapter = new AppListAdapter();
        adapter.setOnAppOptionsClickListener(this::showAppOptionsDialog);
        adapter.setOnBlockToggleListener((app, isBlocked) ->
                firebaseHelper.saveAppControlSettings(deviceId, adapter.getAllApps(), (ok, msg) -> {
                    if (isAdded()) {
                        Toast.makeText(requireContext(),
                                ok ? (app.getAppName() + (isBlocked ? " blocked" : " unblocked")) : msg,
                                Toast.LENGTH_SHORT).show();
                    }
                }));

        rvApps.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvApps.setAdapter(adapter);

        AdminViewModel vm = new ViewModelProvider(this).get(AdminViewModel.class);
        vm.getApps().observe(getViewLifecycleOwner(), apps -> {
            progressApps.setVisibility(View.GONE);
            if (apps == null || apps.isEmpty()) {
                tvNoApps.setVisibility(View.VISIBLE);
            } else {
                tvNoApps.setVisibility(View.GONE);
                adapter.setApps(apps);
            }
        });
        vm.loadApps(deviceId);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                adapter.filter(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        fabSave.setOnClickListener(v ->
                firebaseHelper.saveAppControlSettings(deviceId, adapter.getAllApps(), (ok, msg) -> {
                    if (isAdded()) {
                        Toast.makeText(requireContext(),
                                ok ? getString(R.string.msg_blocklist_saved) : msg,
                                Toast.LENGTH_SHORT).show();
                    }
                }));
    }

    private void showAppOptionsDialog(AppInfo app, int position) {
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        TextView lbl = new TextView(requireContext());
        lbl.setText(R.string.label_daily_app_limit);
        container.addView(lbl);

        EditText etLimit = new EditText(requireContext());
        etLimit.setInputType(InputType.TYPE_CLASS_NUMBER);
        etLimit.setText(String.valueOf(app.getDailyLimitMin()));
        container.addView(etLimit);

        CheckBox cbStudy = new CheckBox(requireContext());
        cbStudy.setText(R.string.cb_mark_study_app);
        cbStudy.setChecked(app.isStudyApp());
        container.addView(cbStudy);

        TextView lblSched = new TextView(requireContext());
        lblSched.setText("⏰ App Schedule Window (HH:mm - HH:mm):");
        lblSched.setPadding(0, 16, 0, 4);
        container.addView(lblSched);

        EditText etSched = new EditText(requireContext());
        etSched.setHint("e.g. 17:00-18:00 (Blank = Anytime)");
        container.addView(etSched);

        final boolean[] schedLoaded = {false};
        DatabaseReference schedRef = FirebaseDatabase.getInstance().getReference("settings")
                .child(deviceId).child("appSchedules")
                .child(FirebaseHelper.sanitizePackageKey(app.getPackageName()));
        schedRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot s) {
                schedLoaded[0] = true;
                if (!isAdded()) return;
                String st = s.child("start").getValue(String.class);
                String en = s.child("end").getValue(String.class);
                if (!TextUtils.isEmpty(st) && !TextUtils.isEmpty(en) && TextUtils.isEmpty(etSched.getText())) {
                    etSched.setText(st + "-" + en);
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError e) {}
        });

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.dialog_app_options_title, app.getAppName()))
                .setView(container)
                .setPositiveButton("Apply", (d, w) -> {
                    String val = etLimit.getText().toString().trim();
                    int mins = 0;
                    if (!TextUtils.isEmpty(val)) {
                        try { mins = Integer.parseInt(val); } catch (NumberFormatException ignored) {}
                    }
                    app.setDailyLimitMin(Math.max(0, mins));
                    app.setStudyApp(cbStudy.isChecked());
                    String schedStr = etSched.getText().toString().trim();
                    if (TextUtils.isEmpty(schedStr)) {
                        if (schedLoaded[0]) schedRef.removeValue();
                    } else if (schedStr.contains("-")) {
                        String[] parts = schedStr.split("-");
                        if (parts.length == 2) {
                            Map<String, Object> map = new HashMap<>();
                            map.put("pkg", app.getPackageName());
                            map.put("start", parts[0].trim());
                            map.put("end", parts[1].trim());
                            map.put("days", "ALL");
                            schedRef.setValue(map);
                        }
                    }
                    adapter.notifyItemChanged(position);
                    firebaseHelper.saveAppControlSettings(deviceId, adapter.getAllApps(), (ok, msg) -> {
                        if (isAdded() && ok) {
                            Toast.makeText(requireContext(), "Saved!", Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}