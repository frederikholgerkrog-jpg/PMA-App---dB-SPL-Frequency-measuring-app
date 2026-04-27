package com.example.pmaapp;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class CalibrationActivity extends AppCompatActivity {

    public static final String KEY_CALIBRATION_OFFSET = "calibration_offset";
    private TextView tvMeasuredDb;
    private EditText etReferenceDb;
    private Button btnSaveCalibration;
    private Button btnResetCalibration;
    private SharedPreferences prefs;
    private float currentMeasuredDb = 0f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_calibration);

        tvMeasuredDb        = findViewById(R.id.tvMeasuredDb);
        etReferenceDb       = findViewById(R.id.etReferenceDb);
        btnSaveCalibration  = findViewById(R.id.btnSaveCalibration);
        btnResetCalibration = findViewById(R.id.btnResetCalibration);

        prefs = getSharedPreferences("PMAAppPrefs", MODE_PRIVATE);

        currentMeasuredDb = getIntent().getFloatExtra("current_db", 0f);

        // Show current offset if already calibrated
        if (prefs.contains(KEY_CALIBRATION_OFFSET)) {
            float existingOffset = prefs.getFloat(KEY_CALIBRATION_OFFSET, 0f);
            tvMeasuredDb.setText(String.format(
                    "App reads: %.1f dB SPL\nCurrent offset: %.1f dB",
                    currentMeasuredDb + existingOffset, existingOffset));
        } else {
            tvMeasuredDb.setText(String.format(
                    "App reads: %.1f dBFS (uncalibrated)", currentMeasuredDb));
        }

        // Save button — calibrate against a flat/unweighted SPL meter
        btnSaveCalibration.setOnClickListener(v -> {
            String input = etReferenceDb.getText().toString();
            if (input.isEmpty()) return;

            float referenceDb = Float.parseFloat(input);
            float offset = referenceDb - currentMeasuredDb;

            prefs.edit().putFloat(KEY_CALIBRATION_OFFSET, offset).apply();

            tvMeasuredDb.setText(String.format(
                    "Saved!\nOffset: %.1f dB\nApp will now read: %.1f dB SPL",
                    offset, currentMeasuredDb + offset));
        });

        // Reset button
        btnResetCalibration.setOnClickListener(v -> {
            prefs.edit().remove(KEY_CALIBRATION_OFFSET).apply();
            etReferenceDb.setText("");
            tvMeasuredDb.setText(String.format(
                    "Calibration reset\nApp reads: %.1f dBFS (uncalibrated)",
                    currentMeasuredDb));
        });
    }
}