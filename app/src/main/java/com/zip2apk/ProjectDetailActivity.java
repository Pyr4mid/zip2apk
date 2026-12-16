package com.zip2apk;

import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;

import java.io.InputStream;
import java.io.OutputStream;

public class ProjectDetailActivity extends ArActivity {

    private Project project;
    private TextView dName, dType, dSize, dDate, dFile, dDesc, letterBig;
    private ImageView coverBig;
    private ActivityResultLauncher<Intent> saveZip;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);

        dName = findViewById(R.id.dName);
        dType = findViewById(R.id.dType);
        dSize = findViewById(R.id.dSize);
        dDate = findViewById(R.id.dDate);
        dFile = findViewById(R.id.dFile);
        dDesc = findViewById(R.id.dDesc);
        coverBig = findViewById(R.id.coverBig);
        letterBig = findViewById(R.id.letterBig);

        findViewById(R.id.backBtn).setOnClickListener(v -> finish());
        findViewById(R.id.editBtn).setOnClickListener(v -> {
            Intent i = new Intent(this, ProjectEditActivity.class);
            i.putExtra("id", project.id);
            startActivity(i);
        });
        findViewById(R.id.deleteBtn).setOnClickListener(v -> confirmDelete());
        ((MaterialButton) findViewById(R.id.downloadBtn)).setOnClickListener(v -> startDownload());

        saveZip = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
            if (r.getResultCode() == RESULT_OK && r.getData() != null && r.getData().getData() != null) {
                copyOut(r.getData().getData());
            }
        });

        String id = getIntent().getStringExtra("id");
        project = id == null ? null : ProjectStore.find(this, id);
        if (project == null) {
            Toast.makeText(this, R.string.delete_msg, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        bind();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (project != null) {
            Project fresh = ProjectStore.find(this, project.id);
            if (fresh == null) {
                finish();
                return;
            }
            project = fresh;
            bind();
        }
    }

    private void bind() {
        dName.setText(project.name);
        dType.setText(project.type.isEmpty() ? "-" : project.type);
        dSize.setText(Fmt.size(project.size));
        dDate.setText(Fmt.date(project.addedAt));
        dFile.setText(project.fileName.isEmpty() ? "project.zip" : project.fileName);
        dDesc.setText(project.desc.isEmpty() ? getString(R.string.no_desc) : project.desc);

        Bitmap bm = project.hasCover ? Fmt.cover(ProjectStore.coverOf(this, project.id), 800) : null;
        if (bm != null) {
            coverBig.setImageBitmap(bm);
            coverBig.setVisibility(View.VISIBLE);
            letterBig.setVisibility(View.GONE);
        } else {
            coverBig.setVisibility(View.GONE);
            letterBig.setVisibility(View.VISIBLE);
            letterBig.setText(project.name.isEmpty() ? "؟" : project.name.substring(0, 1));
            letterBig.setBackground(MainActivity.bubble(project.name, 18, this));
        }
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_title)
                .setMessage(R.string.delete_msg)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    ProjectStore.delete(this, project);
                    Toast.makeText(this, R.string.deleted, Toast.LENGTH_SHORT).show();
                    finish();
                })
                .show();
    }

    private void startDownload() {
        String name = project.fileName == null || project.fileName.isEmpty() ? "project.zip" : project.fileName;
        if (!name.toLowerCase().endsWith(".zip")) name = name + ".zip";
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        i.putExtra(Intent.EXTRA_TITLE, name);
        try {
            saveZip.launch(i);
        } catch (Exception e) {
            Toast.makeText(this, R.string.download_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void copyOut(Uri target) {
        new Thread(() -> {
            String error = null;
            try (InputStream in = new java.io.FileInputStream(ProjectStore.zipOf(this, project.id));
                 OutputStream out = getContentResolver().openOutputStream(target)) {
                if (out == null) throw new Exception("no stream");
                ProjectStore.copy(in, out);
            } catch (Exception e) {
                error = String.valueOf(e.getMessage());
            }
            final String err = error;
            runOnUiThread(() -> Toast.makeText(this,
                    err == null ? R.string.download_ok : R.string.download_failed,
                    Toast.LENGTH_LONG).show());
        }).start();
    }
}
