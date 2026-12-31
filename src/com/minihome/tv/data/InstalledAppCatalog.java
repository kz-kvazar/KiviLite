package com.minihome.tv.data;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import com.minihome.tv.model.AppEntry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/**
 * Каталог установленных приложений через PackageManager.
 * Поддерживает как Android TV активности ({@code CATEGORY_LEANBACK_LAUNCHER}, в приоритете),
 * так и стандартные ({@code CATEGORY_LAUNCHER}) с дедупликацией по пакету.
 */
public final class InstalledAppCatalog implements AppCatalog, LabelResolver {

    private final Context ctx;
    private final PackageManager pm;
    private final HashSet<String> skip = new HashSet<String>();
    private final HashMap<String, String> labels = new HashMap<String, String>();
    private final HashMap<String, String> lowerNames = new HashMap<String, String>();
    private List<AppEntry> cachedList;
    private final Comparator<AppEntry> byName = new Comparator<AppEntry>() {
        public int compare(AppEntry a, AppEntry b) {
            String la = lowerNames.get(a.pkg);
            String lb = lowerNames.get(b.pkg);
            int c = (la == null ? "" : la).compareTo(lb == null ? "" : lb);
            return c != 0 ? c : a.pkg.compareTo(b.pkg);
        }
    };

    public InstalledAppCatalog(Context ctx, String[] skipPackages) {
        this.ctx = ctx.getApplicationContext();
        this.pm = this.ctx.getPackageManager();
        if (skipPackages != null) {
            Collections.addAll(this.skip, skipPackages);
        }
    }

    @Override
    public List<AppEntry> list() {
        if (cachedList != null) return cachedList;
        List<AppEntry> out = new ArrayList<AppEntry>(32);
        HashSet<String> present = new HashSet<String>(48);
        String self = ctx.getPackageName();

        // 1. Сначала Android TV активности (CATEGORY_LEANBACK_LAUNCHER) — в приоритете на ТВ
        collect(Intent.CATEGORY_LEANBACK_LAUNCHER, true, self, present, out);
        // 2. Затем обычные активности (CATEGORY_LAUNCHER) для пакетов, ещё не попавших в список
        collect(Intent.CATEGORY_LAUNCHER, false, self, present, out);

        Collections.sort(out, byName);
        labels.keySet().retainAll(present);
        lowerNames.keySet().retainAll(present);
        cachedList = Collections.unmodifiableList(out);
        return cachedList;
    }

    private void collect(String category, boolean leanback, String self,
                         HashSet<String> present, List<AppEntry> out) {
        Intent q = new Intent(Intent.ACTION_MAIN);
        q.addCategory(category);
        List<ResolveInfo> found = pm.queryIntentActivities(q, 0);
        if (found == null) return;
        for (int i = 0; i < found.size(); i++) {
            ResolveInfo ri = found.get(i);
            if (ri == null || ri.activityInfo == null) continue;
            String p = ri.activityInfo.packageName;
            if (self.equals(p) || skip.contains(p) || !present.add(p)) continue;
            String label = labelOf(p, ri);
            out.add(new AppEntry(p, label, ri, leanback));
        }
    }

    @Override
    public void invalidate(String pkg) {
        cachedList = null;
        if (pkg == null) {
            labels.clear();
            lowerNames.clear();
        } else {
            labels.remove(pkg);
            lowerNames.remove(pkg);
        }
    }

    @Override
    public String labelOf(String pkg) {
        String cached = labels.get(pkg);
        if (cached != null) return cached;
        try {
            String label = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
            labels.put(pkg, label);
            lowerNames.put(pkg, label.toLowerCase(Locale.ROOT));
            return label;
        } catch (Throwable t) {
            return pkg;
        }
    }

    private String labelOf(String pkg, ResolveInfo ri) {
        String label = labels.get(pkg);
        if (label == null) {
            label = String.valueOf(ri.loadLabel(pm));
            labels.put(pkg, label);
        }
        if (!lowerNames.containsKey(pkg)) lowerNames.put(pkg, label.toLowerCase(Locale.ROOT));
        return label;
    }
}
