package com.example.photocarousel;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** 设置与照片来源的本地持久化。 */
public class Prefs {
    private static final String NAME = "photocarousel_prefs";
    private final SharedPreferences sp;

    // 来源模式
    public static final String SOURCE_FOLDER = "folder";
    public static final String SOURCE_PHOTOS = "photos";

    // 切换特效
    public static final int EFFECT_FADE = 0;
    public static final int EFFECT_SLIDE = 1;
    public static final int EFFECT_KENBURNS = 2;

    // 显示模式
    public static final int FIT_CONTAIN = 0;   // 适应，留黑边
    public static final int FIT_FILL = 1;      // 填充，裁切铺满

    // 排序
    public static final int SORT_NAME = 0;
    public static final int SORT_DATE = 1;

    public Prefs(Context c) {
        sp = c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public String getSourceMode() { return sp.getString("source_mode", SOURCE_FOLDER); }
    public void setSourceMode(String v) { sp.edit().putString("source_mode", v).apply(); }

    public Set<String> getFolderUris() { return new HashSet<>(sp.getStringSet("folder_uris", new HashSet<String>())); }
    public void setFolderUris(Set<String> v) { sp.edit().putStringSet("folder_uris", v).apply(); }

    public Set<String> getPhotoUris() { return new HashSet<>(sp.getStringSet("photo_uris", new HashSet<String>())); }
    public void setPhotoUris(Set<String> v) { sp.edit().putStringSet("photo_uris", v).apply(); }

    public int getDuration() { return sp.getInt("duration", 5); }
    public void setDuration(int v) { sp.edit().putInt("duration", v).apply(); }

    public int getEffect() { return sp.getInt("effect", EFFECT_FADE); }
    public void setEffect(int v) { sp.edit().putInt("effect", v).apply(); }

    public int getFitMode() { return sp.getInt("fit_mode", FIT_CONTAIN); }
    public void setFitMode(int v) { sp.edit().putInt("fit_mode", v).apply(); }

    public int getSort() { return sp.getInt("sort", SORT_NAME); }
    public void setSort(int v) { sp.edit().putInt("sort", v).apply(); }

    public boolean isShuffle() { return sp.getBoolean("shuffle", false); }
    public void setShuffle(boolean v) { sp.edit().putBoolean("shuffle", v).apply(); }

    public boolean isLoop() { return sp.getBoolean("loop", true); }
    public void setLoop(boolean v) { sp.edit().putBoolean("loop", v).apply(); }

    public boolean isKeepAwake() { return sp.getBoolean("keep_awake", true); }
    public void setKeepAwake(boolean v) { sp.edit().putBoolean("keep_awake", v).apply(); }

    // ---- 起始照片 / 断点续播 ----

    /** 用户指定的起始照片 URI；空串表示未指定。 */
    public String getStartKey() { return sp.getString("start_key", ""); }

    /**
     * 设置起点：写入后 markChanged 触发主界面重载；起点优先于续播位置。
     */
    public void setStartKey(String v) { sp.edit().putString("start_key", v == null ? "" : v).apply(); }

    /** 清除起点，回到默认行为。 */
    public void clearStartKey() { sp.edit().putString("start_key", "").apply(); }

    /** 上次播到的照片 URI，用于断点续播。 */
    public String getLastKey() { return sp.getString("last_key", ""); }
    public void setLastKey(String v) { sp.edit().putString("last_key", v == null ? "" : v).apply(); }

    /** 断点续播开关，默认开启。 */
    public boolean isResumeEnabled() { return sp.getBoolean("resume_enabled", true); }
    public void setResumeEnabled(boolean v) { sp.edit().putBoolean("resume_enabled", v).apply(); }

    /** 设置页修改后置位，主界面 onResume 读取后清除并重新加载。 */
    public boolean consumeChanged() {
        boolean v = sp.getBoolean("changed", false);
        if (v) sp.edit().putBoolean("changed", false).apply();
        return v;
    }
    public void markChanged() { sp.edit().putBoolean("changed", true).apply(); }
}
