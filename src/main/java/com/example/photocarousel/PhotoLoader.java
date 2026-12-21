package com.example.photocarousel;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 从「文件夹 SAF URI 集合」或「多选照片 URI 集合」建立照片列表。 */
public class PhotoLoader {
    private final ContentResolver cr;

    public PhotoLoader(ContentResolver cr) { this.cr = cr; }

    public List<Photo> loadFolders(Set<String> folderUris, int sort) {
        List<Photo> out = new ArrayList<>();
        for (String s : folderUris) {
            Uri treeUri;
            try { treeUri = Uri.parse(s); } catch (Exception e) { continue; }
            String rootId = DocumentsContract.getTreeDocumentId(treeUri);
            if (rootId == null) continue;
            walk(treeUri, rootId, out, 0);
        }
        doSort(out, sort);
        return out;
    }

    private void walk(Uri treeUri, String docId, List<Photo> out, int depth) {
        if (depth > 12) return;
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId);
        Cursor c = null;
        try {
            String[] proj = new String[]{
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
            };
            c = cr.query(children, proj, null, null, null);
            if (c == null) return;
            while (c.moveToNext()) {
                String id = c.getString(0);
                String name = c.getString(1);
                String mime = c.getString(2);
                long date = c.getLong(3);
                if (id == null) continue;
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    walk(treeUri, id, out, depth + 1);
                } else if (mime != null && mime.startsWith("image/")) {
                    Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id);
                    out.add(new Photo(docUri, name, date));
                }
            }
        } catch (Exception e) {
            // 单个文件夹读取失败不影响其它文件夹
        } finally {
            if (c != null) c.close();
        }
    }

    public List<Photo> loadPhotos(Set<String> photoUris, int sort) {
        List<Photo> out = new ArrayList<>();
        for (String s : photoUris) {
            Uri u;
            try { u = Uri.parse(s); } catch (Exception e) { continue; }
            String name = u.getLastPathSegment();
            long date = 0;
            Cursor c = null;
            try {
                c = cr.query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
                if (c != null && c.moveToNext()) name = c.getString(0);
            } catch (Exception e) {
            } finally { if (c != null) c.close(); }
            out.add(new Photo(u, name, date));
        }
        doSort(out, sort);
        return out;
    }

    private void doSort(List<Photo> list, int sort) {
        Comparator<Photo> cmp;
        if (sort == Prefs.SORT_DATE) {
            cmp = new Comparator<Photo>() {
                @Override public int compare(Photo a, Photo b) {
                    int r = Long.compare(b.date, a.date);          // 新的在前
                    return r != 0 ? r : a.name.compareToIgnoreCase(b.name);
                }
            };
        } else {
            cmp = new Comparator<Photo>() {
                @Override public int compare(Photo a, Photo b) {
                    return a.name.compareToIgnoreCase(b.name);
                }
            };
        }
        Collections.sort(list, cmp);
    }
}
