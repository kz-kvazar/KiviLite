package com.minihome.tv.data;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import com.minihome.tv.core.Sources;
import com.minihome.tv.model.AppEntry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/**
 * Каталог установленных приложений через PackageManager. Подписи кэшируются
 * и отдаются также по узкому контракту {@link LabelResolver}.
 */
public final class InstalledAppCatalog implements AppCatalog, LabelResolver {

    private final Context ctx;
    private final PackageManager pm;
    private final HashMap<String, String> labels = new HashMap<String, String>();
    private final HashMap<String, String> lowerNames = new HashMap<String, String>();
    private final Comparator<AppEntry> byName = new Comparator<AppEntry>() {
        public int compare(AppEntry a, AppEntry b) {
            String la = lowerNames.get(a.pkg);
            String lb = lowerNames.get(b.pkg);
            int c = (la == null ? "" : la).compareTo(lb == null ? "" : lb);
            return c != 0 ? c : a.pkg.compareTo(b.pkg);
        }
    };

    public InstalledAppCatalog(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.pm = this.ctx.getPackageManager();
    }

    @Override
    public List<AppEntry> list() {
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = pm.queryIntentActivities(main, 0);

        List<AppEntry> out = new ArrayList<AppEntry>(found.size());
        HashSet<String> present = new HashSet<String>(found.size());
        String self = ctx.getPackageName();
        for (int i = 0; i < found.size(); i++) {
            ResolveInfo ri = found.get(i);
            if (ri == null || ri.activityInfo == null) continue;
            String p = ri.activityInfo.packageName;
            if (self.equals(p) || isSkipped(p)) continue;
            String label = labelOf(p, ri);
            out.add(new AppEntry(p, label, ri));
            present.add(p);
        }
        Collections.sort(out, byName);
        labels.keySet().retainAll(present);
        lowerNames.keySet().retainAll(present);
        return out;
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

    private static boolean isSkipped(String pkg) {
        for (int i = 0; i < Sources.SKIP.length; i++) {
            if (Sources.SKIP[i].equals(pkg)) return true;
        }
        return false;
    }
}
