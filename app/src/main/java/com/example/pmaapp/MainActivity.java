package com.example.pmaapp;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_CODE = 1;
    private static final int SAMPLE_RATE = 44100;
    private static final int FFT_SIZE = 4096;

    private boolean hasMicrophone;
    private TextView dbTextView;
    private EqualizerView equalizerView;
    private AudioRecord audioRecord;
    private Handler handler = new Handler(Looper.getMainLooper());
    private boolean isRecording = false;
    private Thread recordingThread;
    private Button btnCalibrate;
    private float calibrationOffset = 0f;
    private double lastDb = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        dbTextView    = findViewById(R.id.dbLevel);
        equalizerView = findViewById(R.id.equalizerView);
        btnCalibrate  = findViewById(R.id.btnCalibrate);


        btnCalibrate.setOnClickListener(v -> {
            Intent intent = new Intent(this, CalibrationActivity.class);
            intent.putExtra("current_db", (float) lastDb);
            startActivity(intent);
        });

        hasMicrophone = isMicAvailable();
        if (hasMicrophone) startAnalyzer();
    }

    @Override
    protected void onResume() {
        super.onResume();

        SharedPreferences prefs = getSharedPreferences("PMAAppPrefs", MODE_PRIVATE);
        calibrationOffset = prefs.getFloat(CalibrationActivity.KEY_CALIBRATION_OFFSET, 0f);

        if (hasMicrophone) startAnalyzer();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopAnalyzer();
    }

    private void startAnalyzer() {
        if (isRecording) return;

        int bufferSize = Math.max(
                AudioRecord.getMinBufferSize(SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT),
                FFT_SIZE * 2
        );

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) return;

        audioRecord = new AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
        );

        audioRecord.startRecording();
        isRecording = true;

        recordingThread = new Thread(() -> {
            short[] audioBuffer = new short[FFT_SIZE];
            double[] real = new double[FFT_SIZE];
            double[] imag = new double[FFT_SIZE];

            while (isRecording) {
                int read = audioRecord.read(audioBuffer, 0, FFT_SIZE);
                if (read < FFT_SIZE) continue;

                // Apply Hann window
                for (int i = 0; i < FFT_SIZE; i++) {
                    double window = 0.5 * (1 - Math.cos(2 * Math.PI * i / (FFT_SIZE - 1)));
                    real[i] = audioBuffer[i] * window;
                    imag[i] = 0;
                }

                // Run FFT
                FFT.fft(real, imag);

                // Calculate overall RMS dB
                double sum = 0;
                for (short s : audioBuffer) sum += s * s;
                double rms = Math.sqrt(sum / FFT_SIZE);
                double db = rms > 0 ? 20 * Math.log10(rms) : 0;

                lastDb = db;
                double calibratedDb = db + calibrationOffset;

                // Check calibration state for label
                SharedPreferences prefs = getSharedPreferences("PMAAppPrefs", MODE_PRIVATE);
                boolean isCalibrated = prefs.contains(CalibrationActivity.KEY_CALIBRATION_OFFSET);
                String unit = isCalibrated ? "dB SPL" : "dBFS (uncalibrated)";
                String finalLabel = String.format("%.1f %s", calibratedDb, unit);

                float[] bandLevels = getBandLevels(real, imag);

                handler.post(() -> {
                    dbTextView.setText(finalLabel);
                    equalizerView.updateBands(bandLevels);
                });
            }
        });

        recordingThread.start();
    }

    private float[] getBandLevels(double[] real, double[] imag) {
        int[] freqBands = EqualizerView.getFreqBands();
        float[] levels = new float[freqBands.length];
        double hzPerBin = (double) SAMPLE_RATE / FFT_SIZE;

        for (int b = 0; b < freqBands.length; b++) {
            double freqLow  = b == 0 ? 0 : freqBands[b - 1];
            double freqHigh = freqBands[b];

            int binLow  = (int) (freqLow  / hzPerBin);
            int binHigh = (int) (freqHigh / hzPerBin);
            binHigh = Math.min(binHigh, FFT_SIZE / 2 - 1);

            // Use max magnitude across bins in this band
            double maxMag = 0;
            for (int i = binLow; i <= binHigh; i++) {
                double mag = Math.sqrt(real[i] * real[i] + imag[i] * imag[i]);
                if (mag > maxMag) maxMag = mag;
            }

            double normalized = maxMag / (32767.0 * FFT_SIZE * 0.5);
            double dbBand = 20 * Math.log10(normalized + 1e-9);
            dbBand += calibrationOffset;
            levels[b] = (float) Math.min(1.0, Math.max(0.0, (dbBand + 80) / 80.0));
        }

        return levels;
    }

    private void stopAnalyzer() {
        isRecording = false;
        handler.removeCallbacksAndMessages(null);
        if (recordingThread != null) {
            try { recordingThread.join(500); } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
        if (audioRecord != null) {
            audioRecord.stop();
            audioRecord.release();
            audioRecord = null;
        }
    }

    private boolean isMicAvailable() {
        PackageManager pm = getPackageManager();
        if (!pm.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)) return false;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_CODE);
            return false;
        }
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                hasMicrophone = true;
                startAnalyzer();
            } else {
                dbTextView.setText("Mic permission denied");
            }
        }
    }
}