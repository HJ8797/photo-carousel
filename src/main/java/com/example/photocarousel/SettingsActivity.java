package com.example.photocarousel;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class SettingsActivity extends Activity {
    private Prefs prefs;
    private TextView tvFolders, tvPhotos, tvDuration, tvStart;
    private final Map<String, Bitmap> thumbCache = new HashMap<>();
    private static final int REQ_TREE = 11;
    private static final int REQ_PHOTOS = 12;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#101418"));
        int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);

        ScrollView scroll = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(box, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT,
                ScrollView.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        box.addView(title("照片来源"));
        box.addView(btn("选择文件夹（可多次添加）", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                startActivityForResult(i, REQ_TREE);
            }
        }));
        tvFolders = hint();
        box.addView(tvFolders);
        refreshCount();

        box.addView(btn("清空已选文件夹", new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.setFolderUris(new HashSet<String>());
                prefs.setSourceMode(Prefs.SOURCE_FOLDER);
                refreshCount();
                Toast.makeText(SettingsActivity.this, "已清空文件夹", Toast.LENGTH_SHORT).show();
            }
        }));

        box.addView(btn("多选照片（从相册勾选）", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.setType("image/*");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                startActivityForResult(i, REQ_PHOTOS);
            }
        }));
        tvPhotos = hint();
        box.addView(tvPhotos);

        box.addView(btn("清空已选照片", new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.setPhotoUris(new HashSet<String>());
                refreshCount();
                Toast.makeText(SettingsActivity.this, "已清空照片", Toast.LENGTH_SHORT).show();
            }
        }));

        box.addView(note("提示：选好来源后，用「来源模式」决定轮播哪一种。文件夹会递归扫描子目录里的图片。"));

        box.addView(title("来源模式"));
        RadioGroup rgSource = new RadioGroup(this);
        rgSource.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton rbFolder = radio("轮播文件夹", Prefs.SOURCE_FOLDER.equals(prefs.getSourceMode()));
        RadioButton rbPhotos = radio("轮播所选照片", Prefs.SOURCE_PHOTOS.equals(prefs.getSourceMode()));
        rgSource.addView(rbFolder);
        rgSource.addView(rbPhotos);
        rgSource.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(RadioGroup g, int id) {
                RadioButton r = (RadioButton) g.findViewById(id);
                prefs.setSourceMode(id == rbFolder.getId() ? Prefs.SOURCE_FOLDER : Prefs.SOURCE_PHOTOS);
            }
        });
        box.addView(rgSource);

        box.addView(title("每张停留时间"));
        tvDuration = hint();
        box.addView(tvDuration);
        SeekBar seek = new SeekBar(this);
        seek.setMax(59);
        seek.setProgress(prefs.getDuration() - 1);
        updateDurationText(prefs.getDuration());
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                int v = p + 1;
                updateDurationText(v);
                if (fromUser) prefs.setDuration(v);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        box.addView(seek);

        box.addView(title("切换特效"));
        RadioGroup rgEffect = new RadioGroup(this);
        rgEffect.setOrientation(RadioGroup.HORIZONTAL);
        final RadioButton rbFade = radio("淡入淡出", prefs.getEffect() == Prefs.EFFECT_FADE);
        final RadioButton rbSlide = radio("左右滑动", prefs.getEffect() == Prefs.EFFECT_SLIDE);
        final RadioButton rbKen = radio("缩放推近", prefs.getEffect() == Prefs.EFFECT_KENBURNS);
        rgEffect.addView(rbFade); rgEffect.addView(rbSlide); rgEffect.addView(rbKen);
        rgEffect.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(RadioGroup g, int id) {
                if (id == rbFade.getId()) prefs.setEffect(Prefs.EFFECT_FADE);
                else if (id == rbSlide.getId()) prefs.setEffect(Prefs.EFFECT_SLIDE);
                else if (id == rbKen.getId()) prefs.setEffect(Prefs.EFFECT_KENBURNS);
            }
        });
        box.addView(rgEffect);

        box.addView(title("显示模式"));
        RadioGroup rgFit = new RadioGroup(this);
        rgFit.setOrientation(RadioGroup.HORIZONTAL);
        final RadioButton rbContain = radio("适应（留黑边）", prefs.getFitMode() == Prefs.FIT_CONTAIN);
        final RadioButton rbFill = radio("填充（铺满裁切）", prefs.getFitMode() == Prefs.FIT_FILL);
        rgFit.addView(rbContain); rgFit.addView(rbFill);
        rgFit.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(RadioGroup g, int id) {
                prefs.setFitMode(id == rbFill.getId() ? Prefs.FIT_FILL : Prefs.FIT_CONTAIN);
            }
        });
        box.addView(rgFit);

        box.addView(title("排序方式"));
        RadioGroup rgSort = new RadioGroup(this);
        rgSort.setOrientation(RadioGroup.HORIZONTAL);
        final RadioButton rbName = radio("按名称", prefs.getSort() == Prefs.SORT_NAME);
        final RadioButton rbDate = radio("按时间", prefs.getSort() == Prefs.SORT_DATE);
        rgSort.addView(rbName); rgSort.addView(rbDate);
        rgSort.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(RadioGroup g, int id) {
                prefs.setSort(id == rbDate.getId() ? Prefs.SORT_DATE : Prefs.SORT_NAME);
            }
        });
        box.addView(rgSort);

        box.addView(title("起始照片 / 断点续播"));
        tvStart = hint();
        box.addView(tvStart);
        refreshStartLabel();
        box.addView(btn("从缩略图中选择起始照片", new View.OnClickListener() {
            @Override public void onClick(View v) { showStartPicker(); }
        }));
        box.addView(btn("清除起点（恢复默认从头播放）", new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.clearStartKey();
                refreshStartLabel();
                Toast.makeText(SettingsActivity.this, "已清除起点", Toast.LENGTH_SHORT).show();
            }
        }));
        box.addView(note("起点优先于续播位置：设置后从该张播放，退出会自动记住下次续播位置。"));

        box.addView(title("播放选项"));
        box.addView(check("随机播放", prefs.isShuffle(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean v) { prefs.setShuffle(v); }
        }));
        box.addView(check("循环播放", prefs.isLoop(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean v) { prefs.setLoop(v); }
        }));
        box.addView(check("屏幕常亮", prefs.isKeepAwake(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean v) { prefs.setKeepAwake(v); }
        }));
        box.addView(check("断点续播（下次从上次位置继续）", prefs.isResumeEnabled(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override public void onCheckedChanged(CompoundButton b, boolean v) { prefs.setResumeEnabled(v); }
                }));

        Button done = btn("完成并返回", new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.markChanged();
                finish();
            }
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56));
        dlp.topMargin = dp(24);
        done.setLayoutParams(dlp);
        root.addView(done, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56)));
        setContentView(root);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        if (req == REQ_TREE) {
            Uri uri = data.getData();
            if (uri == null) return;
            try {
                getContentResolver().takePersistableUriPermission(uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception e) {}
            Set<String> set = prefs.getFolderUris();
            if (set.add(uri.toString())) {
                prefs.setFolderUris(set);
                prefs.setSourceMode(Prefs.SOURCE_FOLDER);
                Toast.makeText(this, "已添加文件夹", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "该文件夹已添加过", Toast.LENGTH_SHORT).show();
            }
            refreshCount();
        } else if (req == REQ_PHOTOS) {
            Set<String> set = prefs.getPhotoUris();
            int added = 0;
            android.content.ClipData clip = data.getClipData();
            if (clip != null) {
                for (int i = 0; i < clip.getItemCount(); i++) {
                    Uri u = clip.getItemAt(i).getUri();
                    if (u != null && set.add(u.toString())) added++;
                }
            } else if (data.getData() != null) {
                if (set.add(data.getData().toString())) added++;
            }
            // 持久化读取权限：逐个尝试，失败（如不支持持久化）不影响当次使用
            try {
                if (clip != null) {
                    for (int i = 0; i < clip.getItemCount(); i++) {
                        Uri u = clip.getItemAt(i).getUri();
                        if (u == null) continue;
                        try { getContentResolver().takePersistableUriPermission(
                                u, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignore) {}
                    }
                } else if (data.getData() != null) {
                    getContentResolver().takePersistableUriPermission(
                            data.getData(), Intent.FLAG_GRANT_READ_URI_PERMISSION);
                }
            } catch (Exception e) {}
            prefs.setPhotoUris(set);
            prefs.setSourceMode(Prefs.SOURCE_PHOTOS);
            Toast.makeText(this, "已添加 " + added + " 张照片", Toast.LENGTH_SHORT).show();
            refreshCount();
        }
    }

    private void refreshCount() {
        if (tvFolders != null) tvFolders.setText("已选文件夹：" + prefs.getFolderUris().size() + " 个");
        if (tvPhotos != null) tvPhotos.setText("已选照片：" + prefs.getPhotoUris().size() + " 张");
    }

    private void refreshStartLabel() {
        if (tvStart == null) return;
        String key = prefs.getStartKey();
        if (key == null || key.isEmpty()) {
            tvStart.setText("起始照片：未指定（默认从头播放）");
        } else {
            String name = key;
            try { name = Uri.parse(key).getLastPathSegment(); } catch (Exception ignore) {}
            tvStart.setText("起始照片：" + name);
        }
    }

    /** 按当前来源加载照片，弹出缩略图网格供点选起点。 */
    private void showStartPicker() {
        final List<Photo> list = Prefs.SOURCE_FOLDER.equals(prefs.getSourceMode())
                ? new PhotoLoader(getContentResolver()).loadFolders(prefs.getFolderUris(), prefs.getSort())
                : new PhotoLoader(getContentResolver()).loadPhotos(prefs.getPhotoUris(), prefs.getSort());
        if (list.isEmpty()) {
            Toast.makeText(this, "当前来源没有照片，请先选择文件夹或照片", Toast.LENGTH_LONG).show();
            return;
        }
        GridView grid = new GridView(this);
        grid.setNumColumns(3);
        grid.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return list.size(); }
            @Override public Object getItem(int position) { return list.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                ImageView iv = new ImageView(SettingsActivity.this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setBackgroundColor(Color.parseColor("#222222"));
                iv.setLayoutParams(new GridView.LayoutParams(dp(96), dp(96)));
                Photo p = list.get(position);
                Bitmap bmp = thumb(p.uri);
                iv.setImageBitmap(bmp);
                return iv;
            }
        });
        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("选择起始照片（共 " + list.size() + " 张）")
                .setView(grid)
                .setNegativeButton("取消", null)
                .create();
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View v, int position, long id) {
                prefs.setStartKey(list.get(position).uri.toString());
                refreshStartLabel();
                dlg.dismiss();
                Toast.makeText(SettingsActivity.this, "已设为起点", Toast.LENGTH_SHORT).show();
            }
        });
        dlg.show();
    }

    /** 缩略图解码，按显示尺寸采样并缓存。 */
    private Bitmap thumb(Uri uri) {
        String key = uri.toString();
        Bitmap hit = thumbCache.get(key);
        if (hit != null) return hit;
        Bitmap bmp = null;
        try {
            android.graphics.ImageDecoder.Source src = ImageDecoder.createSource(getContentResolver(), uri);
            bmp = ImageDecoder.decodeBitmap(src, new ImageDecoder.OnHeaderDecodedListener() {
                @Override public void onHeaderDecoded(ImageDecoder d, ImageDecoder.ImageInfo info,
                                                      ImageDecoder.Source s) {
                    d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    android.util.Size size = info.getSize();
                    int longest = Math.max(size.getWidth(), size.getHeight());
                    int want = dp(120);
                    if (longest > want) d.setTargetSize(want, want);
                }
            });
        } catch (Exception e) {
            bmp = null;
        }
        if (bmp != null) thumbCache.put(key, bmp);
        return bmp;
    }

    private void updateDurationText(int v) { if (tvDuration != null) tvDuration.setText("每张停留：" + v + " 秒"); }

    private TextView title(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(Color.parseColor("#4FC3F7"));
        t.setTextSize(18);
        t.setPadding(0, dp(18), 0, dp(6));
        return t;
    }
    private TextView hint() {
        TextView t = new TextView(this);
        t.setTextColor(Color.parseColor("#9E9E9E"));
        t.setTextSize(14);
        t.setPadding(dp(4), dp(4), 0, dp(4));
        return t;
    }
    private TextView note(String s) {
        TextView t = hint();
        t.setText(s);
        return t;
    }
    private Button btn(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextColor(Color.WHITE);
        b.setTextSize(14);
        b.setAllCaps(false);
        b.setBackgroundColor(Color.parseColor("#263238"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
        lp.topMargin = dp(6);
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }
    private RadioButton radio(String s, boolean checked) {
        RadioButton r = new RadioButton(this);
        r.setText(s);
        r.setTextColor(Color.WHITE);
        r.setTextSize(14);
        r.setChecked(checked);
        return r;
    }
    private CheckBox check(String s, boolean checked, CompoundButton.OnCheckedChangeListener l) {
        CheckBox c = new CheckBox(this);
        c.setText(s);
        c.setTextColor(Color.WHITE);
        c.setTextSize(15);
        c.setChecked(checked);
        c.setOnCheckedChangeListener(l);
        return c;
    }
    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
