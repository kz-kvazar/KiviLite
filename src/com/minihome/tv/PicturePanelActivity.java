package com.minihome.tv;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.SoundEffectConstants;
import android.view.Window;

import com.minihome.tv.core.Style;
import com.minihome.tv.picture.PicturePanelView;
import com.minihome.tv.picture.PictureRepository;

/**
 * Контроллер быстрой панели настроек изображения (MVC Controller).
 * Логика базы и вендорского API телевизора вынесена в {@link PictureRepository},
 * оформление Material Design 3 for TV — в {@link PicturePanelView}.
 */
public final class PicturePanelActivity extends Activity implements PicturePanelView.Host {

    /** Аппаратный код кнопки SOURCE на пульте KIVI 43UK32G (общий с SourceKeyService). */
    static final int KEY_SOURCE_TV = 255;

    private static final String EXTRA_CLOSE = "close";
    static volatile boolean visible;

    private PictureRepository repo;
    private PicturePanelView view;

    /** Открывает или закрывает панель без хранения статической ссылки на Activity. */
    public static void toggle(Context ctx) {
        Intent i = new Intent(ctx, PicturePanelActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        if (visible) i.putExtra(EXTRA_CLOSE, true);
        ctx.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_CLOSE, false)) {
            finish();
            return;
        }
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        repo = new PictureRepository(this);
        Style style = new Style(this);
        view = new PicturePanelView(this, style, repo.snapshotValues(), this);
        setContentView(view.root());
        visible = true;
        view.focusFirst();
        refreshFromTv();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null && intent.getBooleanExtra(EXTRA_CLOSE, false)) {
            finish();
            return;
        }
        refreshFromTv();
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
    }

    @Override
    protected void onPause() {
        visible = false;
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        visible = false;
        super.onDestroy();
    }

    private void refreshFromTv() {
        repo.refreshAsync(new PictureRepository.Callback() {
            @Override
            public void onValuesLoaded(int[] values) {
                if (!isFinishing() && !isDestroyed()) view.updateAll(values);
            }
        });
    }

    @Override
    public void onStep(int index, int delta) {
        int updated = repo.step(index, delta);
        view.updateRow(index, updated);
    }

    /** Открывает вендорский экран изображения и звука KIVI/MStar (режим, аспект, звук). */
    @Override
    public void onOpenVendorPicture() {
        try {
            Intent i = new Intent("tv.fun.settings.action.picture");
            i.setComponent(new ComponentName("tv.fun.settings",
                    "tv.fun.settings.picaudio.PicAudioSettingsActivity"));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            finish();
        } catch (Throwable ignored) {
        }
    }

    /** Служебное меню телевизора: область экрана и разрешение. */
    @Override
    public void onOpenVendorDisplay() {
        try {
            Intent i = new Intent();
            i.setComponent(new ComponentName("com.mstar.miscsetting",
                    "com.mstar.miscsetting.activity.MainActivity"));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            finish();
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onDismiss() {
        finish();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent ev) {
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE
                || keyCode == KEY_SOURCE_TV) {
            finish();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            boolean down = keyCode == KeyEvent.KEYCODE_DPAD_DOWN;
            view.root().playSoundEffect(down
                    ? SoundEffectConstants.NAVIGATION_DOWN
                    : SoundEffectConstants.NAVIGATION_UP);
            view.moveFocus(down ? 1 : -1);
            return true;
        }
        return super.onKeyDown(keyCode, ev);
    }
}
