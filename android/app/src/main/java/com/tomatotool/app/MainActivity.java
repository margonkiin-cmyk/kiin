package com.tomatotool.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Parcelable;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_FILE_CHOOSER = 1001;
    private static final int REQ_WRITE_PERM = 1002;

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private boolean pageLoaded = false;
    private final List<Uri> pendingShareUris = new ArrayList<>();
    private long lastBackPressMs = 0L;

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            getWindow().setStatusBarColor(0xFF0F1115);
            getWindow().setNavigationBarColor(0xFF0F1115);
        }

        webView = new WebView(this);
        webView.setBackgroundColor(0xFF0F1115);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);

        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                pageLoaded = true;
                flushPendingShares();
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(
                    WebView webView,
                    ValueCallback<Uri[]> filePathCallback,
                    FileChooserParams fileChooserParams
            ) {
                if (MainActivity.this.filePathCallback != null) {
                    MainActivity.this.filePathCallback.onReceiveValue(null);
                }
                MainActivity.this.filePathCallback = filePathCallback;

                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);

                String[] acceptTypes = fileChooserParams != null ? fileChooserParams.getAcceptTypes() : null;
                boolean wantsImagesOnly = false;
                if (acceptTypes != null && acceptTypes.length > 0) {
                    for (String t : acceptTypes) {
                        if (t != null && t.startsWith("image/")) {
                            wantsImagesOnly = true;
                            break;
                        }
                    }
                }
                intent.setType(wantsImagesOnly ? "image/*" : "*/*");

                try {
                    startActivityForResult(Intent.createChooser(intent, "选择图片或 .image / HEIC 文件"), REQ_FILE_CHOOSER);
                } catch (Exception e) {
                    MainActivity.this.filePathCallback = null;
                    Toast.makeText(MainActivity.this, "无法打开文件选择器", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }
        });

        webView.loadUrl("file:///android_asset/index.html");
        collectShareIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        collectShareIntent(intent);
        if (pageLoaded) {
            flushPendingShares();
        }
    }

    private void collectShareIntent(Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_SEND.equals(action)) {
            Uri uri = getParcelableExtraCompat(intent, Intent.EXTRA_STREAM, Uri.class);
            if (uri != null) pendingShareUris.add(uri);
        } else if (Intent.ACTION_SEND_MULTIPLE.equals(action)) {
            ArrayList<Uri> uris = getParcelableArrayListExtraCompat(intent, Intent.EXTRA_STREAM, Uri.class);
            if (uris != null) pendingShareUris.addAll(uris);
        }
    }

    @SuppressWarnings("deprecation")
    private <T extends Parcelable> T getParcelableExtraCompat(Intent intent, String name, Class<T> clazz) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return intent.getParcelableExtra(name, clazz);
        }
        return intent.getParcelableExtra(name);
    }

    @SuppressWarnings("deprecation")
    private <T extends Parcelable> ArrayList<T> getParcelableArrayListExtraCompat(Intent intent, String name, Class<T> clazz) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return intent.getParcelableArrayListExtra(name, clazz);
        }
        return intent.getParcelableArrayListExtra(name);
    }

    private void flushPendingShares() {
        if (pendingShareUris.isEmpty()) return;
        final List<Uri> batch = new ArrayList<>(pendingShareUris);
        pendingShareUris.clear();

        new Thread(() -> {
            for (Uri uri : batch) {
                try {
                    byte[] bytes = readAllBytes(uri);
                    if (bytes == null || bytes.length == 0) continue;
                    String name = queryFileName(uri);
                    String mime = getContentResolver().getType(uri);
                    if (mime == null) mime = "application/octet-stream";
                    String b64 = Base64.encodeToString(bytes, Base64.NO_WRAP);

                    final String js = "window.__receiveAndroidSharedFile("
                            + JSONObject.quote(name) + ","
                            + JSONObject.quote(b64) + ","
                            + JSONObject.quote(mime) + ");";
                    runOnUiThread(() -> {
                        if (webView != null) webView.evaluateJavascript(js, null);
                    });
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    private byte[] readAllBytes(Uri uri) throws Exception {
        try (InputStream in = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (in == null) return null;
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        }
    }

    private String queryFileName(Uri uri) {
        String name = "分享图片.png";
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String found = c.getString(idx);
                    if (found != null && !found.trim().isEmpty()) name = found;
                }
            }
        } catch (Exception ignored) {
        }
        return name;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE_CHOOSER) {
            if (filePathCallback == null) return;
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                ClipData clip = data.getClipData();
                if (clip != null && clip.getItemCount() > 0) {
                    results = new Uri[clip.getItemCount()];
                    for (int i = 0; i < clip.getItemCount(); i++) {
                        results[i] = clip.getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (webView != null) {
            webView.evaluateJavascript(
                    "(window.__handleAndroidBack && window.__handleAndroidBack()) ? '1' : '0'",
                    val -> {
                        if ("\"1\"".equals(val) || "1".equals(val)) return;
                        long now = System.currentTimeMillis();
                        if (now - lastBackPressMs < 2000) {
                            finish();
                        } else {
                            lastBackPressMs = now;
                            Toast.makeText(MainActivity.this, "再按一次返回退出番茄图工坊", Toast.LENGTH_SHORT).show();
                        }
                    }
            );
        } else {
            super.onBackPressed();
        }
    }

    private class AndroidBridge {

        /**
         * 安卓原生离线硬解 HEIC / HEIF / WebP / AVIF / 任意图片，无损转 PNG Base64 返回给前端
         */
        @JavascriptInterface
        public String decodeImageToPngBase64(String base64Input) {
            try {
                byte[] raw = Base64.decode(base64Input, Base64.DEFAULT);
                Bitmap bmp;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.Source source = ImageDecoder.createSource(ByteBuffer.wrap(raw));
                    bmp = ImageDecoder.decodeBitmap(source, (decoder, info, src) ->
                            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE)
                    );
                } else {
                    bmp = BitmapFactory.decodeByteArray(raw, 0, raw.length);
                }
                if (bmp == null) return "ERR:DECODE_NULL";

                ByteArrayOutputStream out = new ByteArrayOutputStream();
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
                bmp.recycle();
                return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
            } catch (Exception e) {
                return "ERR:" + e.getMessage();
            }
        }

        /**
         * 一键直接保存到手机系统相册（Pictures/番茄图工坊）
         */
        @JavascriptInterface
        public String saveToGallery(String base64Data, String filename, String mimeType) {
            try {
                byte[] bytes = Base64.decode(base64Data, Base64.DEFAULT);
                String safeName = (filename == null || filename.trim().isEmpty())
                        ? ("tomato_" + System.currentTimeMillis() + ".png")
                        : filename.replaceAll("[\\\\/:*?\"<>|]", "_");
                String safeMime = (mimeType == null || mimeType.isEmpty()) ? "image/png" : mimeType;

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Images.Media.DISPLAY_NAME, safeName);
                    values.put(MediaStore.Images.Media.MIME_TYPE, safeMime);
                    values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/番茄图工坊");
                    values.put(MediaStore.Images.Media.IS_PENDING, 1);

                    Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                    if (uri == null) return "ERR:INSERT_FAILED";

                    try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                        if (out == null) return "ERR:STREAM_NULL";
                        out.write(bytes);
                        out.flush();
                    }
                    values.clear();
                    values.put(MediaStore.Images.Media.IS_PENDING, 0);
                    getContentResolver().update(uri, values, null, null);
                    return "OK:相册/番茄图工坊/" + safeName;
                } else {
                    if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_WRITE_PERM);
                        return "ERR:NEED_PERMISSION";
                    }
                    File dir = new File(
                            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                            "番茄图工坊"
                    );
                    if (!dir.exists()) dir.mkdirs();
                    File outFile = new File(dir, safeName);
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        fos.write(bytes);
                        fos.flush();
                    }
                    MediaScannerConnection.scanFile(
                            MainActivity.this,
                            new String[]{outFile.getAbsolutePath()},
                            new String[]{safeMime},
                            null
                    );
                    return "OK:相册/番茄图工坊/" + safeName;
                }
            } catch (Exception e) {
                return "ERR:" + e.getMessage();
            }
        }
    }
}
