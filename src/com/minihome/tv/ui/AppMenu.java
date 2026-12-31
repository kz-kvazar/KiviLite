package com.minihome.tv.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;

import com.minihome.tv.core.Texts;
import com.minihome.tv.data.LabelResolver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Контекстное меню приложения и список скрытых (чистый View по MVC).
 * Не изменяет модель напрямую — передаёт действие контроллеру через {@link Host}.
 */
public final class AppMenu {

    /** События, которые диалог возвращает контроллеру. */
    public interface Host {
        void onToggleHidden(String pkg, boolean wasHidden);
    }

    private final Activity activity;
    private final LabelResolver labels;
    private final Host host;

    public AppMenu(Activity activity, LabelResolver labels, Host host) {
        this.activity = activity;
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
                        if (which == 0) host.onToggleHidden(pkg, hid);
                    }
                })
                .show();
    }

    /** Список скрытых приложений: получает готовый снимок пакетов из контроллера. */
    public void showHiddenList(List<String> hiddenPkgs) {
        final List<String> pkgs = new ArrayList<String>(hiddenPkgs);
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
