package com.minihome.tv.fx;

import android.graphics.Bitmap;

/**
 * Необязательный контракт для погодных слоёв, использующих текущий кадр фона
 * (например, для оптического преломления цвета сияния внутри капель на стекле).
 */
public interface BackdropAware {
    void setBackdrop(Bitmap backdrop);
}
