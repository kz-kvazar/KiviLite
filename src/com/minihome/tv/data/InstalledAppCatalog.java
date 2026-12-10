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
import java.util.List;

/**
 * Каталог установленных приложений через PackageManager. Список перебирается
 * только по запросу: queryIntentActivities — один из самых дорогих вызовов к системе.
 * Подписи кэшируются, порядок — по имени, при равенстве — по пакету.
 */
public final class InstalledAppCatalog implements AppCatalog {

    private final Context ctx;
    private final PackageManager pm;
    private final HashMap<String, String> lowerNames = new HashMap<String, String>();

    public InstalledAppCatalog(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.pm = this.ctx.getPackageManager();
    }

    @Override
    public List<AppEntry> list() {
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = pm.queryIntentActivities(main, 0);

        List<AppEntry> out = new ArrayList<AppEntry>();
        for (int i = 0; i < found.size(); i++) {
            ResolveInfo ri = found.get(i);
            if (ri == null || ri.activityInfo == null) continue;
            String p = ri.activityInfo.packageName;
            if (ctx.getPackageName().equals(p)) continue;
            if (isSkipped(p)) continue;
            String label = labelOf(p, ri);
            out.add(new AppEntry(p, label, ri));
        }
        Collections.sort(out, new Comparator<AppEntry>() {
            public int compare(AppEntry a, AppEntry b) {
                String la = lowerNames.get(a.pkg);
                String lb = lowerNames.get(b.pkg);
                int c = (la == null ? "" : la).compareTo(lb == null ? "" : lb);
                return c != 0 ? c : a.pkg.compareTo(b.pkg);
            }
        });
        return out;
    }

    public PackageManager pm() {
        return pm;
    }

    private String labelOf(String pkg, ResolveInfo ri) {
        String label = String.valueOf(ri.loadLabel(pm));
        String key = pkg;
        if (!lowerNames.containsKey(key)) lowerNames.put(key, label.toLowerCase());
        return label;
    }

    private boolean isSkipped(String pkg) {
        for (int i = 0; i < Sources.SKIP.length; i++) {
            if (Sources.SKIP[i].equals(pkg)) return true;
        }
        return false;
    }
}
