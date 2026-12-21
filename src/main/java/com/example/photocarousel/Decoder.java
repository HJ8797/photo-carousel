package com.example.photocarousel;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.net.Uri;
import android.util.DisplayMetrics;
import android.util.LruCache;

import java.io.IOException;

/**
 * 图片解码：统一走 ImageDecoder，支持 JPG/PNG/WEBP/HEIC(HEIF)。
 * 使用软件位图 + 按屏幕尺寸采样，避免大图 OOM；带 LRU 缓存预取相邻照片。
 */
public class Decoder {
    private final ContentResolver cr;
    private final int maxSide;
    private final LruCache<String, Bitmap> cache;

    public Decoder(ContentResolver cr, DisplayMetrics dm) {
        this.cr = cr;
        int m = Math.max(dm.widthPixels, dm.heightPixels);
        this.maxSide = m > 0 ? m : 1920;
        int cacheKb = (int) (Runtime.getRuntime().maxMemory() / 1024 / 6);
        if (cacheKb < 4096) cacheKb = 4096;
        cache = new LruCache<String, Bitmap>(cacheKb) {
            @Override protected int sizeOf(String key, Bitmap bmp) {
                return bmp.getByteCount() / 1024;
            }
        };
    }

    /** 解码失败返回 null，调用方跳过该张。 */
    public Bitmap decode(Uri uri) {
        String key = uri.toString();
        Bitmap hit = cache.get(key);
        if (hit != null && !hit.isRecycled()) return hit;
        try {
            android.graphics.ImageDecoder.Source src = android.graphics.ImageDecoder.createSource(cr, uri);
            Bitmap bmp = android.graphics.ImageDecoder.decodeBitmap(src, new android.graphics.ImageDecoder.OnHeaderDecodedListener() {
                @Override
                public void onHeaderDecoded(android.graphics.ImageDecoder decoder,
                                            android.graphics.ImageDecoder.ImageInfo info,
                                            android.graphics.ImageDecoder.Source source) {
                    decoder.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
                    android.util.Size size = info.getSize();
                    int w = size.getWidth(), h = size.getHeight();
                    int longest = Math.max(w, h);
                    if (longest > maxSide) {
                        int sample = longest / maxSide;
                        if (sample < 1) sample = 1;
                        // 2 的幂采样最省内存
                        int pow = 1;
                        while (pow * 2 <= sample) pow *= 2;
                        decoder.setTargetSampleSize(pow);
                    }
                }
            });
            if (bmp != null) cache.put(key, bmp);
            return bmp;
        } catch (IOException | IllegalArgumentException | SecurityException e) {
            return null;
        }
    }

    /** 预取相邻照片，减少切换卡顿。 */
    public void prefetch(Uri uri) {
        if (uri == null) return;
        if (cache.get(uri.toString()) != null) return;
        decode(uri);
    }

    public void clear() { cache.evictAll(); }
}
