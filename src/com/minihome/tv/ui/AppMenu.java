package com.minihome.tv.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;

import com.minihome.tv.core.Texts;
import com.minihome.tv.data.LabelResolver;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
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

    private static final class HiddenItem {
        final String pkg;
        final String label;

        HiddenItem(String pkg, String label) {
            this.pkg = pkg;
            this.label = label;
        }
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
        if (activity.isFinishing() || activity.isDestroyed()) return;
        String[] items = Texts.appMenu(hid);
        new AlertDialog.Builder(activity, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(label)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) host.onToggleHidden(pkg, hid);
                    }
                })
                .show();
    }

    /** Список скрытых приложений, отсортированный по локализованному названию. */
    public void showHiddenList(List<String> hiddenPkgs) {
        if (hiddenPkgs == null || hiddenPkgs.isEmpty()) return;
        if (activity.isFinishing() || activity.isDestroyed()) return;
        final List<HiddenItem> items = new ArrayList<HiddenItem>(hiddenPkgs.size());
        for (int i = 0; i < hiddenPkgs.size(); i++) {
            String pkg = hiddenPkgs.get(i);
            items.add(new HiddenItem(pkg, labels.labelOf(pkg)));
        }
        final Collator collator = Collator.getInstance(Texts.locale());
        collator.setStrength(Collator.PRIMARY);
        Collections.sort(items, new Comparator<HiddenItem>() {
            @Override
            public int compare(HiddenItem a, HiddenItem b) {
                int c = collator.compare(a.label, b.label);
                return c != 0 ? c : a.pkg.compareTo(b.pkg);
            }
        });
        final String[] names = new String[items.size()];
        for (int i = 0; i < items.size(); i++) names[i] = items.get(i).label;
        new AlertDialog.Builder(activity, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(Texts.of(Texts.HIDDEN_TITLE))
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        HiddenItem item = items.get(which);
                        showFor(item.pkg, item.label, true);
                    }
                })
                .setNegativeButton(Texts.of(Texts.CANCEL), null)
                .show();
    }
}
