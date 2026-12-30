package com.minihome.tv.ui;

import android.view.View;

/**
 * Узкий контракт прокрутки сетки на один ряд по клавише вверх/вниз.
 * Разрывает циклическую зависимость между HomeGrid и AppGridAdapter (I, D).
 */
public interface RowScroller {

    void scrollByRow(View card, int position, int keyCode);
}
