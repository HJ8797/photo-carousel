package com.example.photocarousel;

import android.net.Uri;

/** 一张照片：内容 URI + 名称 + 修改时间（用于排序）。 */
public class Photo {
    public final Uri uri;
    public final String name;
    public final long date;

    public Photo(Uri uri, String name, long date) {
        this.uri = uri;
        this.name = name == null ? "" : name;
        this.date = date;
    }
}
