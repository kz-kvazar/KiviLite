package com.minihome.tv.ui;

import android.content.Context;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridView;

import com.minihome.tv.core.Style;

/**
 * Сетка приложений: пять колонок, ручная прокрутка рядами и обрезка по своим границам.
 *
 * Зачем свой класс:
 * 1) у GridView с clipToPadding(false) ряды, ушедшие за верхнюю кромку, продолжают
 *    рисоваться поверх шапки — клип в dispatchDraw это убирает;
 * 2) до сетки не доходят DPAD_DOWN/UP, поэтому ряд прокручиваем сами — ровно на шаг
 *    ряда, от верха целевой карточки, и только если ряд в этом направлении есть;
 * 3) нижний отступ пересчитывается по числу рядов, иначе при полной прокрутке
 *    от верхнего ряда остаётся полоска в несколько пикселей.
 */
public final class HomeGrid extends GridView {

    /** Что сетка просит у экрана, когда фокус уходит выше первого ряда. */
    public interface Host {
        /** true — экран сам забрал фокус; false — пусть работает обычный поиск фокуса. */
        boolean onUpFromFirstRow();
    }

    private final Style style;
    private Host host;

    public HomeGrid(Context c, Style style) {
        super(c);
        this.style = style;
        setNumColumns(5);
        // Зазор больше роста карточки в выделении (1.10), чтобы соседние не слипались.
        setHorizontalSpacing(style.dp(22));
        setVerticalSpacing(style.dp(10));
        setPadding(style.dp(34), style.dp(10), style.dp(34), style.dp(14));
        setFocusable(true);
        setClipToPadding(false);
        setClipChildren(false);       // выделенная карточка выходит за границы ячейки
        setSelector(new android.graphics.drawable.ColorDrawable(0));  // своя подсветка у карточки
    }

    public void setHost(Host h) {
        host = h;
    }

    /** Ряды, ушедшие за верхнюю кромку, дальше не рисуем: иначе они налезают на шапку. */
    @Override
    protected void dispatchDraw(android.graphics.Canvas c) {
        c.save();
        c.clipRect(0, 0, getWidth(), getHeight());
        super.dispatchDraw(c);
        c.restore();
    }

    /** Шаг одного ряда: высота карточки плюс вертикальный зазор. */
    public int rowPitch() {
        if (getChildCount() == 0) return 0;
        View c = getChildAt(0);
        return c == null ? 0 : c.getHeight() + getVerticalSpacing();
    }

    /**
     * Нижний отступ по числу рядов: при полной прокрутке верхний ряд должен уйти
     * за кромку целиком, иначе от него остаётся полоска. Отступ добавляется только
     * когда список и так прокручивается, — иначе появлялся бы запас в пустоту.
     */
    public void fitRows() {
        android.widget.ListAdapter a = getAdapter();
        if (a == null) return;
        int cols = Math.max(1, getNumColumns());
        int cnt = a.getCount();
        int rows = (cnt + cols - 1) / cols;
        int pitch = rowPitch();
        int h = getHeight();
        int padTop = getPaddingTop();
        int gap = getVerticalSpacing();
        int bottom = style.dp(14);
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

    /**
     * Прокрутить список на один ряд в направлении клавиши, если такой ряд существует.
     * Сдвиг считается от верха целевой карточки: тогда от прежнего ряда не остаётся
     * полоски у кромки, а конец списка AbsListView срезает сам.
     */
    public void scrollByRow(View card, int keyCode) {
        android.widget.ListAdapter a = getAdapter();
        if (a == null || card == null) return;
        int pitch = rowPitch();
        int cols = Math.max(1, getNumColumns());
        int cnt = a.getCount();
        if (pitch <= 0 || cnt <= 0) return;
        Object tag = card.getTag();
        int pos = tag instanceof AppGridAdapter.Holder ? ((AppGridAdapter.Holder) tag).position : -1;
        if (pos < 0) return;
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

    /** Вернуть курсор на прежнее место после перестройки списка и доскроллить карточку в вид. */
    public void focusPosition(final int position, final int count) {
        post(new Runnable() {
            public void run() {
                if (count <= 0) return;
                int p = Math.max(0, Math.min(position, count - 1));
                requestFocus();
                int first = getFirstVisiblePosition();
                int last = first + getChildCount() - 1;
                if (p < first || p > last) {
                    setSelectionFromTop(p, getPaddingTop());
                } else {
                    setSelection(p);
                }
                post(new Runnable() {
                    public void run() {
                        int f = getFirstVisiblePosition();
                        View c = getChildAt(p - f);
                        if (c == null) {
                            setSelectionFromTop(p, getPaddingTop());
                            c = getChildAt(p - getFirstVisiblePosition());
                        }
                        if (c != null) c.requestFocus();
                    }
                });
            }
        });
    }
}
