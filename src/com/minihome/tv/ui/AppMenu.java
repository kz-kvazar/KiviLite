package com.minihome.tv.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;

import com.minihome.tv.core.Texts;
import com.minihome.tv.data.HiddenApps;
import com.minihome.tv.data.LabelResolver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Контекстное меню приложения и список скрытых.
 * На главном экране разрешены только скрытие и возврат; удаление с пульта отключено.
 */
public final class AppMenu {

    /** Что меню сообщает экрану. */
    public interface Host {
        /** Состав списка изменился (скрыли или вернули) — перестроить сетку. */
        void onListChanged();
    }

    private final Activity activity;
    private final HiddenApps hidden;
    private final LabelResolver labels;
    private final Host host;

    public AppMenu(Activity activity, HiddenApps hidden, LabelResolver labels, Host host) {
        this.activity = activity;
        this.hidden = hidden;
        this.labels = labels;
        this.host = host;
    }

    /** Меню одного приложения: только скрыть или вернуть на главный экран. */
    public void showFor(final String pkg, String label, final boolean hid) {
        String[] items = Texts.appMenu(hid);
        new AlertDialog.Builder(activity, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(label)
                .setItems(items, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            if (hid) hidden.show(pkg);
                            else hidden.hide(pkg);
                            host.onListChanged();
                        }
                    }
                })
                .show();
    }

    /** Список скрытых приложений: по нажатию — меню возврата на экран. */
    public void showHiddenList() {
        final List<String> pkgs = new ArrayList<String>(hidden.all());
        Collections.sort(pkgs);
        final String[] names = new String[pkgs.size()];
        for (int i = 0; i < pkgs.size(); i++) names[i] = labels.labelOf(pkgs.get(i));
        new AlertDialog.Builder(activity, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(Texts.of(Texts.HIDDEN_TITLE))
                .setItems(names, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        showFor(pkgs.get(which), names[which], true);
                    }
                })
                .setNegativeButton(Texts.of(Texts.CANCEL), null)
                .show();
    }
}
