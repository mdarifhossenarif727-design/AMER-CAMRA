package com.amar.camera;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.widget.*;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private final String[] styles = {"সিনেমাটিক", "উজ্জ্বল", "সাদা-কালো", "ভিন্টেজ", "ফ্রেম"};
    private Spinner spinner;
    private ImageView preview;
    private TextView status;
    private Button button;
    private Uri photoUri;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 32);

        spinner = new Spinner(this);
        spinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, styles));
        preview = new ImageView(this);
        status = new TextView(this);
        status.setGravity(Gravity.CENTER);
        status.setText("স্টাইল বেছে ছবি তুলুন");
        button = new Button(this);
        button.setText("ছবি তুলুন");
        button.setOnClickListener(v -> openCamera());

        root.addView(spinner);
        root.addView(preview, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(status);
        root.addView(button);
        setContentView(root);

        if (state != null) photoUri = state.getParcelable("uri");
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putParcelable("uri", photoUri);
    }

    private Uri newImage(String folder) {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, "IMG_" + System.currentTimeMillis() + ".jpg");
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/" + folder);
        return getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
    }

    private void openCamera() {
        try {
            photoUri = newImage("AmarCamera/Original");
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            i.putExtra(MediaStore.EXTRA_OUTPUT, photoUri);
            i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            startActivityForResult(i, 1);
        } catch (Exception e) {
            status.setText("ক্যামেরা খোলা যায়নি: " + e.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != 1 || photoUri == null) return;
        if (result != RESULT_OK) {
            getContentResolver().delete(photoUri, null, null);
            return;
        }
        int style = spinner.getSelectedItemPosition();
        Uri source = photoUri;
        status.setText("ছবি বানানো হচ্ছে...");
        button.setEnabled(false);
        new Thread(() -> {
            try {
                Bitmap out = edit(load(source), style);
                save(out);
                runOnUiThread(() -> {
                    preview.setImageBitmap(out);
                    status.setText("গ্যালারিতে সেভ হয়েছে");
                    button.setEnabled(true);
                });
            } catch (Throwable e) {
                runOnUiThread(() -> {
                    status.setText("সমস্যা হয়েছে: " + e.getMessage());
                    button.setEnabled(true);
                });
            }
        }).start();
    }

    private Bitmap load(Uri uri) throws Exception {
        ImageDecoder.Source s = ImageDecoder.createSource(getContentResolver(), uri);
        return ImageDecoder.decodeBitmap(s, (decoder, info, src) -> {
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            int max = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
            if (max > 3000) {
                float k = 3000f / max;
                decoder.setTargetSize(Math.round(info.getSize().getWidth() * k),
                        Math.round(info.getSize().getHeight() * k));
            }
        });
    }

    private Bitmap edit(Bitmap src, int style) {
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        ColorMatrix m = new ColorMatrix();
        if (style == 0) {
            m.set(new float[]{1.15f,0,0,0,-10,  0,1.05f,0,0,-8,  0,0,0.95f,0,8,  0,0,0,1,0});
        } else if (style == 1) {
            m.set(new float[]{1.1f,0,0,0,18,  0,1.1f,0,0,18,  0,0,1.1f,0,18,  0,0,0,1,0});
        } else if (style == 2) {
            m.setSaturation(0);
        } else if (style == 3) {
            m.setSaturation(0.4f);
            ColorMatrix warm = new ColorMatrix(new float[]{
                    1.1f,0,0,0,15,  0,1.0f,0,0,5,  0,0,0.85f,0,0,  0,0,0,1,0});
            m.postConcat(warm);
        }
        p.setColorFilter(new ColorMatrixColorFilter(m));
        c.drawBitmap(src, 0, 0, p);
        if (style == 4) {
            float w = Math.min(out.getWidth(), out.getHeight()) * 0.05f;
            Paint frame = new Paint();
            frame.setStyle(Paint.Style.STROKE);
            frame.setColor(Color.WHITE);
            frame.setStrokeWidth(w);
            c.drawRect(w / 2, w / 2, out.getWidth() - w / 2, out.getHeight() - w / 2, frame);
        }
        return out;
    }

    private void save(Bitmap bitmap) throws Exception {
        Uri uri = newImage("AmarCamera");
        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, os);
        }
    }
}
