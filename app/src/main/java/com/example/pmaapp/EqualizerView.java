package com.example.pmaapp;

import static android.opengl.ETC1.getHeight;
import static android.opengl.ETC1.getWidth;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

public class EqualizerView extends View {

    private float[] barHeights;
    private String[] labels;
    private Paint barPaint;
    private Paint labelPaint;
    private Paint bgPaint;

    // Standard equalizer bands in Hz
    private static final int[] FREQ_BANDS = {
            32, 64, 125, 250, 500, 1000, 2000, 4000, 8000, 16000
    };

    public EqualizerView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        barHeights = new float[FREQ_BANDS.length];
        labels = new String[]{"32", "64", "125", "250", "500", "1K", "2K", "4K", "8K", "16K"};

        barPaint = new Paint();
        barPaint.setColor(Color.GREEN);
        barPaint.setStyle(Paint.Style.FILL);

        labelPaint = new Paint();
        labelPaint.setColor(Color.WHITE);
        labelPaint.setTextSize(28f);
        labelPaint.setTextAlign(Paint.Align.CENTER);

        bgPaint = new Paint();
        bgPaint.setColor(Color.TRANSPARENT);
        bgPaint.setStyle(Paint.Style.FILL);
    }

    // Call this from MainActivity with new FFT magnitudes
    public void updateBands(float[] newHeights) {
        for (int i = 0; i < barHeights.length; i++) {
            // Smooth the bar animation
            barHeights[i] = barHeights[i] * 0.7f + newHeights[i] * 0.3f;
        }
        postInvalidate(); // Redraw on UI thread
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int width = getWidth();
        int height = getHeight();
        int labelHeight = 50;
        int drawHeight = height - labelHeight;

        // Black background
        canvas.drawRect(0, 0, width, height, bgPaint);

        int numBars = FREQ_BANDS.length;
        float barWidth = (float) width / numBars;
        float gap = barWidth * 0.15f;

        for (int i = 0; i < numBars; i++) {
            float left = i * barWidth + gap;
            float right = (i + 1) * barWidth - gap;
            float barH = barHeights[i] * drawHeight;
            float top = drawHeight - barH;

            // Color gradient: green → yellow → red based on height
            float ratio = barHeights[i];
            int r = (int) Math.min(255, ratio * 2 * 255);
            int g = (int) Math.min(255, (1 - ratio) * 2 * 255);
            barPaint.setColor(Color.rgb(r, g, 50));

            canvas.drawRoundRect(left, top, right, drawHeight, 8, 8, barPaint);

            // Draw Hz label below bar
            canvas.drawText(labels[i], i * barWidth + barWidth / 2,
                    height - 10, labelPaint);
        }
    }

    public static int[] getFreqBands() {
        return FREQ_BANDS;
    }
}