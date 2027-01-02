package com.minihome.tv.core;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

import com.minihome.tv.model.AppEntry;

/**
 * Запуск приложений и плиток источников на телевизоре KIVI / MStar.
 * При открытии плитки «ТВ» предварительно переводит источник на цифровое ТВ (DTV),
 * чтобы телевизор не возобновлял последний HDMI.
 */
public final class TvAppLauncher implements AppLauncher {

    private final Context ctx;

    public TvAppLauncher(Context ctx) {
        this.ctx = ctx;
    }

    @Override
    public String openApp(AppEntry e) {
        if (e == null || e.info == null || e.info.activityInfo == null) return "invalid entry";
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(e.leanback ? Intent.CATEGORY_LEANBACK_LAUNCHER : Intent.CATEGORY_LAUNCHER);
        i.setComponent(new ComponentName(e.pkg, e.info.activityInfo.name));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            ctx.startActivity(i);
            return null;
        } catch (Exception ex) {
            return ex.toString();
        }
    }

    @Override
    public String openTile(int index) {
        if (index < 0 || index >= Sources.TILES.length) return "invalid tile: " + index;
        String[] tile = Sources.TILES[index];
        if (Sources.TV_PACKAGE.equals(tile[0])) switchToTv();
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.setComponent(new ComponentName(tile[0], tile[1]));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            ctx.startActivity(i);
            return null;
        } catch (Exception e) {
            return tile[0] + ": " + e;
        }
    }

    private static void switchToTv() {
        try {
            Class<?> cm = Class.forName("com.mstar.android.tv.TvCommonManager");
            Object mgr = cm.getMethod("getInstance").invoke(null);
            Class<?> src = Class.forName("com.mstar.android.tvapi.common.vo.EnumInputSource");
            Object dtv = src.getField("E_INPUT_SOURCE_DTV").get(null);
            cm.getMethod("setInputSource", src).invoke(mgr, dtv);
        } catch (Throwable ignored) {
        }
    }
}
