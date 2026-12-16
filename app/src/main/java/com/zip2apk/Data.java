package com.zip2apk;

import android.content.Context;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** كل الشاشات بتشتغل عربي و RTL مهما كانت لغة التليفون. */
class ArActivity extends AppCompatActivity {
    @Override
    protected void attachBaseContext(Context base) {
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        Locale ar = new Locale("ar", "EG");
        cfg.setLocale(ar);
        cfg.setLayoutDirection(ar);
        super.attachBaseContext(base.createConfigurationContext(cfg));
    }

    /** يخلي كل الشاشة RTL مهما كانت لغة الجهاز. */
    @Override
    public void onContentChanged() {
        super.onContentChanged();
        getWindow().getDecorView().setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
    }
}

/** مشروع واحد: البيانات الوصفية + ملف ZIP + صورة اختيارية. */
class Project {
    String id = "";
    String name = "";
    String desc = "";
    String type = "";
    String fileName = "";
    long addedAt = 0;
    long size = 0;
    boolean hasCover = false;

    JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        o.put("desc", desc);
        o.put("type", type);
        o.put("fileName", fileName);
        o.put("addedAt", addedAt);
        o.put("size", size);
        o.put("hasCover", hasCover);
        return o;
    }

    static Project from(JSONObject o) {
        Project p = new Project();
        p.id = o.optString("id", "");
        p.name = o.optString("name", "");
        p.desc = o.optString("desc", "");
        p.type = o.optString("type", "");
        p.fileName = o.optString("fileName", "");
        p.addedAt = o.optLong("addedAt", 0);
        p.size = o.optLong("size", 0);
        p.hasCover = o.optBoolean("hasCover", false);
        return p;
    }
}

/** التخزين المحلي: مجلد لكل مشروع + ملف بيانات واحد. */
class ProjectStore {

    static final String[] TYPES = {
            "Android Studio", "Sketchware", "Web", "Python", "Flutter", "Java", "أخرى"
    };

    static File projectsDir(Context c) {
        File d = new File(c.getFilesDir(), "projects");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    static File dir(Context c, String id) {
        return new File(projectsDir(c), id);
    }

    static File zipOf(Context c, String id) {
        return new File(dir(c, id), "project.zip");
    }

    static File coverOf(Context c, String id) {
        return new File(dir(c, id), "cover.img");
    }

    static File metaFile(Context c) {
        return new File(c.getFilesDir(), "projects.json");
    }

    static String newId() {
        return "p" + System.currentTimeMillis() + "-" + (int) (Math.random() * 900 + 100);
    }

    static synchronized List<Project> load(Context c) {
        List<Project> out = new ArrayList<>();
        File f = metaFile(c);
        if (!f.exists()) return out;
        try {
            JSONArray arr = new JSONArray(readText(f));
            for (int i = 0; i < arr.length(); i++) out.add(Project.from(arr.getJSONObject(i)));
        } catch (Exception ignored) {
        }
        return out;
    }

    static synchronized void save(Context c, List<Project> list) {
        JSONArray arr = new JSONArray();
        for (Project p : list) {
            try {
                arr.put(p.toJson());
            } catch (JSONException ignored) {
            }
        }
        try {
            writeText(metaFile(c), arr.toString());
        } catch (IOException ignored) {
        }
    }

    static Project find(Context c, String id) {
        for (Project p : load(c)) if (p.id.equals(id)) return p;
        return null;
    }

    /** إضافة مشروع جديد مع نسخ ملف الـZIP للذاكرة الداخلية. */
    static Project add(Context c, String name, String desc, String type, String fileName,
                       Uri zipUri, Uri coverUri) throws IOException {
        Project p = new Project();
        p.id = newId();
        p.name = name;
        p.desc = desc;
        p.type = type;
        p.fileName = fileName;
        p.addedAt = System.currentTimeMillis();
        File d = dir(c, p.id);
        if (!d.exists() && !d.mkdirs()) throw new IOException("mkdir");
        copyUri(c, zipUri, zipOf(c, p.id));
        p.size = zipOf(c, p.id).length();
        if (coverUri != null) {
            copyUri(c, coverUri, coverOf(c, p.id));
            p.hasCover = true;
        }
        List<Project> list = load(c);
        list.add(p);
        save(c, list);
        return p;
    }

    /** تعديل بيانات المشروع، مع استبدال الـZIP أو الصورة لو اتبعتوا. */
    static void update(Context c, Project p, Uri newZip, Uri newCover) throws IOException {
        if (newZip != null) {
            copyUri(c, newZip, zipOf(c, p.id));
            p.size = zipOf(c, p.id).length();
        }
        if (newCover != null) {
            copyUri(c, newCover, coverOf(c, p.id));
            p.hasCover = true;
        }
        List<Project> list = load(c);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(p.id)) {
                list.set(i, p);
                break;
            }
        }
        save(c, list);
    }

    /** حذف المشروع مع ملفاته. */
    static void delete(Context c, Project p) {
        List<Project> list = load(c);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).id.equals(p.id)) list.remove(i);
        }
        save(c, list);
        deleteRec(dir(c, p.id));
    }

    static boolean isZip(File f) {
        if (f == null || !f.exists() || f.length() < 4) return false;
        try (InputStream in = new FileInputStream(f)) {
            byte[] b = new byte[4];
            int n = in.read(b);
            return n == 4 && b[0] == 'P' && b[1] == 'K' && b[2] == 3 && b[3] == 4;
        } catch (IOException e) {
            return false;
        }
    }

    static String displayName(Context c, Uri uri) {
        String name = null;
        try (Cursor cur = c.getContentResolver().query(uri, null, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                int i = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) name = cur.getString(i);
            }
        } catch (Exception ignored) {
        }
        if (name == null) {
            String last = uri.getLastPathSegment();
            name = last == null ? "project.zip" : last;
        }
        return name;
    }

    static void copyUri(Context c, Uri uri, File dest) throws IOException {
        InputStream in = c.getContentResolver().openInputStream(uri);
        if (in == null) throw new IOException("open uri");
        try (InputStream src = new BufferedInputStream(in);
             OutputStream out = new BufferedOutputStream(new FileOutputStream(dest))) {
            copy(src, out);
        }
    }

    static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        out.flush();
    }

    static void copyFile(File src, OutputStream out) throws IOException {
        try (InputStream in = new BufferedInputStream(new FileInputStream(src))) {
            copy(in, out);
        }
    }

    static void copyFileTo(File src, File dst) throws IOException {
        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(dst))) {
            copyFile(src, out);
        }
    }

    static void deleteRec(File f) {
        if (f == null) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteRec(k);
        }
        f.delete();
    }

    static String readText(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            copy(in, bo);
            return new String(bo.toByteArray(), "UTF-8");
        }
    }

    static void writeText(File f, String s) throws IOException {
        try (OutputStream out = new FileOutputStream(f)) {
            out.write(s.getBytes("UTF-8"));
        }
    }
}

/** تصدير واستعادة المكتبة كلها في ملف ZIP واحد. */
class Backup {

    static void export(Context c, OutputStream os) throws IOException {
        List<Project> list = ProjectStore.load(c);
        ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(os));
        JSONArray arr = new JSONArray();
        for (Project p : list) {
            File zip = ProjectStore.zipOf(c, p.id);
            if (zip.exists()) {
                z.putNextEntry(new ZipEntry("projects/" + p.id + "/project.zip"));
                ProjectStore.copyFile(zip, z);
                z.closeEntry();
            }
            File cov = ProjectStore.coverOf(c, p.id);
            if (cov.exists()) {
                z.putNextEntry(new ZipEntry("projects/" + p.id + "/cover.img"));
                ProjectStore.copyFile(cov, z);
                z.closeEntry();
            }
            try {
                arr.put(p.toJson());
            } catch (JSONException ignored) {
            }
        }
        z.putNextEntry(new ZipEntry("projects.json"));
        z.write(arr.toString().getBytes("UTF-8"));
        z.closeEntry();
        z.finish();
        z.flush();
    }

    static int importFrom(Context c, InputStream is) throws IOException {
        File tmp = new File(c.getCacheDir(), "restore-" + System.currentTimeMillis());
        if (!tmp.mkdirs()) throw new IOException("tmp");
        String root = tmp.getCanonicalPath();
        ZipInputStream z = new ZipInputStream(new BufferedInputStream(is));
        try {
            ZipEntry e;
            byte[] buf = new byte[64 * 1024];
            while ((e = z.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                File out = new File(tmp, e.getName());
                if (!out.getCanonicalPath().startsWith(root)) continue;
                File parent = out.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                try (OutputStream o = new BufferedOutputStream(new FileOutputStream(out))) {
                    int n;
                    while ((n = z.read(buf)) > 0) o.write(buf, 0, n);
                }
            }
        } finally {
            z.close();
        }

        File meta = new File(tmp, "projects.json");
        if (!meta.exists()) {
            ProjectStore.deleteRec(tmp);
            throw new IOException("no projects.json");
        }

        int count = 0;
        try {
            JSONArray arr = new JSONArray(ProjectStore.readText(meta));
            List<Project> list = ProjectStore.load(c);
            for (int i = 0; i < arr.length(); i++) {
                Project p = Project.from(arr.getJSONObject(i));
                String oldId = p.id;
                String newId = oldId;
                if (newId.isEmpty() || ProjectStore.dir(c, newId).exists()) newId = ProjectStore.newId();
                File dstDir = ProjectStore.dir(c, newId);
                if (!dstDir.exists() && !dstDir.mkdirs()) continue;
                File srcZip = new File(tmp, "projects/" + oldId + "/project.zip");
                if (srcZip.exists()) {
                    ProjectStore.copyFileTo(srcZip, ProjectStore.zipOf(c, newId));
                    p.size = srcZip.length();
                }
                File srcCov = new File(tmp, "projects/" + oldId + "/cover.img");
                if (srcCov.exists()) {
                    ProjectStore.copyFileTo(srcCov, ProjectStore.coverOf(c, newId));
                    p.hasCover = true;
                }
                p.id = newId;
                if (p.addedAt == 0) p.addedAt = System.currentTimeMillis();
                list.add(p);
                count++;
            }
            ProjectStore.save(c, list);
        } catch (JSONException e) {
            ProjectStore.deleteRec(tmp);
            throw new IOException("bad metadata");
        }
        ProjectStore.deleteRec(tmp);
        return count;
    }
}

/** تنسيق الحجم والتاريخ بالعربي. */
class Fmt {

    static String size(long bytes) {
        if (bytes < 1024) return bytes + " بايت";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.US, "%.0f ك.ب", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.US, "%.1f م.ب", mb);
        return String.format(Locale.US, "%.2f ج.ب", mb / 1024.0);
    }

    static String date(long ms) {
        if (ms <= 0) return "-";
        SimpleDateFormat f = new SimpleDateFormat("d MMMM yyyy", new Locale("ar", "EG"));
        return f.format(new Date(ms));
    }

    static Bitmap cover(File f, int maxPx) {
        if (f == null || !f.exists()) return null;
        BitmapFactory.Options probe = new BitmapFactory.Options();
        probe.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), probe);
        int sample = 1;
        while (probe.outWidth / (sample * 2) >= maxPx && probe.outHeight / (sample * 2) >= maxPx) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        try {
            return BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
        } catch (Throwable t) {
            return null;
        }
    }
             }
