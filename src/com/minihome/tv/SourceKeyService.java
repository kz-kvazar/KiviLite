package com.minihome.tv;

import android.accessibilityservice.AccessibilityService;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import java.io.File;
import java.io.FileOutputStream;

/**
 * Перехват кнопки SOURCE на пульте (код 255 на KIVI 43UK32G).
 * Открывает и закрывает {@link PicturePanelActivity} поверх любого экрана.
 * Не создаёт потоков на каждое нажатие и не наращивает лог-файл на диске.
 */
public final class SourceKeyService extends AccessibilityService {

    private static final int KEY_SOURCE_TV = 255;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        if (event.getKeyCode() != KEY_SOURCE_TV) return false;
        if (event.getAction() != KeyEvent.ACTION_UP) return true;
        try {
            PicturePanelActivity.toggle(this);
        } catch (Throwable t) {
            logLastError("не смог переключить панель: " + t);
        }
        return true;
    }

    /** Пишет только последнюю ошибку (перезапись файла, try-with-resources). */
    private void logLastError(String msg) {
        File f = new File(getFilesDir(), "sourcekey.txt");
        try (FileOutputStream out = new FileOutputStream(f, false)) {
            out.write((msg + "\n").getBytes("UTF-8"));
        } catch (Throwable ignored) {
        }
    }
}
