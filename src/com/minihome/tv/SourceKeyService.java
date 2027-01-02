package com.minihome.tv;

import android.accessibilityservice.AccessibilityService;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/**
 * Перехват кнопки SOURCE на пульте (код 255 на KIVI 43UK32G).
 * Открывает и закрывает {@link PicturePanelActivity} поверх любого экрана.
 * Не создаёт потоков на каждое нажатие и не пишет файлы на флеш-память ТВ.
 */
public final class SourceKeyService extends AccessibilityService {

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        if (event.getKeyCode() != PicturePanelActivity.KEY_SOURCE_TV) return false;
        if (event.getAction() != KeyEvent.ACTION_UP) return true;
        try {
            PicturePanelActivity.toggle(this);
        } catch (Throwable ignored) {
        }
        return true;
    }
}
