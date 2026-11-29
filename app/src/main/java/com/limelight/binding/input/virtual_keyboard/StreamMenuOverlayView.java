package com.limelight.binding.input.virtual_keyboard;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.limelight.Game;
import com.limelight.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Compact dark in-stream menu overlay for switching layout packs, tuning mouse/overlay settings,
 * toggling keyboard/mouse overlays, and disconnecting or quitting the game.
 */
public class StreamMenuOverlayView extends FrameLayout {

    public interface Host {
        void onSwitchLayoutPack(String packId);
        void onOpenLayoutEditor();
        void onTogglePcKeyboard();
        void onToggleVirtualMouse();
        boolean isPcKeyboardVisible();
        boolean isVirtualMouseVisible();
        int getPcKeyboardOpacity();
        void setPcKeyboardOpacity(int opacityPercent);
        int getMouseOverlayOpacity();
        void setMouseOverlayOpacity(int opacityPercent);
    }

    private final Host host;
    private final int accentColor;

    private TextView packSelectorValue;
    private View packArrow;
    private LinearLayout packListContainer;
    private boolean packListExpanded = false;

    private TextView btnPcKeyboard;
    private TextView btnVirtualMouse;
    private TextView btnTouchpadMode;
    private TextView btnDirectMode;

    private TextView labelSensitivity;
    private VkSliderView sliderSensitivity;
    private TextView labelKbOpacity;
    private VkSliderView sliderKbOpacity;
    private TextView labelMouseOpacity;
    private VkSliderView sliderMouseOpacity;

    public StreamMenuOverlayView(Context context, Host host) {
        super(context);
        this.host = host;
        this.accentColor = VkThemeColors.getAccentColor(context);
        buildUi();
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private GradientDrawable makeBox(int fillColor, int strokeColor, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setStroke(dp(1f), strokeColor);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private void buildUi() {
        setBackgroundColor(0x88000000);
        setClickable(true);
        setFocusable(true);
        setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                hideMenu();
            }
        });

        DisplayMetrics dm = getResources().getDisplayMetrics();
        int cardW = Math.min(dp(360f), Math.round(dm.widthPixels * 0.88f));
        int maxCardH = Math.round(dm.heightPixels * 0.88f);

        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(makeBox(0xF212161D, 0xFF2B323D, 12f));
        card.setPadding(dp(14f), dp(12f), dp(14f), dp(12f));
        card.setClickable(true);
        card.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                // Consume clicks inside the card so the backdrop doesn't dismiss.
            }
        });

        LayoutParams cardLp = new LayoutParams(cardW, LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        addView(card, cardLp);

        // Header
        LinearLayout header = new LinearLayout(getContext());
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        headerLp.bottomMargin = dp(10f);
        card.addView(header, headerLp);

        TextView title = new TextView(getContext());
        title.setText("Stream Menu");
        title.setTextColor(0xFFE6EDF3);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(title, titleLp);

        TextView btnClose = makeButton("✕", 0xFF1B212A, 0xFF30363D, 0xFFE6EDF3);
        btnClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        btnClose.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                hideMenu();
            }
        });
        header.addView(btnClose, new LinearLayout.LayoutParams(dp(30f), dp(30f)));

        // Scrollable content body
        ScrollView scroll = new ScrollView(getContext());
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        // Cap height cleanly on short landscape screens
        int bodyMaxH = Math.max(dp(160f), maxCardH - dp(60f));
        scroll.setLayoutParams(scrollLp);
        card.addView(scroll);

        final LinearLayout body = new LinearLayout(getContext());
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        card.addOnLayoutChangeListener(new OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                int h = bottom - top;
                if (h > maxCardH) {
                    scroll.getLayoutParams().height = bodyMaxH;
                    scroll.requestLayout();
                }
            }
        });

        // 1. Layout Pack Switcher + Edit button
        addSectionLabel(body, "Layout Pack");
        LinearLayout packContainerRow = new LinearLayout(getContext());
        packContainerRow.setOrientation(LinearLayout.HORIZONTAL);
        packContainerRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams packContainerLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        packContainerLp.bottomMargin = dp(6f);
        body.addView(packContainerRow, packContainerLp);

        LinearLayout packRow = new LinearLayout(getContext());
        packRow.setOrientation(LinearLayout.HORIZONTAL);
        packRow.setGravity(Gravity.CENTER_VERTICAL);
        packRow.setBackground(makeBox(0xFF181E27, 0xFF2D3542, 8f));
        packRow.setPadding(dp(10f), dp(8f), dp(10f), dp(8f));
        packRow.setClickable(true);
        packRow.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                packListExpanded = !packListExpanded;
                rebuildPackList();
            }
        });
        LinearLayout.LayoutParams packRowLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        packRowLp.rightMargin = dp(6f);
        packContainerRow.addView(packRow, packRowLp);

        packSelectorValue = new TextView(getContext());
        packSelectorValue.setTextColor(0xFFE6EDF3);
        packSelectorValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        packSelectorValue.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        packRow.addView(packSelectorValue, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        packArrow = new View(getContext()) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path path = new Path();
            {
                p.setStyle(Paint.Style.STROKE);
                p.setColor(0xFF8B949E);
                p.setStrokeWidth(dp(1.6f));
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);
            }
            @Override
            protected void onDraw(Canvas canvas) {
                float w = getWidth();
                float h = getHeight();
                float cx = w * 0.5f;
                float cy = h * 0.5f;
                float dx = w * 0.24f;
                float dy = h * 0.14f;
                path.reset();
                path.moveTo(cx - dx, cy - dy);
                path.lineTo(cx, cy + dy);
                path.lineTo(cx + dx, cy - dy);
                canvas.drawPath(path, p);
            }
        };
        packRow.addView(packArrow, new LinearLayout.LayoutParams(dp(18f), dp(18f)));

        TextView btnNewLayout = makeButton("+ New", 0xFF181E27, 0xFF2D3542, 0xFFE6EDF3);
        btnNewLayout.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        btnNewLayout.setPadding(dp(10f), dp(8f), dp(10f), dp(8f));
        btnNewLayout.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                showCreateLayoutDialog();
            }
        });
        LinearLayout.LayoutParams newBtnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT);
        newBtnLp.rightMargin = dp(6f);
        packContainerRow.addView(btnNewLayout, newBtnLp);

        TextView btnEditLayout = makeButton("Edit", VkThemeColors.withAlpha(accentColor, 0x28), accentColor, 0xFFFFFFFF);
        btnEditLayout.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        btnEditLayout.setPadding(dp(12f), dp(8f), dp(12f), dp(8f));
        btnEditLayout.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                hideMenu();
                host.onOpenLayoutEditor();
            }
        });
        packContainerRow.addView(btnEditLayout, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));

        packListContainer = new LinearLayout(getContext());
        packListContainer.setOrientation(LinearLayout.VERTICAL);
        packListContainer.setVisibility(View.GONE);
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        listLp.bottomMargin = dp(8f);
        body.addView(packListContainer, listLp);

        // 2. Keyboard & mouse toggle
        addSectionLabel(body, "Keyboard & mouse toggle");
        LinearLayout overlayRow = new LinearLayout(getContext());
        overlayRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams overlayRowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        overlayRowLp.bottomMargin = dp(10f);
        body.addView(overlayRow, overlayRowLp);

        btnPcKeyboard = makeToggleChip("Full keyboard");
        btnPcKeyboard.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        btnPcKeyboard.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                host.onTogglePcKeyboard();
                hideMenu();
            }
        });
        LinearLayout.LayoutParams chipLp1 = new LinearLayout.LayoutParams(0, dp(34f), 1.05f);
        chipLp1.rightMargin = dp(5f);
        overlayRow.addView(btnPcKeyboard, chipLp1);

        btnVirtualMouse = makeToggleChip("Mouse");
        btnVirtualMouse.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        btnVirtualMouse.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                host.onToggleVirtualMouse();
                hideMenu();
            }
        });
        LinearLayout.LayoutParams chipLp2 = new LinearLayout.LayoutParams(0, dp(34f), 0.75f);
        chipLp2.rightMargin = dp(5f);
        overlayRow.addView(btnVirtualMouse, chipLp2);

        TextView btnAndroidKb = makeToggleChip("Android keyboard");
        btnAndroidKb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        btnAndroidKb.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                hideMenu();
                if (getContext() instanceof Game) {
                    ((Game) getContext()).toggleKeyboard();
                }
            }
        });
        LinearLayout.LayoutParams chipLp3 = new LinearLayout.LayoutParams(0, dp(34f), 1.20f);
        overlayRow.addView(btnAndroidKb, chipLp3);

        // 3. Mouse Input Mode
        addSectionLabel(body, "Mouse Input Mode");
        LinearLayout modeRow = new LinearLayout(getContext());
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams modeRowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        modeRowLp.bottomMargin = dp(10f);
        body.addView(modeRow, modeRowLp);

        btnTouchpadMode = makeToggleChip("Touchpad");
        btnTouchpadMode.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (getContext() instanceof Game) {
                    ((Game) getContext()).setTouchscreenTrackpad(true);
                    refreshState();
                }
            }
        });
        LinearLayout.LayoutParams mLp1 = new LinearLayout.LayoutParams(0, dp(32f), 1f);
        mLp1.rightMargin = dp(6f);
        modeRow.addView(btnTouchpadMode, mLp1);

        btnDirectMode = makeToggleChip("Direct Touch");
        btnDirectMode.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (getContext() instanceof Game) {
                    ((Game) getContext()).setTouchscreenTrackpad(false);
                    refreshState();
                }
            }
        });
        LinearLayout.LayoutParams mLp2 = new LinearLayout.LayoutParams(0, dp(32f), 1f);
        modeRow.addView(btnDirectMode, mLp2);

        // 4. Sliders (Mouse Sensitivity + PC Keyboard Opacity + Virtual Mouse Opacity)
        labelSensitivity = addSliderLabel(body, "Mouse Sensitivity: 100%");
        sliderSensitivity = addSlider(body, 10, 300, new VkSliderView.OnChangeListener() {
            @Override
            public void onProgressChanged(VkSliderView slider, int progress, boolean fromUser) {
                labelSensitivity.setText("Mouse Sensitivity: " + progress + "%");
                if (fromUser && getContext() instanceof Game) {
                    ((Game) getContext()).setMouseSensitivity(progress);
                }
            }
        });

        labelKbOpacity = addSliderLabel(body, "PC Keyboard Opacity: 100%");
        sliderKbOpacity = addSlider(body, 10, 100, new VkSliderView.OnChangeListener() {
            @Override
            public void onProgressChanged(VkSliderView slider, int progress, boolean fromUser) {
                labelKbOpacity.setText("PC Keyboard Opacity: " + progress + "%");
                if (fromUser) {
                    host.setPcKeyboardOpacity(progress);
                }
            }
        });

        labelMouseOpacity = addSliderLabel(body, "Virtual Mouse Opacity: 100%");
        sliderMouseOpacity = addSlider(body, 10, 100, new VkSliderView.OnChangeListener() {
            @Override
            public void onProgressChanged(VkSliderView slider, int progress, boolean fromUser) {
                labelMouseOpacity.setText("Virtual Mouse Opacity: " + progress + "%");
                if (fromUser) {
                    host.setMouseOverlayOpacity(progress);
                }
            }
        });

        // 5. Session actions
        View divider = new View(getContext());
        divider.setBackgroundColor(0xFF21262D);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1f));
        divLp.topMargin = dp(4f);
        divLp.bottomMargin = dp(10f);
        body.addView(divider, divLp);

        LinearLayout sessionRow = new LinearLayout(getContext());
        sessionRow.setOrientation(LinearLayout.HORIZONTAL);
        body.addView(sessionRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView btnDisconnect = makeButton("Disconnect", 0xFF1B212A, 0xFF30363D, 0xFFE6EDF3);
        btnDisconnect.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                hideMenu();
                if (getContext() instanceof Game) {
                    ((Game) getContext()).disconnectStream();
                }
            }
        });
        LinearLayout.LayoutParams sLp1 = new LinearLayout.LayoutParams(0, dp(36f), 1f);
        sLp1.rightMargin = dp(6f);
        sessionRow.addView(btnDisconnect, sLp1);

        TextView btnQuit = makeButton("Quit Game", 0x33DA3633, 0xFFDA3633, 0xFFFF7B72);
        btnQuit.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                hideMenu();
                if (getContext() instanceof Game) {
                    ((Game) getContext()).quitGameAndDisconnect();
                }
            }
        });
        LinearLayout.LayoutParams sLp2 = new LinearLayout.LayoutParams(0, dp(36f), 1f);
        sessionRow.addView(btnQuit, sLp2);
    }

    private void addSectionLabel(LinearLayout parent, String text) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextColor(0xFF8B949E);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(4f);
        parent.addView(tv, lp);
    }

    private TextView addSliderLabel(LinearLayout parent, String initial) {
        TextView tv = new TextView(getContext());
        tv.setText(initial);
        tv.setTextColor(0xFFE6EDF3);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(2f);
        parent.addView(tv, lp);
        return tv;
    }

    private VkSliderView addSlider(LinearLayout parent, int min, int max, VkSliderView.OnChangeListener listener) {
        VkSliderView slider = new VkSliderView(getContext());
        slider.setMin(min);
        slider.setMax(max);
        slider.setOnChangeListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(26f));
        lp.bottomMargin = dp(8f);
        parent.addView(slider, lp);
        return slider;
    }

    private TextView makeButton(String text, int fillColor, int strokeColor, int textColor) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextColor(textColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(makeBox(fillColor, strokeColor, 8f));
        tv.setClickable(true);
        return tv;
    }

    private TextView makeToggleChip(String text) {
        return makeButton(text, 0xFF181E27, 0xFF2D3542, 0xFF8B949E);
    }

    private void styleToggleChip(TextView chip, boolean active) {
        if (active) {
            chip.setBackground(makeBox(VkThemeColors.withAlpha(accentColor, 0x33), accentColor, 8f));
            chip.setTextColor(0xFFFFFFFF);
        } else {
            chip.setBackground(makeBox(0xFF181E27, 0xFF2D3542, 8f));
            chip.setTextColor(0xFF8B949E);
        }
    }

    private void showCreateLayoutDialog() {
        LinearLayout layout = new LinearLayout(getContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20f), dp(10f), dp(20f), dp(4f));

        final EditText inputName = new EditText(getContext());
        inputName.setHint(R.string.vk_layout_name_hint);
        layout.addView(inputName);

        new AlertDialog.Builder(getContext())
                .setTitle(R.string.vk_create_layout_title)
                .setView(layout)
                .setPositiveButton(R.string.vk_create, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        List<VirtualKeyboardProfileManager.LayoutProfileInfo> existing =
                                VirtualKeyboardProfileManager.getProfiles(getContext());
                        String name = inputName.getText().toString().trim();
                        if (name.isEmpty()) {
                            name = getContext().getString(R.string.vk_custom_layout_name_format, existing.size() + 1);
                        }

                        VirtualKeyboardProfileManager.LayoutProfileInfo created =
                                VirtualKeyboardProfileManager.createProfile(getContext(), name, new ArrayList<VirtualKey>());
                        VirtualKeyboardProfileManager.setActiveProfileId(getContext(), created.id);
                        host.onSwitchLayoutPack(created.id);
                        Toast.makeText(getContext(), getContext().getString(R.string.vk_toast_created, name), Toast.LENGTH_SHORT).show();
                        hideMenu();
                        host.onOpenLayoutEditor();
                    }
                })
                .setNegativeButton(R.string.vk_cancel, null)
                .show();
    }

    private void rebuildPackList() {
        packListContainer.removeAllViews();
        if (packArrow != null) {
            packArrow.setRotation(packListExpanded ? 180f : 0f);
        }
        if (!packListExpanded) {
            packListContainer.setVisibility(View.GONE);
            return;
        }
        packListContainer.setVisibility(View.VISIBLE);
        List<VirtualKeyboardProfileManager.LayoutProfileInfo> packs =
                VirtualKeyboardProfileManager.getProfiles(getContext());
        String activeId = VirtualKeyboardProfileManager.getActiveProfileId(getContext());

        for (final VirtualKeyboardProfileManager.LayoutProfileInfo info : packs) {
            boolean isActive = info.id != null && info.id.equals(activeId);
            TextView row = new TextView(getContext());
            row.setText(isActive ? ("✓  " + info.name) : info.name);
            row.setTextColor(isActive ? 0xFFFFFFFF : 0xFFC9D1D9);
            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            row.setPadding(dp(10f), dp(7f), dp(10f), dp(7f));
            row.setBackground(makeBox(
                    isActive ? VkThemeColors.withAlpha(accentColor, 0x2E) : 0xFF141922,
                    isActive ? accentColor : 0xFF21262D,
                    6f));
            row.setClickable(true);
            row.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    packListExpanded = false;
                    VirtualKeyboardProfileManager.setActiveProfileId(getContext(), info.id);
                    host.onSwitchLayoutPack(info.id);
                    refreshState();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(4f);
            packListContainer.addView(row, lp);
        }
    }

    public void refreshState() {
        String activeId = VirtualKeyboardProfileManager.getActiveProfileId(getContext());
        VirtualKeyboardProfileManager.LayoutProfileInfo activeInfo =
                VirtualKeyboardProfileManager.getProfileInfo(getContext(), activeId);
        packSelectorValue.setText(activeInfo != null ? activeInfo.name : "Default Layout");
        rebuildPackList();

        styleToggleChip(btnPcKeyboard, host.isPcKeyboardVisible());
        styleToggleChip(btnVirtualMouse, host.isVirtualMouseVisible());

        boolean trackpad = !(getContext() instanceof Game) || ((Game) getContext()).isTouchscreenTrackpad();
        styleToggleChip(btnTouchpadMode, trackpad);
        styleToggleChip(btnDirectMode, !trackpad);

        int sens = (getContext() instanceof Game) ? ((Game) getContext()).getMouseSensitivity() : 100;
        sliderSensitivity.setProgress(sens);
        labelSensitivity.setText("Mouse Sensitivity: " + sens + "%");

        int kbOp = host.getPcKeyboardOpacity();
        sliderKbOpacity.setProgress(kbOp);
        labelKbOpacity.setText("PC Keyboard Opacity: " + kbOp + "%");

        int mouseOp = host.getMouseOverlayOpacity();
        sliderMouseOpacity.setProgress(mouseOp);
        labelMouseOpacity.setText("Virtual Mouse Opacity: " + mouseOp + "%");
    }

    public void showMenu() {
        packListExpanded = false;
        refreshState();
        setVisibility(View.VISIBLE);
        bringToFront();
    }

    public void hideMenu() {
        packListExpanded = false;
        setVisibility(View.GONE);
    }

    public void toggleMenu() {
        if (getVisibility() == View.VISIBLE) {
            hideMenu();
        } else {
            showMenu();
        }
    }
}
