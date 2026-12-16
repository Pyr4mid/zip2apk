package com.zip2apk;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.textfield.TextInputEditText;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AppTest {

    private File makeZip(Context c, String name, String content) throws Exception {
        File f = new File(c.getCacheDir(), name);
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(f))) {
            z.putNextEntry(new ZipEntry("readme.txt"));
            z.write(content.getBytes("UTF-8"));
            z.closeEntry();
        }
        return f;
    }

    @Test
    public void addReloadBackupRestore() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        File zip = makeZip(c, "demo.zip", "hello world");
        Project p = ProjectStore.add(c, "Demo", "وصف", "Web", "demo.zip", Uri.fromFile(zip), null);

        assertNotNull(ProjectStore.find(c, p.id));
        assertEquals(zip.length(), p.size);
        assertTrue(ProjectStore.isZip(ProjectStore.zipOf(c, p.id)));
        assertEquals(1, ProjectStore.load(c).size());

        ByteArrayOutputStream backup = new ByteArrayOutputStream();
        Backup.export(c, backup);
        assertTrue(backup.size() > 0);

        ProjectStore.delete(c, p);
        assertNull(ProjectStore.find(c, p.id));
        assertFalse(ProjectStore.zipOf(c, p.id).exists());

        int restored = Backup.importFrom(c, new ByteArrayInputStream(backup.toByteArray()));
        assertEquals(1, restored);
        List<Project> list = ProjectStore.load(c);
        assertEquals(1, list.size());
        assertEquals("Demo", list.get(0).name);
        assertEquals("Web", list.get(0).type);
        assertEquals(zip.length(), list.get(0).size);
        assertTrue(ProjectStore.zipOf(c, list.get(0).id).exists());
        assertTrue(ProjectStore.isZip(ProjectStore.zipOf(c, list.get(0).id)));
    }

    @Test
    public void mainScreenCountsAndSearches() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        ProjectStore.add(c, "Alpha", "first", "Web", "a.zip", Uri.fromFile(makeZip(c, "a.zip", "a")), null);
        ProjectStore.add(c, "Beta", "second", "Python", "b.zip", Uri.fromFile(makeZip(c, "b.zip", "b")), null);

        ActivityController<MainActivity> ctrl = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = ctrl.get();

        TextView count = a.findViewById(R.id.statCount);
        assertEquals("2", count.getText().toString());

        RecyclerView list = a.findViewById(R.id.list);
        assertEquals(2, list.getAdapter().getItemCount());

        TextInputEditText search = a.findViewById(R.id.search);
        search.setText("Alpha");
        assertEquals(1, list.getAdapter().getItemCount());
        search.setText("");
        assertEquals(2, list.getAdapter().getItemCount());
    }

    @Test
    public void editAndDetailScreensOpen() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Project p = ProjectStore.add(c, "Gamma", "ثالث", "Android Studio", "g.zip",
                Uri.fromFile(makeZip(c, "g.zip", "g")), null);

        ActivityController<ProjectEditActivity> ec = Robolectric.buildActivity(ProjectEditActivity.class).setup();
        assertNotNull(ec.get().findViewById(R.id.eName));

        Intent i = new Intent(c, ProjectEditActivity.class);
        i.putExtra("id", p.id);
        ActivityController<ProjectEditActivity> ec2 = Robolectric.buildActivity(ProjectEditActivity.class, i).setup();
        TextInputEditText name = ec2.get().findViewById(R.id.eName);
        assertEquals("Gamma", name.getText().toString());

        Intent d = new Intent(c, ProjectDetailActivity.class);
        d.putExtra("id", p.id);
        ActivityController<ProjectDetailActivity> dc = Robolectric.buildActivity(ProjectDetailActivity.class, d).setup();
        TextView dName = dc.get().findViewById(R.id.dName);
        assertEquals("Gamma", dName.getText().toString());
        TextView dSize = dc.get().findViewById(R.id.dSize);
        assertTrue(dSize.getText().toString().length() > 0);
    }
}
