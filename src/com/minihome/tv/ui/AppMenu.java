package com.minihome.tv.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;

import com.minihome.tv.core.Texts;
import com.minihome.tv.data.HiddenApps;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Контекстное меню приложения и список скрытых. Отдельный класс, потому что это
 * не обязанность экрана: экран только просит показать меню и получает обратно
 * «список изменился» либо текст ошибки.
 */
public final class AppMenu {

    /** Что меню сообщает экрану. */
    public interface Host {
        /** Состав списка изменился (скрыли, вернули) — перестроить сетку. */
        void onListChanged();

        void onError(String message);
    }

    private final Activity activity;
    private final HiddenApps hidden;
    private final Host host;

    public AppMenu(Activity activity, HiddenApps hidden, Host host) {
        this.activity = activity;
        this.hidden = hidden;
        this.host = host;
    }

    /** Меню одного приложения: удалить, скрыть или вернуть на экран. */
    public void showFor(final String pkg, String label, final boolean hid) {
        String[] items = Texts.appMenu(hid);
        new AlertDialog.Builder(activity)
                .setTitle(label)
                .setItems(items, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        if (hid && which == 0) {
                            hidden.show(pkg);
                            host.onListChanged();
                        } else if ((hid && which == 1) || (!hid && which == 0)) {
                            uninstall(pkg);
                        } else if (!hid && which == 1) {
                            hidden.hide(pkg);
                            host.onListChanged();
                        }
                    }
                })
                .show();
    }

    /** Список скрытых приложений: по нажатию — то же меню, но с «вернуть». */
    public void showHiddenList() {
        final List<String> pkgs = new ArrayList<String>(hidden.all());
        Collections.sort(pkgs);
        final String[] labels = new String[pkgs.size()];
        for (int i = 0; i < pkgs.size(); i++) labels[i] = labelOf(pkgs.get(i));
        new AlertDialog.Builder(activity)
                .setTitle(Texts.of(Texts.HIDDEN_TITLE))
                .setItems(labels, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        showFor(pkgs.get(which), labels[which], true);
                    }
                })
                .setNegativeButton(Texts.of(Texts.CANCEL), null)
                .show();
    }

    private void uninstall(String pkg) {
        try {
            Intent del = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg));
            del.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(del);
        } catch (Exception e) {
            host.onError(e.toString());
        }
    }

    private String labelOf(String pkg) {
        try {
            PackageManager pm = activity.getPackageManager();
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
        } catch (Exception e) {
            return pkg;
        }
    }
}
