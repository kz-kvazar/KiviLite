package com.minihome.tv.data;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Скрытые приложения в SharedPreferences. Запись идёт сразу при изменении:
 * если телевизор выключат, выбор не потеряется.
 */
public final class PrefsHiddenApps implements HiddenApps {

    private static final String PREFS = "minihome";
    private static final String KEY = "hidden";

    private final SharedPreferences prefs;
    private final Set<String> hidden = new HashSet<String>();

    public PrefsHiddenApps(Context ctx) {
        prefs = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> saved = prefs.getStringSet(KEY, Collections.<String>emptySet());
        if (saved != null) hidden.addAll(saved);
    }

    @Override
    public Set<String> all() {
        return new HashSet<String>(hidden);
    }

    @Override
    public boolean isHidden(String pkg) {
        return hidden.contains(pkg);
    }

    @Override
    public int size() {
        return hidden.size();
    }

    @Override
    public void hide(String pkg) {
        if (hidden.add(pkg)) save();
    }

    @Override
    public void show(String pkg) {
        if (hidden.remove(pkg)) save();
    }

    @Override
    public boolean retainOnly(Set<String> present) {
        boolean changed = hidden.retainAll(present);
        if (changed) save();
        return changed;
    }

    private void save() {
        prefs.edit().putStringSet(KEY, new HashSet<String>(hidden)).apply();
    }
}
