package com.example.photocarousel;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;
import java.util.Random;

/** 两层 ImageView 叠加，实现淡入淡出 / 左右滑动 / 缩放推近三种切换特效。 */
public class SlideshowView extends FrameLayout {
    private final ImageView front;
    private final ImageView back;
    private final TextView emptyTip;
    private final Decoder decoder;
    private final Handler ui = new Handler();
    private final Random random = new Random();

    private List<Photo> photos;
    private int index = -1;
    private int effect = Prefs.EFFECT_FADE;
    private int fit = Prefs.FIT_CONTAIN;
    private boolean shuffle = false;
    private boolean loop = true;
    private boolean animating = false;
    private Animator kenAnimator;
    private long kenDurationMs = 5000;
    private OnErrorListener errorListener;

    public interface OnErrorListener {
        void onError(String message);
    }

    public SlideshowView(Context ctx, Decoder decoder) {
        super(ctx);
        this.decoder = decoder;
        setBackgroundColor(Color.BLACK);

        back = new ImageView(ctx);
        back.setScaleType(ImageView.ScaleType.FIT_CENTER);
        addView(back, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        front = new ImageView(ctx);
        front.setScaleType(ImageView.ScaleType.FIT_CENTER);
        addView(front, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        emptyTip = new TextView(ctx);
        emptyTip.setText("暂无照片\n请到「设置」里选择文件夹或多选照片");
        emptyTip.setTextColor(Color.parseColor("#B8B8B8"));
        emptyTip.setTextSize(18);
        emptyTip.setGravity(Gravity.CENTER);
        addView(emptyTip, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    public void setOnErrorListener(OnErrorListener l) { this.errorListener = l; }
    public void setPhotos(List<Photo> list) { this.photos = list; }
    public void setEffect(int e) { this.effect = e; }
    public void setFit(int f) {
        this.fit = f;
        ImageView.ScaleType st = (f == Prefs.FIT_FILL)
                ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER;
        front.setScaleType(st);
        back.setScaleType(st);
    }
    public void setShuffle(boolean s) { this.shuffle = s; }
    public void setLoop(boolean l) { this.loop = l; }
    public void setKenDuration(long ms) { this.kenDurationMs = ms; }
    public int getIndex() { return index; }
    public int size() { return photos == null ? 0 : photos.size(); }
    public boolean isAnimating() { return animating; }

    /** 当前照片的稳定标识（URI 字符串），用于断点续播。 */
    public String getCurrentKey() {
        if (photos == null || index < 0 || index >= photos.size()) return "";
        return photos.get(index).uri.toString();
    }

    /**
     * 从指定照片开始显示（无切换动画）。找不到或无法解码时回退到第一张。
     * @return 是否成功定位到该 key 对应的照片
     */
    public boolean showFromKey(String key) {
        if (photos == null || photos.isEmpty()) { showFirst(); return false; }
        if (key == null || key.isEmpty()) { showFirst(); return false; }

        int start = -1;
        for (int i = 0; i < photos.size(); i++) {
            if (key.equals(photos.get(i).uri.toString())) { start = i; break; }
        }
        if (start < 0) { showFirst(); return false; }

        Bitmap bmp = decoder.decode(photos.get(start).uri);
        if (bmp == null) {
            int found = findDecodableFrom(start, 1);
            if (found < 0) { showFirst(); return false; }
            start = found;
            bmp = decoder.decode(photos.get(start).uri);
        }

        cancelKen();
        emptyTip.setVisibility(View.GONE);
        front.setAlpha(1f);
        back.setAlpha(0f);
        front.setTranslationX(0f);
        back.setTranslationX(0f);
        front.setScaleX(1f); front.setScaleY(1f);
        front.setImageBitmap(bmp);
        index = start;
        prefetchNeighbor();
        if (effect == Prefs.EFFECT_KENBURNS) startKenBurns(kenDurationMs);
        return true;
    }

    public void showFirst() {
        cancelKen();
        index = -1;
        if (photos == null || photos.isEmpty()) {
            front.setImageBitmap(null);
            back.setImageBitmap(null);
            emptyTip.setVisibility(View.VISIBLE);
            return;
        }
        emptyTip.setVisibility(View.GONE);
        front.setAlpha(1f);
        back.setAlpha(0f);
        front.setTranslationX(0f);
        back.setTranslationX(0f);
        front.setScaleX(1f); front.setScaleY(1f);
        int start = findDecodable(0, photos.size());
        if (start < 0) { reportError("照片无法解码，请检查格式"); return; }
        index = start;
        front.setImageBitmap(decoder.decode(photos.get(index).uri));
        prefetchNeighbor();
        if (effect == Prefs.EFFECT_KENBURNS) startKenBurns(kenDurationMs);
    }

    /** 切换到下一张，成功返回 true。 */
    public boolean next() { return move(1); }

    /** 切换到上一张，成功返回 true。 */
    public boolean prev() { return move(-1); }

    private boolean move(int dir) {
        if (photos == null || photos.size() <= 1 || animating) return false;
        int target;
        if (shuffle) {
            target = randomIndexDifferentFrom(index);
        } else {
            target = index + dir;
            if (target < 0) {
                if (!loop) return false;
                target = photos.size() - 1;
            } else if (target >= photos.size()) {
                if (!loop) return false;
                target = 0;
            }
        }
        int found = findDecodableFrom(target, dir);
        if (found < 0) return false;
        transitionTo(found, dir);
        return true;
    }

    private int randomIndexDifferentFrom(int cur) {
        if (photos.size() <= 1) return 0;
        int r = random.nextInt(photos.size() - 1);
        return r >= cur ? r + 1 : r;
    }

    /** 从给定位置起寻找能解码的照片，跳过损坏/不支持的项。 */
    private int findDecodableFrom(int start, int dir) {
        int n = photos.size();
        for (int step = 0; step < n; step++) {
            int i = (start + dir * step) % n;
            if (i < 0) i += n;
            if (decoder.decode(photos.get(i).uri) != null) return i;
        }
        return -1;
    }

    private int findDecodable(int start, int end) {
        for (int i = start; i < end; i++) {
            if (decoder.decode(photos.get(i).uri) != null) return i;
        }
        return -1;
    }

    private void transitionTo(final int target, final int dir) {
        Bitmap bmp = decoder.decode(photos.get(target).uri);
        if (bmp == null) return;
        animating = true;
        cancelKen();

        back.setImageBitmap(bmp);
        back.setAlpha(0f);
        back.setTranslationX(0f);
        back.setScaleX(1f); back.setScaleY(1f);
        back.bringToFront();
        front.setAlpha(1f);
        front.setTranslationX(0f);
        front.setScaleX(1f); front.setScaleY(1f);

        AnimatorSet set = new AnimatorSet();
        int w = getWidth();
        if (effect == Prefs.EFFECT_SLIDE) {
            float startX = dir >= 0 ? w : -w;
            float endX = dir >= 0 ? -w : w;
            back.setTranslationX(startX);
            playTogether(set,
                    ObjectAnimator.ofFloat(back, "translationX", startX, 0f),
                    ObjectAnimator.ofFloat(back, "alpha", 0f, 1f),
                    ObjectAnimator.ofFloat(front, "translationX", 0f, endX));
        } else if (effect == Prefs.EFFECT_KENBURNS) {
            back.setScaleX(1.12f); back.setScaleY(1.12f);
            playTogether(set,
                    ObjectAnimator.ofFloat(back, "alpha", 0f, 1f),
                    ObjectAnimator.ofFloat(back, "scaleX", 1.12f, 1f),
                    ObjectAnimator.ofFloat(back, "scaleY", 1.12f, 1f),
                    ObjectAnimator.ofFloat(front, "alpha", 1f, 0f));
        } else {
            playTogether(set,
                    ObjectAnimator.ofFloat(back, "alpha", 0f, 1f),
                    ObjectAnimator.ofFloat(front, "alpha", 1f, 0f));
        }
        set.setDuration(effect == Prefs.EFFECT_KENBURNS ? 900 : 650);
        final int newIndex = target;
        set.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                finishSwap(newIndex);
                animating = false;
            }
        });
        set.start();
    }

    private void playTogether(AnimatorSet set, Animator... animators) {
        set.playTogether(animators);
    }

    private void finishSwap(int newIndex) {
        // 由于字段是 final，这里通过把 back 的位图与状态迁移到 front 完成“交换”
        front.setImageDrawable(back.getDrawable());
        front.setAlpha(1f);
        front.setTranslationX(0f);
        front.setScaleX(1f); front.setScaleY(1f);
        back.setImageBitmap(null);
        back.setAlpha(0f);
        front.bringToFront();
        index = newIndex;
        prefetchNeighbor();
        if (effect == Prefs.EFFECT_KENBURNS) startKenBurns(kenDurationMs);
    }

    /** 当前照片在停留期间缓慢推近（Ken Burns）。 */
    public void startKenBurns(long durationMs) {
        if (effect != Prefs.EFFECT_KENBURNS) return;
        cancelKen();
        front.setPivotX(front.getWidth() * 0.5f);
        front.setPivotY(front.getHeight() * 0.5f);
        ObjectAnimator sx = ObjectAnimator.ofFloat(front, "scaleX", 1f, 1.08f);
        ObjectAnimator sy = ObjectAnimator.ofFloat(front, "scaleY", 1f, 1.08f);
        AnimatorSet set = new AnimatorSet();
        set.playTogether(sx, sy);
        set.setDuration(Math.max(1000, durationMs));
        kenAnimator = set;
        set.start();
    }

    public void cancelKen() {
        if (kenAnimator != null) {
            kenAnimator.cancel();
            kenAnimator = null;
        }
        front.setScaleX(1f); front.setScaleY(1f);
    }

    private void prefetchNeighbor() {
        if (photos == null || photos.isEmpty() || index < 0) return;
        int n = photos.size();
        int ni = (index + 1) % n;
        decoder.prefetch(photos.get(ni).uri);
    }

    private void reportError(String msg) {
        if (errorListener != null) errorListener.onError(msg);
    }
}
