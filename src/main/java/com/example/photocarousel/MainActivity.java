package com.example.photocarousel;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class MainActivity extends Activity {
    private Prefs prefs;
    private SlideshowView slide;
    private Decoder decoder;
    private PhotoLoader loader;
    private final Handler ui = new Handler();
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (playing && slide != null) {
                boolean ok = slide.next();
                if (ok) savePosition();
                if (!ok && !prefs.isLoop() && !prefs.isShuffle()) {
                    playing = false;
                    updatePlayButton();
                    return;
                }
            }
            scheduleNext();
        }
    };

    private boolean playing = true;
    private boolean controlsVisible = true;
    private final Runnable hideControls = new Runnable() {
        @Override public void run() { setControls(false); }
    };
    private GestureDetector gesture;
    private Button btnPlay;
    private View controls;
    private static final int REQ_SETTINGS = 1001;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        applyWindow();

        android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
        getWindowManager().getDefaultDisplay().getMetrics(dm);
        decoder = new Decoder(getContentResolver(), dm);
        loader = new PhotoLoader(getContentResolver());

        slide = new SlideshowView(this, decoder);
        slide.setOnErrorListener(new SlideshowView.OnErrorListener() {
            @Override public void onError(String message) { Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show(); }
        });

        FrameLayout root = new FrameLayout(this);
        root.addView(slide, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        controls = buildControls();
        root.addView(controls, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, android.view.Gravity.BOTTOM));
        setContentView(root);

        gesture = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            // SimpleOnGestureListener 默认 onDown 返回 false，会让后续 tap/longpress/fling 全部失效
            @Override public boolean onDown(MotionEvent e) { return true; }

            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                setControls(!controlsVisible);
                return true;
            }
            @Override public void onLongPress(MotionEvent e) {
                openSettings();
            }
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null) return false;
                float dx = e2.getX() - e1.getX();
                if (Math.abs(dx) > 80 && Math.abs(dx) > Math.abs(vy) * 1.2f) {
                    if (dx < 0) slide.next(); else slide.prev();
                    savePosition();
                    return true;
                }
                return false;
            }
        });
        slide.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) { return gesture.onTouchEvent(e); }
        });
        controls.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                // 只观察手势，不消费事件，否则底部按钮会点不动
                gesture.onTouchEvent(e);
                return false;
            }
        });

        loadPhotos();
    }

    private void applyWindow() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if (prefs.isKeepAwake()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }
    }

    private View buildControls() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Color.parseColor("#CC000000"));
        bar.setPadding(24, 18, 24, 18);
        int h = dp(64);
        bar.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, h));

        Button prev = mkButton("◀ 上一张");
        prev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { slide.prev(); savePosition(); }
        });
        btnPlay = mkButton("❚❚ 暂停");
        btnPlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                playing = !playing;
                updatePlayButton();
                if (playing) scheduleNext(); else ui.removeCallbacks(tick);
            }
        });
        Button next = mkButton("下一张 ▶");
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { slide.next(); savePosition(); }
        });
        Button settings = mkButton("设置");
        settings.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSettings(); }
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        lp.setMargins(8, 0, 8, 0);
        prev.setLayoutParams(new LinearLayout.LayoutParams(lp));
        btnPlay.setLayoutParams(new LinearLayout.LayoutParams(lp));
        next.setLayoutParams(new LinearLayout.LayoutParams(lp));
        settings.setLayoutParams(new LinearLayout.LayoutParams(lp));
        bar.addView(prev);
        bar.addView(btnPlay);
        bar.addView(next);
        bar.addView(settings);
        return bar;
    }

    private Button mkButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setTextSize(15);
        b.setBackgroundColor(Color.parseColor("#333333"));
        return b;
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    /** 打开设置页：暂停轮播与自动隐藏，返回后由 onActivityResult 恢复。 */
    private void openSettings() {
        ui.removeCallbacks(tick);
        ui.removeCallbacks(hideControls);
        startActivityForResult(new Intent(MainActivity.this, SettingsActivity.class), REQ_SETTINGS);
    }

    private void updatePlayButton() { btnPlay.setText(playing ? "❚❚ 暂停" : "▶ 播放"); }

    private void setControls(boolean show) {
        controlsVisible = show;
        controls.setVisibility(show ? View.VISIBLE : View.GONE);
        ui.removeCallbacks(hideControls);
        if (show && playing) ui.postDelayed(hideControls, 3500);
    }

    private void loadPhotos() {
        ui.removeCallbacks(tick);
        prefs.consumeChanged();
        applyWindow();
        slide.setEffect(prefs.getEffect());
        slide.setFit(prefs.getFitMode());
        slide.setShuffle(prefs.isShuffle());
        slide.setLoop(prefs.isLoop());
        slide.setKenDuration(prefs.getDuration() * 1000L);
        List<Photo> list = Prefs.SOURCE_FOLDER.equals(prefs.getSourceMode())
                ? loader.loadFolders(prefs.getFolderUris(), prefs.getSort())
                : loader.loadPhotos(prefs.getPhotoUris(), prefs.getSort());
        slide.setPhotos(list);

        // 定位规则：起点优先 > 断点续播位置 > 第一张
        String target = prefs.getStartKey();
        boolean fromStart = false;
        if (target != null && !target.isEmpty() && slide.showFromKey(target)) {
            fromStart = true;
        } else if (prefs.isResumeEnabled()) {
            String last = prefs.getLastKey();
            if (last != null && !last.isEmpty() && slide.showFromKey(last)) {
                fromStart = true;
            }
        }
        if (!fromStart) slide.showFirst();
        savePosition();

        playing = !list.isEmpty();
        updatePlayButton();
        setControls(true);
        if (fromStart && slide.size() > 1) {
            Toast.makeText(this, prefs.getStartKey().isEmpty()
                    ? "已断点续播" : "已从起始照片播放", Toast.LENGTH_SHORT).show();
        }
        scheduleNext();
    }

    /** 记录当前播放位置，供断点续播使用。 */
    private void savePosition() {
        String key = slide.getCurrentKey();
        if (key != null && !key.isEmpty()) prefs.setLastKey(key);
    }

    private void scheduleNext() {
        ui.removeCallbacks(tick);
        if (playing && slide.size() > 1) {
            ui.postDelayed(tick, prefs.getDuration() * 1000L);
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_SETTINGS) loadPhotos();
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // 旋转后重新应用沉浸式全屏；Ken Burns 的轴心随尺寸变化需重启
        applyWindow();
        if (playing && prefs.getEffect() == Prefs.EFFECT_KENBURNS) {
            slide.startKenBurns(prefs.getDuration() * 1000L);
        }
    }

    @Override protected void onPause() {
        super.onPause();
        savePosition();
        ui.removeCallbacks(tick);
        ui.removeCallbacks(hideControls);
        slide.cancelKen();
    }

    @Override protected void onResume() {
        super.onResume();
        if (prefs.consumeChanged()) {
            loadPhotos();
        } else {
            applyWindow();
            if (playing) {
                scheduleNext();
                if (prefs.getEffect() == Prefs.EFFECT_KENBURNS) {
                    slide.startKenBurns(prefs.getDuration() * 1000L);
                }
            }
        }
    }
}
