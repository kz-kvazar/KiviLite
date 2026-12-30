package com.minihome.tv.ui;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.minihome.tv.core.Style;
import com.minihome.tv.core.Texts;
import com.minihome.tv.data.HiddenApps;
import com.minihome.tv.model.AppEntry;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;

/**
 * Адаптер сетки приложений: одна карточка — значок и подпись.
 * Зависит от сетки только через узкий контракт {@link RowScroller};
 * общий контур и слушатель фокуса берутся из {@link FocusFx}.
 */
public final class AppGridAdapter extends BaseAdapter {

    public interface Host {
        void onOpen(AppEntry app);
        void onMenu(AppEntry app);
        void onLongMenu(AppEntry app);
    }

    private static final class Holder {
        LinearLayout box;
        ImageView img;
        TextView tv;
        int position;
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
    private final RowScroller scroller;
    private final HiddenApps hidden;
    private final List<AppEntry> apps;
    private final Host host;
    private final ViewOutlineProvider outlineProvider;
    private final View.OnFocusChangeListener focus;

    private final HashMap<String, Drawable> icons = new HashMap<String, Drawable>();

    private boolean editable;
    private Handler handler;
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
            if (code == KeyEvent.KEYCODE_DPAD_DOWN || code == KeyEvent.KEYCODE_DPAD_UP) {
                if (ev.getAction() == KeyEvent.ACTION_DOWN) scroller.scrollByRow(v, h.position, code);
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

    public AppGridAdapter(Context ctx, Style style, RowScroller scroller,
                          List<AppEntry> apps, HiddenApps hidden, Host host) {
        this.ctx = ctx;
        this.style = style;
        this.pm = ctx.getPackageManager();
        this.scroller = scroller;
        this.apps = apps;
        this.hidden = hidden;
        this.host = host;
        this.outlineProvider = Build.VERSION.SDK_INT >= 21 ? FocusFx.roundOutline(style) : null;
        this.focus = FocusFx.listener(style, Style.GRID_FOCUS_SCALE);
    }

    public void setEditable(boolean e) {
        editable = e;
        notifyDataSetChanged();
    }

    public void clearCaches() {
        icons.clear();
    }

    public void retainIcons(Collection<String> present) {
        icons.keySet().retainAll(present);
    }

    public void cancelPendingLong() {
        if (pendingLong != null) {
            handler().removeCallbacks(pendingLong);
            pendingLong = null;
        }
    }

    private Handler handler() {
        if (handler == null) handler = new Handler(Looper.getMainLooper());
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
            ll.setPadding(style.dp(12), style.dp(10), style.dp(12), style.dp(10));
            ll.setTag(h);
            ll.setOnClickListener(click);
            ll.setOnLongClickListener(longClick);
            ll.setOnKeyListener(key);
            ll.setOnFocusChangeListener(focus);
            if (outlineProvider != null) {
                ll.setOutlineProvider(outlineProvider);
                ll.setClipToOutline(false);
            }

            ImageView img = new ImageView(ctx);
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            img.setLayoutParams(new LinearLayout.LayoutParams(style.dp(78), style.dp(78)));
            ll.addView(img);

            TextView tv = new TextView(ctx);
            tv.setTextColor(Style.TEXT_MAIN);
            tv.setTextSize(17f);
            tv.setTypeface(style.fontMedium());
            tv.setLineSpacing(0f, 1.06f);
            tv.setGravity(Gravity.CENTER);
            tv.setMaxLines(2);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tvp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tvp.setMargins(0, style.dp(8), 0, 0);
            ll.addView(tv, tvp);

            h.box = ll;
            h.img = img;
            h.tv = tv;
            convert = ll;
        } else {
            h = (Holder) convert.getTag();
        }

        h.position = position;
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
