package com.example.projectcomvis;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import java.util.LinkedList;
import java.util.List;

public class OverlayView extends View {

    // Struktur data kotak
    public static class Box {
        public RectF rect;
        public String label;
        public float score;

        public Box(RectF rect, String label, float score) {
            this.rect = rect;
            this.label = label;
            this.score = score;
        }
    }

    private List<Box> results = new LinkedList<>();
    private Paint boxPaint = new Paint();
    private Paint textPaint = new Paint();

    public OverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        initPaints();
    }

    private void initPaints() {
        // Kuas untuk garis kotak
        boxPaint.setColor(Color.GREEN);
        boxPaint.setStyle(Paint.Style.STROKE);
        boxPaint.setStrokeWidth(8f); // Ketebalan garis

        // Kuas untuk tulisan
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(50f);
        textPaint.setStyle(Paint.Style.FILL);
    }

    public void setResults(List<Box> detectionResults) {
        this.results = detectionResults;
        postInvalidate(); // Perintah gambar ulang layar
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        for (Box box : results) {
            // Logika Warna: Jika label mengandung "drowsy" atau "closed", jadi MERAH
            if (box.label.toLowerCase().contains("drowsy") ||
                    box.label.toLowerCase().contains("closed") ||
                    box.label.toLowerCase().contains("ngantuk")) {
                boxPaint.setColor(Color.RED);
            } else {
                boxPaint.setColor(Color.GREEN);
            }

            // Gambar kotak
            canvas.drawRect(box.rect, boxPaint);

            // Gambar teks label
            String text = String.format("%s %.2f", box.label, box.score);
            canvas.drawText(text, box.rect.left, box.rect.top - 10, textPaint);
        }
    }
}