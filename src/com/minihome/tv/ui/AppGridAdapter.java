package com.minihome.tv.ui;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.minihome.tv.core.Style;
import com.minihome.tv.core.Texts;
import com.minihome.tv.data.HiddenApps;
import com.minihome.tv.model.AppEntry;

import java.util.HashMap;
import java.util.List;

/**
 * Адаптер сетки приложений: одна карточка — значок и подпись.
 * Слушатели, контур и фон ставятся один раз при создании строки, дальше строка
 * только переиспользуется — так прокрутка не создаёт мусора.
 */
public final class AppGridAdapter extends BaseAdapter {

    /** Что карточка просит у экрана: открыть приложение или показать меню. */
    public interface Host {
        void onOpen(AppEntry app);

        /** Меню по кнопке MENU. */
        void onMenu(AppEntry app);

        /** Меню по удержанию ОК. */
        void onLongMenu(AppEntry app);
    }

    /** Держатель элементов карточки. */
    public static final class Holder {
        public LinearLayout box;
        ImageView img;
        TextView tv;
        public int position;
        String pkg;
        String label;
        boolean bgEdit;
        boolean bgHidden;
        boolean hasBg;
    }

    private static final int LONG_PRESS_MS = 650;

    private final Context ctx;
    private final Style style;
    private final PackageManager pm;
    private final HomeGrid grid;
    private final HiddenApps hidden;
    private final List<AppEntry> apps;
    private final Host host;

    /** Названия в исходном регистре: loadLabel — дорогой вызов, зовём один раз на пакет. */
    private final HashMap<String, String> labels = new HashMap<String, String>();
    private final HashMap<String, Drawable> icons = new HashMap<String, Drawable>();

    private boolean editable;
    private android.os.Handler handler;
    private Runnable pendingLong;
    private boolean menuShown;

    private final View.OnClickListener click = new View.OnClickListener() {
        public void onClick(View v) {
            Holder h = (Holder) v.getTag();
            if (h.position < 0 || h.position >= apps.size()) return;
            AppEntry e = apps.get(h.position);
            if (editable) host.onMenu(e);
            else host.onOpen(e);
        }
    };
    private final View.OnLongClickListener longClick = new View.OnLongClickListener() {
        public boolean onLongClick(View v) {
            Holder h = (Holder) v.getTag();
            if (h.position >= 0 && h.position < apps.size()) host.onMenu(apps.get(h.position));
            return true;
        }
    };
    private final View.OnFocusChangeListener focus = new View.OnFocusChangeListener() {
        public void onFocusChange(View view, boolean has) {
            if (android.os.Build.VERSION.SDK_INT >= 21) view.setElevation(has ? style.dp(6) : 0f);
            if (view.getWidth() > 0) {
                view.setPivotX(view.getWidth() / 2f);
                view.setPivotY(view.getHeight() / 2f);
            }
            // В выделении карточка чуть крупнее; сняли выделение — прежний размер.
            // Без анимации: владелец просил полностью без анимаций. Рост строго из центра.
            float k = has ? Style.GRID_FOCUS_SCALE : 1f;
            view.setScaleX(k);
            view.setScaleY(k);
        }
    };
    /** Пульт: MENU — действия; ОК, удержанное дольше LONG_PRESS_MS, — тоже меню. */
    private final View.OnKeyListener key = new View.OnKeyListener() {
        public boolean onKey(View v, int code, KeyEvent ev) {
            final Holder h = (Holder) v.getTag();
            if (code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_BUTTON_Y
                    || code == KeyEvent.KEYCODE_PROG_RED) {
                if (ev.getAction() == KeyEvent.ACTION_DOWN && h.position >= 0 && h.position < apps.size()) {
                    host.onMenu(apps.get(h.position));
                }
                return true;
            }
            // До сетки DPAD_DOWN/UP не доходят: прокручиваем список сами, без анимации.
            if (code == KeyEvent.KEYCODE_DPAD_DOWN || code == KeyEvent.KEYCODE_DPAD_UP) {
                if (ev.getAction() == KeyEvent.ACTION_DOWN) grid.scrollByRow(v, code);
                return false;
            }
            boolean okKey = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                    || code == KeyEvent.KEYCODE_NUMPAD_ENTER;
            if (!okKey) return false;
            if (ev.getAction() == KeyEvent.ACTION_DOWN) {
                if (pendingLong == null) {
                    final int pos = h.position;
                    menuShown = false;
                    pendingLong = new Runnable() {
                        public void run() {
                            pendingLong = null;
                            menuShown = true;
                            if (pos >= 0 && pos < apps.size()) host.onLongMenu(apps.get(pos));
                        }
                    };
                    handler().postDelayed(pendingLong, LONG_PRESS_MS);
                }
                return false;
            }
            cancelPendingLong();
            if (menuShown) {
                menuShown = false;
                return true;
            }
            return false;
        }
    };

    public AppGridAdapter(Context ctx, Style style, PackageManager pm, HomeGrid grid,
                          List<AppEntry> apps, HiddenApps hidden, Host host) {
        this.ctx = ctx;
        this.style = style;
        this.pm = pm;
        this.grid = grid;
        this.apps = apps;
        this.hidden = hidden;
        this.host = host;
    }

    public void setEditable(boolean e) {
        editable = e;
        notifyDataSetChanged();
    }

    public boolean isEditable() {
        return editable;
    }

    public void clearCaches() {
        icons.clear();
        labels.clear();
    }

    public void retain(String pkg) {
        // Кэши живут, пока приложение в системе; чистку от удалённых делает экран.
    }

    public HashMap<String, Drawable> iconCache() {
        return icons;
    }

    public HashMap<String, String> labelCache() {
        return labels;
    }

    public void cancelPendingLong() {
        if (pendingLong != null) {
            handler().removeCallbacks(pendingLong);
            pendingLong = null;
        }
    }

    private android.os.Handler handler() {
        if (handler == null) handler = new android.os.Handler(android.os.Looper.getMainLooper());
        return handler;
    }

    public int getCount() {
        return apps.size();
    }

    public Object getItem(int p) {
        return apps.get(p);
    }

    public long getItemId(int p) {
        return p;
    }

    public View getView(int position, View convert, ViewGroup parent) {
        Holder h;
        if (convert == null) {
            h = new Holder();
            LinearLayout ll = new LinearLayout(ctx);
            ll.setOrientation(LinearLayout.VERTICAL);
            ll.setGravity(Gravity.CENTER);
            ll.setFocusable(true);
            ll.setClickable(true);
            ll.setLongClickable(true);
            ll.setPadding(style.dp(6), 0, style.dp(6), 0);
            ll.setTag(h);
            ll.setOnClickListener(click);
            ll.setOnLongClickListener(longClick);
            ll.setOnKeyListener(key);
            ll.setOnFocusChangeListener(focus);
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                ll.setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, android.graphics.Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), style.dp(14));
                    }
                });
                ll.setClipToOutline(false);
            }

            ImageView img = new ImageView(ctx);
            img.setLayoutParams(new LinearLayout.LayoutParams(style.dp(96), style.dp(96)));
            ll.addView(img);

            TextView tv = new TextView(ctx);
            tv.setTextColor(Style.TEXT_MAIN);
            tv.setTextSize(20f);
            tv.setGravity(Gravity.CENTER);
            tv.setMaxLines(2);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            ll.addView(tv);

            h.box = ll;
            h.img = img;
            h.tv = tv;
            convert = ll;
        } else {
            h = (Holder) convert.getTag();
        }

        h.position = position;
        // Переиспользованная ячейка могла остаться увеличенной — приводим размер к её фокусу.
        if (h.box.getWidth() > 0 && h.box.getHeight() > 0) {
            h.box.setPivotX(h.box.getWidth() / 2f);
            h.box.setPivotY(h.box.getHeight() / 2f);
        }
        float k = h.box.isFocused() ? Style.GRID_FOCUS_SCALE : 1f;
        h.box.setScaleX(k);
        h.box.setScaleY(k);

        AppEntry e = apps.get(position);
        if (!e.pkg.equals(h.pkg)) {
            h.pkg = e.pkg;
            h.label = e.label;
            Drawable icon = icons.get(e.pkg);
            if (icon == null) {
                icon = e.info.loadIcon(pm);
                icons.put(e.pkg, icon);
            }
            h.img.setImageDrawable(icon);
            h.hasBg = false;
        }
        if (editable) {
            boolean hid = hidden.isHidden(e.pkg);
            h.tv.setText(h.label + (hid ? Texts.of(Texts.HIDDEN_SUFFIX) : ""));
            h.tv.setTextColor(hid ? Style.TEXT_DIM : Style.TEXT_MAIN);
            if (!h.hasBg || !h.bgEdit || h.bgHidden != hid) {
                h.box.setBackgroundDrawable(style.editCard(hid));
                h.bgEdit = true;
                h.bgHidden = hid;
                h.hasBg = true;
            }
        } else {
            h.tv.setText(h.label);
            h.tv.setTextColor(Style.TEXT_MAIN);
            if (!h.hasBg || h.bgEdit) {
                h.box.setBackgroundDrawable(style.appCard());
                h.bgEdit = false;
                h.hasBg = true;
            }
        }
        return h.box;
    }
}
