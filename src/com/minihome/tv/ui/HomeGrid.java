package com.minihome.tv.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.ColorDrawable;
import android.view.KeyEvent;
import android.view.View;
import android.widget.GridView;
import android.widget.ListAdapter;

import com.minihome.tv.core.Style;

/**
 * Сетка приложений: пять колонок, ручная прокрутка рядами и обрезка по своим границам.
 * Реализует узкий контракт {@link RowScroller} и не зависит от адаптера (принципы I и D).
 */
public final class HomeGrid extends GridView implements RowScroller {

    /** Что сетка просит у экрана, когда фокус уходит выше первого ряда. */
    public interface Host {
        boolean onUpFromFirstRow();
    }

    private final Style style;
    private Host host;
    private int pendingPos;
    private int pendingCount;

    private final Runnable focusChildTask = new Runnable() {
        @Override
        public void run() {
            int p = pendingPos;
            int f = getFirstVisiblePosition();
            View c = getChildAt(p - f);
            if (c == null) {
                setSelectionFromTop(p, getPaddingTop());
                c = getChildAt(p - getFirstVisiblePosition());
            }
            if (c != null) c.requestFocus();
        }
    };

    private final Runnable focusTask = new Runnable() {
        @Override
        public void run() {
            if (pendingCount <= 0) return;
            int p = Math.max(0, Math.min(pendingPos, pendingCount - 1));
            pendingPos = p;
            requestFocus();
            int first = getFirstVisiblePosition();
            int last = first + getChildCount() - 1;
            if (p < first || p > last) {
                setSelectionFromTop(p, getPaddingTop());
            } else {
                setSelection(p);
            }
            removeCallbacks(focusChildTask);
            post(focusChildTask);
        }
    };

    public HomeGrid(Context c, Style style) {
        super(c);
        this.style = style;
        setNumColumns(5);
        setHorizontalSpacing(style.dp(16));
        setVerticalSpacing(style.dp(14));
        setPadding(style.dp(36), style.dp(12), style.dp(36), style.dp(16));
        setFocusable(true);
        setClipToPadding(false);
        setClipChildren(false);
        setSelector(new ColorDrawable(0));
    }

    public void setHost(Host h) {
        host = h;
    }

    @Override
    protected void dispatchDraw(Canvas c) {
        c.save();
        c.clipRect(0, 0, getWidth(), getHeight());
        super.dispatchDraw(c);
        c.restore();
    }

    public int rowPitch() {
        if (getChildCount() == 0) return 0;
        View c = getChildAt(0);
        return c == null ? 0 : c.getHeight() + getVerticalSpacing();
    }

    public void fitRows() {
        ListAdapter a = getAdapter();
        if (a == null) return;
        int cols = Math.max(1, getNumColumns());
        int cnt = a.getCount();
        int rows = (cnt + cols - 1) / cols;
        int pitch = rowPitch();
        int h = getHeight();
        int padTop = getPaddingTop();
        int gap = getVerticalSpacing();
        int bottom = style.dp(16);
        if (pitch > 0 && h > 0 && rows > 0) {
            int rowH = pitch - gap;
            int content = padTop + rows * rowH + (rows - 1) * gap + bottom;
            if (content > h) {
                bottom = Math.max(bottom, h - (rows - 1) * pitch);
            }
        }
        if (getPaddingBottom() != bottom) {
            setPadding(getPaddingLeft(), padTop, getPaddingRight(), bottom);
        }
    }

    @Override
    public void scrollByRow(View card, int pos, int keyCode) {
        ListAdapter a = getAdapter();
        if (a == null || card == null || pos < 0) return;
        int pitch = rowPitch();
        int cols = Math.max(1, getNumColumns());
        int cnt = a.getCount();
        if (pitch <= 0 || cnt <= 0) return;
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (pos + cols < cnt) {
                int need = card.getTop() + pitch - getPaddingTop();
                if (need > 0) scrollListBy(need);
            }
        } else if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            if (pos - cols >= 0) {
                int need = card.getTop() - pitch - getPaddingTop();
                if (need < 0) scrollListBy(need);
            }
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent ev) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP && getSelectedItemPosition() < Math.max(1, getNumColumns())
                && host != null && host.onUpFromFirstRow()) {
            return true;
        }
        return super.onKeyDown(keyCode, ev);
    }

    public void focusPosition(int position, int count) {
        pendingPos = position;
        pendingCount = count;
        removeCallbacks(focusTask);
        removeCallbacks(focusChildTask);
        post(focusTask);
    }
}
