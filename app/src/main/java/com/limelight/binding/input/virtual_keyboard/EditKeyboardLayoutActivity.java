package com.limelight.binding.input.virtual_keyboard;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

public class EditKeyboardLayoutActivity extends Activity {

    private static final int REQUEST_PICK_IMAGE = 1001;

    public static class KeyOption {
        final String name;
        final VirtualKey.KeyType type;
        final int code;

        KeyOption(String name, VirtualKey.KeyType type, int code) {
            this.name = name;
            this.type = type;
            this.code = code;
        }
    }

    private VirtualKeyboardEditorView editorView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        hideSystemBars();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                getWindow().getAttributes().layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            } catch (Throwable ignored) {}
        }

        String layoutId = getIntent().getStringExtra(ManageKeyboardLayoutsActivity.EXTRA_LAYOUT_ID);
        editorView = new VirtualKeyboardEditorView(this, layoutId, new VirtualKeyboardEditorView.Host() {
            @Override
            public boolean isInStreamMode() {
                return false;
            }

            @Override
            public void onRequestCloseEditor() {
                finish();
            }

            @Override
            public void onRequestPickImage() {
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.setType("image/*");
                startActivityForResult(intent, REQUEST_PICK_IMAGE);
            }

            @Override
            public void onPlayablePreviewChanged(boolean active) {
            }
        });
        setContentView(editorView);
    }

    private void hideSystemBars() {
        View decorView = getWindow().getDecorView();
        decorView.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        );
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemBars();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemBars();
    }

    @Override
    public void onBackPressed() {
        if (editorView != null && editorView.handleBackPressed()) {
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PICK_IMAGE && resultCode == RESULT_OK && data != null && editorView != null) {
            editorView.onBackgroundImagePicked(data.getData());
        }
    }
}
